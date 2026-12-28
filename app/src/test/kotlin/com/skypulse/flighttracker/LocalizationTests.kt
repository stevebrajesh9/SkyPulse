package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.config.AppLanguageManager
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.feature.importexport.csv.FlightCsvExporter
import com.skypulse.flighttracker.feature.importexport.share.FlightShareCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class LocalizationTests {

    @Test
    fun supportedLanguages_containsSixteenAutonymsInOrder() {
        val tags = AppLanguageManager.supportedLanguages.map { it.tag }
        assertEquals(
            listOf("en", "es", "fr", "de", "pt-BR", "it", "tr", "ru", "ar", "hi", "ml", "id", "ko", "ja", "zh-Hans", "zh-Hant"),
            tags
        )
        assertTrue(AppLanguageManager.supportedLanguages.all { it.nativeName.isNotBlank() })
    }

    @Test
    fun resolveSupportedTag_handlesScriptsRegionsAndTraditionalFallback() {
        // Simplified Chinese variants -> zh-Hans
        assertEquals("zh-Hans", AppLanguageManager.resolveSupportedTag("zh-Hans"))
        assertEquals("zh-Hans", AppLanguageManager.resolveSupportedTag("zh-Hans-CN"))
        assertEquals("zh-Hans", AppLanguageManager.resolveSupportedTag("zh_Hans_SG"))
        assertEquals("zh-Hans", AppLanguageManager.resolveSupportedTag("zh-CN"))
        assertEquals("zh-Hans", AppLanguageManager.resolveSupportedTag("zh-SG"))

        // Traditional Chinese variants -> zh-Hant
        assertEquals("zh-Hant", AppLanguageManager.resolveSupportedTag("zh-Hant"))
        assertEquals("zh-Hant", AppLanguageManager.resolveSupportedTag("zh-Hant-TW"))
        assertEquals("zh-Hant", AppLanguageManager.resolveSupportedTag("zh-TW"))
        assertEquals("zh-Hant", AppLanguageManager.resolveSupportedTag("zh-HK"))
        assertEquals("zh-Hant", AppLanguageManager.resolveSupportedTag("zh-MO"))

        // Portuguese variants -> pt-BR
        assertEquals("pt-BR", AppLanguageManager.resolveSupportedTag("pt-BR"))
        assertEquals("pt-BR", AppLanguageManager.resolveSupportedTag("pt_BR"))
        assertEquals("pt-BR", AppLanguageManager.resolveSupportedTag("pt"))
        assertEquals("pt-BR", AppLanguageManager.resolveSupportedTag("pt-PT"))

        // Other supported locales with region suffixes
        assertEquals("en", AppLanguageManager.resolveSupportedTag("en-US"))
        assertEquals("en", AppLanguageManager.resolveSupportedTag("en-GB"))
        assertEquals("es", AppLanguageManager.resolveSupportedTag("es-MX"))
        assertEquals("fr", AppLanguageManager.resolveSupportedTag("fr-CA"))
        assertEquals("de", AppLanguageManager.resolveSupportedTag("de-AT"))
        assertEquals("hi", AppLanguageManager.resolveSupportedTag("hi-IN"))
        assertEquals("ml", AppLanguageManager.resolveSupportedTag("ml-IN"))
        assertEquals("ja", AppLanguageManager.resolveSupportedTag("ja-JP"))
        assertEquals("id", AppLanguageManager.resolveSupportedTag("id-ID"))
        assertEquals("id", AppLanguageManager.resolveSupportedTag("in-ID"))
        assertEquals("ko", AppLanguageManager.resolveSupportedTag("ko-KR"))
        assertEquals("it", AppLanguageManager.resolveSupportedTag("it-IT"))
        assertEquals("tr", AppLanguageManager.resolveSupportedTag("tr-TR"))
        assertEquals("ar", AppLanguageManager.resolveSupportedTag("ar-SA"))
        assertEquals("ru", AppLanguageManager.resolveSupportedTag("ru-RU"))

        // Empty / unknown -> null (System Default)
        assertNull(AppLanguageManager.resolveSupportedTag(null))
        assertNull(AppLanguageManager.resolveSupportedTag(""))
        assertNull(AppLanguageManager.resolveSupportedTag("   "))
        assertNull(AppLanguageManager.resolveSupportedTag("sw-KE"))
    }

    @Test
    fun csvShareAndCoordinateFormatting_stayLocaleUsStable() {
        val originalLocale = Locale.getDefault()
        try {
            // Force a comma-decimal default locale (German)
            Locale.setDefault(Locale.GERMANY)

            val origin = Airport("BLR", "VOBL", "Kempegowda", "Bengaluru", "India", 13.1986, 77.7066, "Asia/Kolkata")
            val dest = Airport("SIN", "WSSS", "Changi", "Singapore", "Singapore", 1.3644, 103.9915, "Asia/Singapore")
            val flight = Flight(
                id = "loc-test-1",
                flightNumber = "SQ 509",
                airlineName = "Singapore Airlines",
                airlineCode = "SQ",
                origin = origin,
                destination = dest,
                departureEpochMs = 1767225600000L,
                arrivalEpochMs = 1767241800000L,
                terminal = "2",
                gate = "B14",
                seat = "12A",
                bookingRef = "ABC123",
                aircraftType = "A359"
            )

            // Decimal coordinate formatting must strictly use '.' (never ',')
            val coord = String.format(Locale.US, "%.4f,%.4f", origin.lat, origin.lon)
            assertEquals("13.1986,77.7066", coord)
            assertEquals("13,1986", String.format(Locale.GERMANY, "%.4f", origin.lat))

            // CSV export keeps universal header and ASCII date/time
            val csv = FlightCsvExporter.exportToString(listOf(flight))
            val lines = csv.trimEnd('\r', '\n').split("\r\n")
            assertEquals(2, lines.size)
            assertEquals(FlightCsvExporter.HEADER_LINE, lines[0])
            assertTrue(lines[1].contains("SQ 509"))
            assertTrue(lines[1].contains("BLR,SIN"))
            assertFalse(lines[1].contains("13,"))

            // Share deep link keeps valid skypulse://import URI and decodes cleanly
            val link = FlightShareCodec.encode(flight, includePrivate = false)
            assertTrue(link.startsWith("skypulse://import?v=1&d="))
            val decoded = FlightShareCodec.decodeUri(link)
            assertNotNull(decoded)
            assertEquals("SQ 509", decoded?.flightNumber)
            assertEquals("BLR", decoded?.originIata)
            assertEquals("SIN", decoded?.destinationIata)
            assertEquals("", decoded?.seat)
            assertEquals("", decoded?.bookingRef)
        } finally {
            Locale.setDefault(originalLocale)
        }
    }
}
