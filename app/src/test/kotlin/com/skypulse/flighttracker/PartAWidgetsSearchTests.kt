package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.feature.widget.theme.WidgetThemeResolver
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PartAWidgetsSearchTests {

    private val sin = Airport("SIN", "WSSS", "Changi Airport", "Singapore", "Singapore", 1.3644, 103.9915, "Asia/Singapore")
    private val blr = Airport("BLR", "VOBL", "Kempegowda International", "Bengaluru", "India", 13.1986, 77.7066, "Asia/Kolkata")
    private val mel = Airport("MEL", "YMML", "Melbourne Airport", "Melbourne", "Australia", -37.669, 144.841, "Australia/Melbourne")

    private val nowMs = 1_800_000_000_000L
    private val hourMs = 3_600_000L

    private fun sampleFlight(
        id: String,
        flightNumber: String,
        origin: Airport,
        dest: Airport,
        depOffsetHours: Long,
        durationHours: Long = 4L
    ): Flight = FlightClock.resolve(
        Flight(
            id = id,
            flightNumber = flightNumber,
            airlineName = "Singapore Airlines",
            airlineCode = "SQ",
            origin = origin,
            destination = dest,
            departureEpochMs = nowMs + depOffsetHours * hourMs,
            arrivalEpochMs = nowMs + (depOffsetHours + durationHours) * hourMs
        ),
        nowMs
    )

    @Test
    fun resolveWidgetFlight_prioritizesSelectedUpcomingFlight() {
        val earlier = sampleFlight("f1", "SQ 502", blr, sin, depOffsetHours = 6)
        val selected = sampleFlight("f2", "SQ 510", sin, blr, depOffsetHours = 24)
        val picked = WidgetThemeResolver.resolveWidgetFlight(listOf(earlier, selected), "f2", nowMs)
        assertEquals("f2", picked?.id)
    }

    @Test
    fun resolveWidgetFlight_prioritizesSelectedFlightLandedWithin12h() {
        val landedRecent = sampleFlight("f-landed", "SQ 503", sin, blr, depOffsetHours = -6, durationHours = 4)
        val upcoming = sampleFlight("f-next", "SQ 510", blr, mel, depOffsetHours = 48)
        val picked = WidgetThemeResolver.resolveWidgetFlight(listOf(landedRecent, upcoming), "f-landed", nowMs)
        assertEquals("f-landed", picked?.id)
    }

    @Test
    fun resolveWidgetFlight_fallsBackWhenSelectedIsStaleHistorical() {
        val stale = sampleFlight("f-old", "SQ 501", blr, sin, depOffsetHours = -48, durationHours = 4)
        val upcoming = sampleFlight("f-next", "SQ 510", sin, blr, depOffsetHours = 12)
        val picked = WidgetThemeResolver.resolveWidgetFlight(listOf(stale, upcoming), "f-old", nowMs)
        assertEquals("f-next", picked?.id)
    }

    @Test
    fun appSettings_jsonBackcompatWithoutSelectedFlightId() {
        val legacyJson = """{"useMetricUnits":false,"use24HourClock":true}"""
        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString<AppSettings>(legacyJson)
        assertEquals(null, decoded.selectedFlightId)
        assertEquals(false, decoded.useMetricUnits)
    }

    @Test
    fun airlineDirectory_searchAirlinesMatchesSingapore() {
        val matches = AirlineDirectory.searchAirlines("singa", limit = 4)
        assertTrue(matches.any { it.iata == "SQ" && it.name.contains("Singapore", ignoreCase = true) })
    }

    @Test
    fun airportDirectory_countryFlagEmojiMapsMajorCountriesAndFallback() {
        assertEquals("\uD83C\uDDF8\uD83C\uDDEC", AirportDirectory.countryFlagEmoji("Singapore"))
        assertEquals("\uD83C\uDDEE\uD83C\uDDF3", AirportDirectory.countryFlagEmoji("India"))
        assertEquals("\uD83C\uDDE6\uD83C\uDDFA", AirportDirectory.countryFlagEmoji("Australia"))
        assertEquals("\uD83C\uDF10", AirportDirectory.countryFlagEmoji(""))
    }

    @Test
    fun widget2x2PhaseLine_returnsActionableStrings() {
        val preDep = sampleFlight("p1", "SQ 510", sin, blr, depOffsetHours = 6)
        assertTrue(WidgetThemeResolver.buildCompact2x2PhaseLine(preDep).startsWith("Check-in · Until "))

        val inFlight = sampleFlight("p2", "SQ 511", blr, sin, depOffsetHours = -2, durationHours = 5)
        assertTrue(WidgetThemeResolver.buildCompact2x2PhaseLine(inFlight).startsWith("Lands "))

        val landed = sampleFlight("p3", "SQ 512", sin, blr, depOffsetHours = -6, durationHours = 4)
        assertNotNull(WidgetThemeResolver.buildCompact2x2PhaseLine(landed))
        assertTrue(WidgetThemeResolver.buildCompact2x2PhaseLine(landed).startsWith("Arrived "))
    }
}
