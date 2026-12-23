package com.skypulse.flighttracker.core.telemetry

import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.LiveFix
import com.skypulse.flighttracker.core.telemetry.providers.HttpFetcher
import com.skypulse.flighttracker.core.telemetry.providers.dblOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Keyless inbound aircraft ("Where is my plane?") delay prediction.
 *
 * Uses `adsb.lol /v2/reg/{reg}` or `/v2/hex/{hex}` (fallback `adsb.fi`) with a 15-minute
 * per-flight throttle, strictly pre-departure (`T-6h .. dep`).
 */
class InboundAircraftTracker(
    private val httpFetcher: HttpFetcher,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val lastCheckedMs = ConcurrentHashMap<String, Long>()

    /**
     * Checks whether the inbound aircraft for [flight] is likely to cause a departure delay.
     * Returns predicted delay in minutes, or `null` if on time, ineligible, or throttled.
     */
    fun checkInboundDelayMinutes(flight: Flight): Int? {
        val now = nowMs()
        val dep = FlightClock.effectiveDeparture(flight)
        // Trigger strictly pre-departure (T-6h .. dep)
        if (flight.cancelled || now > dep || dep - now > SIX_HOURS_MS) return null
        val prevCheck = lastCheckedMs[flight.id] ?: 0L
        if (now - prevCheck < CHECK_INTERVAL_MS) return null

        val reg = flight.displayRegistration.trim().uppercase(Locale.ROOT).takeIf { it.isNotBlank() }
        val hex = flight.icao24Hex?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        if (reg == null && hex == null) return null

        lastCheckedMs[flight.id] = now

        val sample = fetchInboundFix(reg, hex, now) ?: return null
        val inboundEta = FlightClock.computeLiveGreatCircleEtaMs(sample, flight.origin, now) ?: return null
        return predictInboundDelayMinutes(
            inboundArrivalEpochMs = inboundEta,
            turnaroundMinutes = DEFAULT_TURNAROUND_MINUTES,
            scheduledDepartureEpochMs = flight.departureEpochMs,
            postedDelayMinutes = flight.delayMinutes
        )
    }

    private fun fetchInboundFix(reg: String?, hex: String?, now: Long): LiveFix? {
        val urls = buildList {
            if (reg != null) {
                add("https://api.adsb.lol/v2/reg/$reg")
                add("https://opendata.adsb.fi/api/v2/registration/$reg")
            }
            if (hex != null) {
                add("https://api.adsb.lol/v2/hex/$hex")
                add("https://opendata.adsb.fi/api/v2/hex/$hex")
            }
        }
        for (url in urls) {
            val resp = runCatching {
                httpFetcher.execute(url = url, method = "GET", headers = emptyMap(), jsonBody = null)
            }.getOrNull() ?: continue
            if (!resp.isSuccessful) continue
            val ac = runCatching {
                json.parseToJsonElement(resp.body).jsonObject["ac"]?.jsonArray?.firstOrNull() as? JsonObject
            }.getOrNull() ?: continue
            val lat = ac.dblOrNull("lat") ?: continue
            val lon = ac.dblOrNull("lon") ?: continue
            val gs = ac.dblOrNull("gs")?.roundToInt() ?: continue
            val altRaw = ac["alt_baro"]?.jsonPrimitive?.contentOrNull
            val onGround = altRaw.equals("ground", ignoreCase = true)
            if (onGround || gs < 100) continue
            val altFeet = altRaw?.toDoubleOrNull()?.roundToInt() ?: 0
            return LiveFix(
                lat = lat,
                lon = lon,
                altitudeFeet = altFeet,
                speedKnots = gs,
                onGround = false,
                progressPercent = 0,
                atEpochMs = now,
                trackDeg = ac.dblOrNull("track"),
                providerName = "adsb"
            )
        }
        return null
    }

    companion object {
        const val DEFAULT_TURNAROUND_MINUTES = 45
        private const val SIX_HOURS_MS = 6L * 3_600_000L
        private const val CHECK_INTERVAL_MS = 15L * 60_000L
        private const val MIN_DELAY_THRESHOLD_MIN = 15

        /**
         * Pure function: returns predicted delay minutes if `(inboundArrival + turnaround) - scheduledDep`
         * exceeds `max(15m, postedDelayMinutes)`; otherwise `null`.
         */
        fun predictInboundDelayMinutes(
            inboundArrivalEpochMs: Long,
            turnaroundMinutes: Int = DEFAULT_TURNAROUND_MINUTES,
            scheduledDepartureEpochMs: Long,
            postedDelayMinutes: Int = 0
        ): Int? {
            val readyEpochMs = inboundArrivalEpochMs + turnaroundMinutes * 60_000L
            val delayMin = ((readyEpochMs - scheduledDepartureEpochMs) / 60_000L).toInt()
            val threshold = maxOf(MIN_DELAY_THRESHOLD_MIN, postedDelayMinutes)
            return if (delayMin >= threshold && delayMin > postedDelayMinutes) delayMin else null
        }
    }
}
