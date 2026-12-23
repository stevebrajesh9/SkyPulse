package com.skypulse.flighttracker.core.telemetry.providers

import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.core.model.flight.AircraftMetadata
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.LiveFix
import com.skypulse.flighttracker.core.model.flight.RouteMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

// ------------------------------------------------------------------ Shared HTTP & Result Models

data class HttpResponseData(
    val code: Int,
    val body: String,
    val headers: Map<String, String> = emptyMap()
) {
    val isSuccessful: Boolean get() = code in 200..299
    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
}

fun interface HttpFetcher {
    fun execute(
        url: String,
        method: String,
        headers: Map<String, String>,
        jsonBody: String?
    ): HttpResponseData
}

class OkHttpFetcher(private val client: OkHttpClient) : HttpFetcher {
    override fun execute(
        url: String,
        method: String,
        headers: Map<String, String>,
        jsonBody: String?
    ): HttpResponseData {
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) -> builder.header(k, v) }
        if (method.equals("POST", ignoreCase = true)) {
            val payload = (jsonBody ?: "{}").toRequestBody("application/json; charset=utf-8".toMediaType())
            builder.post(payload)
        } else {
            builder.get()
        }
        client.newCall(builder.build()).execute().use { resp ->
            val headerMap = LinkedHashMap<String, String>()
            for (i in 0 until resp.headers.size) {
                headerMap[resp.headers.name(i)] = resp.headers.value(i)
            }
            return HttpResponseData(
                code = resp.code,
                body = resp.body?.string().orEmpty(),
                headers = headerMap
            )
        }
    }
}

data class LiveTelemetrySyncResult(
    val updatedFlight: Flight,
    val message: String,
    val liveMatchFound: Boolean
)

data class AirLabsQuotaSnapshot(
    val monthlyLimit: Int? = null,
    val remaining: Int? = null
)

/** A live flight returned by AirLabs search (by flight number or by route + date). */
data class FlightSearchCandidate(
    val flightNumber: String,
    val airlineCode: String,
    val airlineName: String,
    val origin: Airport,
    val destination: Airport,
    val date: LocalDate,
    val departureLocal: LocalTime,
    val arrivalLocal: LocalTime?,
    val terminal: String = "",
    val gate: String = "",
    val arrivalTerminal: String = "",
    val arrivalGate: String = "",
    val baggageBelt: String = "",
    val aircraftType: String = "",
    val durationMinutes: Int = 0,
    val delayMinutes: Int = 0,
    val statusLabel: String = "Scheduled",
    val csFlightIata: String = "",
    val csAirlineIata: String = "",
    val codeshareFlights: List<String> = emptyList(),
    val hasScheduleTimes: Boolean = true
)

// ------------------------------------------------------------------ Modular Provider Interfaces

data class AdsBPositionSample(
    val lat: Double,
    val lon: Double,
    val altitudeFeet: Int,
    val speedKnots: Int,
    val onGround: Boolean,
    val trackDeg: Double? = null,
    val icao24Hex: String? = null,
    val registration: String? = null,
    val aircraftType: String? = null,
    val callsign: String? = null,
    val providerName: String
)

sealed interface AdsBProviderOutcome {
    data class Match(val sample: AdsBPositionSample) : AdsBProviderOutcome
    data class Miss(val reason: String) : AdsBProviderOutcome
    data class RateLimited(val retryAfterMs: Long, val reason: String) : AdsBProviderOutcome
    data class Error(val reason: String) : AdsBProviderOutcome
}

/** Layer 1: Keyless live airborne ADS-B provider interface with per-provider HTTP 429 cooldown. */
interface LiveAdsBProvider {
    val name: String
    fun isInCooldown(nowMs: Long): Boolean
    fun cooldownRemainingMs(nowMs: Long): Long
    fun fetchPosition(flight: Flight, callsign: String, nowMs: Long): AdsBProviderOutcome
}

/** Layer 2: Keyless route & aircraft metadata provider interface. */
interface MetadataProvider {
    val name: String
    fun isInCooldown(nowMs: Long): Boolean
    fun fetchRoute(callsign: String, flightNumber: String, nowMs: Long): RouteMetadata?
    fun fetchAircraft(icao24Hex: String?, registration: String?, nowMs: Long): AircraftMetadata?
}

/** Layer 3: Keyless airport METAR weather provider interface. */
interface WeatherProvider {
    val name: String
    fun isInCooldown(nowMs: Long): Boolean
    fun fetchWeatherForAirports(airports: List<Airport>, nowMs: Long): Map<String, AirportWeather>
}

// ------------------------------------------------------------------ Layer 1 Implementations

internal val telemetryJson = Json { ignoreUnknownKeys = true }

internal fun JsonObject.strOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotBlank() && it != "null" }

internal fun JsonObject.dblOrNull(key: String): Double? =
    (this[key] as? JsonPrimitive)?.doubleOrNull

internal fun JsonObject.intOrNull(key: String): Int? =
    (this[key] as? JsonPrimitive)?.intOrNull

internal fun JsonObject.longOrNull(key: String): Long? =
    (this[key] as? JsonPrimitive)?.longOrNull

internal fun parseRetryAfterMs(resp: HttpResponseData, defaultMs: Long): Long {
    val header = resp.header("X-Rate-Limit-Retry-After-Seconds") ?: resp.header("Retry-After")
    val secs = header?.trim()?.toLongOrNull()?.takeIf { it > 0L }
    return if (secs != null) secs * 1_000L else defaultMs
}

internal fun urlEncodeSegment(raw: String): String =
    URLEncoder.encode(raw.trim(), Charsets.UTF_8.name()).replace("+", "%20")

/**
 * Shared ADS-B Exchange v2 JSON parser used by both `adsb.lol` and `adsb.fi`.
 * Parses `lat`, `lon`, `alt_baro`/`alt_geom` (including string `"ground"`), `gs` (knots),
 * `track`, `r` (registration), `t` (ICAO type), `hex`, and `flight` (callsign).
 */
internal fun parseAdsbExchangeV2(body: String, providerName: String): AdsBPositionSample? {
    val root = runCatching { telemetryJson.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
    val aircraftList = root["ac"] as? JsonArray ?: return null
    for (entry in aircraftList) {
        val obj = entry as? JsonObject ?: continue
        val lat = obj.dblOrNull("lat") ?: continue
        val lon = obj.dblOrNull("lon") ?: continue

        val altBaroPrim = obj["alt_baro"] as? JsonPrimitive
        val altBaroStr = altBaroPrim?.contentOrNull?.trim()
        val altBaroNum = altBaroPrim?.doubleOrNull
        val altGeomNum = obj.dblOrNull("alt_geom")

        val onGround: Boolean
        val altitudeFeet: Int
        when {
            altBaroStr.equals("ground", ignoreCase = true) -> {
                onGround = true
                altitudeFeet = 0
            }
            altBaroNum != null -> {
                val ft = altBaroNum.roundToInt()
                onGround = ft <= 0
                altitudeFeet = ft.coerceAtLeast(0)
            }
            altGeomNum != null -> {
                val ft = altGeomNum.roundToInt()
                onGround = ft <= 0
                altitudeFeet = ft.coerceAtLeast(0)
            }
            else -> {
                onGround = true
                altitudeFeet = 0
            }
        }

        val speedKnots = (obj.dblOrNull("gs") ?: 0.0).roundToInt().coerceAtLeast(0)
        val trackDeg = obj.dblOrNull("track")
        val hex = obj.strOrNull("hex")?.lowercase(Locale.ROOT)
        val reg = obj.strOrNull("r")?.uppercase(Locale.ROOT)
        val type = obj.strOrNull("t")?.uppercase(Locale.ROOT)
        val cs = obj.strOrNull("flight")?.uppercase(Locale.ROOT)

        return AdsBPositionSample(
            lat = lat,
            lon = lon,
            altitudeFeet = altitudeFeet,
            speedKnots = speedKnots,
            onGround = onGround,
            trackDeg = trackDeg,
            icao24Hex = hex,
            registration = reg,
            aircraftType = type,
            callsign = cs,
            providerName = providerName
        )
    }
    return null
}
