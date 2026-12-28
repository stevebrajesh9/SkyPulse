package com.skypulse.flighttracker.feature.live.notification

import android.app.AlarmManager
import com.skypulse.flighttracker.core.model.format.FlightFormatters
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationManagerCompat
import com.skypulse.flighttracker.core.config.OsCompatPolicy
import androidx.core.content.ContextCompat
import com.skypulse.flighttracker.app.MainActivity
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.AppLanguageManager
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.core.model.flight.formatTerminalShort
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.skypulse.flighttracker.feature.live.service.LiveFlightService

enum class NotificationPhase {
    PRE_DEPARTURE,
    IN_FLIGHT,
    LANDED,
    CANCELLED
}

data class LiveNotificationContent(
    val title: String,
    val detailText: String,
    val subText: String,
    val chipText: String,
    val targetWhenMs: Long,
    val accentColorArgb: Int,
    val phase: NotificationPhase,
    val progressPercent: Int = 0,
    val expandedText: String = detailText
)

/**
 * Builds Flighty-inspired, phase-aware Live Flight status notifications:
 *  - Android 16+ (API 36+): Promoted Ongoing ("Live Update") notifications using
 *    `Notification.ProgressStyle` with flown/remaining segments, milestone points,
 *    plane tracker icon, <=7-char status chip, `CATEGORY_TRANSPORT`, and
 *    `android.requestPromotedOngoing` for Live Updates / Samsung Now Bar.
 *  - Android 14–15 (API 34–35): Standard ongoing notification with matching
 *    phase-aware title, `BigTextStyle` body, and `setProgress(...)`.
 *
 * Strict anti-clutter rules:
 *  - Zero generic filler strings ("Live tracking active", "Tap to open").
 *  - Zero empty/placeholder tokens ("Gate —", "T--", "Seat N/A", "0 kt", "0 ft", "TBD").
 *  - Max 2 action buttons (`Refresh` and `Stop`); tapping the body opens the flight directly.
 */
object LiveFlightNotificationManager {

    const val CHANNEL_ID = "skypulse_live_flight_updates"
    const val PROMPT_CHANNEL_ID = "skypulse_live_flight_start_prompts"
    const val NOTIFICATION_ID = 7701
    const val PROMPT_NOTIFICATION_ID = 7702
    const val EXTRA_OPEN_MAP = "open_map"

    private const val OPEN_REQUEST = 101
    private const val STOP_REQUEST = 102
    private const val REFRESH_REQUEST = 103
    private const val PROMPT_START_REQUEST = 104

    private const val COLOR_EMERALD = 0xFF30D158.toInt()
    private const val COLOR_CYAN = 0xFF0A84FF.toInt()
    private const val COLOR_AMBER = 0xFFE0B84D.toInt()
    private const val COLOR_ROSE = 0xFFFF453A.toInt()
    private const val COLOR_VIOLET = 0xFFBF5AF2.toInt()
    private const val COLOR_REMAINING_TRACK = 0xFF48484E.toInt()

    private const val PRE_DEP_WINDOW_MIN = 180
    private const val BOARDING_MILESTONE_PCT = 75 // T-45m out of T-180m window
    private const val MAX_CHIP_LEN = 7
    private const val MINUTE_MS = 60_000L

    private val LOCAL_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    private val PLACEHOLDER_TOKENS = setOf("—", "-", "--", "N/A", "NA", "TBD", "TBA", "NULL", "NONE")
    private val GATE_PREFIX_RE = Regex("""^gate\s*""", RegexOption.IGNORE_CASE)
    private val SEAT_PREFIX_RE = Regex("""^seat\s*""", RegexOption.IGNORE_CASE)
    private val BELT_PREFIX_RE = Regex("""^(?:baggage\s+)?(?:belt|carousel)\s*""", RegexOption.IGNORE_CASE)

    fun isSamsungDevice(): Boolean = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    fun supportsPromotedLiveUpdates(): Boolean =
        OsCompatPolicy.supportsPromotedLiveUpdates(Build.VERSION.SDK_INT)

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val locCtx = AppLanguageManager.localizedContext(context)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            locCtx.getString(R.string.notif_channel_live_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = locCtx.getString(R.string.notif_channel_live_desc)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    private fun ensurePromptChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val locCtx = AppLanguageManager.localizedContext(context)
        if (manager.getNotificationChannel(PROMPT_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            PROMPT_CHANNEL_ID,
            locCtx.getString(R.string.notif_channel_prompt_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = locCtx.getString(R.string.notif_channel_prompt_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * Pure-Kotlin title/body for the 1-tap "Start Live Tracking" fallback notification:
     * `EK 569 · BLR → DXB` / `Departs in 2h 50m (04:30) · Tap to start Live Tracking`.
     */
    fun buildTapToStartPromptContent(
        flight: Flight,
        nowMs: Long,
        use24HourClock: Boolean = true
    ): Pair<String, String> {
        val title = "${flight.flightNumber.trim()} · ${flight.origin.iata} → ${flight.destination.iata}"
        val depMs = FlightClock.effectiveDeparture(flight)
        val minsOut = ((depMs - nowMs) / MINUTE_MS).toInt()
        val depTime = flight.formatDepartureTime(use24HourClock)
        val lead = if (minsOut > 0) {
            "Departs in ${Flight.formatDuration(minsOut)} ($depTime)"
        } else {
            "Departs $depTime"
        }
        return title to "$lead · Tap to start Live Tracking"
    }

    /**
     * Posts a high-priority standard notification (zero FGS exemption required) whose tap and
     * `Start Live Update` action launch [LiveFlightService] via a foreground-exempt
     * `PendingIntent.getForegroundService(...)`.
     */
    fun postTapToStartLiveUpdate(
        context: Context,
        flight: Flight,
        nowMs: Long = System.currentTimeMillis(),
        use24HourClock: Boolean = true
    ) {
        ensurePromptChannel(context)
        val locCtx = AppLanguageManager.localizedContext(context)
        val title = "${flight.flightNumber.trim()} · ${flight.origin.iata} → ${flight.destination.iata}"
        val depMs = FlightClock.effectiveDeparture(flight)
        val minsOut = ((depMs - nowMs) / MINUTE_MS).toInt()
        val depTime = flight.formatDepartureTime(use24HourClock)
        val body = if (minsOut > 0) {
            locCtx.getString(R.string.notif_prompt_departs_in, Flight.formatDuration(minsOut), depTime)
        } else {
            locCtx.getString(R.string.notif_prompt_departs_at, depTime)
        }
        val startIntent = Intent(context, LiveFlightService::class.java).apply {
            action = LiveFlightService.ACTION_START_PINNED
            putExtra(LiveFlightService.EXTRA_FLIGHT_ID, flight.id)
        }
        val startPendingIntent = PendingIntent.getForegroundService(
            context,
            PROMPT_START_REQUEST,
            startIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(context, PROMPT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_flight_small)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setColor(COLOR_EMERALD)
            .setAutoCancel(true)
            .setContentIntent(startPendingIntent)
            .addAction(Notification.Action.Builder(null, locCtx.getString(R.string.notif_action_start_live), startPendingIntent).build())
            .build()
        context.getSystemService(NotificationManager::class.java)?.notify(PROMPT_NOTIFICATION_ID, notification)
    }

    /** Dismisses the 1-tap start prompt once Live Tracking is running. */
    fun cancelTapToStartPrompt(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(PROMPT_NOTIFICATION_ID)
    }

    fun canPostPromoted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 36) return false
        return runCatching {
            context.getSystemService(NotificationManager::class.java)?.canPostPromotedNotifications()
        }.getOrNull() ?: false
    }

    fun areNotificationsEnabled(context: Context): Boolean =
        runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }
            .getOrNull() ?: false

    fun hasExactAlarmPermissionDeclared(context: Context): Boolean =
        runCatching {
            val pkgInfo = if (Build.VERSION.SDK_INT >= 33) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(
                        android.content.pm.PackageManager.GET_PERMISSIONS.toLong()
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.GET_PERMISSIONS
                )
            }
            pkgInfo.requestedPermissions?.contains(android.Manifest.permission.SCHEDULE_EXACT_ALARM) == true
        }.getOrDefault(false)

    fun canScheduleExactAlarms(context: Context): Boolean =
        if (!hasExactAlarmPermissionDeclared(context)) false
        else runCatching { context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() }
            .getOrNull() ?: false

    /**
     * Checks One UI's "Live notifications for all apps" Developer Options toggle when readable.
     * Uses `canPostPromoted(context)` as primary ground truth on API 36+ so One UI variants
     * (e.g. S25 Ultra vs S26 Ultra) never report a false-negative when promoted updates work.
     */
    fun isOneUiThirdPartyNowBarEnabled(context: Context): Boolean? {
        if (!isSamsungDevice()) return null
        if (canPostPromoted(context)) return true
        return runCatching {
            val cr = context.contentResolver
            val sec = Settings.Secure.getInt(cr, "enable_one_lock_ongoing", -1)
            if (sec >= 0) return@runCatching sec == 1
            val glob = Settings.Global.getInt(cr, "enable_one_lock_ongoing", -1)
            if (glob >= 0) return@runCatching glob == 1
            val sys = Settings.System.getInt(cr, "enable_one_lock_ongoing", -1)
            if (sys >= 0) return@runCatching sys == 1
            null
        }.getOrNull()
    }

    /** Checks Android 16+ structural compliance for a sample live notification. */
    fun hasValidPromotableStructure(context: Context, sampleFlight: Flight?): Boolean {
        if (Build.VERSION.SDK_INT < 36) return false
        if (sampleFlight == null) return true
        return runCatching {
            hasPromotableCharacteristicsApi36(buildLiveNotification(context, sampleFlight))
        }.getOrDefault(false)
    }

    @RequiresApi(36)
    private fun hasPromotableCharacteristicsApi36(notification: Notification): Boolean =
        notification.hasPromotableCharacteristics()

    fun isIgnoringBatteryOptimizations(context: Context): Boolean =
        runCatching {
            context.getSystemService(PowerManager::class.java)
                ?.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrNull() ?: false

    fun openAppNotificationSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.onFailure { openBatterySettings(context) }
    }

    fun openLiveNotificationSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= 36) {
            val promoted = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(promoted)
                return
            } catch (_: ActivityNotFoundException) {
                // Fall back to app notification settings below.
            } catch (_: Exception) {
                // Fall back to app notification settings below.
            }
        }
        openAppNotificationSettings(context)
    }

    fun openDeveloperOptions(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.onFailure { openLiveNotificationSettings(context) }
    }

    fun openExactAlarmSettings(context: Context) {
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }.onFailure { openBatterySettings(context) }
    }

    fun openBatterySettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }

    fun buildPlaceholder(context: Context): Notification {
        ensureChannel(context)
        val locCtx = AppLanguageManager.localizedContext(context)
        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_flight_small)
            .setContentTitle(locCtx.getString(R.string.app_name))
            .setContentText(locCtx.getString(R.string.notif_syncing))
            .setOngoing(true)
            .build()
    }

    /** Pure-Kotlin phase classifier usable in JVM unit tests. */
    fun phaseFor(status: FlightStatus): NotificationPhase = when (status) {
        FlightStatus.SCHEDULED, FlightStatus.BOARDING, FlightStatus.DELAYED -> NotificationPhase.PRE_DEPARTURE
        FlightStatus.DEPARTED, FlightStatus.IN_FLIGHT, FlightStatus.APPROACH -> NotificationPhase.IN_FLIGHT
        FlightStatus.LANDED -> NotificationPhase.LANDED
        FlightStatus.CANCELLED -> NotificationPhase.CANCELLED
    }

    /**
     * Pure-Kotlin compact status chip label strictly <= 7 chars for API 36 Live Updates / Now Bar.
     * Examples: `Gate A1`, `G·B14`, `+25m`, `2h14m`, `TAXI`, `Belt 4`, `LANDED`, `CANCEL`.
     */
    fun compactStatusChip(flight: Flight): String {
        val depGate = cleanGate(flight.gate)
        val belt = cleanBelt(flight.baggageBelt)
        val raw = when (flight.status) {
            FlightStatus.SCHEDULED, FlightStatus.DELAYED -> when {
                depGate != null -> {
                    val full = "Gate $depGate"
                    if (full.length <= MAX_CHIP_LEN) full else "G·$depGate"
                }
                flight.delayMinutes > 0 -> FlightFormatters.delayBadge(flight.delayMinutes).orEmpty()
                else -> FlightFormatters.chipCountdown(flight.minutesToDeparture.coerceAtLeast(1))
            }
            FlightStatus.BOARDING -> when {
                depGate != null -> "G·$depGate"
                flight.minutesToDeparture > 0 -> "${flight.minutesToDeparture}m"
                else -> "BOARD"
            }
            FlightStatus.DEPARTED -> {
                if (flight.altitudeFeet <= 0 || flight.progressPercent <= 18) "TAXI"
                else FlightFormatters.chipCountdown(flight.remainingMinutes.coerceAtLeast(1))
            }
            FlightStatus.IN_FLIGHT, FlightStatus.APPROACH ->
                FlightFormatters.chipCountdown(flight.remainingMinutes.coerceAtLeast(1))
            FlightStatus.LANDED -> when {
                belt != null -> {
                    val compact = belt.filter(Char::isLetterOrDigit)
                    val full = "Belt $compact"
                    if (compact.isEmpty()) "LANDED"
                    else if (full.length <= MAX_CHIP_LEN) full
                    else "B·$compact"
                }
                else -> "LANDED"
            }
            FlightStatus.CANCELLED -> "CANCEL"
        }
        return raw.take(MAX_CHIP_LEN)
    }

    /**
     * Pure-Kotlin phase-aware notification content builder usable in JVM unit tests.
     * Inject [nowMs] for 100% deterministic tests.
     */
    fun buildNotificationContent(
        flight: Flight,
        destWeather: AirportWeather? = null,
        useMetricUnits: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
        use24HourClock: Boolean = true,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): LiveNotificationContent {
        val phase = phaseFor(flight.status)
        val delaySuffix = if (flight.delayMinutes > 0 && flight.status != FlightStatus.CANCELLED) {
            " · +${flight.delayMinutes}m"
        } else ""

        val accentColor = when {
            flight.status == FlightStatus.CANCELLED -> COLOR_ROSE
            flight.status == FlightStatus.DELAYED || flight.delayMinutes > 15 -> COLOR_ROSE
            flight.status == FlightStatus.BOARDING -> COLOR_AMBER
            flight.status == FlightStatus.APPROACH -> COLOR_VIOLET
            flight.status == FlightStatus.LANDED -> COLOR_EMERALD
            flight.status == FlightStatus.DEPARTED -> COLOR_CYAN
            else -> COLOR_EMERALD
        }

        val org = flight.origin.iata
        val dst = flight.destination.iata
        val fn = flight.flightNumber.trim()
        val depTermGate = FlightFormatters.terminalGate(cleanTerminal(flight.terminal), cleanGate(flight.gate))
        val arrTermGate = FlightFormatters.terminalGate(cleanTerminal(flight.arrivalTerminal), cleanGate(flight.arrivalGate))
        val seatLabel = cleanSeat(flight.seat)?.let { "Seat $it" }
        val beltLabel = cleanBelt(flight.baggageBelt)?.let { "Baggage Belt $it" }
        val pnrLabel = cleanText(flight.bookingRef)?.uppercase(Locale.ROOT)?.let { "Ref $it" }
        val metarShort = formatDestMetar(flight, destWeather, useMetricUnits)

        val effectiveDepMs = FlightClock.effectiveDeparture(flight)
        val effectiveArrMs = flight.liveEtaEpochMs ?: FlightClock.effectiveArrival(flight)
        val localArrTime = FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock, effectiveArrMs)

        val title: String
        val bodyLines: List<String>

        when (flight.status) {
            FlightStatus.SCHEDULED, FlightStatus.DELAYED -> {
                title = "$fn · $org → $dst$delaySuffix"
                val boardingTime = cleanText(flight.formatBoardingTime(use24HourClock))
                val depTime = cleanText(flight.formatDepartureTime(use24HourClock))
                val primary = buildList {
                    if (boardingTime != null) add("Boards $boardingTime")
                    if (depTime != null) add("Departs $depTime")
                    if (depTermGate != null) add(depTermGate)
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary).filter { it.isNotBlank() }
            }

            FlightStatus.BOARDING -> {
                title = "BOARDING · $fn ($org → $dst)$delaySuffix"
                val depTime = cleanText(flight.formatDepartureTime(use24HourClock))
                val depCountdown = if (flight.minutesToDeparture > 0) {
                    " (in ${Flight.formatDuration(flight.minutesToDeparture)})"
                } else ""
                val primary = buildList {
                    if (depTermGate != null) add(depTermGate)
                    if (depTime != null) add("Departs $depTime$depCountdown")
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary).filter { it.isNotBlank() }
            }

            FlightStatus.DEPARTED -> {
                title = "$fn · $org → $dst$delaySuffix"
                val primary = buildList {
                    add("Taxiing")
                    add("Est. arrival $localArrTime $dst")
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }

            FlightStatus.IN_FLIGHT, FlightStatus.APPROACH -> {
                title = if (flight.status == FlightStatus.APPROACH) {
                    "APPROACH · $fn$delaySuffix"
                } else {
                    "$fn · $org → $dst$delaySuffix"
                }
                val remLabel = Flight.formatDuration(flight.remainingMinutes.coerceAtLeast(1))
                val primary = buildList {
                    add("Lands in $remLabel ($localArrTime $dst)")
                    if (arrTermGate != null) add(arrTermGate)
                    if (metarShort != null) add(metarShort)
                }.joinToString(" · ")

                // Live altitude/speed ONLY when fresh Layer 1 ADS-B fix (or sim) provides real values (>0).
                val hasFreshLive = flight.live == null || FlightClock.freshLive(flight, nowMs) != null
                val telemetry = if (hasFreshLive) {
                    buildList {
                        if (flight.altitudeFeet > 0) add("%,d ft".format(Locale.ENGLISH, flight.altitudeFeet))
                        if (flight.speedKnots > 0) add("${flight.speedKnots} kt")
                    }.joinToString(" · ")
                } else ""

                bodyLines = listOf(primary, telemetry).filter { it.isNotBlank() }
            }

            FlightStatus.LANDED -> {
                title = "LANDED · $fn at $dst"
                val delta = formatArrivalDelta(flight, effectiveArrMs)
                val primary = buildList {
                    add(if (delta != null) "Arrived $localArrTime $delta" else "Arrived $localArrTime")
                    if (arrTermGate != null) add(arrTermGate)
                    if (beltLabel != null) add(beltLabel)
                    if (metarShort != null) add(metarShort)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }

            FlightStatus.CANCELLED -> {
                title = "CANCELLED · $fn ($org → $dst)"
                val primary = buildList {
                    add("Check airline for rebooking")
                    if (pnrLabel != null) add(pnrLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }
        }

        val detailText = bodyLines.joinToString(" · ")
        val expandedText = bodyLines.joinToString("\n")
        val progress = computeNotificationProgress(flight, effectiveDepMs, nowMs, leadHours)

        val targetWhen = when (phase) {
            NotificationPhase.PRE_DEPARTURE, NotificationPhase.CANCELLED -> effectiveDepMs
            NotificationPhase.IN_FLIGHT, NotificationPhase.LANDED -> effectiveArrMs
        }

        return LiveNotificationContent(
            title = title,
            detailText = detailText,
            subText = "",
            chipText = compactStatusChip(flight),
            targetWhenMs = targetWhen,
            accentColorArgb = accentColor,
            phase = phase,
            progressPercent = progress,
            expandedText = expandedText
        )
    }

    /**
     * Computes a crisp 0..100 progress bar position matching each phase:
     * - Pre-departure: smoothly counts down through the T−3h window toward departure (boarding milestone at 75%).
     * - Boarding: highlights the boarding window (75..96%) unless a simulation provides explicit progress.
     * - In-flight / Departed / Approach: live flight progress (1..99%).
     * - Landed: 100%. Cancelled: 0%.
     */
    internal fun computeNotificationProgress(
        flight: Flight,
        effectiveDepMs: Long = FlightClock.effectiveDeparture(flight),
        nowMs: Long = System.currentTimeMillis(),
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): Int {
        val windowMin = (AppSettings.coerceLeadHours(leadHours) * 60).coerceAtLeast(FlightClock.BOARDING_WINDOW_MIN + 1)
        val preBoardSpan = (windowMin - FlightClock.BOARDING_WINDOW_MIN).coerceAtLeast(1)
        return when (flight.status) {
            FlightStatus.CANCELLED -> 0
            FlightStatus.LANDED -> 100
            FlightStatus.DEPARTED, FlightStatus.IN_FLIGHT, FlightStatus.APPROACH ->
                flight.progressPercent.coerceIn(1, 99)
            FlightStatus.BOARDING -> {
                if (flight.progressPercent in 1..99) {
                    flight.progressPercent.coerceIn(1, 99)
                } else {
                    val minsOut = ((effectiveDepMs - nowMs) / MINUTE_MS).toInt().coerceIn(0, FlightClock.BOARDING_WINDOW_MIN)
                    val boardFrac = (FlightClock.BOARDING_WINDOW_MIN - minsOut).toDouble() / FlightClock.BOARDING_WINDOW_MIN.toDouble()
                    (BOARDING_MILESTONE_PCT + (boardFrac * (96 - BOARDING_MILESTONE_PCT)).toInt()).coerceIn(BOARDING_MILESTONE_PCT, 96)
                }
            }
            FlightStatus.SCHEDULED, FlightStatus.DELAYED -> {
                val rawMinsOut = if (flight.minutesToDeparture > 0) {
                    flight.minutesToDeparture
                } else {
                    ((effectiveDepMs - nowMs) / MINUTE_MS).toInt().coerceAtLeast(0)
                }
                if (rawMinsOut >= FlightClock.BOARDING_WINDOW_MIN) {
                    val clamped = rawMinsOut.coerceIn(FlightClock.BOARDING_WINDOW_MIN, windowMin)
                    val elapsedPreBoard = (windowMin - clamped).coerceIn(0, preBoardSpan)
                    val pct = (elapsedPreBoard * BOARDING_MILESTONE_PCT) / preBoardSpan
                    pct.coerceIn(5, BOARDING_MILESTONE_PCT)
                } else {
                    val boardFrac = (FlightClock.BOARDING_WINDOW_MIN - rawMinsOut.coerceAtLeast(0)).toDouble() /
                        FlightClock.BOARDING_WINDOW_MIN.toDouble()
                    (BOARDING_MILESTONE_PCT + (boardFrac * (95 - BOARDING_MILESTONE_PCT)).toInt())
                        .coerceIn(BOARDING_MILESTONE_PCT, 95)
                }
            }
        }
    }

    /**
     * Compact state signature used for strict diff-gating so `notify()` never fires redundantly
     * when rendered notification content is unchanged.
     */
    fun signature(
        flight: Flight,
        destWeather: AirportWeather? = null,
        useMetricUnits: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
        use24HourClock: Boolean = true,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): String {
        val content = buildNotificationContent(flight, destWeather, useMetricUnits, nowMs, use24HourClock, leadHours)
        return buildString {
            append(flight.id).append('|')
            append(content.phase.name).append('|')
            append(flight.status.name).append('|')
            append(content.progressPercent).append('|')
            append(content.chipText).append('|')
            append(content.title).append('|')
            append(content.detailText).append('|')
            append(content.accentColorArgb)
        }
    }

    /** Pure-Kotlin diff-gate helper usable in JVM unit tests. */
    fun shouldNotify(previousSignature: String?, nextSignature: String): Boolean =
        previousSignature != nextSignature

    fun buildLiveNotification(
        context: Context,
        flight: Flight,
        destWeather: AirportWeather? = null,
        useMetricUnits: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
        use24HourClock: Boolean = true,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): Notification {
        ensureChannel(context)
        val locCtx = AppLanguageManager.localizedContext(context)
        val content = buildLocalizedNotificationContent(
            context = locCtx,
            flight = flight,
            destWeather = destWeather,
            useMetricUnits = useMetricUnits,
            nowMs = nowMs,
            use24HourClock = use24HourClock,
            leadHours = leadHours
        )

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_FLIGHT_ID, flight.id)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context, OPEN_REQUEST, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val refreshIntent = Intent(context, LiveFlightService::class.java).apply {
            action = LiveFlightService.ACTION_REFRESH
            putExtra(LiveFlightService.EXTRA_FLIGHT_ID, flight.id)
        }
        val refreshPendingIntent = PendingIntent.getService(
            context, REFRESH_REQUEST, refreshIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, LiveFlightService::class.java).apply {
            action = LiveFlightService.ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            context, STOP_REQUEST, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_flight_small)
            .setContentTitle(content.title)
            .setContentText(content.detailText)
            .setWhen(content.targetWhenMs)
            .setShowWhen(true)
            .setColor(content.accentColorArgb)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setContentIntent(contentPendingIntent)
            // Max 2 crisp action buttons; tapping the notification body opens the flight directly.
            .addAction(Notification.Action.Builder(null, locCtx.getString(R.string.notif_action_refresh), refreshPendingIntent).build())
            .addAction(Notification.Action.Builder(null, locCtx.getString(R.string.notif_action_stop), stopPendingIntent).build())

        if (content.subText.isNotBlank()) {
            builder.setSubText(content.subText)
        }

        if (Build.VERSION.SDK_INT >= 36) {
            applyPromotedProgressStyleApi36(context, builder, flight, content)
        } else {
            builder
                .setStyle(Notification.BigTextStyle().bigText(content.expandedText))
                .setProgress(100, content.progressPercent, false)
        }

        renderAppBadge(context)?.let { builder.setLargeIcon(it) }
        return builder.build()
    }

    @RequiresApi(36)
    private fun applyPromotedProgressStyleApi36(
        context: Context,
        builder: Notification.Builder,
        flight: Flight,
        content: LiveNotificationContent
    ) {
        val progress = content.progressPercent.coerceIn(0, 100)
        val segments = buildList {
            when {
                progress <= 0 -> {
                    add(Notification.ProgressStyle.Segment(100).setColor(COLOR_REMAINING_TRACK))
                }
                progress >= 100 -> {
                    add(Notification.ProgressStyle.Segment(100).setColor(content.accentColorArgb))
                }
                content.phase == NotificationPhase.PRE_DEPARTURE -> {
                    if (flight.status == FlightStatus.BOARDING) {
                        val boardSlice = (progress - BOARDING_MILESTONE_PCT).coerceAtLeast(1)
                        val preBoard = (progress - boardSlice).coerceAtLeast(0)
                        val rem = (100 - progress).coerceAtLeast(0)
                        if (preBoard > 0) {
                            add(Notification.ProgressStyle.Segment(preBoard).setColor(COLOR_CYAN))
                        }
                        add(Notification.ProgressStyle.Segment(boardSlice).setColor(COLOR_AMBER))
                        if (rem > 0) {
                            add(Notification.ProgressStyle.Segment(rem).setColor(COLOR_REMAINING_TRACK))
                        }
                    } else {
                        add(Notification.ProgressStyle.Segment(progress).setColor(content.accentColorArgb))
                        add(Notification.ProgressStyle.Segment(100 - progress).setColor(COLOR_REMAINING_TRACK))
                    }
                }
                else -> {
                    add(Notification.ProgressStyle.Segment(progress).setColor(content.accentColorArgb))
                    add(Notification.ProgressStyle.Segment(100 - progress).setColor(COLOR_REMAINING_TRACK))
                }
            }
        }

        val points = when (content.phase) {
            NotificationPhase.PRE_DEPARTURE -> listOf(
                Notification.ProgressStyle.Point(BOARDING_MILESTONE_PCT).setColor(COLOR_AMBER)
            )
            NotificationPhase.IN_FLIGHT -> listOf(
                Notification.ProgressStyle.Point(15).setColor(COLOR_CYAN),
                Notification.ProgressStyle.Point(85).setColor(COLOR_VIOLET)
            )
            NotificationPhase.LANDED, NotificationPhase.CANCELLED -> emptyList()
        }

        val progressStyle = Notification.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(progress)
            .setProgressSegments(segments)
            .setProgressPoints(points)
            .apply {
                if (content.phase == NotificationPhase.IN_FLIGHT) {
                    setProgressTrackerIcon(Icon.createWithResource(context, R.drawable.ic_flight_tracker))
                }
            }

        builder
            .setShortCriticalText(content.chipText)
            .addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
            .setStyle(progressStyle)
    }

    // ---- Localized notification builder (uses <=7-char chips in every language) ----

    private fun buildLocalizedNotificationContent(
        context: Context,
        flight: Flight,
        destWeather: AirportWeather?,
        useMetricUnits: Boolean,
        nowMs: Long,
        use24HourClock: Boolean,
        leadHours: Int
    ): LiveNotificationContent {
        val base = buildNotificationContent(flight, destWeather, useMetricUnits, nowMs, use24HourClock, leadHours)
        val delaySuffix = if (flight.delayMinutes > 0 && flight.status != FlightStatus.CANCELLED) {
            " · +${flight.delayMinutes}m"
        } else ""
        val org = flight.origin.iata
        val dst = flight.destination.iata
        val fn = flight.flightNumber.trim()
        val depTermGate = FlightFormatters.terminalGate(cleanTerminal(flight.terminal), cleanGate(flight.gate))
        val arrTermGate = FlightFormatters.terminalGate(cleanTerminal(flight.arrivalTerminal), cleanGate(flight.arrivalGate))
        val seatLabel = cleanSeat(flight.seat)?.let { context.getString(R.string.notif_seat, it) }
        val beltLabel = cleanBelt(flight.baggageBelt)?.let { context.getString(R.string.notif_belt, it) }
        val pnrLabel = cleanText(flight.bookingRef)?.uppercase(Locale.ROOT)?.let { context.getString(R.string.notif_ref, it) }
        val metarShort = formatDestMetar(flight, destWeather, useMetricUnits)
        val effectiveArrMs = flight.liveEtaEpochMs ?: FlightClock.effectiveArrival(flight)
        val localArrTime = FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock, effectiveArrMs)

        val localizedChip = localizedStatusChip(context, flight, base.chipText)
        val title: String
        val bodyLines: List<String>

        when (flight.status) {
            FlightStatus.SCHEDULED, FlightStatus.DELAYED -> {
                title = "$fn · $org → $dst$delaySuffix"
                val boardingTime = cleanText(flight.formatBoardingTime(use24HourClock))
                val depTime = cleanText(flight.formatDepartureTime(use24HourClock))
                val primary = buildList {
                    if (boardingTime != null) add(context.getString(R.string.notif_boards, boardingTime))
                    if (depTime != null) add(context.getString(R.string.notif_departs, depTime))
                    if (depTermGate != null) add(depTermGate)
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary).filter { it.isNotBlank() }
            }
            FlightStatus.BOARDING -> {
                title = context.getString(R.string.notif_title_boarding, fn, org, dst, delaySuffix)
                val depTime = cleanText(flight.formatDepartureTime(use24HourClock))
                val depLine = when {
                    depTime != null && flight.minutesToDeparture > 0 ->
                        context.getString(R.string.notif_departs_in, depTime, Flight.formatDuration(flight.minutesToDeparture))
                    depTime != null -> context.getString(R.string.notif_departs, depTime)
                    else -> null
                }
                val primary = buildList {
                    if (depTermGate != null) add(depTermGate)
                    if (depLine != null) add(depLine)
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary).filter { it.isNotBlank() }
            }
            FlightStatus.DEPARTED -> {
                title = "$fn · $org → $dst$delaySuffix"
                val primary = buildList {
                    add(context.getString(R.string.notif_taxiing))
                    add(context.getString(R.string.notif_est_arrival, localArrTime, dst))
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }
            FlightStatus.IN_FLIGHT, FlightStatus.APPROACH -> {
                title = if (flight.status == FlightStatus.APPROACH) {
                    context.getString(R.string.notif_title_approach, fn, delaySuffix)
                } else {
                    "$fn · $org → $dst$delaySuffix"
                }
                val remLabel = Flight.formatDuration(flight.remainingMinutes.coerceAtLeast(1))
                val primary = buildList {
                    add(context.getString(R.string.notif_lands_in, remLabel, localArrTime, dst))
                    if (arrTermGate != null) add(arrTermGate)
                    if (metarShort != null) add(metarShort)
                }.joinToString(" · ")
                val hasFreshLive = flight.live == null || FlightClock.freshLive(flight, nowMs) != null
                val telemetry = if (hasFreshLive) {
                    buildList {
                        if (flight.altitudeFeet > 0) add("%,d ft".format(Locale.US, flight.altitudeFeet))
                        if (flight.speedKnots > 0) add("${flight.speedKnots} kt")
                    }.joinToString(" · ")
                } else ""
                bodyLines = listOf(primary, telemetry).filter { it.isNotBlank() }
            }
            FlightStatus.LANDED -> {
                title = context.getString(R.string.notif_title_landed, fn, dst)
                val delta = formatArrivalDelta(flight, effectiveArrMs)
                val arrived = context.getString(R.string.notif_arrived, localArrTime)
                val primary = buildList {
                    add(if (delta != null) "$arrived $delta" else arrived)
                    if (arrTermGate != null) add(arrTermGate)
                    if (beltLabel != null) add(beltLabel)
                    if (metarShort != null) add(metarShort)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }
            FlightStatus.CANCELLED -> {
                title = context.getString(R.string.notif_title_cancelled, fn, org, dst)
                val primary = buildList {
                    add(context.getString(R.string.notif_check_rebooking))
                    if (pnrLabel != null) add(pnrLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }
        }

        return base.copy(
            title = title,
            detailText = bodyLines.joinToString(" · "),
            expandedText = bodyLines.joinToString("\n"),
            chipText = localizedChip
        )
    }

    private fun localizedStatusChip(context: Context, flight: Flight, fallback: String): String {
        val depGate = cleanGate(flight.gate)
        val belt = cleanBelt(flight.baggageBelt)
        val raw = when (flight.status) {
            FlightStatus.BOARDING -> if (depGate == null && flight.minutesToDeparture <= 0) {
                context.getString(R.string.notif_chip_board)
            } else fallback
            FlightStatus.DEPARTED -> if (flight.altitudeFeet <= 0 || flight.progressPercent <= 18) {
                context.getString(R.string.notif_chip_taxi)
            } else fallback
            FlightStatus.LANDED -> if (belt == null || belt.none(Char::isLetterOrDigit)) {
                context.getString(R.string.notif_chip_landed)
            } else fallback
            FlightStatus.CANCELLED -> context.getString(R.string.notif_chip_cancel)
            else -> fallback
        }
        return raw.take(MAX_CHIP_LEN)
    }

    // ---- Field sanitation helpers (never render placeholder tokens) ----

    private fun cleanText(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed.uppercase(Locale.ROOT) in PLACEHOLDER_TOKENS) return null
        return trimmed
    }

    private fun cleanTerminal(raw: String?): String? {
        val cleaned = cleanText(raw) ?: return null
        val short = formatTerminalShort(cleaned)
        return if (short.isBlank() || short == "—") null else short
    }

    private fun cleanGate(raw: String?): String? {
        val cleaned = cleanText(raw) ?: return null
        return cleanText(cleaned.replaceFirst(GATE_PREFIX_RE, ""))
    }

    private fun cleanSeat(raw: String?): String? {
        val cleaned = cleanText(raw) ?: return null
        return cleanText(cleaned.replaceFirst(SEAT_PREFIX_RE, ""))
    }

    private fun cleanBelt(raw: String?): String? {
        val cleaned = cleanText(raw) ?: return null
        return cleanText(cleaned.replaceFirst(BELT_PREFIX_RE, ""))
    }

    private fun formatDestMetar(
        flight: Flight,
        destWeather: AirportWeather?,
        useMetricUnits: Boolean
    ): String? {
        val wx = destWeather ?: return null
        val temp = wx.formatTemperature(useMetricUnits)
        if (temp.isBlank() || temp == "—") return null
        return "${flight.destination.iata} $temp"
    }

    private fun formatArrivalDelta(flight: Flight, actualArrMs: Long): String? {
        val diffMin = ((actualArrMs - flight.arrivalEpochMs) / MINUTE_MS).toInt()
        return when {
            diffMin <= -2 -> "(${-diffMin}m early)"
            diffMin >= 2 -> "(${diffMin}m late)"
            else -> "(on time)"
        }
    }

    private fun renderAppBadge(context: Context): Bitmap? = runCatching {
        val drawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher) ?: return null
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(c)
        bmp
    }.getOrNull()

    fun post(
        context: Context,
        flight: Flight,
        destWeather: AirportWeather? = null,
        useMetricUnits: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
        use24HourClock: Boolean = true,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ) {
        context.getSystemService(NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, buildLiveNotification(context, flight, destWeather, useMetricUnits, nowMs, use24HourClock, leadHours))
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }
}
