package com.skypulse.flighttracker.data

import com.skypulse.flighttracker.config.AppConfig
import com.skypulse.flighttracker.model.AircraftMetadata
import com.skypulse.flighttracker.model.Airport
import com.skypulse.flighttracker.model.AirportWeather
import com.skypulse.flighttracker.model.AppSettings
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import com.skypulse.flighttracker.model.LiveFix
import com.skypulse.flighttracker.model.RouteMetadata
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
    val statusLabel: String = "Scheduled"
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

private val telemetryJson = Json { ignoreUnknownKeys = true }

private fun JsonObject.strOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotBlank() && it != "null" }

private fun JsonObject.dblOrNull(key: String): Double? =
    (this[key] as? JsonPrimitive)?.doubleOrNull

private fun JsonObject.intOrNull(key: String): Int? =
    (this[key] as? JsonPrimitive)?.intOrNull

private fun JsonObject.longOrNull(key: String): Long? =
    (this[key] as? JsonPrimitive)?.longOrNull

private fun parseRetryAfterMs(resp: HttpResponseData, defaultMs: Long): Long {
    val header = resp.header("X-Rate-Limit-Retry-After-Seconds") ?: resp.header("Retry-After")
    val secs = header?.trim()?.toLongOrNull()?.takeIf { it > 0L }
    return if (secs != null) secs * 1_000L else defaultMs
}

private fun urlEncodeSegment(raw: String): String =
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

/** Layer 2 Primary: keyless `ADSBdb` route (`/v0/callsign/{callsign}`) and aircraft (`/v0/aircraft/{hex_or_reg}`). */
class AdsbDbMetadataProvider(
    private val fetcher: HttpFetcher,
    private val baseUrl: String = AppConfig.ADSBDB_BASE_URL,
    private val defaultCooldownMs: Long = AppConfig.PROVIDER_DEFAULT_COOLDOWN_MS
) : MetadataProvider {
    override val name: String = "ADSBdb"

    @Volatile
    private var blockedUntilMs: Long = 0L

    override fun isInCooldown(nowMs: Long): Boolean = nowMs < blockedUntilMs

    override fun fetchRoute(callsign: String, flightNumber: String, nowMs: Long): RouteMetadata? {
        if (isInCooldown(nowMs) || callsign.isBlank()) return null
        val url = "${baseUrl.trimEnd('/')}/callsign/${urlEncodeSegment(callsign)}"
        val resp = runCatching {
            fetcher.execute(url, "GET", mapOf("User-Agent" to AppConfig.USER_AGENT), null)
        }.getOrNull() ?: return null

        if (resp.code == 429) {
            blockedUntilMs = nowMs + parseRetryAfterMs(resp, defaultCooldownMs)
            return null
        }
        if (!resp.isSuccessful) return null
        return parseRouteResponse(resp.body, callsign, flightNumber)
    }

    override fun fetchAircraft(icao24Hex: String?, registration: String?, nowMs: Long): AircraftMetadata? {
        if (isInCooldown(nowMs)) return null
        val lookupKey = icao24Hex?.trim()?.takeIf { it.isNotBlank() }
            ?: registration?.trim()?.takeIf { it.isNotBlank() }
            ?: return null
        val url = "${baseUrl.trimEnd('/')}/aircraft/${urlEncodeSegment(lookupKey)}"
        val resp = runCatching {
            fetcher.execute(url, "GET", mapOf("User-Agent" to AppConfig.USER_AGENT), null)
        }.getOrNull() ?: return null

        if (resp.code == 429) {
            blockedUntilMs = nowMs + parseRetryAfterMs(resp, defaultCooldownMs)
            return null
        }
        if (!resp.isSuccessful) return null
        return parseAircraftResponse(resp.body)
    }

    internal fun parseRouteResponse(body: String, callsign: String, flightNumber: String): RouteMetadata? {
        val root = runCatching { telemetryJson.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val responseObj = root["response"] as? JsonObject ?: return null
        val route = responseObj["flightroute"] as? JsonObject ?: return null
        val originObj = route["origin"] as? JsonObject ?: return null
        val destObj = route["destination"] as? JsonObject ?: return null

        val originIcao = originObj.strOrNull("icao_code")
        val destIcao = destObj.strOrNull("icao_code")
        val originIata = originObj.strOrNull("iata_code")
            ?: AirlineDirectory.airportIataForIcao(originIcao)
            ?: return null
        val destIata = destObj.strOrNull("iata_code")
            ?: AirlineDirectory.airportIataForIcao(destIcao)
            ?: return null

        val airlineObj = route["airline"] as? JsonObject
        val normalized = FlightFactory.normalizeFlightNumber(flightNumber) ?: flightNumber.trim().uppercase(Locale.ROOT)
        val airlineCode = airlineObj?.strOrNull("iata")
            ?: normalized.substringBefore(' ').take(2)
        val airlineName = airlineObj?.strOrNull("name")
            ?: AirlineDirectory.airlineNameFor(airlineCode)
            ?: AirportDirectory.airlineNameFor(airlineCode)

        return RouteMetadata(
            callsign = route.strOrNull("callsign_icao") ?: route.strOrNull("callsign") ?: callsign,
            flightNumber = normalized,
            airlineCode = airlineCode.uppercase(Locale.ROOT),
            airlineName = airlineName,
            originIata = originIata.uppercase(Locale.ROOT),
            destinationIata = destIata.uppercase(Locale.ROOT),
            originIcao = originIcao?.uppercase(Locale.ROOT),
            destinationIcao = destIcao?.uppercase(Locale.ROOT),
            source = name
        )
    }

    internal fun parseAircraftResponse(body: String): AircraftMetadata? {
        val root = runCatching { telemetryJson.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val responseObj = root["response"] as? JsonObject ?: return null
        val ac = responseObj["aircraft"] as? JsonObject ?: return null

        val type = ac.strOrNull("type") ?: ac.strOrNull("icao_type")
        val manufacturer = ac.strOrNull("manufacturer")
        val reg = ac.strOrNull("registration")?.uppercase(Locale.ROOT)
        val hex = ac.strOrNull("mode_s")?.lowercase(Locale.ROOT)
        val owner = ac.strOrNull("registered_owner")
        val photo = ac.strOrNull("url_photo") ?: ac.strOrNull("url_photo_thumbnail")

        if (type == null && manufacturer == null && reg == null && owner == null && photo == null) {
            return null
        }
        return AircraftMetadata(
            icao24Hex = hex,
            aircraftRegistration = reg,
            aircraftType = type,
            aircraftManufacturer = manufacturer,
            aircraftOperator = owner,
            aircraftPhotoUrl = photo,
            source = name
        )
    }
}

/** Layer 2 Fallback #1 (Route): keyless `adsb.lol` Routeset (`POST https://api.adsb.lol/api/0/routeset`). */
class AdsbLolRoutesetProvider(
    private val fetcher: HttpFetcher,
    private val baseUrl: String = AppConfig.ADSB_LOL_ROUTESET_URL,
    private val defaultCooldownMs: Long = AppConfig.PROVIDER_DEFAULT_COOLDOWN_MS
) : MetadataProvider {
    override val name: String = "ADSB.lol Routeset"

    @Volatile
    private var blockedUntilMs: Long = 0L

    override fun isInCooldown(nowMs: Long): Boolean = nowMs < blockedUntilMs

    override fun fetchRoute(callsign: String, flightNumber: String, nowMs: Long): RouteMetadata? {
        if (isInCooldown(nowMs) || callsign.isBlank()) return null
        val sanitized = callsign.filter { it.isLetterOrDigit() }.uppercase(Locale.ROOT)
        val payload = """{"planes":[{"callsign":"$sanitized","lat":0,"lng":0}]}"""
        val resp = runCatching {
            fetcher.execute(
                url = baseUrl,
                method = "POST",
                headers = mapOf(
                    "User-Agent" to AppConfig.USER_AGENT,
                    "Content-Type" to "application/json"
                ),
                jsonBody = payload
            )
        }.getOrNull() ?: return null

        if (resp.code == 429) {
            blockedUntilMs = nowMs + parseRetryAfterMs(resp, defaultCooldownMs)
            return null
        }
        if (!resp.isSuccessful) return null
        return parseRoutesetResponse(resp.body, sanitized, flightNumber)
    }

    override fun fetchAircraft(icao24Hex: String?, registration: String?, nowMs: Long): AircraftMetadata? = null

    internal fun parseRoutesetResponse(body: String, callsign: String, flightNumber: String): RouteMetadata? {
        val arr = runCatching { telemetryJson.parseToJsonElement(body).jsonArray }.getOrNull() ?: return null
        val first = arr.firstOrNull() as? JsonObject ?: return null

        var originIata: String? = null
        var destIata: String? = null
        var originIcao: String? = null
        var destIcao: String? = null

        val airportsArr = first["_airports"] as? JsonArray
        if (airportsArr != null && airportsArr.size >= 2) {
            val o = airportsArr.first() as? JsonObject
            val d = airportsArr.last() as? JsonObject
            originIcao = o?.strOrNull("icao")
            destIcao = d?.strOrNull("icao")
            originIata = o?.strOrNull("iata") ?: AirlineDirectory.airportIataForIcao(originIcao)
            destIata = d?.strOrNull("iata") ?: AirlineDirectory.airportIataForIcao(destIcao)
        }

        if (originIata == null || destIata == null) {
            val iataPair = first.strOrNull("_airport_codes_iata")
                ?.split('-')
                ?.map { it.trim().uppercase(Locale.ROOT) }
                ?.filter { it.length == 3 }
            if (iataPair != null && iataPair.size >= 2) {
                originIata = iataPair.first()
                destIata = iataPair.last()
            }
        }

        if (originIata == null || destIata == null) {
            val icaoPair = first.strOrNull("airport_codes")
                ?.split('-')
                ?.map { it.trim().uppercase(Locale.ROOT) }
                ?.filter { it.length in 3..4 }
            if (icaoPair != null && icaoPair.size >= 2) {
                originIcao = originIcao ?: icaoPair.first().takeIf { it.length == 4 }
                destIcao = destIcao ?: icaoPair.last().takeIf { it.length == 4 }
                originIata = AirlineDirectory.airportIataForIcao(icaoPair.first())
                destIata = AirlineDirectory.airportIataForIcao(icaoPair.last())
            }
        }

        val resolvedOrigin = originIata?.takeIf { it.length == 3 } ?: return null
        val resolvedDest = destIata?.takeIf { it.length == 3 } ?: return null
        if (resolvedOrigin.equals(resolvedDest, ignoreCase = true)) return null

        val normalized = FlightFactory.normalizeFlightNumber(flightNumber) ?: flightNumber.trim().uppercase(Locale.ROOT)
        val airlineCode = normalized.substringBefore(' ').take(2)
        val airlineName = AirlineDirectory.airlineNameFor(airlineCode)
            ?: AirportDirectory.airlineNameFor(airlineCode)

        return RouteMetadata(
            callsign = first.strOrNull("callsign") ?: callsign,
            flightNumber = normalized,
            airlineCode = airlineCode.uppercase(Locale.ROOT),
            airlineName = airlineName,
            originIata = resolvedOrigin.uppercase(Locale.ROOT),
            destinationIata = resolvedDest.uppercase(Locale.ROOT),
            originIcao = originIcao?.uppercase(Locale.ROOT),
            destinationIcao = destIcao?.uppercase(Locale.ROOT),
            source = name
        )
    }
}

/** Layer 2 Fallback #2: keyless `HexDB.io` route (`/api/v1/route/icao/{callsign}`) & aircraft (`/api/v1/aircraft/icao/{icao24}`). */
class HexDbMetadataProvider(
    private val fetcher: HttpFetcher,
    private val baseUrl: String = AppConfig.HEXDB_BASE_URL,
    private val defaultCooldownMs: Long = AppConfig.PROVIDER_DEFAULT_COOLDOWN_MS
) : MetadataProvider {
    override val name: String = "HexDB.io"

    @Volatile
    private var blockedUntilMs: Long = 0L

    override fun isInCooldown(nowMs: Long): Boolean = nowMs < blockedUntilMs

    override fun fetchRoute(callsign: String, flightNumber: String, nowMs: Long): RouteMetadata? {
        if (isInCooldown(nowMs) || callsign.isBlank()) return null
        val url = "${baseUrl.trimEnd('/')}/route/icao/${urlEncodeSegment(callsign)}"
        val resp = runCatching {
            fetcher.execute(url, "GET", mapOf("User-Agent" to AppConfig.USER_AGENT), null)
        }.getOrNull() ?: return null

        if (resp.code == 429) {
            blockedUntilMs = nowMs + parseRetryAfterMs(resp, defaultCooldownMs)
            return null
        }
        if (!resp.isSuccessful) return null
        return parseRouteResponse(resp.body, callsign, flightNumber)
    }

    override fun fetchAircraft(icao24Hex: String?, registration: String?, nowMs: Long): AircraftMetadata? {
        if (isInCooldown(nowMs)) return null
        val hex = icao24Hex?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() } ?: return null
        val url = "${baseUrl.trimEnd('/')}/aircraft/icao/${urlEncodeSegment(hex)}"
        val resp = runCatching {
            fetcher.execute(url, "GET", mapOf("User-Agent" to AppConfig.USER_AGENT), null)
        }.getOrNull() ?: return null

        if (resp.code == 429) {
            blockedUntilMs = nowMs + parseRetryAfterMs(resp, defaultCooldownMs)
            return null
        }
        if (!resp.isSuccessful) return null
        return parseAircraftResponse(resp.body)
    }

    internal fun parseRouteResponse(body: String, callsign: String, flightNumber: String): RouteMetadata? {
        val obj = runCatching { telemetryJson.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val routeStr = obj.strOrNull("route") ?: return null
        val legs = routeStr.split('-').map { it.trim().uppercase(Locale.ROOT) }.filter { it.length in 3..4 }
        if (legs.size < 2) return null

        val originCode = legs.first()
        val destCode = legs.last()
        val originIata = AirlineDirectory.airportIataForIcao(originCode) ?: return null
        val destIata = AirlineDirectory.airportIataForIcao(destCode) ?: return null
        if (originIata.equals(destIata, ignoreCase = true)) return null

        val normalized = FlightFactory.normalizeFlightNumber(flightNumber) ?: flightNumber.trim().uppercase(Locale.ROOT)
        val airlineCode = normalized.substringBefore(' ').take(2)
        val airlineName = AirlineDirectory.airlineNameFor(airlineCode)
            ?: AirportDirectory.airlineNameFor(airlineCode)

        return RouteMetadata(
            callsign = obj.strOrNull("flight") ?: callsign,
            flightNumber = normalized,
            airlineCode = airlineCode.uppercase(Locale.ROOT),
            airlineName = airlineName,
            originIata = originIata,
            destinationIata = destIata,
            originIcao = originCode.takeIf { it.length == 4 },
            destinationIcao = destCode.takeIf { it.length == 4 },
            source = name
        )
    }

    internal fun parseAircraftResponse(body: String): AircraftMetadata? {
        val obj = runCatching { telemetryJson.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val modeS = obj.strOrNull("ModeS")?.lowercase(Locale.ROOT)
        val reg = obj.strOrNull("Registration")?.uppercase(Locale.ROOT)
        val mfr = obj.strOrNull("Manufacturer")
        val type = obj.strOrNull("Type") ?: obj.strOrNull("ICAOTypeCode")
        val owner = obj.strOrNull("RegisteredOwners")

        if (modeS == null && reg == null && mfr == null && type == null && owner == null) return null
        return AircraftMetadata(
            icao24Hex = modeS,
            aircraftRegistration = reg,
            aircraftType = type,
            aircraftManufacturer = mfr,
            aircraftOperator = owner,
            aircraftPhotoUrl = null,
            source = name
        )
    }
}

// ------------------------------------------------------------------ Layer 3 Implementation

/**
 * Layer 3: Keyless worldwide METAR weather via NOAA/FAA `AviationWeather.gov`.
 * Uses custom `User-Agent` from [AppConfig.USER_AGENT] and a ~25-minute in-memory cache.
 */
class AviationWeatherProvider(
    private val fetcher: HttpFetcher,
    private val baseUrl: String = AppConfig.AVIATION_WEATHER_METAR_URL,
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS,
    private val defaultCooldownMs: Long = AppConfig.PROVIDER_DEFAULT_COOLDOWN_MS
) : WeatherProvider {
    override val name: String = "AviationWeather.gov"

    private val cache = ConcurrentHashMap<String, AirportWeather>()

    @Volatile
    private var blockedUntilMs: Long = 0L

    override fun isInCooldown(nowMs: Long): Boolean = nowMs < blockedUntilMs

    fun clearCache() {
        cache.clear()
    }

    override fun fetchWeatherForAirports(airports: List<Airport>, nowMs: Long): Map<String, AirportWeather> {
        if (airports.isEmpty()) return emptyMap()

        val unique = airports.distinctBy { it.iata.uppercase(Locale.ROOT) }
        val result = LinkedHashMap<String, AirportWeather>()
        val missing = ArrayList<Airport>()

        for (ap in unique) {
            val iataKey = ap.iata.uppercase(Locale.ROOT)
            val cached = cache[iataKey]
            if (cached != null && nowMs - cached.fetchedAtEpochMs in 0 until cacheTtlMs) {
                result[iataKey] = cached
            } else if (ap.icao.trim().length == 4) {
                missing.add(ap)
            }
        }

        if (missing.isEmpty() || isInCooldown(nowMs)) {
            return result
        }

        val icaoToAirport = LinkedHashMap<String, Airport>()
        for (ap in missing) {
            icaoToAirport[ap.icao.trim().uppercase(Locale.ROOT)] = ap
        }
        val idsParam = icaoToAirport.keys.joinToString(",")
        val url = baseUrl.toHttpUrl().newBuilder()
            .addQueryParameter("ids", idsParam)
            .addQueryParameter("format", "json")
            .build()
            .toString()

        val resp = runCatching {
            fetcher.execute(
                url = url,
                method = "GET",
                headers = mapOf("User-Agent" to AppConfig.USER_AGENT),
                jsonBody = null
            )
        }.getOrNull() ?: return result

        if (resp.code == 429) {
            blockedUntilMs = nowMs + parseRetryAfterMs(resp, defaultCooldownMs)
            return result
        }
        if (resp.code == 204 || !resp.isSuccessful || resp.body.isBlank()) {
            return result
        }

        val parsed = parseMetarJson(resp.body, icaoToAirport, nowMs)
        for ((iataKey, weather) in parsed) {
            cache[iataKey] = weather
            result[iataKey] = weather
        }
        return result
    }

    companion object {
        const val DEFAULT_CACHE_TTL_MS = AppConfig.WEATHER_CACHE_TTL_MS

        internal fun parseMetarJson(
            body: String,
            icaoToAirport: Map<String, Airport>,
            nowMs: Long
        ): Map<String, AirportWeather> {
            val arr = runCatching { telemetryJson.parseToJsonElement(body).jsonArray }.getOrNull()
                ?: return emptyMap()
            val out = LinkedHashMap<String, AirportWeather>()
            for (el in arr) {
                val obj = el as? JsonObject ?: continue
                val icao = obj.strOrNull("icaoId")?.uppercase(Locale.ROOT) ?: continue
                val airport = icaoToAirport[icao] ?: continue
                val iataKey = airport.iata.uppercase(Locale.ROOT)

                val tempC = obj.dblOrNull("temp")
                val wspd = obj.intOrNull("wspd") ?: obj.dblOrNull("wspd")?.roundToInt()
                val wdir = obj.intOrNull("wdir")
                val wgst = obj.intOrNull("wgst") ?: obj.dblOrNull("wgst")?.roundToInt()
                val wxString = obj.strOrNull("wxString")
                val cover = obj.strOrNull("cover")
                    ?: dominantCloudCover(obj["clouds"] as? JsonArray)
                val fltCat = obj.strOrNull("fltCat")
                val rawOb = obj.strOrNull("rawOb")
                val obsSec = obj.longOrNull("obsTime")
                val condition = summarizeCondition(wxString, cover, rawOb)

                out[iataKey] = AirportWeather(
                    iata = iataKey,
                    icao = icao,
                    tempCelsius = tempC,
                    windSpeedKnots = wspd,
                    windDirDegrees = wdir,
                    windGustKnots = wgst,
                    conditionSummary = condition,
                    flightCategory = fltCat,
                    rawMetar = rawOb,
                    observedAtEpochMs = obsSec?.let { it * 1_000L },
                    fetchedAtEpochMs = nowMs
                )
            }
            return out
        }

        private fun dominantCloudCover(clouds: JsonArray?): String? {
            if (clouds == null || clouds.isEmpty()) return null
            val rank = mapOf("OVC" to 5, "BKN" to 4, "SCT" to 3, "FEW" to 2, "CLR" to 1, "SKC" to 1, "CAVOK" to 1)
            var best: String? = null
            var bestRank = 0
            for (c in clouds) {
                val cov = (c as? JsonObject)?.strOrNull("cover")?.uppercase(Locale.ROOT) ?: continue
                val r = rank[cov] ?: 0
                if (r > bestRank) {
                    bestRank = r
                    best = cov
                }
            }
            return best
        }

        internal fun summarizeCondition(wxString: String?, cover: String?, rawOb: String?): String {
            val wx = wxString?.uppercase(Locale.ROOT).orEmpty()
            if (wx.isNotBlank()) {
                return when {
                    "TS" in wx -> "Thunderstorm"
                    "SN" in wx || "SG" in wx || "BLSN" in wx -> "Snow"
                    "FZRA" in wx || "FZDZ" in wx -> "Freezing Rain"
                    "+RA" in wx || "+SHRA" in wx -> "Heavy Rain"
                    "-RA" in wx || "-SHRA" in wx -> "Light Rain"
                    "SHRA" in wx -> "Showers"
                    "RA" in wx -> "Rain"
                    "DZ" in wx -> "Drizzle"
                    "FG" in wx -> "Fog"
                    "BR" in wx -> "Mist"
                    "HZ" in wx -> "Haze"
                    "FU" in wx -> "Smoke"
                    "DU" in wx || "SA" in wx -> "Dust"
                    else -> wx
                }
            }
            return when (cover?.uppercase(Locale.ROOT)) {
                "CLR", "SKC", "CAVOK" -> "Clear"
                "FEW" -> "Mostly Clear"
                "SCT" -> "Partly Cloudy"
                "BKN" -> "Mostly Cloudy"
                "OVC" -> "Overcast"
                else -> if (rawOb?.contains("CAVOK", ignoreCase = true) == true) "Clear" else "Fair"
            }
        }
    }
}

// ------------------------------------------------------------------ Unified Telemetry Orchestrator

/**
 * Multi-layer $0 aviation telemetry & metadata orchestrator:
 *  - Layer 1 (Keyless Live ADS-B): `adsb.lol` → `adsb.fi` (<=1 req/s) → `OpenSky Network`
 *  - Layer 2 (Keyless Route & Aircraft Metadata): `ADSBdb` → `adsb.lol` routeset → `HexDB.io`
 *  - Layer 3 (Keyless Airport Weather): NOAA/FAA `AviationWeather.gov` METAR (25-min cache)
 *  - Optional Schedule/Gate/Search Provider: AirLabs free tier (1,000 req/month) when key is configured
 */
class FlightTelemetryService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(AppConfig.HTTP_CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
        .readTimeout(AppConfig.HTTP_READ_TIMEOUT_SEC, TimeUnit.SECONDS)
        .callTimeout(AppConfig.HTTP_CALL_TIMEOUT_SEC, TimeUnit.SECONDS)
        .build(),
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val openSkyBase: String = AppConfig.OPENSKY_STATES_URL,
    private val airLabsFlightBase: String = AppConfig.AIRLABS_FLIGHT_URL,
    private val airLabsRoutesBase: String = AppConfig.AIRLABS_ROUTES_URL,
    private val airLabsSchedulesBase: String = AppConfig.AIRLABS_SCHEDULES_URL,
    private val airLabsPingBase: String = AppConfig.AIRLABS_PING_URL,
    private val onAirLabsCall: ((AirLabsQuotaSnapshot) -> Unit)? = null,
    private val httpFetcher: HttpFetcher = OkHttpFetcher(client),
    private val adsbProviders: List<LiveAdsBProvider> = listOf(
        AdsbLolProvider(httpFetcher),
        AdsbFiProvider(httpFetcher, clockMs = nowMs),
        OpenSkyAdsBProvider(httpFetcher, baseUrl = openSkyBase)
    ),
    private val metadataProviders: List<MetadataProvider> = listOf(
        AdsbDbMetadataProvider(httpFetcher),
        AdsbLolRoutesetProvider(httpFetcher),
        HexDbMetadataProvider(httpFetcher)
    ),
    private val weatherProvider: WeatherProvider = AviationWeatherProvider(httpFetcher)
) {

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var airLabsBlockedUntil = 0L

    /** True when a live radar/status lookup is worthwhile (`[-leadHours, +1h]`). */
    fun isInTrackingWindow(
        flight: Flight,
        now: Long = nowMs(),
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): Boolean {
        val dep = FlightClock.effectiveDeparture(flight)
        val arr = FlightClock.effectiveArrival(flight)
        val beforeDepMs = AppSettings.coerceLeadHours(leadHours) * HOUR
        return !flight.cancelled &&
            now >= dep - beforeDepMs &&
            now <= arr + AppConfig.TRACKING_WINDOW_AFTER_ARR_MS
    }

    /**
     * Full telemetry sync: uses AirLabs first when a key is available (for gates, terminals, delays,
     * and schedule updates) and seamlessly falls back to the Layer 1 keyless ADS-B chain when
     * AirLabs has no live match, is in 429 cooldown, or no key is configured.
     */
    suspend fun syncFlight(flight: Flight, settings: AppSettings): LiveTelemetrySyncResult =
        withContext(Dispatchers.IO) {
            val now = nowMs()
            val leadHours = settings.effectiveAutoLiveLeadHours
            if (!isInTrackingWindow(flight, now, leadHours)) {
                val dep = FlightClock.effectiveDeparture(flight)
                return@withContext LiveTelemetrySyncResult(
                    flight,
                    if (now < dep) "Live tracking starts about $leadHours hours before departure."
                    else "This flight has already landed.",
                    false
                )
            }
            try {
                val key = settings.apiKey.trim()
                if (key.isNotBlank() && now >= airLabsBlockedUntil) {
                    val primary = syncWithAirLabs(flight, key, now)
                    if (primary.liveMatchFound) return@withContext primary
                    val fallback = syncAirborneChain(flight, now)
                    return@withContext if (fallback.liveMatchFound) fallback else primary
                }
                syncAirborneChain(flight, now)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                LiveTelemetrySyncResult(
                    flight,
                    "Radar unavailable (${redact(e.message, settings.apiKey)?.take(56) ?: e.javaClass.simpleName}).",
                    false
                )
            }
        }

    /**
     * Layer 1 keyless airborne ADS-B lookup (`adsb.lol` → `adsb.fi` → `OpenSky Network`).
     * Consumes ZERO AirLabs quota.
     */
    suspend fun syncAirbornePositionFree(
        flight: Flight,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): LiveTelemetrySyncResult =
        withContext(Dispatchers.IO) {
            val now = nowMs()
            if (!isInTrackingWindow(flight, now, leadHours)) {
                return@withContext LiveTelemetrySyncResult(flight, "Outside tracking window.", false)
            }
            try {
                syncAirborneChain(flight, now)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                LiveTelemetrySyncResult(flight, "Free radar unavailable.", false)
            }
        }

    /**
     * Layer 2 keyless route auto-fill (`ADSBdb` → `adsb.lol` Routeset → `HexDB.io`).
     * Resolves airline + origin/destination IATA codes from a typed flight number with zero API keys.
     */
    suspend fun lookupRouteKeyless(rawFlightNumber: String): Result<RouteMetadata?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = FlightFactory.normalizeFlightNumber(rawFlightNumber)
                    ?: error("Enter a valid flight number (e.g. SQ 509 or 6E 204).")
                val callsign = AirlineDirectory.toIcaoCallsign(normalized)
                val now = nowMs()
                for (provider in metadataProviders) {
                    if (provider.isInCooldown(now)) continue
                    val candidate = runCatching {
                        provider.fetchRoute(callsign, normalized, now)
                    }.getOrNull() ?: continue
                    val orig = AirportDirectory.findByIata(candidate.originIata)
                    val dest = AirportDirectory.findByIata(candidate.destinationIata)
                    if (orig != null && dest != null && orig.iata != dest.iata) {
                        return@runCatching candidate
                    }
                }
                null
            }
        }

    /**
     * Layer 2 keyless aircraft metadata lookup (`ADSBdb` → `HexDB.io`).
     * Returns aircraft type, manufacturer, operator, registration, and optional photo URL.
     */
    suspend fun fetchAircraftMetadata(
        icao24Hex: String?,
        registration: String?
    ): AircraftMetadata? = withContext(Dispatchers.IO) {
        if (icao24Hex.isNullOrBlank() && registration.isNullOrBlank()) return@withContext null
        val now = nowMs()
        for (provider in metadataProviders) {
            if (provider.isInCooldown(now)) continue
            val meta = runCatching {
                provider.fetchAircraft(icao24Hex, registration, now)
            }.getOrNull()
            if (meta != null) return@withContext meta
        }
        null
    }

    /**
     * Layer 3 keyless airport METAR weather via NOAA/FAA `AviationWeather.gov` (~25-min cache).
     * Returns a map keyed by uppercase airport IATA code (e.g. `"BLR"`, `"SIN"`).
     */
    suspend fun fetchAirportWeather(airports: List<Airport>): Map<String, AirportWeather> =
        withContext(Dispatchers.IO) {
            runCatching {
                weatherProvider.fetchWeatherForAirports(airports, nowMs())
            }.getOrDefault(emptyMap())
        }

    // ------------------------------------------------------------------ Layer 1 Failover Chain

    private fun syncAirborneChain(flight: Flight, now: Long): LiveTelemetrySyncResult {
        val callsign = AirlineDirectory.toIcaoCallsign(flight.flightNumber)
        var anyRateLimited = false
        var allRateLimited = adsbProviders.isNotEmpty()
        var shortestCooldownMs = Long.MAX_VALUE

        for (provider in adsbProviders) {
            if (provider.isInCooldown(now)) {
                anyRateLimited = true
                shortestCooldownMs = minOf(shortestCooldownMs, provider.cooldownRemainingMs(now))
                continue
            }
            when (val outcome = provider.fetchPosition(flight, callsign, now)) {
                is AdsBProviderOutcome.Match -> {
                    val sample = outcome.sample
                    val fix = LiveFix(
                        lat = sample.lat,
                        lon = sample.lon,
                        altitudeFeet = sample.altitudeFeet,
                        speedKnots = sample.speedKnots,
                        onGround = sample.onGround,
                        progressPercent = progressFromPosition(flight, sample.lat, sample.lon),
                        atEpochMs = now,
                        trackDeg = sample.trackDeg,
                        providerName = sample.providerName
                    )
                    val enriched = flight.mergeAircraftMetadata(
                        AircraftMetadata(
                            icao24Hex = sample.icao24Hex,
                            aircraftRegistration = sample.registration,
                            aircraftType = sample.aircraftType,
                            source = sample.providerName
                        )
                    )
                    val updated = enriched.copy(
                        live = fix,
                        sourceNote = "Live ADS-B (${sample.providerName} · $callsign)"
                    )
                    val summary = if (sample.onGround) {
                        "Live radar (${sample.providerName}) • $callsign on ground"
                    } else {
                        "Live radar (${sample.providerName}) • $callsign • ${"%,d".format(Locale.ENGLISH, sample.altitudeFeet)} ft • ${sample.speedKnots} kts"
                    }
                    return LiveTelemetrySyncResult(updated, summary, liveMatchFound = true)
                }
                is AdsBProviderOutcome.RateLimited -> {
                    anyRateLimited = true
                    shortestCooldownMs = minOf(shortestCooldownMs, outcome.retryAfterMs)
                }
                is AdsBProviderOutcome.Miss, is AdsBProviderOutcome.Error -> {
                    allRateLimited = false
                }
            }
        }

        if (allRateLimited && anyRateLimited) {
            val mins = ((shortestCooldownMs.coerceAtMost(24 * HOUR)) / 60_000L + 1)
            return LiveTelemetrySyncResult(
                flight,
                "Radar rate limit reached across providers. Try again in ~$mins min.",
                false
            )
        }
        return LiveTelemetrySyncResult(
            flight,
            "$callsign is not visible on live radar right now.",
            false
        )
    }

    // ------------------------------------------------------------------ AirLabs Key Verification

    /**
     * Validates an AirLabs API key via `GET /api/v9/ping`.
     * Note: AirLabs returns HTTP 200 with an `"error"` JSON object for invalid keys, so we always
     * inspect the JSON body rather than relying on status code alone.
     */
    suspend fun verifyAirLabsApiKey(apiKey: String): Result<Unit> =
        pingAirLabs(apiKey, notifyCallback = true).map { Unit }

    /** Refreshes the AirLabs monthly quota snapshot via `GET /api/v9/ping` without triggering the callback. */
    suspend fun refreshAirLabsQuota(apiKey: String): Result<AirLabsQuotaSnapshot> =
        pingAirLabs(apiKey, notifyCallback = false)

    private suspend fun pingAirLabs(apiKey: String, notifyCallback: Boolean): Result<AirLabsQuotaSnapshot> =
        withContext(Dispatchers.IO) {
            val key = apiKey.trim()
            if (key.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("No AirLabs API key configured."))
            }
            try {
                val url = airLabsPingBase.toHttpUrl().newBuilder()
                    .addQueryParameter("api_key", key)
                    .build()
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", AppConfig.USER_AGENT)
                    .build()
                client.newCall(request).execute().use { resp ->
                    if (resp.code == 429) {
                        error("AirLabs rate limit reached (HTTP 429). Try again later.")
                    }
                    if (!resp.isSuccessful) {
                        error("AirLabs quota check failed (HTTP ${resp.code}).")
                    }
                    val bodyStr = resp.body?.string().orEmpty()
                    val root = json.parseToJsonElement(bodyStr).jsonObject
                    (root["error"] as? JsonObject)?.let { err ->
                        val msg = err.strOrNull("message") ?: "Invalid AirLabs API key."
                        error(redact(msg, key) ?: "Invalid AirLabs API key.")
                    }
                    val snapshot = parseAirLabsQuota(root)
                    if (notifyCallback) {
                        onAirLabsCall?.invoke(snapshot)
                    }
                    Result.success(snapshot)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                Result.failure(IOException("Could not reach AirLabs. Check your connection.", e))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    // ------------------------------------------------------------------ Live Flight Search (AirLabs)

    /** Searches live & scheduled flights matching a flight number (e.g. "SQ 509", "6E1457"). */
    suspend fun searchByFlightNumber(
        rawFlightNumber: String,
        date: LocalDate,
        apiKey: String
    ): Result<List<FlightSearchCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val normalized = FlightFactory.normalizeFlightNumber(rawFlightNumber)
                ?: error("Enter a valid flight number (e.g. SQ 509 or 6E 1457).")
            val iataCompact = normalized.replace(" ", "").uppercase(Locale.ROOT)
            val key = apiKey.trim()
            if (key.isBlank()) error("Flight search requires a configured AirLabs key.")

            val results = mutableListOf<FlightSearchCandidate>()
            if (abs(java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), date)) <= 1L) {
                fetchAirLabsObject(airLabsFlightBase, mapOf("flight_iata" to iataCompact, "api_key" to key), key)
                    ?.let { obj -> parseCandidate(obj, date)?.let(results::add) }
            }
            if (results.isEmpty()) {
                val list = fetchAirLabsArray(
                    airLabsRoutesBase,
                    mapOf("flight_iata" to iataCompact, "limit" to "15", "api_key" to key),
                    key
                )
                for (el in list) {
                    (el as? JsonObject)?.let { parseCandidate(it, date) }?.let(results::add)
                }
            }
            deduplicateAndSort(results)
        }
    }

    /** Searches flights between [origin] and [destination] for [date] using AirLabs /schedules & /routes. */
    suspend fun searchByRoute(
        origin: Airport,
        destination: Airport,
        date: LocalDate,
        apiKey: String
    ): Result<List<FlightSearchCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val key = apiKey.trim()
            if (key.isBlank()) error("Route search requires a configured AirLabs key.")

            val results = mutableListOf<FlightSearchCandidate>()
            val nearToday = abs(java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), date)) <= 1L

            if (nearToday) {
                val sched = fetchAirLabsArray(
                    airLabsSchedulesBase,
                    mapOf(
                        "dep_iata" to origin.iata,
                        "arr_iata" to destination.iata,
                        "limit" to "35",
                        "api_key" to key
                    ),
                    key
                )
                for (el in sched) {
                    (el as? JsonObject)?.let { parseCandidate(it, date, origin, destination) }?.let(results::add)
                }
            }
            if (results.isEmpty()) {
                val routes = fetchAirLabsArray(
                    airLabsRoutesBase,
                    mapOf(
                        "dep_iata" to origin.iata,
                        "arr_iata" to destination.iata,
                        "limit" to "35",
                        "api_key" to key
                    ),
                    key
                )
                for (el in routes) {
                    (el as? JsonObject)?.let { parseCandidate(it, date, origin, destination) }?.let(results::add)
                }
            }
            deduplicateAndSort(results)
        }
    }

    private fun fetchAirLabsObject(base: String, params: Map<String, String>, secret: String): JsonObject? {
        val url = base.toHttpUrl().newBuilder().apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
        val request = Request.Builder().url(url).header("User-Agent", AppConfig.USER_AGENT).build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                onAirLabsCall?.invoke(AirLabsQuotaSnapshot())
                return null
            }
            val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            onAirLabsCall?.invoke(parseAirLabsQuota(root))
            (root["error"] as? JsonObject)?.let { err ->
                val msg = err.strOrNull("message") ?: "Search error"
                error(redact(msg, secret) ?: "Search error")
            }
            return root["response"] as? JsonObject
        }
    }

    private fun fetchAirLabsArray(base: String, params: Map<String, String>, secret: String): JsonArray {
        val url = base.toHttpUrl().newBuilder().apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
        val request = Request.Builder().url(url).header("User-Agent", AppConfig.USER_AGENT).build()
        client.newCall(request).execute().use { resp ->
            if (resp.code == 429) {
                onAirLabsCall?.invoke(AirLabsQuotaSnapshot())
                error("Search rate limit reached. Try again later.")
            }
            if (!resp.isSuccessful) {
                onAirLabsCall?.invoke(AirLabsQuotaSnapshot())
                error("Search failed (HTTP ${resp.code}).")
            }
            val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            onAirLabsCall?.invoke(parseAirLabsQuota(root))
            (root["error"] as? JsonObject)?.let { err ->
                val msg = err.strOrNull("message") ?: "Search error"
                error(redact(msg, secret) ?: "Search error")
            }
            return root["response"] as? JsonArray ?: JsonArray(emptyList())
        }
    }

    private fun parseCandidate(
        obj: JsonObject,
        date: LocalDate,
        fallbackOrigin: Airport? = null,
        fallbackDest: Airport? = null
    ): FlightSearchCandidate? {
        val rawNum = obj.strOrNull("flight_iata")
            ?: run {
                val al = obj.strOrNull("airline_iata")
                val num = obj.strOrNull("flight_number")
                if (al != null && num != null) "$al$num" else null
            } ?: return null
        val normalizedNum = FlightFactory.normalizeFlightNumber(rawNum) ?: return null
        val airlineCode = normalizedNum.substringBefore(' ')
        val origin = AirportDirectory.findByIata(obj.strOrNull("dep_iata")) ?: fallbackOrigin ?: return null
        val dest = AirportDirectory.findByIata(obj.strOrNull("arr_iata")) ?: fallbackDest ?: return null

        val depLocal = parseClockTime(obj.strOrNull("dep_time")) ?: LocalTime.of(9, 0)
        val arrLocal = parseClockTime(obj.strOrNull("arr_time"))
        val duration = obj.intOrNull("duration") ?: AirportDirectory.estimateDurationMinutes(origin, dest)
        val delay = obj.intOrNull("dep_delayed") ?: obj.intOrNull("delayed") ?: 0
        val statusRaw = obj.strOrNull("status")?.lowercase(Locale.ROOT).orEmpty()
        val statusLabel = when {
            statusRaw == "cancelled" -> "Cancelled"
            delay > 10 -> "Delayed +${delay}m"
            statusRaw == "active" || statusRaw == "en-route" -> "In Flight"
            statusRaw == "landed" -> "Landed"
            else -> "On Time"
        }

        return FlightSearchCandidate(
            flightNumber = normalizedNum,
            airlineCode = airlineCode,
            airlineName = obj.strOrNull("airline_name")
                ?: AirlineDirectory.airlineNameFor(airlineCode)
                ?: AirportDirectory.airlineNameFor(airlineCode),
            origin = origin,
            destination = dest,
            date = date,
            departureLocal = depLocal,
            arrivalLocal = arrLocal,
            terminal = obj.strOrNull("dep_terminal").orEmpty(),
            gate = obj.strOrNull("dep_gate").orEmpty(),
            arrivalTerminal = obj.strOrNull("arr_terminal").orEmpty(),
            arrivalGate = obj.strOrNull("arr_gate").orEmpty(),
            baggageBelt = obj.strOrNull("arr_baggage").orEmpty(),
            aircraftType = obj.strOrNull("aircraft_icao").orEmpty(),
            durationMinutes = duration,
            delayMinutes = delay.coerceAtLeast(0),
            statusLabel = statusLabel
        )
    }

    private fun parseClockTime(raw: String?): LocalTime? {
        if (raw.isNullOrBlank()) return null
        val m = Regex("(\\d{1,2}):(\\d{2})").find(raw) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        return runCatching { LocalTime.of(h, min) }.getOrNull()
    }

    private fun deduplicateAndSort(list: List<FlightSearchCandidate>): List<FlightSearchCandidate> =
        list.distinctBy { "${it.flightNumber}|${it.origin.iata}|${it.destination.iata}|${it.departureLocal}" }
            .sortedBy { it.departureLocal }

    // ------------------------------------------------------------------ AirLabs live sync

    private fun syncWithAirLabs(flight: Flight, apiKey: String, now: Long): LiveTelemetrySyncResult {
        val iataNum = flight.flightNumber.replace(" ", "").uppercase(Locale.ROOT)
        val url = airLabsFlightBase.toHttpUrl().newBuilder()
            .addQueryParameter("flight_iata", iataNum)
            .addQueryParameter("api_key", apiKey)
            .build()
        val request = Request.Builder().url(url).header("User-Agent", AppConfig.USER_AGENT).build()
        client.newCall(request).execute().use { resp ->
            if (resp.code == 429) {
                airLabsBlockedUntil = now + AppConfig.AIRLABS_RATE_LIMIT_COOLDOWN_MS
                onAirLabsCall?.invoke(AirLabsQuotaSnapshot())
                return LiveTelemetrySyncResult(flight, "Monthly flight feed limit reached; using fallback radar.", false)
            }
            if (!resp.isSuccessful) {
                onAirLabsCall?.invoke(AirLabsQuotaSnapshot())
                return LiveTelemetrySyncResult(flight, "Flight feed HTTP ${resp.code}", false)
            }
            val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            onAirLabsCall?.invoke(parseAirLabsQuota(root))

            (root["error"] as? JsonObject)?.let { err ->
                val code = err.strOrNull("code").orEmpty()
                val msg = err.strOrNull("message") ?: "unknown error"
                if (code.contains("quota", true) || code.contains("limit", true)) {
                    airLabsBlockedUntil = now + AppConfig.AIRLABS_QUOTA_COOLDOWN_MS
                }
                return LiveTelemetrySyncResult(flight, "Feed: ${redact(msg, apiKey)}", false)
            }

            val data = root["response"] as? JsonObject
                ?: return LiveTelemetrySyncResult(flight, "No live update for $iataNum yet.", false)

            val lat = data.dblOrNull("lat")
            val lon = data.dblOrNull("lng")
            val status = data.strOrNull("status")?.lowercase(Locale.ROOT).orEmpty()
            val altFeet = ((data.dblOrNull("alt") ?: 0.0) * 3.28084).roundToInt().coerceAtLeast(0)
            val knots = ((data.dblOrNull("speed") ?: 0.0) * 0.539957).roundToInt().coerceAtLeast(0)
            val airborne = status == "en-route" || status == "active"
            val delay = data.intOrNull("arr_delayed") ?: data.intOrNull("dep_delayed") ?: data.intOrNull("delayed") ?: flight.delayMinutes

            val fix = if (lat != null && lon != null && airborne) {
                LiveFix(
                    lat = lat,
                    lon = lon,
                    altitudeFeet = altFeet,
                    speedKnots = knots,
                    onGround = false,
                    progressPercent = progressFromPosition(flight, lat, lon),
                    atEpochMs = now,
                    providerName = "AirLabs"
                )
            } else flight.live

            val reg = data.strOrNull("reg_number")
            val hex = data.strOrNull("hex")?.lowercase(Locale.ROOT)
            val updated = flight.copy(
                terminal = data.strOrNull("dep_terminal") ?: flight.terminal,
                gate = data.strOrNull("dep_gate") ?: flight.gate,
                arrivalTerminal = data.strOrNull("arr_terminal") ?: flight.arrivalTerminal,
                arrivalGate = data.strOrNull("arr_gate") ?: flight.arrivalGate,
                baggageBelt = data.strOrNull("arr_baggage") ?: flight.baggageBelt,
                tailNumber = reg ?: flight.tailNumber,
                aircraftRegistration = flight.aircraftRegistration?.takeIf { it.isNotBlank() } ?: reg,
                icao24Hex = flight.icao24Hex?.takeIf { it.isNotBlank() } ?: hex,
                aircraftType = flight.aircraftType.ifBlank { data.strOrNull("aircraft_icao").orEmpty() },
                delayMinutes = delay.coerceAtLeast(0),
                cancelled = status == "cancelled",
                live = fix,
                sourceNote = "Live Flight Feed"
            )
            return LiveTelemetrySyncResult(updated, "Synced $iataNum live status.", true)
        }
    }

    // ------------------------------------------------------------------ helpers

    private fun progressFromPosition(flight: Flight, lat: Double, lon: Double): Int {
        val flown = AirportDirectory.distanceKm(flight.origin.lat, flight.origin.lon, lat, lon)
        val remaining = AirportDirectory.distanceKm(lat, lon, flight.destination.lat, flight.destination.lon)
        val total = (flown + remaining).coerceAtLeast(1.0)
        return ((flown / total) * 100.0).roundToInt().coerceIn(1, 99)
    }

    private fun redact(text: String?, secret: String): String? =
        if (text == null || secret.isBlank()) text else text.replace(secret, "***")

    private companion object {
        const val HOUR = 3_600_000L
    }

    internal fun parseAirLabsQuota(root: JsonObject): AirLabsQuotaSnapshot {
        val keyObj = (root["request"] as? JsonObject)?.get("key") as? JsonObject ?: return AirLabsQuotaSnapshot()
        val monthly = keyObj.intOrNull("limits_by_month")?.takeIf { it > 0 }
        val remaining = (keyObj.intOrNull("limits_total")
            ?: keyObj.intOrNull("limits_remaining")
            ?: keyObj.intOrNull("requests_left")
            ?: keyObj.intOrNull("remaining"))
            ?.takeIf { rem -> rem >= 0 && (monthly == null || rem <= monthly) }
        return AirLabsQuotaSnapshot(monthlyLimit = monthly, remaining = remaining)
    }
}
