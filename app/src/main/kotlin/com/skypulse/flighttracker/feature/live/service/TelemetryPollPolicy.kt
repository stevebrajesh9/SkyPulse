package com.skypulse.flighttracker.feature.live.service

import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock

/**
 * Quota-smart tiered polling plan for an active live flight:
 * keeps an entire 10-hour flight to ~8–12 AirLabs calls (~80–120 flights/month on the free 1,000 tier)
 * while still refreshing airborne GPS/altitude/speed every 10 min via free OpenSky ADS-B.
 */
data class TelemetryPollCadence(
    val airLabsIntervalMs: Long,
    val freeRadarIntervalMs: Long?
)

object TelemetryPollPolicy {
    private const val MIN = 60_000L
    private const val HOUR = 60 * MIN

    fun cadenceFor(
        flight: Flight,
        nowMs: Long,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): TelemetryPollCadence? {
        if (flight.cancelled) return null
        val dep = FlightClock.effectiveDeparture(flight)
        val arr = FlightClock.effectiveArrival(flight)
        val safeLeadHours = AppSettings.coerceLeadHours(leadHours)
        if (nowMs < dep - safeLeadHours * HOUR || nowMs > arr + 30 * MIN) return null

        return when {
            // T-24h to T-6h: quota-safe early delay/schedule check every 2h
            nowMs < dep - 6 * HOUR -> TelemetryPollCadence(airLabsIntervalMs = 120 * MIN, freeRadarIntervalMs = null)
            // T-6h to T-3h: early gate/delay check every 60m
            nowMs < dep - 3 * HOUR -> TelemetryPollCadence(airLabsIntervalMs = 60 * MIN, freeRadarIntervalMs = null)
            // T-3h to T-1h: gate/terminal/delay check every 30m
            nowMs < dep - 1 * HOUR -> TelemetryPollCadence(airLabsIntervalMs = 30 * MIN, freeRadarIntervalMs = null)
            // T-1h to T+15m: boarding & departure window every 15m
            nowMs <= dep + 15 * MIN -> TelemetryPollCadence(airLabsIntervalMs = 15 * MIN, freeRadarIntervalMs = 10 * MIN)
            // Final approach & baggage belt window (Arr-45m to Arr+30m): every 15m
            nowMs >= arr - 45 * MIN -> TelemetryPollCadence(airLabsIntervalMs = 15 * MIN, freeRadarIntervalMs = 10 * MIN)
            // Mid-flight cruise: free OpenSky GPS every 10m + AirLabs ETA check once per hour
            else -> TelemetryPollCadence(airLabsIntervalMs = 60 * MIN, freeRadarIntervalMs = 10 * MIN)
        }
    }
}