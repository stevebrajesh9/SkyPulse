package com.skypulse.flighttracker.core.telemetry.providers

import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.telemetry.cache.TelemetryMetadataCache
import com.skypulse.flighttracker.feature.addflight.search.FlightFactory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

/**
 * Optional power-user schedule provider backed by OAG Flight Info API ($0 free tier: 1,000 calls/mo).
 *
 * Used strictly as the primary future-date source when the user has entered an OAG Subscription-Key
 * inside the hidden Power-User Data Sources section. Falls back seamlessly to AirLabs / keyless L2.
 */
class OagScheduleProvider(
    private val httpFetcher: HttpFetcher,
    private val baseUrl: String = BASE_URL,
    private val metadataCache: TelemetryMetadataCache? = null,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var rateLimitedUntilMs: Long = 0L

    fun isInCooldown(now: Long = nowMs()): Boolean = now < rateLimitedUntilMs

    suspend fun searchByRoute(
        origin: Airport,
        destination: Airport,
        localDate: LocalDate,
        apiKey: String
    ): List<FlightSearchCandidate> {
        val key = apiKey.trim()
        if (key.isBlank() || isInCooldown()) return emptyList()
        val cacheKey = "OAG_ROUTE_${origin.iata}_${destination.iata}_$localDate"
        val items = fetchCachedOrLive(
            cacheKey = cacheKey,
            params = mapOf(
                "DepartureAirport" to origin.iata,
                "ArrivalAirport" to destination.iata,
                "DepartureDateTime" to localDate.toString(),
                "CodeType" to "IATA",
                "Limit" to "$PAGE_LIMIT"
            ),
            apiKey = key
        )
        return parseAndDedupe(items, localDate, origin, destination)
    }

    suspend fun searchByFlightNumber(
        carrierIata: String,
        digits: String,
        localDate: LocalDate,
        apiKey: String
    ): List<FlightSearchCandidate> {
        val key = apiKey.trim()
        if (key.isBlank() || isInCooldown()) return emptyList()
        val carrier = carrierIata.trim().uppercase(Locale.ROOT)
        val num = digits.trim()
        if (carrier.isBlank() || num.isBlank()) return emptyList()
        val cacheKey = "OAG_FLT_${carrier}_${num}_$localDate"
        val items = fetchCachedOrLive(
            cacheKey = cacheKey,
            params = mapOf(
                "CarrierCode" to carrier,
                "FlightNumber" to num,
                "DepartureDateTime" to localDate.toString(),
                "CodeType" to "IATA",
                "Limit" to "$PAGE_LIMIT"
            ),
            apiKey = key
        )
        return parseAndDedupe(items, localDate)
    }

    suspend fun searchByAirline(
        carrierIata: String,
        localDate: LocalDate,
        apiKey: String,
        originIata: String? = null
    ): List<FlightSearchCandidate> {
        val key = apiKey.trim()
        if (key.isBlank() || isInCooldown()) return emptyList()
        val carrier = carrierIata.trim().uppercase(Locale.ROOT)
        val orig = originIata?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        val cacheKey = "OAG_AL_${carrier}_${orig.orEmpty()}_$localDate"
        val params = buildMap {
            put("CarrierCode", carrier)
            put("DepartureDateTime", localDate.toString())
            put("CodeType", "IATA")
            put("Limit", "$PAGE_LIMIT")
            if (orig != null) put("DepartureAirport", orig)
        }
        val items = fetchCachedOrLive(cacheKey = cacheKey, params = params, apiKey = key)
        return parseAndDedupe(items, localDate)
    }

    private suspend fun fetchCachedOrLive(
        cacheKey: String,
        params: Map<String, String>,
        apiKey: String
    ): List<JsonObject> {
        val now = nowMs()
        metadataCache?.getAirLabsRoute(cacheKey)?.let { cached ->
            runCatching {
                json.parseToJsonElement(cached).jsonArray.mapNotNull { it as? JsonObject }
            }.getOrNull()?.let { return it }
        }
        val results = mutableListOf<JsonObject>()
        var nextUrl: String? = baseUrl.toHttpUrl().newBuilder().apply {
            params.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build().toString()

        var page = 0
        while (nextUrl != null && page < MAX_PAGES) {
            page++
            val resp = httpFetcher.execute(
                url = nextUrl,
                method = "GET",
                headers = mapOf(
                    "Subscription-Key" to apiKey,
                    "User-Agent" to AppConfig.USER_AGENT
                ),
                jsonBody = null
            )
            if (resp.code == 429) {
                rateLimitedUntilMs = now + RATE_LIMIT_COOLDOWN_MS
                break
            }
            if (resp.code !in 200..299 || resp.body.isBlank()) break
            val root = runCatching { json.parseToJsonElement(resp.body).jsonObject }.getOrNull() ?: break
            val arr = root["data"] as? JsonArray ?: break
            for (el in arr) {
                (el as? JsonObject)?.let(results::add)
            }
            val paging = root["paging"] as? JsonObject
            nextUrl = paging?.strOrNull("next")?.takeIf { it.startsWith("https://") }
        }

        if (results.isNotEmpty() && metadataCache != null) {
            runCatching {
                metadataCache?.putAirLabsRoute(cacheKey, JsonArray(results).toString())
            }
        }
        return results
    }

    internal fun parseAndDedupe(
        items: List<JsonObject>,
        fallbackDate: LocalDate,
        fallbackOrigin: Airport? = null,
        fallbackDest: Airport? = null
    ): List<FlightSearchCandidate> {
        data class TaggedCandidate(val candidate: FlightSearchCandidate, val isOperating: Boolean)

        val tagged = items.mapNotNull { obj ->
            val carrierObj = obj["carrierCode"] as? JsonObject
            val carrierCode = (carrierObj?.strOrNull("iata") ?: obj.strOrNull("carrierCode"))
                ?.trim()?.uppercase(Locale.ROOT) ?: return@mapNotNull null
            val fltNumRaw = obj.strOrNull("flightNumber")?.trim() ?: return@mapNotNull null
            val normalizedNum = FlightFactory.normalizeFlightNumber("$carrierCode $fltNumRaw")
                ?: return@mapNotNull null

            val depObj = obj["departure"] as? JsonObject ?: return@mapNotNull null
            val arrObj = obj["arrival"] as? JsonObject ?: return@mapNotNull null
            val depAirportObj = depObj["airport"] as? JsonObject
            val arrAirportObj = arrObj["airport"] as? JsonObject

            val depIata = depAirportObj?.strOrNull("iata") ?: depObj.strOrNull("iata")
            val arrIata = arrAirportObj?.strOrNull("iata") ?: arrObj.strOrNull("iata")
            val origin = AirportDirectory.findByIata(depIata) ?: fallbackOrigin ?: return@mapNotNull null
            val dest = AirportDirectory.findByIata(arrIata) ?: fallbackDest ?: return@mapNotNull null

            val depDateObj = depObj["date"] as? JsonObject
            val arrDateObj = arrObj["date"] as? JsonObject
            val depTimeObj = depObj["time"] as? JsonObject
            val arrTimeObj = arrObj["time"] as? JsonObject

            val depLocalStr = depTimeObj?.strOrNull("local") ?: depObj.strOrNull("localTime")
            val arrLocalStr = arrTimeObj?.strOrNull("local") ?: arrObj.strOrNull("localTime")
            val depLocal = parseLocalTime(depLocalStr) ?: return@mapNotNull null
            val arrLocal = parseLocalTime(arrLocalStr)
            val depDate = parseLocalDate(depDateObj?.strOrNull("local")) ?: fallbackDate
            val arrDate = parseLocalDate(arrDateObj?.strOrNull("local")) ?: depDate

            val durationMin = if (arrLocal != null) {
                val depZone = safeZone(origin.zoneId)
                val arrZone = safeZone(dest.zoneId)
                val depInst = LocalDateTime.of(depDate, depLocal).atZone(depZone).toInstant()
                val arrInst = LocalDateTime.of(arrDate, arrLocal).atZone(arrZone).toInstant()
                Duration.between(depInst, arrInst).toMinutes().toInt()
                    .takeIf { it in 10..1500 }
                    ?: AirportDirectory.estimateDurationMinutes(origin, dest)
            } else {
                AirportDirectory.estimateDurationMinutes(origin, dest)
            }

            val depTerm = depObj.strOrNull("terminal").orEmpty()
            val arrTerm = arrObj.strOrNull("terminal").orEmpty()
            val aircraftObj = obj["aircraftType"] as? JsonObject
            val aircraftIata = (aircraftObj?.strOrNull("iata") ?: obj.strOrNull("aircraftType")).orEmpty()
            val serviceType = obj.strOrNull("flightType")?.lowercase(Locale.ROOT).orEmpty()
            val isOperating = serviceType.isBlank() || serviceType.contains("operating")

            TaggedCandidate(
                candidate = FlightSearchCandidate(
                    flightNumber = normalizedNum,
                    airlineCode = carrierCode,
                    airlineName = AirlineDirectory.airlineNameFor(carrierCode)
                        ?: AirportDirectory.airlineNameFor(carrierCode),
                    origin = origin,
                    destination = dest,
                    date = depDate,
                    departureLocal = depLocal,
                    arrivalLocal = arrLocal,
                    terminal = depTerm,
                    arrivalTerminal = arrTerm,
                    aircraftType = aircraftIata,
                    durationMinutes = durationMin,
                    statusLabel = "Scheduled (OAG)",
                    hasScheduleTimes = true
                ),
                isOperating = isOperating
            )
        }

        val grouped = tagged.groupBy {
            "${it.candidate.origin.iata}|${it.candidate.destination.iata}|${it.candidate.departureLocal}"
        }
        return grouped.values.map { group ->
            val primary = group.firstOrNull { it.isOperating } ?: group.first()
            val codeshares = group
                .map { it.candidate.flightNumber }
                .filter { it != primary.candidate.flightNumber }
                .distinct()
            if (codeshares.isNotEmpty()) {
                primary.candidate.copy(codeshareFlights = codeshares)
            } else {
                primary.candidate
            }
        }.sortedBy { it.departureLocal }
    }

    private fun parseLocalTime(raw: String?): LocalTime? {
        if (raw.isNullOrBlank()) return null
        val m = Regex("(\\d{1,2}):(\\d{2})").find(raw) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        return runCatching { LocalTime.of(h, min) }.getOrNull()
    }

    private fun parseLocalDate(raw: String?): LocalDate? {
        if (raw.isNullOrBlank()) return null
        val m = Regex("(\\d{4}-\\d{2}-\\d{2})").find(raw) ?: return null
        return runCatching { LocalDate.parse(m.groupValues[1]) }.getOrNull()
    }

    private fun safeZone(zoneId: String?): ZoneId =
        zoneId?.takeIf { it.isNotBlank() }?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: ZoneOffset.UTC

    companion object {
        const val BASE_URL = "https://api.oag.com/flight-instances/"
        const val PAGE_LIMIT = 10
        const val MAX_PAGES = 3
        const val RATE_LIMIT_COOLDOWN_MS = 3_600_000L
    }
}
