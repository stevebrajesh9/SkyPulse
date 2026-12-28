package com.skypulse.flighttracker.core.config

/**
 * Pure-Kotlin Android OS capability & progressive-enhancement policy for `minSdk = 31` (Android 12+)
 * through Android 16/17+ (`targetSdk = 36`).
 *
 * Centralizes every API-level gate so runtime behavior on Android 12–17+ is deterministic and
 * directly unit-testable on the JVM without Android framework stubs.
 */
object OsCompatPolicy {
    const val API_ANDROID_12 = 31
    const val API_ANDROID_13 = 33
    const val API_ANDROID_14 = 34
    const val API_ANDROID_16 = 36

    /** Native `LocaleManager` per-app language switching requires Android 13+ (API 33+). */
    fun supportsPerAppLocaleManager(sdkInt: Int): Boolean = sdkInt >= API_ANDROID_13

    /** Runtime `POST_NOTIFICATIONS` permission prompt requires Android 13+ (API 33+). */
    fun requiresRuntimeNotificationPermission(sdkInt: Int): Boolean = sdkInt >= API_ANDROID_13

    /** 3-argument `startForeground(..., FOREGROUND_SERVICE_TYPE_SPECIAL_USE)` requires Android 14+ (API 34+). */
    fun supportsSpecialUseForegroundServiceType(sdkInt: Int): Boolean = sdkInt >= API_ANDROID_14

    /** Enhanced tactile constants (`SEGMENT_TICK`, `TOGGLE_ON`, `TOGGLE_OFF`) require Android 14+ (API 34+). */
    fun supportsRichHapticsApi34(sdkInt: Int): Boolean = sdkInt >= API_ANDROID_14

    /** Promoted ongoing Live Updates (`Notification.ProgressStyle`) require Android 16+ (API 36+). */
    fun supportsPromotedLiveUpdates(sdkInt: Int): Boolean = sdkInt >= API_ANDROID_16

    /** Samsung One UI Now Bar diagnostic controls only apply on Samsung devices running Android 16+ (API 36+). */
    fun supportsSamsungNowBarDiagnostics(sdkInt: Int, isSamsung: Boolean): Boolean =
        isSamsung && supportsPromotedLiveUpdates(sdkInt)

    /** Hardware display corner radii (`WindowInsets.getRoundedCorner`) are available on Android 12+ (API 31+). */
    fun supportsHardwareRoundedCorners(sdkInt: Int): Boolean = sdkInt >= API_ANDROID_12
}
