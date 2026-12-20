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
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import com.skypulse.flighttracker.model.FlightStatus

/**
 * Builds Live Flight status notifications:
 *  - On Android 16+ (API 36+): Promoted Ongoing ("Live Update") notifications using
 *    `Notification.ProgressStyle` with timestamp anchors (`setWhen` / `setShowWhen`),
 *    `CATEGORY_TRANSPORT`, and `hasPromotableCharacteristics()` for Live Updates / Samsung Now Bar.
 *  - On Android 14–15 (API 34–35): Standard ongoing `Notification.Builder` with `setProgress(...)`.
 */
object LiveFlightNotificationManager {

    const val CHANNEL_ID = "skypulse_live_flight_updates"
    const val NOTIFICATION_ID = 7701

    private const val OPEN_REQUEST = 101
    private const val STOP_REQUEST = 102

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

    fun signature(flight: Flight): String =
        "${flight.status}|${flight.progressPercent}|${flight.compactNowBarText}|${flight.formattedTimeRemaining}|${flight.gate}|${flight.delayMinutes}"

    fun buildLiveNotification(context: Context, flight: Flight): Notification {
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_FLIGHT_ID, flight.id)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context, OPEN_REQUEST, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(context, LiveFlightService::class.java).apply { action = LiveFlightService.ACTION_STOP }
        val stopPendingIntent = PendingIntent.getService(
            context, STOP_REQUEST, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val accentColor = when {
            !flight.isOnTime -> 0xFFFF453A.toInt() // coral red for delayed/cancelled
            flight.status == FlightStatus.LANDED -> 0xFF0A84FF.toInt() // sky blue
            else -> 0xFF30D158.toInt() // emerald for on time
        }

        val title = "${flight.origin.iata} → ${flight.destination.iata} • ${flight.status.label}"
        val detailLine = buildString {
            append(flight.flightNumber)
            if (flight.gate.isNotBlank()) append(" • Gate ${flight.gate}")
            append(" • Arr ${flight.arrivalTime}")
            if (flight.altitudeFeet > 0) append(" • ${flight.altitudeFeet / 1000}k ft")
        }

        val targetWhen = when (flight.status) {
            FlightStatus.SCHEDULED, FlightStatus.BOARDING, FlightStatus.DELAYED ->
                FlightClock.effectiveDeparture(flight)
            else ->
                FlightClock.effectiveArrival(flight)
        }

        val builder = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_flight_small)
            .setContentTitle(title)
            .setContentText(detailLine)
            .setSubText(flight.formattedTimeRemaining)
            .setWhen(targetWhen)
            .setShowWhen(true)
            .setColor(accentColor)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setContentIntent(contentPendingIntent)
            .addAction(Notification.Action.Builder(null, "End Live", stopPendingIntent).build())

        if (Build.VERSION.SDK_INT >= 36) {
            applyPromotedProgressStyleApi36(context, builder, flight, accentColor)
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
        accentColor: Int
    ) {
        val progressStyle = Notification.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(flight.progressPercent.coerceIn(0, 100))
            .setProgressTrackerIcon(Icon.createWithResource(context, R.drawable.ic_flight_tracker))
            .setProgressSegments(
                listOf(
                    Notification.ProgressStyle.Segment(15).setColor(0xFF0A84FF.toInt()),
                    Notification.ProgressStyle.Segment(70).setColor(accentColor),
                    Notification.ProgressStyle.Segment(15).setColor(0xFFBF5AF2.toInt())
                )
            )
            .setProgressPoints(
                listOf(
                    Notification.ProgressStyle.Point(15).setColor(0xFF0A84FF.toInt()),
                    Notification.ProgressStyle.Point(85).setColor(0xFFBF5AF2.toInt())
                )
            )
        builder
            .setShortCriticalText(flight.compactNowBarText)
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

    fun post(context: Context, flight: Flight) {
        context.getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, buildLiveNotification(context, flight))
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }
}
