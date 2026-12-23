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
        val source: String,
        val bcbpRaw: String? = null,
        val bcbpFormat: String? = null
    )

    private const val SAMPLE_BA117_BCBP =
        "M1PULSE/SKY           ESKYP9X LHRJFKBA 0117 358J014A0042 100"

    private val specs = listOf(
        // Active / Upcoming (Live Tracking, Now Bar, origin+dest clocks, Your Plane & Gate Pass Barcode Vault)
        Spec("demo-ba117", "BA 117", "British Airways", "BA", "LHR", "JFK", 0, null, -4.0, 475,
            "Terminal 5", "B36", "Terminal 8", "4", "14A", "SKYP9X", "B77W", "G-STBN",
            "Inbound G-STBN landed 14m early at LHR", "Demo Live Flight",
            bcbpRaw = SAMPLE_BA117_BCBP, bcbpFormat = "AZTEC"),
        Spec("demo-sq322", "SQ 322", "Singapore Airlines", "SQ", "SIN", "LHR", 4, LocalTime.of(23, 45), 0.0, 850,
            "Terminal 3", "A14", "Terminal 2", "7", "19K", "SGP26U", "A388", "9V-SKW",
            "9V-SKW parked at Gate A14 • Ready for boarding", "Demo Upcoming"),
        // 2026 Historical (Passport filters & breakdown)
        Spec("demo-sq510", "SQ 510", "Singapore Airlines", "SQ", "SIN", "BLR", -45, LocalTime.of(20, 10), 0.0, 275,
            "Terminal 2", "E22", "Terminal 2", "3", "11A", "SQ510X", "A359", "9V-SHM",
            "Completed on time", "Passport History 2026"),
        Spec("demo-6e204", "6E 204", "IndiGo", "6E", "DEL", "BLR", -110, LocalTime.of(6, 30), 0.0, 165,
            "Terminal 1", "12", "Terminal 1", "2", "6F", "6E204D", "A20N", "VT-IIK",
            "Completed on time", "Passport History 2026"),
        // 2025 Historical (includes connecting pair EK 409 -> EK 568)
        Spec("demo-ek409", "EK 409", "Emirates", "EK", "MEL", "DXB", -420, LocalTime.of(21, 15), 0.0, 850,
            "Terminal 2", "D14", "Terminal 3", "11", "24F", "EK409M", "A388", "A6-EOV",
            "Completed on time", "Passport History 2025"),
        Spec("demo-ek568", "EK 568", "Emirates", "EK", "DXB", "BLR", -419, LocalTime.of(10, 45), 0.0, 240,
            "Terminal 3", "B18", "Terminal 2", "4", "18C", "EK409M", "B77W", "A6-EQR",
            "Completed on time", "Passport History 2025"),
        Spec("demo-jl44", "JL 44", "Japan Airlines", "JL", "LHR", "HND", -540, LocalTime.of(19, 10), 0.0, 815,
            "Terminal 3", "28", "Terminal 3", "6", "7K", "JAL44H", "A35K", "JA01WJ",
            "Completed 10m early", "Passport History 2025"),
        // 2024 Historical (multi-year Passport filter testing)
        Spec("demo-lh755", "LH 755", "Lufthansa", "LH", "BLR", "FRA", -790, LocalTime.of(3, 25), 0.0, 585,
            "Terminal 2", "G08", "Terminal 1", "9", "14H", "LH755F", "B748", "D-ABYD",
            "Completed on time", "Passport History 2024"),
        Spec("demo-ac865", "AC 865", "Air Canada", "AC", "LHR", "YUL", -910, LocalTime.of(12, 15), 0.0, 450,
            "Terminal 2", "B34", "Terminal 1", "5", "22A", "AC865Y", "B789", "C-FNOE",
            "Completed 6m early", "Passport History 2024")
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
            bcbpRaw = s.bcbpRaw,
            bcbpFormat = s.bcbpFormat,
            isDemo = true
        )
    }
}
