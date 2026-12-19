package com.skypulse.flighttracker.data

import com.skypulse.flighttracker.model.Airport
import com.skypulse.flighttracker.model.AppSettings
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import com.skypulse.flighttracker.model.LiveFix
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
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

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

/**
 * Pulls live radar telemetry and flight search results using **100% free** sources automatically:
 *  - Primary: AirLabs free plan (pre-configured Keystore key, 1,000 req/month) for gates, terminals,
 *    delays, route schedules, and airborne telemetry.
 *  - Automatic fallback: OpenSky Network anonymous ADS-B (no key) when AirLabs has no airborne fix
 *    or hits its monthly free limit.
 */
class FlightTelemetryService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val nowMs: () -> Long = { System.currentTimeMillis() },
    private val openSkyBase: String = "https://opensky-network.org/api/states/all",
    private val airLabsFlightBase: String = "https://airlabs.co/api/v9/flight",
    private val airLabsRoutesBase: String = "https://airlabs.co/api/v9/routes",
    private val airLabsSchedulesBase: String = "https://airlabs.co/api/v9/schedules",
    private val airLabsPingBase: String = "https://airlabs.co/api/v9/ping",
    private val onAirLabsCall: ((AirLabsQuotaSnapshot) -> Unit)? = null
) {

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var openSkyBlockedUntil = 0L

    @Volatile
    private var airLabsBlockedUntil = 0L

    /** True when a live radar lookup is worthwhile (shortly before departure until just after arrival). */
    fun isInTrackingWindow(flight: Flight, now: Long = nowMs()): Boolean {
        val dep = FlightClock.effectiveDeparture(flight)
        val arr = FlightClock.effectiveArrival(flight)
        return !flight.cancelled && now >= dep - 3 * HOUR && now <= arr + 1 * HOUR
    }

    /**
     * Automatic telemetry sync: uses AirLabs first when a key is available, and seamlessly falls back
     * to free OpenSky ADS-B if AirLabs finds no live match or hits its free quota.
     */
    suspend fun syncFlight(flight: Flight, settings: AppSettings): LiveTelemetrySyncResult =
        withContext(Dispatchers.IO) {
            val now = nowMs()
            if (!isInTrackingWindow(flight, now)) {
                val dep = FlightClock.effectiveDeparture(flight)
                return@withContext LiveTelemetrySyncResult(
                    flight,
                    if (now < dep) "Live tracking starts about 3 hours before departure."
                    else "This flight has already landed.",
                    false
                )
            }
            try {
                val key = settings.apiKey.trim()
                if (key.isNotBlank() && now >= airLabsBlockedUntil) {
                    val primary = syncWithAirLabs(flight, key, now)
                    if (primary.liveMatchFound) return@withContext primary
                    // Automatic silent fallback to OpenSky ADS-B when AirLabs has no airborne match
                    val fallback = syncWithOpenSky(flight, now)
                    return@withContext if (fallback.liveMatchFound) fallback else primary
                }
                syncWithOpenSky(flight, now)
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

    /** Zero-credit cruise ADS-B lookup via OpenSky Network (preserves monthly AirLabs quota). */
    suspend fun syncAirbornePositionFree(flight: Flight): LiveTelemetrySyncResult =
        withContext(Dispatchers.IO) {
            val now = nowMs()
            if (!isInTrackingWindow(flight, now)) return@withContext LiveTelemetrySyncResult(flight, "Outside tracking window.", false)
            try {
                syncWithOpenSky(flight, now)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                LiveTelemetrySyncResult(flight, "Free radar unavailable.", false)
            }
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
                    .header("User-Agent", "SkyPulse-Android/3.0")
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
                        val msg = err.str("message") ?: "Invalid AirLabs API key."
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
            // 1) Try /flight for live gate/terminal/delay if operating near today
            if (abs(java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), date)) <= 1L) {
                fetchAirLabsObject(airLabsFlightBase, mapOf("flight_iata" to iataCompact, "api_key" to key), key)
                    ?.let { obj -> parseCandidate(obj, date)?.let(results::add) }
            }
            // 2) Also query /routes so future dates (or non-airborne flights) always return schedule matches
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
        val request = Request.Builder().url(url).header("User-Agent", "SkyPulse-Android/3.0").build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) {
                onAirLabsCall?.invoke(AirLabsQuotaSnapshot())
                return null
            }
            val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
            onAirLabsCall?.invoke(parseAirLabsQuota(root))
            (root["error"] as? JsonObject)?.let { err ->
                val msg = err.str("message") ?: "Search error"
                error(redact(msg, secret) ?: "Search error")
            }
            return root["response"] as? JsonObject
        }
    }

    private fun fetchAirLabsArray(base: String, params: Map<String, String>, secret: String): JsonArray {
        val url = base.toHttpUrl().newBuilder().apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
        val request = Request.Builder().url(url).header("User-Agent", "SkyPulse-Android/3.0").build()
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
                val msg = err.str("message") ?: "Search error"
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
        val rawNum = obj.str("flight_iata")
            ?: run {
                val al = obj.str("airline_iata")
                val num = obj.str("flight_number")
                if (al != null && num != null) "$al$num" else null
            } ?: return null
        val normalizedNum = FlightFactory.normalizeFlightNumber(rawNum) ?: return null
        val airlineCode = normalizedNum.substringBefore(' ')
        val origin = AirportDirectory.findByIata(obj.str("dep_iata")) ?: fallbackOrigin ?: return null
        val dest = AirportDirectory.findByIata(obj.str("arr_iata")) ?: fallbackDest ?: return null

        val depLocal = parseClockTime(obj.str("dep_time")) ?: LocalTime.of(9, 0)
        val arrLocal = parseClockTime(obj.str("arr_time"))
        val duration = obj.int("duration") ?: AirportDirectory.estimateDurationMinutes(origin, dest)
        val delay = obj.int("dep_delayed") ?: obj.int("delayed") ?: 0
        val statusRaw = obj.str("status")?.lowercase(Locale.ROOT).orEmpty()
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
            airlineName = obj.str("airline_name") ?: AirportDirectory.airlineNameFor(airlineCode),
            origin = origin,
            destination = dest,
            date = date,
            departureLocal = depLocal,
            arrivalLocal = arrLocal,
            terminal = obj.str("dep_terminal").orEmpty(),
            gate = obj.str("dep_gate").orEmpty(),
            arrivalTerminal = obj.str("arr_terminal").orEmpty(),
            arrivalGate = obj.str("arr_gate").orEmpty(),
            baggageBelt = obj.str("arr_baggage").orEmpty(),
            aircraftType = obj.str("aircraft_icao").orEmpty(),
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

    // ------------------------------------------------------------------ OpenSky ADS-B

    private fun syncWithOpenSky(flight: Flight, now: Long): LiveTelemetrySyncResult {
        if (now < openSkyBlockedUntil) {
            val mins = ((openSkyBlockedUntil - now) / 60_000L + 1)
            return LiveTelemetrySyncResult(flight, "OpenSky quota reached. Try again in ~$mins min.", false)
        }
        val callsign = AirportDirectory.toIcaoCallsign(flight.flightNumber)
        val rawNumber = flight.flightNumber.replace(" ", "").uppercase(Locale.ROOT)

        val (centerLat, centerLon) = expectedPosition(flight, now)
        val boxes = searchBoxes(centerLat, centerLon, HALF_BOX_DEG)

        var matched: JsonArray? = null
        for (box in boxes) {
            val states = fetchOpenSkyStates(box, now) ?: return LiveTelemetrySyncResult(
                flight, "Radar rate limit hit. Pausing lookups briefly.", false
            )
            matched = states.firstOrNull { entry ->
                val arr = entry as? JsonArray ?: return@firstOrNull false
                if (arr.size < 10) return@firstOrNull false
                val cs = (arr[1] as? JsonPrimitive)?.contentOrNull?.trim()?.uppercase(Locale.ROOT).orEmpty()
                cs == callsign || cs == rawNumber
            } as? JsonArray
            if (matched != null) break
        }

        if (matched == null) {
            return LiveTelemetrySyncResult(flight, "$callsign is not visible on live radar right now.", false)
        }

        val lon = (matched[5] as? JsonPrimitive)?.doubleOrNull
        val lat = (matched[6] as? JsonPrimitive)?.doubleOrNull
        if (lat == null || lon == null) {
            return LiveTelemetrySyncResult(flight, "$callsign found, waiting for GPS fix.", false)
        }
        val altMeters = (matched.getOrNull(13) as? JsonPrimitive)?.doubleOrNull
            ?: (matched[7] as? JsonPrimitive)?.doubleOrNull ?: 0.0
        val onGround = (matched[8] as? JsonPrimitive)?.contentOrNull == "true"
        val velocity = (matched[9] as? JsonPrimitive)?.doubleOrNull ?: 0.0
        val altFeet = (altMeters * 3.28084).roundToInt().coerceAtLeast(0)
        val knots = (velocity * 1.94384).roundToInt().coerceAtLeast(0)

        val fix = LiveFix(lat, lon, altFeet, knots, onGround, progressFromPosition(flight, lat, lon), now)
        return LiveTelemetrySyncResult(
            updatedFlight = flight.copy(live = fix, sourceNote = "Live Radar ($callsign)"),
            message = "Live radar lock on $callsign • ${"%,d".format(altFeet)} ft • $knots kts",
            liveMatchFound = true
        )
    }

    private fun fetchOpenSkyStates(box: Box, now: Long): JsonArray? {
        val url = openSkyBase.toHttpUrl().newBuilder()
            .addQueryParameter("lamin", box.latMin.toString())
            .addQueryParameter("lamax", box.latMax.toString())
            .addQueryParameter("lomin", box.lonMin.toString())
            .addQueryParameter("lomax", box.lonMax.toString())
            .build()
        val request = Request.Builder().url(url).header("User-Agent", "SkyPulse-Android/3.0").build()
        client.newCall(request).execute().use { response ->
            if (response.code == 429) {
                val retry = response.header("X-Rate-Limit-Retry-After-Seconds")?.toLongOrNull() ?: 3_600L
                openSkyBlockedUntil = now + retry * 1_000L
                return null
            }
            if (!response.isSuccessful) error("OpenSky HTTP ${response.code}")
            val root = json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
            return root["states"] as? JsonArray ?: JsonArray(emptyList())
        }
    }

    // ------------------------------------------------------------------ AirLabs live sync

    private fun syncWithAirLabs(flight: Flight, apiKey: String, now: Long): LiveTelemetrySyncResult {
        val iataNum = flight.flightNumber.replace(" ", "").uppercase(Locale.ROOT)
        val url = airLabsFlightBase.toHttpUrl().newBuilder()
            .addQueryParameter("flight_iata", iataNum)
            .addQueryParameter("api_key", apiKey)
            .build()
        val request = Request.Builder().url(url).header("User-Agent", "SkyPulse-Android/3.0").build()
        client.newCall(request).execute().use { resp ->
            if (resp.code == 429) {
                airLabsBlockedUntil = now + HOUR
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
                val code = err.str("code").orEmpty()
                val msg = err.str("message") ?: "unknown error"
                if (code.contains("quota", true) || code.contains("limit", true)) airLabsBlockedUntil = now + 6 * HOUR
                return LiveTelemetrySyncResult(flight, "Feed: ${redact(msg, apiKey)}", false)
            }

            val data = root["response"] as? JsonObject
                ?: return LiveTelemetrySyncResult(flight, "No live update for $iataNum yet.", false)

            val lat = data.dbl("lat")
            val lon = data.dbl("lng")
            val status = data.str("status")?.lowercase(Locale.ROOT).orEmpty()
            val altFeet = ((data.dbl("alt") ?: 0.0) * 3.28084).roundToInt().coerceAtLeast(0)
            val knots = ((data.dbl("speed") ?: 0.0) * 0.539957).roundToInt().coerceAtLeast(0)
            val airborne = status == "en-route" || status == "active"
            val delay = data.int("arr_delayed") ?: data.int("dep_delayed") ?: data.int("delayed") ?: flight.delayMinutes

            val fix = if (lat != null && lon != null && airborne) {
                LiveFix(lat, lon, altFeet, knots, onGround = false, progressPercent = progressFromPosition(flight, lat, lon), atEpochMs = now)
            } else flight.live

            val updated = flight.copy(
                terminal = data.str("dep_terminal") ?: flight.terminal,
                gate = data.str("dep_gate") ?: flight.gate,
                arrivalTerminal = data.str("arr_terminal") ?: flight.arrivalTerminal,
                arrivalGate = data.str("arr_gate") ?: flight.arrivalGate,
                baggageBelt = data.str("arr_baggage") ?: flight.baggageBelt,
                tailNumber = data.str("reg_number") ?: flight.tailNumber,
                aircraftType = flight.aircraftType.ifBlank { data.str("aircraft_icao").orEmpty() },
                delayMinutes = delay.coerceAtLeast(0),
                cancelled = status == "cancelled",
                live = fix,
                sourceNote = "Live Flight Feed"
            )
            return LiveTelemetrySyncResult(updated, "Synced $iataNum live status.", true)
        }
    }

    // ------------------------------------------------------------------ helpers

    private data class Box(val latMin: Double, val latMax: Double, val lonMin: Double, val lonMax: Double)

    private fun expectedPosition(flight: Flight, now: Long): Pair<Double, Double> {
        val last = flight.live?.takeIf { now - it.atEpochMs < 2 * HOUR }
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

    private fun progressFromPosition(flight: Flight, lat: Double, lon: Double): Int {
        val flown = AirportDirectory.distanceKm(flight.origin.lat, flight.origin.lon, lat, lon)
        val remaining = AirportDirectory.distanceKm(lat, lon, flight.destination.lat, flight.destination.lon)
        val total = (flown + remaining).coerceAtLeast(1.0)
        return ((flown / total) * 100.0).roundToInt().coerceIn(1, 99)
    }

    private fun redact(text: String?, secret: String): String? =
        if (text == null || secret.isBlank()) text else text.replace(secret, "***")

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }

    private fun JsonObject.dbl(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull
    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

    private companion object {
        const val HOUR = 3_600_000L
        const val HALF_BOX_DEG = 12.0
    }

    internal fun parseAirLabsQuota(root: JsonObject): AirLabsQuotaSnapshot {
        val keyObj = (root["request"] as? JsonObject)?.get("key") as? JsonObject ?: return AirLabsQuotaSnapshot()
        val monthly = keyObj.int("limits_by_month")?.takeIf { it > 0 }
        val remaining = (keyObj.int("limits_total")
            ?: keyObj.int("limits_remaining")
            ?: keyObj.int("requests_left")
            ?: keyObj.int("remaining"))
            ?.takeIf { rem -> rem >= 0 && (monthly == null || rem <= monthly) }
        return AirLabsQuotaSnapshot(monthlyLimit = monthly, remaining = remaining)
    }
}
