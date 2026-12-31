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
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.telemetry.cache.TelemetryMetadataCache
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
import com.skypulse.flighttracker.core.telemetry.providers.OagScheduleProvider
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
    private val weatherProvider: WeatherProvider = AviationWeatherProvider(httpFetcher),
    private val metadataCache: TelemetryMetadataCache? = null,
    private val oagProvider: OagScheduleProvider = OagScheduleProvider(
        httpFetcher = httpFetcher,
        metadataCache = metadataCache,
        nowMs = nowMs
    )
) {

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var airLabsBlockedUntil = 0L

    @Volatile
    private var secondaryAirLabsBlockedUntil = 0L

    /** Clears cached route/schedule metadata and in-memory weather without touching saved flights or keys. */
    fun clearTelemetryCaches() {
        metadataCache?.clear()
        (weatherProvider as? AviationWeatherProvider)?.clearCache()
    }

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
     * Full telemetry sync: prioritizes AirLabs (primary -> secondary key failover) for gates,
     * terminals, baggage belts, aircraft, delays, and schedule updates, and falls back to the
     * Layer 1 keyless ADS-B chain when AirLabs has no match, is in cooldown, or no key is set.
     *
     * When [manualRefresh] is `true` (user tapped Refresh or just connected an AirLabs key),
     * AirLabs `/flight` -> `/schedules` -> cached `/routes` runs even outside the automatic
     * T-leadHours tracking window so pre-departure (>3h) and recently landed flights can fetch
     * terminal/gate/baggage/aircraft details on demand. Background polling keeps [manualRefresh]
     * `false` to preserve `$0/month` quota discipline.
     */
    suspend fun syncFlight(
        flight: Flight,
        settings: AppSettings,
        manualRefresh: Boolean = false
    ): LiveTelemetrySyncResult =
        withContext(Dispatchers.IO) {
            val now = nowMs()
            val leadHours = settings.effectiveAutoLiveLeadHours
            val inWindow = isInTrackingWindow(flight, now, leadHours)
            val activeKey = resolveActiveAirLabsKey(
                primaryKey = settings.apiKey,
                secondaryKey = settings.secondaryAirLabsApiKey,
                primaryCooldownUntilMs = airLabsBlockedUntil,
                secondaryCooldownUntilMs = secondaryAirLabsBlockedUntil,
                nowMs = now
            )
            if (!inWindow && (!manualRefresh || activeKey == null)) {
                val dep = FlightClock.effectiveDeparture(flight)
                return@withContext LiveTelemetrySyncResult(
                    flight,
                    if (now < dep) "Live tracking starts about $leadHours hours before departure."
                    else "This flight has already landed.",
                    false
                )
            }
            try {
                if (activeKey != null) {
                    val primaryIsSecondary = activeKey != settings.apiKey.trim()
                    val primary = syncWithAirLabs(
                        flight = flight,
                        apiKey = activeKey,
                        now = now,
                        isSecondary = primaryIsSecondary,
                        allowScheduleLookup = manualRefresh,
                        inTrackingWindow = inWindow
                    )
                    if (primary.liveMatchFound) return@withContext primary
                    val fallbackKey = resolveActiveAirLabsKey(
                        primaryKey = settings.apiKey,
                        secondaryKey = settings.secondaryAirLabsApiKey,
                        primaryCooldownUntilMs = if (!primaryIsSecondary) Long.MAX_VALUE else airLabsBlockedUntil,
                        secondaryCooldownUntilMs = if (primaryIsSecondary) Long.MAX_VALUE else secondaryAirLabsBlockedUntil,
                        nowMs = now
                    )
                    if (fallbackKey != null && fallbackKey != activeKey) {
                        val secondary = syncWithAirLabs(
                            flight = flight,
                            apiKey = fallbackKey,
                            now = now,
                            isSecondary = fallbackKey != settings.apiKey.trim(),
                            allowScheduleLookup = manualRefresh,
                            inTrackingWindow = inWindow
                        )
                        if (secondary.liveMatchFound) return@withContext secondary
                    }
                    if (!inWindow) return@withContext primary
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
                    val incoming = enriched.copy(
                        live = fix,
                        sourceNote = "Live ADS-B (${sample.providerName} · $callsign)"
                    )
                    val merged = FlightTelemetryMerger.merge(
                        existing = enriched,
                        incoming = incoming,
                        incomingSource = FlightTelemetryMerger.SOURCE_LIVE_ADSB,
                        nowMs = now
                    ).copy(
                        flownTrack = FlownTrackHelper.appendFix(enriched.flownTrack, fix)
                    )
                    val summary = if (sample.onGround) {
                        "Live radar (${sample.providerName}) • $callsign on ground"
                    } else {
                        "Live radar (${sample.providerName}) • $callsign • ${"%,d".format(Locale.ENGLISH, sample.altitudeFeet)} ft • ${sample.speedKnots} kts"
                    }
                    return LiveTelemetrySyncResult(merged, summary, liveMatchFound = true)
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
        apiKey: String,
        oagApiKey: String = ""
    ): Result<List<FlightSearchCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val normalized = FlightFactory.normalizeFlightNumber(rawFlightNumber)
                ?: error("Enter a valid flight number (e.g. SQ 509 or 6E 1457).")
            val iataCompact = normalized.replace(" ", "").uppercase(Locale.ROOT)
            val icaoCallsign = AirlineDirectory.toIcaoCallsign(normalized)
                .takeIf { it.isNotBlank() && it != iataCompact }
            val key = apiKey.trim()
            val oagKey = oagApiKey.trim()
            val now = nowMs()
            val targetDayEndMs = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

            // Power-user OAG Flight Info API: runs FIRST for tomorrow & future dates when configured
            if (oagKey.isNotBlank() && targetDayEndMs > now + 8 * HOUR && !oagProvider.isInCooldown(now)) {
                val parts = normalized.split(' ')
                if (parts.size == 2) {
                    val oagResults = runCatching {
                        oagProvider.searchByFlightNumber(parts[0], parts[1], date, oagKey)
                    }.getOrDefault(emptyList())
                    if (oagResults.isNotEmpty()) return@runCatching oagResults
                }
            }
            if (key.isBlank()) {
                val keyless = lookupRouteKeyless(normalized).getOrNull()
                if (keyless != null) {
                    val orig = AirportDirectory.findByIata(keyless.originIata)
                    val dest = AirportDirectory.findByIata(keyless.destinationIata)
                    if (orig != null && dest != null) {
                        val airlineCode = normalized.substringBefore(' ')
                        return@runCatching listOf(
                            FlightSearchCandidate(
                                flightNumber = normalized,
                                airlineCode = airlineCode,
                                airlineName = keyless.airlineName
                                    ?: AirlineDirectory.airlineNameFor(airlineCode)
                                    ?: AirportDirectory.airlineNameFor(airlineCode),
                                origin = orig,
                                destination = dest,
                                date = date,
                                departureLocal = LocalTime.of(9, 0),
                                arrivalLocal = null,
                                durationMinutes = AirportDirectory.estimateDurationMinutes(orig, dest),
                                statusLabel = "Route Only",
                                hasScheduleTimes = false
                            )
                        )
                    }
                }
                error("Flight search requires a configured AirLabs or OAG key.")
            }

            val liveMatches = mutableListOf<FlightSearchCandidate>()
            // Use UTC envelope to decide whether to probe live /schedules & /flight;
            // exact date matching below always uses each flight's departure airport local zone.
            val windowStartMs = date.atStartOfDay(ZoneOffset.UTC).minusHours(14).toInstant().toEpochMilli()
            val windowEndMs = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).plusHours(14).toInstant().toEpochMilli()
            val overlapsLiveWindow = windowEndMs >= now - 2 * HOUR && windowStartMs <= now + 10 * HOUR

            if (overlapsLiveWindow) {
                val schedList = runCatching {
                    fetchAirLabsArray(
                        airLabsSchedulesBase,
                        mapOf("flight_iata" to iataCompact, "limit" to "$AIRLABS_PAGE_LIMIT", "api_key" to key),
                        key
                    )
                }.getOrDefault(JsonArray(emptyList()))
                for (el in schedList) {
                    val obj = el as? JsonObject ?: continue
                    if (!matchesFlightNumber(obj, normalized, icaoCallsign)) continue
                    if (!matchesAirportLocalDate(obj, date)) continue
                    parseCandidate(obj, date)?.let(liveMatches::add)
                }

                if (liveMatches.isEmpty()) {
                    fetchAirLabsObject(airLabsFlightBase, mapOf("flight_iata" to iataCompact, "api_key" to key), key)
                        ?.let { obj ->
                            if (matchesFlightNumber(obj, normalized, icaoCallsign) &&
                                matchesAirportLocalDate(obj, date)
                            ) {
                                parseCandidate(obj, date)?.let(liveMatches::add)
                            }
                        }
                }
            }

            if (liveMatches.isNotEmpty()) {
                return@runCatching mergeScheduleAndRouteCandidates(liveMatches, emptyList())
            }

            // Mandatory full-day fallback to /api/v9/routes (7-day cached)
            var routeObjs = fetchAirLabsRoutesPaginated(
                cacheKey = "ROUTES_FLIGHT_$iataCompact",
                baseParams = mapOf("flight_iata" to iataCompact),
                apiKey = key
            )
            if (routeObjs.isEmpty() && icaoCallsign != null) {
                routeObjs = fetchAirLabsRoutesPaginated(
                    cacheKey = "ROUTES_FLIGHT_ICAO_$icaoCallsign",
                    baseParams = mapOf("flight_icao" to icaoCallsign),
                    apiKey = key
                )
            }
            val routeMatches = routeObjs.mapNotNull { obj ->
                if (!operatesOnDay(obj, date)) return@mapNotNull null
                if (!matchesFlightNumber(obj, normalized, icaoCallsign)) return@mapNotNull null
                parseCandidate(obj, date)
            }

            if (routeMatches.isNotEmpty()) {
                return@runCatching mergeScheduleAndRouteCandidates(emptyList(), routeMatches)
            }

            // Keyless Layer 2 fallback so the user gets a pre-filled manual entry instead of a dead end.
            val keyless = lookupRouteKeyless(normalized).getOrNull()
            if (keyless != null) {
                val orig = AirportDirectory.findByIata(keyless.originIata)
                val dest = AirportDirectory.findByIata(keyless.destinationIata)
                if (orig != null && dest != null) {
                    val airlineCode = normalized.substringBefore(' ')
                    return@runCatching listOf(
                        FlightSearchCandidate(
                            flightNumber = normalized,
                            airlineCode = airlineCode,
                            airlineName = keyless.airlineName
                                ?: AirlineDirectory.airlineNameFor(airlineCode)
                                ?: AirportDirectory.airlineNameFor(airlineCode),
                            origin = orig,
                            destination = dest,
                            date = date,
                            departureLocal = LocalTime.of(9, 0),
                            arrivalLocal = null,
                            durationMinutes = AirportDirectory.estimateDurationMinutes(orig, dest),
                            statusLabel = "Route Only",
                            hasScheduleTimes = false
                        )
                    )
                }
            }
            emptyList()
        }
    }

    /** Searches flights between [origin] and [destination] for [date] using OAG (future-date primary) -> AirLabs. */
    suspend fun searchByRoute(
        origin: Airport,
        destination: Airport,
        date: LocalDate,
        apiKey: String,
        oagApiKey: String = ""
    ): Result<List<FlightSearchCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val key = apiKey.trim()
            val oagKey = oagApiKey.trim()

            val now = nowMs()
            val originZone = safeZoneId(origin.zoneId)
            val targetDayStartMs = date.atStartOfDay(originZone).toInstant().toEpochMilli()
            val targetDayEndMs = date.plusDays(1).atStartOfDay(originZone).toInstant().toEpochMilli()

            // Power-user OAG Flight Info API: runs FIRST for tomorrow & future dates when configured
            if (oagKey.isNotBlank() && targetDayEndMs > now + 8 * HOUR && !oagProvider.isInCooldown(now)) {
                val oagResults = runCatching {
                    oagProvider.searchByRoute(origin, destination, date, oagKey)
                }.getOrDefault(emptyList())
                if (oagResults.isNotEmpty()) return@runCatching oagResults
            }

            if (key.isBlank()) error("Route search requires a configured AirLabs or OAG key.")

            val scheduleCandidates = mutableListOf<FlightSearchCandidate>()
            if (targetDayEndMs >= now - 2 * HOUR && targetDayStartMs <= now + 10 * HOUR) {
                val sched = runCatching {
                    fetchAirLabsArray(
                        airLabsSchedulesBase,
                        mapOf(
                            "dep_iata" to origin.iata,
                            "arr_iata" to destination.iata,
                            "limit" to "$AIRLABS_PAGE_LIMIT",
                            "api_key" to key
                        ),
                        key
                    )
                }.getOrDefault(JsonArray(emptyList()))
                for (el in sched) {
                    val obj = el as? JsonObject ?: continue
                    if (!matchesAirportLocalDate(obj, date, origin)) continue
                    parseCandidate(obj, date, origin, destination)?.let(scheduleCandidates::add)
                }
            }

            // Always ALSO fetch /api/v9/routes whenever targetDayEndMs exceeds the live schedules horizon
            // (so tomorrow & today's afternoon/evening departures are never truncated).
            val routeCandidates = mutableListOf<FlightSearchCandidate>()
            if (targetDayEndMs > now + 8 * HOUR || scheduleCandidates.isEmpty()) {
                val routeObjs = fetchAirLabsRoutesPaginated(
                    cacheKey = "ROUTES_${origin.iata}_${destination.iata}",
                    baseParams = mapOf(
                        "dep_iata" to origin.iata,
                        "arr_iata" to destination.iata
                    ),
                    apiKey = key
                )
                for (obj in routeObjs) {
                    if (!operatesOnDay(obj, date)) continue
                    parseCandidate(obj, date, origin, destination)?.let(routeCandidates::add)
                }
            }

            mergeScheduleAndRouteCandidates(scheduleCandidates, routeCandidates)
        }
    }

    /**
     * Searches flights operated by [airlineIata] on [date], optionally filtered by departure airport.
     * Uses OAG first when configured for future dates, then falls back to AirLabs /schedules + /routes.
     */
    suspend fun searchByAirline(
        airlineIata: String,
        date: LocalDate,
        apiKey: String,
        oagApiKey: String = "",
        airportFilterIata: String? = null
    ): Result<List<FlightSearchCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val carrier = airlineIata.trim().uppercase(Locale.ROOT)
            val filterAirport = airportFilterIata?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
            val key = apiKey.trim()
            val oagKey = oagApiKey.trim()
            val now = nowMs()
            val targetDayEndMs = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

            if (oagKey.isNotBlank() && targetDayEndMs > now + 8 * HOUR && !oagProvider.isInCooldown(now)) {
                val oagResults = runCatching {
                    oagProvider.searchByAirline(carrier, date, oagKey, filterAirport)
                }.getOrDefault(emptyList())
                if (oagResults.isNotEmpty()) return@runCatching oagResults
            }

            if (key.isBlank()) error("Airline search requires a configured AirLabs or OAG key.")

            val schedParams = buildMap {
                put("airline_iata", carrier)
                if (filterAirport != null) put("dep_iata", filterAirport)
                put("limit", "$AIRLABS_PAGE_LIMIT")
                put("api_key", key)
            }
            val sched = runCatching {
                fetchAirLabsArray(airLabsSchedulesBase, schedParams, key)
            }.getOrDefault(JsonArray(emptyList()))
            val scheduleCandidates = sched.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                if (!matchesAirportLocalDate(obj, date)) return@mapNotNull null
                parseCandidate(obj, date)
            }

            val routeParams = buildMap {
                put("airline_iata", carrier)
                if (filterAirport != null) put("dep_iata", filterAirport)
            }
            val routeObjs = fetchAirLabsRoutesPaginated(
                cacheKey = "ROUTES_AL_${carrier}_${filterAirport.orEmpty()}",
                baseParams = routeParams,
                apiKey = key
            )
            val routeCandidates = routeObjs.mapNotNull { obj ->
                if (!operatesOnDay(obj, date)) return@mapNotNull null
                parseCandidate(obj, date)
            }

            mergeScheduleAndRouteCandidates(scheduleCandidates, routeCandidates)
        }
    }

    /**
     * Fetches paginated `/api/v9/routes` entries (up to [MAX_ROUTE_PAGES] pages × 50 rows = 150 max)
     * and caches the combined JSON array in [metadataCache] for 7 days.
     */
    internal suspend fun fetchAirLabsRoutesPaginated(
        cacheKey: String,
        baseParams: Map<String, String>,
        apiKey: String
    ): List<JsonObject> {
        metadataCache?.getAirLabsRoute(cacheKey)?.let { cachedJson ->
            runCatching {
                json.parseToJsonElement(cachedJson).jsonArray.mapNotNull { it as? JsonObject }
            }.getOrNull()?.let { return it }
        }

        val combined = fetchPaginatedPages(maxPages = MAX_ROUTE_PAGES) { offset ->
            val params = baseParams.toMutableMap().apply {
                put("limit", "$AIRLABS_PAGE_LIMIT")
                if (offset > 0) put("offset", "$offset")
                put("api_key", apiKey)
            }
            val (arr, hasMore) = fetchAirLabsArrayWithMeta(airLabsRoutesBase, params, apiKey)
            val objs = arr.mapNotNull { it as? JsonObject }
            objs to hasMore
        }

        if (combined.isNotEmpty() && metadataCache != null) {
            runCatching {
                metadataCache?.putAirLabsRoute(cacheKey, JsonArray(combined).toString())
            }
        }
        return combined
    }

    /**
     * Pure pagination loop capped at [maxPages] (3 pages × 50 = 150 rows max).
     * Advances `offset` by [pageSize] while `hasMore` is true or the page was full.
     */
    internal fun <T> fetchPaginatedPages(
        maxPages: Int = MAX_ROUTE_PAGES,
        pageSize: Int = AIRLABS_PAGE_LIMIT,
        fetchPage: (offset: Int) -> Pair<List<T>, Boolean>
    ): List<T> {
        val all = mutableListOf<T>()
        for (page in 0 until maxPages) {
            val offset = page * pageSize
            val (rows, hasMore) = fetchPage(offset)
            if (rows.isEmpty()) break
            all.addAll(rows)
            if (!hasMore && rows.size < pageSize) break
        }
        return all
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

    private fun fetchAirLabsArray(base: String, params: Map<String, String>, secret: String): JsonArray =
        fetchAirLabsArrayWithMeta(base, params, secret).first

    private fun fetchAirLabsArrayWithMeta(
        base: String,
        params: Map<String, String>,
        secret: String
    ): Pair<JsonArray, Boolean> {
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
            val arr = root["response"] as? JsonArray ?: JsonArray(emptyList())
            val reqObj = root["request"] as? JsonObject
            val hasMore = (reqObj?.get("has_more") as? JsonPrimitive)?.contentOrNull?.equals("true", true) == true
            return arr to hasMore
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

        val depRaw = obj.strOrNull("dep_time")
        val hasDepTime = !depRaw.isNullOrBlank() && parseClockTime(depRaw) != null
        val depLocal = parseClockTime(depRaw) ?: LocalTime.of(9, 0)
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
            terminal = parseTerminal(obj, "dep_terminal", "dep_terminals"),
            gate = obj.strOrNull("dep_gate").orEmpty(),
            arrivalTerminal = parseTerminal(obj, "arr_terminal", "arr_terminals"),
            arrivalGate = obj.strOrNull("arr_gate").orEmpty(),
            baggageBelt = obj.strOrNull("arr_baggage").orEmpty(),
            aircraftType = obj.strOrNull("aircraft_icao") ?: obj.strOrNull("aircraft_iata").orEmpty(),
            durationMinutes = duration,
            delayMinutes = delay.coerceAtLeast(0),
            statusLabel = statusLabel,
            csFlightIata = obj.strOrNull("cs_flight_iata").orEmpty().trim().uppercase(Locale.ROOT),
            csAirlineIata = obj.strOrNull("cs_airline_iata").orEmpty().trim().uppercase(Locale.ROOT),
            hasScheduleTimes = hasDepTime
        )
    }

    internal fun operatesOnDay(obj: JsonObject, date: LocalDate): Boolean {
        val daysArr = obj["days"] as? JsonArray ?: return true
        if (daysArr.isEmpty()) return true
        val targetDayName = date.dayOfWeek.name.take(3).lowercase(Locale.ROOT)
        val targetDayIso = date.dayOfWeek.value // 1=Mon .. 7=Sun
        return daysArr.any { el ->
            val prim = el as? JsonPrimitive ?: return@any false
            val intVal = prim.intOrNull
            if (intVal != null) return@any intVal == targetDayIso
            val raw = prim.contentOrNull?.trim()?.lowercase(Locale.ROOT) ?: return@any false
            raw.toIntOrNull()?.let { return@any it == targetDayIso }
            raw.take(3) == targetDayName
        }
    }

    /**
     * Checks whether a live AirLabs `/schedules` or `/flight` entry belongs to [targetDate]
     * in the **departure airport's local timezone** (NOT UTC and NOT device local time).
     * If `dep_time` lacks a calendar date prefix, returns `true` (caller already scoped query).
     */
    internal fun matchesAirportLocalDate(
        obj: JsonObject,
        targetDate: LocalDate,
        fallbackOrigin: Airport? = null
    ): Boolean {
        val depRaw = obj.strOrNull("dep_time")?.trim()
        if (!depRaw.isNullOrBlank()) {
            val datePrefix = Regex("^(\\d{4}-\\d{2}-\\d{2})").find(depRaw)?.groupValues?.get(1)
            if (datePrefix != null) {
                return runCatching { LocalDate.parse(datePrefix) == targetDate }.getOrDefault(false)
            }
        }
        val depTs = obj.longOrNull("dep_time_ts")
        if (depTs != null && depTs > 0L) {
            val originZone = safeZoneId(
                AirportDirectory.findByIata(obj.strOrNull("dep_iata"))?.zoneId ?: fallbackOrigin?.zoneId
            )
            val localDate = Instant.ofEpochSecond(depTs).atZone(originZone).toLocalDate()
            return localDate == targetDate
        }
        return true
    }

    internal fun safeZoneId(zoneId: String?): ZoneId =
        zoneId?.takeIf { it.isNotBlank() }?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: ZoneOffset.UTC

    internal fun matchesFlightNumber(
        obj: JsonObject,
        normalizedQuery: String,
        icaoQuery: String? = null
    ): Boolean {
        val targetCompact = normalizedQuery.replace(" ", "").uppercase(Locale.ROOT)
        val rawNum = obj.strOrNull("flight_iata")
            ?: run {
                val al = obj.strOrNull("airline_iata")
                val num = obj.strOrNull("flight_number")
                if (al != null && num != null) "$al$num" else null
            }
        val numCompact = rawNum?.let { FlightFactory.normalizeFlightNumber(it) }
            ?.replace(" ", "")?.uppercase(Locale.ROOT)
        val csCompact = obj.strOrNull("cs_flight_iata")
            ?.let { FlightFactory.normalizeFlightNumber(it) }
            ?.replace(" ", "")?.uppercase(Locale.ROOT)
        if (numCompact == targetCompact || csCompact == targetCompact) return true
        if (!icaoQuery.isNullOrBlank()) {
            val objIcao = obj.strOrNull("flight_icao")?.replace(" ", "")?.uppercase(Locale.ROOT)
            val csIcao = obj.strOrNull("cs_flight_icao")?.replace(" ", "")?.uppercase(Locale.ROOT)
            if (objIcao == icaoQuery || csIcao == icaoQuery) return true
        }
        return false
    }

    private fun parseClockTime(raw: String?): LocalTime? {
        if (raw.isNullOrBlank()) return null
        val m = Regex("(\\d{1,2}):(\\d{2})").find(raw) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        return runCatching { LocalTime.of(h, min) }.getOrNull()
    }

    /**
     * Merges live `/schedules` candidates with full-day `/routes` candidates:
     *  - Keeps the live `/schedules` entry when both exist (preserving live gate/terminal/delay/status),
     *    backfilling `aircraftType` from `/routes` when blank.
     *  - Deduplicates by operating flight (`flightNumber`) OR same `(origin, dest, dep_time within +-20 min)`.
     *  - Collects codeshare flight numbers on the operating carrier.
     *  - Sorts chronologically by `departureLocal`.
     */
    internal fun mergeScheduleAndRouteCandidates(
        scheduleCandidates: List<FlightSearchCandidate>,
        routeCandidates: List<FlightSearchCandidate>
    ): List<FlightSearchCandidate> {
        val mergedSched = deduplicateAndSort(scheduleCandidates)
        val mergedRoutes = deduplicateAndSort(routeCandidates)
        val result = mergedSched.toMutableList()

        for (route in mergedRoutes) {
            val matchIdx = result.indexOfFirst { live ->
                live.origin.iata == route.origin.iata &&
                    live.destination.iata == route.destination.iata &&
                    (live.flightNumber == route.flightNumber ||
                        withinMinutes(live.departureLocal, route.departureLocal, 20))
            }
            if (matchIdx >= 0) {
                val live = result[matchIdx]
                val backfilledAircraft = live.aircraftType.ifBlank { route.aircraftType }
                val mergedCodeshares = (live.codeshareFlights + route.codeshareFlights +
                    listOfNotNull(route.flightNumber.takeIf { it != live.flightNumber }))
                    .distinct()
                result[matchIdx] = live.copy(
                    aircraftType = backfilledAircraft,
                    codeshareFlights = mergedCodeshares
                )
            } else {
                result.add(route)
            }
        }
        return result.sortedBy { it.departureLocal }
    }

    private fun withinMinutes(a: LocalTime, b: LocalTime, toleranceMinutes: Int): Boolean {
        val diff = abs(a.toSecondOfDay() - b.toSecondOfDay()) / 60
        return diff <= toleranceMinutes || (1440 - diff) <= toleranceMinutes
    }

    internal fun deduplicateAndSort(list: List<FlightSearchCandidate>): List<FlightSearchCandidate> {
        val grouped = list.groupBy { "${it.origin.iata}|${it.destination.iata}|${it.departureLocal}" }
        return grouped.values.map { group ->
            val operating = group.firstOrNull { it.csFlightIata.isBlank() && it.csAirlineIata.isBlank() }
                ?: group.first()
            val others = group
                .filter { it.flightNumber != operating.flightNumber }
                .map { it.flightNumber }
                .distinct()
            if (others.isNotEmpty()) {
                operating.copy(codeshareFlights = others)
            } else {
                operating
            }
        }.sortedBy { it.departureLocal }
    }

    // ------------------------------------------------------------------ AirLabs live sync

    private suspend fun syncWithAirLabs(
        flight: Flight,
        apiKey: String,
        now: Long,
        isSecondary: Boolean = false,
        allowScheduleLookup: Boolean = false,
        inTrackingWindow: Boolean = true
    ): LiveTelemetrySyncResult {
        val iataNum = flight.flightNumber.replace(" ", "").uppercase(Locale.ROOT)
        val icaoCallsign = AirlineDirectory.toIcaoCallsign(flight.flightNumber)
            .takeIf { it.isNotBlank() && it != iataNum }
        val flightDate = Instant.ofEpochMilli(flight.departureEpochMs)
            .atZone(flight.origin.zone)
            .toLocalDate()
        val dep = FlightClock.effectiveDeparture(flight)
        val arr = FlightClock.effectiveArrival(flight)
        val nearLiveFlightWindow = inTrackingWindow || (now >= dep - 2 * HOUR && now <= arr + 2 * HOUR)
        val withinScheduleHorizon = now >= dep - 36 * HOUR && now <= arr + 24 * HOUR

        var merged = flight
        var liveMatched = false
        var routeMatched = false
        var staticBackfilled = false
        var sameRouteScheduleSample: JsonObject? = null
        var rateLimitedMessage: String? = null

        fun markCooldown(durationMs: Long) {
            if (isSecondary) {
                secondaryAirLabsBlockedUntil = now + durationMs
            } else {
                airLabsBlockedUntil = now + durationMs
            }
        }

        // 1) Live /api/v9/flight lookup when inside or near the live tracking window
        if (nearLiveFlightWindow) {
            val url = airLabsFlightBase.toHttpUrl().newBuilder()
                .addQueryParameter("flight_iata", iataNum)
                .addQueryParameter("api_key", apiKey)
                .build()
            val request = Request.Builder().url(url).header("User-Agent", AppConfig.USER_AGENT).build()
            client.newCall(request).execute().use { resp ->
                if (resp.code == 429) {
                    markCooldown(AppConfig.AIRLABS_RATE_LIMIT_COOLDOWN_MS)
                    onAirLabsCall?.invoke(AirLabsQuotaSnapshot())
                    return LiveTelemetrySyncResult(flight, "Monthly flight feed limit reached; using fallback radar.", false)
                }
                if (!resp.isSuccessful) {
                    onAirLabsCall?.invoke(AirLabsQuotaSnapshot())
                    if (!allowScheduleLookup) {
                        return LiveTelemetrySyncResult(flight, "Flight feed HTTP ${resp.code}", false)
                    }
                } else {
                    val root = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                    onAirLabsCall?.invoke(parseAirLabsQuota(root))
                    val err = root["error"] as? JsonObject
                    if (err != null) {
                        val code = err.strOrNull("code").orEmpty()
                        val msg = err.strOrNull("message") ?: "unknown error"
                        if (code.contains("quota", true) || code.contains("limit", true)) {
                            markCooldown(AppConfig.AIRLABS_QUOTA_COOLDOWN_MS)
                            return LiveTelemetrySyncResult(flight, "Feed: ${redact(msg, apiKey)}", false)
                        }
                        if (!allowScheduleLookup) {
                            return LiveTelemetrySyncResult(flight, "Feed: ${redact(msg, apiKey)}", false)
                        }
                    } else {
                        val data = root["response"] as? JsonObject
                        if (data != null && matchesFlightLeg(data, flight, flightDate)) {
                            merged = applyAirLabsPayload(merged, data, now, flightDate, allowLiveFields = true)
                            liveMatched = true
                        }
                    }
                }
            }
        }

        // 2) Live /api/v9/schedules lookup (carries upcoming gates, terminals, baggage belts, delays
        //    and recent landed arrivals matched accurately by airport-local date & route)
        val needsOperationalFill = merged.terminal.isBlank() ||
            merged.gate.isBlank() ||
            merged.arrivalTerminal.isBlank() ||
            merged.baggageBelt.isBlank() ||
            merged.aircraftType.isBlank()
        val shouldCheckSchedules = (withinScheduleHorizon || (allowScheduleLookup && needsOperationalFill)) &&
            ((allowScheduleLookup && (!liveMatched || needsOperationalFill)) || (!allowScheduleLookup && !liveMatched))

        if (shouldCheckSchedules) {
            val schedList = runCatching {
                fetchAirLabsArray(
                    airLabsSchedulesBase,
                    mapOf("flight_iata" to iataNum, "limit" to "$AIRLABS_PAGE_LIMIT", "api_key" to apiKey),
                    apiKey
                )
            }.onFailure { err ->
                val msg = err.message.orEmpty()
                if (msg.contains("rate limit", true) || msg.contains("quota", true)) {
                    markCooldown(AppConfig.AIRLABS_RATE_LIMIT_COOLDOWN_MS)
                    rateLimitedMessage = "Monthly flight feed limit reached; using fallback radar."
                }
            }.getOrDefault(JsonArray(emptyList()))

            var exactMatch: JsonObject? = null
            for (el in schedList) {
                val obj = el as? JsonObject ?: continue
                if (!matchesFlightNumber(obj, flight.flightNumber, icaoCallsign)) continue
                if (!matchesRouteAirports(obj, flight)) continue
                if (sameRouteScheduleSample == null) sameRouteScheduleSample = obj
                if (matchesAirportLocalDate(obj, flightDate, flight.origin)) {
                    exactMatch = obj
                    break
                }
            }
            if (exactMatch != null) {
                merged = applyAirLabsPayload(merged, exactMatch, now, flightDate, allowLiveFields = true)
                liveMatched = true
            }
        }

        val limitMsg = rateLimitedMessage
        if (limitMsg != null && !liveMatched) {
            return LiveTelemetrySyncResult(flight, limitMsg, false)
        }

        // 3) On manual refresh, also consult 7-day-cached /api/v9/routes whenever no live leg matched
        //    OR static route fields (terminal, arrival terminal, aircraft) are still blank.
        val needsStaticRouteFill = merged.terminal.isBlank() ||
            merged.arrivalTerminal.isBlank() ||
            merged.aircraftType.isBlank()
        if (allowScheduleLookup && (!liveMatched || needsStaticRouteFill)) {
            var routeObjs = runCatching {
                fetchAirLabsRoutesPaginated(
                    cacheKey = "ROUTES_FLIGHT_$iataNum",
                    baseParams = mapOf("flight_iata" to iataNum),
                    apiKey = apiKey
                )
            }.getOrDefault(emptyList())
            if (routeObjs.isEmpty() && icaoCallsign != null) {
                routeObjs = runCatching {
                    fetchAirLabsRoutesPaginated(
                        cacheKey = "ROUTES_FLIGHT_ICAO_$icaoCallsign",
                        baseParams = mapOf("flight_icao" to icaoCallsign),
                        apiKey = apiKey
                    )
                }.getOrDefault(emptyList())
            }
            val routeMatch = routeObjs.firstOrNull { obj ->
                operatesOnDay(obj, flightDate) &&
                    matchesFlightNumber(obj, flight.flightNumber, icaoCallsign) &&
                    matchesRouteAirports(obj, flight)
            }
            if (routeMatch != null) {
                merged = if (!liveMatched) {
                    applyAirLabsPayload(merged, routeMatch, now, flightDate, allowLiveFields = false)
                } else {
                    applyStaticRouteBackfill(merged, routeMatch, now)
                }
                routeMatched = true
            }
        }

        // 4) Zero-extra-call static backfill: if tomorrow/future leg is beyond AirLabs' ~10h
        //    /schedules horizon and /routes omitted dep_terminals/arr_terminals/aircraft_icao,
        //    fill ONLY blank static terminal & aircraft fields from same-flight same-route /schedules
        //    (NEVER copying another day's gate, baggage belt, delay, status, or times).
        val staticSample = sameRouteScheduleSample
        if (allowScheduleLookup && !liveMatched && staticSample != null &&
            (merged.terminal.isBlank() || merged.arrivalTerminal.isBlank() || merged.aircraftType.isBlank())
        ) {
            val beforeStatic = merged
            merged = applyStaticRouteBackfill(merged, staticSample, now)
            if (merged != beforeStatic) staticBackfilled = true
        }

        val anyMatch = liveMatched || routeMatched || staticBackfilled
        if (!anyMatch) {
            return LiveTelemetrySyncResult(
                flight,
                if (allowScheduleLookup) "No AirLabs update for $iataNum on ${flight.flightDate} yet."
                else "No live update for $iataNum yet.",
                false
            )
        }

        val diff = com.skypulse.flighttracker.core.storage.flights.describeMergedFlightChanges(flight, merged)
        val isBeforeLiveWindow = now < dep - 10 * HOUR
        val summary = when {
            liveMatched && diff.isNotBlank() -> "Updated $iataNum via AirLabs ($diff)"
            liveMatched -> "Synced $iataNum live status."
            diff.isNotBlank() && isBeforeLiveWindow -> "Updated $iataNum ($diff) · Live gate opens ~10h before dep"
            diff.isNotBlank() -> "Updated $iataNum schedule ($diff)"
            isBeforeLiveWindow -> "$iataNum schedule up to date · Live gate opens ~10h before dep"
            else -> "$iataNum schedule up to date."
        }
        return LiveTelemetrySyncResult(merged, summary, true)
    }

    internal fun parseTerminal(obj: JsonObject, singularKey: String, pluralKey: String): String {
        obj.strOrNull(singularKey)?.let { return it }
        val pluralEl = obj[pluralKey] ?: return ""
        if (pluralEl is JsonPrimitive) {
            return pluralEl.contentOrNull?.trim()?.takeIf { it.isNotBlank() && it != "null" }.orEmpty()
        }
        val arr = pluralEl as? JsonArray ?: return ""
        return arr.firstNotNullOfOrNull { el ->
            (el as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotBlank() && it != "null" }
        }.orEmpty()
    }

    private fun applyStaticRouteBackfill(base: Flight, data: JsonObject, now: Long): Flight {
        val depTerm = parseTerminal(data, "dep_terminal", "dep_terminals")
        val arrTerm = parseTerminal(data, "arr_terminal", "arr_terminals")
        val aircraft = data.strOrNull("aircraft_icao") ?: data.strOrNull("aircraft_iata").orEmpty()
        val nextTerminal = base.terminal.ifBlank { depTerm }
        val nextArrTerminal = base.arrivalTerminal.ifBlank { arrTerm }
        val nextAircraft = base.aircraftType.ifBlank { aircraft }
        if (nextTerminal == base.terminal &&
            nextArrTerminal == base.arrivalTerminal &&
            nextAircraft == base.aircraftType
        ) {
            return base
        }
        return base.copy(
            terminal = nextTerminal,
            arrivalTerminal = nextArrTerminal,
            aircraftType = nextAircraft,
            lastUpdatedEpochMs = now
        )
    }

    private fun matchesRouteAirports(obj: JsonObject, flight: Flight): Boolean {
        val depIata = obj.strOrNull("dep_iata")
        if (depIata != null && !depIata.equals(flight.origin.iata, ignoreCase = true)) return false
        val arrIata = obj.strOrNull("arr_iata")
        if (arrIata != null && !arrIata.equals(flight.destination.iata, ignoreCase = true)) return false
        return true
    }

    private fun matchesFlightLeg(obj: JsonObject, flight: Flight, flightDate: LocalDate): Boolean {
        if (!matchesRouteAirports(obj, flight)) return false
        return matchesAirportLocalDate(obj, flightDate, flight.origin)
    }

    private fun applyAirLabsPayload(
        base: Flight,
        data: JsonObject,
        now: Long,
        flightDate: LocalDate,
        allowLiveFields: Boolean = true
    ): Flight {
        val lat = if (allowLiveFields) data.dblOrNull("lat") else null
        val lon = if (allowLiveFields) data.dblOrNull("lng") else null
        val status = if (allowLiveFields) data.strOrNull("status")?.lowercase(Locale.ROOT).orEmpty() else ""
        val altFeet = ((data.dblOrNull("alt") ?: 0.0) * 3.28084).roundToInt().coerceAtLeast(0)
        val knots = ((data.dblOrNull("speed") ?: 0.0) * 0.539957).roundToInt().coerceAtLeast(0)
        val airborne = allowLiveFields && (status == "en-route" || status == "active")

        val explicitDelay = if (allowLiveFields) {
            data.intOrNull("arr_delayed")
                ?: data.intOrNull("dep_delayed")
                ?: data.intOrNull("delayed")
        } else null
        val estimatedDelay = if (allowLiveFields && explicitDelay == null) {
            val schedTs = data.longOrNull("dep_time_ts")
            val estTs = data.longOrNull("dep_estimated_ts")
            if (schedTs != null && estTs != null && estTs > schedTs) {
                ((estTs - schedTs) / 60L).toInt()
            } else null
        } else null
        val delay = explicitDelay ?: estimatedDelay ?: base.delayMinutes

        val fix = if (lat != null && lon != null && airborne) {
            LiveFix(
                lat = lat,
                lon = lon,
                altitudeFeet = altFeet,
                speedKnots = knots,
                onGround = false,
                progressPercent = progressFromPosition(base, lat, lon),
                atEpochMs = now,
                providerName = "AirLabs"
            )
        } else null

        var updatedDepMs = base.departureEpochMs
        var updatedArrMs = base.arrivalEpochMs
        val depLocal = parseClockTime(data.strOrNull("dep_time"))
        if (depLocal != null) {
            val arrLocal = parseClockTime(data.strOrNull("arr_time"))
            val rebuilt = FlightFactory.create(
                flightNumber = base.flightNumber,
                origin = base.origin,
                destination = base.destination,
                date = flightDate,
                departureLocal = depLocal,
                arrivalLocal = arrLocal
            )
            updatedDepMs = rebuilt.departureEpochMs
            updatedArrMs = if (arrLocal != null) {
                rebuilt.arrivalEpochMs
            } else {
                val durMin = data.intOrNull("duration")?.takeIf { it > 0 }
                if (durMin != null) rebuilt.departureEpochMs + durMin * 60_000L else rebuilt.arrivalEpochMs
            }
        }

        val reg = if (allowLiveFields) data.strOrNull("reg_number") else null
        val hex = if (allowLiveFields) data.strOrNull("hex")?.lowercase(Locale.ROOT) else null
        val incoming = base.copy(
            departureEpochMs = updatedDepMs,
            arrivalEpochMs = updatedArrMs,
            terminal = parseTerminal(data, "dep_terminal", "dep_terminals"),
            gate = if (allowLiveFields) data.strOrNull("dep_gate").orEmpty() else "",
            arrivalTerminal = parseTerminal(data, "arr_terminal", "arr_terminals"),
            arrivalGate = if (allowLiveFields) data.strOrNull("arr_gate").orEmpty() else "",
            baggageBelt = if (allowLiveFields) data.strOrNull("arr_baggage").orEmpty() else "",
            tailNumber = reg.orEmpty(),
            aircraftRegistration = reg,
            icao24Hex = hex,
            aircraftType = data.strOrNull("aircraft_icao") ?: data.strOrNull("aircraft_iata").orEmpty(),
            delayMinutes = delay.coerceAtLeast(0),
            cancelled = allowLiveFields && status == "cancelled",
            live = fix,
            sourceNote = if (allowLiveFields) "Live Flight Feed" else "AirLabs Schedule"
        )
        val merged = FlightTelemetryMerger.merge(
            existing = base,
            incoming = incoming,
            incomingSource = FlightTelemetryMerger.SOURCE_AIRLABS,
            nowMs = now
        )
        return if (fix != null && airborne) {
            merged.copy(flownTrack = FlownTrackHelper.appendFix(merged.flownTrack, fix))
        } else {
            merged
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

    companion object {
        private const val HOUR = 3_600_000L
        private const val AIRLABS_PAGE_LIMIT = 50
        private const val MAX_ROUTE_PAGES = 3

        /**
         * Pure-Kotlin AirLabs API key selection & failover helper.
         * Prefers [primaryKey] when present and not in cooldown; switches to [secondaryKey] when
         * the primary key is blank, rate-limited (HTTP 429), or quota-exhausted.
         */
        fun resolveActiveAirLabsKey(
            primaryKey: String,
            secondaryKey: String,
            primaryCooldownUntilMs: Long,
            secondaryCooldownUntilMs: Long,
            nowMs: Long
        ): String? {
            val primary = primaryKey.trim()
            if (primary.isNotBlank() && nowMs >= primaryCooldownUntilMs) return primary
            val secondary = secondaryKey.trim()
            if (secondary.isNotBlank() && nowMs >= secondaryCooldownUntilMs) return secondary
            return null
        }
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
