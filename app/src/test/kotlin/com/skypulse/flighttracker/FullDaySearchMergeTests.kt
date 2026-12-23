package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.telemetry.FlightTelemetryService
import com.skypulse.flighttracker.core.telemetry.providers.FlightSearchCandidate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Deterministic JVM unit tests for v4.3.7 full-day `/schedules` + `/routes` merge,
 * resilient weekday parsing, free-key 50-row pagination, and airport-local date matching.
 */
class FullDaySearchMergeTests {

    private val sin = Airport("SIN", "WSSS", "Changi", "Singapore", "Singapore", 1.3644, 103.9915, "Asia/Singapore")
    private val blr = Airport("BLR", "VOBL", "Kempegowda", "Bengaluru", "India", 13.1986, 77.7066, "Asia/Kolkata")
    private val jfk = Airport("JFK", "KJFK", "John F. Kennedy", "New York", "USA", 40.6413, -73.7781, "America/New_York")
    private val lhr = Airport("LHR", "EGLL", "Heathrow", "London", "UK", 51.4700, -0.4543, "Europe/London")

    private val service = FlightTelemetryService()
    private val json = Json { ignoreUnknownKeys = true }

    private fun cand(
        num: String,
        dep: LocalTime,
        origin: Airport = sin,
        dest: Airport = blr,
        date: LocalDate = LocalDate.of(2026, 12, 25),
        gate: String = "",
        terminal: String = "",
        aircraft: String = "",
        csFlight: String = ""
    ) = FlightSearchCandidate(
        flightNumber = num,
        airlineCode = num.substringBefore(' '),
        airlineName = num.substringBefore(' '),
        origin = origin,
        destination = dest,
        date = date,
        departureLocal = dep,
        arrivalLocal = dep.plusHours(4),
        terminal = terminal,
        gate = gate,
        aircraftType = aircraft,
        csFlightIata = csFlight
    )

    @Test
    fun mergeScheduleAndRoutes_keepsAllFourFlightsInChronologicalOrder() {
        val tomorrow = LocalDate.of(2026, 12, 25)
        val liveSchedules = listOf(
            cand("SQ 508", LocalTime.of(7, 15), date = tomorrow, gate = "B4", terminal = "T2", aircraft = ""),
            cand("SQ 510", LocalTime.of(9, 30), date = tomorrow, gate = "A12", terminal = "T3", aircraft = "A359")
        )
        val routes = listOf(
            cand("SQ 508", LocalTime.of(7, 15), date = tomorrow, aircraft = "B78X"),
            cand("SQ 510", LocalTime.of(9, 30), date = tomorrow, aircraft = "A359"),
            cand("SQ 512", LocalTime.of(14, 20), date = tomorrow, aircraft = "A359"),
            cand("SQ 514", LocalTime.of(18, 45), date = tomorrow, aircraft = "B78X")
        )

        val merged = service.mergeScheduleAndRouteCandidates(liveSchedules, routes)

        assertEquals(4, merged.size)
        assertEquals(
            listOf("SQ 508", "SQ 510", "SQ 512", "SQ 514"),
            merged.map { it.flightNumber }
        )
        // Morning flight retains live gate/terminal AND backfills aircraftType from /routes
        assertEquals("B4", merged[0].gate)
        assertEquals("T2", merged[0].terminal)
        assertEquals("B78X", merged[0].aircraftType)
        // Afternoon/evening flights come from /routes
        assertEquals(LocalTime.of(14, 20), merged[2].departureLocal)
        assertEquals(LocalTime.of(18, 45), merged[3].departureLocal)
    }

    @Test
    fun mergeScheduleAndRoutes_deduplicatesWithinTwentyMinutesAndPreservesCodeshare() {
        val live = listOf(cand("SQ 510", LocalTime.of(9, 30), gate = "A5"))
        val routes = listOf(
            cand("AI 7510", LocalTime.of(9, 35), csFlight = "SQ510"),
            cand("SQ 512", LocalTime.of(15, 40))
        )

        val merged = service.mergeScheduleAndRouteCandidates(live, routes)

        assertEquals(2, merged.size)
        assertEquals("SQ 510", merged[0].flightNumber)
        assertEquals("A5", merged[0].gate)
        assertTrue(merged[0].codeshareFlights.contains("AI 7510"))
        assertEquals("SQ 512", merged[1].flightNumber)
    }

    @Test
    fun operatesOnDay_handlesStringDaysIntegerDaysAndOmitted() {
        // 2026-12-24 is Thursday (ISO value = 4), 2026-12-25 is Friday (ISO value = 5)
        val thursday = LocalDate.of(2026, 12, 24)
        val friday = LocalDate.of(2026, 12, 25)

        val strDays = json.parseToJsonElement("""{"days":["mon","thu"]}""").jsonObject
        assertTrue(service.operatesOnDay(strDays, thursday))
        assertFalse(service.operatesOnDay(strDays, friday))

        val intDays = json.parseToJsonElement("""{"days":[1,4]}""").jsonObject
        assertTrue(service.operatesOnDay(intDays, thursday))
        assertFalse(service.operatesOnDay(intDays, friday))

        val omittedDays = json.parseToJsonElement("""{"flight_iata":"SQ510"}""").jsonObject
        assertTrue(service.operatesOnDay(omittedDays, thursday))
        assertTrue(service.operatesOnDay(omittedDays, friday))

        val emptyDays = json.parseToJsonElement("""{"days":[]}""").jsonObject
        assertTrue(service.operatesOnDay(emptyDays, thursday))
    }

    @Test
    fun fetchPaginatedPages_fetchesSecondPageAndCapsAtThreePages() {
        val offsetsSeen = mutableListOf<Int>()
        val result = service.fetchPaginatedPages(maxPages = 3, pageSize = 50) { offset ->
            offsetsSeen.add(offset)
            when (offset) {
                0 -> (1..50).map { "m$it" } to true
                50 -> listOf("pm1", "pm2") to false
                else -> error("Should not fetch beyond page 2 when hasMore=false")
            }
        }
        assertEquals(listOf(0, 50), offsetsSeen)
        assertEquals(52, result.size)
        assertTrue(result.contains("pm1"))
        assertTrue(result.contains("pm2"))

        val cappedOffsets = mutableListOf<Int>()
        val capped = service.fetchPaginatedPages(maxPages = 3, pageSize = 50) { offset ->
            cappedOffsets.add(offset)
            (1..50).map { "row_${offset}_$it" } to true
        }
        assertEquals(listOf(0, 50, 100), cappedOffsets)
        assertEquals(150, capped.size)
    }

    @Test
    fun matchesAirportLocalDate_usesOriginLocalTimezoneNotUtc() {
        // 2026-12-25 00:30 SGT (+08:00) == 2026-12-24 16:30 UTC
        val sgEpoch = ZonedDateTime.of(2026, 12, 25, 0, 30, 0, 0, ZoneId.of("Asia/Singapore"))
            .toInstant().epochSecond
        val sgObj = json.parseToJsonElement("""{"dep_iata":"SIN","dep_time_ts":$sgEpoch}""").jsonObject
        assertTrue(service.matchesAirportLocalDate(sgObj, LocalDate.of(2026, 12, 25), sin))
        assertFalse(service.matchesAirportLocalDate(sgObj, LocalDate.of(2026, 12, 24), sin))

        // 2026-12-24 23:30 EST (-05:00) == 2026-12-25 04:30 UTC
        val nyEpoch = ZonedDateTime.of(2026, 12, 24, 23, 30, 0, 0, ZoneId.of("America/New_York"))
            .toInstant().epochSecond
        val nyObj = json.parseToJsonElement("""{"dep_iata":"JFK","dep_time_ts":$nyEpoch}""").jsonObject
        assertTrue(service.matchesAirportLocalDate(nyObj, LocalDate.of(2026, 12, 24), jfk))
        assertFalse(service.matchesAirportLocalDate(nyObj, LocalDate.of(2026, 12, 25), jfk))

        // String dep_time prefix always reflects airport local calendar date
        val strObj = json.parseToJsonElement("""{"dep_iata":"LHR","dep_time":"2026-12-25 15:40"}""").jsonObject
        assertTrue(service.matchesAirportLocalDate(strObj, LocalDate.of(2026, 12, 25), lhr))
        assertFalse(service.matchesAirportLocalDate(strObj, LocalDate.of(2026, 12, 24), lhr))
    }
}
