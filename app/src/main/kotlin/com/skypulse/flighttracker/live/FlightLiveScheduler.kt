package com.skypulse.flighttracker.live

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.skypulse.flighttracker.SkyPulseApplication
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class ScheduledLiveTrigger(
    val flight: Flight,
    val triggerAtMs: Long,
    val startImmediately: Boolean
)

/**
 * Automatically starts the Live Notification 3 hours before a flight's scheduled departure
 * (or immediately if the user adds a flight already inside the T-3h window), and re-arms
 * after device reboots.
 */
object FlightLiveScheduler {

    const val PRE_DEPARTURE_WINDOW_MS = 3L * 3_600_000L
    const val ACTION_TRIGGER_LIVE = "com.skypulse.flighttracker.ACTION_TRIGGER_LIVE_FLIGHT"
    const val EXTRA_FLIGHT_ID = "extra_flight_id"
    private const val REQUEST_CODE = 7709

    /** Pure scheduling calculation (unit-testable without Android framework). */
    fun computeNextTrigger(flights: List<Flight>, nowMs: Long): ScheduledLiveTrigger? {
        val next = flights
            .filter { !it.cancelled && !it.isDemo && FlightClock.effectiveArrival(it) > nowMs }
            .minByOrNull { FlightClock.effectiveDeparture(it) }
            ?: return null
        val triggerAt = FlightClock.effectiveDeparture(next) - PRE_DEPARTURE_WINDOW_MS
        return ScheduledLiveTrigger(
            flight = next,
            triggerAtMs = triggerAt,
            startImmediately = nowMs >= triggerAt
        )
    }

    fun syncSchedule(
        context: Context,
        flights: List<Flight>,
        enabled: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val existing = buildPendingIntent(context, null, PendingIntent.FLAG_NO_CREATE)
        if (!enabled) {
            if (existing != null) alarmManager.cancel(existing)
            return
        }

        val trigger = computeNextTrigger(flights, nowMs)
        if (trigger == null) {
            if (existing != null) alarmManager.cancel(existing)
            return
        }

        if (trigger.startImmediately) {
            if (existing != null) alarmManager.cancel(existing)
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
        if (LiveFlightNotificationManager.hasExactAlarmPermissionDeclared(context) && alarmManager.canScheduleExactAlarms()) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerAtMs, pi)
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerAtMs, pi)
            }
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerAtMs, pi)
        }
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
                    Intent.ACTION_BOOT_COMPLETED -> {
                        FlightLiveScheduler.syncSchedule(context, flights, settings.autoSyncLiveNotification)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
