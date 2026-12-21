package com.skypulse.flighttracker.ticket

import com.skypulse.flighttracker.data.AirportDirectory
import com.skypulse.flighttracker.model.ParsedTicketResult
import java.time.LocalDate
import java.time.Month
import java.time.Year
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

/**
 * Pure Kotlin parser for both:
 * 1) Standard IATA BCBP (Bar Coded Boarding Pass) strings from PDF417 / Aztec / QR codes.
 * 2) Unstructured OCR text from airline e-ticket PDFs and boarding pass screenshots.
 */
object TicketTextExtractor {

    internal val aircraftFalsePositives = setOf(
        "A319", "A320", "A321", "A330", "A340", "A350", "A380",
        "B737", "B738", "B739", "B747", "B757", "B767", "B777", "B787", "B788", "B789", "B77W"
    )

    internal val knownAirlinePrefixes = setOf(
        "SQ", "BA", "EK", "QR", "EY", "AI", "6E", "QP", "IX", "SG", "UK",
        "LH", "AF", "KL", "LX", "TK", "VS", "UA", "DL", "AA", "AC",
        "QF", "NZ", "NH", "JL", "KE", "OZ", "CX", "TR", "AK", "MH",
        "TG", "VN", "BR", "CI", "PR", "GA", "IB", "AZ", "OS", "SK",
        "EI", "TP", "WN", "B6", "AS", "FR", "U2", "VY", "FZ", "WY", "SV",
        "G9", "MS", "ET", "CA", "MU", "CZ", "3K", "JQ", "VA", "AY", "LO", "SN", "UL"
    )

    /** Common 3-letter English / aviation / currency / calendar tokens that collide with small IATA codes. */
    internal val iataStopwords = setOf(
        "THE", "AND", "FOR", "ARE", "NOT", "YOU", "OUR", "ALL", "ONE", "TWO", "SIX", "TEN",
        "OUT", "WAY", "NEW", "OLD", "NOW", "DAY", "PER", "VIA", "END", "TOP", "OFF", "GET",
        "SET", "ADD", "RUN", "PAY", "BUY", "DUE", "SEE", "BIG", "LOW", "MAX", "MIN", "YES",
        "NON", "HAS", "HAD", "CAN", "USE", "ANY", "MAY", "WAS", "WHO", "HOW", "ITS", "OWN",
        "AIR", "FLY", "JET", "PNR", "FLT", "DEP", "ARR", "REF", "SEQ", "BAG", "TAX", "FEE",
        "INT", "DOM", "VIP", "APP", "WEB", "PDF", "SMS", "TEL", "FAX", "EXT", "APT", "BOX",
        "ROW", "STD", "STA", "ETA", "ETD", "ATD", "ATA", "INC", "LTD", "LLC", "PLC", "ECO",
        "BIZ", "USD", "EUR", "GBP", "INR", "SGD", "AED", "AUD", "CAD", "JPY", "CHF", "MYR",
        "UTC", "GMT", "IST", "EST", "PST", "CST", "MST", "CET", "BST", "SGT", "JST", "AET",
        "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN",
        "JAN", "FEB", "MAR", "APR", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
    )

    internal val monthMap = mapOf(
        "JAN" to Month.JANUARY, "FEB" to Month.FEBRUARY, "MAR" to Month.MARCH,
        "APR" to Month.APRIL, "MAY" to Month.MAY, "JUN" to Month.JUNE,
        "JUL" to Month.JULY, "AUG" to Month.AUGUST, "SEP" to Month.SEPTEMBER,
        "OCT" to Month.OCTOBER, "NOV" to Month.NOVEMBER, "DEC" to Month.DECEMBER
    )

    /**
     * Parses a standard IATA Resolution 792 BCBP boarding pass barcode payload.
     * Example: "M1DOE/JOHN            ESKYP9X LHRJFKBA 0117 351Y014A0023 100"
     */
    fun parseIataBcbp(raw: String, today: LocalDate = LocalDate.now()): ParsedTicketResult? {
        val text = raw.trimEnd()
        if (text.length < 48 || !text.startsWith("M") || text[1] !in '1'..'9') {
            return null
        }
        return runCatching {
            val passengerRaw = text.substring(2, 22).trim()
            val pnr = text.substring(23, 30).trim()
            val origin = text.substring(30, 33).trim().uppercase(Locale.ROOT)
            val destination = text.substring(33, 36).trim().uppercase(Locale.ROOT)
            val carrier = text.substring(36, 39).trim().uppercase(Locale.ROOT)
            val flightDigits = text.substring(39, 44).trim().trimStart('0').ifEmpty { "0" }
            val julianDayStr = text.substring(44, 47).trim()
            val seatRaw = if (text.length >= 52) text.substring(48, 52).trim().trimStart('0') else ""

            if (origin.length != 3 || destination.length != 3 || carrier.length < 2) {
                return null
            }

            val flightNumber = "$carrier $flightDigits"
            val parsedDate = julianDayStr.toIntOrNull()?.takeIf { it in 1..366 }?.let { dayOfYear ->
                resolveNearestJulianDate(dayOfYear, today)
            }

            val passengerClean = passengerRaw
                .replace("/", " ")
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .joinToString(" ") { part ->
                    part.lowercase(Locale.ENGLISH).replaceFirstChar { it.uppercase(Locale.ENGLISH) }
                }

            ParsedTicketResult(
                flightNumber = flightNumber,
                originIata = origin,
                destinationIata = destination,
                flightDate = parsedDate,
                seat = seatRaw.ifBlank { null },
                bookingRef = pnr.ifBlank { null },
                passengerName = passengerClean.ifBlank { null },
                rawSummary = "Decoded IATA Boarding Pass Barcode ($flightNumber • $origin → $destination)",
                parsedFromBarcode = true
            )
        }.getOrNull()
    }

    /**
     * Picks the calendar date matching [dayOfYear] closest to [today] across (year-1, year, year+1).
     * Fixes the December/January wrap-around where scanning a Jan flight in Dec would pick last year.
     */
    internal fun resolveNearestJulianDate(dayOfYear: Int, today: LocalDate): LocalDate? {
        val candidates = listOf(today.year - 1, today.year, today.year + 1).mapNotNull { year ->
            if (dayOfYear <= Year.of(year).length()) LocalDate.ofYearDay(year, dayOfYear) else null
        }
        return candidates.minByOrNull { abs(ChronoUnit.DAYS.between(today, it)) }
    }

    /**
     * Extracts flight number, origin/destination IATA codes, date, seat, and PNR from OCR text.
     */
    fun extractFromOcrText(rawText: String, today: LocalDate = LocalDate.now()): ParsedTicketResult {
        val upper = rawText.uppercase(Locale.ENGLISH)

        val flightNumber = extractFlightNumber(upper)
        val (origin, dest) = extractRoute(upper)
        val date = extractDate(upper, today)
        val seat = extractSeat(upper)
        val boardingTime = extractBoardingTime(upper)
        val pnr = extractBookingRef(upper)

        val summary = buildString {
            append("Scanned from ticket text: ")
            append(flightNumber ?: "Flight # not detected")
            if (origin != null && dest != null) append(" • $origin → $dest")
            if (seat != null) append(" • Seat $seat")
            if (boardingTime != null) append(" • Boarding $boardingTime")
        }

        return ParsedTicketResult(
            flightNumber = flightNumber,
            originIata = origin,
            destinationIata = dest,
            flightDate = date,
            seat = seat,
            boardingTime = boardingTime,
            bookingRef = pnr,
            passengerName = null,
            rawSummary = summary,
            parsedFromBarcode = false
        )
    }

    private fun extractFlightNumber(upper: String): String? {
        // Priority 1: Explicit labeled flight number, e.g. "FLIGHT: SQ 322" or "FLT NO BA117"
        val labeled = Regex("(?:FLIGHT|FLT|FLIGHT NO\\.?|FLIGHT #)\\s*[:\\-]?\\s*([A-Z0-9]{2})\\s*(\\d{1,4})\\b")
            .find(upper)
        if (labeled != null) {
            val code = labeled.groupValues[1]
            val num = labeled.groupValues[2].trimStart('0').ifEmpty { labeled.groupValues[2] }
            val joined = "$code$num"
            if (joined !in aircraftFalsePositives && code.any { it.isLetter() }) {
                return "$code $num"
            }
        }

        // Priority 2: Known airline 2-char prefix followed by 1..4 digits
        val generalRegex = Regex("\\b([A-Z0-9]{2})\\s?(\\d{1,4})\\b")
        for (match in generalRegex.findAll(upper)) {
            val code = match.groupValues[1]
            val num = match.groupValues[2]
            val joined = "$code$num"
            if (joined in aircraftFalsePositives) continue
            if (code in knownAirlinePrefixes) {
                return "$code ${num.trimStart('0').ifEmpty { num }}"
            }
        }

        // Priority 3: Fallback any 2-letter + 2..4-digit token (ignoring common non-flight prefixes)
        val ignoredPrefixes = setOf("AM", "PM", "NO", "ID", "TO", "AT", "IN", "ON", "DE", "ST", "RD", "TH")
        val fallback = Regex("\\b([A-Z]{2})\\s?(\\d{2,4})\\b").findAll(upper).firstOrNull { match ->
            val code = match.groupValues[1]
            val joined = "$code${match.groupValues[2]}"
            code !in ignoredPrefixes && joined !in aircraftFalsePositives
        }
        return fallback?.let { "${it.groupValues[1]} ${it.groupValues[2]}" }
    }

    internal fun isCandidateAirport(code: String): Boolean =
        code !in iataStopwords && AirportDirectory.isKnownIata(code)

    private fun extractRoute(upper: String): Pair<String?, String?> {
        // Priority 1: Explicit route arrow/dash/TO: "LHR -> JFK", "SIN - LHR", "SIN TO LHR"
        val arrowMatch = Regex("\\b([A-Z]{3})\\s*(?:->|→|—|–|-|TO)\\s*([A-Z]{3})\\b")
            .findAll(upper)
            .firstOrNull { m ->
                val a = m.groupValues[1]
                val b = m.groupValues[2]
                a != b && isCandidateAirport(a) && isCandidateAirport(b)
            }
        if (arrowMatch != null) {
            return arrowMatch.groupValues[1] to arrowMatch.groupValues[2]
        }

        // Priority 2: Labeled FROM / TO fields
        val fromMatch = Regex("(?:FROM|ORIGIN|DEP(?:ARTURE)?)\\s*[:\\-]?\\s*(?:[A-Z ]{0,20}\\()?([A-Z]{3})\\b")
            .findAll(upper)
            .map { it.groupValues[1] }
            .firstOrNull { isCandidateAirport(it) }
        val toMatch = Regex("(?:TO|DEST(?:INATION)?|ARR(?:IVAL)?)\\s*[:\\-]?\\s*(?:[A-Z ]{0,20}\\()?([A-Z]{3})\\b")
            .findAll(upper)
            .map { it.groupValues[1] }
            .firstOrNull { isCandidateAirport(it) && it != fromMatch }
        if (fromMatch != null && toMatch != null) {
            return fromMatch to toMatch
        }

        // Priority 3: Distinct known non-stopword IATA codes in appearance order
        val foundCodes = Regex("\\b([A-Z]{3})\\b")
            .findAll(upper)
            .map { it.groupValues[1] }
            .filter { isCandidateAirport(it) }
            .distinct()
            .toList()

        return when {
            foundCodes.size >= 2 -> foundCodes[0] to foundCodes[1]
            foundCodes.size == 1 -> foundCodes[0] to null
            else -> null to null
        }
    }

    private fun extractDate(upper: String, today: LocalDate): LocalDate? {
        val monthPattern = "(?:JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|OCT|NOV|DEC)"
        val dmy = Regex("\\b(\\d{1,2})[\\s\\-]+($monthPattern)(?:[\\s\\-]+(20\\d{2}))?\\b").find(upper)
        if (dmy != null) {
            val day = dmy.groupValues[1].toIntOrNull()
            val month = monthMap[dmy.groupValues[2]]
            val year = dmy.groupValues[3].toIntOrNull() ?: nearestYear(month, day, today)
            if (day != null && month != null && year != null) {
                runCatching { return LocalDate.of(year, month, day) }
            }
        }
        val mdy = Regex("\\b($monthPattern)\\s+(\\d{1,2})(?:,?\\s*(20\\d{2}))?\\b").find(upper)
        if (mdy != null) {
            val month = monthMap[mdy.groupValues[1]]
            val day = mdy.groupValues[2].toIntOrNull()
            val year = mdy.groupValues[3].toIntOrNull() ?: nearestYear(month, day, today)
            if (day != null && month != null && year != null) {
                runCatching { return LocalDate.of(year, month, day) }
            }
        }
        val iso = Regex("\\b(20\\d{2})[-/](\\d{2})[-/](\\d{2})\\b").find(upper)
        if (iso != null) {
            runCatching {
                return LocalDate.of(
                    iso.groupValues[1].toInt(),
                    iso.groupValues[2].toInt(),
                    iso.groupValues[3].toInt()
                )
            }
        }
        val slash = Regex("\\b(\\d{2})/(\\d{2})/(20\\d{2})\\b").find(upper)
        if (slash != null) {
            runCatching {
                return LocalDate.of(
                    slash.groupValues[3].toInt(),
                    slash.groupValues[2].toInt(),
                    slash.groupValues[1].toInt()
                )
            }
        }
        return null
    }

    private fun nearestYear(month: Month?, day: Int?, today: LocalDate): Int? {
        if (month == null || day == null) return null
        val candidates = listOf(today.year - 1, today.year, today.year + 1).mapNotNull { y ->
            runCatching { LocalDate.of(y, month, day) }.getOrNull()
        }
        return candidates.minByOrNull { abs(ChronoUnit.DAYS.between(today, it)) }?.year
    }

    private fun extractSeat(upper: String): String? {
        val labeled = Regex("(?:SEAT|SEAT NO\\.?)\\s*[:\\-]?\\s*(\\d{1,2}[A-K])\\b").find(upper)
        return labeled?.groupValues?.get(1)
    }

    /**
     * Extracts an explicit boarding time ("HH:mm") from boarding pass / e-ticket text,
     * supporting 12h ("2:20 PM"), 24h ("14:20" / "14.20"), and compact 4-digit ("0835" / "0835 HRS").
     */
    fun extractBoardingTime(rawText: String): String? {
        val upper = rawText.uppercase(Locale.ENGLISH)
        val label = "(?:BOARDING\\s*(?:TIME|AT|STARTS)?|BOARD\\s*TIME|BRD(?:\\s*TIME)?)(?:\\s*[:\\-]?\\s*|\\s*\\n\\s*)"

        val match12h = Regex("$label(\\d{1,2})[:.](\\d{2})\\s*(AM|PM)\\b").find(upper)
        if (match12h != null) {
            val h12 = match12h.groupValues[1].toIntOrNull()
            val min = match12h.groupValues[2].toIntOrNull()
            val amPm = match12h.groupValues[3]
            if (h12 != null && min != null && h12 in 1..12 && min in 0..59) {
                val h24 = when {
                    amPm == "AM" && h12 == 12 -> 0
                    amPm == "PM" && h12 != 12 -> h12 + 12
                    else -> h12
                }
                return "%02d:%02d".format(Locale.ENGLISH, h24, min)
            }
        }

        val match24h = Regex("$label(\\d{1,2})[:.](\\d{2})\\b").find(upper)
        if (match24h != null) {
            val h = match24h.groupValues[1].toIntOrNull()
            val min = match24h.groupValues[2].toIntOrNull()
            if (h != null && min != null && h in 0..23 && min in 0..59) {
                return "%02d:%02d".format(Locale.ENGLISH, h, min)
            }
        }

        val matchCompact = Regex("$label(\\d{2})(\\d{2})(?:\\s*(?:HRS?|H))?\\b").find(upper)
        if (matchCompact != null) {
            val h = matchCompact.groupValues[1].toIntOrNull()
            val min = matchCompact.groupValues[2].toIntOrNull()
            if (h != null && min != null && h in 0..23 && min in 0..59 && !(h == 20 && min in 20..39)) {
                return "%02d:%02d".format(Locale.ENGLISH, h, min)
            }
        }

        return null
    }

    private fun extractBookingRef(upper: String): String? {
        val labeled = Regex("(?:PNR|BOOKING\\s*REF(?:ERENCE)?|RECORD\\s*LOCATOR|CONFIRMATION(?:\\s*CODE)?)\\s*[:\\-#]?\\s*([A-Z0-9]{5,7})\\b")
            .find(upper)
        return labeled?.groupValues?.get(1)
    }
}
