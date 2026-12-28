package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.config.OsCompatPolicy
import com.skypulse.flighttracker.feature.flights.sheets.AircraftPhotoPreloadTracker
import com.skypulse.flighttracker.feature.flights.sheets.WeatherPhenomenon
import com.skypulse.flighttracker.feature.flights.sheets.WeatherPhenomenonClassifier
import com.skypulse.flighttracker.feature.passport.stats.PassportFilterStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic JVM unit tests for SkyPulse v4.4.2:
 *  1. Android 12 (minSdk 31) through Android 16 (API 36) progressive OS capability gates
 *  2. Zero-wait Coil 3 aircraft photo preload & immediate RAM eviction tracker
 *  3. Pure-Kotlin METAR weather phenomenon classifier, visibility/ceiling parser, & motion gate
 *  4. Passport stats proportional bar ratio, Earth/Moon distance, flag, & monogram helpers
 */
class V442Android12AndPolishTests {

    // ── 1. Android 12 (API 31) through Android 16 (API 36) OS Compatibility Policy ──

    @Test
    fun `OsCompatPolicy gates LocaleManager and POST_NOTIFICATIONS to API 33 plus`() {
        assertFalse(OsCompatPolicy.supportsPerAppLocaleManager(31))
        assertFalse(OsCompatPolicy.supportsPerAppLocaleManager(32))
        assertTrue(OsCompatPolicy.supportsPerAppLocaleManager(33))
        assertTrue(OsCompatPolicy.supportsPerAppLocaleManager(34))
        assertTrue(OsCompatPolicy.supportsPerAppLocaleManager(36))

        assertFalse(OsCompatPolicy.requiresRuntimeNotificationPermission(31))
        assertFalse(OsCompatPolicy.requiresRuntimeNotificationPermission(32))
        assertTrue(OsCompatPolicy.requiresRuntimeNotificationPermission(33))
        assertTrue(OsCompatPolicy.requiresRuntimeNotificationPermission(36))
    }

    @Test
    fun `OsCompatPolicy gates specialUse FGS and rich haptics to API 34 plus`() {
        assertFalse(OsCompatPolicy.supportsSpecialUseForegroundServiceType(31))
        assertFalse(OsCompatPolicy.supportsSpecialUseForegroundServiceType(33))
        assertTrue(OsCompatPolicy.supportsSpecialUseForegroundServiceType(34))
        assertTrue(OsCompatPolicy.supportsSpecialUseForegroundServiceType(36))

        assertFalse(OsCompatPolicy.supportsRichHapticsApi34(31))
        assertFalse(OsCompatPolicy.supportsRichHapticsApi34(33))
        assertTrue(OsCompatPolicy.supportsRichHapticsApi34(34))
    }

    @Test
    fun `OsCompatPolicy gates Promoted Live Updates and Samsung Now Bar strictly to API 36 plus`() {
        assertFalse(OsCompatPolicy.supportsPromotedLiveUpdates(31))
        assertFalse(OsCompatPolicy.supportsPromotedLiveUpdates(33))
        assertFalse(OsCompatPolicy.supportsPromotedLiveUpdates(34))
        assertFalse(OsCompatPolicy.supportsPromotedLiveUpdates(35))
        assertTrue(OsCompatPolicy.supportsPromotedLiveUpdates(36))

        assertFalse(OsCompatPolicy.supportsSamsungNowBarDiagnostics(34, isSamsung = true))
        assertFalse(OsCompatPolicy.supportsSamsungNowBarDiagnostics(35, isSamsung = true))
        assertFalse(OsCompatPolicy.supportsSamsungNowBarDiagnostics(36, isSamsung = false))
        assertTrue(OsCompatPolicy.supportsSamsungNowBarDiagnostics(36, isSamsung = true))

        assertTrue(OsCompatPolicy.supportsHardwareRoundedCorners(31))
    }

    // ── 2. Zero-Wait Aircraft Photo Preload & Immediate Eviction State Manager ──

    @Test
    fun `AircraftPhotoPreloadTracker preloads on valid flight and no-ops when unchanged`() {
        val url = "https://cdn.adsbdb.com/photos/9V-SMA.jpg"
        val first = AircraftPhotoPreloadTracker.resolve(
            previousActiveKey = null,
            flightId = "sq-509",
            aircraftName = "Airbus A350-900",
            photoUrl = url
        )
        val expectedKey = AircraftPhotoPreloadTracker.memoryCacheKey(url)
        assertNull(first.memoryKeyToEvict)
        assertEquals(url, first.urlToPreload)
        assertEquals(expectedKey, first.memoryKeyToPreload)
        assertEquals(expectedKey, first.nextActiveKey)

        // Repeating the same selected flight & photo must neither evict nor re-enqueue
        val unchanged = AircraftPhotoPreloadTracker.resolve(
            previousActiveKey = first.nextActiveKey,
            flightId = "sq-509",
            aircraftName = "Airbus A350-900",
            photoUrl = url
        )
        assertNull(unchanged.memoryKeyToEvict)
        assertNull(unchanged.urlToPreload)
        assertEquals(expectedKey, unchanged.nextActiveKey)
    }

    @Test
    fun `AircraftPhotoPreloadTracker immediately evicts on switch, deselect, or blank aircraft`() {
        val urlA = "https://cdn.adsbdb.com/photos/A.jpg"
        val urlB = "https://cdn.adsbdb.com/photos/B.jpg"
        val keyA = AircraftPhotoPreloadTracker.memoryCacheKey(urlA)
        val keyB = AircraftPhotoPreloadTracker.memoryCacheKey(urlB)

        // Switching to flight B evicts A and preloads B
        val switched = AircraftPhotoPreloadTracker.resolve(
            previousActiveKey = keyA,
            flightId = "ek-405",
            aircraftName = "Airbus A380-800",
            photoUrl = urlB
        )
        assertEquals(keyA, switched.memoryKeyToEvict)
        assertEquals(urlB, switched.urlToPreload)
        assertEquals(keyB, switched.nextActiveKey)

        // Clearing aircraft name evicts B and preloads nothing
        val blankAircraft = AircraftPhotoPreloadTracker.resolve(
            previousActiveKey = keyB,
            flightId = "ek-405",
            aircraftName = "   ",
            photoUrl = urlB
        )
        assertEquals(keyB, blankAircraft.memoryKeyToEvict)
        assertNull(blankAircraft.urlToPreload)
        assertNull(blankAircraft.nextActiveKey)

        // Deselecting flight (null) evicts active key
        val deselected = AircraftPhotoPreloadTracker.resolve(
            previousActiveKey = keyB,
            flightId = null,
            aircraftName = null,
            photoUrl = null
        )
        assertEquals(keyB, deselected.memoryKeyToEvict)
        assertNull(deselected.urlToPreload)
        assertNull(deselected.nextActiveKey)
    }

    // ── 3. METAR Weather Phenomenon Classifier & Motion Gate ──

    @Test
    fun `WeatherPhenomenonClassifier classifies all major METAR weather buckets accurately`() {
        assertEquals(
            WeatherPhenomenon.THUNDERSTORM,
            WeatherPhenomenonClassifier.classify("WSSS 280930Z 19014KT 9999 +TSRA FEW020CB 28/24", null, 14, null, 14)
        )
        assertEquals(
            WeatherPhenomenon.SNOW,
            WeatherPhenomenonClassifier.classify("KJFK 280930Z 32012KT 2SM -SN OVC012 M02/M04", null, 12, null, 10)
        )
        assertEquals(
            WeatherPhenomenon.RAIN,
            WeatherPhenomenonClassifier.classify("EGLL 280930Z 22011KT 8000 -RA BKN018 11/09", null, 11, null, 13)
        )
        assertEquals(
            WeatherPhenomenon.FOG_HAZE,
            WeatherPhenomenonClassifier.classify("VIDP 280200Z 00000KT 0600 FG NSC 12/12", null, 0, null, 7)
        )
        assertEquals(
            WeatherPhenomenon.HIGH_WIND,
            WeatherPhenomenonClassifier.classify("NZWN 280930Z 35026G36KT 9999 FEW035 16/10", null, 26, 36, 15)
        )
        assertEquals(
            WeatherPhenomenon.CLOUDY,
            WeatherPhenomenonClassifier.classify("EDDF 280930Z 24008KT 9999 OVC032 14/08", null, 8, null, 11)
        )
        assertEquals(
            WeatherPhenomenon.CLEAR_DAY,
            WeatherPhenomenonClassifier.classify("OMDB 280930Z 31008KT CAVOK 34/18", "Clear", 8, null, 12)
        )
        assertEquals(
            WeatherPhenomenon.CLEAR_NIGHT,
            WeatherPhenomenonClassifier.classify("OMDB 282130Z 31006KT CAVOK 27/17", "Clear", 6, null, 23)
        )
    }

    @Test
    fun `WeatherPhenomenonClassifier disables animation on reduced motion or battery saver and parses visibility`() {
        assertTrue(WeatherPhenomenonClassifier.shouldAnimate(reducedMotion = false, batterySaver = false))
        assertFalse(WeatherPhenomenonClassifier.shouldAnimate(reducedMotion = true, batterySaver = false))
        assertFalse(WeatherPhenomenonClassifier.shouldAnimate(reducedMotion = false, batterySaver = true))
        assertFalse(WeatherPhenomenonClassifier.shouldAnimate(reducedMotion = true, batterySaver = true))

        assertEquals("10+ km", WeatherPhenomenonClassifier.parseVisibilityLabel("OMDB 280930Z 31008KT CAVOK 34/18", useMetricUnits = true))
        assertEquals("10 mi", WeatherPhenomenonClassifier.parseVisibilityLabel("KJFK 280930Z 32012KT 10SM BKN025 14/08", useMetricUnits = false))
        assertEquals("2,500 ft", WeatherPhenomenonClassifier.parseCeilingLabel("KJFK 280930Z 32012KT 10SM BKN025 14/08"))
        assertEquals("Unlimited", WeatherPhenomenonClassifier.parseCeilingLabel("OMDB 280930Z 31008KT CAVOK 34/18"))
    }

    // ── 4. Passport Stats Proportional Ratio & Earth/Moon Distance Helpers ──

    @Test
    fun `PassportFilterStats computes proportional bar ratios and Earth-Moon comparisons deterministically`() {
        assertEquals(1.0f, PassportFilterStats.proportionalRatio(10, 10), 0.0001f)
        assertEquals(0.5f, PassportFilterStats.proportionalRatio(5, 10), 0.0001f)
        assertEquals(0.0f, PassportFilterStats.proportionalRatio(0, 10), 0.0001f)
        assertEquals(0.0f, PassportFilterStats.proportionalRatio(5, 0), 0.0001f)

        assertEquals(1.0, PassportFilterStats.earthOrbits(40_075.0), 0.0001)
        assertEquals(10.0, PassportFilterStats.percentToMoon(38_440.0), 0.001)
        assertEquals(
            "1.00x around Earth · 10.4% to the Moon",
            PassportFilterStats.distanceComparisonLabel(40_075.0)
        )
        assertEquals("Ready for takeoff", PassportFilterStats.distanceComparisonLabel(0.0))

        assertEquals("SQ", PassportFilterStats.airlineMonogram("sq", "Singapore Airlines"))
        assertEquals("SA", PassportFilterStats.airlineMonogram("", "Singapore Airlines"))
        assertEquals("🇸🇬", PassportFilterStats.countryFlagEmoji("Singapore"))
        assertEquals("🇮🇳", PassportFilterStats.countryFlagEmoji("IN"))
    }
}
