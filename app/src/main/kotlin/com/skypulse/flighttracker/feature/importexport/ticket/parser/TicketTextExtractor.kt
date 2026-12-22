package com.skypulse.flighttracker.feature.importexport.ticket.parser

import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.ParsedTicketResult
import java.time.LocalDate
import java.time.Month
import java.time.Year
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import com.skypulse.flighttracker.core.model.flight.Flight

/**
 * Pure-Kotlin representation of an ML Kit `Text.Line` bounding box so Stage 1 spatial row/column
 * reconstruction and tabular header binding are 100% deterministic and JVM unit-testable.
 */
data class OcrLineBox(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val centerY: Float get() = (top + bottom) / 2f
    val centerX: Float get() = (left + right) / 2f
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    val width: Int get() = (right - left).coerceAtLeast(1)
}

/**
 * Pure Kotlin parser for both:
 * 1) Standard IATA BCBP (Bar Coded Boarding Pass) strings from PDF417 / Aztec / QR codes.
 * 2) Layout-agnostic spatial OCR text from airline e-ticket PDFs and boarding pass screenshots.
 */
object TicketTextExtractor {

    internal val aircraftFalsePositives = setOf(
        "A220", "A318", "A319", "A320", "A321", "A330", "A340", "A350", "A380",
        "B737", "B738", "B739", "B747", "B757", "B767", "B777", "B787", "B788", "B789", "B77W", "B77L",
        "E170", "E175", "E190", "E195"
    )

    internal val knownAirlinePrefixes = setOf(
        "SQ", "BA", "EK", "QR", "EY", "AI", "6E", "QP", "IX", "SG", "UK",
        "LH", "AF", "KL", "LX", "TK", "VS", "UA", "DL", "AA", "AC",
        "QF", "NZ", "NH", "JL", "KE", "OZ", "CX", "TR", "AK", "MH",
        "TG", "VN", "BR", "CI", "PR", "GA", "IB", "AZ", "OS", "SK",
        "EI", "TP", "WN", "B6", "AS", "FR", "U2", "VY", "FZ", "WY", "SV",
        "G9", "MS", "ET", "CA", "MU", "CZ", "3K", "JQ", "VA", "AY", "LO", "SN", "UL",
        "WS", "TS", "PD", "F8", "NK", "F9", "HA", "AM", "LA", "AV", "CM", "AD", "G3",
        "RJ", "GF", "KU", "ME", "LY", "SA", "KQ", "WB", "AT", "PC", "W6", "EW", "DY", "FI", "BT"
    )

    internal val nonFlightPrefixes = setOf(
        "AM", "PM", "NO", "ID", "TO", "AT", "IN", "ON", "DE", "ST", "RD", "TH",
        "BY", "OF", "OR", "IS", "IT", "RM", "HR", "KG", "LB", "CM", "MM", "FT",
        "PC", "RS", "US", "EU", "GB", "AU", "CA", "AE", "SG"
    )

    /** Common 3-letter English / aviation / currency / ticket / calendar tokens that collide with small IATA codes. */
    internal val iataStopwords = setOf(
        "THE", "AND", "FOR", "ARE", "NOT", "YOU", "OUR", "ALL", "ONE", "TWO", "SIX", "TEN",
        "OUT", "WAY", "NEW", "OLD", "NOW", "DAY", "PER", "VIA", "END", "TOP", "OFF", "GET",
        "SET", "ADD", "RUN", "PAY", "BUY", "DUE", "SEE", "BIG", "LOW", "MAX", "MIN", "YES",
        "NON", "HAS", "HAD", "CAN", "USE", "ANY", "MAY", "WAS", "WHO", "HOW", "ITS", "OWN",
        "AIR", "FLY", "JET", "PNR", "FLT", "DEP", "ARR", "REF", "SEQ", "BAG", "TAX", "FEE",
        "INT", "DOM", "VIP", "APP", "WEB", "PDF", "SMS", "TEL", "FAX", "EXT", "APT", "BOX",
        "ROW", "STD", "STA", "ETA", "ETD", "ATD", "ATA", "INC", "LTD", "LLC", "PLC", "ECO",
        "BIZ", "USD", "EUR", "GBP", "INR", "SGD", "AED", "AUD", "CAD", "JPY", "CHF", "MYR",
        "NZD", "HKD", "CNY", "THB", "SAR", "QAR", "KWD", "OMR", "ZAR", "KRW", "TWD", "PHP",
        "NUC", "AGT", "IBE", "TFC", "CAB", "LEG", "HRS", "KGS", "LBS", "FOP", "CHD", "INF", "ADT",
        "UTC", "GMT", "IST", "EST", "PST", "CST", "MST", "CET", "BST", "SGT", "JST", "AET",
        "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN",
        "JAN", "FEB", "MAR", "APR", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
    )

    internal val monthMap = mapOf(
        "JAN" to Month.JANUARY, "JANUARY" to Month.JANUARY,
        "FEB" to Month.FEBRUARY, "FEBRUARY" to Month.FEBRUARY,
        "MAR" to Month.MARCH, "MARCH" to Month.MARCH,
        "APR" to Month.APRIL, "APRIL" to Month.APRIL,
        "MAY" to Month.MAY,
        "JUN" to Month.JUNE, "JUNE" to Month.JUNE,
        "JUL" to Month.JULY, "JULY" to Month.JULY,
        "AUG" to Month.AUGUST, "AUGUST" to Month.AUGUST,
        "SEP" to Month.SEPTEMBER, "SEPT" to Month.SEPTEMBER, "SEPTEMBER" to Month.SEPTEMBER,
        "OCT" to Month.OCTOBER, "OCTOBER" to Month.OCTOBER,
        "NOV" to Month.NOVEMBER, "NOVEMBER" to Month.NOVEMBER,
        "DEC" to Month.DECEMBER, "DECEMBER" to Month.DECEMBER
    )

    internal const val FULL_MONTH_PATTERN =
        "(?:JANUARY|FEBRUARY|MARCH|APRIL|JUNE|JULY|AUGUST|SEPTEMBER|SEPT|OCTOBER|NOVEMBER|DECEMBER|JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|OCT|NOV|DEC)"

    /** Strict boundary flight-number regex preventing Skywards/loyalty/tax/baggage false matches. */
    internal val STRICT_FLIGHT_NUMBER_REGEX =
        Regex("""(?<![A-Z0-9\-])([A-Z]{2}|[A-Z]\d|\d[A-Z])\s?(\d{1,4})(?![A-Z0-9/:])""")

    internal val LABELED_FLIGHT_NUMBER_REGEX =
        Regex("""(?:FLIGHT|FLT|FLIGHT\s+NO\.?|FLIGHT\s*#)\s*[:\-]?\s*([A-Z]{2}|[A-Z]\d|\d[A-Z])\s?(\d{1,4})(?![A-Z0-9/:])""")

    private val DATE_DMY_REGEX =
        Regex("""(?<![A-Z0-9])(\d{1,2})[\s.,\-]*($FULL_MONTH_PATTERN)(?:[\s.,\-]*(20\d{2}))?(?![A-Z0-9])""")
    private val DATE_MDY_REGEX =
        Regex("""(?<![A-Z0-9])($FULL_MONTH_PATTERN)[\s.,\-]+(\d{1,2})(?:ST|ND|RD|TH)?(?:[\s.,\-]+(20\d{2}))?(?![A-Z0-9])""")
    private val DATE_ISO_REGEX =
        Regex("""(?<!\d)(20\d{2})[-/](\d{1,2})[-/](\d{1,2})(?!\d)""")
    private val DATE_SLASH_REGEX =
        Regex("""(?<!\d)(\d{1,2})/(\d{1,2})/(20\d{2})(?!\d)""")

    private val BOILERPLATE_SECTION_START_REGEX = Regex(
        """^(?:FARE\s+INFORMATION|FARE\s+CALCULATION|TAXES\s*/\s*FEES|TAXES\s+AND\s+FEES|FORM\s+OF\s+PAYMENT|PAYMENT\s+DETAILS|PAYMENT\s+INFORMATION|HAZARDOUS\s+MATERIALS|DANGEROUS\s+GOODS|CABIN\s+BAGGAGE\s+ALLOWANCE|CHECKED\s+BAGGAGE\s+NOTIFICATION|CONDITIONS\s+OF\s+CARRIAGE|INFLIGHT\s+ENTERTAINMENT|RESTRICTED\s+ITEMS|BAGGAGE\s+POLICY|IMPORTANT\s+INFORMATION\s+ON\s+DANGEROUS)""",
        RegexOption.IGNORE_CASE
    )

    private val ITINERARY_RESUME_REGEX = Regex(
        """^(?:YOUR\s+TRAVEL\s+INFORMATION|TRAVEL\s+INFORMATION|ITINERARY|FLIGHT\s+DETAILS|(?:LEG|FLIGHT|SEGMENT)\s+\d+\s+OF\s+\d+|OUTBOUND|RETURN\b)""",
        RegexOption.IGNORE_CASE
    )

    private val METADATA_IGNORE_LINE_REGEX = Regex(
        """(?:ISSUED\s+BY\s*/\s*DATE|DATE\s+OF\s+ISSUE|ISSUE\s+DATE|COUPON\s+VALIDITY|NOT\s+VALID\s+BEFORE|NOT\s+VALID\s+AFTER|\bNOT\s+BEFORE\b|\bNOT\s+AFTER\b|TICKET\s+NUMBER|E-?TICKET\s+(?:NO\.?|NUMBER)|SKYWARDS|FREQUENT\s+FLYER|MEMBERSHIP\s+(?:NO\.?|NUMBER|ID)|FARE\s+CALCULATION|FARE\s+BASIS|ENDORSEMENTS\s*/\s*RESTRICTIONS|FORM\s+OF\s+PAYMENT|CABIN\s+BAGGAGE\s+ALLOWANCE|HAZARDOUS\s+MATERIALS|DANGEROUS\s+GOODS)""",
        RegexOption.IGNORE_CASE
    )

    private val SCHEDULE_COLUMN_HEADER_MAP: List<Pair<Regex, String>> = listOf(
        Regex("""^CHECK[\s\-]?IN(?:\s+AT)?$""", RegexOption.IGNORE_CASE) to "Check-in",
        Regex("""^DEPART(?:URE|S|ING)?$""", RegexOption.IGNORE_CASE) to "Departure",
        Regex("""^ARRIV(?:AL|ES|ING)$""", RegexOption.IGNORE_CASE) to "Arrival",
        Regex("""^FLIGHT(?:\s+(?:NO\.?|NUMBER|#))?$""", RegexOption.IGNORE_CASE) to "Flight",
        Regex("""^STATUS$""", RegexOption.IGNORE_CASE) to "Status",
        Regex("""^SEAT(?:\s+NO\.?)?$""", RegexOption.IGNORE_CASE) to "Seat",
        Regex("""^TERMINAL$""", RegexOption.IGNORE_CASE) to "Terminal",
        Regex("""^GATE$""", RegexOption.IGNORE_CASE) to "Gate",
        Regex("""^DURATION$""", RegexOption.IGNORE_CASE) to "Duration",
        Regex("""^AIRCRAFT(?:\s+TYPE)?$""", RegexOption.IGNORE_CASE) to "Aircraft",
        Regex("""^(?:CABIN|CLASS)$""", RegexOption.IGNORE_CASE) to "Cabin",
        Regex("""^BAGGAGE(?:\s+ALLOWANCE)?$""", RegexOption.IGNORE_CASE) to "Baggage"
    )

    private val LEG_BANNER_REGEX = Regex(
        """\b(?:LEG|FLIGHT|SEGMENT)\s+\d+\s+OF\s+\d+\b""",
        RegexOption.IGNORE_CASE
    )

    // ---------------------------------------------------------------- Stage 1: Spatial Reconstruction

    /**
     * Reconstructs reading-order text from ML Kit `Text.Line` bounding boxes:
     *  1. Groups lines whose vertical centers overlap (`abs(cyA - cyB) <= 0.55 * min(hA, hB)`),
     *     sorting rows top-to-bottom and cells left-to-right, separated by `"  |  "`.
     *  2. Detects tabular schedule header rows (>= 2 known column headers like `Flight | Check-in |
     *     Departure | Arrival`) and binds vertically aligned values in the following 1–3 rows by
     *     horizontal X-overlap into normalized labeled rows.
     */
    fun reconstructSpatialText(lines: List<OcrLineBox>): String {
        val valid = lines.filter { it.text.isNotBlank() }
        if (valid.isEmpty()) return ""

        data class VisualRow(
            val boxes: MutableList<OcrLineBox>,
            var avgCenterY: Float,
            var minHeight: Int,
            var top: Int,
            var bottom: Int
        )

        val sorted = valid.sortedWith(compareBy<OcrLineBox>({ it.top }, { it.left }))
        val rows = mutableListOf<VisualRow>()

        for (box in sorted) {
            val match = rows.minByOrNull { row -> abs(box.centerY - row.avgCenterY) }
            val fitsRow = match != null &&
                abs(box.centerY - match.avgCenterY) <= 0.55f * min(box.height, match.minHeight).toFloat().coerceAtLeast(1f)
            if (fitsRow && match != null) {
                match.boxes.add(box)
                match.avgCenterY = match.boxes.map { it.centerY }.average().toFloat()
                match.minHeight = min(match.minHeight, box.height)
                match.top = min(match.top, box.top)
                match.bottom = max(match.bottom, box.bottom)
            } else {
                rows.add(
                    VisualRow(
                        boxes = mutableListOf(box),
                        avgCenterY = box.centerY,
                        minHeight = box.height,
                        top = box.top,
                        bottom = box.bottom
                    )
                )
            }
        }

        rows.sortBy { it.avgCenterY }
        rows.forEach { it.boxes.sortBy { b -> b.left } }

        val outputLines = mutableListOf<String>()
        var rowIdx = 0
        while (rowIdx < rows.size) {
            val row = rows[rowIdx]
            val headerCols = detectTabularHeaderColumns(row.boxes)
            if (headerCols.size >= 2) {
                val colValues = LinkedHashMap<Int, MutableList<String>>()
                headerCols.indices.forEach { colValues[it] = mutableListOf() }

                val headerHeight = (row.bottom - row.top).coerceAtLeast(12)
                var consumed = 0
                var lastBottom = row.bottom

                for (lookAhead in 1..3) {
                    val nextIdx = rowIdx + lookAhead
                    if (nextIdx >= rows.size) break
                    val candidateRow = rows[nextIdx]
                    val rowJoined = candidateRow.boxes.joinToString(" ") { it.text.trim() }
                    if (LEG_BANNER_REGEX.containsMatchIn(rowJoined)) break
                    if (BOILERPLATE_SECTION_START_REGEX.containsMatchIn(rowJoined)) break
                    if (detectTabularHeaderColumns(candidateRow.boxes).size >= 2) break
                    if (candidateRow.top - lastBottom > headerHeight * 4) break

                    // Bind each box in the candidate row to its best X-aligned header column
                    var boundAny = false
                    for (cell in candidateRow.boxes) {
                        val bestCol = findBestHeaderColumn(cell, headerCols)
                        if (bestCol >= 0) {
                            colValues[bestCol]?.add(cell.text.trim())
                            boundAny = true
                        }
                    }
                    if (!boundAny) break
                    consumed++
                    lastBottom = candidateRow.bottom
                }

                if (consumed > 0) {
                    val labeledParts = headerCols.mapIndexedNotNull { idx, col ->
                        val joinedVal = colValues[idx]?.joinToString(" ")?.trim().orEmpty()
                        if (joinedVal.isNotEmpty()) "${col.label}: $joinedVal" else null
                    }
                    if (labeledParts.isNotEmpty()) {
                        outputLines.add(labeledParts.joinToString("  |  "))
                        rowIdx += 1 + consumed
                        continue
                    }
                }
            }

            outputLines.add(row.boxes.joinToString("  |  ") { it.text.trim() })
            rowIdx++
        }

        return outputLines.joinToString("\n")
    }

    private data class HeaderColumn(
        val label: String,
        val left: Int,
        val right: Int,
        val centerX: Float
    )

    private fun detectTabularHeaderColumns(boxes: List<OcrLineBox>): List<HeaderColumn> {
        val cols = mutableListOf<HeaderColumn>()
        for (box in boxes) {
            val cleaned = box.text.trim().trimEnd(':')
            val matched = SCHEDULE_COLUMN_HEADER_MAP.firstOrNull { (re, _) -> re.matches(cleaned) }
            if (matched != null) {
                cols.add(HeaderColumn(matched.second, box.left, box.right, box.centerX))
            }
        }
        return cols
    }

    private fun findBestHeaderColumn(cell: OcrLineBox, headers: List<HeaderColumn>): Int {
        // 1. Prefer direct horizontal X-overlap
        var bestOverlapIdx = -1
        var bestOverlap = 0
        for (i in headers.indices) {
            val h = headers[i]
            val overlap = min(cell.right, h.right) - max(cell.left, h.left)
            if (overlap > bestOverlap) {
                bestOverlap = overlap
                bestOverlapIdx = i
            }
        }
        if (bestOverlapIdx >= 0) return bestOverlapIdx

        // 2. Fallback: nearest column left-edge / centerX within half the inter-column gap
        var bestIdx = -1
        var bestDist = Float.MAX_VALUE
        for (i in headers.indices) {
            val h = headers[i]
            val colSpan = when {
                i < headers.lastIndex -> (headers[i + 1].left - h.left).coerceAtLeast(40)
                i > 0 -> (h.left - headers[i - 1].left).coerceAtLeast(40)
                else -> max((h.right - h.left) * 3, 120)
            }
            val dist = min(abs(cell.left - h.left).toFloat(), abs(cell.centerX - h.centerX))
            if (dist <= colSpan * 0.75f && dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }
        return bestIdx
    }

    // ---------------------------------------------------------------- Stage 2: Boilerplate & Noise Filter

    /**
     * Strips fare calculation, tax breakdown, hazardous goods, baggage T&Cs, and non-itinerary
     * metadata lines BEFORE leg segmentation so phantom flights & issue dates never pollute results.
     */
    fun stripBoilerplateLines(lines: List<String>): List<String> {
        val kept = mutableListOf<String>()
        var inBoilerplateSection = false

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            val upper = trimmed.uppercase(Locale.ENGLISH)

            if (ITINERARY_RESUME_REGEX.containsMatchIn(upper)) {
                inBoilerplateSection = false
            } else if (BOILERPLATE_SECTION_START_REGEX.containsMatchIn(upper)) {
                inBoilerplateSection = true
                continue
            }

            if (inBoilerplateSection) continue
            if (METADATA_IGNORE_LINE_REGEX.containsMatchIn(upper)) continue

            kept.add(trimmed)
        }
        return kept
    }

    /** Deduplicates repeated adjacent OCR IATA tokens like `"Departing MEL MEL"` -> `"Departing MEL"`. */
    fun deduplicateRepeatedTokens(line: String): String =
        line.replace(Regex("""\b([A-Z]{3})\s+\1\b"""), "$1")

    /**
     * Validates an airline code + digits candidate strictly against [AirlineDirectory],
     * [knownAirlinePrefixes], [aircraftFalsePositives], and [nonFlightPrefixes].
     */
    fun isValidAirlineFlight(code: String, rawDigits: String): Boolean {
        val c = code.uppercase(Locale.ROOT)
        val digits = rawDigits.trimStart('0').ifEmpty { "0" }
        if (digits == "0" || rawDigits.length > 4) return false
        if (c in nonFlightPrefixes) return false
        if (!c.any { it.isLetter() }) return false
        if ("$c$rawDigits" in aircraftFalsePositives || "$c$digits" in aircraftFalsePositives) return false
        return c in knownAirlinePrefixes || AirlineDirectory.airlineNameFor(c) != null
    }

    // ---------------------------------------------------------------- Stage 3: Universal Date Parser

    /**
     * Extracts all valid dates in appearance order across international airline & OCR formats:
     * `01Dec2026`, `01 Dec2026`, `01 Dec 2026`, `02.Jan2027`, `04-Jun-2027`, `Fri 04 Jun, 2027`,
     * `4 June, 2027`, `Jun 04, 2027`, `Fri, Jun 4 2027`, `2027-06-04`, `04/06/2027`, `04 Jun`.
     */
    fun extractAllDates(rawText: String, today: LocalDate = LocalDate.now()): List<LocalDate> {
        if (rawText.isBlank()) return emptyList()
        val upper = rawText.uppercase(Locale.ENGLISH)
        val found = mutableListOf<Triple<Int, Int, LocalDate>>() // start, end, date

        fun addIfNonOverlapping(start: Int, end: Int, date: LocalDate) {
            if (found.none { (s, e, _) -> start <= e && end >= s }) {
                found.add(Triple(start, end, date))
            }
        }

        // 1. ISO first (unambiguous YYYY-MM-DD)
        DATE_ISO_REGEX.findAll(upper).forEach { m ->
            runCatching {
                LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            }.getOrNull()?.let { addIfNonOverlapping(m.range.first, m.range.last, it) }
        }

        // 2. DD[sep]Mon[sep]YYYY (including tight OCR `01Dec2026`, `02.Jan2027`, `Fri 04 Jun, 2027`)
        DATE_DMY_REGEX.findAll(upper).forEach { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return@forEach
            val month = monthMap[m.groupValues[2]] ?: return@forEach
            val year = m.groupValues[3].toIntOrNull() ?: nearestYear(month, day, today) ?: return@forEach
            runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let {
                addIfNonOverlapping(m.range.first, m.range.last, it)
            }
        }

        // 3. Mon[sep]DD[sep]YYYY (including `Jun 04, 2027`, `Fri, Jun 4 2027`, `June 04, 2027`)
        DATE_MDY_REGEX.findAll(upper).forEach { m ->
            val month = monthMap[m.groupValues[1]] ?: return@forEach
            val day = m.groupValues[2].toIntOrNull() ?: return@forEach
            val year = m.groupValues[3].toIntOrNull() ?: nearestYear(month, day, today) ?: return@forEach
            runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let {
                addIfNonOverlapping(m.range.first, m.range.last, it)
            }
        }

        // 4. DD/MM/YYYY
        DATE_SLASH_REGEX.findAll(upper).forEach { m ->
            val first = m.groupValues[1].toIntOrNull() ?: return@forEach
            val second = m.groupValues[2].toIntOrNull() ?: return@forEach
            val year = m.groupValues[3].toIntOrNull() ?: return@forEach
            val parsed = runCatching { LocalDate.of(year, second, first) }.getOrNull()
                ?: runCatching { LocalDate.of(year, first, second) }.getOrNull()
            parsed?.let { addIfNonOverlapping(m.range.first, m.range.last, it) }
        }

        return found.sortedBy { it.first }.map { it.third }.distinct()
    }

    // ---------------------------------------------------------------- IATA BCBP & Single-Leg OCR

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
        val filteredText = stripBoilerplateLines(rawText.lines()).joinToString("\n")
        val effectiveText = filteredText.ifBlank { rawText }
        val upper = deduplicateRepeatedTokens(effectiveText.uppercase(Locale.ENGLISH))

        val flightNumber = extractFlightNumber(upper)
        val (origin, dest) = extractRoute(upper)
        val date = extractAllDates(upper, today).firstOrNull()
        val seat = extractSeat(upper)
        val boardingTime = extractBoardingTime(upper)
        val pnr = extractBookingRef(rawText.uppercase(Locale.ENGLISH)) ?: extractBookingRef(upper)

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
        for (labeled in LABELED_FLIGHT_NUMBER_REGEX.findAll(upper)) {
            val code = labeled.groupValues[1]
            val rawDigits = labeled.groupValues[2]
            if (isValidAirlineFlight(code, rawDigits)) {
                val num = rawDigits.trimStart('0').ifEmpty { rawDigits }
                return "$code $num"
            }
        }

        // Priority 2: Strict-boundary airline code + 1..4 digits validated against AirlineDirectory
        for (match in STRICT_FLIGHT_NUMBER_REGEX.findAll(upper)) {
            val code = match.groupValues[1]
            val rawDigits = match.groupValues[2]
            if (isValidAirlineFlight(code, rawDigits)) {
                val num = rawDigits.trimStart('0').ifEmpty { rawDigits }
                return "$code $num"
            }
        }

        return null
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
        val labeled = Regex("(?:YOUR\\s+)?(?:PNR|BOOKING\\s*REF(?:ERENCE)?|RECORD\\s*LOCATOR|CONFIRMATION(?:\\s*(?:CODE|NUMBER|#))?)\\s*[:\\-#|]?\\s*\\n?\\s*([A-Z0-9]{5,7})\\b")
            .find(upper)
        return labeled?.groupValues?.get(1)
    }
}
