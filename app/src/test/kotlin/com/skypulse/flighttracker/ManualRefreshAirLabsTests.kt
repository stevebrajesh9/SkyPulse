package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.DataProviderMode
import com.skypulse.flighttracker.core.telemetry.FlightTelemetryMerger
import com.skypulse.flighttracker.core.telemetry.FlightTelemetryService
import com.skypulse.flighttracker.feature.addflight.search.FlightFactory
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

class ManualRefreshAirLabsTests {

    @Before
    fun ensureDirectoriesLoaded() {
        if (!AirportDirectory.isLoaded) {
            val file = listOf(
                File("src/main/assets/airports.json"),
                File("app/src/main/assets/airports.json")
            ).first { it.isFile }
            file.inputStream().use { AirportDirectory.load(it) }
        }
        if (!AirlineDirectory.isLoaded) {
            val file = listOf(
                File("src/main/assets/airlines.json"),
                File("app/src/main/assets/airlines.json")
            ).first { it.isFile }
            file.inputStream().use { AirlineDirectory.load(it) }
        }
    }

    @Test
    fun manualRefresh_atTMinus12h_queriesAirLabsSchedulesAndPopulatesDetails() = runTest {
        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val flight = FlightFactory.create(
            flightNumber = "EK 569",
            origin = blr,
            destination = dxb,
            date = LocalDate.of(2027, 1, 1),
            departureLocal = LocalTime.of(4, 30),
            arrivalLocal = LocalTime.of(7, 10),
            seat = "14A",
            bookingRef = "EK99ZZ"
        )
        // 11h 47m before departure (outside default 3h live-tracking window)
        val nowMs = flight.departureEpochMs - (11 * 60 + 47) * 60_000L
        val requestedPaths = mutableListOf<String>()

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url
                requestedPaths.add(url.encodedPath)
                val body = if (url.encodedPath.contains("schedules")) {
                    """
                    {"response":[
                      {"flight_iata":"EK569","dep_iata":"BLR","arr_iata":"DXB","dep_time":"2026-12-31 04:30","arr_time":"2026-12-31 07:10","dep_terminal":"2","dep_gate":"OLD1","arr_terminal":"3","arr_baggage":"9","status":"landed"},
                      {"flight_iata":"EK569","dep_iata":"BLR","arr_iata":"DXB","dep_time":"2027-01-01 04:30","arr_time":"2027-01-01 07:10","dep_terminal":"2","dep_gate":"C5","arr_terminal":"3","arr_gate":"A11","arr_baggage":"5","aircraft_icao":"B77W","dep_delayed":15,"status":"scheduled"}
                    ]}
                    """.trimIndent()
                } else {
                    """{"response":[]}"""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val svc = FlightTelemetryService(client, nowMs = { nowMs })
        val settings = AppSettings(providerMode = DataProviderMode.AIRLABS, apiKey = "primary-test-key")

        // Background sync (manualRefresh = false) still respects 3h window and makes 0 calls
        val bgRes = svc.syncFlight(flight, settings, manualRefresh = false)
        assertFalse(bgRes.liveMatchFound)
        assertTrue(requestedPaths.isEmpty())

        // Manual refresh prioritizes AirLabs schedules, skips /flight (>2h before dep), matches 2027-01-01 ONLY
        val manualRes = svc.syncFlight(flight, settings, manualRefresh = true)
        assertTrue(manualRes.liveMatchFound)
        assertTrue(requestedPaths.any { it.contains("schedules") })
        assertFalse("Should not waste /flight call at T-12h", requestedPaths.any { it.endsWith("/flight") })
        assertEquals("2", manualRes.updatedFlight.terminal)
        assertEquals("C5", manualRes.updatedFlight.gate)
        assertEquals("3", manualRes.updatedFlight.arrivalTerminal)
        assertEquals("A11", manualRes.updatedFlight.arrivalGate)
        assertEquals("5", manualRes.updatedFlight.baggageBelt)
        assertEquals("B77W", manualRes.updatedFlight.aircraftType)
        assertEquals(15, manualRes.updatedFlight.delayMinutes)
        assertEquals("14A", manualRes.updatedFlight.seat)
        assertEquals("EK99ZZ", manualRes.updatedFlight.bookingRef)
        assertEquals(nowMs, manualRes.updatedFlight.lastUpdatedEpochMs)
    }

    @Test
    fun manualRefresh_afterLanding_queriesAirLabsSchedulesForSameDayLeg() = runTest {
        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val flight = FlightFactory.create(
            flightNumber = "EK 569",
            origin = blr,
            destination = dxb,
            date = LocalDate.of(2026, 12, 31),
            departureLocal = LocalTime.of(4, 30),
            arrivalLocal = LocalTime.of(7, 10)
        )
        // 8 hours after landing (outside default arr+1h live window)
        val nowMs = flight.arrivalEpochMs + 8 * 3_600_000L

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val body = if (chain.request().url.encodedPath.contains("schedules")) {
                    """
                    {"response":[
                      {"flight_iata":"EK569","dep_iata":"BLR","arr_iata":"DXB","dep_time":"2026-12-31 04:30","arr_time":"2026-12-31 07:10","dep_terminal":"2","dep_gate":"C5 C6","arr_terminal":"3","arr_baggage":"5","aircraft_icao":"B77W","status":"landed"}
                    ]}
                    """.trimIndent()
                } else {
                    """{"response":[]}"""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val svc = FlightTelemetryService(client, nowMs = { nowMs })
        val res = svc.syncFlight(
            flight,
            AppSettings(providerMode = DataProviderMode.AIRLABS, secondaryAirLabsApiKey = "backup-key-only"),
            manualRefresh = true
        )
        assertTrue(res.liveMatchFound)
        assertEquals("2", res.updatedFlight.terminal)
        assertEquals("C5 C6", res.updatedFlight.gate)
        assertEquals("3", res.updatedFlight.arrivalTerminal)
        assertEquals("5", res.updatedFlight.baggageBelt)
        assertEquals("B77W", res.updatedFlight.aircraftType)
    }

    @Test
    fun manualRefresh_futureFlightBeyondSchedules_fallsBackToRoutesAndReplacesEstimatedTimes() = runTest {
        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val flight = FlightFactory.create(
            flightNumber = "EK 569",
            origin = blr,
            destination = dxb,
            date = LocalDate.of(2027, 1, 5), // Tuesday
            departureLocal = LocalTime.of(9, 0),
            arrivalLocal = null
        ).copy(
            hasEstimatedTimes = true,
            dataSource = FlightTelemetryMerger.SOURCE_KEYLESS_ROUTE
        )
        // 5 days before departure
        val nowMs = flight.departureEpochMs - 5 * 24 * 3_600_000L

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url
                val body = if (url.encodedPath.contains("routes")) {
                    """
                    {"response":[
                      {"flight_iata":"EK569","dep_iata":"BLR","arr_iata":"DXB","dep_time":"04:30","arr_time":"07:10","dep_terminal":"2","arr_terminal":"3","aircraft_icao":"B77W","days":["mon","tue","wed","thu","fri","sat","sun"]}
                    ]}
                    """.trimIndent()
                } else {
                    """{"response":[]}"""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val svc = FlightTelemetryService(client, nowMs = { nowMs })
        val res = svc.syncFlight(
            flight,
            AppSettings(providerMode = DataProviderMode.AIRLABS, apiKey = "primary-key"),
            manualRefresh = true
        )
        assertTrue(res.liveMatchFound)
        assertEquals("2", res.updatedFlight.terminal)
        assertEquals("3", res.updatedFlight.arrivalTerminal)
        assertEquals("B77W", res.updatedFlight.aircraftType)
        assertFalse(res.updatedFlight.hasEstimatedTimes)
        assertEquals(FlightTelemetryMerger.SOURCE_AIRLABS, res.updatedFlight.dataSource)
        assertEquals("04:30", res.updatedFlight.formatDepartureTime(use24HourClock = true))
    }

    @Test
    fun manualRefresh_doesNotPolluteTomorrowFlightWithTodaysLiveGateOrBaggage_butBackfillsStaticTerminals() = runTest {
        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val tomorrowFlight = FlightFactory.create(
            flightNumber = "EK 569",
            origin = blr,
            destination = dxb,
            date = LocalDate.of(2027, 1, 1),
            departureLocal = LocalTime.of(4, 0), // stale time before schedule change to 04:30
            arrivalLocal = LocalTime.of(6, 40)
        )
        val nowMs = tomorrowFlight.departureEpochMs - 12 * 3_600_000L

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url
                val body = when {
                    url.encodedPath.contains("schedules") ->
                        // Only returns Dec 31 (today), NOT Jan 1 yet (>10h away)
                        """
                        {"response":[
                          {"flight_iata":"EK569","dep_iata":"BLR","arr_iata":"DXB","dep_time":"2026-12-31 04:30","arr_time":"2026-12-31 07:10","dep_terminal":"2","dep_gate":"WRONG_DAY","arr_terminal":"3","arr_baggage":"99","dep_delayed":45,"status":"landed"}
                        ]}
                        """.trimIndent()
                    url.encodedPath.contains("routes") ->
                        // Real AirLabs /routes format uses plural dep_terminals & arr_terminals arrays!
                        """
                        {"response":[
                          {"flight_iata":"EK569","dep_iata":"BLR","arr_iata":"DXB","dep_time":"04:30","arr_time":"07:10","dep_terminals":["2"],"arr_terminals":["3"],"aircraft_icao":"B77W","days":["mon","tue","wed","thu","fri","sat","sun"]}
                        ]}
                        """.trimIndent()
                    else -> """{"response":[]}"""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val svc = FlightTelemetryService(client, nowMs = { nowMs })
        val res = svc.syncFlight(
            tomorrowFlight,
            AppSettings(providerMode = DataProviderMode.AIRLABS, apiKey = "primary-key"),
            manualRefresh = true
        )
        assertTrue(res.liveMatchFound)
        // Populates static terminals, aircraft, and updated schedule times from /routes
        assertEquals("2", res.updatedFlight.terminal)
        assertEquals("3", res.updatedFlight.arrivalTerminal)
        assertEquals("B77W", res.updatedFlight.aircraftType)
        assertEquals("04:30", res.updatedFlight.formatDepartureTime(use24HourClock = true))
        assertEquals("07:10", res.updatedFlight.formatArrivalTime(use24HourClock = true))
        // NEVER copies yesterday's live gate, baggage belt, or delay onto tomorrow's flight
        assertEquals("", res.updatedFlight.gate)
        assertEquals("", res.updatedFlight.baggageBelt)
        assertEquals(0, res.updatedFlight.delayMinutes)
        assertTrue(res.message.contains("T2"))
        assertTrue(res.message.contains("Dep 04:30"))
    }

    @Test
    fun manualRefresh_backfillsStaticTerminalsFromSameRouteScheduleWhenRoutesOmitsThem() = runTest {
        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val tomorrowFlight = FlightFactory.create(
            flightNumber = "EK 569",
            origin = blr,
            destination = dxb,
            date = LocalDate.of(2027, 1, 1),
            departureLocal = LocalTime.of(4, 30),
            arrivalLocal = LocalTime.of(7, 10)
        )
        val nowMs = tomorrowFlight.departureEpochMs - 11 * 3_600_000L

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url
                val body = when {
                    url.encodedPath.contains("schedules") ->
                        """
                        {"response":[
                          {"flight_iata":"EK569","dep_iata":"BLR","arr_iata":"DXB","dep_time":"2026-12-31 04:30","arr_time":"2026-12-31 07:10","dep_terminal":"2","dep_gate":"C5 C6","arr_terminal":"3","arr_baggage":"5","status":"landed"}
                        ]}
                        """.trimIndent()
                    url.encodedPath.contains("routes") ->
                        // /routes omits terminals & aircraft completely
                        """
                        {"response":[
                          {"flight_iata":"EK569","dep_iata":"BLR","arr_iata":"DXB","dep_time":"04:30","arr_time":"07:10","days":["fri"]}
                        ]}
                        """.trimIndent()
                    else -> """{"response":[]}"""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val svc = FlightTelemetryService(client, nowMs = { nowMs })
        val res = svc.syncFlight(
            tomorrowFlight,
            AppSettings(providerMode = DataProviderMode.AIRLABS, apiKey = "primary-key"),
            manualRefresh = true
        )
        assertTrue(res.liveMatchFound)
        assertEquals("2", res.updatedFlight.terminal)
        assertEquals("3", res.updatedFlight.arrivalTerminal)
        assertEquals("", res.updatedFlight.gate)
        assertEquals("", res.updatedFlight.baggageBelt)
    }
}
