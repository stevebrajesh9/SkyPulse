package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.RouteMetadata
import com.skypulse.flighttracker.core.telemetry.FlightTelemetryService
import com.skypulse.flighttracker.core.telemetry.providers.FlightSearchCandidate
import com.skypulse.flighttracker.feature.importexport.csv.FlightCsvImporter
import com.skypulse.flighttracker.feature.passport.stats.PassportFilter
import com.skypulse.flighttracker.feature.passport.stats.PassportFilterStats
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class FeedbackFixesTests {

    companion object {
        @JvmStatic
        @BeforeClass
        fun loadAirports() {
            val file = java.io.File("src/main/assets/airports.json")
            file.inputStream().use { AirportDirectory.load(it) }
        }
    }

    @Test
    fun byAirCsvParsesSameDayOvernightDelayAndOwnership() {
        val csv = """
            Flight Code,Departure Airport Code,Arrival Airport Code,Scheduled Departure,Scheduled Arrival,Actual Departure,Actual Arrival,Booking Code,Seat Number,Seat Type,Seat Class,Purpose,Notes,Ownership,byAir Flight ID,byAir Codeshare ID
            SQ510,SIN,BLR,2026-12-23 20:00,2026-12-23 21:55,,,,,,,,,mine,10857498,0
            EK568,DXB,BLR,2026-12-01 21:30,2026-12-02 02:40,2026-12-01 22:03,2026-12-02 03:07,,,,,,,mine,10857665,0
            BA119,LHR,BLR,2026-11-10 14:15,2026-11-11 05:25,,,ABC123,14A,,Business,,Window,friend,10857999,0
        """.trimIndent()

        val rows = FlightCsvImporter.parseCsv(csv)
        assertEquals(3, rows.size)
        assertEquals("byAir CSV", rows[0].sourceFormat)

        // SQ510 same-day
        assertEquals("SQ 510", rows[0].flightNumber)
        assertEquals("SIN", rows[0].origin.iata)
        assertEquals("BLR", rows[0].destination.iata)
        assertEquals(0, rows[0].delayMinutes)
        assertTrue(rows[0].defaultSelected)

        // EK568 overnight + 33 min delay
        assertEquals("EK 568", rows[1].flightNumber)
        assertEquals(33, rows[1].delayMinutes)
        assertTrue((rows[1].arrivalEpochMs ?: 0L) > (rows[1].departureEpochMs ?: 0L))
        assertTrue(rows[1].defaultSelected)

        // Ownership != "mine" unchecked by default
        assertEquals("ABC123", rows[2].bookingRef)
        assertEquals("14A", rows[2].seat)
        assertEquals("Business", rows[2].seatClass)
        assertEquals("Window", rows[2].notes)
        assertFalse(rows[2].defaultSelected)
    }

    @Test
    fun airLabsRoutesWeekdayAndFlightNumberFiltering() {
        val service = FlightTelemetryService()
        val thursday = LocalDate.of(2026, 12, 31) // Thursday
        val friday = LocalDate.of(2027, 1, 1) // Friday

        val routeObj = buildJsonObject {
            put("flight_iata", "FR5425")
            put("days", buildJsonArray {
                add("mon")
                add("thu")
            })
        }

        assertTrue(service.operatesOnDay(routeObj, thursday))
        assertFalse(service.operatesOnDay(routeObj, friday))
        assertTrue(service.matchesFlightNumber(routeObj, "FR 5425"))
        assertFalse(service.matchesFlightNumber(routeObj, "FR 9999"))
    }

    @Test
    fun airLabsDedupePrefersOperatingCarrierOverCodeshare() {
        val service = FlightTelemetryService()
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val date = LocalDate.of(2026, 12, 23)
        val depTime = LocalTime.of(23, 10)

        val codeshare = FlightSearchCandidate(
            flightNumber = "AI 7200", airlineCode = "AI", airlineName = "Air India",
            origin = blr, destination = sin, date = date, departureLocal = depTime, arrivalLocal = LocalTime.of(6, 10),
            csFlightIata = "SQ509", csAirlineIata = "SQ"
        )
        val operating = FlightSearchCandidate(
            flightNumber = "SQ 509", airlineCode = "SQ", airlineName = "Singapore Airlines",
            origin = blr, destination = sin, date = date, departureLocal = depTime, arrivalLocal = LocalTime.of(6, 10)
        )

        val result = service.deduplicateAndSort(listOf(codeshare, operating))
        assertEquals(1, result.size)
        assertEquals("SQ 509", result[0].flightNumber)
        assertEquals(listOf("AI 7200"), result[0].codeshareFlights)
    }

    @Test
    fun keylessRouteMetadataDefaultsHasScheduleTimesFalse() {
        val meta = RouteMetadata(
            callsign = "SIA509",
            flightNumber = "SQ 509",
            airlineCode = "SQ",
            airlineName = "Singapore Airlines",
            originIata = "BLR",
            destinationIata = "SIN",
            source = "ADSBdb"
        )
        assertFalse(meta.hasScheduleTimes)
    }

    @Test
    fun passportFilterStatsComputesFiltersAndBreakdown() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val lhr = AirportDirectory.findByIata("LHR")!!

        val flights = listOf(
            Flight(
                id = "1", flightNumber = "SQ 509", airlineName = "Singapore Airlines", airlineCode = "SQ",
                origin = blr, destination = sin,
                departureEpochMs = Instant.parse("2026-06-10T17:40:00Z").toEpochMilli(),
                arrivalEpochMs = Instant.parse("2026-06-10T22:10:00Z").toEpochMilli(),
                aircraftType = "A350-900"
            ),
            Flight(
                id = "2", flightNumber = "EK 568", airlineName = "Emirates", airlineCode = "EK",
                origin = dxb, destination = blr,
                departureEpochMs = Instant.parse("2025-12-01T17:30:00Z").toEpochMilli(),
                arrivalEpochMs = Instant.parse("2025-12-01T21:10:00Z").toEpochMilli(),
                aircraftType = "B777-300ER"
            ),
            Flight(
                id = "3", flightNumber = "SQ 308", airlineName = "Singapore Airlines", airlineCode = "SQ",
                origin = sin, destination = lhr,
                departureEpochMs = Instant.parse("2026-08-01T01:00:00Z").toEpochMilli(),
                arrivalEpochMs = Instant.parse("2026-08-01T14:30:00Z").toEpochMilli(),
                aircraftType = "A350-900"
            )
        )

        assertEquals(listOf(2026, 2025), PassportFilterStats.availableYears(flights))
        assertEquals(2, PassportFilterStats.filterFlights(flights, PassportFilter(year = 2026)).size)
        assertEquals(2, PassportFilterStats.filterFlights(flights, PassportFilter(airline = "Singapore Airlines")).size)
        assertEquals(1, PassportFilterStats.filterFlights(flights, PassportFilter(aircraft = "B777-300ER")).size)
        assertEquals(2, PassportFilterStats.filterFlights(flights, PassportFilter(airportIata = "SIN")).size)

        val breakdown = PassportFilterStats.computeBreakdown(flights)
        assertEquals("BLR", breakdown.topAirports.first().iata)
        assertEquals("Singapore Airlines", breakdown.topAirlines.first().name)
        assertEquals("A350-900", breakdown.topAircraft.first().label)
        assertTrue(breakdown.longestFlightLabel.startsWith("SIN → LHR"))
        assertTrue(breakdown.shortestFlightLabel.startsWith("DXB → BLR"))
    }

    @Test
    fun appSettingsJsonBackcompatExtraContrastDefaultsFalse() {
        val oldJson = """{"useMetricUnits":true,"use24HourClock":false,"themeMode":"DARK"}"""
        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString(AppSettings.serializer(), oldJson)
        assertFalse(decoded.extraContrast)
        assertFalse(decoded.use24HourClock)
    }
}
