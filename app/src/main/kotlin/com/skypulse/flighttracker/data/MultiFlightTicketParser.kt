package com.skypulse.flighttracker.data

import com.skypulse.flighttracker.model.ParsedTicketResult
import com.skypulse.flighttracker.model.formatTerminalShort
import com.skypulse.flighttracker.ticket.TicketTextExtractor
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

/**
 * A single flight leg parsed from a multi-leg IATA BCBP barcode (`M1`–`M9`) or multi-page e-ticket PDF.
 * Designed for direct binding inside a selectable Multi-Flight Checklist UI.
 */
data class ParsedFlightLeg(
    val flightNumber: String?,
    val originIata: String?,
    val destinationIata: String?,
    val flightDate: LocalDate?,
    val departureTime: LocalTime? = null,
    val arrivalDate: LocalDate? = null,
    val arrivalTime: LocalTime? = null,
    val overnightDayOffset: Int = 0,
    val terminal: String? = null,
    val arrivalTerminal: String? = null,
    val gate: String? = null,
    val seat: String? = null,
    val cabinClass: String? = null,
    val boardingTime: String? = null,
    val bookingRef: String? = null,
    val passengerName: String? = null,
    val parsedFromBarcode: Boolean = false,
    val sectionHint: String? = null,
    val isSelected: Boolean = true
) {
    val hasRoute: Boolean get() = !originIata.isNullOrBlank() && !destinationIata.isNullOrBlank()
    val canImport: Boolean get() = hasRoute && flightDate != null

    /** Converts this leg to the legacy single-flight [ParsedTicketResult] shape. */
    fun toParsedTicketResult(): ParsedTicketResult {
        val summary = buildString {
            append(if (parsedFromBarcode) "Decoded IATA Boarding Pass Barcode (" else "Scanned from ticket text: ")
            append(flightNumber ?: "Flight # not detected")
            if (hasRoute) append(" • $originIata → $destinationIata")
            if (!seat.isNullOrBlank()) append(" • Seat $seat")
            if (!boardingTime.isNullOrBlank()) append(" • Boarding $boardingTime")
            if (parsedFromBarcode) append(')')
        }
        return ParsedTicketResult(
            flightNumber = flightNumber,
            originIata = originIata,
            destinationIata = destinationIata,
            flightDate = flightDate,
            seat = seat,
            boardingTime = boardingTime,
            bookingRef = bookingRef,
            passengerName = passengerName,
            rawSummary = summary,
            parsedFromBarcode = parsedFromBarcode
        )
    }
}

/**
 * Aggregated output across all pages and barcodes of a scanned ticket or multi-leg itinerary PDF.
 */
data class MultiFlightTicketResult(
    val legs: List<ParsedFlightLeg>,
    val sharedBookingRef: String? = null,
    val passengerName: String? = null,
    val totalPagesScanned: Int = 1,
    val barcodeCount: Int = 0,
    val rawSummary: String = ""
) {
    val primaryLeg: ParsedFlightLeg? get() = legs.firstOrNull()
    val isMultiFlight: Boolean get() = legs.size > 1
}

/**
 * Pure-Kotlin deterministic parser supporting:
 * 1) Multi-leg IATA Resolution 792 BCBP barcodes (`M1`–`M9`), iterating every repeated leg block.
 * 2) Multi-page OCR e-ticket segmentation (e.g. 4-leg Emirates roundtrip `BLR->DXB->MEL->DXB->BLR`),
 *    extracting per-leg origin/destination, dates, dep/arr times (`+1` overnight), terminal, gate,
 *    seat, cabin class, and shared PNR.
 * 3) Cross-page deduplication, field merging, and chronological sorting.
 */
object MultiFlightTicketParser {

    private const val BCBP_HEADER_LEN = 23
    private const val BCBP_LEG_MANDATORY_LEN = 37

    private val MONTH_PATTERN = "(?:JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|OCT|NOV|DEC)"
    private val DATE_DMY_REGEX = Regex("""\b(\d{1,2})[\s\-]+($MONTH_PATTERN)(?:[\s\-]+(20\d{2}))?\b""")
    private val DATE_MDY_REGEX = Regex("""\b($MONTH_PATTERN)\s+(\d{1,2})(?:,?\s*(20\d{2}))?\b""")
    private val DATE_ISO_REGEX = Regex("""\b(20\d{2})[-/](\d{2})[-/](\d{2})\b""")
    private val DATE_SLASH_REGEX = Regex("""\b(\d{2})/(\d{2})/(20\d{2})\b""")

    private val ROUTE_PAIR_REGEX = Regex("""\b([A-Z]{3})\s*(?:->|→|—|–|-|\bTO\b)\s*([A-Z]{3})\b""")
    private val FLIGHT_TOKEN_REGEX = Regex("""\b([A-Z0-9]{2})\s?(\d{1,4})\b""")
    private val LABELED_FLIGHT_REGEX = Regex("""(?:FLIGHT|FLT|FLIGHT\s+NO\.?|FLIGHT\s*#)\s*[:\-]?\s*([A-Z0-9]{2})\s*(\d{1,4})\b""")
    private val BCBP_LEG_FALLBACK_REGEX = Regex("""[A-Z0-9 ]{7}[A-Z]{6}[A-Z0-9 ]{3}\s*\d{1,4}\s*\d{3}""")

    private val TIME_24_REGEX = Regex("""\b([01]?\d|2[0-3])[:.](\d{2})(?:\s*(\+[12]|\(\+[12]\))|\b)(?!\s*(?:AM|PM))""")
    private val TIME_12_REGEX = Regex("""\b(1[0-2]|0?[1-9])[:.](\d{2})\s*(AM|PM)(?:\s*(\+[12]|\(\+[12]\))|\b)""")
    private val OVERNIGHT_MARKER_REGEX = Regex("""(?:\(\s*\+([12])\s*\)|\+([12])\s*(?:DAY|D\b)|\b(\d{1,2}[:.]\d{2})\s*\+([12])\b|\bNEXT\s+DAY\b)""")

    private val SEAT_REGEX = Regex("""(?:SEAT(?:\s+NO\.?)?)\s*[:\-]?\s*(\d{1,2}[A-K])\b""")
    private val GATE_REGEX = Regex("""(?:GATE)\s*[:\-]?\s*([A-Z]?\d{1,3}[A-Z]?)\b""")
    private val TERMINAL_REGEX = Regex("""(?:TERMINAL|TERM\.?)\s*[:\-]?\s*([A-Z]?\d{1,2}[A-Z]?)\b|\b(T[1-9][A-Z]?)\b""")
    private val PNR_REGEX = Regex("""(?:PNR|BOOKING\s*REF(?:ERENCE)?|RECORD\s*LOCATOR|CONFIRMATION(?:\s*(?:CODE|NUMBER|#))?)\s*[:\-#]?\s*([A-Z0-9]{5,7})\b""")
    private val PASSENGER_REGEX = Regex("""(?:PASSENGER(?:\s+NAME)?|NAME|TRAVELLER|TRAVELER)\s*[:\-]\s*([A-Z][A-Z /]{2,35})""")
    private val CABIN_REGEX = Regex("""\b(PREMIUM\s+ECONOMY|FIRST\s+CLASS|BUSINESS(?:\s+CLASS)?|ECONOMY(?:\s+CLASS)?|FIRST)\b""")
    private val SECTION_REGEX = Regex("""\b(OUTBOUND|DEPARTING\s+FLIGHT|RETURN(?:ING)?|INBOUND|ONWARD)\b""")

    private val LABELED_DEP_LINE = Regex("""\b(?:DEP(?:ART(?:URE|ING)?)?|FROM|ORIGIN)\b""")
    private val LABELED_ARR_LINE = Regex("""\b(?:ARR(?:IV(?:AL|E|ING))?|TO|DEST(?:INATION)?)\b""")

    private val IGNORED_FLIGHT_PREFIXES = setOf(
        "AM", "PM", "NO", "ID", "TO", "AT", "IN", "ON", "DE", "ST", "RD", "TH", "BY", "OF", "OR", "IS", "IT", "RM", "HR"
    )

    /**
     * Parses ALL leg blocks inside an IATA Resolution 792 BCBP barcode string (`M1`–`M9`).
     */
    fun parseBcbpAllLegs(raw: String, today: LocalDate = LocalDate.now()): List<ParsedFlightLeg> {
        val text = raw.trimEnd()
        if (text.length < 48 || text[0] != 'M' || text[1] !in '1'..'9') {
            return emptyList()
        }

        val expectedLegs = text[1] - '0'
        val passengerRaw = text.substring(2, 22).trim()
        val passengerClean = formatPassengerName(passengerRaw)
        val legs = mutableListOf<ParsedFlightLeg>()

        var offset = BCBP_HEADER_LEN
        for (legIndex in 0 until expectedLegs) {
            // Ensure mandatory fields fit (allow slight truncation down to 25 chars on single-leg codes)
            val minNeeded = if (legIndex == 0 && expectedLegs == 1) 25 else BCBP_LEG_MANDATORY_LEN
            if (offset + minNeeded > text.length) {
                if (legIndex > 0) {
                    val foundNext = BCBP_LEG_FALLBACK_REGEX.find(text, offset)
                    if (foundNext != null && foundNext.range.first + minNeeded <= text.length) {
                        offset = foundNext.range.first
                    } else {
                        break
                    }
                } else {
                    break
                }
            }

            val pnr = safeSlice(text, offset, offset + 7).trim()
            val origin = safeSlice(text, offset + 7, offset + 10).trim().uppercase(Locale.ROOT)
            val dest = safeSlice(text, offset + 10, offset + 13).trim().uppercase(Locale.ROOT)
            val carrier = safeSlice(text, offset + 13, offset + 16).trim().uppercase(Locale.ROOT)
            val flightDigits = safeSlice(text, offset + 16, offset + 21).trim().trimStart('0').ifEmpty { "0" }
            val julianStr = safeSlice(text, offset + 21, offset + 24).trim()
            val compartment = safeSlice(text, offset + 24, offset + 25).firstOrNull()
            val seatRaw = safeSlice(text, offset + 25, offset + 29).trim().trimStart('0')
            val varSizeHex = safeSlice(text, offset + 35, offset + 37).trim()

            if (origin.length == 3 && dest.length == 3 && origin != dest && carrier.length >= 2) {
                val flightNum = "$carrier $flightDigits"
                val parsedDate = julianStr.toIntOrNull()?.takeIf { it in 1..366 }?.let { dayOfYear ->
                    TicketTextExtractor.resolveNearestJulianDate(dayOfYear, today)
                }
                legs.add(
                    ParsedFlightLeg(
                        flightNumber = flightNum,
                        originIata = origin,
                        destinationIata = dest,
                        flightDate = parsedDate,
                        seat = seatRaw.takeIf { it.isNotBlank() && it != "INF" },
                        cabinClass = compartment?.let(::cabinLabelForCode),
                        bookingRef = pnr.takeIf { it.isNotBlank() },
                        passengerName = passengerClean,
                        parsedFromBarcode = true,
                        isSelected = true
                    )
                )
            }

            val varSize = varSizeHex.toIntOrNull(16)
            if (varSize != null && varSize >= 0 && offset + BCBP_LEG_MANDATORY_LEN + varSize <= text.length) {
                offset += BCBP_LEG_MANDATORY_LEN + varSize
            } else {
                // Defensive fallback: scan forward for the next leg block
                val searchFrom = (offset + 30).coerceAtMost(text.length)
                val nextMatch = BCBP_LEG_FALLBACK_REGEX.find(text, searchFrom) ?: break
                offset = nextMatch.range.first
            }
        }

        return legs
    }

    /**
     * Parses ALL flight legs from raw OCR text across one or more e-ticket PDF pages.
     */
    fun parseOcrAllLegs(rawText: String, today: LocalDate = LocalDate.now()): List<ParsedFlightLeg> {
        if (rawText.isBlank()) return emptyList()
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()

        val upperFull = rawText.uppercase(Locale.ENGLISH)
        val sharedPnr = extractSharedPnr(upperFull)
        val sharedPassenger = extractPassengerName(upperFull)

        data class RawSegment(
            val headerFlight: String?,
            val sectionHint: String?,
            val lines: MutableList<String>
        )

        val segments = mutableListOf<RawSegment>()
        var currentSection: String? = null
        var current: RawSegment? = null
        var prevUnclaimedRouteLine: String? = null

        for (line in lines) {
            val upper = line.uppercase(Locale.ENGLISH)

            // Update Outbound / Return section marker
            SECTION_REGEX.find(upper)?.let { m ->
                val rawSec = m.groupValues[1]
                currentSection = when {
                    rawSec.startsWith("RETURN") || rawSec.startsWith("INBOUND") -> "Return"
                    else -> "Outbound"
                }
            }

            val lineFlight = extractLineFlightNumber(upper)
            if (lineFlight != null) {
                // Decide whether this starts a new segment or repeats the same flight inside the current one
                val sameAsCurrent = current != null && current.headerFlight == lineFlight
                if (!sameAsCurrent) {
                    val segLines = mutableListOf<String>()
                    // Attach preceding route-only line if it belonged to this flight header
                    prevUnclaimedRouteLine?.let {
                        segLines.add(it)
                        prevUnclaimedRouteLine = null
                    }
                    segLines.add(line)
                    val seg = RawSegment(lineFlight, currentSection, segLines)
                    segments.add(seg)
                    current = seg
                    continue
                }
            } else {
                // Track route-only line right before a flight number line (e.g. "BLR -> DXB\nEK 569")
                if (extractRoutePair(upper) != null && current == null) {
                    prevUnclaimedRouteLine = line
                }
                // Check if this line is a new route-only block after a blank/section break
                if (current == null && extractRoutePair(upper) != null &&
                    (upper.contains("->") || upper.contains("→") || upper.contains(" TO "))
                ) {
                    val seg = RawSegment(null, currentSection, mutableListOf(line))
                    segments.add(seg)
                    current = seg
                    prevUnclaimedRouteLine = null
                    continue
                }
            }

            if (current != null) {
                current.lines.add(line)
            }
        }

        val parsedLegs = mutableListOf<ParsedFlightLeg>()
        for (seg in segments) {
            parseSegment(
                flightNumber = seg.headerFlight,
                lines = seg.lines,
                sectionHint = seg.sectionHint,
                sharedPnr = sharedPnr,
                sharedPassenger = sharedPassenger,
                today = today
            )?.let { parsedLegs.add(it) }
        }

        // If no segmented legs matched cleanly, fall back to single-flight OCR extraction
        if (parsedLegs.isEmpty()) {
            val single = TicketTextExtractor.extractFromOcrText(rawText, today)
            if (single.flightNumber != null || (single.originIata != null && single.destinationIata != null)) {
                parsedLegs.add(
                    ParsedFlightLeg(
                        flightNumber = single.flightNumber,
                        originIata = single.originIata,
                        destinationIata = single.destinationIata,
                        flightDate = single.flightDate,
                        seat = single.seat,
                        boardingTime = single.boardingTime,
                        bookingRef = single.bookingRef ?: sharedPnr,
                        passengerName = sharedPassenger,
                        parsedFromBarcode = false
                    )
                )
            }
        }

        return deduplicateAndSort(parsedLegs)
    }

    /**
     * Combines all scanned BCBP barcode payloads and per-page OCR texts into one deduplicated,
     * chronologically sorted [MultiFlightTicketResult].
     */
    fun parseMultiPageTicket(
        barcodePayloads: List<String>,
        ocrPages: List<String>,
        today: LocalDate = LocalDate.now()
    ): MultiFlightTicketResult {
        val barcodeLegs = mutableListOf<ParsedFlightLeg>()
        var validBarcodes = 0
        for (payload in barcodePayloads) {
            val decoded = parseBcbpAllLegs(payload, today)
            if (decoded.isNotEmpty()) {
                validBarcodes++
                barcodeLegs.addAll(decoded)
            }
        }

        val combinedOcr = ocrPages.filter { it.isNotBlank() }.joinToString("\n")
        val ocrLegs = if (combinedOcr.isNotBlank()) parseOcrAllLegs(combinedOcr, today) else emptyList()

        val allMerged = deduplicateAndSort(barcodeLegs + ocrLegs)
        val sharedPnr = allMerged.firstNotNullOfOrNull { it.bookingRef }
            ?: combinedOcr.takeIf { it.isNotBlank() }?.let { extractSharedPnr(it.uppercase(Locale.ENGLISH)) }
        val passenger = allMerged.firstNotNullOfOrNull { it.passengerName }
            ?: combinedOcr.takeIf { it.isNotBlank() }?.let { extractPassengerName(it.uppercase(Locale.ENGLISH)) }

        val finalLegs = allMerged.map { leg ->
            leg.copy(
                bookingRef = leg.bookingRef ?: sharedPnr,
                passengerName = leg.passengerName ?: passenger
            )
        }

        val summary = buildString {
            when {
                finalLegs.isEmpty() -> append("No flight details detected.")
                finalLegs.size == 1 -> append(finalLegs.first().toParsedTicketResult().rawSummary)
                else -> {
                    append("Detected ${finalLegs.size} flights")
                    val routeChain = finalLegs.mapNotNull { l ->
                        if (l.hasRoute) "${l.originIata}→${l.destinationIata}" else l.flightNumber
                    }.joinToString(", ")
                    if (routeChain.isNotBlank()) append(" ($routeChain)")
                    if (validBarcodes > 0) append(" • Barcode + OCR")
                }
            }
        }

        return MultiFlightTicketResult(
            legs = finalLegs,
            sharedBookingRef = sharedPnr,
            passengerName = passenger,
            totalPagesScanned = maxOf(1, ocrPages.size),
            barcodeCount = validBarcodes,
            rawSummary = summary
        )
    }

    /**
     * Merges repeated mentions of the same leg across pages (barcode wins on identity while OCR
     * enriches times/terminals/gates/cabin) and sorts chronologically.
     */
    fun deduplicateAndSort(legs: List<ParsedFlightLeg>): List<ParsedFlightLeg> {
        if (legs.size <= 1) return legs

        val merged = mutableListOf<ParsedFlightLeg>()
        for (incoming in legs) {
            val matchIndex = merged.indexOfFirst { existing -> isSameLeg(existing, incoming) }
            if (matchIndex >= 0) {
                merged[matchIndex] = mergeLeg(merged[matchIndex], incoming)
            } else {
                merged.add(incoming)
            }
        }

        // Drop weak flight-only mentions that have no route if another leg with the exact same
        // flight number + date already has a valid route
        val cleaned = merged.filter { leg ->
            if (leg.hasRoute) return@filter true
            if (leg.flightNumber == null) return@filter false
            merged.none { other ->
                other !== leg && other.hasRoute &&
                    other.flightNumber.equals(leg.flightNumber, ignoreCase = true) &&
                    (leg.flightDate == null || other.flightDate == leg.flightDate)
            }
        }

        return cleaned.sortedWith(
            compareBy<ParsedFlightLeg>(
                { it.flightDate ?: LocalDate.MAX },
                { it.departureTime ?: LocalTime.MAX },
                { it.originIata ?: "ZZZ" },
                { it.flightNumber ?: "ZZZ" }
            )
        )
    }

    /** Maps an IATA BCBP single-letter compartment code to a human-readable cabin class label. */
    fun cabinLabelForCode(code: Char): String? = when (code.uppercaseChar()) {
        'F', 'A' -> "First"
        'J', 'C', 'D', 'I', 'Z', 'R' -> "Business"
        'W', 'E', 'P' -> "Premium Economy"
        'Y', 'B', 'H', 'K', 'L', 'M', 'N', 'O', 'Q', 'S', 'T', 'U', 'V', 'X', 'G' -> "Economy"
        else -> null
    }

    // ---------------------------------------------------------------- internals

    private fun parseSegment(
        flightNumber: String?,
        lines: List<String>,
        sectionHint: String?,
        sharedPnr: String?,
        sharedPassenger: String?,
        today: LocalDate
    ): ParsedFlightLeg? {
        val blockText = lines.joinToString("\n").uppercase(Locale.ENGLISH)

        var origin: String? = null
        var dest: String? = null
        var depDate: LocalDate? = null
        var arrDate: LocalDate? = null
        var depTime: LocalTime? = null
        var arrTime: LocalTime? = null
        var overnightOffset = 0
        var depTerminal: String? = null
        var arrTerminal: String? = null
        var gate: String? = null
        var seat: String? = null
        var cabin: String? = null
        var boardingTime: String? = null
        var pnr: String? = null

        var lastSectionRole: String? = null // "DEP" or "ARR"

        // 1. Check explicit route pairs first
        extractRoutePair(blockText)?.let { (o, d) ->
            origin = o
            dest = d
        }

        // 2. Walk segment lines for role-labeled fields
        for (rawLine in lines) {
            val line = rawLine.uppercase(Locale.ENGLISH)
            val isDepLine = LABELED_DEP_LINE.containsMatchIn(line)
            val isArrLine = LABELED_ARR_LINE.containsMatchIn(line)
            if (isDepLine && !isArrLine) lastSectionRole = "DEP"
            else if (isArrLine && !isDepLine) lastSectionRole = "ARR"

            // Detect inline overnight markers (+1 / +2)
            detectOvernightOffset(line)?.let { offset ->
                if (offset > overnightOffset) overnightOffset = offset
            }

            // Route pair on this line
            if (origin == null || dest == null) {
                extractRoutePair(line)?.let { (o, d) ->
                    origin = o
                    dest = d
                }
            }

            // Role-specific airport code
            if (origin == null && isDepLine) {
                origin = extractSingleAirport(line)
            }
            if (dest == null && isArrLine) {
                dest = extractSingleAirport(line, exclude = origin)
            }

            // Dates
            val lineDates = extractAllDates(line, today)
            if (lineDates.isNotEmpty()) {
                when {
                    isDepLine && depDate == null -> depDate = lineDates.first()
                    isArrLine && arrDate == null -> arrDate = lineDates.first()
                    lastSectionRole == "DEP" && depDate == null -> depDate = lineDates.first()
                    lastSectionRole == "ARR" && arrDate == null -> arrDate = lineDates.first()
                    depDate == null -> depDate = lineDates.first()
                    arrDate == null && lineDates.size > 1 -> arrDate = lineDates[1]
                    arrDate == null && lineDates.first() != depDate -> arrDate = lineDates.first()
                }
            }

            // Times (ignore boarding time when picking dep/arr times)
            val isBoardingLine = line.contains("BOARDING") || line.contains("BRD TIME")
            if (isBoardingLine) {
                boardingTime = boardingTime ?: TicketTextExtractor.extractBoardingTime(line)
            } else {
                val lineTimes = extractAllTimes(line)
                if (lineTimes.isNotEmpty()) {
                    for ((t, off) in lineTimes) {
                        if (off > overnightOffset) overnightOffset = off
                        when {
                            isDepLine && !isArrLine && depTime == null -> depTime = t
                            isArrLine && !isDepLine && arrTime == null -> arrTime = t
                            lastSectionRole == "DEP" && depTime == null -> depTime = t
                            lastSectionRole == "ARR" && arrTime == null -> arrTime = t
                            depTime == null -> depTime = t
                            arrTime == null -> arrTime = t
                        }
                    }
                }
            }

            // Terminal
            extractTerminal(line)?.let { term ->
                when {
                    isArrLine && !isDepLine -> if (arrTerminal == null) arrTerminal = term
                    lastSectionRole == "ARR" && arrTerminal == null -> arrTerminal = term
                    depTerminal == null -> depTerminal = term
                    arrTerminal == null -> arrTerminal = term
                }
            }

            // Gate / Seat / Cabin / PNR
            if (gate == null) gate = GATE_REGEX.find(line)?.groupValues?.getOrNull(1)
            if (seat == null) seat = SEAT_REGEX.find(line)?.groupValues?.getOrNull(1)
            if (cabin == null) cabin = normalizeCabinLabel(CABIN_REGEX.find(line)?.groupValues?.getOrNull(1))
            if (pnr == null) pnr = PNR_REGEX.find(line)?.groupValues?.getOrNull(1)
        }

        // 3. Fallback airport discovery (IATA tokens or city names)
        if (origin == null || dest == null) {
            val allCodes = extractAllCandidateAirports(blockText)
            if (origin == null && allCodes.isNotEmpty()) origin = allCodes[0]
            if (dest == null) dest = allCodes.firstOrNull { it != origin }
        }

        // Need at least a flight number or a complete route to emit a leg
        if (flightNumber == null && (origin == null || dest == null)) return null

        // Derive arrival date from explicit overnight offset when missing
        if (arrDate == null && depDate != null && overnightOffset > 0) {
            arrDate = depDate.plusDays(overnightOffset.toLong())
        } else if (arrDate != null && depDate != null && overnightOffset == 0) {
            val delta = ChronoUnit.DAYS.between(depDate, arrDate).toInt()
            if (delta in 1..2) overnightOffset = delta
        }

        return ParsedFlightLeg(
            flightNumber = flightNumber,
            originIata = origin,
            destinationIata = dest,
            flightDate = depDate,
            departureTime = depTime,
            arrivalDate = arrDate,
            arrivalTime = arrTime,
            overnightDayOffset = overnightOffset,
            terminal = depTerminal?.let(::formatTerminalShort)?.takeIf { it != "—" },
            arrivalTerminal = arrTerminal?.let(::formatTerminalShort)?.takeIf { it != "—" },
            gate = gate,
            seat = seat,
            cabinClass = cabin,
            boardingTime = boardingTime,
            bookingRef = pnr ?: sharedPnr,
            passengerName = sharedPassenger,
            parsedFromBarcode = false,
            sectionHint = sectionHint,
            isSelected = true
        )
    }

    private fun isSameLeg(a: ParsedFlightLeg, b: ParsedFlightLeg): Boolean {
        val fnA = a.flightNumber?.replace(" ", "")?.uppercase(Locale.ROOT)
        val fnB = b.flightNumber?.replace(" ", "")?.uppercase(Locale.ROOT)

        // Same route + same date (or one missing date) with matching or compatible flight number
        val sameRoute = a.hasRoute && b.hasRoute &&
            a.originIata == b.originIata && a.destinationIata == b.destinationIata
        val sameDateOrMissing = a.flightDate == null || b.flightDate == null || a.flightDate == b.flightDate
        val sameFlight = !fnA.isNullOrBlank() && fnA == fnB

        if (sameFlight && sameRoute && sameDateOrMissing) return true
        if (sameFlight && a.flightDate != null && b.flightDate != null && a.flightDate == b.flightDate) return true
        if (sameFlight && (!a.hasRoute || !b.hasRoute) && sameDateOrMissing) return true
        if (sameRoute && a.flightDate != null && a.flightDate == b.flightDate && (fnA == null || fnB == null)) return true
        return false
    }

    private fun mergeLeg(a: ParsedFlightLeg, b: ParsedFlightLeg): ParsedFlightLeg {
        val primary = if (a.parsedFromBarcode && !b.parsedFromBarcode) a else if (b.parsedFromBarcode && !a.parsedFromBarcode) b else a
        val secondary = if (primary === a) b else a
        val mergedDate = primary.flightDate ?: secondary.flightDate
        val mergedOffset = maxOf(primary.overnightDayOffset, secondary.overnightDayOffset)
        val mergedArrDate = primary.arrivalDate ?: secondary.arrivalDate
            ?: if (mergedDate != null && mergedOffset > 0) mergedDate.plusDays(mergedOffset.toLong()) else null

        return ParsedFlightLeg(
            flightNumber = primary.flightNumber ?: secondary.flightNumber,
            originIata = primary.originIata ?: secondary.originIata,
            destinationIata = primary.destinationIata ?: secondary.destinationIata,
            flightDate = mergedDate,
            departureTime = primary.departureTime ?: secondary.departureTime,
            arrivalDate = mergedArrDate,
            arrivalTime = primary.arrivalTime ?: secondary.arrivalTime,
            overnightDayOffset = mergedOffset,
            terminal = primary.terminal ?: secondary.terminal,
            arrivalTerminal = primary.arrivalTerminal ?: secondary.arrivalTerminal,
            gate = primary.gate ?: secondary.gate,
            seat = primary.seat ?: secondary.seat,
            cabinClass = primary.cabinClass ?: secondary.cabinClass,
            boardingTime = primary.boardingTime ?: secondary.boardingTime,
            bookingRef = primary.bookingRef ?: secondary.bookingRef,
            passengerName = primary.passengerName ?: secondary.passengerName,
            parsedFromBarcode = primary.parsedFromBarcode || secondary.parsedFromBarcode,
            sectionHint = primary.sectionHint ?: secondary.sectionHint,
            isSelected = primary.isSelected && secondary.isSelected
        )
    }

    private fun extractLineFlightNumber(upper: String): String? {
        LABELED_FLIGHT_REGEX.find(upper)?.let { m ->
            val code = m.groupValues[1]
            val digits = m.groupValues[2].trimStart('0').ifEmpty { "0" }
            if (digits != "0" && "$code$digits" !in TicketTextExtractor.aircraftFalsePositives && code.any { it.isLetter() }) {
                return "$code $digits"
            }
        }
        for (m in FLIGHT_TOKEN_REGEX.findAll(upper)) {
            val code = m.groupValues[1]
            val rawDigits = m.groupValues[2]
            val digits = rawDigits.trimStart('0').ifEmpty { "0" }
            if (digits == "0" || code in IGNORED_FLIGHT_PREFIXES) continue
            if ("$code$rawDigits" in TicketTextExtractor.aircraftFalsePositives) continue
            if (code in TicketTextExtractor.knownAirlinePrefixes || AirlineDirectory.airlineNameFor(code) != null) {
                return "$code $digits"
            }
        }
        return null
    }

    private fun extractRoutePair(upper: String): Pair<String, String>? {
        for (m in ROUTE_PAIR_REGEX.findAll(upper)) {
            val a = m.groupValues[1]
            val b = m.groupValues[2]
            if (a != b && isValidAirportCode(a) && isValidAirportCode(b)) {
                return a to b
            }
        }
        return null
    }

    private fun extractSingleAirport(upper: String, exclude: String? = null): String? {
        // Prefer parenthesized IATA code like "Bengaluru (BLR)"
        Regex("""\(([A-Z]{3})\)""").findAll(upper).forEach { m ->
            val code = m.groupValues[1]
            if (code != exclude && isValidAirportCode(code)) return code
        }
        // Fallback: right-to-left token so "Dubai DXB" resolves DXB
        return Regex("""\b([A-Z]{3})\b""").findAll(upper).toList().asReversed()
            .map { it.groupValues[1] }
            .firstOrNull { it != exclude && isValidAirportCode(it) }
    }

    private fun extractAllCandidateAirports(upper: String): List<String> =
        Regex("""\b([A-Z]{3})\b""").findAll(upper)
            .map { it.groupValues[1] }
            .filter { isValidAirportCode(it) }
            .distinct()
            .toList()

    private fun isValidAirportCode(code: String): Boolean {
        if (code.length != 3 || code in TicketTextExtractor.iataStopwords) return false
        return if (AirportDirectory.isLoaded) {
            AirportDirectory.isKnownIata(code)
        } else {
            // Allow standard 3-letter codes in pure JVM tests if AirportDirectory isn't populated
            code.all { it in 'A'..'Z' }
        }
    }

    private fun extractAllDates(upper: String, today: LocalDate): List<LocalDate> {
        val found = mutableListOf<Pair<Int, LocalDate>>()
        DATE_DMY_REGEX.findAll(upper).forEach { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return@forEach
            val month = TicketTextExtractor.monthMap[m.groupValues[2]] ?: return@forEach
            val year = m.groupValues[3].toIntOrNull() ?: nearestYear(month, day, today) ?: return@forEach
            runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let { found.add(m.range.first to it) }
        }
        DATE_MDY_REGEX.findAll(upper).forEach { m ->
            val month = TicketTextExtractor.monthMap[m.groupValues[1]] ?: return@forEach
            val day = m.groupValues[2].toIntOrNull() ?: return@forEach
            val year = m.groupValues[3].toIntOrNull() ?: nearestYear(month, day, today) ?: return@forEach
            runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let { found.add(m.range.first to it) }
        }
        DATE_ISO_REGEX.findAll(upper).forEach { m ->
            runCatching {
                LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            }.getOrNull()?.let { found.add(m.range.first to it) }
        }
        DATE_SLASH_REGEX.findAll(upper).forEach { m ->
            runCatching {
                LocalDate.of(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt())
            }.getOrNull()?.let { found.add(m.range.first to it) }
        }
        return found.sortedBy { it.first }.map { it.second }.distinct()
    }

    private fun extractAllTimes(upper: String): List<Pair<LocalTime, Int>> {
        val found = mutableListOf<Triple<Int, LocalTime, Int>>()
        TIME_12_REGEX.findAll(upper).forEach { m ->
            val h12 = m.groupValues[1].toIntOrNull() ?: return@forEach
            val min = m.groupValues[2].toIntOrNull() ?: return@forEach
            val amPm = m.groupValues[3]
            val offset = parsePlusOffset(m.groupValues[4])
            val h24 = when {
                amPm == "AM" && h12 == 12 -> 0
                amPm == "PM" && h12 != 12 -> h12 + 12
                else -> h12
            }
            if (min in 0..59) found.add(Triple(m.range.first, LocalTime.of(h24, min), offset))
        }
        TIME_24_REGEX.findAll(upper).forEach { m ->
            val h = m.groupValues[1].toIntOrNull() ?: return@forEach
            val min = m.groupValues[2].toIntOrNull() ?: return@forEach
            val offset = parsePlusOffset(m.groupValues[3])
            if (h in 0..23 && min in 0..59 && found.none { abs(it.first - m.range.first) <= 1 }) {
                found.add(Triple(m.range.first, LocalTime.of(h, min), offset))
            }
        }
        return found.sortedBy { it.first }.map { it.second to it.third }
    }

    private fun parsePlusOffset(raw: String): Int = when {
        raw.contains("2") -> 2
        raw.contains("1") -> 1
        else -> 0
    }

    private fun detectOvernightOffset(upper: String): Int? {
        val m = OVERNIGHT_MARKER_REGEX.find(upper) ?: return null
        return when {
            m.groupValues[1].isNotEmpty() -> m.groupValues[1].toIntOrNull()
            m.groupValues[2].isNotEmpty() -> m.groupValues[2].toIntOrNull()
            m.groupValues[4].isNotEmpty() -> m.groupValues[4].toIntOrNull()
            else -> 1
        }
    }

    private fun extractTerminal(upper: String): String? {
        val m = TERMINAL_REGEX.find(upper) ?: return null
        return m.groupValues[1].ifBlank { m.groupValues[2] }.takeIf { it.isNotBlank() }
    }

    private fun extractSharedPnr(upper: String): String? =
        PNR_REGEX.find(upper)?.groupValues?.getOrNull(1)

    private fun extractPassengerName(upper: String): String? {
        val raw = PASSENGER_REGEX.find(upper)?.groupValues?.getOrNull(1) ?: return null
        return formatPassengerName(raw)
    }

    private fun formatPassengerName(raw: String): String? {
        val clean = raw
            .replace("/", " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() && it.all(Char::isLetter) }
            .joinToString(" ") { part ->
                part.lowercase(Locale.ENGLISH).replaceFirstChar { it.uppercase(Locale.ENGLISH) }
            }
        return clean.takeIf { it.length >= 2 }
    }

    private fun normalizeCabinLabel(raw: String?): String? = when {
        raw == null -> null
        raw.contains("PREMIUM") -> "Premium Economy"
        raw.contains("BUSINESS") -> "Business"
        raw.contains("FIRST") -> "First"
        raw.contains("ECONOMY") -> "Economy"
        else -> null
    }

    private fun nearestYear(month: Month, day: Int, today: LocalDate): Int? {
        val candidates = listOf(today.year - 1, today.year, today.year + 1).mapNotNull { y ->
            runCatching { LocalDate.of(y, month, day) }.getOrNull()
        }
        return candidates.minByOrNull { abs(ChronoUnit.DAYS.between(today, it)) }?.year
    }

    private fun safeSlice(text: String, start: Int, end: Int): String =
        if (start >= text.length) "" else text.substring(start, end.coerceAtMost(text.length))
}
