package com.skypulse.flighttracker

import com.skypulse.flighttracker.app.LauncherIconSwitcher
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AppIconStyle
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.ThemeMode
import com.skypulse.flighttracker.feature.importexport.calendar.FlightCalendarExporter
import com.skypulse.flighttracker.feature.importexport.share.FlightShareCodec
import com.skypulse.flighttracker.feature.settings.faq.FaqCatalog
import com.skypulse.flighttracker.feature.widget.theme.WidgetTheme
import com.skypulse.flighttracker.feature.widget.theme.WidgetThemeResolver
import com.skypulse.flighttracker.ui.design.theme.DarkSkyPulseColors
import com.skypulse.flighttracker.ui.design.theme.LightSkyPulseColors
import com.skypulse.flighttracker.ui.design.theme.RedDotExtraContrastSkyPulseColors
import com.skypulse.flighttracker.ui.design.theme.RedDotSkyPulseColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class V441FaqCatalogTests {

    private val sinAirport = Airport("SIN", "WSSS", "Singapore Changi", "Singapore", "SG", 1.3644, 103.9915, "Asia/Singapore")
    private val lhrAirport = Airport("LHR", "EGLL", "London Heathrow", "London", "GB", 51.4700, -0.4543, "Europe/London")

    @Test
    fun faqCatalog_hasExpectedCategoriesAndUniqueNonEmptyEntries() {
        val categories = FaqCatalog.categories
        assertEquals(6, categories.size)

        val categoryIds = categories.map { it.id }
        assertEquals("Category IDs must be unique", categoryIds.size, categoryIds.toSet().size)

        val allItems = FaqCatalog.allItems
        assertEquals("Expected 62 FAQ items across 6 categories", 62, allItems.size)

        val itemIds = allItems.map { it.id }
        assertEquals("FAQ item IDs must be unique", itemIds.size, itemIds.toSet().size)

        categories.forEach { category ->
            assertTrue("Category title blank: ${category.id}", category.title.isNotBlank())
            assertTrue("Category empty: ${category.id}", category.items.isNotEmpty())
            category.items.forEach { item ->
                assertTrue("Question blank: ${item.id}", item.question.isNotBlank())
                assertTrue("Question should end with '?': ${item.id}", item.question.trim().endsWith("?"))
                assertTrue("Answer blank: ${item.id}", item.answer.isNotBlank())
            }
        }
    }

    @Test
    fun faqCatalog_coversKeyOperationalTopicsAndFiltersCleanly() {
        val corpus = FaqCatalog.allItems.joinToString("\n") { "${it.question} ${it.answer}" }

        assertTrue("Should explain $0/month vs AirLabs sign-in", corpus.contains("\$0/month") && corpus.contains("AirLabs"))
        assertTrue("Should explain why no Google Sign-In / cloud backend", corpus.contains("Google Sign-In") && corpus.contains("zero paid cloud backends"))
        assertTrue("Should explain OAG Flight Info API", corpus.contains("OAG Flight Info API"))
        assertTrue("Should explain Power-User Mode 5x Version tap", corpus.contains("Power-User Mode") && corpus.contains("5 times"))
        assertTrue("Should explain Secondary AirLabs failover key", corpus.contains("Secondary AirLabs Key"))
        assertTrue("Should explain weather/time pills & overnight badges", corpus.contains("METAR") && corpus.contains("⁺¹"))
        assertTrue("Should explain Now Bar & Live Updates", corpus.contains("Now Bar") && corpus.contains("ProgressStyle"))
        assertTrue("Should explain 4 Home Screen widgets", corpus.contains("2×1") && corpus.contains("4×3"))
        assertTrue("Should explain REDdOt theme", corpus.contains("REDdOt") && corpus.contains("#D71921"))
        assertTrue("Should explain App Icon chooser", corpus.contains("App Icon") && corpus.contains("Black"))
        assertTrue("Should explain Check-in open & Haptic Feedback", corpus.contains("Check-in open") && corpus.contains("Haptic Feedback"))
        assertTrue("Should explain Copy Flight Summary & Add to Calendar", corpus.contains("Copy Flight Summary") && corpus.contains("Add to Calendar"))

        assertEquals(6, FaqCatalog.filter("   ").size)
        assertTrue(FaqCatalog.filter("OAG").flatMap { it.items }.any { it.id == "what_is_oag" })
        assertTrue(FaqCatalog.filter("now bar").flatMap { it.items }.any { it.id == "now_bar_vs_live_updates" })
        assertTrue(FaqCatalog.filter("zzznomatchzzz").isEmpty())
    }

    @Test
    fun redDotThemeWidgetsAndLauncherIconSwitcher_mappingsAreConsistent() {
        assertEquals("REDdOt", ThemeMode.RED_DOT.label)
        assertTrue(RedDotSkyPulseColors.isDark)
        assertTrue(RedDotSkyPulseColors.isRedDot)
        assertTrue(RedDotExtraContrastSkyPulseColors.isDark)
        assertTrue(RedDotExtraContrastSkyPulseColors.isRedDot)
        assertFalse(DarkSkyPulseColors.isRedDot)
        assertFalse(LightSkyPulseColors.isRedDot)
        assertEquals(0xFFD71921.toInt(), (RedDotSkyPulseColors.cyan.value shr 32).toInt())

        assertEquals(AppIconStyle.WHITE, AppSettings().appIconStyle)
        assertTrue(AppSettings().hapticFeedback)
        assertEquals("IconWhite", LauncherIconSwitcher.aliasFor(AppIconStyle.WHITE))
        assertEquals("IconBlack", LauncherIconSwitcher.aliasFor(AppIconStyle.BLACK))
        assertEquals("IconRedDot", LauncherIconSwitcher.aliasFor(AppIconStyle.RED_DOT))
        assertEquals(3, LauncherIconSwitcher.allAliases.toSet().size)

        assertEquals(WidgetTheme.RED_DOT, WidgetThemeResolver.fromStorageKey("red_dot"))
        assertTrue(WidgetThemeResolver.resolveIsDark(WidgetTheme.RED_DOT, systemIsDark = false))
        val redWidget = WidgetThemeResolver.resolvePalette(WidgetTheme.RED_DOT, systemIsDark = false)
        assertEquals(0xFF000000L, redWidget.backgroundArgb)
        assertEquals(0xFFD71921L, redWidget.accentCyanArgb)
    }

    @Test
    fun qolHelpers_calendarDraft_plainSummary_andCheckInWindow() {
        val depMs = Instant.parse("2026-12-28T15:45:00Z").toEpochMilli()
        val arrMs = Instant.parse("2026-12-29T05:55:00Z").toEpochMilli()
        val rawFlight = Flight(
            id = "qol-1",
            flightNumber = "SQ 322",
            airlineName = "Singapore Airlines",
            airlineCode = "SQ",
            origin = sinAirport,
            destination = lhrAirport,
            departureEpochMs = depMs,
            arrivalEpochMs = arrMs,
            terminal = "3",
            gate = "A14",
            arrivalTerminal = "2",
            seat = "19K",
            bookingRef = "SGP26U"
        )

        val draft = FlightCalendarExporter.buildDraft(rawFlight, use24HourClock = true)
        assertEquals("SQ 322 · SIN → LHR", draft.title)
        assertEquals(depMs, draft.beginEpochMs)
        assertEquals(arrMs, draft.endEpochMs)
        assertTrue(draft.location.contains("SIN") && draft.location.contains("Gate A14"))
        assertTrue(draft.description.contains("Singapore Airlines") && draft.description.contains("SGP26U"))

        val summary = FlightShareCodec.buildPlainTextSummary(rawFlight, use24HourClock = true)
        assertTrue(summary.contains("SQ 322") && summary.contains("SIN → LHR") && summary.contains("Gate A14"))
        assertFalse("Plain summary must never leak PNR", summary.contains("SGP26U"))
        assertFalse("Plain summary must never leak seat", summary.contains("19K"))

        val resolvedAtT12h = FlightClock.resolve(rawFlight, depMs - 12L * 60L * 60_000L)
        val resolvedAtT2h = FlightClock.resolve(rawFlight, depMs - 2L * 60L * 60_000L)
        val resolvedAtT30h = FlightClock.resolve(rawFlight, depMs - 30L * 60L * 60_000L)
        assertTrue(resolvedAtT12h.isCheckInOpen)
        assertFalse(resolvedAtT2h.isCheckInOpen)
        assertFalse(resolvedAtT30h.isCheckInOpen)
    }
}
