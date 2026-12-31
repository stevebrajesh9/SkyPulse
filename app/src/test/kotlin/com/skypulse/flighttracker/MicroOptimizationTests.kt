package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.formatTerminalShort
import com.skypulse.flighttracker.core.storage.flights.FlightRepository
import com.skypulse.flighttracker.core.storage.secrets.SecretStore
import com.skypulse.flighttracker.feature.map.geometry.FlightArcGeometry
import com.skypulse.flighttracker.feature.passport.stats.PassportFilterStats
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.ZoneOffset
import kotlin.math.abs

class MicroOptimizationTests {

    private class CountingSecretStore(private var current: String = "") : SecretStore {
        var writeCount = 0
            private set

        override fun read(): String = current

        override fun write(value: String) {
            writeCount++
            current = value
        }
    }

    @Test
    fun `AirportDirectory load populates both IATA and ICAO indexes in single pass`() {
        val file = listOf(
            File("src/main/assets/airports.json"),
            File("app/src/main/assets/airports.json")
        ).first { it.isFile }
        file.inputStream().use { AirportDirectory.load(it) }

        val blrByIata = AirportDirectory.findByIata("BLR")
        val blrByIcao = AirportDirectory.findByIcao("vobl")
        assertNotNull(blrByIata)
        assertNotNull(blrByIcao)
        assertEquals("BLR", blrByIcao?.iata)
        assertEquals("India", blrByIcao?.country)
        assertEquals("SIN", AirlineDirectory.airportIataForIcao("WSSS"))
        assertEquals("LHR", AirlineDirectory.airportIataForIcao("egll"))
    }

    @Test
    fun `Airport zone caches ZoneId and falls back to UTC on invalid id`() {
        val valid = Airport("BLR", "VOBL", "Kempegowda", "Bengaluru", "India", 13.19, 77.70, "Asia/Kolkata")
        val first = valid.zone
        val second = valid.zone
        assertSame(first, second)

        val invalid = valid.copy(zoneId = "Not/A_Real_Zone")
        assertEquals(ZoneOffset.UTC, invalid.zone)
    }

    @Test
    fun `FlightRepository updateSettings skips unchanged SecretStore writes`() = runTest {
        val tempDir = Files.createTempDirectory("skypulse_secret_opt_").toFile()
        try {
            val primary = CountingSecretStore("initial-key")
            val secondary = CountingSecretStore("")
            val oag = CountingSecretStore("")
            val repo = FlightRepository(
                dir = tempDir,
                secrets = primary,
                secondaryAirLabsSecrets = secondary,
                oagSecrets = oag
            )
            repo.initialize()
            assertEquals(0, primary.writeCount)
            assertEquals(0, secondary.writeCount)
            assertEquals(0, oag.writeCount)

            // Non-secret update must trigger zero Keystore writes.
            val nonSecret = repo.settings.value.copy(reducedBlur = true)
            repo.updateSettings(nonSecret)
            assertEquals(0, primary.writeCount)
            assertEquals(0, secondary.writeCount)
            assertEquals(0, oag.writeCount)

            // Identical settings update is a complete no-op.
            repo.updateSettings(nonSecret)
            assertEquals(0, primary.writeCount)

            // Updating only primary key writes only primary store.
            val newPrimary = nonSecret.copy(apiKey = "updated-key")
            repo.updateSettings(newPrimary)
            assertEquals(1, primary.writeCount)
            assertEquals(0, secondary.writeCount)
            assertEquals(0, oag.writeCount)

            // Updating only secondary key writes only secondary store.
            val newSecondary = newPrimary.copy(secondaryAirLabsApiKey = "backup-key")
            repo.updateSettings(newSecondary)
            assertEquals(1, primary.writeCount)
            assertEquals(1, secondary.writeCount)
            assertEquals(0, oag.writeCount)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `FlightArcGeometry precomputed SLERP preserves endpoints and date-line smoothness`() {
        val hnd = Airport("HND", "RJTT", "Haneda", "Tokyo", "Japan", 35.5494, 139.7798, "Asia/Tokyo")
        val lax = Airport("LAX", "KLAX", "Los Angeles", "Los Angeles", "United States", 33.9416, -118.4085, "America/Los_Angeles")
        val flight = Flight(
            id = "test-tpac",
            flightNumber = "JL 16",
            airlineName = "Japan Airlines",
            airlineCode = "JL",
            origin = hnd,
            destination = lax,
            departureEpochMs = 1_000_000L,
            arrivalEpochMs = 37_000_000L,
            progressPercent = 50
        )

        val arc = FlightArcGeometry.buildRouteArc(flight)
        assertTrue(arc.flown.size >= 2)
        assertTrue(arc.remaining.size >= 2)
        assertEquals(hnd.lat, arc.flown.first().first, 0.05)
        assertEquals(hnd.lon, arc.flown.first().second, 0.05)
        assertEquals(lax.lat, arc.remaining.last().first, 0.05)
        assertEquals(lax.lon, arc.remaining.last().second, 0.05)
        assertTrue("Aircraft latitude should bow poleward over North Pacific", arc.aircraftPos.first > 40.0)
        assertTrue(abs(arc.flown.last().first - arc.remaining.first().first) < 1e-6)
    }

    @Test
    fun `formatTerminalShort and airlineMonogram hoisted regexes handle edge cases`() {
        assertEquals("—", formatTerminalShort("   "))
        assertEquals("T5", formatTerminalShort("Terminal 5"))
        assertEquals("T2A", formatTerminalShort("Term. 2a"))
        assertEquals("T8", formatTerminalShort("8"))
        assertEquals("T3", formatTerminalShort("t3"))
        assertEquals("North", formatTerminalShort("North"))

        assertEquals("SQ", PassportFilterStats.airlineMonogram("sq", "Singapore Airlines"))
        assertEquals("SA", PassportFilterStats.airlineMonogram("", "Singapore Airlines"))
        assertEquals("FL", PassportFilterStats.airlineMonogram("", "   "))
    }
}
