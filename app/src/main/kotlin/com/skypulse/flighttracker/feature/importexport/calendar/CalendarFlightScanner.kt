package com.skypulse.flighttracker.feature.importexport.calendar

import android.content.Context
import android.provider.CalendarContract
import com.skypulse.flighttracker.core.model.flight.Airport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit
import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.feature.addflight.search.FlightFactory
import com.skypulse.flighttracker.feature.addflight.search.FlightQueryParser

data class CalendarDetectedFlight(
    val eventId: Long,
    val eventTitle: String,
    val flightNumber: String?,
    val origin: Airport?,
    val destination: Airport?,
    val departureEpochMs: Long,
    val arrivalEpochMs: Long,
    val bookingRef: String = "",
    val eventTimezone: String? = null,
    val eventEndTimezone: String? = null,
    val eventLocation: String = "",
    val needsRouteEnrichment: Boolean = false
) {
    val canImport: Boolean get() = origin != null && destination != null
}

/**
 * 100% offline, on-device calendar flight scanner using Android's [CalendarContract],
 * with an optional keyless online route fallback (`ADSBdb` / `adsb.lol` routeset) that spends
 * zero AirLabs quota.
 * Requires READ_CALENDAR runtime permission only when the user taps Calendar Sync.
 */
object CalendarFlightScanner {

    private val FLIGHT_KEYWORDS = Regex(
        """\b(flight|fly|flying|boarding|depart|departure|arrival|airline|airport|terminal|gate|pnr|booking|confirmation|check[- ]?in|airways|airlines)\b""",
        RegexOption.IGNORE_CASE
    )

    private val ROUTE_REGEX = Regex(
        """\b([A-Z]{3})\s*(?:->|→|–|—|-|\bto\b|\bTO\b)\s*([A-Z]{3})\b"""
    )

    private val FLIGHT_NUM_REGEX = Regex(
        """\b([A-Z]{2}|[A-Z]\d|\d[A-Z])\s?(\d{2,4})\b"""
    )

    private val PNR_REGEX = Regex(
        """(?:PNR|REF|REFERENCE|CONFIRMATION(?:\s+(?:NUMBER|CODE|#))?|BOOKING(?:\s+(?:REF|REFERENCE|CODE))?)[:#\s-]+([A-Z0-9]{5,7})\b""",
        RegexOption.IGNORE_CASE
    )

    private val LABELED_ORIGIN_REGEX = Regex(
        """(?:FROM|DEPART(?:URE|ING)?|ORIGIN)\b[^(\r\n]{0,40}?\(([A-Z]{3})\)|\b(?:FROM|DEPART(?:URE|ING)?|ORIGIN)\s*[:\-]\s*([A-Z]{3})\b""",
        RegexOption.IGNORE_CASE
    )

    private val LABELED_DEST_REGEX = Regex(
        """(?:TO|ARRIV(?:AL|ING)|DEST(?:INATION)?)\b[^(\r\n]{0,40}?\(([A-Z]{3})\)|\b(?:TO|ARRIV(?:AL|ING)|DEST(?:INATION)?)\s*[:\-]\s*([A-Z]{3})\b""",
        RegexOption.IGNORE_CASE
    )

    /** Matches Gmail auto-created titles like `"Flight to Dubai (EK 569)"` or `"Flight to San Francisco"`. */
    private val GMAIL_FLIGHT_TO_REGEX = Regex(
        """\bFLIGHT\s+TO\s+([A-Za-z][A-Za-z\s.'-]{1,36}?)(?:\s*\([^)]*\)|\s*[-–—|]|\s+\bon\b|$)""",
        RegexOption.IGNORE_CASE
    )

    /** Matches `"Flight from Bengaluru to Dubai (EK 569)"` or `"Bengaluru to Dubai"`. */
    private val CITY_TO_CITY_REGEX = Regex(
        """(?:^|\bFROM\s+|\bFLIGHT\s+FROM\s+)([A-Za-z][A-Za-z\s.'-]{1,28}?)\s+(?:TO|->|→)\s+([A-Za-z][A-Za-z\s.'-]{1,28}?)(?:\s*\([^)]*\)|\s*[-–—|]|$)""",
        RegexOption.IGNORE_CASE
    )

    private val PAREN_IATA_REGEX = Regex("""\(([A-Z]{3})\)""")

    private val NON_AIRPORT_STOPWORDS = setOf(
        "THE", "AND", "FOR", "ALL", "DAY", "NEW", "PRO", "APP", "ONE", "OUT", "NOW", "NOT",
        "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN",
        "JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC",
        "GMT", "UTC", "IST", "PST", "EST", "CST", "EDT", "PDT", "BST", "CET", "SGT", "JST",
        "AM", "PM", "USD", "INR", "EUR", "GBP", "SGD", "AUD", "CAD", "ETA", "ETD", "STD", "STA",
        "PNR", "REF", "REQ", "MIN", "MAX", "VIA", "PRE", "MID", "END", "TOP", "LOW", "SET", "OFF",
        "OLD", "DUE", "PAY", "TAX", "FEE", "VIP", "CAR", "BUS", "CAB", "GYM", "DOC", "MEET", "LAB",
        "SAN", "LOS"
    )

    private const val DAY_MS = 86_400_000L
    private const val MINUTE_MS = 60_000L
    private const val ADSBDB_CALLSIGN_URL = "https://api.adsbdb.com/v0/callsign/"
    private const val ADSBLOL_ROUTESET_URL = "https://api.adsb.lol/api/0/routeset"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    private val jsonParser = Json { ignoreUnknownKeys = true }

    private val defaultHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Pure JVM-testable parser that identifies flight bookings inside a calendar event and
     * ignores ordinary non-flight events (meetings, appointments, reminders).
     */
    fun parseCalendarEvent(
        eventId: Long,
        title: String,
        description: String?,
        location: String?,
        startEpochMs: Long,
        endEpochMs: Long,
        eventTimezone: String? = null,
        eventEndTimezone: String? = null
    ): CalendarDetectedFlight? {
        val cleanTitle = title.trim()
        val cleanLocation = location?.trim().orEmpty()
        val cleanDesc = description?.trim().orEmpty()
        val combined = listOfNotNull(
            cleanTitle.takeIf { it.isNotBlank() },
            cleanLocation.takeIf { it.isNotBlank() },
            cleanDesc.takeIf { it.isNotBlank() }
        ).joinToString(" | ")
        if (combined.isBlank()) return null

        val hasKeyword = FLIGHT_KEYWORDS.containsMatchIn(combined)

        // 1. Look for explicit IATA airport pair (e.g. "BLR -> SIN", "LHR to JFK", "BLR-DEL", "BLR - DXB")
        var origin: Airport? = null
        var destination: Airport? = null
        for (m in ROUTE_REGEX.findAll(combined)) {
            val c1 = m.groupValues[1]
            val c2 = m.groupValues[2]
            if (c1 == c2 || c1 in NON_AIRPORT_STOPWORDS || c2 in NON_AIRPORT_STOPWORDS) continue
            val a1 = AirportDirectory.findByIata(c1)
            val a2 = AirportDirectory.findByIata(c2)
            if (a1 != null && a2 != null) {
                origin = a1
                destination = a2
                break
            }
        }
        val hasValidRoute = origin != null && destination != null

        // 2. Look for airline + flight number pattern (e.g. "SQ 509", "EK 569", "BA117", "6E 1457")
        val upperCombined = combined.uppercase(Locale.ENGLISH)
        var detectedFlightNum: String? = null
        for (m in FLIGHT_NUM_REGEX.findAll(upperCombined)) {
            val rawPrefix = m.groupValues[1]
            val digits = m.groupValues[2]
            if (rawPrefix in setOf(
                    "AM", "PM", "RM", "NO", "ID", "HR", "OK", "IN", "ON", "AT", "TO", "BY",
                    "OF", "OR", "IS", "IT", "AS", "VS", "UP", "EX", "Q1", "Q2", "Q3", "Q4"
                )
            ) {
                continue
            }
            val candidate = FlightFactory.normalizeFlightNumber("$rawPrefix$digits") ?: continue
            val airlineCode = candidate.substringBefore(' ')
            val isKnownAirline = AirlineDirectory.airlineNameFor(airlineCode) != null
            if (hasValidRoute || hasKeyword || isKnownAirline) {
                if (!hasValidRoute && !hasKeyword && !isKnownAirline) continue
                detectedFlightNum = candidate
                break
            }
        }

        // 2b. Gmail / airline auto-synced calendar events:
        // e.g. TITLE: "Flight to Dubai (EK 569)" + EVENT_LOCATION: "Bengaluru BLR" -> BLR -> DXB
        // e.g. TITLE: "Flight to Melbourne (EK 406)" + EVENT_LOCATION: "Dubai DXB" -> DXB -> MEL
        if (!hasValidRoute && (hasKeyword || detectedFlightNum != null)) {
            val labeledOrigin = LABELED_ORIGIN_REGEX.find(combined)?.let { m ->
                validAirportByIata(m.groupValues[1].ifBlank { m.groupValues[2] })
            }
            val labeledDest = LABELED_DEST_REGEX.find(combined)?.let { m ->
                validAirportByIata(m.groupValues[1].ifBlank { m.groupValues[2] })
            }

            if (labeledOrigin != null && labeledDest != null && labeledOrigin.iata != labeledDest.iata) {
                origin = labeledOrigin
                destination = labeledDest
            } else {
                // Origin from EVENT_LOCATION first (e.g. "Bengaluru BLR", "Dubai DXB", "Singapore (SIN)")
                val locationAirport = resolveAirportFromLocationText(cleanLocation)
                // Destination from Gmail "Flight to <City> (<FLT>)" title template
                val titleDestAirport = GMAIL_FLIGHT_TO_REGEX.find(cleanTitle)?.groupValues?.getOrNull(1)?.let { city ->
                    resolveAirportFromCityOrCode(city)
                }

                if (locationAirport != null && titleDestAirport != null && locationAirport.iata != titleDestAirport.iata) {
                    origin = labeledOrigin ?: locationAirport
                    destination = labeledDest?.takeIf { it.iata != origin.iata } ?: titleDestAirport
                } else {
                    // Check "<City> to <City>" template in title or description
                    val cityRoute = CITY_TO_CITY_REGEX.find(cleanTitle) ?: CITY_TO_CITY_REGEX.find(cleanDesc)
                    val cityOrigin = cityRoute?.groupValues?.getOrNull(1)?.let(::resolveAirportFromCityOrCode)
                    val cityDest = cityRoute?.groupValues?.getOrNull(2)?.let(::resolveAirportFromCityOrCode)
                    if (cityOrigin != null && cityDest != null && cityOrigin.iata != cityDest.iata) {
                        origin = labeledOrigin ?: cityOrigin
                        destination = labeledDest?.takeIf { it.iata != origin.iata } ?: cityDest
                    } else {
                        // Preserve v4.2.2 arrow-free parenthesized IATA fallback across location, description, title
                        val scanOrder = listOfNotNull(
                            cleanLocation.takeIf { it.isNotBlank() },
                            cleanDesc.takeIf { it.isNotBlank() },
                            cleanTitle.takeIf { it.isNotBlank() }
                        ).joinToString(" | ")
                        val parenAirports = LinkedHashMap<String, Airport>()
                        if (labeledOrigin != null) parenAirports[labeledOrigin.iata] = labeledOrigin
                        if (locationAirport != null) parenAirports.putIfAbsent(locationAirport.iata, locationAirport)
                        for (m in PAREN_IATA_REGEX.findAll(scanOrder)) {
                            val apt = validAirportByIata(m.groupValues[1]) ?: continue
                            parenAirports.putIfAbsent(apt.iata, apt)
                        }
                        if (titleDestAirport != null) parenAirports.putIfAbsent(titleDestAirport.iata, titleDestAirport)
                        if (labeledDest != null) {
                            parenAirports.remove(labeledDest.iata)
                            parenAirports[labeledDest.iata] = labeledDest
                        }
                        val distinct = parenAirports.values.toList()
                        if (distinct.size >= 2) {
                            origin = labeledOrigin ?: distinct.first()
                            destination = labeledDest?.takeIf { it.iata != origin.iata }
                                ?: distinct.first { it.iata != origin.iata }
                        } else {
                            // Keep any single resolved airport so online keyless fallback only fills the missing end
                            origin = labeledOrigin ?: locationAirport ?: origin
                            destination = labeledDest ?: titleDestAirport ?: destination
                        }
                    }
                }
            }
        }

        val resolvedValidRoute = origin != null && destination != null

        // Strict guard: ignore non-flight events
        if (!resolvedValidRoute && !(hasKeyword && detectedFlightNum != null)) {
            return null
        }

        val bookingRef = PNR_REGEX.find(combined)?.groupValues?.getOrNull(1)?.uppercase(Locale.ENGLISH).orEmpty()

        val rawDurationMs = endEpochMs - startEpochMs
        val arrivalMs = when {
            rawDurationMs in (30 * MINUTE_MS)..(24 * 60 * MINUTE_MS) -> endEpochMs
            origin != null && destination != null ->
                startEpochMs + AirportDirectory.estimateDurationMinutes(origin, destination) * MINUTE_MS
            else -> startEpochMs + 120 * MINUTE_MS
        }

        return CalendarDetectedFlight(
            eventId = eventId,
            eventTitle = cleanTitle.ifBlank { detectedFlightNum ?: "Detected Flight" },
            flightNumber = detectedFlightNum,
            origin = origin,
            destination = destination,
            departureEpochMs = startEpochMs,
            arrivalEpochMs = arrivalMs,
            bookingRef = bookingRef,
            eventTimezone = eventTimezone?.takeIf { it.isNotBlank() },
            eventEndTimezone = eventEndTimezone?.takeIf { it.isNotBlank() },
            eventLocation = cleanLocation,
            needsRouteEnrichment = !resolvedValidRoute && detectedFlightNum != null
        )
    }

    /**
     * Queries device calendars locally (past 30 days through next 365 days) and returns
     * deduplicated flight candidates. Caller must hold `READ_CALENDAR` permission.
     */
    suspend fun scanDeviceCalendars(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): List<CalendarDetectedFlight> = withContext(Dispatchers.IO) {
        val windowStart = nowMs - 30 * DAY_MS
        val windowEnd = nowMs + 365 * DAY_MS

        val projection = arrayOf(
            CalendarContract.Events._ID,
            CalendarContract.Events.TITLE,
            CalendarContract.Events.EVENT_LOCATION,
            CalendarContract.Events.DESCRIPTION,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.DTEND,
            CalendarContract.Events.EVENT_TIMEZONE,
            CalendarContract.Events.EVENT_END_TIMEZONE
        )
        val selection = "${CalendarContract.Events.DELETED} != 1 AND " +
            "${CalendarContract.Events.DTSTART} >= ? AND " +
            "${CalendarContract.Events.DTSTART} <= ?"
        val selectionArgs = arrayOf(windowStart.toString(), windowEnd.toString())
        val sortOrder = "${CalendarContract.Events.DTSTART} ASC"

        val found = mutableListOf<CalendarDetectedFlight>()
        val seenKeys = HashSet<String>()

        runCatching {
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idxId = cursor.getColumnIndexOrThrow(CalendarContract.Events._ID)
                val idxTitle = cursor.getColumnIndexOrThrow(CalendarContract.Events.TITLE)
                val idxLoc = cursor.getColumnIndexOrThrow(CalendarContract.Events.EVENT_LOCATION)
                val idxDesc = cursor.getColumnIndexOrThrow(CalendarContract.Events.DESCRIPTION)
                val idxStart = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTSTART)
                val idxEnd = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTEND)
                val idxTz = cursor.getColumnIndex(CalendarContract.Events.EVENT_TIMEZONE)
                val idxEndTz = cursor.getColumnIndex(CalendarContract.Events.EVENT_END_TIMEZONE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idxId)
                    val title = cursor.getString(idxTitle).orEmpty()
                    val loc = cursor.getString(idxLoc)
                    val desc = cursor.getString(idxDesc)
                    val start = cursor.getLong(idxStart)
                    val end = if (cursor.isNull(idxEnd)) 0L else cursor.getLong(idxEnd)
                    val tz = if (idxTz >= 0 && !cursor.isNull(idxTz)) cursor.getString(idxTz) else null
                    val endTz = if (idxEndTz >= 0 && !cursor.isNull(idxEndTz)) cursor.getString(idxEndTz) else null

                    val parsed = parseCalendarEvent(id, title, desc, loc, start, end, tz, endTz) ?: continue
                    val zone = tz?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
                    val dayKey = Instant.ofEpochMilli(start).atZone(zone).toLocalDate().toString()
                    val dedupKey = "${parsed.flightNumber ?: parsed.eventTitle}|$dayKey"
                    if (seenKeys.add(dedupKey)) {
                        found.add(parsed)
                    }
                }
            }
        }
        found
    }

    /**
     * Optional keyless online route enrichment for calendar events where origin/destination is still
     * ambiguous or missing. Queries free `ADSBdb` first, then `adsb.lol` routeset — zero AirLabs quota used.
     * Safe to call offline (returns unchanged entries on network error).
     */
    suspend fun enrichMissingRoutes(
        flights: List<CalendarDetectedFlight>,
        httpClient: OkHttpClient = defaultHttpClient
    ): List<CalendarDetectedFlight> = withContext(Dispatchers.IO) {
        flights.map { candidate ->
            if (candidate.canImport || candidate.flightNumber.isNullOrBlank()) {
                return@map candidate
            }
            val callsign = AirlineDirectory.toIcaoCallsign(candidate.flightNumber)
            if (callsign.length < 4) return@map candidate

            val resolvedPair = lookupAdsbDbRoute(callsign, httpClient)
                ?: lookupAdsbLolRoute(callsign, httpClient)
                ?: return@map candidate

            val origin = candidate.origin ?: resolvedPair.first
            val dest = candidate.destination ?: resolvedPair.second
            val canNowImport = origin != null && dest != null && origin.iata != dest.iata
            if (!canNowImport) return@map candidate

            val adjustedArrival = if (candidate.arrivalEpochMs - candidate.departureEpochMs in (30 * MINUTE_MS)..(24 * 60 * MINUTE_MS)) {
                candidate.arrivalEpochMs
            } else {
                candidate.departureEpochMs + AirportDirectory.estimateDurationMinutes(origin, dest) * MINUTE_MS
            }
            candidate.copy(
                origin = origin,
                destination = dest,
                arrivalEpochMs = adjustedArrival,
                needsRouteEnrichment = false
            )
        }
    }

    // ---------------------------------------------------------------- internals

    private fun validAirportByIata(code: String?): Airport? {
        val c = code?.uppercase(Locale.ENGLISH)?.trim().orEmpty()
        if (c.length != 3 || c in NON_AIRPORT_STOPWORDS) return null
        return AirportDirectory.findByIata(c)
    }

    private fun resolveAirportFromLocationText(rawLocation: String): Airport? {
        if (rawLocation.isBlank()) return null
        val trimmed = rawLocation.trim()
        val upper = trimmed.uppercase(Locale.ENGLISH)

        // 1. Parenthesized IATA code: "Bengaluru (BLR)"
        PAREN_IATA_REGEX.find(upper)?.groupValues?.getOrNull(1)?.let { code ->
            validAirportByIata(code)?.let { return it }
        }
        // 2. Trailing or standalone IATA token: "Bengaluru BLR", "Dubai DXB", "BLR"
        Regex("""\b([A-Z]{3})\b""").findAll(upper).toList().asReversed().forEach { m ->
            validAirportByIata(m.groupValues[1])?.let { return it }
        }
        // 3. Fallback city-name match via hub ranker (e.g. "Bengaluru", "Dubai, UAE")
        val citySegment = trimmed.substringBefore(',').substringBefore('-').trim()
        return resolveAirportFromCityOrCode(citySegment)
    }

    private fun resolveAirportFromCityOrCode(raw: String): Airport? {
        val cleaned = raw.trim().trim('(', ')', ',', '.', '-')
        if (cleaned.length < 3) return null
        if (cleaned.length == 3 && cleaned.all(Char::isLetter)) {
            return validAirportByIata(cleaned) ?: FlightQueryParser.default.resolveAirport(cleaned)
        }
        // Prefer exact trailing 3-letter IATA token if present (e.g. "Dubai DXB")
        Regex("""\b([A-Z]{3})\b""").findAll(cleaned).toList().asReversed().forEach { m ->
            validAirportByIata(m.groupValues[1])?.let { return it }
        }
        return FlightQueryParser.default.resolveAirportByCity(cleaned)
    }

    private fun lookupAdsbDbRoute(callsign: String, client: OkHttpClient): Pair<Airport?, Airport?>? =
        runCatching {
            val request = Request.Builder()
                .url("$ADSBDB_CALLSIGN_URL$callsign")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return null
                val root = jsonParser.parseToJsonElement(body).jsonObject
                val flightRoute = root["response"]?.jsonObject?.get("flightroute")?.jsonObject ?: return null
                val orgObj = flightRoute["origin"]?.jsonObject
                val dstObj = flightRoute["destination"]?.jsonObject
                val orgApt = resolveOnlineAirport(orgObj)
                val dstApt = resolveOnlineAirport(dstObj)
                if (orgApt != null && dstApt != null) orgApt to dstApt else null
            }
        }.getOrNull()

    private fun lookupAdsbLolRoute(callsign: String, client: OkHttpClient): Pair<Airport?, Airport?>? =
        runCatching {
            val payload = """{"planes":[{"callsign":"$callsign","lat":0,"lng":0}]}"""
            val request = Request.Builder()
                .url(ADSBLOL_ROUTESET_URL)
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return null
                val arr: JsonArray = jsonParser.parseToJsonElement(body).jsonArray
                val first = arr.firstOrNull()?.jsonObject ?: return null
                val airports = first["_airports"]?.jsonArray
                if (airports != null && airports.size >= 2) {
                    val o = resolveOnlineAirport(airports[0].jsonObject)
                    val d = resolveOnlineAirport(airports[1].jsonObject)
                    if (o != null && d != null) return o to d
                }
                val codes = first["airport_codes"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val parts = codes.split('-').map { it.trim() }.filter { it.isNotEmpty() }
                if (parts.size >= 2) {
                    val o = AirlineDirectory.airportIataForIcao(parts[0])?.let(AirportDirectory::findByIata)
                    val d = AirlineDirectory.airportIataForIcao(parts[1])?.let(AirportDirectory::findByIata)
                    if (o != null && d != null) return o to d
                }
                null
            }
        }.getOrNull()

    private fun resolveOnlineAirport(obj: JsonObject?): Airport? {
        if (obj == null) return null
        val iata = obj["iata_code"]?.jsonPrimitive?.contentOrNull
            ?: obj["iata"]?.jsonPrimitive?.contentOrNull
        if (!iata.isNullOrBlank()) {
            AirportDirectory.findByIata(iata)?.let { return it }
        }
        val icao = obj["icao_code"]?.jsonPrimitive?.contentOrNull
            ?: obj["icao"]?.jsonPrimitive?.contentOrNull
        val mappedIata = AirlineDirectory.airportIataForIcao(icao)
        return mappedIata?.let(AirportDirectory::findByIata)
    }
}
