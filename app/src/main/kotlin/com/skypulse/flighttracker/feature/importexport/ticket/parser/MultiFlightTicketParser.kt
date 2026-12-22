package com.skypulse.flighttracker.feature.importexport.ticket.parser

import com.skypulse.flighttracker.core.model.flight.ParsedTicketResult
import com.skypulse.flighttracker.core.model.flight.formatTerminalShort
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.Flight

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
    val aircraftType: String? = null,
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
 * Pure-Kotlin deterministic 5-stage multi-airline ticket parser supporting:
 * 1) Multi-leg IATA Resolution 792 BCBP barcodes (`M1`–`M9`), iterating every repeated leg block.
 * 2) Stage 2 boilerplate/noise filtering (Fare calculation, Taxes, Hazardous goods, Skywards/loyalty IDs).
 * 3) Stage 3 universal date parsing + document-level PNR & section date inheritance.
 * 4) Stage 4 priority-cascade leg segmentation:
 *    - Priority 1: Explicit `Leg X of Y` / `Flight X of Y` / `Segment X of Y` headers.
 *    - Priority 2: Route-pair boundaries (`City (IATA) to City (IATA)`, `City IATA | City IATA`, `IATA → IATA`).
 *    - Priority 3: Flight-number / stacked-card state machine (handles flight-first AND route-first layouts).
 * 5) Stage 5 label-aware field binding, Check-in decoy-time filtering, IATA deduplication, aircraft &
 *    terminal extraction, cross-page deduplication, and chronological sorting.
 */
object MultiFlightTicketParser {

    private const val BCBP_HEADER_LEN = 23
    private const val BCBP_LEG_MANDATORY_LEN = 37

    private val LEG_HEADER_REGEX = Regex("""\b(?:LEG|FLIGHT|SEGMENT)\s+(\d+)\s+OF\s+(\d+)\b""")
    private val ROUTE_PAIR_ARROW_REGEX = Regex("""\b([A-Z]{3})\s*(?:->|→|—|–|-|\bTO\b)\s*([A-Z]{3})\b""")
    private val PAREN_ROUTE_PAIR_REGEX = Regex("""\(([A-Z]{3})\)\s*(?:->|→|—|–|-|\bTO\b)\s*[^(\n]{0,40}\(([A-Z]{3})\)""")
    private val BCBP_LEG_FALLBACK_REGEX = Regex("""[A-Z0-9 ]{7}[A-Z]{6}[A-Z0-9 ]{3}\s*\d{1,4}\s*\d{3}""")

    private val TIME_24_REGEX = Regex("""(?<!\d)([01]?\d|2[0-3])[:.](\d{2})(?:\s*(\+[12]|\(\+[12]\))|\b)(?!\s*(?:AM|PM))""")
    private val TIME_12_REGEX = Regex("""(?<!\d)(1[0-2]|0?[1-9])[:.](\d{2})\s*(AM|PM)(?:\s*(\+[12]|\(\+[12]\))|\b)""")
    private val OVERNIGHT_MARKER_REGEX = Regex("""(?:\(\s*\+([12])\s*\)|\+([12])\s*(?:DAY|D\b)|\b(\d{1,2}[:.]\d{2})\s*(?:AM|PM)?\s*\+([12])(?![0-9])|\bNEXT\s+DAY\b)""")

    private val SEAT_REGEX = Regex("""(?:SEAT(?:\s+NO\.?)?)\s*[:\-]?\s*(\d{1,2}[A-K])\b""")
    private val GATE_REGEX = Regex("""(?:GATE)\s*[:\-]?\s*([A-Z]?\d{1,3}[A-Z]?)\b""")
    private val TERMINAL_REGEX = Regex("""(?:TERMINAL|TERM\.?)\s*[:\-]?\s*([A-Z]?\d{1,2}[A-Z]?)\b|\b(T[1-9][A-Z]?)\b""")
    private val PNR_REGEX = Regex("""(?:YOUR\s+)?(?:PNR|BOOKING\s*REF(?:ERENCE)?|RECORD\s*LOCATOR|CONFIRMATION(?:\s*(?:CODE|NUMBER|#))?)\s*[:\-#|]?\s*\n?\s*([A-Z0-9]{5,7})\b""")
    private val PASSENGER_REGEX = Regex("""(?:PASSENGER(?:\s+NAME)?|TRAVELLER|TRAVELER)\s*[:\-]\s*([A-Z][A-Z /]{2,35})""")
    private val CABIN_REGEX = Regex("""\b(PREMIUM\s+ECONOMY|FIRST\s+CLASS|BUSINESS(?:\s+CLASS)?|ECONOMY(?:\s+CLASS)?|FIRST)\b""")
    private val AIRCRAFT_MANUFACTURER_REGEX = Regex(
        """\b((?:BOEING|AIRBUS|EMBRAER|BOMBARDIER|ATR|DE\s+HAVILLAND)\s+[A-Z0-9][A-Z0-9\-]{1,12})\b""",
        RegexOption.IGNORE_CASE
    )
    private val AIRCRAFT_LABELED_REGEX = Regex(
        """(?:AIRCRAFT(?:\s+TYPE)?|EQUIPMENT)\s*[:\-]\s*([A-Za-z0-9][A-Za-z0-9 \-]{2,28})""",
        RegexOption.IGNORE_CASE
    )
    private val SECTION_REGEX = Regex("""\b(OUTBOUND|DEPARTING\s+FLIGHT|RETURN(?:ING)?|INBOUND|ONWARD)\b""")
    private val LAYOVER_REGEX = Regex("""\b(?:LAYOVER|CONNECTION|STOPOVER|TRANSFER\s+TIME|WAIT\s+TIME)\b""")
    private val DURATION_ONLY_LINE_REGEX = Regex("""\b(?:DURATION|FLIGHT\s+TIME|TOTAL\s+TIME|LAYOVER)\b""")

    private val CHECKIN_LABEL_REGEX = Regex("""\b(?:CHECK[\s\-]?IN(?:\s+AT)?|BAG(?:GAGE)?\s+DROP|DROP[\s\-]?OFF)\b""")
    private val LABELED_DEP_LINE = Regex("""\b(?:DEP(?:ART(?:URE|S|ING)?)?|FROM|ORIGIN)\b""")
    private val LABELED_ARR_LINE = Regex("""\b(?:ARR(?:IV(?:AL|ES|E|ING))?|DEST(?:INATION)?)\b""")
    private val NEUTRAL_STATUS_LINE = Regex("""^(?:STATUS\s*[:\-]?\s*)?(?:CONFIRMED|OK|TICKETED|OPERATED\s+BY\b|MEAL\b|BAGGAGE\b|CLASS\b|ECONOMY\b|BUSINESS\b|FIRST\b)""")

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
                val searchFrom = (offset + 30).coerceAtMost(text.length)
                val nextMatch = BCBP_LEG_FALLBACK_REGEX.find(text, searchFrom) ?: break
                offset = nextMatch.range.first
            }
        }

        return legs
    }

    /**
     * Parses ALL flight legs from raw (or spatially reconstructed) OCR text across one or more
     * e-ticket PDF pages or email screenshots using Stages 2–5.
     */
    fun parseOcrAllLegs(rawText: String, today: LocalDate = LocalDate.now()): List<ParsedFlightLeg> {
        if (rawText.isBlank()) return emptyList()

        // Extract document-level PNR & passenger from full raw text before Stage 2 stripping
        val upperFull = rawText.uppercase(Locale.ENGLISH)
        val sharedPnr = extractSharedPnr(upperFull)
        val sharedPassenger = extractPassengerName(upperFull)

        // Stage 2: Boilerplate & non-itinerary metadata filtering
        val rawLines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val filteredLines = TicketTextExtractor.stripBoilerplateLines(rawLines)
            .map { TicketTextExtractor.deduplicateRepeatedTokens(it) }
        if (filteredLines.isEmpty()) return emptyList()

        // Stage 4: Priority-cascade leg segmentation with Stage 3 section date inheritance
        val segments = segmentLines(filteredLines, today)

        val parsedLegs = mutableListOf<ParsedFlightLeg>()
        for (seg in segments) {
            parseSegment(
                headerFlight = seg.headerFlight,
                lines = seg.lines,
                sectionHint = seg.sectionHint,
                inheritedDate = seg.inheritedDate,
                sharedPnr = sharedPnr,
                sharedPassenger = sharedPassenger,
                today = today
            )?.let { parsedLegs.add(it) }
        }

        // Single-leg OCR fallback if no structured segments matched
        if (parsedLegs.isEmpty()) {
            val single = TicketTextExtractor.extractFromOcrText(filteredLines.joinToString("\n"), today)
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
                passengerName = leg.passengerName ?: passenger,
                isSelected = leg.hasRoute && leg.flightDate != null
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
     * enriches times/terminals/gates/aircraft/cabin) and sorts chronologically.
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

    // ---------------------------------------------------------------- Stage 4: Priority-Cascade Segmentation

    private data class RawSegment(
        var headerFlight: String?,
        val sectionHint: String?,
        val inheritedDate: LocalDate?,
        val lines: MutableList<String>
    )

    private fun segmentLines(lines: List<String>, today: LocalDate): List<RawSegment> {
        // Priority 1: Explicit `Leg X of Y` / `Flight X of Y` / `Segment X of Y` markers
        val hasExplicitLegHeaders = lines.any { LEG_HEADER_REGEX.containsMatchIn(it.uppercase(Locale.ENGLISH)) }
        if (hasExplicitLegHeaders) {
            return segmentByExplicitLegHeaders(lines, today)
        }

        // Priority 2: Route-pair boundaries (`City (IATA) to City (IATA)`, `London LHR | Montreal YUL`, `IATA → IATA`)
        val routePairCount = lines.count { extractRoutePair(it.uppercase(Locale.ENGLISH)) != null }
        if (routePairCount >= 1) {
            return segmentByRoutePairs(lines, today)
        }

        // Priority 3: Flight-number / stacked-card fallback (handles flight-first AND route-first layouts)
        return segmentByStackedCardsOrFlights(lines, today)
    }

    private fun segmentByExplicitLegHeaders(lines: List<String>, today: LocalDate): List<RawSegment> {
        val segments = mutableListOf<RawSegment>()
        var currentSection: String? = null
        var activeSectionDate: LocalDate? = null
        var current: RawSegment? = null

        for (line in lines) {
            val upper = line.uppercase(Locale.ENGLISH)
            val sectionUpdate = updateSectionAndDate(upper, currentSection, activeSectionDate, today, current == null)
            currentSection = sectionUpdate.first
            activeSectionDate = sectionUpdate.second

            if (LEG_HEADER_REGEX.containsMatchIn(upper)) {
                val seg = RawSegment(
                    headerFlight = extractLineFlightNumber(upper),
                    sectionHint = currentSection,
                    inheritedDate = activeSectionDate,
                    lines = mutableListOf(line)
                )
                segments.add(seg)
                current = seg
            } else if (current != null) {
                current.lines.add(line)
            }
        }
        return segments
    }

    private fun segmentByRoutePairs(lines: List<String>, today: LocalDate): List<RawSegment> {
        val segments = mutableListOf<RawSegment>()
        var currentSection: String? = null
        var activeSectionDate: LocalDate? = null
        var current: RawSegment? = null
        var pendingFlightLine: String? = null
        var pendingFlightNumber: String? = null

        for (line in lines) {
            val upper = line.uppercase(Locale.ENGLISH)

            // Detect section + date header lines (e.g. "Return • Fri 04 Jun, 2027", "Fw: Air Canada - 04 Jun 2027")
            if (isSectionDateHeaderLine(upper, today)) {
                val sectionUpdate = updateSectionAndDate(upper, currentSection, activeSectionDate, today, allowDateUpdate = true)
                currentSection = sectionUpdate.first
                activeSectionDate = sectionUpdate.second
                pendingFlightLine = null
                pendingFlightNumber = null
                continue
            }

            if (LAYOVER_REGEX.containsMatchIn(upper) && extractRoutePair(upper) == null) {
                // Layover line separates legs; never pollute current leg with layover duration
                pendingFlightLine = null
                pendingFlightNumber = null
                continue
            }

            val routePair = extractRoutePair(upper)
            val lineFlight = extractLineFlightNumber(upper)

            if (routePair != null) {
                val segLines = mutableListOf<String>()
                var headerFn = lineFlight
                if (pendingFlightLine != null) {
                    segLines.add(pendingFlightLine)
                    if (headerFn == null) headerFn = pendingFlightNumber
                    pendingFlightLine = null
                    pendingFlightNumber = null
                }
                segLines.add(line)
                val seg = RawSegment(
                    headerFlight = headerFn,
                    sectionHint = currentSection,
                    inheritedDate = activeSectionDate,
                    lines = segLines
                )
                segments.add(seg)
                current = seg
                continue
            }

            // If we already have a current leg that already owns a DIFFERENT flight number,
            // a new flight number line belongs to the NEXT upcoming route-pair leg!
            if (lineFlight != null) {
                if (current == null) {
                    pendingFlightLine = line
                    pendingFlightNumber = lineFlight
                    continue
                }
                if (current.headerFlight == null) {
                    current.headerFlight = lineFlight
                    current.lines.add(line)
                    continue
                }
                if (current.headerFlight != lineFlight) {
                    // Stash for the next route-pair leg (or start a standalone leg if none follows)
                    pendingFlightLine = line
                    pendingFlightNumber = lineFlight
                    continue
                }
            }

            if (current != null) {
                current.lines.add(line)
            } else {
                // Update section/date from document preamble
                val sectionUpdate = updateSectionAndDate(upper, currentSection, activeSectionDate, today, allowDateUpdate = true)
                currentSection = sectionUpdate.first
                activeSectionDate = sectionUpdate.second
            }
        }

        // If a trailing flight line never found a route pair, keep it only if it's distinct
        if (pendingFlightLine != null && pendingFlightNumber != null) {
            if (segments.none { it.headerFlight == pendingFlightNumber }) {
                segments.add(
                    RawSegment(
                        headerFlight = pendingFlightNumber,
                        sectionHint = currentSection,
                        inheritedDate = activeSectionDate,
                        lines = mutableListOf(pendingFlightLine)
                    )
                )
            }
        }

        return segments
    }

    /**
     * Priority 3 fallback for stacked / column-flattened screenshots & boarding passes where
     * origin and destination sit on separate lines (e.g., `London LHR\n14:30\nMontreal YUL\n16:55\nAC 865`)
     * OR compact flight-header-first blocks (`EK 569\n...\nEK 406\n...`).
     */
    private fun segmentByStackedCardsOrFlights(lines: List<String>, today: LocalDate): List<RawSegment> {
        val segments = mutableListOf<RawSegment>()
        var currentSection: String? = null
        var activeSectionDate: LocalDate? = null

        var current: RawSegment? = null
        val currentAirports = mutableListOf<String>()

        fun startNewSegment(flight: String?, firstLine: String) {
            currentAirports.clear()
            val seg = RawSegment(
                headerFlight = flight,
                sectionHint = currentSection,
                inheritedDate = activeSectionDate,
                lines = mutableListOf(firstLine)
            )
            segments.add(seg)
            current = seg
        }

        for (line in lines) {
            val upper = line.uppercase(Locale.ENGLISH)

            if (isSectionDateHeaderLine(upper, today)) {
                val sectionUpdate = updateSectionAndDate(upper, currentSection, activeSectionDate, today, allowDateUpdate = true)
                currentSection = sectionUpdate.first
                activeSectionDate = sectionUpdate.second
                continue
            }

            if (LAYOVER_REGEX.containsMatchIn(upper)) {
                // Explicit layover separates consecutive legs cleanly
                current = null
                currentAirports.clear()
                continue
            }

            val lineFlight = extractLineFlightNumber(upper)
            val lineAirports = extractAllCandidateAirports(upper)

            if (lineFlight != null) {
                val cur = current
                when {
                    cur == null -> {
                        startNewSegment(lineFlight, line)
                        currentAirports.addAll(lineAirports)
                    }
                    cur.headerFlight == null -> {
                        // Flight number appearing BELOW route/times (e.g. Air Canada flattened card)
                        cur.headerFlight = lineFlight
                        cur.lines.add(line)
                        currentAirports.addAll(lineAirports)
                    }
                    cur.headerFlight == lineFlight -> {
                        cur.lines.add(line)
                        currentAirports.addAll(lineAirports)
                    }
                    else -> {
                        startNewSegment(lineFlight, line)
                        currentAirports.addAll(lineAirports)
                    }
                }
                continue
            }

            // If current leg ALREADY has both a complete route (>=2 distinct airports) AND a flight number,
            // a new airport line starts the next leg!
            if (current != null &&
                current.headerFlight != null &&
                currentAirports.distinct().size >= 2 &&
                lineAirports.isNotEmpty()
            ) {
                startNewSegment(null, line)
                currentAirports.addAll(lineAirports)
                continue
            }

            if (current == null) {
                if (lineAirports.isNotEmpty()) {
                    startNewSegment(null, line)
                    currentAirports.addAll(lineAirports)
                } else {
                    val sectionUpdate = updateSectionAndDate(upper, currentSection, activeSectionDate, today, allowDateUpdate = true)
                    currentSection = sectionUpdate.first
                    activeSectionDate = sectionUpdate.second
                }
            } else {
                current.lines.add(line)
                currentAirports.addAll(lineAirports)
            }
        }

        return segments
    }

    private fun isSectionDateHeaderLine(upper: String, today: LocalDate): Boolean {
        if (extractRoutePair(upper) != null) return false
        if (extractLineFlightNumber(upper) != null) return false
        if (LABELED_DEP_LINE.containsMatchIn(upper) && extractAllTimes(upper).isNotEmpty()) return false
        if (LABELED_ARR_LINE.containsMatchIn(upper) && extractAllTimes(upper).isNotEmpty()) return false
        if (CHECKIN_LABEL_REGEX.containsMatchIn(upper)) return false
        val dates = TicketTextExtractor.extractAllDates(upper, today)
        if (dates.isEmpty()) return false
        val hasSectionWord = SECTION_REGEX.containsMatchIn(upper) ||
            upper.startsWith("FW:") || upper.startsWith("FWD:") || upper.startsWith("RE:") ||
            upper.contains("•") ||
            Regex("""\b(?:MON|TUE|WED|THU|FRI|SAT|SUN)\b""").containsMatchIn(upper)
        return hasSectionWord && extractAllTimes(upper).isEmpty()
    }

    private fun updateSectionAndDate(
        upper: String,
        currentSection: String?,
        activeSectionDate: LocalDate?,
        today: LocalDate,
        allowDateUpdate: Boolean
    ): Pair<String?, LocalDate?> {
        var nextSec = currentSection
        SECTION_REGEX.find(upper)?.let { m ->
            val rawSec = m.groupValues[1]
            nextSec = when {
                rawSec.startsWith("RETURN") || rawSec.startsWith("INBOUND") -> "Return"
                else -> "Outbound"
            }
        }
        var nextDate = activeSectionDate
        if (allowDateUpdate && !CHECKIN_LABEL_REGEX.containsMatchIn(upper)) {
            val dates = TicketTextExtractor.extractAllDates(upper, today)
            if (dates.isNotEmpty() && extractAllTimes(upper).isEmpty()) {
                nextDate = dates.first()
            }
        }
        return nextSec to nextDate
    }

    // ---------------------------------------------------------------- Stage 5: Label-Aware Field Binding

    private fun parseSegment(
        headerFlight: String?,
        lines: List<String>,
        sectionHint: String?,
        inheritedDate: LocalDate?,
        sharedPnr: String?,
        sharedPassenger: String?,
        today: LocalDate
    ): ParsedFlightLeg? {
        val blockText = lines.joinToString("\n").uppercase(Locale.ENGLISH)

        var flightNumber = headerFlight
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
        var aircraft: String? = null
        var boardingTime: String? = null
        var pnr: String? = null

        var lastSectionRole: String? = null // "CHECKIN", "DEP", "ARR"

        // 1. Check explicit route pairs first
        for (rawLine in lines) {
            extractRoutePair(rawLine.uppercase(Locale.ENGLISH))?.let { (o, d) ->
                if (origin == null) origin = o
                if (dest == null) dest = d
            }
            if (origin != null && dest != null) break
        }

        // 2. Walk each line (and split spatial `|` cells for label-aware binding)
        for (rawLine in lines) {
            val trimmedLine = rawLine.trim()
            if (trimmedLine.isEmpty()) continue
            val upperLine = trimmedLine.uppercase(Locale.ENGLISH)

            // Flight number if not yet set
            if (flightNumber == null) {
                flightNumber = extractLineFlightNumber(upperLine)
            }

            // Aircraft extraction (case-preserving manufacturer name)
            if (aircraft == null) {
                aircraft = extractAircraftType(trimmedLine)
            }

            // Detect inline overnight markers (+1 / +2 / Next day)
            detectOvernightOffset(upperLine)?.let { offset ->
                if (offset > overnightOffset) overnightOffset = offset
            }

            // Skip layover/duration-only lines so they never bind as departure/arrival times
            if (LAYOVER_REGEX.containsMatchIn(upperLine) || DURATION_ONLY_LINE_REGEX.containsMatchIn(upperLine)) {
                continue
            }

            // Check if this line uses spatial `|` columns
            if (trimmedLine.contains("|")) {
                val cells = trimmedLine.split("|").map { it.trim() }.filter { it.isNotEmpty() }
                val hasExplicitLabeledCells = cells.any { c ->
                    val u = c.uppercase(Locale.ENGLISH)
                    CHECKIN_LABEL_REGEX.containsMatchIn(u) ||
                        LABELED_DEP_LINE.containsMatchIn(u) ||
                        LABELED_ARR_LINE.containsMatchIn(u)
                }

                if (hasExplicitLabeledCells) {
                    for (cell in cells) {
                        val u = cell.uppercase(Locale.ENGLISH)
                        // Discard Check-in / Bag drop cells completely!
                        if (CHECKIN_LABEL_REGEX.containsMatchIn(u)) continue

                        val isDepCell = LABELED_DEP_LINE.containsMatchIn(u)
                        val isArrCell = LABELED_ARR_LINE.containsMatchIn(u)

                        if (flightNumber == null) flightNumber = extractLineFlightNumber(u)
                        if (aircraft == null) aircraft = extractAircraftType(cell)
                        if (gate == null) gate = GATE_REGEX.find(u)?.groupValues?.getOrNull(1)
                        if (seat == null) seat = SEAT_REGEX.find(u)?.groupValues?.getOrNull(1)
                        if (cabin == null) cabin = normalizeCabinLabel(CABIN_REGEX.find(u)?.groupValues?.getOrNull(1))
                        if (pnr == null) pnr = PNR_REGEX.find(u)?.groupValues?.getOrNull(1)

                        extractTerminal(u)?.let { term ->
                            when {
                                isArrCell && !isDepCell -> if (arrTerminal == null) arrTerminal = term
                                isDepCell && !isArrCell -> if (depTerminal == null) depTerminal = term
                                depTerminal == null -> depTerminal = term
                                arrTerminal == null -> arrTerminal = term
                            }
                        }

                        if (isDepCell && !isArrCell) {
                            TicketTextExtractor.extractAllDates(u, today).firstOrNull()?.let { if (depDate == null) depDate = it }
                            extractAllTimes(u).firstOrNull()?.let { (t, off) ->
                                if (off > overnightOffset) overnightOffset = off
                                if (depTime == null) depTime = t
                            }
                            if (origin == null) origin = extractSingleAirport(u)
                        } else if (isArrCell && !isDepCell) {
                            TicketTextExtractor.extractAllDates(u, today).firstOrNull()?.let { if (arrDate == null) arrDate = it }
                            extractAllTimes(u).firstOrNull()?.let { (t, off) ->
                                if (off > overnightOffset) overnightOffset = off
                                if (arrTime == null) arrTime = t
                            }
                            if (dest == null) dest = extractSingleAirport(u, exclude = origin)
                        }
                    }
                    continue
                } else {
                    // Two-column unlabeled spatial row (e.g. `14:30  |  16:55`, `Terminal 2  |  Terminal 1`, `AC 865  |  Boeing 787-9`)
                    if (cells.size >= 2) {
                        val leftU = cells[0].uppercase(Locale.ENGLISH)
                        val rightU = cells[1].uppercase(Locale.ENGLISH)
                        val leftTimes = extractAllTimes(leftU)
                        val rightTimes = extractAllTimes(rightU)
                        if (leftTimes.isNotEmpty() && rightTimes.isNotEmpty()) {
                            if (depTime == null) depTime = leftTimes.first().first
                            if (arrTime == null) arrTime = rightTimes.first().first
                            overnightOffset = maxOf(overnightOffset, leftTimes.first().second, rightTimes.first().second)
                        }
                        val leftTerm = extractTerminal(leftU)
                        val rightTerm = extractTerminal(rightU)
                        if (leftTerm != null && rightTerm != null) {
                            if (depTerminal == null) depTerminal = leftTerm
                            if (arrTerminal == null) arrTerminal = rightTerm
                        } else if (leftTerm != null && depTerminal == null) {
                            depTerminal = leftTerm
                        } else if (rightTerm != null && arrTerminal == null) {
                            arrTerminal = rightTerm
                        }
                        // Also capture any metadata on either side
                        for (cell in cells) {
                            val u = cell.uppercase(Locale.ENGLISH)
                            if (flightNumber == null) flightNumber = extractLineFlightNumber(u)
                            if (aircraft == null) aircraft = extractAircraftType(cell)
                            if (gate == null) gate = GATE_REGEX.find(u)?.groupValues?.getOrNull(1)
                            if (seat == null) seat = SEAT_REGEX.find(u)?.groupValues?.getOrNull(1)
                            if (cabin == null) cabin = normalizeCabinLabel(CABIN_REGEX.find(u)?.groupValues?.getOrNull(1))
                            if (pnr == null) pnr = PNR_REGEX.find(u)?.groupValues?.getOrNull(1)
                        }
                        if (leftTimes.isNotEmpty() || leftTerm != null || rightTerm != null) continue
                    }
                }
            }

            // Non-tabular single line handling:
            // 2a. Check-in decoy-time filtering (discard check-in line AND mark role so next value line is discarded)
            if (CHECKIN_LABEL_REGEX.containsMatchIn(upperLine)) {
                val hasValueOnSameLine = extractAllTimes(upperLine).isNotEmpty() ||
                    TicketTextExtractor.extractAllDates(upperLine, today).isNotEmpty()
                lastSectionRole = if (hasValueOnSameLine) null else "CHECKIN"
                continue
            }

            // 2b. Role transitions
            val isDepLine = LABELED_DEP_LINE.containsMatchIn(upperLine)
            val isArrLine = LABELED_ARR_LINE.containsMatchIn(upperLine)
            if (isDepLine && !isArrLine) {
                lastSectionRole = "DEP"
            } else if (isArrLine && !isDepLine) {
                lastSectionRole = "ARR"
            } else if (lastSectionRole == "CHECKIN") {
                // This line is the value belonging to the preceding `Check-in` header -> discard!
                lastSectionRole = null
                continue
            }

            // Neutral interleaved line like "Status Confirmed" — keep existing role intact
            if (NEUTRAL_STATUS_LINE.containsMatchIn(upperLine) &&
                extractAllTimes(upperLine).isEmpty() &&
                TicketTextExtractor.extractAllDates(upperLine, today).isEmpty()
            ) {
                if (cabin == null) cabin = normalizeCabinLabel(CABIN_REGEX.find(upperLine)?.groupValues?.getOrNull(1))
                continue
            }

            // Role-specific airport code
            if (origin == null && isDepLine) {
                origin = extractSingleAirport(upperLine)
            }
            if (dest == null && isArrLine) {
                dest = extractSingleAirport(upperLine, exclude = origin)
            }

            // Dates
            val lineDates = TicketTextExtractor.extractAllDates(upperLine, today)
            if (lineDates.isNotEmpty()) {
                when {
                    isDepLine && !isArrLine && depDate == null -> depDate = lineDates.first()
                    isArrLine && !isDepLine && arrDate == null -> arrDate = lineDates.first()
                    lastSectionRole == "DEP" && depDate == null -> depDate = lineDates.first()
                    lastSectionRole == "ARR" && arrDate == null -> arrDate = lineDates.first()
                    depDate == null -> {
                        depDate = lineDates.first()
                        if (lineDates.size > 1 && arrDate == null) arrDate = lineDates[1]
                    }
                    arrDate == null && lineDates.size > 1 -> arrDate = lineDates[1]
                    arrDate == null && lineDates.first() != depDate -> arrDate = lineDates.first()
                }
            }

            // Times (keep boarding time separate from dep/arr times)
            val isBoardingLine = upperLine.contains("BOARDING") || upperLine.contains("BRD TIME")
            if (isBoardingLine) {
                boardingTime = boardingTime ?: TicketTextExtractor.extractBoardingTime(upperLine)
            } else {
                val lineTimes = extractAllTimes(upperLine)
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
            extractTerminal(upperLine)?.let { term ->
                when {
                    isArrLine && !isDepLine -> if (arrTerminal == null) arrTerminal = term
                    lastSectionRole == "ARR" && arrTerminal == null -> arrTerminal = term
                    depTerminal == null -> depTerminal = term
                    arrTerminal == null -> arrTerminal = term
                }
            }

            // Gate / Seat / Cabin / PNR
            if (gate == null) gate = GATE_REGEX.find(upperLine)?.groupValues?.getOrNull(1)
            if (seat == null) seat = SEAT_REGEX.find(upperLine)?.groupValues?.getOrNull(1)
            if (cabin == null) cabin = normalizeCabinLabel(CABIN_REGEX.find(upperLine)?.groupValues?.getOrNull(1))
            if (pnr == null) pnr = PNR_REGEX.find(upperLine)?.groupValues?.getOrNull(1)
        }

        // 3. Fallback airport discovery (ordered distinct candidate IATA codes)
        if (origin == null || dest == null) {
            val allCodes = extractAllCandidateAirports(blockText)
            if (origin == null && allCodes.isNotEmpty()) origin = allCodes[0]
            if (dest == null) dest = allCodes.firstOrNull { it != origin }
        }

        // Inherit section date if leg did not state an explicit departure date
        if (depDate == null && inheritedDate != null) {
            depDate = inheritedDate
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
            aircraftType = aircraft,
            boardingTime = boardingTime,
            bookingRef = pnr ?: sharedPnr,
            passengerName = sharedPassenger,
            parsedFromBarcode = false,
            sectionHint = sectionHint,
            isSelected = (origin != null && dest != null && depDate != null)
        )
    }

    private fun isSameLeg(a: ParsedFlightLeg, b: ParsedFlightLeg): Boolean {
        val fnA = a.flightNumber?.replace(" ", "")?.uppercase(Locale.ROOT)
        val fnB = b.flightNumber?.replace(" ", "")?.uppercase(Locale.ROOT)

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
            aircraftType = primary.aircraftType ?: secondary.aircraftType,
            boardingTime = primary.boardingTime ?: secondary.boardingTime,
            bookingRef = primary.bookingRef ?: secondary.bookingRef,
            passengerName = primary.passengerName ?: secondary.passengerName,
            parsedFromBarcode = primary.parsedFromBarcode || secondary.parsedFromBarcode,
            sectionHint = primary.sectionHint ?: secondary.sectionHint,
            isSelected = primary.isSelected || secondary.isSelected
        )
    }

    private fun extractLineFlightNumber(upper: String): String? {
        for (m in TicketTextExtractor.LABELED_FLIGHT_NUMBER_REGEX.findAll(upper)) {
            val code = m.groupValues[1]
            val rawDigits = m.groupValues[2]
            if (TicketTextExtractor.isValidAirlineFlight(code, rawDigits)) {
                val digits = rawDigits.trimStart('0').ifEmpty { rawDigits }
                return "$code $digits"
            }
        }
        for (m in TicketTextExtractor.STRICT_FLIGHT_NUMBER_REGEX.findAll(upper)) {
            val code = m.groupValues[1]
            val rawDigits = m.groupValues[2]
            if (TicketTextExtractor.isValidAirlineFlight(code, rawDigits)) {
                val digits = rawDigits.trimStart('0').ifEmpty { rawDigits }
                return "$code $digits"
            }
        }
        return null
    }

    private fun extractRoutePair(upper: String): Pair<String, String>? {
        // 1. Parenthesized city route: `Bengaluru (BLR) to Dubai (DXB)` or `Melbourne (MEL) -> Dubai (DXB)`
        for (m in PAREN_ROUTE_PAIR_REGEX.findAll(upper)) {
            val a = m.groupValues[1]
            val b = m.groupValues[2]
            if (a != b && isValidAirportCode(a) && isValidAirportCode(b)) {
                return a to b
            }
        }
        // 2. Direct arrow/dash/TO: `LHR → JFK`, `SIN -> MEL`, `BLR TO DXB`
        for (m in ROUTE_PAIR_ARROW_REGEX.findAll(upper)) {
            val a = m.groupValues[1]
            val b = m.groupValues[2]
            if (a != b && isValidAirportCode(a) && isValidAirportCode(b)) {
                return a to b
            }
        }
        // 3. Spatial two-column route row: `London LHR  |  Montreal YUL`
        if (upper.contains("|") && !CHECKIN_LABEL_REGEX.containsMatchIn(upper) &&
            !LABELED_DEP_LINE.containsMatchIn(upper) && !LABELED_ARR_LINE.containsMatchIn(upper)
        ) {
            val parts = upper.split("|").map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.size == 2) {
                val leftCode = extractSingleAirport(parts[0])
                val rightCode = extractSingleAirport(parts[1], exclude = leftCode)
                if (leftCode != null && rightCode != null && leftCode != rightCode) {
                    return leftCode to rightCode
                }
            }
        }
        return null
    }

    private fun extractSingleAirport(upper: String, exclude: String? = null): String? {
        Regex("""\(([A-Z]{3})\)""").findAll(upper).forEach { m ->
            val code = m.groupValues[1]
            if (code != exclude && isValidAirportCode(code)) return code
        }
        return Regex("""\b([A-Z]{3})\b""").findAll(upper).toList().asReversed()
            .map { it.groupValues[1] }
            .firstOrNull { it != exclude && isValidAirportCode(it) }
    }

    private fun extractAllCandidateAirports(upper: String): List<String> {
        val result = mutableListOf<String>()
        Regex("""\(([A-Z]{3})\)""").findAll(upper).forEach { m ->
            val code = m.groupValues[1]
            if (isValidAirportCode(code) && code !in result) result.add(code)
        }
        Regex("""\b([A-Z]{3})\b""").findAll(upper).forEach { m ->
            val code = m.groupValues[1]
            if (isValidAirportCode(code) && code !in result) result.add(code)
        }
        return result
    }

    private fun isValidAirportCode(code: String): Boolean {
        if (code.length != 3 || code in TicketTextExtractor.iataStopwords) return false
        return if (AirportDirectory.isLoaded) {
            AirportDirectory.isKnownIata(code)
        } else {
            code.all { it in 'A'..'Z' }
        }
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

    private fun extractAircraftType(rawLine: String): String? {
        AIRCRAFT_MANUFACTURER_REGEX.find(rawLine)?.let { m ->
            return normalizeAircraftLabel(m.groupValues[1])
        }
        AIRCRAFT_LABELED_REGEX.find(rawLine)?.let { m ->
            val candidate = m.groupValues[1].trim()
            if (candidate.any { it.isDigit() }) return normalizeAircraftLabel(candidate)
        }
        return null
    }

    private fun normalizeAircraftLabel(raw: String): String {
        val parts = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return raw.trim()
        val first = when (parts[0].uppercase(Locale.ROOT)) {
            "BOEING" -> "Boeing"
            "AIRBUS" -> "Airbus"
            "EMBRAER" -> "Embraer"
            "BOMBARDIER" -> "Bombardier"
            else -> parts[0]
        }
        return (listOf(first) + parts.drop(1).map { it.uppercase(Locale.ROOT) }).joinToString(" ")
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

    private fun safeSlice(text: String, start: Int, end: Int): String =
        if (start >= text.length) "" else text.substring(start, end.coerceAtMost(text.length))
}
