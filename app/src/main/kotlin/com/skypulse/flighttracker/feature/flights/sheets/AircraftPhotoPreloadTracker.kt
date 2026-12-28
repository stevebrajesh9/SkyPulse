package com.skypulse.flighttracker.feature.flights.sheets

/**
 * Pure-Kotlin state decision for zero-wait Coil 3 aircraft photo preloading and immediate RAM eviction.
 *
 * Keeps at most one active aircraft photo hot in memory for the currently selected boarding pass flight,
 * evicting the previous entry the instant the user switches flights or clears the aircraft/photo.
 */
data class AircraftPhotoPreloadDecision(
    val memoryKeyToEvict: String?,
    val urlToPreload: String?,
    val memoryKeyToPreload: String?,
    val nextActiveKey: String?
)

object AircraftPhotoPreloadTracker {

    /** Canonical Coil 3 memory & disk cache key shared between preloader and [YourPlaneSheet]. */
    fun memoryCacheKey(photoUrl: String): String =
        "skypulse_aircraft_photo_${photoUrl.trim()}"

    /**
     * Resolves what to evict and what to preload whenever `selectedFlight`, its aircraft name,
     * or its photo URL changes.
     */
    fun resolve(
        previousActiveKey: String?,
        flightId: String?,
        aircraftName: String?,
        photoUrl: String?
    ): AircraftPhotoPreloadDecision {
        val cleanName = aircraftName?.trim().orEmpty()
        val cleanUrl = photoUrl?.trim().orEmpty()
        val hasValidTarget = !flightId.isNullOrBlank() && cleanName.isNotEmpty() && cleanUrl.isNotEmpty()
        val desiredKey = if (hasValidTarget) memoryCacheKey(cleanUrl) else null

        if (desiredKey == previousActiveKey) {
            return AircraftPhotoPreloadDecision(
                memoryKeyToEvict = null,
                urlToPreload = null,
                memoryKeyToPreload = null,
                nextActiveKey = previousActiveKey
            )
        }

        return AircraftPhotoPreloadDecision(
            memoryKeyToEvict = previousActiveKey,
            urlToPreload = if (desiredKey != null) cleanUrl else null,
            memoryKeyToPreload = desiredKey,
            nextActiveKey = desiredKey
        )
    }
}
