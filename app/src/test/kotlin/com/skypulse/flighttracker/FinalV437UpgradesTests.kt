package com.skypulse.flighttracker

import com.google.zxing.BarcodeFormat
import com.skypulse.flighttracker.core.directory.aircraft.AircraftSpecsDirectory
import com.skypulse.flighttracker.core.directory.airlines.AirlineRecord
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.LiveFix
import com.skypulse.flighttracker.core.telemetry.FlownTrackHelper
import com.skypulse.flighttracker.core.telemetry.providers.OagScheduleProvider
import com.skypulse.flighttracker.core.telemetry.providers.HttpFetcher
import com.skypulse.flighttracker.core.telemetry.providers.HttpResponseData
import com.skypulse.flighttracker.feature.addflight.search.CategorizedSearchHelper
import com.skypulse.flighttracker.feature.flights.sheets.encodeBcbpMatrix
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class FinalV437UpgradesTests {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    @Test
    fun appSettings_powerUserMode_defaultsFalseOnLegacyJson() {
        val legacy = """{"useMetricUnits":true,"autoSyncLiveNotification":true}"""
        val decoded = json.decodeFromString<AppSettings>(legacy)
        assertFalse(decoded.powerUserMode)
        assertEquals("", decoded.oagApiKey)
    }

    @Test
    fun oagScheduleProvider_parsesRouteAndPrefersOperatingCarrier() {
        val sampleJson = """
            {
              "data": [
                {
                  "carrierCode": {"iata": "AI"},
                  "flightNumber": "8509",
                  "flightType": "Codeshare",
                  "departure": {"airport": {"iata": "SIN"}, "date": {"local": "2026-12-26"}, "time": {"local": "20:05"}, "terminal": "3"},
                  "arrival": {"airport": {"iata": "BLR"}, "date": {"local": "2026-12-26"}, "time": {"local": "22:00"}, "terminal": "2"},
                  "aircraftType": {"iata": "A359"}
                },
                {
                  "carrierCode": {"iata": "SQ"},
                  "flightNumber": "510",
                  "flightType": "Operating",
                  "departure": {"airport": {"iata": "SIN"}, "date": {"local": "2026-12-26"}, "time": {"local": "20:05"}, "terminal": "3"},
                  "arrival": {"airport": {"iata": "BLR"}, "date": {"local": "2026-12-26"}, "time": {"local": "22:00"}, "terminal": "2"},
                  "aircraftType": {"iata": "A359"}
                }
              ]
            }
        """.trimIndent()
        val provider = OagScheduleProvider(
            httpFetcher = HttpFetcher { _, _, _, _ ->
                HttpResponseData(200, sampleJson)
            }
        )
        val root = json.parseToJsonElement(sampleJson).jsonObject
        val items = root["data"]!!.jsonArray.map { it.jsonObject }
        val sin = Airport("SIN", "WSSS", "Singapore Changi Airport", "Singapore", "Singapore", 1.3644, 103.9915, "Asia/Singapore")
        val blr = Airport("BLR", "VOBL", "Kempegowda International Airport", "Bengaluru", "India", 13.1986, 77.7066, "Asia/Kolkata")
        val parsed = provider.parseAndDedupe(items, LocalDate.of(2026, 12, 26), sin, blr)
        assertEquals(1, parsed.size)
        assertEquals("SQ 510", parsed.first().flightNumber)
        assertTrue(parsed.first().codeshareFlights.contains("AI 8509"))
        assertEquals("3", parsed.first().terminal)
        assertEquals("2", parsed.first().arrivalTerminal)
        assertEquals("A359", parsed.first().aircraftType)
    }

    @Test
    fun categorizedSearch_singaporeReturnsBothAirlinesAndAirports() {
        val airlines = listOf(
            AirlineRecord("SQ", "SIA", "Singapore Airlines"),
            AirlineRecord("TR", "TGW", "Scoot"),
            AirlineRecord("EK", "UAE", "Emirates")
        )
        val airports = listOf(
            Airport("SIN", "WSSS", "Singapore Changi Airport", "Singapore", "Singapore", 1.3644, 103.9915, "Asia/Singapore"),
            Airport("XSP", "WSSL", "Seletar Airport", "Singapore", "Singapore", 1.4169, 103.8679, "Asia/Singapore"),
            Airport("DXB", "OMDB", "Dubai International Airport", "Dubai", "United Arab Emirates", 25.2532, 55.3657, "Asia/Dubai")
        )
        val res = CategorizedSearchHelper.categorizedSearch(
            query = "singapore",
            airlines = airlines,
            airports = airports
        )
        assertEquals("SQ", res.airlines.first().airline.iata)
        assertEquals("SIN", res.airports.first().airport.iata)
        assertTrue(res.airports.any { it.airport.iata == "XSP" })

        val typoRes = CategorizedSearchHelper.categorizedSearch(
            query = "signapore",
            airlines = airlines,
            airports = airports
        )
        assertEquals("SQ", typoRes.airlines.first().airline.iata)
        assertEquals("SIN", typoRes.airports.first().airport.iata)
    }

    @Test
    fun countryFlagEmoji_mapsMajorCountries() {
        assertEquals("🇸🇬", CategorizedSearchHelper.countryFlagEmoji("Singapore"))
        assertEquals("🇮🇳", CategorizedSearchHelper.countryFlagEmoji("India"))
        assertEquals("🇬🇧", CategorizedSearchHelper.countryFlagEmoji("United Kingdom"))
        assertEquals("🇺🇸", CategorizedSearchHelper.countryFlagEmoji("United States"))
        assertEquals("🌐", CategorizedSearchHelper.countryFlagEmoji("Unknownland"))
    }

    @Test
    fun aircraftSpecsDirectory_loadsAndResolvesCommonTypes() {
        val assetFile = File("src/main/assets/aircraft_specs.json")
        assertTrue("Expected aircraft_specs.json at ${assetFile.absolutePath}", assetFile.exists())
        assetFile.inputStream().use { AircraftSpecsDirectory.load(it) }
        assertTrue("Expected 100+ aircraft types", AircraftSpecsDirectory.size >= 100)

        for (query in listOf("A359", "A350-900", "B789", "Boeing 787-9", "B738", "A20N")) {
            val spec = AircraftSpecsDirectory.find(query)
            assertNotNull("Expected spec for $query", spec)
            assertTrue("cruiseSpeedKmh > 0 for $query", spec!!.cruiseSpeedKmh > 0)
            assertTrue("rangeKm > 0 for $query", spec.rangeKm > 0)
        }
    }

    @Test
    fun zxing_encodesSyntheticBcbpInAllSupportedFormats() {
        val bcbp = "M1DOE/JOHN            EABC123 SINBLRSQ 0510 357Y012D0001 100"
        val aztec = encodeBcbpMatrix(bcbp, BarcodeFormat.AZTEC, 256, 256)
        assertTrue(aztec.width > 0 && aztec.height > 0)

        val qr = encodeBcbpMatrix(bcbp, BarcodeFormat.QR_CODE, 256, 256)
        assertTrue(qr.width > 0 && qr.height > 0)

        val pdf417 = encodeBcbpMatrix(bcbp, BarcodeFormat.PDF_417, 480, 140)
        assertTrue(pdf417.width > 0 && pdf417.height > 0)
    }

    @Test
    fun flownTrackHelper_filtersClosePointsGroundAndCapsAt150() {
        var track = emptyList<com.skypulse.flighttracker.core.model.flight.TrackPoint>()
        // Ground fix ignored
        val groundFix = LiveFix(1.36, 103.99, 0, 0, onGround = true, progressPercent = 0, atEpochMs = 1000L)
        track = FlownTrackHelper.appendFix(track, groundFix)
        assertEquals(0, track.size)

        // First airborne fix appended
        val f1 = LiveFix(1.36, 103.99, 10000, 320, onGround = false, progressPercent = 5, atEpochMs = 2000L)
        track = FlownTrackHelper.appendFix(track, f1)
        assertEquals(1, track.size)

        // Nearby fix (< 5 km) ignored
        val fClose = LiveFix(1.37, 103.99, 12000, 340, onGround = false, progressPercent = 6, atEpochMs = 3000L)
        track = FlownTrackHelper.appendFix(track, fClose)
        assertEquals(1, track.size)

        // Add 200 distinct airborne fixes far apart -> capped at 150
        for (i in 1..200) {
            val f = LiveFix(
                lat = 1.36 + i * 0.1,
                lon = 103.99 - i * 0.1,
                altitudeFeet = 35000,
                speedKnots = 460,
                onGround = false,
                progressPercent = (i / 2).coerceIn(1, 99),
                atEpochMs = 3000L + i * 60_000L
            )
            track = FlownTrackHelper.appendFix(track, f)
        }
        assertEquals(FlownTrackHelper.MAX_POINTS, track.size)
    }

    @Test
    fun flight_deserializesLegacyJsonWithoutNewFields() {
        val legacy = """
            {
              "id": "flt-1",
              "flightNumber": "SQ 510",
              "airlineName": "Singapore Airlines",
              "airlineCode": "SQ",
              "origin": {"iata":"SIN","icao":"WSSS","name":"Changi","city":"Singapore","country":"Singapore","lat":1.36,"lon":103.99,"zoneId":"Asia/Singapore"},
              "destination": {"iata":"BLR","icao":"VOBL","name":"BLR","city":"Bengaluru","country":"India","lat":13.19,"lon":77.70,"zoneId":"Asia/Kolkata"},
              "departureEpochMs": 1766750000000,
              "arrivalEpochMs": 1766766000000
            }
        """.trimIndent()
        val f = json.decodeFromString<Flight>(legacy)
        assertEquals(null, f.bcbpRaw)
        assertEquals(null, f.bcbpFormat)
        assertTrue(f.flownTrack.isEmpty())
    }
}
