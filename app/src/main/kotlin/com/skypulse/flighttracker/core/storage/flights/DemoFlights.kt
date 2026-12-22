package com.skypulse.flighttracker.core.storage.flights

import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.Flight
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory

/** Sample flights, generated **relative to now** so they always look realistic. */
object DemoFlights {

    private class Spec(
        val id: String,
        val number: String,
        val airline: String,
        val code: String,
        val from: String,
        val to: String,
        val dayOffset: Long,
        /** Departure local time at origin; null = "N hours from now" using [hoursFromNow]. */
        val localTime: LocalTime?,
        val hoursFromNow: Double = 0.0,
        val durationMin: Int,
        val terminal: String,
        val gate: String,
        val arrivalTerminal: String,
        val belt: String,
        val seat: String,
        val pnr: String,
        val aircraft: String,
        val tail: String,
        val note: String,
        val source: String
    )

    private val specs = listOf(
        Spec("demo-ba117", "BA 117", "British Airways", "BA", "LHR", "JFK", 0, null, -4.0, 475,
            "Terminal 5", "B36", "Terminal 8", "4", "14A", "SKYP9X", "Boeing 777-300ER", "G-STBN",
            "Inbound G-STBN landed 14m early at LHR", "Demo Live Flight"),
        Spec("demo-sq322", "SQ 322", "Singapore Airlines", "SQ", "SIN", "LHR", 4, LocalTime.of(23, 45), 0.0, 850,
            "Terminal 3", "A14", "Terminal 2", "7", "19K", "SGP26U", "Airbus A380-800", "9V-SKW",
            "9V-SKW parked at Gate A14 • Ready for boarding", "Demo Upcoming"),
        Spec("demo-ek355", "EK 355", "Emirates", "EK", "SIN", "DXB", -43, LocalTime.of(21, 40), 0.0, 440,
            "Terminal 1", "C22", "Terminal 3", "11", "24F", "EK998A", "Boeing 777-300ER", "A6-EQR",
            "Completed on time", "Passport History"),
        Spec("demo-nh844", "NH 844", "ANA", "NH", "SIN", "HND", -90, LocalTime.of(22, 15), 0.0, 415,
            "Terminal 2", "F41", "Terminal 3", "2", "8A", "ANA77K", "Boeing 787-9 Dreamliner", "JA891A",
            "Completed 8m early", "Passport History"),
        Spec("demo-ai381", "AI 381", "Air India", "AI", "SIN", "DEL", -127, LocalTime.of(8, 25), 0.0, 350,
            "Terminal 2", "E11", "Terminal 3", "5", "12C", "IND44M", "Airbus A350-900", "VT-JRA",
            "Completed on time", "Passport History"),
        Spec("demo-qf2", "QF 2", "Qantas", "QF", "SIN", "SYD", -170, LocalTime.of(19, 30), 0.0, 460,
            "Terminal 1", "D38", "Terminal 1", "3", "31K", "QFA12Z", "Airbus A380-800", "VH-OQK",
            "Completed on time", "Passport History")
    )

    fun build(nowMs: Long): List<Flight> = specs.mapNotNull { s ->
        val origin: Airport = AirportDirectory.findByIata(s.from) ?: return@mapNotNull null
        val dest: Airport = AirportDirectory.findByIata(s.to) ?: return@mapNotNull null
        val depMs = if (s.localTime == null) {
            nowMs + (s.hoursFromNow * 3_600_000.0).toLong()
        } else {
            val today = Instant.ofEpochMilli(nowMs).atZone(origin.zone).toLocalDate()
            ZonedDateTime.of(today.plusDays(s.dayOffset), s.localTime, origin.zone).toInstant().toEpochMilli()
        }
        Flight(
            id = s.id,
            flightNumber = s.number,
            airlineName = s.airline,
            airlineCode = s.code,
            origin = origin,
            destination = dest,
            departureEpochMs = depMs,
            arrivalEpochMs = depMs + s.durationMin * 60_000L,
            terminal = s.terminal,
            gate = s.gate,
            arrivalTerminal = s.arrivalTerminal,
            baggageBelt = s.belt,
            seat = s.seat,
            bookingRef = s.pnr,
            aircraftType = s.aircraft,
            tailNumber = s.tail,
            inboundAircraftNote = s.note,
            sourceNote = s.source,
            isDemo = true
        )
    }
}
