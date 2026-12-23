package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.config.PerformancePolicy
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.LiveFix
import com.skypulse.flighttracker.core.telemetry.FlightTelemetryMerger
import com.skypulse.flighttracker.core.telemetry.InboundAircraftTracker
import com.skypulse.flighttracker.core.telemetry.cache.TelemetryMetadataCache
import com.skypulse.flighttracker.feature.importexport.ticket.scanner.TicketScanner
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TelemetryAndPdfUpgradeTests {

    private val blr = Airport("BLR", "VOBL", "Kempegowda", "Bengaluru", "India", 13.1986, 77.7066, "Asia/Kolkata")
    private val sin = Airport("SIN", "WSSS", "Changi", "Singapore", "Singapore", 1.3644, 103.9915, "Asia/Singapore")

    @Test
    fun mergerOverwritesStaleKeylessFlightWithAirLabs() {
        val now = 1_700_000_000_000L
        val staleKeyless = Flight(
            id = "f1",
            flightNumber = "SQ 509",
            airlineName = "Singapore Airlines",
            airlineCode = "SQ",
            origin = blr,
            destination = sin,
            departureEpochMs = now - 3_600_000L, // wrong 09:00
            arrivalEpochMs = now + 3_600_000L,
            hasEstimatedTimes = true,
            dataSource = FlightTelemetryMerger.SOURCE_KEYLESS_ROUTE
        )
        val airLabsIncoming = staleKeyless.copy(
            departureEpochMs = now + 10_000_000L, // real 20:00
            arrivalEpochMs = now + 26_000_000L,   // real 21:55
            terminal = "T2",
            gate = "A4",
            arrivalTerminal = "T3",
            aircraftType = "A350-900",
            tailNumber = "9V-SMA",
            delayMinutes = 15
        )
        val merged = FlightTelemetryMerger.merge(
            existing = staleKeyless,
            incoming = airLabsIncoming,
            incomingSource = FlightTelemetryMerger.SOURCE_AIRLABS,
            nowMs = now
        )
        assertEquals(airLabsIncoming.departureEpochMs, merged.departureEpochMs)
        assertEquals(airLabsIncoming.arrivalEpochMs, merged.arrivalEpochMs)
        assertEquals("T2", merged.terminal)
        assertEquals("T3", merged.arrivalTerminal)
        assertEquals("A350-900", merged.aircraftType)
        assertEquals("9V-SMA", merged.tailNumber)
        assertFalse(merged.hasEstimatedTimes)
        assertEquals(FlightTelemetryMerger.SOURCE_AIRLABS, merged.dataSource)
        assertEquals(now, merged.lastUpdatedEpochMs)
    }

    @Test
    fun mergerPreservesUserPassSeatAndPnr() {
        val now = 1_700_000_000_000L
        val userPass = Flight(
            id = "f2",
            flightNumber = "SQ 509",
            airlineName = "Singapore Airlines",
            airlineCode = "SQ",
            origin = blr,
            destination = sin,
            departureEpochMs = now + 10_000_000L,
            arrivalEpochMs = now + 26_000_000L,
            seat = "14A",
            bookingRef = "XYZ123",
            dataSource = FlightTelemetryMerger.SOURCE_USER_PASS
        )
        val incoming = userPass.copy(
            seat = "99Z",
            bookingRef = "OTHER",
            gate = "B12"
        )
        val merged = FlightTelemetryMerger.merge(userPass, incoming, FlightTelemetryMerger.SOURCE_AIRLABS, now)
        assertEquals("14A", merged.seat)
        assertEquals("XYZ123", merged.bookingRef)
        assertEquals("B12", merged.gate)
        assertEquals(FlightTelemetryMerger.SOURCE_USER_PASS, merged.dataSource)
    }

    @Test
    fun metadataCacheHitsAndExpiresByTtl() = runTest {
        var fakeNow = 1_000_000L
        val tmpFile = File.createTempFile("meta_cache_test", ".json")
        tmpFile.deleteOnExit()
        try {
            val cache = TelemetryMetadataCache(tmpFile) { fakeNow }
            assertNull(cache.getAirLabsRoute("SQ509"))
            cache.putAirLabsRoute("SQ509", """{"route":"BLR-SIN"}""")
            assertEquals("""{"route":"BLR-SIN"}""", cache.getAirLabsRoute("sq509"))

            // Advance past 7-day TTL
            fakeNow += TelemetryMetadataCache.AIRLABS_ROUTE_TTL_MS + 1L
            assertNull(cache.getAirLabsRoute("SQ509"))

            // Verify reload persistence on Layer 2 metadata
            cache.putLayer2Metadata("76CDA1", """{"type":"A359"}""")
            val reloaded = TelemetryMetadataCache(tmpFile) { fakeNow }
            assertEquals("""{"type":"A359"}""", reloaded.getLayer2Metadata("76CDA1"))
        } finally {
            tmpFile.delete()
        }
    }

    @Test
    fun adaptivePollingScheduleMatchesTiersAndBatterySaver() {
        val h = 3_600_000L
        val m = 60_000L
        assertEquals(6 * h, PerformancePolicy.resolveAdaptivePollIntervalMs("SCHEDULED", 48 * h, false, true))
        assertEquals(12 * h, PerformancePolicy.resolveAdaptivePollIntervalMs("SCHEDULED", 48 * h, true, true))
        assertNull(PerformancePolicy.resolveAdaptivePollIntervalMs("SCHEDULED", 48 * h, false, false))
        assertEquals(2 * h, PerformancePolicy.resolveAdaptivePollIntervalMs("SCHEDULED", 12 * h, false, true))
        assertEquals(60 * m, PerformancePolicy.resolveAdaptivePollIntervalMs("SCHEDULED", 4 * h, false, true))
        assertEquals(30 * m, PerformancePolicy.resolveAdaptivePollIntervalMs("SCHEDULED", 2 * h, false, true))
        assertEquals(15 * m, PerformancePolicy.resolveAdaptivePollIntervalMs("SCHEDULED", 30 * m, false, true))
        assertEquals(3 * m, PerformancePolicy.resolveAdaptivePollIntervalMs("IN_FLIGHT", 0L, false, false))
        assertEquals(6 * m, PerformancePolicy.resolveAdaptivePollIntervalMs("IN_FLIGHT", 0L, true, false))
        assertEquals(2 * m, PerformancePolicy.resolveAdaptivePollIntervalMs("APPROACH", 0L, false, false))
        assertNull(PerformancePolicy.resolveAdaptivePollIntervalMs("LANDED", 0L, false, true))
        assertNull(PerformancePolicy.resolveAdaptivePollIntervalMs("CANCELLED", 0L, false, false))
    }

    @Test
    fun liveGreatCircleEtaComputesAirborneAndRejectsGroundOrStale() {
        val now = 1_700_000_000_000L
        val airborneFix = LiveFix(
            lat = 10.0,
            lon = 90.0,
            altitudeFeet = 37_000,
            speedKnots = 480,
            onGround = false,
            progressPercent = 50,
            atEpochMs = now
        )
        val eta = FlightClock.computeLiveGreatCircleEtaMs(airborneFix, sin, now)
        assertNotNull(eta)
        assertTrue(eta!! > now + 60 * 60_000L)

        val onGround = airborneFix.copy(onGround = true)
        assertNull(FlightClock.computeLiveGreatCircleEtaMs(onGround, sin, now))

        val stale = airborneFix.copy(atEpochMs = now - 3 * 3_600_000L)
        assertNull(FlightClock.computeLiveGreatCircleEtaMs(stale, sin, now))
    }

    @Test
    fun inboundDelayPredictionFlagsLateAndSuppressesPostedOrOnTime() {
        val scheduledDep = 1_700_000_000_000L
        // Arrives 15m before scheduled dep + 45m turnaround = 30m late
        val lateInboundArr = scheduledDep - 15 * 60_000L
        assertEquals(
            30,
            InboundAircraftTracker.predictInboundDelayMinutes(lateInboundArr, 45, scheduledDep, 0)
        )
        // Airline already posted 40m delay -> suppress smaller predicted delay
        assertNull(
            InboundAircraftTracker.predictInboundDelayMinutes(lateInboundArr, 45, scheduledDep, 40)
        )
        // Arrives 90m before scheduled dep + 45m turnaround = 45m early -> null
        val earlyInboundArr = scheduledDep - 90 * 60_000L
        assertNull(
            InboundAircraftTracker.predictInboundDelayMinutes(earlyInboundArr, 45, scheduledDep, 0)
        )
    }

    @Test
    fun digitalPdfRoutingPrefersRichTextAndFallsBackWhenShort() {
        assertFalse(TicketScanner.shouldPreferDigitalPdfText(null))
        assertFalse(TicketScanner.shouldPreferDigitalPdfText("   "))
        assertFalse(TicketScanner.shouldPreferDigitalPdfText("Page 1 of 2"))
        val rich = "Boarding Pass SQ 509 Bengaluru BLR to Singapore SIN Departure 20:00 Arrival 03:00 Seat 14A Terminal T2"
        assertTrue(TicketScanner.shouldPreferDigitalPdfText(rich))
    }
}
