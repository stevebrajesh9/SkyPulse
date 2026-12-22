package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.config.PerformancePolicy
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.format.FlightFormatters
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlightFormattersTest {
    @Test
    fun routeLabel_usesArrow() {
        assertEquals("BLR \u2192 SIN", FlightFormatters.routeLabel("BLR", "SIN"))
    }

    @Test
    fun delayBadge_onlyWhenDelayed() {
        assertNull(FlightFormatters.delayBadge(0))
        assertNull(FlightFormatters.delayBadge(-5))
        assertEquals("+25m", FlightFormatters.delayBadge(25))
    }

    @Test
    fun terminalGate_joinsAndHandlesBlanks() {
        assertEquals("T2 Gate B14", FlightFormatters.terminalGate("T2", "B14"))
        assertEquals("Gate B14", FlightFormatters.terminalGate(null, "B14"))
        assertEquals("T2", FlightFormatters.terminalGate("T2", null))
        assertNull(FlightFormatters.terminalGate(null, null))
    }

    @Test
    fun chipCountdown_matchesNotificationChipRules() {
        assertEquals("45m", FlightFormatters.chipCountdown(45))
        assertEquals("0m", FlightFormatters.chipCountdown(-3))
        assertEquals("6h", FlightFormatters.chipCountdown(360))
        assertEquals("6h20m", FlightFormatters.chipCountdown(380))
        assertEquals("12h", FlightFormatters.chipCountdown(12 * 60 + 30))
        assertEquals("3d", FlightFormatters.chipCountdown(3 * 24 * 60))
        assertEquals("3d4h", FlightFormatters.chipCountdown(3 * 24 * 60 + 4 * 60 + 10))
    }

    @Test
    fun pillCountdown_matchesWidgetRules() {
        assertEquals("45m", FlightFormatters.pillCountdown(45))
        assertEquals("6h00m", FlightFormatters.pillCountdown(360))
        assertEquals("6h20m", FlightFormatters.pillCountdown(380))
        assertEquals("1d2h", FlightFormatters.pillCountdown(24 * 60 + 2 * 60 + 5))
    }

    @Test
    fun arrivalDayOffsetSuperscript_signsAndDigits() {
        assertEquals("", FlightFormatters.arrivalDayOffsetSuperscript(0))
        assertEquals("\u207A\u00B9", FlightFormatters.arrivalDayOffsetSuperscript(1))
        assertEquals("\u207A\u00B2", FlightFormatters.arrivalDayOffsetSuperscript(2))
        assertEquals("\u207B\u00B9", FlightFormatters.arrivalDayOffsetSuperscript(-1))
        assertEquals("\u207A\u00B9\u2070", FlightFormatters.arrivalDayOffsetSuperscript(10))
    }
}

class AppSettingsBackCompatTest {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    @Test
    fun oldJsonWithoutNewFields_defaultsBothToFalse() {
        val old = """{"reducedBlur":true,"use24HourClock":false,"themeMode":"DARK"}"""
        val settings = json.decodeFromString<AppSettings>(old)
        assertFalse(settings.simplerAnimations)
        assertFalse(settings.batterySaver)
        assertTrue(settings.reducedBlur)
        assertFalse(settings.use24HourClock)
    }

    @Test
    fun emptyJson_decodesWithAllNewTogglesOff() {
        val settings = json.decodeFromString<AppSettings>("{}")
        assertFalse(settings.simplerAnimations)
        assertFalse(settings.batterySaver)
    }

    @Test
    fun newFieldsRoundTrip() {
        val original = AppSettings(simplerAnimations = true, batterySaver = true)
        val decoded = json.decodeFromString<AppSettings>(json.encodeToString(original))
        assertTrue(decoded.simplerAnimations)
        assertTrue(decoded.batterySaver)
    }
}

class PerformancePolicyTest {
    @Test
    fun mapPacing_120_60_30() {
        assertEquals(120, PerformancePolicy.mapMaxFps(batterySaver = false, reducedBlur = false))
        assertEquals(60, PerformancePolicy.mapMaxFps(batterySaver = false, reducedBlur = true))
        assertEquals(30, PerformancePolicy.mapMaxFps(batterySaver = true, reducedBlur = false))
        assertEquals(30, PerformancePolicy.mapMaxFps(batterySaver = true, reducedBlur = true))

        assertEquals(8_000_000L, PerformancePolicy.mapFrameIntervalNs(batterySaver = false, reducedBlur = false))
        assertEquals(16_000_000L, PerformancePolicy.mapFrameIntervalNs(batterySaver = false, reducedBlur = true))
        assertEquals(33_000_000L, PerformancePolicy.mapFrameIntervalNs(batterySaver = true, reducedBlur = false))
        assertEquals(33_000_000L, PerformancePolicy.mapFrameIntervalNs(batterySaver = true, reducedBlur = true))
    }

    @Test
    fun clockTicker_15sOr60s() {
        assertEquals(15_000L, PerformancePolicy.clockTickIntervalMs(batterySaver = false))
        assertEquals(60_000L, PerformancePolicy.clockTickIntervalMs(batterySaver = true))
    }

    @Test
    fun airborneRefresh_doublesUnderBatterySaver() {
        assertEquals(600_000L, PerformancePolicy.airborneRefreshIntervalMs(600_000L, batterySaver = false))
        assertEquals(1_200_000L, PerformancePolicy.airborneRefreshIntervalMs(600_000L, batterySaver = true))
    }

    @Test
    fun batterySaver_userToggleOrSystemPowerSave() {
        assertFalse(PerformancePolicy.isBatterySaverActive(userSetting = false, systemPowerSave = false))
        assertTrue(PerformancePolicy.isBatterySaverActive(userSetting = true, systemPowerSave = false))
        assertTrue(PerformancePolicy.isBatterySaverActive(userSetting = false, systemPowerSave = true))
    }

    @Test
    fun mapGlide_gatedWhenHiddenAndResumesOnPull() {
        // Hidden tab, no pull: suspended.
        assertFalse(PerformancePolicy.shouldRunMapGlide(false, 0f, hasMovingAirborneFlights = true, reducedMotion = false))
        // First frame of a pull: resumes immediately.
        assertTrue(PerformancePolicy.shouldRunMapGlide(false, 0.5f, hasMovingAirborneFlights = true, reducedMotion = false))
        // Map tab selected: resumes.
        assertTrue(PerformancePolicy.shouldRunMapGlide(true, 0f, hasMovingAirborneFlights = true, reducedMotion = false))
        // Nothing moving or reduced motion: never glides.
        assertFalse(PerformancePolicy.shouldRunMapGlide(true, 0f, hasMovingAirborneFlights = false, reducedMotion = false))
        assertFalse(PerformancePolicy.shouldRunMapGlide(true, 100f, hasMovingAirborneFlights = true, reducedMotion = true))
    }

    @Test
    fun pullToMap_activeOnlyForPositiveOffset() {
        assertFalse(PerformancePolicy.isPullToMapActive(0f))
        assertFalse(PerformancePolicy.isPullToMapActive(-3f))
        assertTrue(PerformancePolicy.isPullToMapActive(0.01f))
    }
}
