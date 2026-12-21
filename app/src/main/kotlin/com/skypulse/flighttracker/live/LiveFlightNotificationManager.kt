package com.skypulse.flighttracker.live

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.skypulse.flighttracker.MainActivity
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.model.AirportWeather
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import com.skypulse.flighttracker.model.FlightStatus
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    val phase: NotificationPhase
)

/**
 * Builds Live Flight status notifications:
 *  - On Android 16+ (API 36+): Promoted Ongoing ("Live Update") notifications using
 *    `Notification.ProgressStyle` with flown/remaining segments, milestone points,
 *    plane tracker icon, compact status chip, `CATEGORY_TRANSPORT`, and
 *    `hasPromotableCharacteristics()` for Live Updates / Samsung Now Bar.
 *  - On Android 14–15 (API 34–35): Standard ongoing `Notification.Builder` with `setProgress(...)`.
 */
object LiveFlightNotificationManager {

    const val CHANNEL_ID = "skypulse_live_flight_updates"
    const val NOTIFICATION_ID = 7701
    const val EXTRA_OPEN_MAP = "open_map"

    private const val OPEN_REQUEST = 101
    private const val STOP_REQUEST = 102
    private const val REFRESH_REQUEST = 103
    private const val OPEN_MAP_REQUEST = 104

    private const val COLOR_EMERALD = 0xFF30D158.toInt()
    private const val COLOR_CYAN = 0xFF0A84FF.toInt()
    private const val COLOR_AMBER = 0xFFE0B84D.toInt()
    private const val COLOR_ROSE = 0xFFFF453A.toInt()
    private const val COLOR_VIOLET = 0xFFBF5AF2.toInt()
    private const val COLOR_REMAINING_TRACK = 0xFF48484E.toInt()

    private val LOCAL_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    fun isSamsungDevice(): Boolean = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    fun supportsPromotedLiveUpdates(): Boolean = Build.VERSION.SDK_INT >= 36

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(CHANNEL_ID, "Live Flight Status", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Real-time flight progress in Live Updates and Lock Screen"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun canPostPromoted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 36) return false
        return runCatching {
            context.getSystemService(NotificationManager::class.java)?.canPostPromotedNotifications()
        }.getOrNull() ?: false
    }

    fun areNotificationsEnabled(context: Context): Boolean =
        runCatching { context.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() }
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

    fun openLiveNotificationSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= 36) {
            val promoted = Intent("android.settings.MANAGE_APP_PROMOTED_NOTIFICATIONS").apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(promoted) }.isSuccess) return
        }
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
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
        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_flight_small)
            .setContentTitle("SkyPulse")
            .setContentText("Loading live flight…")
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

    /** Pure-Kotlin compact status chip label for API 36 Live Updates / Now Bar (`2h14m`, `Gate B14`, `Landed`). */
    fun compactStatusChip(flight: Flight): String = when (flight.status) {
        FlightStatus.BOARDING -> flight.gate.trim()
            .takeIf { it.isNotBlank() }
            ?.let { "Gate $it".take(8) }
            ?: "Boarding"
        FlightStatus.DEPARTED, FlightStatus.IN_FLIGHT, FlightStatus.APPROACH ->
            formatChipDuration(flight.remainingMinutes.coerceAtLeast(1))
        FlightStatus.DELAYED -> if (flight.delayMinutes > 0) "+${flight.delayMinutes}m" else "Delayed"
        FlightStatus.LANDED -> flight.baggageBelt.trim()
            .takeIf { it.isNotBlank() }
            ?.let { "Belt ${it.filter(Char::isLetterOrDigit)}".take(8) }
            ?: "Landed"
        FlightStatus.CANCELLED -> "Cancel"
        FlightStatus.SCHEDULED -> formatChipDuration(flight.minutesToDeparture.coerceAtLeast(1))
    }

    private fun formatChipDuration(totalMinutes: Int): String {
        val mins = totalMinutes.coerceAtLeast(0)
        val d = mins / (24 * 60)
        val h = (mins % (24 * 60)) / 60
        val m = mins % 60
        return when {
            d > 0 -> "${d}d${h}h"
            h > 0 -> "${h}h${m.toString().padStart(2, '0')}m"
            else -> "${m}m"
        }
    }

    /** Pure-Kotlin phase-aware notification content builder usable in JVM unit tests. */
    fun buildNotificationContent(
        flight: Flight,
        destWeather: AirportWeather? = null,
        useMetricUnits: Boolean = true
    ): LiveNotificationContent {
        val phase = phaseFor(flight.status)
        val accentColor = when {
            flight.status == FlightStatus.CANCELLED || !flight.isOnTime -> COLOR_ROSE
            flight.status == FlightStatus.BOARDING -> COLOR_AMBER
            flight.status == FlightStatus.LANDED -> COLOR_CYAN
            else -> COLOR_EMERALD
        }
        val title = "${flight.origin.iata} → ${flight.destination.iata} · ${flight.status.label}"
        val metarBadge = destWeather?.compactBadgeText(useMetricUnits)?.takeIf { it.isNotBlank() && it != "—" }

        val detailParts = when (phase) {
            NotificationPhase.PRE_DEPARTURE -> buildList {
                add("Departs ${flight.departureTime}")
                if (flight.status == FlightStatus.BOARDING) add("Boarding")
                val termGate = listOf(
                    flight.shortTerminal.takeIf { it != "—" }.orEmpty(),
                    flight.gate.trim().takeIf { it.isNotBlank() }?.let { "Gate $it" }.orEmpty()
                ).filter { it.isNotBlank() }.joinToString(" ")
                if (termGate.isNotBlank()) add(termGate)
                if (flight.delayMinutes > 0) add("Delay +${flight.delayMinutes}m")
            }
            NotificationPhase.IN_FLIGHT -> buildList {
                add("Lands in ${Flight.formatDuration(flight.remainingMinutes.coerceAtLeast(1))}")
                if (flight.altitudeFeet > 0) add("${flight.altitudeFeet / 1000}k ft")
                if (flight.speedKnots > 0) add("${flight.speedKnots} kt")
                if (metarBadge != null) add("${flight.destination.iata} $metarBadge")
            }
            NotificationPhase.LANDED -> buildList {
                val localArr = LOCAL_TIME_FMT.format(
                    Instant.ofEpochMilli(FlightClock.effectiveArrival(flight)).atZone(flight.destination.zone)
                )
                add("Landed at ${flight.destination.iata}")
                add(localArr)
                flight.shortArrivalTerminal.takeIf { it != "—" }?.let { add(it) }
                flight.baggageBelt.trim().takeIf { it.isNotBlank() }?.let { add("Belt $it") }
            }
            NotificationPhase.CANCELLED -> buildList {
                add(flight.flightNumber)
                add("Flight cancelled")
                flight.sourceNote.takeIf { it.isNotBlank() && it != "Manual" }?.let { add(it) }
            }
        }

        val subText = when (phase) {
            NotificationPhase.IN_FLIGHT -> "${flight.flightNumber} · Arr ${flight.arrivalTime}"
            else -> flight.flightNumber
        }

        val targetWhen = when (phase) {
            NotificationPhase.PRE_DEPARTURE, NotificationPhase.CANCELLED ->
                FlightClock.effectiveDeparture(flight)
            NotificationPhase.IN_FLIGHT, NotificationPhase.LANDED ->
                FlightClock.effectiveArrival(flight)
        }

        return LiveNotificationContent(
            title = title,
            detailText = detailParts.joinToString(" · "),
            subText = subText,
            chipText = compactStatusChip(flight),
            targetWhenMs = targetWhen,
            accentColorArgb = accentColor,
            phase = phase
        )
    }

    /**
     * Compact state signature used for strict diff-gating so `notify()` never fires redundantly
     * when rendered notification content is unchanged.
     */
    fun signature(
        flight: Flight,
        destWeather: AirportWeather? = null,
        useMetricUnits: Boolean = true
    ): String {
        val content = buildNotificationContent(flight, destWeather, useMetricUnits)
        val progress = flight.progressPercent.coerceIn(0, 100)
        return buildString {
            append(flight.id).append('|')
            append(content.phase.name).append('|')
            append(flight.status.name).append('|')
            append(progress).append('|')
            append(content.chipText).append('|')
            append(content.title).append('|')
            append(content.detailText).append('|')
            append(content.subText).append('|')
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
        useMetricUnits: Boolean = true
    ): Notification {
        ensureChannel(context)

        val content = buildNotificationContent(flight, destWeather, useMetricUnits)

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

        val openMapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_FLIGHT_ID, flight.id)
            putExtra(EXTRA_OPEN_MAP, true)
        }
        val openMapPendingIntent = PendingIntent.getActivity(
            context, OPEN_MAP_REQUEST, openMapIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, LiveFlightService::class.java).apply { action = LiveFlightService.ACTION_STOP }
        val stopPendingIntent = PendingIntent.getService(
            context, STOP_REQUEST, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_flight_small)
            .setContentTitle(content.title)
            .setContentText(content.detailText)
            .setSubText(content.subText)
            .setWhen(content.targetWhenMs)
            .setShowWhen(true)
            .setColor(content.accentColorArgb)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setContentIntent(contentPendingIntent)
            .addAction(Notification.Action.Builder(null, "Refresh", refreshPendingIntent).build())
            .addAction(Notification.Action.Builder(null, "Open Map", openMapPendingIntent).build())
            .addAction(Notification.Action.Builder(null, "Unpin", stopPendingIntent).build())

        if (Build.VERSION.SDK_INT >= 36) {
            applyPromotedProgressStyleApi36(context, builder, flight, content)
        } else {
            builder.setProgress(100, flight.progressPercent.coerceIn(0, 100), false)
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
        val progress = flight.progressPercent.coerceIn(0, 100)
        val segments = buildList {
            when {
                progress <= 0 -> add(Notification.ProgressStyle.Segment(100).setColor(COLOR_REMAINING_TRACK))
                progress >= 100 -> add(Notification.ProgressStyle.Segment(100).setColor(content.accentColorArgb))
                else -> {
                    add(Notification.ProgressStyle.Segment(progress).setColor(content.accentColorArgb))
                    add(Notification.ProgressStyle.Segment(100 - progress).setColor(COLOR_REMAINING_TRACK))
                }
            }
        }
        val points = listOf(
            Notification.ProgressStyle.Point(15).setColor(COLOR_CYAN),
            Notification.ProgressStyle.Point(85).setColor(COLOR_VIOLET)
        )
        val progressStyle = Notification.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(progress)
            .setProgressTrackerIcon(Icon.createWithResource(context, R.drawable.ic_flight_tracker))
            .setProgressSegments(segments)
            .setProgressPoints(points)
        builder
            .setShortCriticalText(content.chipText)
            .addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
            .setStyle(progressStyle)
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
        useMetricUnits: Boolean = true
    ) {
        context.getSystemService(NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, buildLiveNotification(context, flight, destWeather, useMetricUnits))
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }
}
