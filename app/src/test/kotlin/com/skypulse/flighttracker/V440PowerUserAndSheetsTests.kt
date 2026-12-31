package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.storage.flights.DemoFlights
import com.skypulse.flighttracker.core.storage.flights.FlightRepository
import com.skypulse.flighttracker.core.storage.secrets.InMemorySecretStore
import com.skypulse.flighttracker.core.telemetry.FlightTelemetryService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.ZoneId

class V440PowerUserAndSheetsTests {

    private val sinAirport = Airport("SIN", "WSSS", "Singapore Changi", "Singapore", "SG", 1.3644, 103.9915, "Asia/Singapore")
    private val blrAirport = Airport("BLR", "VOBL", "Kempegowda Intl", "Bengaluru", "IN", 13.1986, 77.7066, "Asia/Kolkata")
    private val lhrAirport = Airport("LHR", "EGLL", "London Heathrow", "London", "GB", 51.4700, -0.4543, "Europe/London")
    private val jfkAirport = Airport("JFK", "KJFK", "John F Kennedy Intl", "New York", "US", 40.6413, -73.7781, "America/New_York")

    @Before
    fun ensureAirportsLoaded() {
        if (!AirportDirectory.isLoaded) {
            val file = listOf(
                File("src/main/assets/airports.json"),
                File("app/src/main/assets/airports.json")
            ).first { it.isFile }
            file.inputStream().use { AirportDirectory.load(it) }
        }
    }

    @Test
    fun originAndDestinationWeatherTimePills_onlineAndOffline_24hAnd12h() {
        // 2026-12-24T12:00:00Z -> SIN is 20:00, BLR is 17:30, LHR is 12:00, JFK is 07:00
        val nowMs = Instant.parse("2026-12-24T12:00:00Z").toEpochMilli()
        val blrWeather = AirportWeather(
            iata = "BLR",
            icao = "VOBL",
            tempCelsius = 29.0,
            windSpeedKnots = 8,
            windDirDegrees = 90,
            flightCategory = "VFR",
            conditionSummary = "Clear",
            rawMetar = "VOBL 241200Z 09008KT 9999 FEW020 29/18 Q1015",
            fetchedAtEpochMs = nowMs
        )

        val online24 = FlightClock.formatDestinationWeatherTimeLabel(blrAirport, blrWeather, nowMs, useMetricUnits = true, use24HourClock = true)
        assertEquals("29°C · 17:30", online24)

        val online12 = FlightClock.formatDestinationWeatherTimeLabel(blrAirport, blrWeather, nowMs, useMetricUnits = true, use24HourClock = false)
        assertEquals("29°C · 5:30 PM", online12)

        val offlineOrigin = FlightClock.formatDestinationWeatherTimeLabel(sinAirport, null, nowMs, useMetricUnits = true, use24HourClock = true)
        assertEquals("20:00 local", offlineOrigin)

        val lhrOffline = FlightClock.formatDestinationWeatherTimeLabel(lhrAirport, null, nowMs, useMetricUnits = true, use24HourClock = true)
        val jfkOffline = FlightClock.formatDestinationWeatherTimeLabel(jfkAirport, null, nowMs, useMetricUnits = true, use24HourClock = true)
        assertEquals("12:00 local", lhrOffline)
        assertEquals("07:00 local", jfkOffline)
    }

    @Test
    fun resolveActiveAirLabsKey_failoverOrderAndCooldowns() {
        val now = 1_000_000L
        // Primary healthy -> choose primary
        assertEquals(
            "primary-key",
            FlightTelemetryService.resolveActiveAirLabsKey("primary-key", "secondary-key", 0L, 0L, now)
        )
        // Primary in cooldown -> failover to secondary
        assertEquals(
            "secondary-key",
            FlightTelemetryService.resolveActiveAirLabsKey("primary-key", "secondary-key", now + 60_000L, 0L, now)
        )
        // Primary blank -> choose secondary
        assertEquals(
            "secondary-key",
            FlightTelemetryService.resolveActiveAirLabsKey("", "secondary-key", 0L, 0L, now)
        )
        // Both in cooldown -> null (fallback to keyless L1/L2)
        assertNull(
            FlightTelemetryService.resolveActiveAirLabsKey("primary-key", "secondary-key", now + 60_000L, now + 60_000L, now)
        )
    }

    @Test
    fun demoFlights_areAllFlaggedIsDemo_andIncludeBcbpAndMultiYearHistory() {
        val nowMs = Instant.parse("2026-12-24T12:00:00Z").toEpochMilli()
        val demo = DemoFlights.build(nowMs)
        assertTrue(demo.isNotEmpty())
        assertTrue(demo.all { it.isDemo })
        assertTrue(demo.any { !it.bcbpRaw.isNullOrBlank() })

        val years = demo.map {
            Instant.ofEpochMilli(it.departureEpochMs).atZone(ZoneId.of("UTC")).year
        }.toSet()
        assertTrue("Expected 2024 in demo flights, got $years", 2024 in years)
        assertTrue("Expected 2025 in demo flights, got $years", 2025 in years)
        assertTrue("Expected 2026 in demo flights, got $years", 2026 in years)
    }

    @Test
    fun deleteDemoFlights_preservesRealUserFlights() = runBlocking {
        val tempDir: File = Files.createTempDirectory("skypulse_v440_test").toFile()
        try {
            val nowMs = Instant.parse("2026-12-24T12:00:00Z").toEpochMilli()
            val repo = FlightRepository(
                dir = tempDir,
                secrets = InMemorySecretStore(),
                secondaryAirLabsSecrets = InMemorySecretStore(),
                oagSecrets = InMemorySecretStore(),
                nowMs = { nowMs }
            )
            repo.initialize()
            val realFlight = Flight(
                id = "real-sq509",
                flightNumber = "SQ 509",
                airlineName = "Singapore Airlines",
                airlineCode = "SQ",
                origin = blrAirport,
                destination = sinAirport,
                departureEpochMs = nowMs + 86_400_000L,
                arrivalEpochMs = nowMs + 86_400_000L + 16_200_000L,
                isDemo = false
            )
            repo.addFlight(realFlight)
            repo.resetToDemoFlights()
            assertTrue(repo.flights.value.size > 1)
            assertTrue(repo.settings.value.demoFlightsOptIn)

            val removed = repo.deleteDemoFlights()
            assertTrue(removed > 0)
            assertFalse(repo.settings.value.demoFlightsOptIn)
            assertEquals(1, repo.flights.value.size)
            assertEquals("real-sq509", repo.flights.value.first().id)
            assertNotNull(repo.flights.value.firstOrNull { !it.isDemo })
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
