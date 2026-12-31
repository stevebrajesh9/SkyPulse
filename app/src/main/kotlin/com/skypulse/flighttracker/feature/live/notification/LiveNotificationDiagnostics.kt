package com.skypulse.flighttracker.feature.live.notification

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationManagerCompat
import com.skypulse.flighttracker.core.config.OsCompatPolicy
import com.skypulse.flighttracker.core.model.flight.Flight

/**
 * Pure capability checks & settings-page shortcuts for the Live Update / Now Bar diagnostics:
 * promoted-update eligibility, exact-alarm declaration, One UI third-party Now Bar toggle,
 * battery optimization, and the deep links opened from Settings → Auto Live Updates.
 */
internal object LiveNotificationDiagnostics {

    fun isSamsungDevice(): Boolean = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    fun supportsPromotedLiveUpdates(): Boolean =
        OsCompatPolicy.supportsPromotedLiveUpdates(Build.VERSION.SDK_INT)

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
            hasPromotableCharacteristicsApi36(LiveFlightNotificationManager.buildLiveNotification(context, sampleFlight))
        }.getOrDefault(false)
    }

    @RequiresApi(36)
    private fun hasPromotableCharacteristicsApi36(notification: Notification): Boolean =
        LiveNotificationPromotedStyle.hasPromotableCharacteristics(notification)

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
}