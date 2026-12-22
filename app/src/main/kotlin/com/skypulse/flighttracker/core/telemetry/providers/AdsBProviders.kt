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
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory

/** Layer 1 Primary: keyless `adsb.lol` ADS-B Exchange v2 feed (`/v2/callsign`, `/v2/hex`, `/v2/reg`). */
class AdsbLolProvider(
    private val fetcher: HttpFetcher,
    private val baseUrl: String = AppConfig.ADSB_LOL_BASE_URL,
    private val defaultCooldownMs: Long = AppConfig.PROVIDER_DEFAULT_COOLDOWN_MS
) : LiveAdsBProvider {
    override val name: String = "ADSB.lol"

    @Volatile
    private var blockedUntilMs: Long = 0L

    override fun isInCooldown(nowMs: Long): Boolean = nowMs < blockedUntilMs

    override fun cooldownRemainingMs(nowMs: Long): Long = (blockedUntilMs - nowMs).coerceAtLeast(0L)

    override fun fetchPosition(flight: Flight, callsign: String, nowMs: Long): AdsBProviderOutcome {
        if (isInCooldown(nowMs)) {
            return AdsBProviderOutcome.RateLimited(cooldownRemainingMs(nowMs), "$name in cooldown")
        }
        val cleanBase = baseUrl.trimEnd('/')
        val endpoints = buildList {
            if (callsign.isNotBlank()) add("$cleanBase/v2/callsign/${urlEncodeSegment(callsign)}")
            val hex = flight.icao24Hex?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (hex.isNotBlank()) add("$cleanBase/v2/hex/${urlEncodeSegment(hex)}")
            val reg = flight.displayRegistration.trim().uppercase(Locale.ROOT)
            if (reg.isNotBlank()) add("$cleanBase/v2/reg/${urlEncodeSegment(reg)}")
        }
        if (endpoints.isEmpty()) return AdsBProviderOutcome.Miss("No callsign/hex/reg")

        var lastOutcome: AdsBProviderOutcome = AdsBProviderOutcome.Miss("$callsign not visible on $name")
        for (url in endpoints) {
            val resp = try {
                fetcher.execute(
                    url = url,
                    method = "GET",
                    headers = mapOf("User-Agent" to AppConfig.USER_AGENT),
                    jsonBody = null
                )
            } catch (e: Exception) {
                return AdsBProviderOutcome.Error("$name network error: ${e.javaClass.simpleName}")
            }
            if (resp.code == 429) {
                val cooldown = parseRetryAfterMs(resp, defaultCooldownMs)
                blockedUntilMs = nowMs + cooldown
                return AdsBProviderOutcome.RateLimited(cooldown, "$name rate limit hit (HTTP 429)")
            }
            if (!resp.isSuccessful) {
                return AdsBProviderOutcome.Error("$name HTTP ${resp.code}")
            }
            val parsed = parseAdsbExchangeV2(resp.body, name)
            if (parsed != null) return AdsBProviderOutcome.Match(parsed)
            lastOutcome = AdsBProviderOutcome.Miss("$callsign not visible on $name")
        }
        return lastOutcome
    }
}

/** Layer 1 Failover #1: keyless `adsb.fi` ADS-B Exchange v2 feed (throttled <= 1 req/s). */
class AdsbFiProvider(
    private val fetcher: HttpFetcher,
    private val baseUrl: String = AppConfig.ADSB_FI_BASE_URL,
    private val defaultCooldownMs: Long = AppConfig.PROVIDER_DEFAULT_COOLDOWN_MS,
    private val minIntervalMs: Long = AppConfig.ADSB_FI_MIN_INTERVAL_MS,
    private val throttleWait: (Long) -> Unit = { Thread.sleep(it) },
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) : LiveAdsBProvider {
    override val name: String = "adsb.fi"

    @Volatile
    private var blockedUntilMs: Long = 0L

    private val throttleLock = Any()
    private var lastRequestAtMs: Long = 0L

    override fun isInCooldown(nowMs: Long): Boolean = nowMs < blockedUntilMs

    override fun cooldownRemainingMs(nowMs: Long): Long = (blockedUntilMs - nowMs).coerceAtLeast(0L)

    private fun enforceThrottle(nowMs: Long) {
        synchronized(throttleLock) {
            val refNow = maxOf(nowMs, clockMs())
            if (lastRequestAtMs > 0L) {
                val elapsed = refNow - lastRequestAtMs
                if (elapsed in 0 until minIntervalMs) {
                    throttleWait(minIntervalMs - elapsed)
                }
            }
            lastRequestAtMs = maxOf(refNow, clockMs())
        }
    }

    override fun fetchPosition(flight: Flight, callsign: String, nowMs: Long): AdsBProviderOutcome {
        if (isInCooldown(nowMs)) {
            return AdsBProviderOutcome.RateLimited(cooldownRemainingMs(nowMs), "$name in cooldown")
        }
        if (callsign.isBlank()) return AdsBProviderOutcome.Miss("No callsign")
        enforceThrottle(nowMs)

        val cleanBase = baseUrl.trimEnd('/')
        val url = "$cleanBase/v2/callsign/${urlEncodeSegment(callsign)}"
        val resp = try {
            fetcher.execute(
                url = url,
                method = "GET",
                headers = mapOf("User-Agent" to AppConfig.USER_AGENT),
                jsonBody = null
            )
        } catch (e: Exception) {
            return AdsBProviderOutcome.Error("$name network error: ${e.javaClass.simpleName}")
        }
        if (resp.code == 429) {
            val cooldown = parseRetryAfterMs(resp, defaultCooldownMs)
            blockedUntilMs = nowMs + cooldown
            return AdsBProviderOutcome.RateLimited(cooldown, "$name rate limit hit (HTTP 429)")
        }
        if (!resp.isSuccessful) {
            return AdsBProviderOutcome.Error("$name HTTP ${resp.code}")
        }
        val parsed = parseAdsbExchangeV2(resp.body, name)
        return if (parsed != null) {
            AdsBProviderOutcome.Match(parsed)
        } else {
            AdsBProviderOutcome.Miss("$callsign not visible on $name")
        }
    }
}

/** Layer 1 Secondary Failover #2: OpenSky Network anonymous `/api/states/all` bounding-box feed. */
class OpenSkyAdsBProvider(
    private val fetcher: HttpFetcher,
    private val baseUrl: String = AppConfig.OPENSKY_STATES_URL,
    private val defaultCooldownMs: Long = AppConfig.OPENSKY_DEFAULT_COOLDOWN_MS
) : LiveAdsBProvider {
    override val name: String = "OpenSky"

    @Volatile
    private var blockedUntilMs: Long = 0L

    override fun isInCooldown(nowMs: Long): Boolean = nowMs < blockedUntilMs

    override fun cooldownRemainingMs(nowMs: Long): Long = (blockedUntilMs - nowMs).coerceAtLeast(0L)

    override fun fetchPosition(flight: Flight, callsign: String, nowMs: Long): AdsBProviderOutcome {
        if (isInCooldown(nowMs)) {
            return AdsBProviderOutcome.RateLimited(cooldownRemainingMs(nowMs), "$name quota reached")
        }
        val rawNumber = flight.flightNumber.replace(" ", "").uppercase(Locale.ROOT)
        val (centerLat, centerLon) = expectedPosition(flight, nowMs)
        val boxes = searchBoxes(centerLat, centerLon, HALF_BOX_DEG)

        var matched: JsonArray? = null
        for (box in boxes) {
            val url = baseUrl.toHttpUrl().newBuilder()
                .addQueryParameter("lamin", box.latMin.toString())
                .addQueryParameter("lamax", box.latMax.toString())
                .addQueryParameter("lomin", box.lonMin.toString())
                .addQueryParameter("lomax", box.lonMax.toString())
                .build()
                .toString()

            val resp = try {
                fetcher.execute(
                    url = url,
                    method = "GET",
                    headers = mapOf("User-Agent" to AppConfig.USER_AGENT),
                    jsonBody = null
                )
            } catch (e: Exception) {
                return AdsBProviderOutcome.Error("$name network error: ${e.javaClass.simpleName}")
            }

            if (resp.code == 429) {
                val cooldown = parseRetryAfterMs(resp, defaultCooldownMs)
                blockedUntilMs = nowMs + cooldown
                return AdsBProviderOutcome.RateLimited(cooldown, "Radar rate limit hit. Pausing lookups briefly.")
            }
            if (!resp.isSuccessful) {
                return AdsBProviderOutcome.Error("OpenSky HTTP ${resp.code}")
            }
            val root = runCatching { telemetryJson.parseToJsonElement(resp.body).jsonObject }.getOrNull()
                ?: return AdsBProviderOutcome.Error("OpenSky invalid JSON")
            val states = root["states"] as? JsonArray ?: JsonArray(emptyList())
            matched = states.firstOrNull { entry ->
                val arr = entry as? JsonArray ?: return@firstOrNull false
                if (arr.size < 10) return@firstOrNull false
                val cs = (arr[1] as? JsonPrimitive)?.contentOrNull?.trim()?.uppercase(Locale.ROOT).orEmpty()
                cs == callsign || cs == rawNumber
            } as? JsonArray
            if (matched != null) break
        }

        if (matched == null) {
            return AdsBProviderOutcome.Miss("$callsign is not visible on live radar right now.")
        }

        val lon = (matched[5] as? JsonPrimitive)?.doubleOrNull
        val lat = (matched[6] as? JsonPrimitive)?.doubleOrNull
        if (lat == null || lon == null) {
            return AdsBProviderOutcome.Miss("$callsign found, waiting for GPS fix.")
        }
        val hex = (matched[0] as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotBlank() }
        val altMeters = (matched.getOrNull(13) as? JsonPrimitive)?.doubleOrNull
            ?: (matched[7] as? JsonPrimitive)?.doubleOrNull ?: 0.0
        val onGround = (matched[8] as? JsonPrimitive)?.contentOrNull == "true"
        val velocity = (matched[9] as? JsonPrimitive)?.doubleOrNull ?: 0.0
        val trackDeg = (matched.getOrNull(10) as? JsonPrimitive)?.doubleOrNull
        val altFeet = (altMeters * 3.28084).roundToInt().coerceAtLeast(0)
        val knots = (velocity * 1.94384).roundToInt().coerceAtLeast(0)

        return AdsBProviderOutcome.Match(
            AdsBPositionSample(
                lat = lat,
                lon = lon,
                altitudeFeet = if (onGround) 0 else altFeet,
                speedKnots = knots,
                onGround = onGround,
                trackDeg = trackDeg,
                icao24Hex = hex,
                callsign = callsign,
                providerName = name
            )
        )
    }

    private data class Box(val latMin: Double, val latMax: Double, val lonMin: Double, val lonMax: Double)

    private fun expectedPosition(flight: Flight, now: Long): Pair<Double, Double> {
        val last = flight.live?.takeIf { now - it.atEpochMs < AppConfig.LIVE_POSITION_STALE_MS }
        if (last != null) return last.lat to last.lon
        val frac = FlightClock.timeProgress(flight, now) / 100.0
        return AirportDirectory.interpolateGreatCircle(flight.origin, flight.destination, frac)
    }

    private fun searchBoxes(lat: Double, lon: Double, half: Double): List<Box> {
        val latMin = (lat - half).coerceAtLeast(-85.0)
        val latMax = (lat + half).coerceAtMost(85.0)
        val widest = maxOf(abs(latMin), abs(latMax)).coerceAtMost(80.0)
        val lonHalf = (half / cos(Math.toRadians(widest))).coerceAtMost(60.0)
        val lonMin = lon - lonHalf
        val lonMax = lon + lonHalf
        return when {
            lonMin < -180.0 -> listOf(Box(latMin, latMax, -180.0, lonMax), Box(latMin, latMax, lonMin + 360.0, 180.0))
            lonMax > 180.0 -> listOf(Box(latMin, latMax, lonMin, 180.0), Box(latMin, latMax, -180.0, lonMax - 360.0))
            else -> listOf(Box(latMin, latMax, lonMin, lonMax))
        }
    }

    private companion object {
        const val HALF_BOX_DEG = 12.0
    }
}

// ------------------------------------------------------------------ Layer 2 Implementations
