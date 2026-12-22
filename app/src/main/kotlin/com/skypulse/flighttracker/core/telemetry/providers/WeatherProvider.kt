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
