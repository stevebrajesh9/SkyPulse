package com.skypulse.flighttracker.core.storage.flights

import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.DataProviderMode
import com.skypulse.flighttracker.core.model.flight.Flight
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.feature.addflight.search.FlightFactory

/** One-time import of data saved by SkyPulse 1.0 (`*_v1.json`, string dates, no time zones). */
internal object LegacyMigration {

    @Serializable
    private class OldAirport(val iata: String)

    @Serializable
    private class OldFlight(
        val id: String,
        val flightNumber: String,
        val origin: OldAirport,
        val destination: OldAirport,
        val flightDate: String,
        val departureTime: String,
        val arrivalTime: String,
        val terminal: String = "",
        val gate: String = "",
        val seat: String = "",
        val bookingRef: String = "",
        val passengerName: String = "",
        val sourceNote: String = ""
    )

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val dateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

    /** Returns the user's own (non-demo) flights from the old file, converted to the new model. */
    fun migrateFlights(dir: File): List<Flight> {
        val old = File(dir, "skypulse_flights_v1.json")
        if (!old.exists()) return emptyList()
        val result = runCatching {
            json.decodeFromString<List<OldFlight>>(old.readText())
                .filterNot { it.id.startsWith("demo-") }
                .mapNotNull { f ->
                    val origin = AirportDirectory.findByIata(f.origin.iata) ?: return@mapNotNull null
                    val dest = AirportDirectory.findByIata(f.destination.iata) ?: return@mapNotNull null
                    val date = runCatching { LocalDate.parse(f.flightDate.trim(), dateFmt) }.getOrNull() ?: return@mapNotNull null
                    val dep = runCatching { LocalTime.parse(f.departureTime.trim()) }.getOrNull() ?: return@mapNotNull null
                    val arr = runCatching { LocalTime.parse(f.arrivalTime.trim()) }.getOrNull()
                    FlightFactory.create(
                        flightNumber = f.flightNumber, origin = origin, destination = dest,
                        date = date, departureLocal = dep, arrivalLocal = arr,
                        terminal = f.terminal, gate = f.gate, seat = f.seat, bookingRef = f.bookingRef,
                        passengerName = f.passengerName, sourceNote = f.sourceNote.ifBlank { "Imported from v1" }
                    ).copy(id = f.id)
                }
        }.getOrDefault(emptyList())
        runCatching { Files.move(old.toPath(), File(dir, old.name + ".migrated").toPath(), StandardCopyOption.REPLACE_EXISTING) }
        return result
    }

    /** Reads provider / units / API key from the old settings file, if present. */
    fun migrateSettings(dir: File): AppSettings? {
        val old = File(dir, "skypulse_settings_v1.json")
        if (!old.exists()) return null
        val settings = runCatching {
            val o = json.parseToJsonElement(old.readText()).jsonObject
            val provider = if (o["providerMode"]?.jsonPrimitive?.contentOrNull == "AIRLABS") DataProviderMode.AIRLABS else DataProviderMode.OPENSKY
            AppSettings(
                providerMode = provider,
                apiKey = o["apiKey"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                useMetricUnits = o["useMetricUnits"]?.jsonPrimitive?.boolean ?: true
            )
        }.getOrNull()
        // The old file contains the key in plain text: delete it after import.
        runCatching { old.delete() }
        return settings
    }
}
