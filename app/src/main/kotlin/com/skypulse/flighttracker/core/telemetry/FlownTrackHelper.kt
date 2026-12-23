package com.skypulse.flighttracker.core.telemetry

import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.LiveFix
import com.skypulse.flighttracker.core.model.flight.TrackPoint

/**
 * Maintains the actual flown ADS-B breadcrumb trail on [com.skypulse.flighttracker.core.model.flight.Flight.flownTrack].
 *
 * - Ignores ground fixes and points closer than [MIN_DISTANCE_KM] (5 km) to the previous point.
 * - Caps stored history at [MAX_POINTS] (150) by evenly thinning the older track points so JSON stays tiny.
 */
object FlownTrackHelper {
    const val MIN_DISTANCE_KM = 5.0
    const val MAX_POINTS = 150

    fun appendFix(existing: List<TrackPoint>, fix: LiveFix): List<TrackPoint> {
        if (fix.onGround) return existing
        if (fix.lat !in -90.0..90.0 || fix.lon !in -180.0..180.0) return existing

        val last = existing.lastOrNull()
        if (last != null) {
            val distKm = AirportDirectory.distanceKm(last.lat, last.lon, fix.lat, fix.lon)
            if (distKm < MIN_DISTANCE_KM) return existing
        }

        val updated = existing + TrackPoint(
            lat = fix.lat,
            lon = fix.lon,
            altFt = fix.altitudeFeet.takeIf { it > 0 },
            atEpochMs = fix.atEpochMs
        )
        return if (updated.size <= MAX_POINTS) {
            updated
        } else {
            thin(updated, MAX_POINTS)
        }
    }

    private fun thin(points: List<TrackPoint>, maxCount: Int): List<TrackPoint> {
        if (points.size <= maxCount) return points
        val result = ArrayList<TrackPoint>(maxCount)
        val lastIdx = points.lastIndex
        for (i in 0 until maxCount) {
            val srcIdx = ((i.toDouble() / (maxCount - 1)) * lastIdx).toInt().coerceIn(0, lastIdx)
            result.add(points[srcIdx])
        }
        return result
    }
}
