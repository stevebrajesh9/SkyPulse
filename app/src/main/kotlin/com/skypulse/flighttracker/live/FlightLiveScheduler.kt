package com.skypulse.flighttracker.live

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.skypulse.flighttracker.SkyPulseApplication
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class ScheduledLiveTrigger(
    val flight: Flight,
    val triggerAtMs: Long,
    val startImmediately: Boolean
)

/**
 * Automatically starts the Live Notification 3 hours before a flight's scheduled departure
 * (or immediately if the user adds a flight already inside the T-3h window), and re-arms
 * after device reboots, app updates, or clock/timezone changes.
 *
 * Play-safe dual-layer scheduling (when `SCHEDULE_EXACT_ALARM` is stripped in `playRelease`):
 *  - Lead-buffered inexact `AlarmManager` wake (`T - 3h 10m`) so Doze jitter lands near T-3h.
 *  - Backup `WorkManager` `OneTimeWorkRequest` (already bundled via Glance, zero extra permissions).
 *  - Foreground catch-up on `MainActivity.onStart()` so opening the app inside T-3h pins immediately.
 */
object FlightLiveScheduler {

    const val PRE_DEPARTURE_WINDOW_MS = 3L * 3_600_000L
    const val PLAY_INEXACT_LEAD_BUFFER_MS = 10L * 60_000L
    const val ACTION_TRIGGER_LIVE = "com.skypulse.flighttracker.ACTION_TRIGGER_LIVE_FLIGHT"
    const val EXTRA_FLIGHT_ID = "extra_flight_id"
    private const val REQUEST_CODE = 7709
    private const val WORK_UNIQUE_NAME = "skypulse_live_flight_wake"
    private const val WORK_FLIGHT_ID_KEY = "flight_id"

    /** Pure scheduling calculation (unit-testable without Android framework). */
    fun computeNextTrigger(
        flights: List<Flight>,
        nowMs: Long,
        useExactAlarm: Boolean = true
    ): ScheduledLiveTrigger? {
        val next = flights
            .filter { !it.cancelled && !it.isDemo && FlightClock.effectiveArrival(it) > nowMs }
            .minByOrNull { FlightClock.effectiveDeparture(it) }
            ?: return null
        val rawTriggerAt = FlightClock.effectiveDeparture(next) - PRE_DEPARTURE_WINDOW_MS
        val triggerAt = computeEffectiveWakeTimeMs(rawTriggerAt, useExactAlarm)
        return ScheduledLiveTrigger(
            flight = next,
            triggerAtMs = triggerAt,
            startImmediately = nowMs >= rawTriggerAt || nowMs >= triggerAt
        )
    }

    /** Applies a 10-minute lead buffer on Play-safe inexact alarms to absorb Doze/standby deferral. */
    fun computeEffectiveWakeTimeMs(triggerAtMs: Long, useExactAlarm: Boolean): Long =
        if (useExactAlarm) triggerAtMs else triggerAtMs - PLAY_INEXACT_LEAD_BUFFER_MS

    fun syncSchedule(
        context: Context,
        flights: List<Flight>,
        enabled: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val existing = buildPendingIntent(context, null, PendingIntent.FLAG_NO_CREATE)
        val hasExactDeclared = LiveFlightNotificationManager.hasExactAlarmPermissionDeclared(context)
        val canUseExact = hasExactDeclared && runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)

        if (!enabled) {
            if (existing != null) alarmManager.cancel(existing)
            cancelBackupWork(context)
            return
        }

        val trigger = computeNextTrigger(flights, nowMs, useExactAlarm = canUseExact)
        if (trigger == null) {
            if (existing != null) alarmManager.cancel(existing)
            cancelBackupWork(context)
            return
        }

        if (trigger.startImmediately) {
            if (existing != null) alarmManager.cancel(existing)
            cancelBackupWork(context)
            val activeSession = LiveFlightService.session.value
            val alreadyPinned = activeSession != null && !activeSession.simulating && activeSession.flightId == trigger.flight.id
            if (!alreadyPinned && LiveFlightNotificationManager.areNotificationsEnabled(context)) {
                runCatching {
                    LiveFlightService.startLiveNowBar(context, trigger.flight.id, simulate = false)
                }
            }
            return
        }

        val pi = buildPendingIntent(context, trigger.flight.id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        if (canUseExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerAtMs, pi)
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerAtMs, pi)
                enqueueBackupWork(context, trigger.flight.id, (trigger.triggerAtMs - nowMs).coerceAtLeast(0L))
            }
            cancelBackupWork(context)
        } else {
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerAtMs, pi)
            }
            enqueueBackupWork(context, trigger.flight.id, (trigger.triggerAtMs - nowMs).coerceAtLeast(0L))
        }
    }

    private fun enqueueBackupWork(context: Context, flightId: String, delayMs: Long) {
        runCatching {
            val request = OneTimeWorkRequestBuilder<LiveFlightWakeWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(Data.Builder().putString(WORK_FLIGHT_ID_KEY, flightId).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_UNIQUE_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }

    private fun cancelBackupWork(context: Context) {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK_UNIQUE_NAME) }
    }

    private fun buildPendingIntent(context: Context, flightId: String?, flags: Int): PendingIntent? {
        val intent = Intent(context, LiveFlightTriggerReceiver::class.java).apply {
            action = ACTION_TRIGGER_LIVE
            if (flightId != null) putExtra(EXTRA_FLIGHT_ID, flightId)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            flags or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/** Play-safe backup worker that starts or re-syncs the Live Update notification when Doze defers alarms. */
class LiveFlightWakeWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? SkyPulseApplication ?: return Result.success()
        app.awaitReady()
        val settings = app.repository.settings.value
        val flights = app.repository.flights.value
        if (!settings.autoSyncLiveNotification) return Result.success()
        FlightLiveScheduler.syncSchedule(
            context = applicationContext,
            flights = flights,
            enabled = true
        )
        return Result.success()
    }
}

class LiveFlightTriggerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? SkyPulseApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.awaitReady()
                val settings = app.repository.settings.value
                val flights = app.repository.flights.value
                when (intent?.action) {
                    FlightLiveScheduler.ACTION_TRIGGER_LIVE -> {
                        val flightId = intent.getStringExtra(FlightLiveScheduler.EXTRA_FLIGHT_ID)
                        val target = flights.firstOrNull { it.id == flightId }
                        if (target != null && !target.cancelled && settings.autoSyncLiveNotification &&
                            LiveFlightNotificationManager.areNotificationsEnabled(context)
                        ) {
                            runCatching { LiveFlightService.startLiveNowBar(context, target.id, simulate = false) }
                        } else {
                            FlightLiveScheduler.syncSchedule(context, flights, settings.autoSyncLiveNotification)
                        }
                    }
                    Intent.ACTION_BOOT_COMPLETED,
                    Intent.ACTION_MY_PACKAGE_REPLACED,
                    Intent.ACTION_TIME_CHANGED,
                    Intent.ACTION_TIMEZONE_CHANGED -> {
                        FlightLiveScheduler.syncSchedule(context, flights, settings.autoSyncLiveNotification)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
