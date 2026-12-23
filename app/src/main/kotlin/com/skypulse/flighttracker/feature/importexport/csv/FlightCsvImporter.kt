package com.skypulse.flighttracker.feature.importexport.csv

import com.skypulse.flighttracker.core.model.flight.Airport
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.feature.addflight.search.FlightFactory

data class CsvFlightRow(
    val rowIndex: Int,
    val flightNumber: String,
    val origin: Airport,
    val destination: Airport,
    val date: LocalDate,
    val departureLocal: LocalTime,
    val arrivalLocal: LocalTime?,
    val terminal: String = "",
    val gate: String = "",
    val seat: String = "",
    val bookingRef: String = "",
    val aircraftType: String = "",
    val sourceFormat: String = "CSV Import",
    val departureEpochMs: Long? = null,
    val arrivalEpochMs: Long? = null,
    val delayMinutes: Int = 0,
    val seatClass: String = "",
    val notes: String = "",
    val defaultSelected: Boolean = true
)

/**
 * Modular, 100% offline RFC-4180 CSV importer supporting Flighty, byAir, myFlightradar24, and
 * standard trip log CSV exports with zero network calls and zero extra permissions.
 */
object FlightCsvImporter {

    private val DATE_PATTERNS = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    )

    private val BYAIR_DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ENGLISH)

    private val TIME_REGEX = Regex("""(\d{1,2}):(\d{2})""")

    fun parseCsv(csvContent: String): List<CsvFlightRow> {
        val cleaned = csvContent.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return emptyList()
        val rows = parseRfc4180(cleaned)
        if (rows.size < 2) return emptyList()

        val headers = rows.first().map { it.trim().lowercase(Locale.ENGLISH) }
        val sourceFormat = detectFormat(headers)

        fun col(vararg aliases: String): Int =
            headers.indexOfFirst { h -> aliases.any { h == it || h.contains(it) } }

        if (sourceFormat == "byAir CSV") {
            return parseByAirRows(rows, headers, sourceFormat)
        }

        val idxDate = col("date", "flight date", "dep date")
        val idxFlight = col("flight number", "flight", "flight_number", "flightno")
        val idxAirline = col("airline", "carrier")
        val idxFrom = col("from", "origin", "dep_iata", "departure airport")
        val idxTo = col("to", "destination", "dest", "arr_iata", "arrival airport")
        val idxDep = col("dep time", "departure time", "departure", "dep_time", "std")
        val idxArr = col("arr time", "arrival time", "arrival", "arr_time", "sta")
        val idxTerm = col("dep terminal", "terminal", "dep_terminal")
        val idxGate = col("dep gate", "gate", "dep_gate")
        val idxSeat = col("seat number", "seat")
        val idxPnr = col("pnr", "booking ref", "confirmation", "booking_ref")
        val idxAircraft = col("aircraft", "plane", "equipment")

        if (idxFrom < 0 || idxTo < 0 || idxDate < 0) return emptyList()

        val results = mutableListOf<CsvFlightRow>()
        for (i in 1 until rows.size) {
            val r = rows[i]
            if (r.all { it.isBlank() }) continue

            val origin = resolveAirport(r.getOrNull(idxFrom)) ?: continue
            val dest = resolveAirport(r.getOrNull(idxTo)) ?: continue
            if (origin.iata == dest.iata) continue

            val rawDate = r.getOrNull(idxDate).orEmpty().trim()
            val date = parseDate(rawDate) ?: continue

            val rawFlight = r.getOrNull(idxFlight).orEmpty().trim()
            val rawAirline = r.getOrNull(idxAirline).orEmpty().trim()
            val normalizedFlight = when {
                rawFlight.isNotBlank() -> {
                    FlightFactory.normalizeFlightNumber(rawFlight)
                        ?: if (rawAirline.length in 2..3 && rawFlight.all(Char::isDigit)) {
                            FlightFactory.normalizeFlightNumber("$rawAirline$rawFlight")
                        } else null
                }
                else -> null
            } ?: "${origin.iata} ${dest.iata}"

            val depTime = parseTime(r.getOrNull(idxDep)) ?: LocalTime.of(9, 0)
            val arrTime = parseTime(r.getOrNull(idxArr))

            results.add(
                CsvFlightRow(
                    rowIndex = i,
                    flightNumber = normalizedFlight,
                    origin = origin,
                    destination = dest,
                    date = date,
                    departureLocal = depTime,
                    arrivalLocal = arrTime,
                    terminal = r.getOrNull(idxTerm).orEmpty().trim(),
                    gate = r.getOrNull(idxGate).orEmpty().trim().uppercase(Locale.ENGLISH),
                    seat = r.getOrNull(idxSeat).orEmpty().trim().uppercase(Locale.ENGLISH),
                    bookingRef = r.getOrNull(idxPnr).orEmpty().trim().uppercase(Locale.ENGLISH),
                    aircraftType = r.getOrNull(idxAircraft).orEmpty().trim(),
                    sourceFormat = sourceFormat
                )
            )
        }
        return results
    }

    private fun parseByAirRows(
        rows: List<List<String>>,
        headers: List<String>,
        sourceFormat: String
    ): List<CsvFlightRow> {
        fun exactCol(name: String): Int = headers.indexOfFirst { it == name }
        val idxFlight = exactCol("flight code").takeIf { it >= 0 }
            ?: headers.indexOfFirst { it.contains("flight code") }
        val idxFrom = exactCol("departure airport code").takeIf { it >= 0 }
            ?: headers.indexOfFirst { it.contains("departure airport") }
        val idxTo = exactCol("arrival airport code").takeIf { it >= 0 }
            ?: headers.indexOfFirst { it.contains("arrival airport") }
        val idxSchedDep = exactCol("scheduled departure")
        val idxSchedArr = exactCol("scheduled arrival")
        val idxActDep = exactCol("actual departure")
        val idxBooking = exactCol("booking code")
        val idxSeat = exactCol("seat number")
        val idxSeatClass = exactCol("seat class")
        val idxNotes = exactCol("notes")
        val idxOwnership = exactCol("ownership")

        if (idxFrom < 0 || idxTo < 0 || idxSchedDep < 0) return emptyList()

        val results = mutableListOf<CsvFlightRow>()
        for (i in 1 until rows.size) {
            val r = rows[i]
            if (r.all { it.isBlank() }) continue

            val origin = resolveAirport(r.getOrNull(idxFrom)) ?: continue
            val dest = resolveAirport(r.getOrNull(idxTo)) ?: continue
            if (origin.iata == dest.iata) continue

            val schedDepLocal = parseByAirDateTime(r.getOrNull(idxSchedDep)) ?: continue
            val schedDepZoned = schedDepLocal.atZone(origin.zone)
            val schedDepEpochMs = schedDepZoned.toInstant().toEpochMilli()

            val schedArrLocal = parseByAirDateTime(r.getOrNull(idxSchedArr))
            val schedArrEpochMs = schedArrLocal?.atZone(dest.zone)?.toInstant()?.toEpochMilli()

            val actDepLocal = parseByAirDateTime(r.getOrNull(idxActDep))
            val delayMinutes = if (actDepLocal != null) {
                Duration.between(schedDepZoned.toInstant(), actDepLocal.atZone(origin.zone).toInstant())
                    .toMinutes().toInt()
            } else 0

            val rawFlight = r.getOrNull(idxFlight).orEmpty().trim()
            val normalizedFlight = FlightFactory.normalizeFlightNumber(rawFlight)
                ?: rawFlight.ifBlank { "${origin.iata} ${dest.iata}" }

            val ownership = r.getOrNull(idxOwnership).orEmpty().trim()
            val defaultSelected = ownership.isBlank() || ownership.equals("mine", ignoreCase = true)

            results.add(
                CsvFlightRow(
                    rowIndex = i,
                    flightNumber = normalizedFlight,
                    origin = origin,
                    destination = dest,
                    date = schedDepLocal.toLocalDate(),
                    departureLocal = schedDepLocal.toLocalTime(),
                    arrivalLocal = schedArrLocal?.toLocalTime(),
                    seat = r.getOrNull(idxSeat).orEmpty().trim().uppercase(Locale.ENGLISH),
                    bookingRef = r.getOrNull(idxBooking).orEmpty().trim().uppercase(Locale.ENGLISH),
                    sourceFormat = sourceFormat,
                    departureEpochMs = schedDepEpochMs,
                    arrivalEpochMs = schedArrEpochMs,
                    delayMinutes = delayMinutes,
                    seatClass = r.getOrNull(idxSeatClass).orEmpty().trim(),
                    notes = r.getOrNull(idxNotes).orEmpty().trim(),
                    defaultSelected = defaultSelected
                )
            )
        }
        return results
    }

    private fun parseByAirDateTime(raw: String?): LocalDateTime? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        return runCatching { LocalDateTime.parse(cleaned, BYAIR_DATE_TIME_FMT) }.getOrNull()
            ?: runCatching { LocalDateTime.parse(cleaned.replace(' ', 'T')) }.getOrNull()
    }

    private fun detectFormat(headers: List<String>): String = when {
        (headers.any { it.contains("departure airport code") } && headers.any { it.contains("scheduled departure") }) ||
            headers.any { it.contains("byair flight id") } -> "byAir CSV"
        headers.any { it.contains("dep terminal") || it.contains("dep gate") || it.contains("canceled") } -> "Flighty CSV"
        headers.any { it.contains("flight number") } &&
            headers.any { it.contains("dep time") } &&
            headers.any { it.contains("registration") } -> "myFlightradar24 CSV"
        else -> "CSV Import"
    }

    private fun resolveAirport(raw: String?): Airport? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim().uppercase(Locale.ENGLISH)
        AirportDirectory.findByIata(trimmed)?.let { return it }
        // Support strings like "Singapore (SIN/WSSS)" by checking parenthesized codes first
        Regex("""\(([A-Z]{3})(?:/[A-Z]{4})?\)""").find(trimmed)?.groupValues?.getOrNull(1)?.let { code ->
            AirportDirectory.findByIata(code)?.let { return it }
        }
        // Otherwise check all 3-letter uppercase tokens from right-to-left so "New York, JFK" resolves JFK, not NEW
        return Regex("""\b([A-Z]{3})\b""").findAll(trimmed).toList().asReversed().firstNotNullOfOrNull { m ->
            val token = m.groupValues[1]
            if (token in setOf("NEW", "SAN", "LOS", "OLD", "THE", "AND", "FOR", "DAY", "ALL")) null
            else AirportDirectory.findByIata(token)
        }
    }

    private fun parseDate(raw: String): LocalDate? {
        if (raw.isBlank()) return null
        val datePart = raw.substringBefore('T').substringBefore(' ').trim()
        for (fmt in DATE_PATTERNS) {
            runCatching { LocalDate.parse(datePart, fmt) }.getOrNull()?.let { return it }
        }
        return runCatching { LocalDateTime.parse(raw).toLocalDate() }.getOrNull()
    }

    private fun parseTime(raw: String?): LocalTime? {
        if (raw.isNullOrBlank()) return null
        val m = TIME_REGEX.find(raw) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        return runCatching { LocalTime.of(h, min) }.getOrNull()
    }

    /** RFC-4180 compliant CSV parser handling quoted fields, escaped quotes (`""`), and CRLF/LF. */
    internal fun parseRfc4180(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                inQuotes -> {
                    if (c == '"') {
                        if (i + 1 < input.length && input[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(c)
                    }
                }
                c == '"' -> inQuotes = true
                c == ',' -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                }
                c == '\n' -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                    rows.add(currentRow)
                    currentRow = mutableListOf()
                }
                c == '\r' -> Unit
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }
        return rows
    }
}
