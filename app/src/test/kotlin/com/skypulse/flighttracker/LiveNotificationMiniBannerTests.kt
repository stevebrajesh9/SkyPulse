package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.feature.live.notification.LiveMiniBanner
import com.skypulse.flighttracker.feature.live.notification.LiveNotificationContentBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM coverage for the live-notification mini-banner info pills (Gate / Terminal /
 * Seat / Belt / ETA) and the <= 34-char sub-text line formatter that feeds `setSubText`.
 * Banner content is exercised through the public facade; the line formatter through the
 * same-module content builder.
 */
class LiveNotificationMiniBannerTests {

    private val blr = Airport(
        iata = "BLR", icao = "VOBL", name = "Kempegowda International Airport",
        city = "Bengaluru", country = "India", lat = 13.1986, lon = 77.7066, zoneId = "Asia/Kolkata"
    )
    private val dxb = Airport(
        iata = "DXB", icao = "OMDB", name = "Dubai International Airport",
        city = "Dubai", country = "United Arab Emirates", lat = 25.2532, lon = 55.3657, zoneId = "Asia/Dubai"
    )

    private fun flight(
        status: FlightStatus,
        terminal: String = "",
        gate: String = "",
        arrivalTerminal: String = "",
        arrivalGate: String = "",
        baggageBelt: String = "",
        seat: String = ""
    ): Flight = Flight(
        id = "banner-test-flight",
        flightNumber = "EK 569",
        airlineName = "Emirates",
        airlineCode = "EK",
        origin = blr,
        destination = dxb,
        departureEpochMs = 1_766_201_400_000L,
        arrivalEpochMs = 1_766_211_900_000L,
        terminal = terminal,
        gate = gate,
        arrivalTerminal = arrivalTerminal,
        arrivalGate = arrivalGate,
        baggageBelt = baggageBelt,
        seat = seat,
        status = status
    )

    @Test
    fun preDeparture_bannersShowGateAndTerminal() {
        val content = LiveFlightNotificationManager.buildNotificationContent(
            flight(FlightStatus.SCHEDULED, terminal = "2", gate = "B14", seat = "14A"),
            nowMs = 1_766_201_400_000L
        )
        assertEquals(
            listOf("Gate" to "B14", "Terminal" to "T2"),
            content.miniBanners.map { it.label to it.value }
        )
    }

    @Test
    fun preDeparture_withoutGateOrTerminal_fallsBackToSeat() {
        val content = LiveFlightNotificationManager.buildNotificationContent(
            flight(FlightStatus.BOARDING, seat = "14A"),
            nowMs = 1_766_201_400_000L
        )
        assertEquals(listOf("Seat" to "14A"), content.miniBanners.map { it.label to it.value })
    }

    @Test
    fun airborne_bannersShowEtaThenArrivalTerminalThenArrivalGate() {
        val content = LiveFlightNotificationManager.buildNotificationContent(
            flight(FlightStatus.IN_FLIGHT, arrivalTerminal = "3", arrivalGate = "A12"),
            nowMs = 1_766_206_000_000L
        )
        assertEquals(listOf("ETA", "Terminal", "Gate"), content.miniBanners.map { it.label })
        assertTrue("ETA value must be a clock time, got '${content.miniBanners[0].value}'", content.miniBanners[0].value.matches(Regex("""\d{1,2}:\d{2}.*""")))
        assertEquals("T3", content.miniBanners[1].value)
        assertEquals("A12", content.miniBanners[2].value)
    }

    @Test
    fun landed_bannersShowBeltThenArrivalGateThenArrivalTerminal() {
        val content = LiveFlightNotificationManager.buildNotificationContent(
            flight(FlightStatus.LANDED, baggageBelt = "7", arrivalGate = "A12", arrivalTerminal = "3"),
            nowMs = 1_766_212_200_000L
        )
        assertEquals(
            listOf("Belt" to "7", "Gate" to "A12", "Terminal" to "T3"),
            content.miniBanners.map { it.label to it.value }
        )
    }

    @Test
    fun cancelled_bannersAreEmpty() {
        val content = LiveFlightNotificationManager.buildNotificationContent(
            flight(FlightStatus.CANCELLED, terminal = "2", gate = "B14", baggageBelt = "7"),
            nowMs = 1_766_201_400_000L
        )
        assertTrue("Cancelled flights must render no mini-banners", content.miniBanners.isEmpty())
    }

    @Test
    fun formatBannerLine_joinsLabelValuePairsWithinLimit() {
        val line = LiveNotificationContentBuilder.formatBannerLine(
            listOf(LiveMiniBanner("Gate", "B14"), LiveMiniBanner("Terminal", "T2"))
        )
        assertEquals("Gate B14 · Terminal T2", line)
    }

    @Test
    fun formatBannerLine_dropsTrailingBannersUntilItFits34Chars() {
        val line = LiveNotificationContentBuilder.formatBannerLine(
            listOf(
                LiveMiniBanner("Gate", "B14"),
                LiveMiniBanner("Terminal", "T2"),
                LiveMiniBanner("Seat", "14A"),
                LiveMiniBanner("Belt", "7")
            )
        )
        // "Gate B14 · Terminal T2 · Seat 14A · Belt 7" is 42 chars (> 34) so the trailing
        // "Belt 7" is dropped, leaving a 33-char line that fits.
        assertEquals("Gate B14 · Terminal T2 · Seat 14A", line)
        assertTrue(line!!.length <= 34)
    }

    @Test
    fun formatBannerLine_emptyListReturnsNull() {
        assertNull(LiveNotificationContentBuilder.formatBannerLine(emptyList()))
    }

    @Test
    fun signature_changesWhenMiniBannersChange() {
        val sigA = LiveFlightNotificationManager.signature(
            flight(FlightStatus.SCHEDULED, gate = "B14", terminal = "2"),
            nowMs = 1_766_201_400_000L
        )
        val sigB = LiveFlightNotificationManager.signature(
            flight(FlightStatus.SCHEDULED, gate = "C20", terminal = "2"),
            nowMs = 1_766_201_400_000L
        )
        assertTrue("Signature must reflect mini-banner changes", LiveFlightNotificationManager.shouldNotify(sigA, sigB))
    }
}