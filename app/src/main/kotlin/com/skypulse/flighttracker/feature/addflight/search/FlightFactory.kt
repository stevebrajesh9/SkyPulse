package com.skypulse.flighttracker.feature.addflight.search

import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.Flight
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory

/** Validation and construction of [Flight]s from user input / scanned tickets. */
object FlightFactory {

    private val flightNumberRegex = Regex("^([A-Z0-9]{2})\\s*0*(\\d{1,4})[A-Z]?$")

    /** "ba0117" / "BA 117" -> "BA 117". Returns null when the text is not a valid IATA flight number. */
    fun normalizeFlightNumber(raw: String): String? {
        val m = flightNumberRegex.find(raw.trim().uppercase(Locale.ROOT)) ?: return null
        val prefix = m.groupValues[1]
        if (prefix.none { it.isLetter() }) return null
        val number = m.groupValues[2].ifEmpty { "0" }
        if (number == "0") return null
        return "$prefix $number"
    }

    /**
     * Builds a flight with a **scheduled** (not fake-live) state.
     * @param arrivalLocal arrival time at the destination (local). When null, a duration estimate is used.
     */
    fun create(
        flightNumber: String,
        origin: Airport,
        destination: Airport,
        date: LocalDate,
        departureLocal: LocalTime,
        arrivalLocal: LocalTime?,
        terminal: String = "",
        gate: String = "",
        seat: String = "",
        bookingRef: String = "",
        passengerName: String = "",
        sourceNote: String = "Manual",
        arrivalTerminal: String = "",
        arrivalGate: String = "",
        baggageBelt: String = "",
        boardingTimeOverride: String = "",
        aircraftType: String = ""
    ): Flight {
        val normalized = normalizeFlightNumber(flightNumber) ?: flightNumber.trim().uppercase(Locale.ROOT)
        val prefix = normalized.substringBefore(' ').take(2)
        val dep = ZonedDateTime.of(date, departureLocal, origin.zone)
        val estimateMs = AirportDirectory.estimateDurationMinutes(origin, destination) * 60_000L
        val depMs = dep.toInstant().toEpochMilli()
        val arrMs = if (arrivalLocal == null) {
            depMs + estimateMs
        } else {
            val destDay = dep.withZoneSameInstant(destination.zone).toLocalDate()
            (-1L..3L)
                .map { ZonedDateTime.of(destDay.plusDays(it), arrivalLocal, destination.zone).toInstant().toEpochMilli() }
                .filter { it > depMs + 30 * 60_000L }
                .minByOrNull { abs(it - (depMs + estimateMs)) }
                ?: (depMs + estimateMs)
        }
        return Flight(
            id = UUID.randomUUID().toString(),
            flightNumber = normalized,
            airlineName = AirportDirectory.airlineNameFor(prefix),
            airlineCode = prefix,
            origin = origin,
            destination = destination,
            departureEpochMs = depMs,
            arrivalEpochMs = arrMs,
            terminal = terminal.trim(),
            gate = gate.trim().uppercase(Locale.ROOT),
            arrivalTerminal = arrivalTerminal.trim(),
            arrivalGate = arrivalGate.trim().uppercase(Locale.ROOT),
            baggageBelt = baggageBelt.trim().uppercase(Locale.ROOT),
            seat = seat.trim().uppercase(Locale.ROOT),
            boardingTimeOverride = boardingTimeOverride.trim(),
            bookingRef = bookingRef.trim().uppercase(Locale.ROOT),
            passengerName = passengerName.trim(),
            aircraftType = aircraftType.trim().uppercase(Locale.ROOT),
            sourceNote = sourceNote
        )
    }
}
