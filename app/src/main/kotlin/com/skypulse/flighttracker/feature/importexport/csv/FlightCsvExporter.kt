package com.skypulse.flighttracker.feature.importexport.csv

import android.content.Context
import android.net.Uri
import com.skypulse.flighttracker.core.model.flight.Flight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Offline RFC-4180 CSV exporter using universal headers compatible with Flighty,
 * myFlightradar24, byAir, and [FlightCsvImporter].
 */
object FlightCsvExporter {

    val HEADERS: List<String> = listOf(
        "Date",
        "Flight number",
        "From",
        "To",
        "Dep time",
        "Arr time",
        "Duration",
        "Airline",
        "Aircraft",
        "Registration",
        "Seat number",
        "Seat type",
        "Flight class",
        "Flight reason",
        "Note"
    )

    const val HEADER_LINE: String =
        "Date,Flight number,From,To,Dep time,Arr time,Duration,Airline,Aircraft,Registration,Seat number,Seat type,Flight class,Flight reason,Note"

    private val ISO_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH)
    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private const val EXPORTS_DIR = "exports"

    /** Exports [flights] to an RFC-4180 UTF-8 CSV string with CRLF line endings. */
    fun exportToString(flights: List<Flight>): String {
        val sb = StringBuilder(HEADER_LINE.length + flights.size * 96)
        sb.append(HEADER_LINE).append("\r\n")
        for (flight in flights) {
            appendFlightRow(sb, flight)
            sb.append("\r\n")
        }
        return sb.toString()
    }

    /** Exports a single [flight] to an RFC-4180 CSV string with header + 1 data row. */
    fun exportSingleFlightCsv(flight: Flight): String = exportToString(listOf(flight))

    /** Writes [flights] as CSV to a user-selected document [uri] (e.g. from `CreateDocument("text/csv")`). */
    suspend fun writeToUri(
        context: Context,
        uri: Uri,
        flights: List<Flight>
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val csv = exportToString(flights)
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: error("Could not open destination file for writing.")
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(csv)
                writer.flush()
            }
            flights.size
        }
    }

    /**
     * Writes [flights] to `cacheDir/exports/<fileName>` for sharing via `FileProvider`
     * (configured in `res/xml/update_file_paths.xml` under `name="exports"`).
     */
    suspend fun writeTempShareCsv(
        context: Context,
        flights: List<Flight>,
        fileName: String? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, EXPORTS_DIR)
            if (!dir.exists() && !dir.mkdirs()) {
                error("Could not create temporary exports directory.")
            }
            val safeName = sanitizeFileName(fileName ?: defaultFileName(flights))
            val outFile = File(dir, safeName)
            outFile.writeText(exportToString(flights), Charsets.UTF_8)
            outFile
        }
    }

    /** Produces a clean default `.csv` file name for a single flight or full backup. */
    fun defaultFileName(flights: List<Flight>): String {
        if (flights.size == 1) {
            val f = flights.first()
            val num = f.flightNumber.replace(Regex("[^A-Za-z0-9]"), "")
            val date = ISO_DATE_FMT.format(Instant.ofEpochMilli(f.departureEpochMs).atZone(f.origin.zone))
            return "skypulse_${num}_${f.origin.iata}_${f.destination.iata}_${date}.csv"
        }
        return "skypulse_flights_${ISO_DATE_FMT.format(LocalDate.now())}.csv"
    }

    /** RFC-4180 field escaping: quotes fields containing `,`, `"`, `\r`, or `\n`, doubling internal `"`. */
    fun escapeField(value: String): String {
        if (value.none { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            return value
        }
        return buildString(value.length + 4) {
            append('"')
            for (ch in value) {
                if (ch == '"') append("\"\"") else append(ch)
            }
            append('"')
        }
    }

    private fun appendFlightRow(sb: StringBuilder, flight: Flight) {
        val depZoned = Instant.ofEpochMilli(flight.departureEpochMs).atZone(flight.origin.zone)
        val arrZoned = Instant.ofEpochMilli(flight.arrivalEpochMs).atZone(flight.destination.zone)

        val dateStr = ISO_DATE_FMT.format(depZoned)
        val depTimeStr = TIME_FMT.format(depZoned)
        val arrTimeStr = TIME_FMT.format(arrZoned)
        val note = buildNote(flight)

        val fields = arrayOf(
            dateStr,
            flight.flightNumber,
            flight.origin.iata,
            flight.destination.iata,
            depTimeStr,
            arrTimeStr,
            flight.formattedDuration,
            flight.airlineName,
            flight.aircraftType,
            flight.displayRegistration,
            flight.seat,
            "",
            "",
            "",
            note
        )
        for (i in fields.indices) {
            if (i > 0) sb.append(',')
            sb.append(escapeField(fields[i]))
        }
    }

    private fun buildNote(flight: Flight): String = buildList {
        if (flight.terminal.isNotBlank()) add("Terminal ${flight.terminal}")
        if (flight.gate.isNotBlank()) add("Gate ${flight.gate}")
        if (flight.bookingRef.isNotBlank()) add("PNR ${flight.bookingRef}")
        if (flight.inboundAircraftNote.isNotBlank()) add(flight.inboundAircraftNote)
    }.joinToString(" | ")

    private fun sanitizeFileName(raw: String): String {
        val base = raw.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "skypulse_flights.csv" }
        return if (base.lowercase(Locale.ROOT).endsWith(".csv")) base else "$base.csv"
    }
}
