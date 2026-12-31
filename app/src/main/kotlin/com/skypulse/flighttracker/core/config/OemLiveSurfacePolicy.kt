package com.skypulse.flighttracker.core.config

/** How the OS/OEM will surface SkyPulse's ongoing live-flight notification on this device. */
enum class LiveSurface {
    /** Samsung One UI 7+ Now Bar via API 36+ promoted updates. */
    SAMSUNG_NOW_BAR,

    /** AOSP Promoted Live Updates (Pixel & other Android 16+ devices). */
    PROMOTED_LIVE_UPDATES,

    /** Standard ongoing notification (Android 12–15 on every OEM; capsule/pill OEMs layer on top). */
    STANDARD_ONGOING
}

/**
 * Pure-Kotlin cross-OEM dynamic-surface policy for the Live Update / Now Bar feature.
 *
 * Reality check this policy encodes:
 *  - Android 16+ (API 36+): AOSP Promoted Live Updates (`Notification.ProgressStyle` +
 *    `android.requestPromotedOngoing`) work on Pixel and every OEM shipping Android 16;
 *    Samsung One UI additionally renders them in the Now Bar.
 *  - Android 12–15: OEM "dynamic pills/islands" (OnePlus/OPPO Live Alerts, Xiaomi HyperOS
 *    HyperIsland, Vivo/Honor/Nothing capsules) have NO public API — they all render the
 *    standard ongoing notification, with OEM overlays the user enables in system settings.
 *    SkyPulse therefore keeps one correct ongoing notification everywhere and only surfaces
 *    OEM-specific guidance for known dynamic-pill manufacturers.
 *
 * Zero Android imports so the whole policy is JVM unit-testable.
 */
object OemLiveSurfacePolicy {

    /** OEMs whose Android builds ship dynamic-pill / island / capsule notification overlays. */
    private val DYNAMIC_PILL_OEM_KEYWORDS = listOf(
        "xiaomi", "redmi", "poco", "oppo", "oneplus", "vivo", "honor", "nothing", "realme"
    )

    fun resolve(manufacturer: String?, sdkInt: Int): LiveSurface = when {
        manufacturer.equals("samsung", ignoreCase = true) && sdkInt >= OsCompatPolicy.API_ANDROID_16 ->
            LiveSurface.SAMSUNG_NOW_BAR
        sdkInt >= OsCompatPolicy.API_ANDROID_16 -> LiveSurface.PROMOTED_LIVE_UPDATES
        else -> LiveSurface.STANDARD_ONGOING
    }

    /** True for OnePlus/OPPO/Xiaomi/Redmi/POCO/Vivo/Honor/Nothing/Realme builds with pill overlays. */
    fun isKnownDynamicPillOem(manufacturer: String?): Boolean =
        manufacturer != null && DYNAMIC_PILL_OEM_KEYWORDS.any { manufacturer.contains(it, ignoreCase = true) }
}