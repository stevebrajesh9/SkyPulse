package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.feature.widget.theme.WidgetMiniCardSpec
import com.skypulse.flighttracker.feature.widget.theme.WidgetThemeResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM coverage for the phase-aware Glance widget mini-card resolver shared by the
 * 2x2 / 4x2 / 4x3 layouts. Verifies card selection order, value sanitation (no "—"
 * placeholders), the seat fallback, and the hard 3-card cap.
 */
class WidgetMiniCardTests {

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
        id = "widget-test-flight",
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
    fun preDeparture_showsTerminalThenGate_seatOmittedWhenGatePresent() {
        val cards = WidgetThemeResolver.resolveWidgetMiniCards(
            flight(FlightStatus.SCHEDULED, terminal = "2", gate = "B14", seat = "14A")
        )
        assertEquals(listOf(WidgetMiniCardSpec.TERMINAL, WidgetMiniCardSpec.GATE), cards.map { it.spec })
        assertEquals("T2", cards[0].value)
        assertEquals("B14", cards[1].value)
    }

    @Test
    fun preDeparture_withoutTerminalOrGate_fallsBackToSeat() {
        val cards = WidgetThemeResolver.resolveWidgetMiniCards(
            flight(FlightStatus.BOARDING, seat = "14A")
        )
        assertEquals(listOf(WidgetMiniCardSpec.SEAT), cards.map { it.spec })
        assertEquals("14A", cards[0].value)
    }

    @Test
    fun airborne_showsEtaThenArrivalTerminalThenArrivalGate() {
        val cards = WidgetThemeResolver.resolveWidgetMiniCards(
            flight(FlightStatus.IN_FLIGHT, arrivalTerminal = "3", arrivalGate = "A12")
        )
        assertEquals(
            listOf(WidgetMiniCardSpec.ETA, WidgetMiniCardSpec.TERMINAL, WidgetMiniCardSpec.GATE),
            cards.map { it.spec }
        )
        assertTrue("ETA value must be a clock time, got '${cards[0].value}'", cards[0].value.matches(Regex("""\d{1,2}:\d{2}.*""")))
        assertEquals("T3", cards[1].value)
        assertEquals("A12", cards[2].value)
    }

    @Test
    fun landed_showsBeltThenArrivalGateThenArrivalTerminal() {
        val cards = WidgetThemeResolver.resolveWidgetMiniCards(
            flight(FlightStatus.LANDED, baggageBelt = "7", arrivalGate = "A12", arrivalTerminal = "3")
        )
        assertEquals(
            listOf(WidgetMiniCardSpec.BELT, WidgetMiniCardSpec.GATE, WidgetMiniCardSpec.TERMINAL),
            cards.map { it.spec }
        )
        assertEquals("7", cards[0].value)
        assertEquals("A12", cards[1].value)
        assertEquals("T3", cards[2].value)
    }

    @Test
    fun cancelled_returnsEmptySoLayoutsFallBack() {
        val cards = WidgetThemeResolver.resolveWidgetMiniCards(
            flight(FlightStatus.CANCELLED, terminal = "2", gate = "B14", baggageBelt = "7")
        )
        assertTrue("Cancelled flights must render no mini-cards", cards.isEmpty())
    }

    @Test
    fun blankArrivalTerminal_isOmittedRatherThanShownAsPlaceholder() {
        val cards = WidgetThemeResolver.resolveWidgetMiniCards(
            flight(FlightStatus.IN_FLIGHT, arrivalTerminal = "", arrivalGate = "A12")
        )
        assertEquals(listOf(WidgetMiniCardSpec.ETA, WidgetMiniCardSpec.GATE), cards.map { it.spec })
        assertTrue(cards.none { it.value == "—" || it.value.isBlank() })
    }

    @Test
    fun neverExceedsThreeCards_evenWithExtraFields() {
        val cards = WidgetThemeResolver.resolveWidgetMiniCards(
            flight(
                FlightStatus.LANDED,
                baggageBelt = "7",
                arrivalGate = "A12",
                arrivalTerminal = "3",
                seat = "14A",
                gate = "B14"
            )
        )
        assertTrue("At most 3 mini-cards, got ${cards.size}", cards.size <= 3)
    }

    @Test
    fun pill2x1Height_matchesOneUiBatteryAspectRatioAcrossScaleFactors() {
        // One UI S26 Ultra gives third-party 2x1 widgets 201.6 x 103.88572 dp scaled by 5/6 -> 168 x 76.86 dp
        val scaledHeight = WidgetThemeResolver.resolve2x1PillHeightDp(201.6f, 103.88572f)
        assertEquals(92.2286f, scaledHeight, 0.05f)
        assertEquals(76.857f, scaledHeight * (5f / 6f), 0.05f)

        // Unscaled 1x native dimensions (168 x 86) match 76.86 dp directly
        val unscaledHeight = WidgetThemeResolver.resolve2x1PillHeightDp(168.0f, 86.0f)
        assertEquals(76.857f, unscaledHeight, 0.05f)

        // Short launcher cell clamps to available height without clipping
        assertEquals(50.0f, WidgetThemeResolver.resolve2x1PillHeightDp(110.0f, 50.0f), 0.01f)
    }
}