package com.skypulse.flighttracker.feature.map.renderer

import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.feature.map.geometry.CurvedRouteArc
import kotlin.math.roundToLong

/** Positions closer than ~110 m (0.001 deg) and bearings within 1 deg are treated as "did not move". */
private const val POSITION_QUANTUM = 1_000.0

/**
 * Remembers what was last pushed to the MapLibre GeoJSON sources so identical frames cost zero
 * `setGeoJson()` calls. Lives in Compose `remember`, never touches the persistent TextureView.
 */
internal class MapUpdateGate {
    var structure: String? = null
    var position: String? = null

    /** True when a position-only change was skipped while the map was not visible. */
    var skippedWhileHidden = false

    fun record(structure: String, position: String) {
        this.structure = structure
        this.position = position
        skippedWhileHidden = false
    }

    fun isUnchanged(structure: String, position: String): Boolean =
        this.structure == structure && this.position == position
}

/** Everything that changes which layers/pills exist (routes, selection, theme, style reload). */
internal fun mapStructureSignature(
    flights: List<Flight>,
    focusedFlightId: String?,
    showAllRoutes: Boolean,
    isDarkTheme: Boolean,
    styleVersion: Int,
    isRedDot: Boolean = false
): String = buildString {
    append(styleVersion).append(':').append(isDarkTheme).append(':').append(isRedDot).append(':').append(showAllRoutes)
    append(':').append(focusedFlightId)
    for (flight in flights) {
        val airborne = !flight.isPast && flight.progressPercent in 1..99
        append('|').append(flight.id).append(':').append(flight.origin.iata)
        append('-').append(flight.destination.iata).append(':').append(airborne)
    }
}

/** Quantised aircraft coordinates + bearing for every visible flight. */
internal fun mapPositionSignature(
    flights: List<Flight>,
    arcsByFlightId: Map<String, CurvedRouteArc>
): String = buildString {
    for (flight in flights) {
        val arc = arcsByFlightId[flight.id] ?: continue
        append('|')
        append((arc.aircraftPos.first * POSITION_QUANTUM).roundToLong()).append(',')
        append((arc.aircraftPos.second * POSITION_QUANTUM).roundToLong()).append(',')
        append(arc.aircraftBearingDeg.roundToLong())
    }
}
