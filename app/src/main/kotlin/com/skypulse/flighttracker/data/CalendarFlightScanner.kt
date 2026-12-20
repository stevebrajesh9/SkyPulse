package com.skypulse.flighttracker.data

import android.content.Context
import android.provider.CalendarContract
import com.skypulse.flighttracker.model.Airport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

data class CalendarDetectedFlight(
    val eventId: Long,
    val eventTitle: String,
    val flightNumber: String?,
    val origin: Airport?,
    val destination: Airport?,
    val departureEpochMs: Long,
    val arrivalEpochMs: Long,
    val bookingRef: String = ""
) {
    val canImport: Boolean get() = origin != null && destination != null
}

/**
 * 100% offline, on-device calendar flight scanner using Android's [CalendarContract].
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

    private val PAREN_IATA_REGEX = Regex("""\(([A-Z]{3})\)""")

    private val NON_AIRPORT_STOPWORDS = setOf(
        "THE", "AND", "FOR", "ALL", "DAY", "NEW", "PRO", "APP", "ONE", "OUT", "NOW", "NOT",
        "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN",
        "JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC",
        "GMT", "UTC", "IST", "PST", "EST", "CST", "EDT", "PDT", "BST", "CET", "SGT", "JST",
        "AM", "PM", "USD", "INR", "EUR", "GBP", "SGD", "AUD", "CAD", "ETA", "ETD", "STD", "STA",
        "PNR", "REF", "REQ", "MIN", "MAX", "VIA", "PRE", "MID", "END", "TOP", "LOW", "SET", "OFF",
        "OLD", "DUE", "PAY", "TAX", "FEE", "VIP", "CAR", "BUS", "CAB", "GYM", "DOC", "MEET", "LAB"
    )

    private const val DAY_MS = 86_400_000L
    private const val MINUTE_MS = 60_000L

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
        endEpochMs: Long
    ): CalendarDetectedFlight? {
        val cleanTitle = title.trim()
        val combined = listOfNotNull(
            cleanTitle.takeIf { it.isNotBlank() },
            location?.trim()?.takeIf { it.isNotBlank() },
            description?.trim()?.takeIf { it.isNotBlank() }
        ).joinToString(" | ")
        if (combined.isBlank()) return null

        val hasKeyword = FLIGHT_KEYWORDS.containsMatchIn(combined)

        // 1. Look for IATA airport pair (e.g. "BLR -> SIN", "LHR to JFK", "BLR-DEL")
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

        // 2. Look for airline + flight number pattern (e.g. "SQ 509", "BA117", "6E 1457", "UA 1234")
        val upperCombined = combined.uppercase(Locale.ENGLISH)
        var detectedFlightNum: String? = null
        for (m in FLIGHT_NUM_REGEX.findAll(upperCombined)) {
            val rawPrefix = m.groupValues[1]
            val digits = m.groupValues[2]
            // Avoid matching years like "2026" or plain codes like "PM 30", "AM 15", "RM 101"
            if (rawPrefix in setOf("AM", "PM", "RM", "NO", "ID", "HR", "OK", "IN", "ON", "AT", "TO", "BY", "OF", "OR", "IS", "IT", "AS", "VS", "UP", "EX", "Q1", "Q2", "Q3", "Q4")) {
                continue
            }
            val candidate = FlightFactory.normalizeFlightNumber("$rawPrefix$digits") ?: continue
            val airlineCode = candidate.substringBefore(' ')
            val isKnownAirline = AirportDirectory.airlineNameFor(airlineCode) != airlineCode
            if (hasValidRoute || hasKeyword || isKnownAirline) {
                // If only matched by generic digits without flight keyword or route, require 2-char real airline code
                if (!hasValidRoute && !hasKeyword && !isKnownAirline) continue
                detectedFlightNum = candidate
                break
            }
        }

        // 2b. Fallback route extraction for Gmail / airline auto-synced calendar events
        // (e.g. "Flight to San Francisco (UA 1234)" + "Departure: Denver (DEN)" / "Arrival: San Francisco (SFO)")
        if (!hasValidRoute && (hasKeyword || detectedFlightNum != null)) {
            fun validAirport(code: String?): Airport? {
                val c = code?.uppercase(Locale.ENGLISH)?.trim().orEmpty()
                if (c.length != 3 || c in NON_AIRPORT_STOPWORDS) return null
                return AirportDirectory.findByIata(c)
            }

            val labeledOrigin = LABELED_ORIGIN_REGEX.find(combined)?.let { m ->
                validAirport(m.groupValues[1].ifBlank { m.groupValues[2] })
            }
            val labeledDest = LABELED_DEST_REGEX.find(combined)?.let { m ->
                validAirport(m.groupValues[1].ifBlank { m.groupValues[2] })
            }

            if (labeledOrigin != null && labeledDest != null && labeledOrigin.iata != labeledDest.iata) {
                origin = labeledOrigin
                destination = labeledDest
            } else {
                // Scan parenthesized IATA codes across location (often departure airport in Gmail),
                // description, and title to pick two distinct valid airports.
                val scanOrder = listOfNotNull(
                    location?.trim()?.takeIf { it.isNotBlank() },
                    description?.trim()?.takeIf { it.isNotBlank() },
                    cleanTitle.takeIf { it.isNotBlank() }
                ).joinToString(" | ")
                val parenAirports = LinkedHashMap<String, Airport>()
                if (labeledOrigin != null) parenAirports[labeledOrigin.iata] = labeledOrigin
                for (m in PAREN_IATA_REGEX.findAll(scanOrder)) {
                    val apt = validAirport(m.groupValues[1]) ?: continue
                    parenAirports.putIfAbsent(apt.iata, apt)
                }
                if (labeledDest != null) {
                    parenAirports.remove(labeledDest.iata)
                    parenAirports[labeledDest.iata] = labeledDest
                }
                val distinct = parenAirports.values.toList()
                if (distinct.size >= 2) {
                    origin = labeledOrigin ?: distinct.first()
                    destination = labeledDest?.takeIf { it.iata != origin.iata }
                        ?: distinct.first { it.iata != origin.iata }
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
            rawDurationMs in (30 * MINUTE_MS)..(20 * 60 * MINUTE_MS) -> endEpochMs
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
            bookingRef = bookingRef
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
            CalendarContract.Events.DESCRIPTION,
            CalendarContract.Events.EVENT_LOCATION,
            CalendarContract.Events.DTSTART,
            CalendarContract.Events.DTEND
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
                val idxDesc = cursor.getColumnIndexOrThrow(CalendarContract.Events.DESCRIPTION)
                val idxLoc = cursor.getColumnIndexOrThrow(CalendarContract.Events.EVENT_LOCATION)
                val idxStart = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTSTART)
                val idxEnd = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTEND)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idxId)
                    val title = cursor.getString(idxTitle).orEmpty()
                    val desc = cursor.getString(idxDesc)
                    val loc = cursor.getString(idxLoc)
                    val start = cursor.getLong(idxStart)
                    val end = if (cursor.isNull(idxEnd)) 0L else cursor.getLong(idxEnd)

                    val parsed = parseCalendarEvent(id, title, desc, loc, start, end) ?: continue
                    val dayKey = Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).toLocalDate().toString()
                    val dedupKey = "${parsed.flightNumber ?: parsed.eventTitle}|$dayKey"
                    if (seenKeys.add(dedupKey)) {
                        found.add(parsed)
                    }
                }
            }
        }
        found
    }
}
