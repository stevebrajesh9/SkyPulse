package com.skypulse.flighttracker.feature.live.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.core.content.ContextCompat
import com.skypulse.flighttracker.app.MainActivity
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.AppLanguageManager
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.feature.live.service.LiveFlightService

/**
 * Builds Flighty-inspired, phase-aware Live Flight status notifications:
 *  - Android 16+ (API 36+): Promoted Ongoing ("Live Update") notifications using
 *    `Notification.ProgressStyle` with flown/remaining segments, milestone points,
 *    plane tracker icon, <=7-char status chip, `CATEGORY_TRANSPORT`, and
 *    `android.requestPromotedOngoing` for Live Updates / Samsung Now Bar.
 *  - Android 14–15 (API 34–35): Standard ongoing notification with matching
 *    phase-aware title, `BigTextStyle` body, and `setProgress(...)`.
 *
 * Mini-banner info pills (Gate / Terminal / ETA / Belt, <= 3 items) render as a concise
 * `setSubText` line only when non-empty — they never touch the promoted-ongoing contract.
 *
 * Strict anti-clutter rules:
 *  - Zero generic filler strings ("Live tracking active", "Tap to open").
 *  - Zero empty/placeholder tokens ("Gate —", "T--", "Seat N/A", "0 kt", "0 ft", "TBD").
 *  - Max 2 action buttons (`Refresh` and `Stop`); tapping the body opens the flight directly.
 *
 * This object is the public facade; pure content math lives in
 * [LiveNotificationContentBuilder], localized rendering in [LiveNotificationLocalizedContentBuilder],
 * API 36 styling in [LiveNotificationPromotedStyle], and capability checks in
 * [LiveNotificationDiagnostics].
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
        val minsOut = ((depMs - nowMs) / LiveNotificationContentBuilder.MINUTE_MS).toInt()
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
        val minsOut = ((depMs - nowMs) / LiveNotificationContentBuilder.MINUTE_MS).toInt()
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
            .setColor(LiveNotificationContentBuilder.COLOR_EMERALD)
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
        val content = LiveNotificationLocalizedContentBuilder.buildLocalizedNotificationContent(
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

        // Compact mini-banner info pill (Gate / Terminal / ETA / Belt): set ONLY when non-empty
        // and <= 34 chars; never alters the promoted-ongoing contract below.
        LiveNotificationContentBuilder.formatBannerLine(content.miniBanners)?.let { builder.setSubText(it) }

        if (Build.VERSION.SDK_INT >= 36) {
            LiveNotificationPromotedStyle.apply(context, builder, flight, content)
        } else {
            builder
                .setStyle(Notification.BigTextStyle().bigText(content.expandedText))
                .setProgress(100, content.progressPercent, false)
        }

        renderAppBadge(context)?.let { builder.setLargeIcon(it) }
        return builder.build()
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

    // ---- Facade delegates (signatures preserved for callers & tests) ----

    fun phaseFor(status: FlightStatus): NotificationPhase =
        LiveNotificationContentBuilder.phaseFor(status)

    fun compactStatusChip(flight: Flight): String =
        LiveNotificationContentBuilder.compactStatusChip(flight)

    fun buildNotificationContent(
        flight: Flight,
        destWeather: AirportWeather? = null,
        useMetricUnits: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
        use24HourClock: Boolean = true,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): LiveNotificationContent = LiveNotificationContentBuilder.buildNotificationContent(
        flight, destWeather, useMetricUnits, nowMs, use24HourClock, leadHours
    )

    internal fun computeNotificationProgress(
        flight: Flight,
        effectiveDepMs: Long = FlightClock.effectiveDeparture(flight),
        nowMs: Long = System.currentTimeMillis(),
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): Int = LiveNotificationContentBuilder.computeNotificationProgress(flight, effectiveDepMs, nowMs, leadHours)

    fun signature(
        flight: Flight,
        destWeather: AirportWeather? = null,
        useMetricUnits: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
        use24HourClock: Boolean = true,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): String = LiveNotificationContentBuilder.signature(
        flight, destWeather, useMetricUnits, nowMs, use24HourClock, leadHours
    )

    fun shouldNotify(previousSignature: String?, nextSignature: String): Boolean =
        LiveNotificationContentBuilder.shouldNotify(previousSignature, nextSignature)

    fun isSamsungDevice(): Boolean = LiveNotificationDiagnostics.isSamsungDevice()

    fun supportsPromotedLiveUpdates(): Boolean = LiveNotificationDiagnostics.supportsPromotedLiveUpdates()

    fun canPostPromoted(context: Context): Boolean = LiveNotificationDiagnostics.canPostPromoted(context)

    fun areNotificationsEnabled(context: Context): Boolean = LiveNotificationDiagnostics.areNotificationsEnabled(context)

    fun hasExactAlarmPermissionDeclared(context: Context): Boolean =
        LiveNotificationDiagnostics.hasExactAlarmPermissionDeclared(context)

    fun canScheduleExactAlarms(context: Context): Boolean = LiveNotificationDiagnostics.canScheduleExactAlarms(context)

    fun isOneUiThirdPartyNowBarEnabled(context: Context): Boolean? =
        LiveNotificationDiagnostics.isOneUiThirdPartyNowBarEnabled(context)

    fun hasValidPromotableStructure(context: Context, sampleFlight: Flight?): Boolean =
        LiveNotificationDiagnostics.hasValidPromotableStructure(context, sampleFlight)

    fun isIgnoringBatteryOptimizations(context: Context): Boolean =
        LiveNotificationDiagnostics.isIgnoringBatteryOptimizations(context)

    fun openAppNotificationSettings(context: Context) = LiveNotificationDiagnostics.openAppNotificationSettings(context)

    fun openLiveNotificationSettings(context: Context) = LiveNotificationDiagnostics.openLiveNotificationSettings(context)

    fun openDeveloperOptions(context: Context) = LiveNotificationDiagnostics.openDeveloperOptions(context)

    fun openExactAlarmSettings(context: Context) = LiveNotificationDiagnostics.openExactAlarmSettings(context)

    fun openBatterySettings(context: Context) = LiveNotificationDiagnostics.openBatterySettings(context)
}