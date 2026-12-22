package com.skypulse.flighttracker.core.telemetry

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
import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.telemetry.providers.AdsbDbMetadataProvider
import com.skypulse.flighttracker.core.telemetry.providers.AdsbFiProvider
import com.skypulse.flighttracker.core.telemetry.providers.AdsbLolProvider
import com.skypulse.flighttracker.core.telemetry.providers.AdsbLolRoutesetProvider
import com.skypulse.flighttracker.core.telemetry.providers.AdsBProviderOutcome
import com.skypulse.flighttracker.core.telemetry.providers.AirLabsQuotaSnapshot
import com.skypulse.flighttracker.core.telemetry.providers.AviationWeatherProvider
import com.skypulse.flighttracker.core.telemetry.providers.FlightSearchCandidate
import com.skypulse.flighttracker.core.telemetry.providers.HexDbMetadataProvider
import com.skypulse.flighttracker.core.telemetry.providers.LiveAdsBProvider
import com.skypulse.flighttracker.core.telemetry.providers.LiveTelemetrySyncResult
import com.skypulse.flighttracker.core.telemetry.providers.MetadataProvider
import com.skypulse.flighttracker.core.telemetry.providers.HttpFetcher
import com.skypulse.flighttracker.core.telemetry.providers.OkHttpFetcher
import com.skypulse.flighttracker.core.telemetry.providers.dblOrNull
import com.skypulse.flighttracker.core.telemetry.providers.intOrNull
import com.skypulse.flighttracker.core.telemetry.providers.longOrNull
import com.skypulse.flighttracker.core.telemetry.providers.strOrNull
import com.skypulse.flighttracker.core.telemetry.providers.OpenSkyAdsBProvider
import com.skypulse.flighttracker.core.telemetry.providers.WeatherProvider
import com.skypulse.flighttracker.feature.addflight.search.FlightFactory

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
