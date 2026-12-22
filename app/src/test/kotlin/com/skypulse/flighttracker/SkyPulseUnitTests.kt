package com.skypulse.flighttracker

import com.skypulse.flighttracker.config.AppConfig
import com.skypulse.flighttracker.data.AdsbDbMetadataProvider
import com.skypulse.flighttracker.data.AdsbFiProvider
import com.skypulse.flighttracker.data.AdsbLolProvider
import com.skypulse.flighttracker.data.AdsbLolRoutesetProvider
import com.skypulse.flighttracker.data.AirLabsOnboardingLogic
import com.skypulse.flighttracker.data.AirLabsQuotaSnapshot
import com.skypulse.flighttracker.data.AirlineDirectory
import com.skypulse.flighttracker.data.AirportDirectory
import com.skypulse.flighttracker.data.AppUpdateManager
import com.skypulse.flighttracker.data.AviationWeatherProvider
import com.skypulse.flighttracker.data.CalendarFlightScanner
import com.skypulse.flighttracker.data.FlightArcGeometry
import com.skypulse.flighttracker.data.FlightCsvExporter
import com.skypulse.flighttracker.data.FlightCsvImporter
import com.skypulse.flighttracker.data.FlightFactory
import com.skypulse.flighttracker.data.FlightQueryParser
import com.skypulse.flighttracker.data.FlightRepository
import com.skypulse.flighttracker.data.FlightShareCodec
import com.skypulse.flighttracker.data.FlightTelemetryService
import com.skypulse.flighttracker.data.HexDbMetadataProvider
import com.skypulse.flighttracker.data.HttpFetcher
import com.skypulse.flighttracker.data.HttpResponseData
import com.skypulse.flighttracker.data.InMemorySecretStore
import com.skypulse.flighttracker.data.MultiFlightTicketParser
import com.skypulse.flighttracker.data.OkHttpFetcher
import com.skypulse.flighttracker.data.OpenSkyAdsBProvider
import com.skypulse.flighttracker.data.ParsedFlightLeg
import com.skypulse.flighttracker.data.ParsedFlightQuery
import com.skypulse.flighttracker.data.UpdateManifest
import com.skypulse.flighttracker.data.WorldLandDirectory
import com.skypulse.flighttracker.data.parseAdsbExchangeV2
import com.skypulse.flighttracker.live.FlightLiveScheduler
import com.skypulse.flighttracker.live.LiveFlightNotificationManager
import com.skypulse.flighttracker.live.NotificationPhase
import com.skypulse.flighttracker.live.TelemetryPollPolicy
import com.skypulse.flighttracker.model.AircraftMetadata
import com.skypulse.flighttracker.model.AirportWeather
import com.skypulse.flighttracker.model.AppSettings
import com.skypulse.flighttracker.model.DataProviderMode
import com.skypulse.flighttracker.model.FlightClock
import com.skypulse.flighttracker.model.FlightStatus
import com.skypulse.flighttracker.model.LiveFix
import com.skypulse.flighttracker.model.ThemeMode
import com.skypulse.flighttracker.model.formatTerminalShort
import com.skypulse.flighttracker.ticket.TicketTextExtractor
import com.skypulse.flighttracker.ui.ColdStartAnimationGuard
import com.skypulse.flighttracker.ui.components.AirLabsWebViewCleaner
import com.skypulse.flighttracker.ui.components.DisplayCornerRadii
import com.skypulse.flighttracker.ui.components.computeAdaptiveDisplayCornerRadii
import com.skypulse.flighttracker.ui.components.purgeAirLabsWebViewSession
import com.skypulse.flighttracker.ui.theme.SkyPulseMotionSpec
import com.skypulse.flighttracker.ui.theme.computeSkyPulseLayoutMetrics
import com.skypulse.flighttracker.ui.theme.pullToMapOffset
import com.skypulse.flighttracker.ui.widget.WidgetFormFactor
import com.skypulse.flighttracker.ui.widget.WidgetTheme
import com.skypulse.flighttracker.ui.widget.WidgetThemeResolver
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.abs

class SkyPulseUnitTests {

    @get:Rule
    val tempFolder = TemporaryFolder()

    companion object {
        @JvmStatic
        @BeforeClass
        fun loadBundledAirports() {
            val candidates = listOf(
                File("src/main/assets/airports.json"),
                File("app/src/main/assets/airports.json")
            )
            val file = candidates.firstOrNull { it.exists() }
                ?: error("Could not find bundled airports.json for tests")
            file.inputStream().use { AirportDirectory.load(it) }
            file.inputStream().use { AirlineDirectory.loadAirportIcaoMap(it) }

            val airlineCandidates = listOf(
                File("src/main/assets/airlines.json"),
                File("app/src/main/assets/airlines.json")
            )
            val airlinesFile = airlineCandidates.firstOrNull { it.exists() }
                ?: error("Could not find bundled airlines.json for tests")
            airlinesFile.inputStream().use { AirlineDirectory.load(it) }
        }
    }

    // ------------------------------------------------------------------ Airports & Geometry

    @Test
    fun airportDirectory_loadsWorldwideAndIndianAirports() {
        assertTrue("Expected >7000 airports, got ${AirportDirectory.size}", AirportDirectory.size > 7000)
        for (code in listOf("LHR", "JFK", "SIN", "BLR", "DEL", "AMD", "PNQ", "GOI", "TRV", "SYD", "LAX")) {
            assertNotNull("Expected airport $code to be present", AirportDirectory.findByIata(code))
        }
        assertNull(AirportDirectory.findByIata("ZZZ"))
    }

    @Test
    fun greatCircleDistanceAndCallsignConversion_areAccurate() {
        val lhr = AirportDirectory.findByIata("LHR")!!
        val jfk = AirportDirectory.findByIata("JFK")!!
        val km = AirportDirectory.distanceKm(lhr, jfk)
        assertTrue("Expected ~5540 km for LHR-JFK, got $km", km in 5450.0..5650.0)

        assertEquals("BAW117", AirportDirectory.toIcaoCallsign("BA 117"))
        assertEquals("SIA322", AirportDirectory.toIcaoCallsign("SQ322"))
        assertEquals("IGO502", AirportDirectory.toIcaoCallsign("6E 502"))
    }

    @Test
    fun greatCirclePath_unwrapsAcrossInternationalDateLine() {
        val syd = AirportDirectory.findByIata("SYD")!! // +151°
        val lax = AirportDirectory.findByIata("LAX")!! // -118°
        val path = AirportDirectory.greatCirclePath(syd, lax, 48)
        assertEquals(49, path.size)
        for (i in 1 until path.size) {
            val deltaLon = abs(path[i].second - path[i - 1].second)
            assertTrue("Date-line jump detected: deltaLon=$deltaLon", deltaLon < 20.0)
        }
    }

    @Test
    fun worldLandDirectory_loadsCoastlinesWithConformalMercatorScale() {
        val candidates = listOf(
            File("src/main/assets/world_land.json"),
            File("app/src/main/assets/world_land.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not find bundled world_land.json for tests")
        file.inputStream().use { WorldLandDirectory.load(it) }

        assertTrue("Expected >100 land polygons, got ${WorldLandDirectory.landPolygons.size}", WorldLandDirectory.landPolygons.size > 100)
        // At the equator, 1 degree of longitude and 1 degree of latitude must map to identical Mercator distances (1:1 conformal).
        val dx = abs(WorldLandDirectory.lonToMercatorX(1.0) - WorldLandDirectory.lonToMercatorX(0.0))
        val dy = abs(WorldLandDirectory.latToMercatorY(1.0) - WorldLandDirectory.latToMercatorY(0.0))
        assertTrue("Expected 1:1 conformal Mercator scale at equator, dx=$dx dy=$dy", abs(dx - dy) < 0.0002f)
    }

    // ------------------------------------------------------------------ Ticket Parsing (BCBP & OCR)

    @Test
    fun parseIataBcbpBoardingPass_extractsFlightRouteSeatAndPnr() {
        val sampleBcbp = "M1SMITH/ALEX          ESKYP9X LHRJFKBA 0117 351Y014A0023 100"
        val today = LocalDate.of(2026, 12, 17)
        val result = TicketTextExtractor.parseIataBcbp(sampleBcbp, today = today)

        assertNotNull(result)
        assertEquals("BA 117", result!!.flightNumber)
        assertEquals("LHR", result.originIata)
        assertEquals("JFK", result.destinationIata)
        assertEquals(LocalDate.of(2026, 12, 17), result.flightDate)
        assertEquals("14A", result.seat)
        assertEquals("SKYP9X", result.bookingRef)
        assertTrue(result.parsedFromBarcode)
    }

    @Test
    fun parseIataBcbp_resolvesJanuaryDateInDecemberToNextYear() {
        // Day 005 = Jan 5. When scanned on Dec 20, 2026, it must resolve to 2027-01-05, not 2026-01-05.
        val sampleBcbp = "M1SMITH/ALEX          ESKYP9X SINLHRSQ 0322 005Y019K0023 100"
        val result = TicketTextExtractor.parseIataBcbp(sampleBcbp, today = LocalDate.of(2026, 12, 20))
        assertNotNull(result)
        assertEquals(LocalDate.of(2027, 1, 5), result!!.flightDate)
    }

    @Test
    fun extractFromOcrText_ignoresAircraftAndStopwords() {
        val sampleTicketText = """
            SINGAPORE AIRLINES E-TICKET RECEIPT FOR THE NEW DAY
            Booking Reference: SGP26U
            Flight: SQ 322    Aircraft: A350
            Route: SIN -> LHR
            Date: 21 DEC 2026
            Seat: 19K
        """.trimIndent()

        val result = TicketTextExtractor.extractFromOcrText(sampleTicketText, today = LocalDate.of(2026, 12, 17))

        assertEquals("SQ 322", result.flightNumber)
        assertEquals("SIN", result.originIata)
        assertEquals("LHR", result.destinationIata)
        assertEquals(LocalDate.of(2026, 12, 21), result.flightDate)
        assertEquals("19K", result.seat)
        assertEquals("SGP26U", result.bookingRef)
    }

    // ------------------------------------------------------------------ FlightFactory & FlightClock

    @Test
    fun flightFactory_createsScheduledFlightWithRealTimeZones() {
        val sin = AirportDirectory.findByIata("SIN")!!
        val lhr = AirportDirectory.findByIata("LHR")!!
        val depDate = LocalDate.of(2027, 1, 15)
        val created = FlightFactory.create(
            flightNumber = "sq0322",
            origin = sin,
            destination = lhr,
            date = depDate,
            departureLocal = LocalTime.of(23, 45),
            arrivalLocal = LocalTime.of(5, 55)
        )
        assertEquals("SQ 322", created.flightNumber)
        assertEquals("Singapore Airlines", created.airlineName)
        // SIN->LHR is ~14h 10m (850 min) across +8 -> 0 UTC
        assertTrue("Expected ~850m duration, got ${created.durationMinutes}", created.durationMinutes in 820..880)

        // Far before departure -> SCHEDULED, 0% progress, 0 ft
        val before = FlightClock.resolve(created, created.departureEpochMs - 24 * 3_600_000L)
        assertEquals(FlightStatus.SCHEDULED, before.status)
        assertEquals(0, before.progressPercent)
        assertEquals(0, before.altitudeFeet)
        assertFalse(before.isPast)

        // 20 min before departure -> BOARDING
        val boarding = FlightClock.resolve(created, created.departureEpochMs - 20 * 60_000L)
        assertEquals(FlightStatus.BOARDING, boarding.status)

        // Mid-flight -> IN_FLIGHT ~46% (paced at 92% of real elapsed schedule)
        val mid = FlightClock.resolve(created, (created.departureEpochMs + created.arrivalEpochMs) / 2)
        assertEquals(FlightStatus.IN_FLIGHT, mid.status)
        assertTrue("Expected ~46% conservative progress, got ${mid.progressPercent}", mid.progressPercent in 43..48)

        // After arrival -> LANDED & isPast
        val after = FlightClock.resolve(created, created.arrivalEpochMs + 60_000L)
        assertEquals(FlightStatus.LANDED, after.status)
        assertEquals(100, after.progressPercent)
        assertTrue(after.isPast)
    }

    @Test
    fun flightClock_usesFreshLiveFixAndIgnoresStaleOne() {
        val lhr = AirportDirectory.findByIata("LHR")!!
        val jfk = AirportDirectory.findByIata("JFK")!!
        val baseNow = Instant.parse("2026-12-17T12:00:00Z").toEpochMilli()
        val flight = FlightFactory.create(
            flightNumber = "BA 117",
            origin = lhr,
            destination = jfk,
            date = LocalDate.of(2026, 12, 17),
            departureLocal = LocalTime.of(10, 0),
            arrivalLocal = LocalTime.of(13, 0)
        )

        val fresh = flight.copy(live = LiveFix(50.0, -30.0, 36000, 490, onGround = false, progressPercent = 63, atEpochMs = baseNow - 60_000L))
        val resolvedFresh = FlightClock.resolve(fresh, baseNow)
        assertEquals(63, resolvedFresh.progressPercent)
        assertEquals(36000, resolvedFresh.altitudeFeet)
        assertEquals(490, resolvedFresh.speedKnots)

        val stale = flight.copy(live = LiveFix(50.0, -30.0, 36000, 490, onGround = false, progressPercent = 63, atEpochMs = baseNow - 30 * 60_000L))
        val resolvedStale = FlightClock.resolve(stale, baseNow)
        assertEquals(0, resolvedStale.altitudeFeet)
    }

    @Test
    fun flightClock_conservativeTimePacingAndForwardLiveAdvance() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val flight = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2026, 12, 18), LocalTime.of(10, 0), LocalTime.of(15, 0))
        val dep = flight.departureEpochMs
        val arr = flight.arrivalEpochMs

        // 1) Right before arrival without live fix: conservative 92% pacing stays below 100% (~91%)
        val almostThere = FlightClock.resolve(flight, arr - 60_000L)
        assertTrue(
            "Expected conservative progress in 88..${FlightClock.MAX_ESTIMATED_PROGRESS}, got ${almostThere.progressPercent}",
            almostThere.progressPercent in 88..FlightClock.MAX_ESTIMATED_PROGRESS
        )
        assertFalse(almostThere.isPast)

        // 2) Live fix at 40% (30 min into BLR->SIN 2h30m flight) -> advances smoothly at 92% of remaining rate
        val fixTime = dep + 30 * 60_000L
        val withFix = flight.copy(live = LiveFix(12.0, 82.0, 37000, 480, onGround = false, progressPercent = 40, atEpochMs = fixTime))
        val atFix = FlightClock.resolve(withFix, fixTime)
        assertEquals(40, atFix.progressPercent)
        assertEquals(0.0, atFix.liveAdvanceFraction, 1e-6)

        val oneHourLater = FlightClock.resolve(withFix, fixTime + 60 * 60_000L)
        assertTrue("Expected dead-reckoned progress > 40, got ${oneHourLater.progressPercent}", oneHourLater.progressPercent in 60..75)
        assertTrue("Expected positive liveAdvanceFraction", oneHourLater.liveAdvanceFraction > 0.4)
    }

    // ------------------------------------------------------------------ Repository safety & stats

    @Test
    fun repository_deletingAllFlightsDoesNotReseedDemoOnRestart() = runTest {
        val dir = tempFolder.newFolder("repo_empty")
        val secrets = InMemorySecretStore()
        val now = Instant.parse("2026-12-17T12:00:00Z").toEpochMilli()

        val repo1 = FlightRepository(dir, secrets, seedDemoOnFirstLaunch = true) { now }
        repo1.initialize()
        assertTrue("Debug first launch should seed demo flights", repo1.flights.value.isNotEmpty())

        for (f in repo1.flights.value) {
            repo1.deleteFlight(f.id)
        }
        assertTrue(repo1.flights.value.isEmpty())

        // Simulate app restart
        val repo2 = FlightRepository(dir, secrets, seedDemoOnFirstLaunch = true) { now }
        repo2.initialize()
        assertTrue("Empty user list must stay empty after restart", repo2.flights.value.isEmpty())
    }

    @Test
    fun repository_releaseFirstLaunchStartsCleanlyEmpty() = runTest {
        val dir = tempFolder.newFolder("repo_release_empty")
        val repo = FlightRepository(dir, InMemorySecretStore(), seedDemoOnFirstLaunch = false)
        repo.initialize()
        assertTrue("Release first launch must have zero pre-added flights", repo.flights.value.isEmpty())
    }

    @Test
    fun repository_corruptFileIsBackedUpNotSilentlyReplacedWithDemo() = runTest {
        val dir = tempFolder.newFolder("repo_corrupt")
        File(dir, "skypulse_flights_v2.json").writeText("{not valid json!!!")
        val repo = FlightRepository(dir, InMemorySecretStore()) { 123456L }
        repo.initialize()

        assertTrue(repo.flights.value.isEmpty())
        assertTrue(File(dir, "skypulse_flights_v2.json.corrupt-123456").exists())
        assertNotNull(repo.notice.value)
    }

    @Test
    fun repository_apiKeyStoredInSecretStoreOnlyNeverInJson() = runTest {
        val dir = tempFolder.newFolder("repo_secret")
        val secrets = InMemorySecretStore()
        val repo = FlightRepository(dir, secrets)
        repo.initialize()

        repo.updateSettings(AppSettings(providerMode = DataProviderMode.AIRLABS, apiKey = "super-secret-free-key"))
        val rawSettingsJson = File(dir, "skypulse_settings_v2.json").readText()
        assertFalse("API key must never be written to plain JSON", rawSettingsJson.contains("super-secret-free-key"))
        assertEquals("super-secret-free-key", secrets.read())

        val repo2 = FlightRepository(dir, secrets)
        repo2.initialize()
        assertEquals("super-secret-free-key", repo2.settings.value.apiKey)
    }

    @Test
    fun repository_autoSeedsDefaultApiKeyOnceAndRespectsUserOverride() = runTest {
        val dir = tempFolder.newFolder("repo_autoseed")
        val secrets = InMemorySecretStore()
        val repo1 = FlightRepository(dir, secrets, defaultApiKey = "seeded-airlabs-key")
        repo1.initialize()

        assertEquals(DataProviderMode.AIRLABS, repo1.settings.value.providerMode)
        assertEquals("seeded-airlabs-key", repo1.settings.value.apiKey)
        assertEquals("seeded-airlabs-key", secrets.read())
        assertFalse(File(dir, "skypulse_settings_v2.json").readText().contains("seeded-airlabs-key"))

        // If user switches back to OpenSky and clears the key, restart must NOT re-seed it
        repo1.updateSettings(repo1.settings.value.copy(providerMode = DataProviderMode.OPENSKY, apiKey = ""))
        val repo2 = FlightRepository(dir, secrets, defaultApiKey = "seeded-airlabs-key")
        repo2.initialize()
        assertEquals(DataProviderMode.OPENSKY, repo2.settings.value.providerMode)
        assertEquals("", repo2.settings.value.apiKey)
    }

    @Test
    fun repository_concurrentAddsAndUndoPreserveAllFlights() = runTest {
        val dir = tempFolder.newFolder("repo_concurrent")
        val repo = FlightRepository(dir, InMemorySecretStore())
        repo.initialize()
        val initialCount = repo.flights.value.size
        val sin = AirportDirectory.findByIata("SIN")!!
        val lhr = AirportDirectory.findByIata("LHR")!!

        val jobs = (1..10).map { i ->
            async {
                repo.addFlight(
                    FlightFactory.create("SQ $i", sin, lhr, LocalDate.of(2027, 2, i), LocalTime.of(10, 0), null)
                )
            }
        }
        jobs.awaitAll()
        assertEquals(initialCount + 10, repo.flights.value.size)

        val target = repo.flights.value.first()
        val removed = repo.deleteFlight(target.id)
        assertNotNull(removed)
        assertEquals(initialCount + 9, repo.flights.value.size)

        repo.restoreFlight(removed!!.first, removed.second)
        assertEquals(initialCount + 10, repo.flights.value.size)
    }

    @Test
    fun passportStats_countsCompletedFlightsOnly() {
        val lhr = AirportDirectory.findByIata("LHR")!!
        val jfk = AirportDirectory.findByIata("JFK")!!
        val past = FlightFactory.create("BA 117", lhr, jfk, LocalDate.of(2025, 1, 1), LocalTime.of(10, 0), LocalTime.of(13, 0))
        val stats = FlightRepository.computePassportStats(completed = listOf(past), upcomingCount = 3)
        assertEquals(1, stats.totalFlights)
        assertEquals(3, stats.upcomingFlights)
        assertTrue(stats.totalDistanceKm in 5450.0..5650.0)
    }

    // ------------------------------------------------------------------ Telemetry Service

    @Test
    fun telemetryService_skipsNetworkOutsideTrackingWindowAndParsesOpenSky() = runTest {
        val lhr = AirportDirectory.findByIata("LHR")!!
        val jfk = AirportDirectory.findByIata("JFK")!!
        val flight = FlightFactory.create("BA 117", lhr, jfk, LocalDate.of(2026, 12, 17), LocalTime.of(14, 0), LocalTime.of(17, 0))
        val midNow = (flight.departureEpochMs + flight.arrivalEpochMs) / 2

        var requestsMade = 0
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                requestsMade++
                val body = """
                    {"time":1700000000,"states":[
                      ["40093e","BAW117  ","United Kingdom",1700000000,1700000000,-35.0,51.0,11000.0,false,250.0,270.0,0.0,null,11200.0,null,false,0]
                    ]}
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        // 1) Far future -> zero network requests made (quota saved)
        val futureSvc = FlightTelemetryService(
            mockClient,
            nowMs = { flight.departureEpochMs - 24 * 3_600_000L },
            adsbProviders = listOf(OpenSkyAdsBProvider(OkHttpFetcher(mockClient)))
        )
        val skipped = futureSvc.syncFlight(flight, AppSettings(providerMode = DataProviderMode.OPENSKY))
        assertFalse(skipped.liveMatchFound)
        assertEquals(0, requestsMade)

        // 2) Inside window -> parses OpenSky match accurately
        val activeSvc = FlightTelemetryService(
            mockClient,
            nowMs = { midNow },
            adsbProviders = listOf(OpenSkyAdsBProvider(OkHttpFetcher(mockClient)))
        )
        val synced = activeSvc.syncFlight(flight, AppSettings(providerMode = DataProviderMode.OPENSKY))
        assertTrue(synced.liveMatchFound)
        assertEquals(1, requestsMade)
        val syncedLive = synced.updatedFlight.live
        assertNotNull(syncedLive)
        assertTrue(syncedLive!!.altitudeFeet in 36000..37500)
        assertTrue(syncedLive.speedKnots in 480..495)
    }

    @Test
    fun telemetryService_handlesOpenSky429AndAirLabsErrorsGracefully() = runTest {
        val lhr = AirportDirectory.findByIata("LHR")!!
        val jfk = AirportDirectory.findByIata("JFK")!!
        val flight = FlightFactory.create("BA 117", lhr, jfk, LocalDate.of(2026, 12, 17), LocalTime.of(14, 0), LocalTime.of(17, 0))
        val midNow = (flight.departureEpochMs + flight.arrivalEpochMs) / 2

        var openSkyCalls = 0
        val client429 = OkHttpClient.Builder()
            .addInterceptor { chain ->
                openSkyCalls++
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(429)
                    .message("Too Many Requests")
                    .header("X-Rate-Limit-Retry-After-Seconds", "600")
                    .body("".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()

        val svc = FlightTelemetryService(
            client429,
            nowMs = { midNow },
            adsbProviders = listOf(OpenSkyAdsBProvider(OkHttpFetcher(client429)))
        )
        val first = svc.syncFlight(flight, AppSettings(providerMode = DataProviderMode.OPENSKY))
        assertFalse(first.liveMatchFound)
        assertTrue(first.message.contains("rate limit", ignoreCase = true))

        // Second call during backoff must not hit the network
        val second = svc.syncFlight(flight, AppSettings(providerMode = DataProviderMode.OPENSKY))
        assertFalse(second.liveMatchFound)
        assertEquals(1, openSkyCalls)

        // AirLabs 200 payload test
        val airLabsClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val body = """
                    {"response":{"dep_terminal":"5","dep_gate":"B36","arr_baggage":"4","delayed":20,"status":"en-route","lat":51.0,"lng":-35.0,"alt":10972,"speed":900,"reg_number":"G-STBN"}}
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        val airLabsSvc = FlightTelemetryService(airLabsClient, nowMs = { midNow })
        val airLabsRes = airLabsSvc.syncFlight(flight, AppSettings(providerMode = DataProviderMode.AIRLABS, apiKey = "free-key"))
        assertTrue(airLabsRes.liveMatchFound)
        assertEquals("B36", airLabsRes.updatedFlight.gate)
        assertEquals(20, airLabsRes.updatedFlight.delayMinutes)
        assertEquals("G-STBN", airLabsRes.updatedFlight.tailNumber)
        assertNotNull(airLabsRes.updatedFlight.live)
    }

    @Test
    fun telemetryService_searchByRouteParsesAirLabsSchedules() = runTest {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val body = """
                    {"response":[
                      {"flight_iata":"SQ509","airline_iata":"SQ","dep_iata":"BLR","arr_iata":"SIN","dep_time":"2026-12-18 11:50","arr_time":"2026-12-18 19:05","dep_terminal":"2","dep_gate":"C4","duration":285,"status":"scheduled"},
                      {"flight_iata":"6E1457","airline_iata":"6E","dep_iata":"BLR","arr_iata":"SIN","dep_time":"2026-12-18 10:20","arr_time":"2026-12-18 17:45","duration":295,"status":"scheduled"}
                    ]}
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val svc = FlightTelemetryService(mockClient)
        val result = svc.searchByRoute(blr, sin, LocalDate.of(2026, 12, 18), apiKey = "test-key")
        assertTrue(result.isSuccess)
        val flights = result.getOrThrow()
        assertEquals(2, flights.size)
        // Sorted by departure time: 6E 1457 (10:20) then SQ 509 (11:50)
        assertEquals("6E 1457", flights[0].flightNumber)
        assertEquals("SQ 509", flights[1].flightNumber)
        assertEquals("C4", flights[1].gate)
        assertEquals(LocalTime.of(11, 50), flights[1].departureLocal)
    }

    @Test
    fun liveSchedulerAndPollPolicy_triggerAtThreeHoursAndScaleWithPhase() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val flight = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2026, 12, 18), LocalTime.of(11, 50), LocalTime.of(19, 5))
        val dep = flight.departureEpochMs
        val arr = flight.arrivalEpochMs

        // 5h before departure -> scheduled for T-3h, not immediate
        val before = FlightLiveScheduler.computeNextTrigger(listOf(flight), dep - 5 * 3_600_000L)
        assertNotNull(before)
        assertEquals(dep - 3 * 3_600_000L, before!!.triggerAtMs)
        assertFalse(before.startImmediately)
        assertNull(TelemetryPollPolicy.cadenceFor(flight, dep - 5 * 3_600_000L))

        // 2h before departure -> startImmediately = true, 30m AirLabs cadence
        val preBoard = FlightLiveScheduler.computeNextTrigger(listOf(flight), dep - 2 * 3_600_000L)
        assertTrue(preBoard!!.startImmediately)
        assertEquals(30 * 60_000L, TelemetryPollPolicy.cadenceFor(flight, dep - 2 * 3_600_000L)!!.airLabsIntervalMs)

        // 30m before departure -> 15m boarding cadence
        assertEquals(15 * 60_000L, TelemetryPollPolicy.cadenceFor(flight, dep - 30 * 60_000L)!!.airLabsIntervalMs)

        // Mid-cruise -> 60m AirLabs + 10m free OpenSky ADS-B
        val cruise = TelemetryPollPolicy.cadenceFor(flight, (dep + arr) / 2)!!
        assertEquals(60 * 60_000L, cruise.airLabsIntervalMs)
        assertEquals(10 * 60_000L, cruise.freeRadarIntervalMs)

        // Final 20m approach -> 15m AirLabs cadence
        assertEquals(15 * 60_000L, TelemetryPollPolicy.cadenceFor(flight, arr - 20 * 60_000L)!!.airLabsIntervalMs)
    }

    @Test
    fun flight_boardingTime_defaultsTo45MinBeforeEffectiveDepartureAndRespectsDelayAndOverride() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val flight = FlightFactory.create(
            flightNumber = "SQ 509",
            origin = blr,
            destination = sin,
            date = LocalDate.of(2026, 12, 18),
            departureLocal = LocalTime.of(15, 0),
            arrivalLocal = LocalTime.of(22, 15)
        )
        assertFalse(flight.hasExplicitBoardingTime)
        assertEquals("14:15", flight.boardingTime)

        // Delay of 30m shifts derived boarding time by 30m
        val delayed = flight.copy(delayMinutes = 30)
        assertEquals("14:45", delayed.boardingTime)

        // Explicit boarding pass time overrides derived calculation
        val overridden = delayed.copy(boardingTimeOverride = "14:30")
        assertTrue(overridden.hasExplicitBoardingTime)
        assertEquals("14:30", overridden.boardingTime)
    }

    @Test
    fun ticketTextExtractor_extractsBoardingTimeFromOcrFormats() {
        assertEquals("14:20", TicketTextExtractor.extractBoardingTime("GATE C4\nBOARDING TIME: 14:20\nSEAT 12A"))
        assertEquals("14:20", TicketTextExtractor.extractBoardingTime("Boarding 2:20 PM at Gate 5"))
        assertEquals("08:35", TicketTextExtractor.extractBoardingTime("BRD 0835 HRS\nFLIGHT SQ 509"))

        // Must not false-match on "BOARDING PASS" / "BOARDING GROUP" / year 2026
        assertNull(TicketTextExtractor.extractBoardingTime("BOARDING PASS\n2026\nBOARDING GROUP 2"))
    }

    @Test
    fun telemetryService_airLabsSyncParsesArrivalGateAndBaggage() = runTest {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val flight = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2026, 12, 18), LocalTime.of(11, 50), LocalTime.of(19, 5))
        val midNow = (flight.departureEpochMs + flight.arrivalEpochMs) / 2

        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val body = """
                    {"response":{
                      "flight_iata":"SQ509",
                      "dep_terminal":"2",
                      "dep_gate":"C4",
                      "arr_terminal":"3",
                      "arr_gate":"A12",
                      "arr_baggage":"42",
                      "aircraft_icao":"B78X",
                      "reg_number":"9V-SCA",
                      "status":"en-route",
                      "lat":8.5,
                      "lng":90.2,
                      "alt":11200.0,
                      "speed":890.0
                    }}
                """.trimIndent()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val svc = FlightTelemetryService(mockClient, nowMs = { midNow })
        val result = svc.syncFlight(flight, AppSettings(providerMode = DataProviderMode.AIRLABS, apiKey = "test-key"))
        assertTrue(result.liveMatchFound)
        assertEquals("2", result.updatedFlight.terminal)
        assertEquals("C4", result.updatedFlight.gate)
        assertEquals("3", result.updatedFlight.arrivalTerminal)
        assertEquals("A12", result.updatedFlight.arrivalGate)
        assertEquals("42", result.updatedFlight.baggageBelt)
        assertEquals("B78X", result.updatedFlight.aircraftType)
        assertEquals("9V-SCA", result.updatedFlight.tailNumber)
    }

    @Test
    fun airportDirectory_coordinateGreatCircleOverloadMatchesEndpointsAndMidpoint() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!

        val start = AirportDirectory.interpolateGreatCircle(blr.lat, blr.lon, sin.lat, sin.lon, 0.0)
        assertEquals(blr.lat, start.first, 1e-4)
        assertEquals(blr.lon, start.second, 1e-4)

        val end = AirportDirectory.interpolateGreatCircle(blr.lat, blr.lon, sin.lat, sin.lon, 1.0)
        assertEquals(sin.lat, end.first, 1e-4)
        assertEquals(sin.lon, end.second, 1e-4)

        val mid = AirportDirectory.interpolateGreatCircle(blr.lat, blr.lon, sin.lat, sin.lon, 0.5)
        assertTrue(mid.first in minOf(blr.lat, sin.lat)..maxOf(blr.lat, sin.lat))
        assertTrue(mid.second in minOf(blr.lon, sin.lon)..maxOf(blr.lon, sin.lon))
    }

    @Test
    fun flightArcGeometry_liveCurvePassesThroughAircraftWithSmoothTangent() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val now = Instant.parse("2026-12-18T07:00:00Z").toEpochMilli()
        val flight = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2026, 12, 18), LocalTime.of(11, 50), LocalTime.of(19, 5))
            .copy(
                live = LiveFix(11.6, 83.4, 39000, 490, onGround = false, progressPercent = 18, atEpochMs = now),
                progressPercent = 18
            )

        val arc = FlightArcGeometry.buildRouteArc(flight)
        assertEquals(blr.lat, arc.flown.first().first, 1e-4)
        assertEquals(blr.lon, arc.flown.first().second, 1e-4)
        assertEquals(11.6, arc.flown.last().first, 1e-4)
        assertEquals(83.4, arc.flown.last().second, 1e-4)
        assertEquals(11.6, arc.remaining.first().first, 1e-4)
        assertEquals(83.4, arc.remaining.first().second, 1e-4)
        assertEquals(sin.lat, arc.remaining.last().first, 1e-4)
        assertEquals(sin.lon, arc.remaining.last().second, 1e-4)

        val inBearing = FlightArcGeometry.initialBearingDeg(
            arc.flown[arc.flown.lastIndex - 1].first, arc.flown[arc.flown.lastIndex - 1].second,
            arc.flown.last().first, arc.flown.last().second
        )
        val outBearing = FlightArcGeometry.initialBearingDeg(
            arc.remaining[0].first, arc.remaining[0].second,
            arc.remaining[1].first, arc.remaining[1].second
        )
        val diff = abs(((outBearing - inBearing + 540.0) % 360.0) - 180.0)
        assertTrue("Expected smooth C1 tangent at livePos, diff=$diff", diff < 2.0)
    }

    @Test
    fun flightArcGeometry_scheduledRouteHasSubtleNaturalBowAndContinuousSplit() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val flight = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2026, 12, 18), LocalTime.of(11, 50), LocalTime.of(19, 5))
            .copy(progressPercent = 35)

        val arc = FlightArcGeometry.buildRouteArc(flight)
        assertTrue(arc.flown.size >= 2 && arc.remaining.size >= 2)
        assertEquals(arc.aircraftPos.first, arc.flown.last().first, 1e-5)
        assertEquals(arc.aircraftPos.second, arc.flown.last().second, 1e-5)
        assertEquals(arc.aircraftPos.first, arc.remaining.first().first, 1e-5)
        assertEquals(arc.aircraftPos.second, arc.remaining.first().second, 1e-5)

        // Subtle bow should keep the curve gracefully off the straight chord midpoint
        val chordLatAt35 = blr.lat + 0.35 * (sin.lat - blr.lat)
        assertTrue("Expected gentle poleward bow above straight chord", abs(arc.aircraftPos.first - chordLatAt35) > 0.2)
    }

    @Test
    fun appUpdateManager_detectsNewerGitHubReleaseAndVerifiesSha256() = runTest {
        val payloadBytes = "fake-skypulse-apk-bytes".toByteArray()
        val digestHex = java.security.MessageDigest.getInstance("SHA-256")
            .digest(payloadBytes)
            .joinToString("") { "%02x".format(it) }

        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                if (url.endsWith("/releases/latest")) {
                    val json = """
                        {
                          "tag_name": "v3.1.0",
                          "body": "Smoother map glide.\nversionCode: 7\nSHA-256: $digestHex",
                          "assets": [
                            {"name": "SkyPulse-v3.1.0-arm64-v8a.apk", "browser_download_url": "https://example.test/SkyPulse-v3.1.0-arm64-v8a.apk"}
                          ]
                        }
                    """.trimIndent()
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(json.toResponseBody("application/json".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(payloadBytes.toResponseBody("application/vnd.android.package-archive".toMediaType()))
                        .build()
                }
            }
            .build()

        val mgr = AppUpdateManager(
            githubRepo = "example/SkyPulse",
            currentVersionName = "3.0.0",
            currentVersionCode = 6,
            inAppUpdaterEnabled = true,
            apiBaseUrl = "https://api.example.test",
            manifestClient = mockClient,
            downloadClient = mockClient
        )
        val manifest = mgr.checkForUpdate().getOrThrow()
        assertNotNull(manifest)
        assertEquals("3.1.0", manifest!!.versionName)
        assertEquals(7, manifest.versionCode)
        assertEquals(digestHex, manifest.sha256)

        assertTrue(AppUpdateManager.isNewerVersion("3.1.0", null, "3.0.0", 6))
        assertFalse(AppUpdateManager.isNewerVersion("3.0.0", 6, "3.0.0", 6))
        assertFalse(AppUpdateManager.isNewerVersion("2.9.9", 5, "3.0.0", 6))

        val cacheDir = tempFolder.newFolder("apk_cache")
        val okFile = mgr.downloadAndVerifyApk(cacheDir, manifest) {}.getOrThrow()
        assertTrue(okFile.exists())

        val badManifest = UpdateManifest(7, "3.1.0", "https://example.test/app.apk", sha256 = "0000badsha", notes = "")
        val badResult = mgr.downloadAndVerifyApk(cacheDir, badManifest) {}
        assertTrue(badResult.isFailure)
    }

    @Test
    fun flightArcGeometry_deadReckoningAndSmoothInterpolationHelpers() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val now = Instant.parse("2026-12-18T07:00:00Z").toEpochMilli()
        val flight = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2026, 12, 18), LocalTime.of(11, 50), LocalTime.of(19, 5))
            .copy(
                live = LiveFix(11.6, 83.4, 39000, 490, onGround = false, progressPercent = 18, atEpochMs = now),
                progressPercent = 42,
                liveAdvanceFraction = 0.30
            )

        val driftedArc = FlightArcGeometry.buildRouteArc(flight)
        assertTrue("Expected aircraftPos to advance east of liveLon 83.4, got ${driftedArc.aircraftPos.second}", driftedArc.aircraftPos.second > 84.0)
        assertEquals(driftedArc.aircraftPos.first, driftedArc.flown.last().first, 1e-4)
        assertEquals(driftedArc.aircraftPos.second, driftedArc.flown.last().second, 1e-4)
        assertEquals(driftedArc.aircraftPos.first, driftedArc.remaining.first().first, 1e-4)

        val midArc = FlightArcGeometry.buildRouteArcThroughPosition(flight, 8.0, 90.0)
        assertEquals(8.0, midArc.aircraftPos.first, 1e-4)
        assertEquals(90.0, midArc.aircraftPos.second, 1e-4)

        // Date-line-safe interpolation: 175 -> -175 at t=0.5 should cross 180
        val dlMid = FlightArcGeometry.interpolatePositionDateLineSafe(10.0 to 175.0, 10.0 to -175.0, 0.5)
        assertEquals(180.0, abs(dlMid.second), 0.1)

        // Shortest-angle bearing interpolation: 350 -> 10 at t=0.5 should be 0
        val brgMid = FlightArcGeometry.interpolateBearingDeg(350.0, 10.0, 0.5)
        assertEquals(0.0, brgMid, 0.1)
    }

    @Test
    fun flightArcGeometry_blueRemainingPathBendsNaturallyForLiveAndAnimatedArcs() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val now = Instant.parse("2026-12-18T07:00:00Z").toEpochMilli()
        val flight = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2026, 12, 18), LocalTime.of(11, 50), LocalTime.of(19, 5))
            .copy(
                live = LiveFix(11.6, 83.4, 39000, 490, onGround = false, progressPercent = 18, atEpochMs = now),
                progressPercent = 18
            )

        val liveArc = FlightArcGeometry.buildRouteArc(flight)
        val remMid = liveArc.remaining[liveArc.remaining.size / 2]
        val straightMidLat = (liveArc.aircraftPos.first + sin.lat) * 0.5
        assertTrue(
            "Expected curved blue remaining midpoint above straight chord (remMid=${remMid.first}, chord=$straightMidLat)",
            abs(remMid.first - straightMidLat) > 0.25
        )

        // Animated intermediate frame must also keep the blue remaining path curved
        val animArc = FlightArcGeometry.buildRouteArcThroughPosition(flight, 10.2, 86.0)
        val animRemMid = animArc.remaining[animArc.remaining.size / 2]
        val animChordMidLat = (10.2 + sin.lat) * 0.5
        assertTrue(
            "Expected animated remaining midpoint to bow naturally",
            abs(animRemMid.first - animChordMidLat) > 0.20
        )
    }

    @Test
    fun telemetryAndRepository_tracksAirLabsMonthlyQuotaAndResetsOnNewMonth() = runTest {
        var clockNow = Instant.parse("2026-12-18T10:00:00Z").toEpochMilli()
        val dir = tempFolder.newFolder("quota_repo")
        val repo = FlightRepository(dir, InMemorySecretStore(), nowMs = { clockNow })
        repo.initialize()

        repo.recordAirLabsUsage(AirLabsQuotaSnapshot(monthlyLimit = 1000, remaining = 985))
        assertEquals("2026-12", repo.settings.value.airLabsQuotaMonth)
        assertEquals(15, repo.settings.value.airLabsRequestsUsed)
        assertEquals(985, repo.settings.value.airLabsRemainingFromApi)

        // Fallback local increment when API does not return remaining
        repo.recordAirLabsUsage(AirLabsQuotaSnapshot())
        assertEquals(16, repo.settings.value.airLabsRequestsUsed)

        // Month rollover resets counter
        clockNow = Instant.parse("2027-01-02T10:00:00Z").toEpochMilli()
        repo.recordAirLabsUsage(AirLabsQuotaSnapshot())
        assertEquals("2027-01", repo.settings.value.airLabsQuotaMonth)
        assertEquals(1, repo.settings.value.airLabsRequestsUsed)
    }

    @Test
    fun liveNotificationManager_signatureAndApiLevelSupport() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val flight = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2026, 12, 18), LocalTime.of(11, 50), LocalTime.of(19, 5))
        val sig = com.skypulse.flighttracker.live.LiveFlightNotificationManager.signature(flight)
        assertTrue(sig.contains(flight.status.name))
        assertFalse(com.skypulse.flighttracker.live.LiveFlightNotificationManager.supportsPromotedLiveUpdates())
    }

    // ------------------------------------------------------------------ AirLabs Onboarding & Auth State Machine

    @Test
    fun airLabsOnboarding_autoShowDecisionRules() {
        assertTrue(AirLabsOnboardingLogic.shouldAutoShowOnboarding(apiKey = "", onboardingDismissed = false))
        assertTrue(AirLabsOnboardingLogic.shouldAutoShowOnboarding(apiKey = "   ", onboardingDismissed = false))
        assertFalse(AirLabsOnboardingLogic.shouldAutoShowOnboarding(apiKey = "00000000-0000-0000-0000-000000000001", onboardingDismissed = false))
        assertFalse(AirLabsOnboardingLogic.shouldAutoShowOnboarding(apiKey = "", onboardingDismissed = true))
        assertFalse(AirLabsOnboardingLogic.shouldAutoShowOnboarding(apiKey = "00000000-0000-0000-0000-000000000001", onboardingDismissed = true))
    }

    @Test
    fun airLabsOnboarding_skipPersistsAndPreservesExistingFlights() = runTest {
        val dir = tempFolder.newFolder("onboarding_skip_repo")
        val repo = FlightRepository(dir, InMemorySecretStore())
        repo.initialize()

        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val existing = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2026, 12, 20), LocalTime.of(11, 50), LocalTime.of(19, 5))
        repo.addFlight(existing)
        repo.updateSettings(repo.settings.value.copy(onboardingDismissed = true))

        val reloaded = FlightRepository(dir, InMemorySecretStore())
        reloaded.initialize()
        assertTrue(reloaded.settings.value.onboardingDismissed)
        assertEquals(1, reloaded.flights.value.size)
        assertEquals("SQ 509", reloaded.flights.value.first().flightNumber)
    }

    @Test
    fun airLabsOnboarding_pingVerificationSavesValidAndNeverOverwritesOnInvalid() = runTest {
        val validKey = "11111111-2222-3333-4444-555555555555"
        val badKey = "99999999-8888-7777-6666-555555555555"
        val store = InMemorySecretStore(validKey)
        val dir = tempFolder.newFolder("onboarding_ping_repo")
        val repo = FlightRepository(dir, store)
        repo.initialize()

        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                val body = if (url.contains(validKey)) {
                    """{"response":{"pong":true},"request":{"key":{"limits_by_month":1000,"limits_total":990}}}"""
                } else {
                    // AirLabs returns HTTP 200 with error JSON on unknown keys!
                    """{"error":{"message":"Unknown api_key","code":"unknown_api_key"}}"""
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

        var recordedQuota: AirLabsQuotaSnapshot? = null
        val telemetry = FlightTelemetryService(
            client = mockClient,
            onAirLabsCall = { recordedQuota = it }
        )

        val okRes = telemetry.verifyAirLabsApiKey(validKey)
        assertTrue("Expected valid ping to succeed", okRes.isSuccess)
        assertEquals(990, recordedQuota?.remaining)

        val badRes = telemetry.verifyAirLabsApiKey(badKey)
        assertTrue("Expected invalid ping to fail despite HTTP 200", badRes.isFailure)
        // Repository must still hold the previously saved valid key untouched
        assertEquals(validKey, repo.settings.value.apiKey)
        assertEquals(validKey, store.read())
    }

    @Test
    fun airLabsOnboarding_validationAndJsBridgeEscaping() {
        assertNotNull(AirLabsOnboardingLogic.validateRegistration("Short", "user@example.com", "StrongPass!1"))
        assertNotNull(AirLabsOnboardingLogic.validateRegistration("Alex Morgan", "not-an-email", "StrongPass!1"))
        assertNotNull(AirLabsOnboardingLogic.validateRegistration("Alex Morgan", "user@example.com", "short"))
        assertNull(AirLabsOnboardingLogic.validateRegistration("Alex Morgan", "user@example.com", "MockPass'\"!1"))

        val js = AirLabsOnboardingLogic.buildRegisterAutoFillJs(
            fullName = "Alex O'Connor",
            email = "placeholder@example.com",
            password = "Pass\"With'Special!\\",
            websiteUrl = AirLabsOnboardingLogic.defaultWebsiteUrl("owner/SkyPulse")
        )
        assertTrue(js.contains("Personal"))
        assertTrue(js.contains("personal"))
        assertTrue(js.contains("Personal flight tracking"))
        assertTrue(js.contains("https:\\/\\/github.com\\/owner\\/SkyPulse"))
        assertTrue("Single quote must be escaped", js.contains("O\\'Connor"))
        assertTrue("Password double quote & backslash must be escaped", js.contains("Pass\\\"With\\'Special!\\\\"))
        assertEquals(
            "12345678-1234-1234-1234-1234567890ab",
            AirLabsOnboardingLogic.extractApiKeyFromText("API Key: 12345678-1234-1234-1234-1234567890AB (active)")
        )
    }

    // ------------------------------------------------------------------ Theme Mode Persistence

    @Test
    fun themeMode_defaultsToSystemAndPersistsAcrossReload() = runTest {
        assertEquals(ThemeMode.SYSTEM, AppSettings().themeMode)

        val dir = tempFolder.newFolder("theme_repo")
        val repo = FlightRepository(dir, InMemorySecretStore())
        repo.initialize()
        assertEquals(ThemeMode.SYSTEM, repo.settings.value.themeMode)

        repo.updateSettings(repo.settings.value.copy(themeMode = ThemeMode.LIGHT))
        val lightReload = FlightRepository(dir, InMemorySecretStore())
        lightReload.initialize()
        assertEquals(ThemeMode.LIGHT, lightReload.settings.value.themeMode)

        lightReload.updateSettings(lightReload.settings.value.copy(themeMode = ThemeMode.DARK))
        val darkReload = FlightRepository(dir, InMemorySecretStore())
        darkReload.initialize()
        assertEquals(ThemeMode.DARK, darkReload.settings.value.themeMode)
    }

    // ------------------------------------------------------------------ Cold-Start Animation Guard

    @Test
    fun coldStartAnimationGuard_playsOnlyOncePerProcess() {
        ColdStartAnimationGuard.resetForTest()
        assertFalse(ColdStartAnimationGuard.hasPlayed())
        assertTrue(ColdStartAnimationGuard.consumeShouldPlay())
        assertTrue(ColdStartAnimationGuard.hasPlayed())
        assertFalse(ColdStartAnimationGuard.consumeShouldPlay())
        assertFalse(ColdStartAnimationGuard.consumeShouldPlay())
    }

    // ------------------------------------------------------------------ Calendar Sync Parser

    @Test
    fun calendarFlightScanner_parsesFlightEventsAndIgnoresNonFlights() {
        val start = Instant.parse("2026-12-22T06:20:00Z").toEpochMilli()
        val end = Instant.parse("2026-12-22T11:00:00Z").toEpochMilli()

        val sq = CalendarFlightScanner.parseCalendarEvent(
            eventId = 1L,
            title = "Flight SQ 509 BLR -> SIN",
            description = "Boarding at Terminal 2. PNR: AB12CD",
            location = "BLR",
            startEpochMs = start,
            endEpochMs = end
        )
        assertNotNull(sq)
        assertEquals("SQ 509", sq!!.flightNumber)
        assertEquals("BLR", sq.origin?.iata)
        assertEquals("SIN", sq.destination?.iata)
        assertEquals("AB12CD", sq.bookingRef)
        assertEquals(start, sq.departureEpochMs)
        assertEquals(end, sq.arrivalEpochMs)

        val ba = CalendarFlightScanner.parseCalendarEvent(
            eventId = 2L,
            title = "British Airways BA117 LHR to JFK",
            description = "Confirmation: XYZ789",
            location = null,
            startEpochMs = start,
            endEpochMs = 0L
        )
        assertNotNull(ba)
        assertEquals("BA 117", ba!!.flightNumber)
        assertEquals("LHR", ba.origin?.iata)
        assertEquals("JFK", ba.destination?.iata)
        assertEquals("XYZ789", ba.bookingRef)

        val sixE = CalendarFlightScanner.parseCalendarEvent(
            eventId = 3L,
            title = "IndiGo 6E 1457 BLR-DEL",
            description = null,
            location = null,
            startEpochMs = start,
            endEpochMs = start + 165 * 60_000L
        )
        assertNotNull(sixE)
        assertEquals("6E 1457", sixE!!.flightNumber)
        assertEquals("BLR", sixE.origin?.iata)
        assertEquals("DEL", sixE.destination?.iata)

        assertNull(
            CalendarFlightScanner.parseCalendarEvent(
                eventId = 4L,
                title = "Team Standup 101",
                description = "Daily sync in Room B2",
                location = "Zoom",
                startEpochMs = start,
                endEpochMs = start + 30 * 60_000L
            )
        )
        assertNull(
            CalendarFlightScanner.parseCalendarEvent(
                eventId = 5L,
                title = "Dentist Appointment",
                description = "Annual checkup from MON to FRI",
                location = "Downtown Clinic",
                startEpochMs = start,
                endEpochMs = start + 60 * 60_000L
            )
        )
        assertNull(
            CalendarFlightScanner.parseCalendarEvent(
                eventId = 6L,
                title = "Q1 Planning in Room B2",
                description = "Budget review PM 30",
                location = "HQ",
                startEpochMs = start,
                endEpochMs = start + 90 * 60_000L
            )
        )
    }

    // ------------------------------------------------------------------ Modular CSV Importer

    @Test
    fun flightCsvImporter_parsesFlightyMyFr24QuotedCommasAndSkipsInvalidRows() {
        val flightyCsv = """
            Date,Airline,Flight,From,To,Departure,Arrival,Dep Terminal,Dep Gate,Seat,PNR
            2026-12-20,SQ,509,BLR,SIN,11:50,19:05,T2,B14,14A,AB12CD
            2026-12-21,BA,"117","London (LHR)","New York, JFK",09:00,12:00,T5,B36,12K,XYZ987
            bad-date,XX,999,ZZZ,BLR,10:00,12:00,,,,,
            2026-12-22,SQ,509,SIN,SIN,10:00,12:00,,,,,
        """.trimIndent()

        val flightyRows = FlightCsvImporter.parseCsv(flightyCsv)
        assertEquals(2, flightyRows.size)
        assertEquals("Flighty CSV", flightyRows[0].sourceFormat)
        assertEquals("SQ 509", flightyRows[0].flightNumber)
        assertEquals("BLR", flightyRows[0].origin.iata)
        assertEquals("SIN", flightyRows[0].destination.iata)
        assertEquals("B14", flightyRows[0].gate)
        assertEquals("AB12CD", flightyRows[0].bookingRef)
        assertEquals("BA 117", flightyRows[1].flightNumber)
        assertEquals("LHR", flightyRows[1].origin.iata)
        assertEquals("JFK", flightyRows[1].destination.iata)

        val fr24Csv = """
            Date,Flight number,From,To,Dep time,Arr time,Airline,Aircraft,Registration,Seat number
            18/12/2026,6E1457,BLR,DEL,07:15,10:00,IndiGo,A320neo,VT-XYZ,22C
        """.trimIndent()
        val fr24Rows = FlightCsvImporter.parseCsv(fr24Csv)
        assertEquals(1, fr24Rows.size)
        assertEquals("myFlightradar24 CSV", fr24Rows[0].sourceFormat)
        assertEquals("6E 1457", fr24Rows[0].flightNumber)
        assertEquals("DEL", fr24Rows[0].destination.iata)
        assertEquals("22C", fr24Rows[0].seat)

        assertTrue(FlightCsvImporter.parseCsv("").isEmpty())
        assertTrue(FlightCsvImporter.parseCsv("Header1,Header2\n1,2").isEmpty())
    }

    // ------------------------------------------------------------------ v4.1.1 Release demo-flight guard

    @Test
    fun repository_releaseStripsUnrequestedDemoFlightsAndRespectsOptIn() = runTest {
        val now = Instant.parse("2026-12-17T12:00:00Z").toEpochMilli()
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val real = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2027, 1, 10), LocalTime.of(11, 50), LocalTime.of(19, 5))

        // Debug first launch seeds demo flights; Release first launch is empty
        val debugDir = tempFolder.newFolder("v411_debug")
        val debugRepo = FlightRepository(debugDir, InMemorySecretStore(), seedDemoOnFirstLaunch = true) { now }
        debugRepo.initialize()
        assertTrue(debugRepo.flights.value.isNotEmpty())
        assertTrue(debugRepo.flights.value.all { it.isDemo })

        val releaseFresh = FlightRepository(tempFolder.newFolder("v411_release_fresh"), InMemorySecretStore(), seedDemoOnFirstLaunch = false) { now }
        releaseFresh.initialize()
        assertEquals(emptyList<com.skypulse.flighttracker.model.Flight>(), releaseFresh.flights.value)

        // Release launched over Debug-seeded (or Auto-Backup restored) data strips demo flights but keeps real ones
        debugRepo.addFlight(real)
        val releaseOverDebug = FlightRepository(debugDir, InMemorySecretStore(), seedDemoOnFirstLaunch = false) { now }
        releaseOverDebug.initialize()
        assertEquals(listOf(real.id), releaseOverDebug.flights.value.map { it.id })
        // Cleanup is persisted to disk
        val reloaded = FlightRepository(debugDir, InMemorySecretStore(), seedDemoOnFirstLaunch = false) { now }
        reloaded.initialize()
        assertEquals(listOf(real.id), reloaded.flights.value.map { it.id })

        // Explicit opt-in ("Load Sample Flights") survives restart in Release; deleting all demos clears opt-in
        releaseOverDebug.resetToDemoFlights()
        assertTrue(releaseOverDebug.settings.value.demoFlightsOptIn)
        val optedIn = FlightRepository(debugDir, InMemorySecretStore(), seedDemoOnFirstLaunch = false) { now }
        optedIn.initialize()
        assertTrue(optedIn.flights.value.any { it.isDemo })
        assertTrue(optedIn.flights.value.any { it.id == real.id })
        for (f in optedIn.flights.value.filter { it.isDemo }) optedIn.deleteFlight(f.id)
        assertFalse(optedIn.settings.value.demoFlightsOptIn)
    }

    // ------------------------------------------------------------------ v4.1.1 Manual AirLabs quota refresh

    @Test
    fun telemetryAndRepository_manualPingQuotaRefreshUpdatesStateAndHandlesErrors() = runTest {
        val goodKey = "11111111-2222-3333-4444-555555555555"
        val badKey = "99999999-8888-7777-6666-555555555555"
        val limitedKey = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
        val noFieldKey = "12121212-3434-5656-7878-909090909090"
        var calls = 0
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                calls++
                val url = chain.request().url.toString()
                val (code, body) = when {
                    url.contains(goodKey) -> 200 to """{"response":{"pong":true},"request":{"key":{"limits_by_month":1000,"requests_left":957}}}"""
                    url.contains(limitedKey) -> 429 to ""
                    url.contains(noFieldKey) -> 200 to """{"response":{"pong":true},"request":{"key":{}}}"""
                    else -> 200 to """{"error":{"message":"Unknown api_key","code":"unknown_api_key"}}"""
                }
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(code)
                    .message("x")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val repo = FlightRepository(
            tempFolder.newFolder("quota_refresh_repo"),
            InMemorySecretStore(goodKey),
            nowMs = { Instant.parse("2026-12-19T10:00:00Z").toEpochMilli() }
        )
        repo.initialize()
        val svc = FlightTelemetryService(client)

        // Blank key: zero network
        assertTrue(svc.refreshAirLabsQuota("  ").isFailure)
        assertEquals(0, calls)

        // Valid key: parses limit + requests_left and updates repository
        val snap = svc.refreshAirLabsQuota(goodKey).getOrThrow()
        assertEquals(1000, snap.monthlyLimit)
        assertEquals(957, snap.remaining)
        repo.recordAirLabsUsage(snap)
        assertEquals(43, repo.settings.value.airLabsRequestsUsed)
        assertEquals(957, repo.settings.value.airLabsRemainingFromApi)

        // Missing quota fields: still valid, falls back to local counter (+1)
        val fallback = svc.refreshAirLabsQuota(noFieldKey).getOrThrow()
        assertNull(fallback.remaining)
        repo.recordAirLabsUsage(fallback)
        assertEquals(44, repo.settings.value.airLabsRequestsUsed)

        // HTTP 429 and HTTP-200 error JSON both fail cleanly and never touch stored quota
        val limited = svc.refreshAirLabsQuota(limitedKey)
        assertTrue(limited.isFailure)
        assertTrue(limited.exceptionOrNull()!!.message!!.contains("429"))
        val bad = svc.refreshAirLabsQuota(badKey)
        assertTrue(bad.isFailure)
        assertEquals(44, repo.settings.value.airLabsRequestsUsed)
    }

    @Test
    fun bookingEmailTextParser_extractsFlightRouteAndPnrOffline() {
        val sampleEmail = """
            Booking Confirmation: SGP42K
            Your upcoming flight SQ 509 from BLR to SIN
            Date: 24 Dec 2026
            Seat: 18A
        """.trimIndent()
        val parsed = TicketTextExtractor.extractFromOcrText(sampleEmail)
        assertEquals("SQ 509", parsed.flightNumber)
        assertEquals("BLR", parsed.originIata)
        assertEquals("SIN", parsed.destinationIata)
        assertEquals("18A", parsed.seat)
    }

    // ------------------------------------------------------------------ v4.2.0 AirlineDirectory

    @Test
    fun airlineDirectory_loadsBundledAssetAndMapsIataToIcaoCallsigns() {
        assertTrue("Expected bundled airlines.json loaded", AirlineDirectory.isLoaded)
        assertTrue("Expected >500 bundled airlines, got ${AirlineDirectory.size}", AirlineDirectory.size > 500)

        assertEquals("SIA509", AirlineDirectory.toIcaoCallsign("SQ509"))
        assertEquals("SIA509", AirlineDirectory.toIcaoCallsign("SQ 0509"))
        assertEquals("IGO204", AirlineDirectory.toIcaoCallsign("6E204"))
        assertEquals("AIC101", AirlineDirectory.toIcaoCallsign("AI101"))
        assertEquals("BAW117", AirlineDirectory.toIcaoCallsign("BA117"))
        assertEquals("DLH755", AirlineDirectory.toIcaoCallsign("LH 755"))
        assertEquals("UAE569", AirlineDirectory.toIcaoCallsign("EK569"))
        assertEquals("AKJ1342", AirlineDirectory.toIcaoCallsign("QP 1342"))

        // Unknown prefix and already-ICAO callsign pass through cleanly
        assertEquals("ZZ999", AirlineDirectory.toIcaoCallsign("ZZ999"))
        assertEquals("SIA509", AirlineDirectory.toIcaoCallsign("SIA509"))
        assertEquals("", AirlineDirectory.toIcaoCallsign("   "))

        // ICAO -> IATA airport resolution for ICAO-only feeds
        assertEquals("BLR", AirlineDirectory.airportIataForIcao("VOBL"))
        assertEquals("SIN", AirlineDirectory.airportIataForIcao("WSSS"))
        assertEquals("LHR", AirlineDirectory.airportIataForIcao("EGLL"))
    }

    // ------------------------------------------------------------------ v4.2.0 Layer 1 ADS-B Chain

    @Test
    fun layer1AdsB_parsesAdsbLolAndAdsbFiAndFailsOverWithCooldownAndOpenSky() = runTest {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val flight = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2026, 12, 18), LocalTime.of(11, 50), LocalTime.of(19, 5))
        val midNow = (flight.departureEpochMs + flight.arrivalEpochMs) / 2

        // Direct ADS-B Exchange v2 parsing: airborne + string "ground"
        val airborneSample = parseAdsbExchangeV2(
            """{"ac":[{"hex":"76ce61","flight":"SIA509  ","r":"9V-SCA","t":"B78X","alt_baro":39000,"gs":492.4,"track":118.5,"lat":8.4,"lon":91.2}]}""",
            "ADSB.lol"
        )
        assertNotNull(airborneSample)
        assertEquals(39000, airborneSample!!.altitudeFeet)
        assertEquals(492, airborneSample.speedKnots)
        assertFalse(airborneSample.onGround)
        assertEquals("9V-SCA", airborneSample.registration)
        assertEquals("B78X", airborneSample.aircraftType)
        assertEquals("76ce61", airborneSample.icao24Hex)

        val groundSample = parseAdsbExchangeV2(
            """{"ac":[{"hex":"76ce61","flight":"SIA509","alt_baro":"ground","gs":14.0,"lat":1.35,"lon":103.99}]}""",
            "adsb.fi"
        )
        assertNotNull(groundSample)
        assertTrue(groundSample!!.onGround)
        assertEquals(0, groundSample.altitudeFeet)

        // Scenario A: adsb.lol returns HTTP 429 -> enters cooldown -> fails over to adsb.fi and succeeds
        var currentTime = midNow
        var lolCalls = 0
        var fiCalls = 0
        var openSkyCalls = 0
        var fiMode = "match"

        val fetcher = HttpFetcher { url, _, _, _ ->
            when {
                url.contains("api.adsb.lol") -> {
                    lolCalls++
                    HttpResponseData(429, "", mapOf("Retry-After" to "600"))
                }
                url.contains("opendata.adsb.fi") -> {
                    fiCalls++
                    when (fiMode) {
                        "match" -> HttpResponseData(
                            200,
                            """{"ac":[{"hex":"76ce61","flight":"SIA509","r":"9V-SCA","t":"B78X","alt_baro":38000,"gs":485.0,"track":115.0,"lat":7.5,"lon":92.0}]}"""
                        )
                        "429" -> HttpResponseData(429, "", mapOf("Retry-After" to "600"))
                        else -> HttpResponseData(200, """{"ac":[]}""")
                    }
                }
                url.contains("opensky-network.org") -> {
                    openSkyCalls++
                    HttpResponseData(
                        200,
                        """{"time":1700000000,"states":[["76ce61","SIA509  ","Singapore",1700000000,1700000000,93.5,6.2,11500.0,false,250.0,120.0,0.0,null,11600.0,null,false,0]]}"""
                    )
                }
                else -> HttpResponseData(404, "")
            }
        }

        val svc = FlightTelemetryService(
            nowMs = { currentTime },
            httpFetcher = fetcher,
            adsbProviders = listOf(
                AdsbLolProvider(fetcher),
                AdsbFiProvider(fetcher, minIntervalMs = 0L, throttleWait = {}, clockMs = { currentTime }),
                OpenSkyAdsBProvider(fetcher)
            )
        )

        val firstRes = svc.syncAirbornePositionFree(flight)
        assertTrue("Expected failover to adsb.fi to succeed", firstRes.liveMatchFound)
        assertEquals(1, lolCalls)
        assertEquals(1, fiCalls)
        assertEquals(0, openSkyCalls)
        assertEquals("adsb.fi", firstRes.updatedFlight.live?.providerName)
        assertEquals("9V-SCA", firstRes.updatedFlight.aircraftRegistration)
        assertEquals("76ce61", firstRes.updatedFlight.icao24Hex)

        // Scenario B: adsb.lol is still in cooldown -> skipped completely; adsb.fi hits 429 -> fails over to OpenSky
        currentTime += 60_000L
        fiMode = "429"
        val secondRes = svc.syncAirbornePositionFree(flight)
        assertTrue("Expected secondary failover to OpenSky to succeed", secondRes.liveMatchFound)
        assertEquals("adsb.lol must stay skipped during 429 cooldown", 1, lolCalls)
        assertEquals(2, fiCalls)
        assertEquals(1, openSkyCalls)
        assertEquals("OpenSky", secondRes.updatedFlight.live?.providerName)
    }

    // ------------------------------------------------------------------ v4.2.0 Autonomous Phase & Ground-Speed ETA

    @Test
    fun flightClock_autonomousAdsbInFlightGroundSpeedEtaAndLandedDetection() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        val flight = FlightFactory.create("SQ 509", blr, sin, LocalDate.of(2026, 12, 18), LocalTime.of(11, 50), LocalTime.of(19, 5))

        // 1) Even 15 min before scheduled departure, a fresh airborne ADS-B fix promotes status to IN_FLIGHT with live ETA
        val earlyNow = flight.departureEpochMs - 15 * 60_000L
        val midLat = (blr.lat + sin.lat) / 2.0
        val midLon = (blr.lon + sin.lon) / 2.0
        val airborneFix = LiveFix(
            lat = midLat,
            lon = midLon,
            altitudeFeet = 37000,
            speedKnots = 480,
            onGround = false,
            progressPercent = 50,
            atEpochMs = earlyNow
        )
        val resolvedAirborne = FlightClock.resolve(flight.copy(live = airborneFix), earlyNow)
        assertEquals(FlightStatus.IN_FLIGHT, resolvedAirborne.status)
        assertNotNull("Expected live ground-speed ETA epoch", resolvedAirborne.liveEtaEpochMs)
        val expectedRemainingKm = AirportDirectory.distanceKm(midLat, midLon, sin.lat, sin.lon)
        val expectedMin = ((expectedRemainingKm / FlightClock.KM_PER_NM) / 480.0 * 60.0).toInt()
        assertTrue(
            "Expected live minutesToArrival ~$expectedMin, got ${resolvedAirborne.minutesToArrival}",
            abs(resolvedAirborne.minutesToArrival - expectedMin) <= 3
        )

        // 2) On-ground fix near destination (SIN) autonomously transitions flight to LANDED early
        val beforeSchedArr = flight.arrivalEpochMs - 25 * 60_000L
        val landedFix = LiveFix(
            lat = sin.lat + 0.02,
            lon = sin.lon + 0.02,
            altitudeFeet = 0,
            speedKnots = 12,
            onGround = true,
            progressPercent = 99,
            atEpochMs = beforeSchedArr
        )
        assertTrue(FlightClock.isNearDestination(flight, landedFix.lat, landedFix.lon))
        val resolvedLanded = FlightClock.resolve(flight.copy(live = landedFix), beforeSchedArr)
        assertEquals(FlightStatus.LANDED, resolvedLanded.status)
        assertEquals(100, resolvedLanded.progressPercent)
        assertTrue(resolvedLanded.isPast)
        assertNull(resolvedLanded.liveEtaEpochMs)

        // 3) On-ground fix near origin (BLR taxiing) must NOT falsely trigger LANDED
        val taxiAtOrigin = LiveFix(
            lat = blr.lat + 0.01,
            lon = blr.lon + 0.01,
            altitudeFeet = 0,
            speedKnots = 15,
            onGround = true,
            progressPercent = 1,
            atEpochMs = flight.departureEpochMs
        )
        assertFalse(FlightClock.isNearDestination(flight, taxiAtOrigin.lat, taxiAtOrigin.lon))
        val resolvedTaxi = FlightClock.resolve(flight.copy(live = taxiAtOrigin), flight.departureEpochMs)
        assertFalse(resolvedTaxi.status == FlightStatus.LANDED)

        // 4) Out-of-bounds ground speed returns null for live ETA
        assertNull(FlightClock.computeLiveRemainingMinutes(flight, airborneFix.copy(speedKnots = 30), earlyNow))
        assertNull(FlightClock.computeLiveRemainingMinutes(flight, airborneFix.copy(speedKnots = 900), earlyNow))
        assertNull(FlightClock.computeLiveRemainingMinutes(flight, airborneFix.copy(onGround = true), earlyNow))
    }

    // ------------------------------------------------------------------ v4.2.0 Layer 2 Metadata & Backwards-Compat JSON

    @Test
    fun layer2Metadata_parsesAdsbDbRoutesetAndHexDbWithFailover() = runTest {
        // 1) Primary ADSBdb route & aircraft parsing
        val adsbDbFetcher = HttpFetcher { url, _, _, _ ->
            when {
                url.contains("/callsign/SIA509") -> HttpResponseData(
                    200,
                    """{"response":{"flightroute":{"callsign_icao":"SIA509","airline":{"iata":"SQ","name":"Singapore Airlines"},"origin":{"iata_code":"BLR","icao_code":"VOBL"},"destination":{"iata_code":"SIN","icao_code":"WSSS"}}}}"""
                )
                url.contains("/aircraft/76ce61") -> HttpResponseData(
                    200,
                    """{"response":{"aircraft":{"type":"787-10","manufacturer":"Boeing","registration":"9V-SCA","mode_s":"76CE61","registered_owner":"Singapore Airlines","url_photo":"https://example.test/9v-sca.jpg"}}}"""
                )
                else -> HttpResponseData(404, "")
            }
        }
        val primarySvc = FlightTelemetryService(
            httpFetcher = adsbDbFetcher,
            metadataProviders = listOf(
                AdsbDbMetadataProvider(adsbDbFetcher),
                AdsbLolRoutesetProvider(adsbDbFetcher),
                HexDbMetadataProvider(adsbDbFetcher)
            )
        )
        val route = primarySvc.lookupRouteKeyless("SQ 509").getOrThrow()
        assertNotNull(route)
        assertEquals("BLR", route!!.originIata)
        assertEquals("SIN", route.destinationIata)
        assertEquals("ADSBdb", route.source)

        val aircraft = primarySvc.fetchAircraftMetadata("76ce61", null)
        assertNotNull(aircraft)
        assertEquals("787-10", aircraft!!.aircraftType)
        assertEquals("Boeing", aircraft.aircraftManufacturer)
        assertEquals("9V-SCA", aircraft.aircraftRegistration)
        assertEquals("Singapore Airlines", aircraft.aircraftOperator)
        assertEquals("https://example.test/9v-sca.jpg", aircraft.aircraftPhotoUrl)

        // 2) Failover to HexDB.io when ADSBdb & adsb.lol routeset miss
        val hexDbFetcher = HttpFetcher { url, _, _, _ ->
            when {
                url.contains("hexdb.io/api/v1/route/icao/SIA509") -> HttpResponseData(
                    200,
                    """{"flight":"SIA509","route":"VOBL-WSSS"}"""
                )
                url.contains("hexdb.io/api/v1/aircraft/icao/76ce61") -> HttpResponseData(
                    200,
                    """{"ModeS":"76CE61","Registration":"9V-SCA","Manufacturer":"Boeing","Type":"787-10","RegisteredOwners":"Singapore Airlines"}"""
                )
                else -> HttpResponseData(404, "")
            }
        }
        val fallbackSvc = FlightTelemetryService(
            httpFetcher = hexDbFetcher,
            metadataProviders = listOf(
                AdsbDbMetadataProvider(hexDbFetcher),
                AdsbLolRoutesetProvider(hexDbFetcher),
                HexDbMetadataProvider(hexDbFetcher)
            )
        )
        val hexRoute = fallbackSvc.lookupRouteKeyless("SQ509").getOrThrow()
        assertNotNull(hexRoute)
        assertEquals("BLR", hexRoute!!.originIata)
        assertEquals("SIN", hexRoute.destinationIata)
        assertEquals("HexDB.io", hexRoute.source)

        val hexAircraft = fallbackSvc.fetchAircraftMetadata("76ce61", null)
        assertNotNull(hexAircraft)
        assertEquals("9V-SCA", hexAircraft!!.aircraftRegistration)
        assertEquals("HexDB.io", hexAircraft.source)
    }

    @Test
    fun repository_loadsLegacyV41xFlightsJsonWithoutNewFieldsAndMergesMetadata() = runTest {
        val dir = tempFolder.newFolder("legacy_v41x_repo")
        // Exact v4.1.x schema without aircraftRegistration / aircraftManufacturer / aircraftOperator / aircraftPhotoUrl / icao24Hex / trackDeg / providerName
        val legacyJson = """
            [
              {
                "id": "legacy-flight-1",
                "flightNumber": "SQ 509",
                "airlineName": "Singapore Airlines",
                "airlineCode": "SQ",
                "origin": {
                  "iata": "BLR", "icao": "VOBL", "name": "Kempegowda International",
                  "city": "Bengaluru", "country": "India", "lat": 13.1986, "lon": 77.7066, "zoneId": "Asia/Kolkata"
                },
                "destination": {
                  "iata": "SIN", "icao": "WSSS", "name": "Singapore Changi",
                  "city": "Singapore", "country": "Singapore", "lat": 1.3644, "lon": 103.9915, "zoneId": "Asia/Singapore"
                },
                "departureEpochMs": 1797574800000,
                "arrivalEpochMs": 1797591900000,
                "terminal": "2",
                "gate": "C4",
                "tailNumber": "9V-SCA",
                "aircraftType": "B78X",
                "live": {
                  "lat": 8.5, "lon": 90.2, "altitudeFeet": 39000, "speedKnots": 490,
                  "onGround": false, "progressPercent": 52, "atEpochMs": 1797583000000
                }
              }
            ]
        """.trimIndent()
        File(dir, "skypulse_flights_v2.json").writeText(legacyJson)

        val repo = FlightRepository(dir, InMemorySecretStore(), seedDemoOnFirstLaunch = false)
        repo.initialize()
        assertEquals(1, repo.flights.value.size)
        val loaded = repo.flights.value.first()
        assertEquals("SQ 509", loaded.flightNumber)
        assertEquals("9V-SCA", loaded.displayRegistration)
        assertNull(loaded.aircraftManufacturer)
        assertNull(loaded.icao24Hex)
        assertNull(loaded.live?.providerName)

        // Enrich with Layer 2 metadata and verify safe persistence across restart
        repo.mergeAircraftMetadata(
            loaded.id,
            AircraftMetadata(
                icao24Hex = "76ce61",
                aircraftRegistration = "9V-SCA",
                aircraftType = "787-10",
                aircraftManufacturer = "Boeing",
                aircraftOperator = "Singapore Airlines",
                source = "ADSBdb"
            )
        )
        val reloaded = FlightRepository(dir, InMemorySecretStore(), seedDemoOnFirstLaunch = false)
        reloaded.initialize()
        val enriched = reloaded.flights.value.first()
        assertEquals("Boeing 787-10 · 9V-SCA", enriched.displayAircraftLabel)
        assertEquals("76ce61", enriched.icao24Hex)
    }

    // ------------------------------------------------------------------ v4.2.0 Layer 3 METAR Weather

    @Test
    fun layer3Weather_parsesMetarFormatsMetricImperialAndRespects25MinCacheTtl() = runTest {
        val blr = AirportDirectory.findByIata("BLR")!!
        val sin = AirportDirectory.findByIata("SIN")!!
        var now = Instant.parse("2026-12-20T08:00:00Z").toEpochMilli()
        var networkCalls = 0
        var capturedUserAgent: String? = null

        val fetcher = HttpFetcher { _, _, headers, _ ->
            networkCalls++
            capturedUserAgent = headers["User-Agent"]
            HttpResponseData(
                200,
                """
                [
                  {"icaoId":"VOBL","temp":28.0,"wspd":10,"wdir":240,"cover":"SCT","fltCat":"VFR","rawOb":"VOBL 200800Z 24010KT 9999 SCT025 28/18 Q1012","obsTime":1797753600},
                  {"icaoId":"WSSS","temp":30.0,"wspd":12,"wdir":180,"wxString":"-RA","fltCat":"MVFR","rawOb":"WSSS 200800Z 18012KT 6000 -RA BKN018 30/25 Q1009","obsTime":1797753600}
                ]
                """.trimIndent()
            )
        }

        val weatherProvider = AviationWeatherProvider(fetcher)
        val svc = FlightTelemetryService(
            nowMs = { now },
            httpFetcher = fetcher,
            weatherProvider = weatherProvider
        )

        val first = svc.fetchAirportWeather(listOf(blr, sin))
        assertEquals(1, networkCalls)
        assertEquals(AppConfig.USER_AGENT, capturedUserAgent)
        assertEquals(2, first.size)

        val blrWx = first["BLR"]!!
        assertEquals("28°C", blrWx.formatTemperature(useMetricUnits = true))
        assertEquals("82°F", blrWx.formatTemperature(useMetricUnits = false))
        assertEquals("19 km/h", blrWx.formatWind(useMetricUnits = true))
        assertEquals("12 mph", blrWx.formatWind(useMetricUnits = false))
        assertEquals("10 kt", blrWx.formatWindKnots())
        assertEquals("Partly Cloudy", blrWx.conditionSummary)
        assertEquals("28°C · Partly Cloudy", blrWx.compactBadgeText(useMetricUnits = true))

        val sinWx = first["SIN"]!!
        assertEquals("Light Rain", sinWx.conditionSummary)
        assertEquals("86°F · Light Rain", sinWx.compactBadgeText(useMetricUnits = false))

        // Within 25-min cache TTL (t + 24 min) -> zero new network calls
        now += 24 * 60_000L
        val cached = svc.fetchAirportWeather(listOf(blr, sin))
        assertEquals(1, networkCalls)
        assertEquals(2, cached.size)

        // Past 25-min cache TTL (t + 26 min) -> refreshes from AviationWeather.gov
        now += 2 * 60_000L
        val refreshed = svc.fetchAirportWeather(listOf(blr, sin))
        assertEquals(2, networkCalls)
        assertEquals(2, refreshed.size)
    }

    // ------------------------------------------------------------------ v4.2.0 WebView Session Hygiene

    @Test
    fun webViewHygiene_purgeAirLabsWebViewSessionRunsAllStepsAndIsolatesFailures() {
        val log = mutableListOf<String>()
        val cleanOk = purgeAirLabsWebViewSession(
            object : AirLabsWebViewCleaner {
                override fun removeAllCookies() { log += "removeAllCookies" }
                override fun flushCookies() { log += "flushCookies" }
                override fun deleteWebStorage() { log += "deleteWebStorage" }
                override fun clearCache() { log += "clearCache" }
                override fun clearHistory() { log += "clearHistory" }
                override fun clearFormData() { log += "clearFormData" }
            }
        )
        assertTrue(cleanOk)
        assertEquals(
            listOf("removeAllCookies", "flushCookies", "deleteWebStorage", "clearCache", "clearHistory", "clearFormData"),
            log
        )

        // Single failure must not short-circuit subsequent cleanup steps
        val partialLog = mutableListOf<String>()
        val cleanPartial = purgeAirLabsWebViewSession(
            object : AirLabsWebViewCleaner {
                override fun removeAllCookies() { partialLog += "removeAllCookies" }
                override fun flushCookies() { partialLog += "flushCookies" }
                override fun deleteWebStorage() { throw IllegalStateException("storage unavailable") }
                override fun clearCache() { partialLog += "clearCache" }
                override fun clearHistory() { partialLog += "clearHistory" }
                override fun clearFormData() { partialLog += "clearFormData" }
            }
        )
        assertFalse(cleanPartial)
        assertEquals(
            listOf("removeAllCookies", "flushCookies", "clearCache", "clearHistory", "clearFormData"),
            partialLog
        )
    }

    // ------------------------------------------------------------------ v4.2.0 Cold-Start Reduced Motion

    @Test
    fun coldStartAnimationGuard_respectsReducedMotionScale() {
        assertTrue(ColdStartAnimationGuard.isReducedMotion(0f))
        assertTrue(ColdStartAnimationGuard.isReducedMotion(-0.5f))
        assertTrue(ColdStartAnimationGuard.isReducedMotion(Float.NaN))
        assertFalse(ColdStartAnimationGuard.isReducedMotion(1.0f))

        ColdStartAnimationGuard.resetForTest()
        assertFalse(ColdStartAnimationGuard.consumeShouldPlay(animatorDurationScale = 0f))
        assertTrue(ColdStartAnimationGuard.hasPlayed())
        assertFalse(ColdStartAnimationGuard.consumeShouldPlay(animatorDurationScale = 1.0f))

        ColdStartAnimationGuard.resetForTest()
        assertTrue(ColdStartAnimationGuard.consumeShouldPlay(animatorDurationScale = 1.0f))
        assertFalse(ColdStartAnimationGuard.consumeShouldPlay(animatorDurationScale = 1.0f))
    }

    // ------------------------------------------------------------------ v4.2.0 Hardware-Adaptive Display Corners

    @Test
    fun adaptiveDisplayCornerRadii_clampsSamsungUltraFlagshipAndFallbackScreens() {
        // 1) Sharp Samsung Ultra corners (~5.7dp physical radius)
        val ultra = computeAdaptiveDisplayCornerRadii(
            topLeftPx = 20f,
            topRightPx = 20f,
            bottomLeftPx = 20f,
            bottomRightPx = 20f,
            density = 3.5f,
            hasHardwareCorners = true
        )
        assertTrue("Ultra background radius should stay crisp (14..18dp), got ${ultra.backgroundCornerRadius.value}", ultra.backgroundCornerRadius.value in 14f..18f)
        assertEquals(0f, ultra.bottomBarExtraHorizontalPadding.value, 1e-4f)
        assertEquals(0f, ultra.bottomBarExtraBottomPadding.value, 1e-4f)

        // 2) High-radius flagship (Pixel / Galaxy S / OnePlus / Nothing: ~46.7dp)
        val flagship = computeAdaptiveDisplayCornerRadii(
            topLeftPx = 140f,
            topRightPx = 140f,
            bottomLeftPx = 140f,
            bottomRightPx = 140f,
            density = 3.0f,
            hasHardwareCorners = true
        )
        assertTrue(flagship.backgroundCornerRadius.value > ultra.backgroundCornerRadius.value)
        assertTrue(flagship.sheetTopCornerRadius.value in 28f..34f)
        assertTrue(flagship.bottomBarExtraHorizontalPadding.value in 4f..8f)
        assertTrue(flagship.bottomBarExtraBottomPadding.value in 3f..6f)

        // 3) Emulator / preview / no hardware corners fallback
        val fallback = computeAdaptiveDisplayCornerRadii(
            topLeftPx = 0f,
            topRightPx = 0f,
            bottomLeftPx = 0f,
            bottomRightPx = 0f,
            density = 3.0f,
            hasHardwareCorners = false
        )
        assertEquals(DisplayCornerRadii.Default, fallback)
        assertEquals(22f, fallback.backgroundCornerRadius.value, 1e-4f)
        assertEquals(28f, fallback.sheetTopCornerRadius.value, 1e-4f)
        assertEquals(0f, fallback.bottomBarExtraHorizontalPadding.value, 1e-4f)

        // 4) Extreme / NaN inputs safely clamped
        val clamped = computeAdaptiveDisplayCornerRadii(
            topLeftPx = 9999f,
            topRightPx = Float.NaN,
            bottomLeftPx = -50f,
            bottomRightPx = 9999f,
            density = 0f,
            hasHardwareCorners = true
        )
        assertEquals(56f, clamped.topRadiusDp.value, 1e-4f)
        assertEquals(56f, clamped.bottomRadiusDp.value, 1e-4f)
        assertTrue(clamped.bottomBarExtraHorizontalPadding.value <= 8f)
        assertTrue(clamped.bottomBarExtraBottomPadding.value <= 6f)
    }

    // ------------------------------------------------------------------ v4.2.0 Flavor Updater Gating

    @Test
    fun appUpdateManager_flavorGatingDisablesOtaWhenFlagFalse() = runTest {
        assertTrue(AppUpdateManager.isInAppUpdaterEnabled(true))
        assertFalse(AppUpdateManager.isInAppUpdaterEnabled(false))

        var networkCalls = 0
        val countingClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                networkCalls++
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val playMgr = AppUpdateManager(
            githubRepo = "example/SkyPulse",
            currentVersionName = "4.2.0",
            currentVersionCode = 15,
            inAppUpdaterEnabled = false,
            apiBaseUrl = "https://api.example.test",
            manifestClient = countingClient,
            downloadClient = countingClient
        )
        assertFalse(playMgr.isUpdaterEnabled)
        assertFalse(playMgr.isConfigured)

        val checkResult = playMgr.checkForUpdate()
        assertTrue(checkResult.isSuccess)
        assertNull(checkResult.getOrNull())
        assertEquals("Disabled flavor must never hit GitHub Releases API", 0, networkCalls)

        val dlResult = playMgr.downloadAndVerifyApk(
            tempFolder.newFolder("play_dl_blocked"),
            UpdateManifest(16, "4.3.0", "https://example.test/app.apk")
        ) {}
        assertTrue(dlResult.isFailure)
        assertEquals(0, networkCalls)
    }

    @Test
    fun formatTerminalShort_compactsVerboseLabels() {
        assertEquals("T5", formatTerminalShort("Terminal 5"))
        assertEquals("T8", formatTerminalShort("terminal 8"))
        assertEquals("T2A", formatTerminalShort("Term. 2a"))
        assertEquals("T3", formatTerminalShort("T3"))
        assertEquals("T4", formatTerminalShort("4"))
        assertEquals("North", formatTerminalShort("North"))
        assertEquals("—", formatTerminalShort("   "))
    }

    @Test
    fun appUpdateManager_signingCertificatePreCheckDetectsMismatch() {
        val releaseCert = "c67e99cececeb038fb3f44c8704c4d703a32a06d843edde31548e6cc777edde7"
        val debugCert = "3ddf251a8959ca54e5f786502937d5e38c831515604c7cb1d070ad5bf3cea998"

        assertTrue(AppUpdateManager.hasMatchingSigningCertificate(setOf(releaseCert), setOf(releaseCert.uppercase())))
        assertFalse(AppUpdateManager.hasMatchingSigningCertificate(setOf(debugCert), setOf(releaseCert)))
        assertTrue(AppUpdateManager.hasMatchingSigningCertificate(setOf(debugCert, releaseCert), setOf(releaseCert)))
        assertTrue(AppUpdateManager.hasMatchingSigningCertificate(emptySet(), setOf(releaseCert)))
    }

    @Test
    fun calendarScanner_parsesGmailAndUnitedStyleCalendarEventsWithoutArrows() {
        val startMs = 1_798_000_000_000L
        val endMs = startMs + 165 * 60_000L

        val gmailUnited = CalendarFlightScanner.parseCalendarEvent(
            eventId = 101L,
            title = "Flight to San Francisco (UA 1234)",
            location = "Denver International Airport (DEN)",
            description = "Departure: Denver (DEN) 08:30\nArrival: San Francisco (SFO) 10:15\nConfirmation number: H9K2LM",
            startEpochMs = startMs,
            endEpochMs = endMs
        )
        assertNotNull(gmailUnited)
        assertTrue(gmailUnited!!.canImport)
        assertEquals("UA 1234", gmailUnited.flightNumber)
        assertEquals("DEN", gmailUnited.origin?.iata)
        assertEquals("SFO", gmailUnited.destination?.iata)
        assertEquals("H9K2LM", gmailUnited.bookingRef)

        val unitedIcs = CalendarFlightScanner.parseCalendarEvent(
            eventId = 102L,
            title = "United Airlines UA 532",
            location = null,
            description = "From: Chicago O'Hare (ORD)\nTo: Newark Liberty (EWR)\nConfirmation code: X7P4QR",
            startEpochMs = startMs,
            endEpochMs = endMs
        )
        assertNotNull(unitedIcs)
        assertTrue(unitedIcs!!.canImport)
        assertEquals("UA 532", unitedIcs.flightNumber)
        assertEquals("ORD", unitedIcs.origin?.iata)
        assertEquals("EWR", unitedIcs.destination?.iata)
        assertEquals("X7P4QR", unitedIcs.bookingRef)

        val nonFlight = CalendarFlightScanner.parseCalendarEvent(
            eventId = 103L,
            title = "Quarterly planning with (CEO) and (CTO)",
            location = "Building B",
            description = "Review Q4 roadmap",
            startEpochMs = startMs,
            endEpochMs = startMs + 60 * 60_000L
        )
        assertNull(nonFlight)
    }

    // ------------------------------------------------------------------ v4.3.0 FlightQueryParser

    @Test
    fun flightQueryParser_handlesExactAndTypoRoutes() {
        val today = LocalDate.of(2026, 12, 15)

        val sinMel = FlightQueryParser.parse("flgiht frm signapore to melborne 20th decmeber", today)
        assertTrue("Expected RouteQuery, got $sinMel", sinMel is ParsedFlightQuery.RouteQuery)
        sinMel as ParsedFlightQuery.RouteQuery
        assertEquals("SIN", sinMel.origin.iata)
        assertEquals("MEL", sinMel.destination.iata)
        assertEquals(LocalDate.of(2026, 12, 20), sinMel.date)
        assertTrue(sinMel.dateWasExplicit)
        assertEquals("Search Route: SIN → MEL · 20 Dec", sinMel.chipLabel)

        val blrDxb = FlightQueryParser.parse("blr to dubia tomorow", today)
        assertTrue("Expected RouteQuery, got $blrDxb", blrDxb is ParsedFlightQuery.RouteQuery)
        blrDxb as ParsedFlightQuery.RouteQuery
        assertEquals("BLR", blrDxb.origin.iata)
        assertEquals("DXB", blrDxb.destination.iata)
        assertEquals(LocalDate.of(2026, 12, 16), blrDxb.date)
        assertTrue(blrDxb.dateWasExplicit)
    }

    @Test
    fun flightQueryParser_handlesTypoFlightNumberWithYearRollover() {
        val today = LocalDate.of(2026, 12, 20)

        val parsed = FlightQueryParser.parse("emriates 406 1st jan", today)
        assertTrue("Expected FlightNumberQuery, got $parsed", parsed is ParsedFlightQuery.FlightNumberQuery)
        parsed as ParsedFlightQuery.FlightNumberQuery
        assertEquals("EK 406", parsed.flightNumber)
        assertEquals("EK", parsed.airlineCode)
        assertEquals(LocalDate.of(2027, 1, 1), parsed.date)
        assertTrue(parsed.dateWasExplicit)
        assertEquals("Lookup Flight: EK 406 · 1 Jan", parsed.chipLabel)
    }

    @Test
    fun flightQueryParser_enforcesExactOnlyThreeLetterIataAndFormatsChips() {
        val parser = FlightQueryParser.default
        val sin = parser.resolveAirport("SIN")
        assertNotNull(sin)
        assertEquals("SIN", sin!!.iata)
        // Must never fuzzy-mutate SIN into SGN or resolve unknown 3-letter codes
        assertNull(parser.resolveAirport("ZZZ"))
        assertNull(parser.resolveAirport("QXZ"))
        assertEquals("SGN", parser.resolveAirport("SGN")?.iata)

        val routeChipWithDate = FlightQueryParser.formatRouteChip("SIN", "MEL", LocalDate.of(2026, 12, 20))
        val routeChipNoDate = FlightQueryParser.formatRouteChip("BLR", "DXB", null)
        val flightChipWithDate = FlightQueryParser.formatFlightChip("EK 569", LocalDate.of(2027, 1, 1))
        val flightChipNoDate = FlightQueryParser.formatFlightChip("SQ 509", null)

        assertEquals("Search Route: SIN → MEL · 20 Dec", routeChipWithDate)
        assertTrue(routeChipNoDate.contains("BLR") && routeChipNoDate.contains("DXB"))
        assertEquals("Lookup Flight: EK 569 · 1 Jan", flightChipWithDate)
        assertTrue(flightChipNoDate.contains("SQ 509"))
    }

    // ------------------------------------------------------------------ v4.3.0 MultiFlightTicketParser

    @Test
    fun multiFlightTicketParser_segmentsFourLegRoundtripWithOvernightDedupAndSort() {
        val today = LocalDate.of(2026, 12, 10)
        val page1 = """
            EMIRATES E-TICKET RECEIPT
            Booking Reference: EK9Q4Z
            Passenger: ALEX MORGAN
            Flight EK 569
            BLR -> DXB
            Date: 15 Dec 2026
            Dep 04:30  Arr 07:05
            Terminal 2  Seat 22A

            Flight EK 406
            DXB -> MEL
            Date: 15 Dec 2026
            Dep 10:15  Arr 06:35 +1
            Terminal 3  Seat 18K
        """.trimIndent()

        // Include duplicate EK 406 across page boundary to verify dedup
        val page2 = """
            Booking Reference: EK9Q4Z
            Flight EK 406
            DXB -> MEL
            Date: 15 Dec 2026
            Dep 10:15  Arr 06:35 +1
            Terminal 3  Seat 18K

            Flight EK 407
            MEL -> DXB
            Date: 02 Jan 2027
            Dep 22:25  Arr 05:15 +1
            Terminal 2  Seat 14C

            Flight EK 568
            DXB -> BLR
            Date: 03 Jan 2027
            Dep 21:25  Arr 02:35 +1
            Terminal 3  Seat 19A
        """.trimIndent()

        // Reverse page order on input to verify chronological sorting
        val result = MultiFlightTicketParser.parseMultiPageTicket(
            barcodePayloads = emptyList(),
            ocrPages = listOf(page2, page1),
            today = today
        )

        assertTrue(result.isMultiFlight)
        assertEquals(2, result.totalPagesScanned)
        assertEquals("EK9Q4Z", result.sharedBookingRef)
        assertEquals(4, result.legs.size)

        assertEquals(
            listOf("EK 569", "EK 406", "EK 407", "EK 568"),
            result.legs.map { it.flightNumber }
        )
        assertEquals(
            listOf("BLR" to "DXB", "DXB" to "MEL", "MEL" to "DXB", "DXB" to "BLR"),
            result.legs.map { it.originIata to it.destinationIata }
        )
        assertTrue("All legs should inherit shared PNR EK9Q4Z", result.legs.all { it.bookingRef == "EK9Q4Z" })
        assertEquals(0, result.legs[0].overnightDayOffset)
        assertEquals(1, result.legs[1].overnightDayOffset)
        assertEquals(LocalDate.of(2026, 12, 16), result.legs[1].arrivalDate)
        assertEquals(1, result.legs[2].overnightDayOffset)
        assertEquals(LocalDate.of(2027, 1, 3), result.legs[2].arrivalDate)
        assertEquals(1, result.legs[3].overnightDayOffset)
        assertEquals(LocalDate.of(2027, 1, 4), result.legs[3].arrivalDate)
    }

    @Test
    fun multiFlightTicketParser_parsesMultiLegM2ToM9IataBcbp() {
        val today = LocalDate.of(2026, 12, 15)
        // Standard IATA M2 BCBP: 23-char header (M2 + 20-char name + E) + 37-char leg1 + 4-char var + 37-char leg2 + 4-char var
        val leg1Header = "M2MORGAN/ALEX         E" + "ABC123 BLRDXBEK 0569 349Y022A0001 104" + "0000"
        val leg2Block = "ABC123 DXBMELEK 0406 349J018K0002 104" + "0000"
        val m2Bcbp = leg1Header + leg2Block

        val legs = MultiFlightTicketParser.parseBcbpAllLegs(m2Bcbp, today = today)
        assertEquals(2, legs.size)
        assertEquals("EK 569", legs[0].flightNumber)
        assertEquals("BLR", legs[0].originIata)
        assertEquals("DXB", legs[0].destinationIata)
        assertEquals("22A", legs[0].seat)
        assertEquals("ABC123", legs[0].bookingRef)
        assertTrue(legs[0].parsedFromBarcode)

        assertEquals("EK 406", legs[1].flightNumber)
        assertEquals("DXB", legs[1].originIata)
        assertEquals("MEL", legs[1].destinationIata)
        assertEquals("18K", legs[1].seat)
        assertEquals("ABC123", legs[1].bookingRef)
        assertTrue(legs[1].parsedFromBarcode)

        // Verify M3 three-leg BCBP also parses all 3 legs
        val leg1M3 = "M3MORGAN/ALEX         E" + "XYZ789 BLRDXBEK 0569 349Y022A0001 104" + "0000"
        val leg2M3 = "XYZ789 DXBMELEK 0406 349J018K0002 104" + "0000"
        val leg3M3 = "XYZ789 MELDXBEK 0407 002Y014C0003 104" + "0000"
        val m3Legs = MultiFlightTicketParser.parseBcbpAllLegs(leg1M3 + leg2M3 + leg3M3, today = today)
        assertEquals(3, m3Legs.size)
        assertEquals(listOf("EK 569", "EK 406", "EK 407"), m3Legs.map { it.flightNumber })
        assertEquals(LocalDate.of(2027, 1, 2), m3Legs[2].flightDate)
    }

    // ------------------------------------------------------------------ v4.3.0 CalendarFlightScanner Location + Timezone

    @Test
    fun calendarFlightScanner_resolvesFlightToCityWithEventLocationAndPreservesTimezones() {
        val dep1 = Instant.parse("2026-12-20T23:00:00Z").toEpochMilli()
        val arr1 = Instant.parse("2026-12-21T03:05:00Z").toEpochMilli()

        val ek569 = CalendarFlightScanner.parseCalendarEvent(
            eventId = 201L,
            title = "Flight to Dubai (EK 569)",
            description = "Emirates booking EK9Q4Z",
            location = "Bengaluru BLR",
            startEpochMs = dep1,
            endEpochMs = arr1,
            eventTimezone = "Asia/Kolkata",
            eventEndTimezone = "Asia/Dubai"
        )
        assertNotNull(ek569)
        assertEquals("EK 569", ek569!!.flightNumber)
        assertEquals("BLR", ek569.origin?.iata)
        assertEquals("DXB", ek569.destination?.iata)
        assertEquals("Asia/Kolkata", ek569.eventTimezone)
        assertEquals("Asia/Dubai", ek569.eventEndTimezone)
        assertEquals(dep1, ek569.departureEpochMs)
        assertEquals(arr1, ek569.arrivalEpochMs)

        val dep2 = Instant.parse("2026-12-21T06:15:00Z").toEpochMilli()
        val arr2 = Instant.parse("2026-12-21T19:35:00Z").toEpochMilli()
        val ek406 = CalendarFlightScanner.parseCalendarEvent(
            eventId = 202L,
            title = "Flight to Melbourne (EK 406)",
            description = "Emirates booking EK9Q4Z",
            location = "Dubai DXB",
            startEpochMs = dep2,
            endEpochMs = arr2,
            eventTimezone = "Asia/Dubai",
            eventEndTimezone = "Australia/Melbourne"
        )
        assertNotNull(ek406)
        assertEquals("EK 406", ek406!!.flightNumber)
        assertEquals("DXB", ek406.origin?.iata)
        assertEquals("MEL", ek406.destination?.iata)
        assertEquals("Asia/Dubai", ek406.eventTimezone)
        assertEquals("Australia/Melbourne", ek406.eventEndTimezone)
        assertEquals(dep2, ek406.departureEpochMs)
        assertEquals(arr2, ek406.arrivalEpochMs)
    }

    // ------------------------------------------------------------------ v4.3.0 FlightCsvExporter <-> FlightCsvImporter Round-Trip

    @Test
    fun flightCsvExporterAndImporter_losslessRoundTripWithEscapingAndUniversalHeaders() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val mel = AirportDirectory.findByIata("MEL")!!

        val f1 = FlightFactory.create(
            flightNumber = "EK 569",
            origin = blr,
            destination = dxb,
            date = LocalDate.of(2026, 12, 20),
            departureLocal = LocalTime.of(4, 30),
            arrivalLocal = LocalTime.of(7, 5),
            terminal = "2",
            gate = "B14",
            seat = "22A",
            bookingRef = "EK9Q4Z",
            sourceNote = "Window, \"extra\" legroom"
        ).copy(
            aircraftType = "B77W",
            tailNumber = "A6-EGA",
            inboundAircraftNote = "Window, \"extra\" legroom"
        )
        val f2 = FlightFactory.create(
            flightNumber = "EK 406",
            origin = dxb,
            destination = mel,
            date = LocalDate.of(2026, 12, 20),
            departureLocal = LocalTime.of(10, 15),
            arrivalLocal = LocalTime.of(6, 35),
            terminal = "3",
            gate = "A12",
            seat = "18K",
            bookingRef = "EK9Q4Z",
            sourceNote = "Overnight"
        ).copy(
            aircraftType = "A388",
            tailNumber = "A6-EUZ"
        )

        assertEquals(""""Window, ""extra"" legroom"""", FlightCsvExporter.escapeField("Window, \"extra\" legroom"))

        val csv = FlightCsvExporter.exportToString(listOf(f1, f2))
        val lines = csv.trimEnd('\r', '\n').lines()
        assertEquals(FlightCsvExporter.HEADER_LINE, lines.first())
        assertEquals(3, lines.size)
        assertTrue(csv.contains("A6-EGA"))
        assertTrue(csv.contains("A6-EUZ"))
        assertTrue(csv.contains(""""Terminal 2 | Gate B14 | PNR EK9Q4Z | Window, ""extra"" legroom""""))

        val imported = FlightCsvImporter.parseCsv(csv)
        assertEquals(2, imported.size)

        assertEquals("EK 569", imported[0].flightNumber)
        assertEquals("BLR", imported[0].origin.iata)
        assertEquals("DXB", imported[0].destination.iata)
        assertEquals(LocalDate.of(2026, 12, 20), imported[0].date)
        assertEquals(LocalTime.of(4, 30), imported[0].departureLocal)
        assertEquals(LocalTime.of(7, 5), imported[0].arrivalLocal)
        assertEquals("B77W", imported[0].aircraftType)
        assertEquals("22A", imported[0].seat)

        assertEquals("EK 406", imported[1].flightNumber)
        assertEquals("DXB", imported[1].origin.iata)
        assertEquals("MEL", imported[1].destination.iata)
        assertEquals("A388", imported[1].aircraftType)
        assertEquals("18K", imported[1].seat)
    }

    // ------------------------------------------------------------------ v4.3.0 FlightShareCodec

    @Test
    fun flightShareCodec_roundTripPrivacyToggleExtractionCsvAndDuplicateDetection() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val flight = FlightFactory.create(
            flightNumber = "EK 569",
            origin = blr,
            destination = dxb,
            date = LocalDate.of(2026, 12, 20),
            departureLocal = LocalTime.of(4, 30),
            arrivalLocal = LocalTime.of(7, 5),
            terminal = "2",
            gate = "B14",
            seat = "22A",
            bookingRef = "PNR77X"
        ).copy(
            arrivalTerminal = "3",
            arrivalGate = "C5",
            aircraftType = "B77W",
            tailNumber = "A6-EGA"
        )

        // 1) Privacy toggle OFF (default) strips seat & bookingRef/PNR
        val linkPrivate = FlightShareCodec.encode(flight, includePrivate = false)
        assertTrue(linkPrivate.startsWith("skypulse://import?v=1&d="))
        val decodedPrivate = FlightShareCodec.decodeUri(linkPrivate)
        assertNotNull(decodedPrivate)
        assertEquals("EK 569", decodedPrivate!!.flightNumber)
        assertEquals("BLR", decodedPrivate.originIata)
        assertEquals("DXB", decodedPrivate.destinationIata)
        assertEquals("2", decodedPrivate.terminal)
        assertEquals("B14", decodedPrivate.gate)
        assertEquals("3", decodedPrivate.arrivalTerminal)
        assertEquals("C5", decodedPrivate.arrivalGate)
        assertEquals("B77W", decodedPrivate.aircraftType)
        assertEquals("A6-EGA", decodedPrivate.registration)
        assertEquals("", decodedPrivate.seat)
        assertEquals("", decodedPrivate.bookingRef)

        // 2) Privacy toggle ON preserves seat & bookingRef/PNR
        val linkFull = FlightShareCodec.encode(flight, includePrivate = true)
        val decodedFull = FlightShareCodec.decodeUri(linkFull)
        assertNotNull(decodedFull)
        assertEquals("22A", decodedFull!!.seat)
        assertEquals("PNR77X", decodedFull.bookingRef)
        assertEquals(flight.departureEpochMs, decodedFull.departureEpochMs)
        assertEquals(flight.arrivalEpochMs, decodedFull.arrivalEpochMs)

        // 3) extractFromText finds link buried in WhatsApp / SMS noise
        val whatsappMessage = "Hey! Here's my flight to Dubai tomorrow ✈️\n$linkFull\nSee you at Arrivals!"
        val extracted = FlightShareCodec.extractFromText(whatsappMessage)
        assertNotNull(extracted)
        assertEquals("EK 569", extracted!!.flightNumber)
        assertEquals("PNR77X", extracted.bookingRef)
        assertNull(FlightShareCodec.extractFromText("No link in this message at all"))

        // 4) exportSingleFlightCsv round-trips through FlightCsvImporter
        val singleCsv = FlightCsvExporter.exportSingleFlightCsv(flight)
        val parsedSingle = FlightCsvImporter.parseCsv(singleCsv)
        assertEquals(1, parsedSingle.size)
        assertEquals("EK 569", parsedSingle[0].flightNumber)
        assertEquals("BLR", parsedSingle[0].origin.iata)
        assertEquals("DXB", parsedSingle[0].destination.iata)
        assertEquals("22A", parsedSingle[0].seat)

        // 5) isDuplicate matches same flightNumber + date + origin + dest, rejects non-duplicates
        assertTrue(FlightShareCodec.isDuplicate(decodedPrivate, listOf(flight)))
        val differentDate = flight.copy(
            id = "other-date",
            departureEpochMs = flight.departureEpochMs + 86_400_000L,
            arrivalEpochMs = flight.arrivalEpochMs + 86_400_000L
        )
        val differentNumber = flight.copy(id = "other-num", flightNumber = "EK 568")
        val differentRoute = FlightFactory.create("EK 569", dxb, blr, LocalDate.of(2026, 12, 20), LocalTime.of(4, 30), LocalTime.of(7, 5))
        assertFalse(FlightShareCodec.isDuplicate(decodedPrivate, listOf(differentDate)))
        assertFalse(FlightShareCodec.isDuplicate(decodedPrivate, listOf(differentNumber)))
        assertFalse(FlightShareCodec.isDuplicate(decodedPrivate, listOf(differentRoute)))
        assertFalse(FlightShareCodec.isDuplicate(decodedPrivate, emptyList()))
    }

    // ------------------------------------------------------------------ v4.3.0 AppUpdateManager v3.1 Rotation Cert Check

    @Test
    fun appUpdateManager_hasMatchingSigningCertificateSupportsV31RotationAndNormalization() {
        val releaseCert = "C6:7E:99:CE:CE:CE:B0:38:FB:3F:44:C8:70:4C:4D:70:3A:32:A0:6D:84:3E:DD:E3:15:48:E6:CC:77:7E:DD:E7"
        val debugCert = "3D:DF:25:1A:89:59:CA:54:E5:F7:86:50:29:37:D5:E3:8C:83:15:15:60:4C:7C:B1:D0:70:AD:5B:F3:CE:A9:98"
        val unrelatedCert = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99"

        val releaseCompact = releaseCert.replace(":", "").lowercase()
        val debugCompact = debugCert.replace(":", "").lowercase()

        // 1) Older debug-signed install matches v3.1-rotated APK via apkHistoryDigests
        assertTrue(
            AppUpdateManager.hasMatchingSigningCertificate(
                installedDigests = setOf(debugCompact),
                apkCurrentDigest = releaseCompact,
                apkHistoryDigests = setOf(debugCert, releaseCert)
            )
        )

        // 2) Same-cert install matches via apkCurrentDigest (with mixed case/colons)
        assertTrue(
            AppUpdateManager.hasMatchingSigningCertificate(
                installedDigests = setOf(releaseCert.lowercase()),
                apkCurrentDigest = releaseCert,
                apkHistoryDigests = emptySet()
            )
        )

        // 3) Unrelated cert returns false
        assertFalse(
            AppUpdateManager.hasMatchingSigningCertificate(
                installedDigests = setOf(unrelatedCert),
                apkCurrentDigest = releaseCompact,
                apkHistoryDigests = setOf(debugCompact, releaseCompact)
            )
        )

        // 4) Missing archive digests fail open (consistent with existing 2-arg contract)
        assertTrue(
            AppUpdateManager.hasMatchingSigningCertificate(
                installedDigests = setOf(debugCompact),
                apkCurrentDigest = null,
                apkHistoryDigests = emptySet()
            )
        )
    }

    // ------------------------------------------------------------------ v4.3.0 LiveFlightNotificationManager

    @Test
    fun liveFlightNotificationManager_phaseChipContentAndDiffGate() {
        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val base = FlightFactory.create(
            flightNumber = "EK 569",
            origin = blr,
            destination = dxb,
            date = LocalDate.of(2026, 12, 20),
            departureLocal = LocalTime.of(4, 30),
            arrivalLocal = LocalTime.of(7, 5),
            terminal = "2",
            gate = "B14",
            seat = "14A",
            bookingRef = "ABC123"
        )
        val depMs = base.departureEpochMs
        val midMs = (base.departureEpochMs + base.arrivalEpochMs) / 2
        val wx = AirportWeather(
            iata = "DXB",
            icao = "OMDB",
            tempCelsius = 26.0,
            windSpeedKnots = 8,
            conditionSummary = "Clear",
            fetchedAtEpochMs = midMs
        )

        // phaseFor mapping
        assertEquals(NotificationPhase.PRE_DEPARTURE, LiveFlightNotificationManager.phaseFor(FlightStatus.SCHEDULED))
        assertEquals(NotificationPhase.PRE_DEPARTURE, LiveFlightNotificationManager.phaseFor(FlightStatus.BOARDING))
        assertEquals(NotificationPhase.PRE_DEPARTURE, LiveFlightNotificationManager.phaseFor(FlightStatus.DELAYED))
        assertEquals(NotificationPhase.IN_FLIGHT, LiveFlightNotificationManager.phaseFor(FlightStatus.DEPARTED))
        assertEquals(NotificationPhase.IN_FLIGHT, LiveFlightNotificationManager.phaseFor(FlightStatus.IN_FLIGHT))
        assertEquals(NotificationPhase.IN_FLIGHT, LiveFlightNotificationManager.phaseFor(FlightStatus.APPROACH))
        assertEquals(NotificationPhase.LANDED, LiveFlightNotificationManager.phaseFor(FlightStatus.LANDED))
        assertEquals(NotificationPhase.CANCELLED, LiveFlightNotificationManager.phaseFor(FlightStatus.CANCELLED))

        // 1) Pre-departure (SCHEDULED) with T2 Gate B14 + Seat 14A + delay suffix
        val scheduled = base.copy(status = FlightStatus.SCHEDULED, minutesToDeparture = 135, delayMinutes = 25)
        assertEquals("G·B14", LiveFlightNotificationManager.compactStatusChip(scheduled))
        assertEquals("Gate A1", LiveFlightNotificationManager.compactStatusChip(scheduled.copy(gate = "A1")))
        val schedContent = LiveFlightNotificationManager.buildNotificationContent(scheduled, nowMs = depMs - 135 * 60_000L)
        assertEquals("EK 569 · BLR → DXB · +25m", schedContent.title)
        assertTrue(schedContent.detailText.contains("Boards"))
        assertTrue(schedContent.detailText.contains("Departs"))
        assertTrue(schedContent.detailText.contains("T2 Gate B14"))
        assertTrue(schedContent.detailText.contains("Seat 14A"))
        assertEquals("", schedContent.subText)

        // 2) Boarding
        val boarding = base.copy(status = FlightStatus.BOARDING, minutesToDeparture = 18)
        assertEquals("G·B14", LiveFlightNotificationManager.compactStatusChip(boarding))
        val boardingContent = LiveFlightNotificationManager.buildNotificationContent(boarding, nowMs = depMs - 18 * 60_000L)
        assertEquals(NotificationPhase.PRE_DEPARTURE, boardingContent.phase)
        assertEquals("BOARDING · EK 569 (BLR → DXB)", boardingContent.title)
        assertTrue(boardingContent.detailText.contains("T2 Gate B14"))
        assertTrue(boardingContent.detailText.contains("in 18m"))
        assertTrue(boardingContent.detailText.contains("Seat 14A"))
        assertEquals("", boardingContent.subText)

        // 3) Taxi / Departed
        val taxi = base.copy(status = FlightStatus.DEPARTED, altitudeFeet = 0, progressPercent = 5)
        assertEquals("TAXI", LiveFlightNotificationManager.compactStatusChip(taxi))
        val taxiContent = LiveFlightNotificationManager.buildNotificationContent(taxi, nowMs = depMs + 5 * 60_000L)
        assertTrue(taxiContent.detailText.contains("Taxiing"))
        assertTrue(taxiContent.detailText.contains("Est. arrival"))
        assertTrue(taxiContent.detailText.contains("Seat 14A"))

        // 4) In-flight with fresh ADS-B fix & METAR (no dep gate/boarding clutter!)
        val freshLive = LiveFix(18.0, 66.0, 38000, 490, onGround = false, progressPercent = 52, atEpochMs = midMs - 60_000L)
        val inFlight = base.copy(
            status = FlightStatus.IN_FLIGHT,
            minutesToArrival = 134,
            altitudeFeet = 38000,
            speedKnots = 490,
            progressPercent = 52,
            arrivalTerminal = "3",
            arrivalGate = "A12",
            live = freshLive
        )
        assertEquals("2h14m", LiveFlightNotificationManager.compactStatusChip(inFlight))
        val inFlightContent = LiveFlightNotificationManager.buildNotificationContent(inFlight, destWeather = wx, useMetricUnits = true, nowMs = midMs)
        assertEquals(NotificationPhase.IN_FLIGHT, inFlightContent.phase)
        assertEquals("EK 569 · BLR → DXB", inFlightContent.title)
        assertTrue(inFlightContent.detailText.contains("Lands in 2h 14m"))
        assertTrue(inFlightContent.detailText.contains("T3 Gate A12"))
        assertTrue(inFlightContent.detailText.contains("38,000 ft"))
        assertTrue(inFlightContent.detailText.contains("490 kt"))
        assertTrue(inFlightContent.detailText.contains("DXB 26°C"))
        assertFalse("Airborne notification must omit departure gate", inFlightContent.detailText.contains("B14"))
        assertFalse("Airborne notification must omit boarding time", inFlightContent.detailText.contains("Boards"))
        assertEquals("", inFlightContent.subText)

        // Stale live fix suppresses altitude/speed telemetry
        val staleInFlight = inFlight.copy(live = freshLive.copy(atEpochMs = midMs - 4 * 3_600_000L))
        val staleContent = LiveFlightNotificationManager.buildNotificationContent(staleInFlight, destWeather = wx, nowMs = midMs)
        assertFalse("Stale fix must suppress altitude", staleContent.detailText.contains("38,000 ft"))
        assertFalse("Stale fix must suppress speed", staleContent.detailText.contains("490 kt"))

        // 5) Approach
        val approach = inFlight.copy(status = FlightStatus.APPROACH, minutesToArrival = 15, progressPercent = 94)
        val approachContent = LiveFlightNotificationManager.buildNotificationContent(approach, destWeather = wx, nowMs = midMs)
        assertEquals("APPROACH · EK 569", approachContent.title)

        // 6) Landed
        val landed = base.copy(
            status = FlightStatus.LANDED,
            progressPercent = 100,
            arrivalTerminal = "3",
            arrivalGate = "A12",
            baggageBelt = "7"
        )
        assertEquals("Belt 7", LiveFlightNotificationManager.compactStatusChip(landed))
        assertEquals("LANDED", LiveFlightNotificationManager.compactStatusChip(landed.copy(baggageBelt = "")))
        val landedContent = LiveFlightNotificationManager.buildNotificationContent(landed, destWeather = wx, nowMs = base.arrivalEpochMs + 5 * 60_000L)
        assertEquals(NotificationPhase.LANDED, landedContent.phase)
        assertEquals("LANDED · EK 569 at DXB", landedContent.title)
        assertEquals(100, landedContent.progressPercent)
        assertTrue(landedContent.detailText.contains("Arrived"))
        assertTrue(landedContent.detailText.contains("Baggage Belt 7"))
        assertTrue(landedContent.detailText.contains("DXB 26°C"))

        // 7) Cancelled
        val cancelled = base.copy(status = FlightStatus.CANCELLED)
        assertEquals("CANCEL", LiveFlightNotificationManager.compactStatusChip(cancelled))
        val cancelledContent = LiveFlightNotificationManager.buildNotificationContent(cancelled, nowMs = depMs)
        assertEquals(NotificationPhase.CANCELLED, cancelledContent.phase)
        assertEquals("CANCELLED · EK 569 (BLR → DXB)", cancelledContent.title)
        assertEquals(0, cancelledContent.progressPercent)
        assertTrue(cancelledContent.detailText.contains("Check airline for rebooking"))
        assertTrue(cancelledContent.detailText.contains("Ref ABC123"))

        // All compact chips strictly <= 7 chars
        for (sample in listOf(scheduled, boarding, taxi, inFlight, approach, landed, cancelled)) {
            val chip = LiveFlightNotificationManager.compactStatusChip(sample)
            assertTrue("Chip '$chip' exceeded 7 chars", chip.length <= 7)
        }

        // Diff-gate
        val sig1 = LiveFlightNotificationManager.signature(inFlight, destWeather = wx, nowMs = midMs)
        val sig1Same = LiveFlightNotificationManager.signature(inFlight, destWeather = wx, nowMs = midMs)
        val sig2 = LiveFlightNotificationManager.signature(inFlight.copy(progressPercent = 53), destWeather = wx, nowMs = midMs)
        assertTrue(LiveFlightNotificationManager.shouldNotify(null, sig1))
        assertFalse(LiveFlightNotificationManager.shouldNotify(sig1, sig1Same))
        assertTrue(LiveFlightNotificationManager.shouldNotify(sig1, sig2))
    }

    // ------------------------------------------------------------------ v4.3.0 SkyPulseFlightWidget Theme & Diff-Gate

    @Test
    fun widgetThemeResolver_resolvesThemesSignaturesAndDiffGate() {
        assertEquals(WidgetTheme.TRANSPARENT, WidgetThemeResolver.fromStorageKey("transparent"))
        assertEquals(WidgetTheme.BLACK, WidgetThemeResolver.fromStorageKey("black"))
        assertEquals(WidgetTheme.WHITE, WidgetThemeResolver.fromStorageKey("WHITE"))
        assertEquals(WidgetTheme.SYSTEM, WidgetThemeResolver.fromStorageKey("system"))
        assertEquals(WidgetTheme.TRANSPARENT, WidgetThemeResolver.fromStorageKey("unknown"))
        assertEquals(WidgetTheme.TRANSPARENT, WidgetThemeResolver.fromStorageKey(null))

        val glassDark = WidgetThemeResolver.resolvePalette(WidgetTheme.TRANSPARENT, systemIsDark = true)
        assertTrue(glassDark.isDark)
        assertEquals(WidgetThemeResolver.TRANSPARENT_DARK_PALETTE, glassDark)

        val glassLight = WidgetThemeResolver.resolvePalette(WidgetTheme.TRANSPARENT, systemIsDark = false)
        assertFalse(glassLight.isDark)
        assertEquals(WidgetThemeResolver.TRANSPARENT_LIGHT_PALETTE, glassLight)

        val black = WidgetThemeResolver.resolvePalette(WidgetTheme.BLACK, systemIsDark = false)
        assertTrue(black.isDark)
        assertEquals(0xFF0A0A0CL, black.backgroundArgb)

        val white = WidgetThemeResolver.resolvePalette(WidgetTheme.WHITE, systemIsDark = true)
        assertFalse(white.isDark)
        assertEquals(0xFFFFFFFFL, white.backgroundArgb)

        val sysLight = WidgetThemeResolver.resolvePalette(WidgetTheme.SYSTEM, systemIsDark = false)
        assertFalse(sysLight.isDark)
        assertEquals(0xFFFFFFFFL, sysLight.backgroundArgb)

        val sysDark = WidgetThemeResolver.resolvePalette(WidgetTheme.SYSTEM, systemIsDark = true)
        assertTrue(sysDark.isDark)
        assertEquals(0xFF0A0A0CL, sysDark.backgroundArgb)

        // Form factors & corner radii (2x1 stadium pill vs 2x2/4x2/4x3 squircle)
        assertEquals(44, WidgetThemeResolver.resolveCornerRadiusDp(WidgetFormFactor.SIZE_2X1))
        assertEquals(28, WidgetThemeResolver.resolveCornerRadiusDp(WidgetFormFactor.SIZE_2X2))
        assertEquals(28, WidgetThemeResolver.resolveCornerRadiusDp(WidgetFormFactor.SIZE_4X2))
        assertEquals(28, WidgetThemeResolver.resolveCornerRadiusDp(WidgetFormFactor.SIZE_4X3))
        assertEquals(WidgetFormFactor.SIZE_2X1, WidgetThemeResolver.resolveFormFactor("com.skypulse.flighttracker.ui.widget.SkyPulseWidget2x1Receiver"))
        assertEquals(WidgetFormFactor.SIZE_2X2, WidgetThemeResolver.resolveFormFactor("com.skypulse.flighttracker.ui.widget.SkyPulseWidget2x2Receiver"))
        assertEquals(WidgetFormFactor.SIZE_4X2, WidgetThemeResolver.resolveFormFactor("com.skypulse.flighttracker.ui.widget.SkyPulseWidget4x2Receiver"))
        assertEquals(WidgetFormFactor.SIZE_4X3, WidgetThemeResolver.resolveFormFactor("com.skypulse.flighttracker.ui.widget.SkyPulseFlightWidgetReceiver"))
        assertEquals(WidgetFormFactor.SIZE_4X3, WidgetThemeResolver.resolveFormFactor(null))

        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val flight = FlightFactory.create("EK 569", blr, dxb, LocalDate.of(2026, 12, 20), LocalTime.of(4, 30), LocalTime.of(7, 5))

        val emptySig = WidgetThemeResolver.computeSignature(null, WidgetTheme.BLACK)
        val sigA = WidgetThemeResolver.computeSignature(flight, WidgetTheme.BLACK)
        val sigASame = WidgetThemeResolver.computeSignature(flight, WidgetTheme.BLACK)
        val sigThemeChanged = WidgetThemeResolver.computeSignature(flight, WidgetTheme.WHITE)
        val sigProgressChanged = WidgetThemeResolver.computeSignature(flight.copy(progressPercent = 40), WidgetTheme.BLACK)

        assertTrue(emptySig.startsWith("empty|black|"))
        assertTrue(WidgetThemeResolver.shouldUpdateWidget(null, sigA))
        assertFalse(WidgetThemeResolver.shouldUpdateWidget(sigA, sigASame))
        assertTrue(WidgetThemeResolver.shouldUpdateWidget(sigA, sigThemeChanged))
        assertTrue(WidgetThemeResolver.shouldUpdateWidget(sigA, sigProgressChanged))

        // v4.3.2 compact 2x1 3-line pill helpers (status badge <= 7 chars, phase-aware subline, zero placeholders)
        val sched2x1 = flight.copy(status = FlightStatus.SCHEDULED, terminal = "2", gate = "B14", minutesToDeparture = 135)
        assertEquals("2h15m", WidgetThemeResolver.compact2x1StatusBadge(sched2x1))
        assertTrue(WidgetThemeResolver.buildCompact2x1Subline(sched2x1).contains("Dep"))
        assertTrue(WidgetThemeResolver.buildCompact2x1Subline(sched2x1).contains("T2 B14"))

        val boarding2x1 = flight.copy(status = FlightStatus.BOARDING, terminal = "2", gate = "A1")
        assertEquals("Gate A1", WidgetThemeResolver.compact2x1StatusBadge(boarding2x1))
        assertEquals("BOARD", WidgetThemeResolver.compact2x1StatusBadge(boarding2x1.copy(gate = "")))

        val taxi2x1 = flight.copy(status = FlightStatus.DEPARTED, altitudeFeet = 0, progressPercent = 5)
        assertEquals("TAXI", WidgetThemeResolver.compact2x1StatusBadge(taxi2x1))
        assertTrue(WidgetThemeResolver.buildCompact2x1Subline(taxi2x1).contains("Taxi"))

        val inFlight2x1 = flight.copy(status = FlightStatus.IN_FLIGHT, minutesToArrival = 134, arrivalTerminal = "3", arrivalGate = "A12")
        assertEquals("2h14m", WidgetThemeResolver.compact2x1StatusBadge(inFlight2x1))
        assertTrue(WidgetThemeResolver.buildCompact2x1Subline(inFlight2x1).contains("T3 A12"))

        val landed2x1 = flight.copy(status = FlightStatus.LANDED, baggageBelt = "4")
        assertEquals("Belt 4", WidgetThemeResolver.compact2x1StatusBadge(landed2x1))
        assertTrue(WidgetThemeResolver.buildCompact2x1Subline(landed2x1).contains("Belt 4"))

        val cancelled2x1 = flight.copy(status = FlightStatus.CANCELLED)
        assertEquals("CNCL", WidgetThemeResolver.compact2x1StatusBadge(cancelled2x1))
        assertEquals("Cancelled · Rebook", WidgetThemeResolver.buildCompact2x1Subline(cancelled2x1))

        for (sample in listOf(sched2x1, boarding2x1, taxi2x1, inFlight2x1, landed2x1, cancelled2x1)) {
            val badge = WidgetThemeResolver.compact2x1StatusBadge(sample)
            val sub = WidgetThemeResolver.buildCompact2x1Subline(sample)
            assertTrue("2x1 badge '$badge' exceeded 7 chars", badge.length <= 7)
            assertFalse("2x1 subline '$sub' leaked placeholder", sub.contains("N/A") || sub.contains("TBD") || sub.contains("—"))
        }
    }

    // ------------------------------------------------------------------ v4.3.0 AppSettings.reducedBlur, AppConfig.USER_AGENT & Motion.pullToMapOffset

    @Test
    fun appSettingsReducedBlur_defaultsFalseAndDeserializesLegacyJson() = runTest {
        assertFalse(AppSettings().reducedBlur)

        val dir = tempFolder.newFolder("reduced_blur_legacy")
        // Legacy settings JSON missing `reducedBlur`
        File(dir, "skypulse_settings_v2.json").writeText(
            """{"providerMode":"OPENSKY","useMetricUnits":true,"themeMode":"DARK"}"""
        )
        val repo = FlightRepository(dir, InMemorySecretStore())
        repo.initialize()
        assertFalse(repo.settings.value.reducedBlur)
        assertEquals(ThemeMode.DARK, repo.settings.value.themeMode)

        repo.updateSettings(repo.settings.value.copy(reducedBlur = true))
        val reloaded = FlightRepository(dir, InMemorySecretStore())
        reloaded.initialize()
        assertTrue(reloaded.settings.value.reducedBlur)
    }

    @Test
    fun appConfigUserAgent_isDynamicAndPullToMapOffsetClampsSafely() {
        assertEquals("SkyPulse/${BuildConfig.VERSION_NAME} (Android)", AppConfig.USER_AGENT)
        assertEquals("4.3.4", BuildConfig.VERSION_NAME)
        assertEquals(24, BuildConfig.VERSION_CODE)

        val maxPx = AppConfig.PULL_TO_MAP_MAX_OFFSET_DP
        assertEquals(0f, pullToMapOffset(0f, maxPx), 1e-4f)
        assertEquals(0f, pullToMapOffset(-100f, maxPx), 1e-4f)
        assertEquals(0f, pullToMapOffset(Float.NaN, maxPx), 1e-4f)
        assertEquals(0f, pullToMapOffset(Float.POSITIVE_INFINITY, maxPx), 1e-4f)

        val casualTug = pullToMapOffset(120f, maxPx)
        val deliberatePull = pullToMapOffset(300f, maxPx)
        val heavyPull = pullToMapOffset(1000f, maxPx)
        val extremePull = pullToMapOffset(100_000f, maxPx)
        assertTrue("Casual 120dp tug should stay below threshold, got $casualTug", casualTug < AppConfig.PULL_TO_MAP_THRESHOLD_DP)
        assertTrue("Deliberate 300dp swipe should reach threshold (${AppConfig.PULL_TO_MAP_THRESHOLD_DP}), got $deliberatePull", deliberatePull >= AppConfig.PULL_TO_MAP_THRESHOLD_DP)
        assertTrue("Expected monotonic resistance", heavyPull > deliberatePull)
        assertTrue("Expected asymptotic cap below maxPx ($maxPx), got $extremePull", extremePull in 1f..maxPx)
    }

    // ------------------------------------------------------------------ v4.3.3 Motion Playbook & 120 Hz Invariants

    @Test
    fun motionSpec_enforcesEasingCurvesFrequencyHierarchyAndReducedMotion() {
        // 1) Enter/exit ease-out starts fast and settles smoothly (strictly concave / ahead of linear)
        val eo = SkyPulseMotionSpec.EaseOutControlPoints
        val eoEarly = SkyPulseMotionSpec.evalCubicBezier(0.20f, eo[0], eo[1], eo[2], eo[3])
        val eoMid = SkyPulseMotionSpec.evalCubicBezier(0.50f, eo[0], eo[1], eo[2], eo[3])
        val eoLate = SkyPulseMotionSpec.evalCubicBezier(0.80f, eo[0], eo[1], eo[2], eo[3])
        assertTrue("Ease-out should start aggressively ahead of linear at t=0.20, got $eoEarly", eoEarly > 0.45f)
        assertTrue("Ease-out should be strictly monotonic", eoEarly < eoMid && eoMid < eoLate && eoLate < 1f)
        assertEquals(0f, SkyPulseMotionSpec.evalCubicBezier(0f, eo[0], eo[1], eo[2], eo[3]), 1e-4f)
        assertEquals(1f, SkyPulseMotionSpec.evalCubicBezier(1f, eo[0], eo[1], eo[2], eo[3]), 1e-4f)

        // 2) In-place travel ease-in-out is symmetric around (0.5, 0.5) and calmer at start
        val eio = SkyPulseMotionSpec.EaseInOutControlPoints
        val eioEarly = SkyPulseMotionSpec.evalCubicBezier(0.20f, eio[0], eio[1], eio[2], eio[3])
        val eioMid = SkyPulseMotionSpec.evalCubicBezier(0.50f, eio[0], eio[1], eio[2], eio[3])
        val eioLate = SkyPulseMotionSpec.evalCubicBezier(0.80f, eio[0], eio[1], eio[2], eio[3])
        assertTrue("Ease-in-out should accelerate more gently than ease-out at t=0.20", eioEarly < eoEarly)
        assertEquals(0.5f, eioMid, 0.01f)
        assertEquals(1f, eioEarly + eioLate, 0.01f)

        // 3) High-frequency utility springs settle faster than spatial/gentle curves with minimal/zero bounce
        assertTrue(SkyPulseMotionSpec.UTILITY_STIFFNESS > SkyPulseMotionSpec.SPATIAL_STIFFNESS)
        assertTrue(SkyPulseMotionSpec.SPATIAL_STIFFNESS > SkyPulseMotionSpec.GENTLE_STIFFNESS)
        assertTrue(SkyPulseMotionSpec.SHEET_CLOSE_STIFFNESS > SkyPulseMotionSpec.SHEET_OPEN_STIFFNESS)
        assertTrue("Utility spring must stay near-critically damped", SkyPulseMotionSpec.UTILITY_DAMPING >= 0.92f)
        assertEquals("Sheet close must have zero bounce", 1.0f, SkyPulseMotionSpec.SHEET_CLOSE_DAMPING, 1e-4f)
        assertEquals("Effect/alpha transitions must have zero bounce", 1.0f, SkyPulseMotionSpec.EFFECT_DAMPING, 1e-4f)

        // 4) Utility UI durations stay well under 300 ms
        for (ms in listOf(SkyPulseMotionSpec.BANNER_EXIT_MS, SkyPulseMotionSpec.BANNER_FADE_MS, SkyPulseMotionSpec.UTILITY_FADE_MS, SkyPulseMotionSpec.TAB_EXIT_MS)) {
            assertTrue("Utility duration ${ms}ms must be in 1..250ms", ms in 1..250)
        }

        // 5) Reduced-motion accessibility collapses durations & detects disabled/invalid animator scales
        assertTrue(SkyPulseMotionSpec.shouldReduceMotion(0f))
        assertTrue(SkyPulseMotionSpec.shouldReduceMotion(-1f))
        assertTrue(SkyPulseMotionSpec.shouldReduceMotion(Float.NaN))
        assertFalse(SkyPulseMotionSpec.shouldReduceMotion(0.5f))
        assertFalse(SkyPulseMotionSpec.shouldReduceMotion(1.0f))
        assertEquals(0, SkyPulseMotionSpec.durationMs(560, reducedMotion = true))
        assertEquals(560, SkyPulseMotionSpec.durationMs(560, reducedMotion = false))
        assertEquals(0, SkyPulseMotionSpec.durationMs(-10, reducedMotion = false))

        // 6) Map pacing targets 120 Hz normally, 60 Hz under reduced blur / power saver
        assertEquals(8_000_000L, SkyPulseMotionSpec.mapFrameIntervalNs(reducedBlur = false))
        assertEquals(16_000_000L, SkyPulseMotionSpec.mapFrameIntervalNs(reducedBlur = true))

        // 7) Radar completion beat fires strictly on syncing: true -> false
        assertFalse(SkyPulseMotionSpec.shouldTriggerSyncCompleteBeat(wasSyncing = false, isSyncing = false))
        assertFalse(SkyPulseMotionSpec.shouldTriggerSyncCompleteBeat(wasSyncing = false, isSyncing = true))
        assertFalse(SkyPulseMotionSpec.shouldTriggerSyncCompleteBeat(wasSyncing = true, isSyncing = true))
        assertTrue(SkyPulseMotionSpec.shouldTriggerSyncCompleteBeat(wasSyncing = true, isSyncing = false))

        // 8) Cold-start guard stays strictly one-shot and skips under reduced motion
        ColdStartAnimationGuard.resetForTest()
        assertTrue("First normal cold launch should play once", ColdStartAnimationGuard.consumeShouldPlay(1.0f))
        assertFalse("Warm resume must never replay cold-start takeoff", ColdStartAnimationGuard.consumeShouldPlay(1.0f))
        ColdStartAnimationGuard.resetForTest()
        assertFalse("Reduced-motion cold launch must skip takeoff", ColdStartAnimationGuard.consumeShouldPlay(0f))
        assertFalse("Guard remains consumed after reduced-motion skip", ColdStartAnimationGuard.consumeShouldPlay(1.0f))
        ColdStartAnimationGuard.resetForTest()
    }

    // ------------------------------------------------------------------ v4.3.4 Tablet Layout, Passport Logic & Play-Safe Scheduler

    @Test
    fun layoutMetrics_classifiesPhoneTabletPortraitAndLandscape() {
        val phone = computeSkyPulseLayoutMetrics(412, 915)
        assertFalse(phone.isTabletLandscape)
        assertFalse(phone.isTabletPortrait)
        assertFalse(phone.isWideTablet)
        assertEquals(1, phone.passportColumns)

        val tabPortrait = computeSkyPulseLayoutMetrics(823, 1316) // SM-X510 portrait
        assertFalse(tabPortrait.isTabletLandscape)
        assertTrue(tabPortrait.isTabletPortrait)
        assertEquals(1, tabPortrait.passportColumns)

        val tabLandscape = computeSkyPulseLayoutMetrics(1316, 823) // SM-X510 landscape
        assertTrue(tabLandscape.isTabletLandscape)
        assertFalse(tabLandscape.isTabletPortrait)
        assertTrue(tabLandscape.isWideTablet)
        assertEquals(3, tabLandscape.passportColumns)

        val smallTabLandscape = computeSkyPulseLayoutMetrics(960, 600)
        assertTrue(smallTabLandscape.isTabletLandscape)
        assertFalse(smallTabLandscape.isWideTablet)
        assertEquals(2, smallTabLandscape.passportColumns)
    }

    @Test
    fun passportOrdering_putsUpcomingFirstAndPastMostRecentDescending() {
        val now = 1_766_380_000_000L
        val h = 3_600_000L
        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val mel = AirportDirectory.findByIata("MEL")!!

        val pastOld = FlightClock.resolve(
            com.skypulse.flighttracker.model.Flight("old", "EK 1", "Emirates", "EK", blr, dxb, now - 72 * h, now - 68 * h),
            now
        )
        val pastRecent = FlightClock.resolve(
            com.skypulse.flighttracker.model.Flight("rec", "EK 2", "Emirates", "EK", dxb, blr, now - 24 * h, now - 20 * h),
            now
        )
        val futureLater = FlightClock.resolve(
            com.skypulse.flighttracker.model.Flight("lat", "EK 406", "Emirates", "EK", dxb, mel, now + 48 * h, now + 62 * h),
            now
        )
        val futureSoon = FlightClock.resolve(
            com.skypulse.flighttracker.model.Flight("soon", "EK 569", "Emirates", "EK", blr, dxb, now + 6 * h, now + 10 * h),
            now
        )

        // Deliberately scrambled insertion order (latest inserted first)
        val raw = listOf(futureLater, pastOld, futureSoon, pastRecent)
        val ordered = FlightClock.sortForPassport(raw, now)
        assertEquals(listOf("soon", "lat", "rec", "old"), ordered.map { it.id })
        assertEquals("soon", FlightClock.pickDefaultUpcomingFlight(raw, now)?.id)
    }

    @Test
    fun passportTag_distinguishesLandedLiveUpcomingAndCancelled() {
        val now = 1_766_380_000_000L
        val min = 60_000L
        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!

        val landed = FlightClock.resolve(
            com.skypulse.flighttracker.model.Flight("f-landed", "EK 1", "Emirates", "EK", blr, dxb, now - 6 * 60 * min, now - 60 * min),
            now
        )
        assertEquals("LANDED", FlightClock.passportTagFor(landed, now).label)
        assertEquals(FlightClock.PassportTagKind.LANDED, FlightClock.passportTagFor(landed, now).kind)

        val upcomingToday = FlightClock.resolve(
            com.skypulse.flighttracker.model.Flight("f-today", "EK 2", "Emirates", "EK", blr, dxb, now + 5 * 60 * min, now + 9 * 60 * min),
            now
        )
        assertEquals("UPCOMING", FlightClock.passportTagFor(upcomingToday, now).label)
        assertEquals(FlightClock.PassportTagKind.UPCOMING, FlightClock.passportTagFor(upcomingToday, now).kind)
        assertFalse(FlightClock.isImminentOrActive(upcomingToday, now))

        val boarding = FlightClock.resolve(
            com.skypulse.flighttracker.model.Flight("f-board", "EK 3", "Emirates", "EK", blr, dxb, now + 20 * min, now + 4 * 60 * min),
            now
        )
        assertEquals("BOARDING", FlightClock.passportTagFor(boarding, now).label)
        assertEquals(FlightClock.PassportTagKind.LIVE, FlightClock.passportTagFor(boarding, now).kind)
        assertTrue(FlightClock.isImminentOrActive(boarding, now))

        val inFlight = FlightClock.resolve(
            com.skypulse.flighttracker.model.Flight("f-air", "EK 4", "Emirates", "EK", blr, dxb, now - 60 * min, now + 3 * 60 * min),
            now
        )
        assertEquals("IN FLIGHT", FlightClock.passportTagFor(inFlight, now).label)
        assertEquals(FlightClock.PassportTagKind.LIVE, FlightClock.passportTagFor(inFlight, now).kind)

        val cancelled = FlightClock.resolve(
            com.skypulse.flighttracker.model.Flight("f-cancel", "EK 5", "Emirates", "EK", blr, dxb, now + 6 * 60 * min, now + 10 * 60 * min, cancelled = true),
            now
        )
        assertEquals("CANCELLED", FlightClock.passportTagFor(cancelled, now).label)
        assertEquals(FlightClock.PassportTagKind.CANCELLED, FlightClock.passportTagFor(cancelled, now).kind)
    }

    @Test
    fun liveScheduler_appliesPlayLeadBufferWhenInexact() {
        val now = 1_766_380_000_000L
        val h = 3_600_000L
        val blr = AirportDirectory.findByIata("BLR")!!
        val dxb = AirportDirectory.findByIata("DXB")!!
        val dep = now + 6 * h
        val flight = com.skypulse.flighttracker.model.Flight("f-sched", "EK 569", "Emirates", "EK", blr, dxb, dep, dep + 4 * h)

        val exactTrigger = FlightLiveScheduler.computeNextTrigger(listOf(flight), now, useExactAlarm = true)!!
        val playTrigger = FlightLiveScheduler.computeNextTrigger(listOf(flight), now, useExactAlarm = false)!!

        assertEquals(dep - FlightLiveScheduler.PRE_DEPARTURE_WINDOW_MS, exactTrigger.triggerAtMs)
        assertEquals(exactTrigger.triggerAtMs - FlightLiveScheduler.PLAY_INEXACT_LEAD_BUFFER_MS, playTrigger.triggerAtMs)
        assertFalse(exactTrigger.startImmediately)
        assertFalse(playTrigger.startImmediately)

        // When inside the Play lead buffer window (T - 3h 05m), Play-safe mode triggers immediately
        val insideBuffer = dep - FlightLiveScheduler.PRE_DEPARTURE_WINDOW_MS - 5 * 60_000L
        assertTrue(FlightLiveScheduler.computeNextTrigger(listOf(flight), insideBuffer, useExactAlarm = false)!!.startImmediately)
        assertFalse(FlightLiveScheduler.computeNextTrigger(listOf(flight), insideBuffer, useExactAlarm = true)!!.startImmediately)
    }
}
