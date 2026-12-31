package com.skypulse.flighttracker

import com.skypulse.flighttracker.core.config.LiveSurface
import com.skypulse.flighttracker.core.config.OemLiveSurfacePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM coverage for the cross-OEM dynamic-surface policy that decides how SkyPulse's
 * ongoing live-flight notification is surfaced (Samsung Now Bar vs AOSP Promoted Live
 * Updates vs standard ongoing) and which OEMs ship dynamic-pill/island overlays.
 */
class OemLiveSurfacePolicyTests {

    @Test
    fun resolve_samsungOnApi36Plus_usesNowBar() {
        assertEquals(LiveSurface.SAMSUNG_NOW_BAR, OemLiveSurfacePolicy.resolve("samsung", 36))
        assertEquals(LiveSurface.SAMSUNG_NOW_BAR, OemLiveSurfacePolicy.resolve("SAMSUNG", 37))
        assertEquals(LiveSurface.SAMSUNG_NOW_BAR, OemLiveSurfacePolicy.resolve("Samsung", 40))
    }

    @Test
    fun resolve_samsungBelowApi36_isStandardOngoing() {
        assertEquals(LiveSurface.STANDARD_ONGOING, OemLiveSurfacePolicy.resolve("samsung", 35))
        assertEquals(LiveSurface.STANDARD_ONGOING, OemLiveSurfacePolicy.resolve("samsung", 34))
        assertEquals(LiveSurface.STANDARD_ONGOING, OemLiveSurfacePolicy.resolve("samsung", 31))
    }

    @Test
    fun resolve_otherManufacturerOnApi36Plus_usesPromotedLiveUpdates() {
        assertEquals(LiveSurface.PROMOTED_LIVE_UPDATES, OemLiveSurfacePolicy.resolve("google", 36))
        assertEquals(LiveSurface.PROMOTED_LIVE_UPDATES, OemLiveSurfacePolicy.resolve("Xiaomi", 36))
        assertEquals(LiveSurface.PROMOTED_LIVE_UPDATES, OemLiveSurfacePolicy.resolve(null, 36))
        assertEquals(LiveSurface.PROMOTED_LIVE_UPDATES, OemLiveSurfacePolicy.resolve("", 36))
    }

    @Test
    fun resolve_belowApi36_isAlwaysStandardOngoing() {
        assertEquals(LiveSurface.STANDARD_ONGOING, OemLiveSurfacePolicy.resolve("google", 35))
        assertEquals(LiveSurface.STANDARD_ONGOING, OemLiveSurfacePolicy.resolve(null, 30))
        assertEquals(LiveSurface.STANDARD_ONGOING, OemLiveSurfacePolicy.resolve("OnePlus", 33))
    }

    @Test
    fun isKnownDynamicPillOem_matchesCapsuleIslandOems_caseInsensitively() {
        assertTrue(OemLiveSurfacePolicy.isKnownDynamicPillOem("Xiaomi"))
        assertTrue(OemLiveSurfacePolicy.isKnownDynamicPillOem("REDMI"))
        assertTrue(OemLiveSurfacePolicy.isKnownDynamicPillOem("POCO"))
        assertTrue(OemLiveSurfacePolicy.isKnownDynamicPillOem("OPPO"))
        assertTrue(OemLiveSurfacePolicy.isKnownDynamicPillOem("OnePlus"))
        assertTrue(OemLiveSurfacePolicy.isKnownDynamicPillOem("vivo"))
        assertTrue(OemLiveSurfacePolicy.isKnownDynamicPillOem("HONOR"))
        assertTrue(OemLiveSurfacePolicy.isKnownDynamicPillOem("Nothing"))
        assertTrue(OemLiveSurfacePolicy.isKnownDynamicPillOem("realme"))
    }

    @Test
    fun isKnownDynamicPillOem_rejectsSamsungGoogleAppleAndNull() {
        assertFalse(OemLiveSurfacePolicy.isKnownDynamicPillOem("samsung"))
        assertFalse(OemLiveSurfacePolicy.isKnownDynamicPillOem("google"))
        assertFalse(OemLiveSurfacePolicy.isKnownDynamicPillOem("Apple"))
        assertFalse(OemLiveSurfacePolicy.isKnownDynamicPillOem(null))
        assertFalse(OemLiveSurfacePolicy.isKnownDynamicPillOem(""))
    }
}