package com.skypulse.flighttracker.data

import com.skypulse.flighttracker.model.Flight
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class CurvedRouteArc(
    val flown: List<Pair<Double, Double>>,
    val remaining: List<Pair<Double, Double>>,
    val aircraftPos: Pair<Double, Double>,
    val aircraftBearingDeg: Double
)

/**
 * Generates smooth, organic flight arcs for MapLibre:
 *  - When a live GPS fix is present, constructs a C1-continuous Cubic Hermite spline through
 *    (origin -> livePos -> destination) so the green flown curve and blue remaining curve meet
 *    at the exact aircraft coordinate with zero angular kink.
 *  - Otherwise, uses great-circle interpolation with a subtle poleward aviation bow on short or
 *    equatorial routes so lines never look stiffly ruler-straight.
 */
object FlightArcGeometry {

    fun buildRouteArc(flight: Flight): CurvedRouteArc {
        val oLat = flight.origin.lat
        val oLon = flight.origin.lon
        val dLat = flight.destination.lat
        val dLonU = unwrapLon(flight.destination.lon, oLon)

        val liveLat = flight.liveLat
        val liveLon = flight.liveLon
        val hasLivePos = liveLat != null && liveLon != null &&
            !flight.isPast && flight.progressPercent in 1..99

        if (hasLivePos) {
            return buildHermiteSplitArc(
                oLat = oLat,
                oLon = oLon,
                lLat = liveLat,
                lLonRaw = liveLon,
                dLat = dLat,
                dLonU = dLonU,
                advanceFraction = flight.liveAdvanceFraction,
                bearingOverrideDeg = null
            )
        }

        // Scheduled / time-estimated curve: great-circle with subtle poleward bow if too flat
        val totalSamples = 72
        val chordLat = dLat - oLat
        val chordLon = dLonU - oLon
        val chordLen = hypot(chordLat, chordLon).coerceAtLeast(1e-4)

        val gcMid = AirportDirectory.interpolateGreatCircle(oLat, oLon, dLat, dLonU, 0.5)
        val gcMidLonU = unwrapLon(gcMid.second, oLon)
        val chordMidLat = (oLat + dLat) * 0.5
        val chordMidLon = (oLon + dLonU) * 0.5
        val gcDev = hypot(gcMid.first - chordMidLat, gcMidLonU - chordMidLon)

        // Normal perpendicular to chord, oriented poleward (north if avgLat >= 0, south if < 0)
        var nLat = -chordLon / chordLen
        var nLon = chordLat / chordLen
        val avgLat = (oLat + dLat) * 0.5
        if ((avgLat >= 0.0 && nLat < 0.0) || (avgLat < 0.0 && nLat > 0.0)) {
            nLat = -nLat
            nLon = -nLon
        }
        val extraBow = (0.075 * chordLen - gcDev).coerceAtLeast(0.0)

        fun sampleScheduled(t: Double): Pair<Double, Double> {
            val clamped = t.coerceIn(0.0, 1.0)
            val (gcLat, gcLonRaw) = AirportDirectory.interpolateGreatCircle(oLat, oLon, dLat, dLonU, clamped)
            val gcLonU = unwrapLon(gcLonRaw, oLon)
            val offset = extraBow * sin(PI * clamped)
            return (gcLat + nLat * offset).coerceIn(-85.0, 85.0) to wrapLon(gcLonU + nLon * offset)
        }

        val frac = flight.progressPercent.coerceIn(0, 100) / 100.0
        val splitPt = sampleScheduled(frac)

        val flown = if (frac > 0.0) {
            val steps = (frac * totalSamples).toInt().coerceIn(2, totalSamples)
            (0..steps).map { i ->
                if (i == steps) splitPt else sampleScheduled((i.toDouble() / steps) * frac)
            }
        } else {
            emptyList()
        }

        val remaining = if (frac < 1.0) {
            val steps = ((1.0 - frac) * totalSamples).toInt().coerceIn(2, totalSamples)
            (0..steps).map { i ->
                if (i == 0) splitPt else sampleScheduled(frac + (i.toDouble() / steps) * (1.0 - frac))
            }
        } else {
            emptyList()
        }

        val bearing = when {
            remaining.size >= 2 -> initialBearingDeg(
                splitPt.first, splitPt.second,
                remaining[1].first, remaining[1].second
            )
            flown.size >= 2 -> initialBearingDeg(
                flown[flown.lastIndex - 1].first, flown[flown.lastIndex - 1].second,
                splitPt.first, splitPt.second
            )
            else -> initialBearingDeg(oLat, oLon, dLat, dLonU)
        }

        return CurvedRouteArc(
            flown = flown,
            remaining = remaining,
            aircraftPos = splitPt,
            aircraftBearingDeg = bearing
        )
    }

    /**
     * Builds a C1-continuous route arc split cleanly through an arbitrary intermediate aircraft
     * coordinate (used for smooth A -> B map animation frames so flown & remaining trails stay
     * attached to the moving aircraft icon).
     */
    fun buildRouteArcThroughPosition(
        flight: Flight,
        posLat: Double,
        posLon: Double,
        bearingOverrideDeg: Double? = null
    ): CurvedRouteArc {
        val oLat = flight.origin.lat
        val oLon = flight.origin.lon
        val dLat = flight.destination.lat
        val dLonU = unwrapLon(flight.destination.lon, oLon)
        return buildHermiteSplitArc(
            oLat = oLat,
            oLon = oLon,
            lLat = posLat,
            lLonRaw = posLon,
            dLat = dLat,
            dLonU = dLonU,
            advanceFraction = 0.0,
            bearingOverrideDeg = bearingOverrideDeg
        )
    }

    /** Date-line-safe linear coordinate interpolation for smooth A -> B aircraft gliding. */
    fun interpolatePositionDateLineSafe(
        from: Pair<Double, Double>,
        to: Pair<Double, Double>,
        fraction: Double
    ): Pair<Double, Double> {
        val t = fraction.coerceIn(0.0, 1.0)
        val lat = (from.first + (to.first - from.first) * t).coerceIn(-85.0, 85.0)
        val toLonU = unwrapLon(to.second, from.second)
        val lon = wrapLon(from.second + (toLonU - from.second) * t)
        return lat to lon
    }

    /** Shortest-angle bearing interpolation (handles 350 -> 10 deg wraparound cleanly). */
    fun interpolateBearingDeg(fromDeg: Double, toDeg: Double, fraction: Double): Double {
        val t = fraction.coerceIn(0.0, 1.0)
        val delta = (((toDeg - fromDeg) + 540.0) % 360.0) - 180.0
        return (fromDeg + delta * t + 360.0) % 360.0
    }

    private fun buildHermiteSplitArc(
        oLat: Double,
        oLon: Double,
        lLat: Double,
        lLonRaw: Double,
        dLat: Double,
        dLonU: Double,
        advanceFraction: Double,
        bearingOverrideDeg: Double?
    ): CurvedRouteArc {
        val lLonU = unwrapLon(lLonRaw, oLon)
        val d1 = hypot(lLat - oLat, lLonU - oLon).coerceAtLeast(1e-4)
        val d2 = hypot(dLat - lLat, dLonU - lLonU).coerceAtLeast(1e-4)
        val dTotal = d1 + d2

        val dirLat = (dLat - oLat) / dTotal
        val dirLon = (dLonU - oLon) / dTotal

        val m1InLat = dirLat * d1
        val m1InLon = dirLon * d1
        val m0Lat = 1.5 * (lLat - oLat) - 0.5 * m1InLat
        val m0Lon = 1.5 * (lLonU - oLon) - 0.5 * m1InLon

        val m1OutLat = dirLat * d2
        val m1OutLon = dirLon * d2
        val m2Lat = 1.5 * (dLat - lLat) - 0.5 * m1OutLat
        val m2Lon = 1.5 * (dLonU - lLonU) - 0.5 * m1OutLon

        val flownSteps = 36
        val flownToLive = (0..flownSteps).map { i ->
            val t = i.toDouble() / flownSteps
            val (lat, lonU) = hermite(oLat, oLon, m0Lat, m0Lon, lLat, lLonU, m1InLat, m1InLon, t)
            lat to wrapLon(lonU)
        }

        val adv = advanceFraction.coerceIn(0.0, 0.98)
        if (adv <= 1e-4) {
            val remSteps = 52
            val remaining = (0..remSteps).map { i ->
                val t = i.toDouble() / remSteps
                val (lat, lonU) = hermite(lLat, lLonU, m1OutLat, m1OutLon, dLat, dLonU, m2Lat, m2Lon, t)
                lat to wrapLon(lonU)
            }
            val bearing = bearingOverrideDeg ?: initialBearingDeg(
                remaining[0].first, remaining[0].second,
                remaining[1].first, remaining[1].second
            )
            return CurvedRouteArc(
                flown = flownToLive,
                remaining = remaining,
                aircraftPos = lLat to wrapLon(lLonRaw),
                aircraftBearingDeg = bearing
            )
        }

        val splitRaw = hermite(lLat, lLonU, m1OutLat, m1OutLon, dLat, dLonU, m2Lat, m2Lon, adv)
        val splitPt = splitRaw.first to wrapLon(splitRaw.second)

        val advSteps = (adv * 32.0).toInt().coerceIn(2, 32)
        val driftedTail = (1..advSteps).map { i ->
            if (i == advSteps) splitPt
            else {
                val t = (i.toDouble() / advSteps) * adv
                val (lat, lonU) = hermite(lLat, lLonU, m1OutLat, m1OutLon, dLat, dLonU, m2Lat, m2Lon, t)
                lat to wrapLon(lonU)
            }
        }
        val flown = flownToLive + driftedTail

        val remSteps = ((1.0 - adv) * 52.0).toInt().coerceIn(2, 52)
        val remaining = (0..remSteps).map { i ->
            if (i == 0) splitPt
            else {
                val t = adv + (i.toDouble() / remSteps) * (1.0 - adv)
                val (lat, lonU) = hermite(lLat, lLonU, m1OutLat, m1OutLon, dLat, dLonU, m2Lat, m2Lon, t)
                lat to wrapLon(lonU)
            }
        }

        val bearing = bearingOverrideDeg ?: when {
            remaining.size >= 2 -> initialBearingDeg(
                remaining[0].first, remaining[0].second,
                remaining[1].first, remaining[1].second
            )
            flown.size >= 2 -> initialBearingDeg(
                flown[flown.lastIndex - 1].first, flown[flown.lastIndex - 1].second,
                splitPt.first, splitPt.second
            )
            else -> initialBearingDeg(oLat, oLon, dLat, dLonU)
        }
        return CurvedRouteArc(
            flown = flown,
            remaining = remaining,
            aircraftPos = splitPt,
            aircraftBearingDeg = bearing
        )
    }

    fun initialBearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLam = Math.toRadians(lon2 - lon1)
        val y = sin(dLam) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLam)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }

    private fun hermite(
        p0Lat: Double, p0Lon: Double,
        m0Lat: Double, m0Lon: Double,
        p1Lat: Double, p1Lon: Double,
        m1Lat: Double, m1Lon: Double,
        t: Double
    ): Pair<Double, Double> {
        val t2 = t * t
        val t3 = t2 * t
        val h00 = 2.0 * t3 - 3.0 * t2 + 1.0
        val h10 = t3 - 2.0 * t2 + t
        val h01 = -2.0 * t3 + 3.0 * t2
        val h11 = t3 - t2
        val lat = (h00 * p0Lat + h10 * m0Lat + h01 * p1Lat + h11 * m1Lat).coerceIn(-85.0, 85.0)
        val lon = h00 * p0Lon + h10 * m0Lon + h01 * p1Lon + h11 * m1Lon
        return lat to lon
    }

    private fun unwrapLon(lon: Double, refLon: Double): Double {
        var out = lon
        while (out - refLon > 180.0) out -= 360.0
        while (out - refLon < -180.0) out += 360.0
        return out
    }

    private fun wrapLon(lon: Double): Double {
        var w = ((lon + 540.0) % 360.0) - 180.0
        if (w == -180.0 && lon > 0.0) w = 180.0
        return w
    }
}
