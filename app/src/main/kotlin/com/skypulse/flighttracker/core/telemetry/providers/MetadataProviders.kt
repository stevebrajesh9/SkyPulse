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
import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.feature.addflight.search.FlightFactory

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
