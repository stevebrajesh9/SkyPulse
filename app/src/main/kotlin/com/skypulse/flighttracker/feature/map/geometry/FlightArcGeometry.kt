package com.skypulse.flighttracker.feature.map.geometry

import com.skypulse.flighttracker.core.model.flight.Flight
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory

data class CurvedRouteArc(
    val flown: List<Pair<Double, Double>>,
    val remaining: List<Pair<Double, Double>>,
    val aircraftPos: Pair<Double, Double>,
    val aircraftBearingDeg: Double
)

/**
 * Generates smooth, organic flight arcs for MapLibre:
 *  - Computes a great-circle base arc with a subtle poleward aviation bow so lines never look
 *    stiffly ruler-straight.
 *  - When a live GPS fix (or animated A -> B position) is present, applies a C1-continuous
 *    smoothstep offset blend anchored at that exact coordinate so BOTH the green flown curve and
 *    the blue remaining curve preserve the natural aviation bow with zero angular kink.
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
            return buildCurvedSplitThroughAnchor(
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

        val totalSamples = 72
        val baseArc = BaseArc(oLat, oLon, dLat, dLonU)

        val frac = flight.progressPercent.coerceIn(0, 100) / 100.0
        val splitPt = baseArc.sample(frac)

        val flown = if (frac > 0.0) {
            val steps = (frac * totalSamples).toInt().coerceIn(2, totalSamples)
            (0..steps).map { i ->
                if (i == steps) splitPt else baseArc.sample((i.toDouble() / steps) * frac)
            }
        } else {
            emptyList()
        }

        val remaining = if (frac < 1.0) {
            val steps = ((1.0 - frac) * totalSamples).toInt().coerceIn(2, totalSamples)
            (0..steps).map { i ->
                if (i == 0) splitPt else baseArc.sample(frac + (i.toDouble() / steps) * (1.0 - frac))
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
     * Builds a C1-continuous curved route arc split cleanly through an arbitrary intermediate
     * aircraft coordinate (used for smooth A -> B map animation frames so flown & remaining trails
     * stay naturally curved and attached to the moving aircraft icon).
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
        return buildCurvedSplitThroughAnchor(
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

    private fun buildCurvedSplitThroughAnchor(
        oLat: Double,
        oLon: Double,
        lLat: Double,
        lLonRaw: Double,
        dLat: Double,
        dLonU: Double,
        advanceFraction: Double,
        bearingOverrideDeg: Double?
    ): CurvedRouteArc {
        val baseArc = BaseArc(oLat, oLon, dLat, dLonU)
        val lLonU = unwrapLon(lLonRaw, oLon)
        val tAnchor = findClosestParameter(baseArc, lLat, lLonU)

        val (baseAnchorLat, baseAnchorLonU) = baseArc.sampleUnwrapped(tAnchor)
        val offLat = lLat - baseAnchorLat
        val offLon = lLonU - baseAnchorLonU

        fun blendWeight(t: Double): Double = if (t <= tAnchor) {
            val u = (t / tAnchor).coerceIn(0.0, 1.0)
            3.0 * u * u - 2.0 * u * u * u
        } else {
            val v = ((1.0 - t) / (1.0 - tAnchor)).coerceIn(0.0, 1.0)
            3.0 * v * v - 2.0 * v * v * v
        }

        fun sampleBlended(t: Double): Pair<Double, Double> {
            val clamped = t.coerceIn(0.0, 1.0)
            val (bLat, bLonU) = baseArc.sampleUnwrapped(clamped)
            val w = blendWeight(clamped)
            val lat = (bLat + w * offLat).coerceIn(-85.0, 85.0)
            val lon = wrapLon(bLonU + w * offLon)
            return lat to lon
        }

        val adv = advanceFraction.coerceIn(0.0, 0.98)
        val tSplit = if (adv <= 1e-4) tAnchor else (tAnchor + (1.0 - tAnchor) * adv).coerceIn(tAnchor, 0.99)
        val splitPt = if (adv <= 1e-4) (lLat.coerceIn(-85.0, 85.0) to wrapLon(lLonRaw)) else sampleBlended(tSplit)

        val flownSteps = 40
        val flown = (0..flownSteps).map { i ->
            if (i == flownSteps) splitPt else sampleBlended((i.toDouble() / flownSteps) * tSplit)
        }

        val remSteps = 52
        val remaining = (0..remSteps).map { i ->
            if (i == 0) splitPt else sampleBlended(tSplit + (i.toDouble() / remSteps) * (1.0 - tSplit))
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

    private fun findClosestParameter(baseArc: BaseArc, targetLat: Double, targetLonU: Double): Double {
        val steps = 48
        var bestT = 0.5
        var bestDistSq = Double.POSITIVE_INFINITY
        for (i in 0..steps) {
            val t = 0.02 + 0.96 * (i.toDouble() / steps)
            val (lat, lonU) = baseArc.sampleUnwrapped(t)
            val dLat = lat - targetLat
            val dLon = lonU - targetLonU
            val distSq = dLat * dLat + dLon * dLon
            if (distSq < bestDistSq) {
                bestDistSq = distSq
                bestT = t
            }
        }
        val step = 0.96 / steps
        var lo = (bestT - step).coerceAtLeast(0.02)
        var hi = (bestT + step).coerceAtMost(0.98)
        repeat(10) {
            val m1 = lo + (hi - lo) / 3.0
            val m2 = hi - (hi - lo) / 3.0
            val p1 = baseArc.sampleUnwrapped(m1)
            val p2 = baseArc.sampleUnwrapped(m2)
            val d1 = (p1.first - targetLat) * (p1.first - targetLat) + (p1.second - targetLonU) * (p1.second - targetLonU)
            val d2 = (p2.first - targetLat) * (p2.first - targetLat) + (p2.second - targetLonU) * (p2.second - targetLonU)
            if (d1 < d2) hi = m2 else lo = m1
        }
        return ((lo + hi) * 0.5).coerceIn(0.02, 0.98)
    }

    private class BaseArc(
        private val oLat: Double,
        private val oLon: Double,
        private val dLat: Double,
        private val dLonU: Double
    ) {
        private val x1: Double
        private val y1: Double
        private val z1: Double
        private val x2: Double
        private val y2: Double
        private val z2: Double
        private val omega: Double
        private val invSinOmega: Double
        private val nLat: Double
        private val nLon: Double
        private val extraBow: Double

        init {
            val lat1 = Math.toRadians(oLat)
            val lon1 = Math.toRadians(oLon)
            val lat2 = Math.toRadians(dLat)
            val lon2 = Math.toRadians(dLonU)

            val cLat1 = cos(lat1)
            x1 = cLat1 * cos(lon1)
            y1 = cLat1 * sin(lon1)
            z1 = sin(lat1)

            val cLat2 = cos(lat2)
            x2 = cLat2 * cos(lon2)
            y2 = cLat2 * sin(lon2)
            z2 = sin(lat2)

            val dot = (x1 * x2 + y1 * y2 + z1 * z2).coerceIn(-1.0, 1.0)
            omega = acos(dot)
            invSinOmega = if (omega < 1e-6) 0.0 else 1.0 / sin(omega)

            val chordLat = dLat - oLat
            val chordLon = dLonU - oLon
            val chordLen = hypot(chordLat, chordLon).coerceAtLeast(1e-4)

            val gcMid = interpolateSlerp(0.5)
            val gcMidLonU = unwrapLon(gcMid.second, oLon)
            val chordMidLat = (oLat + dLat) * 0.5
            val chordMidLon = (oLon + dLonU) * 0.5
            val gcDev = hypot(gcMid.first - chordMidLat, gcMidLonU - chordMidLon)

            var nx = -chordLon / chordLen
            var ny = chordLat / chordLen
            val avgLat = (oLat + dLat) * 0.5
            if ((avgLat >= 0.0 && nx < 0.0) || (avgLat < 0.0 && nx > 0.0)) {
                nx = -nx
                ny = -ny
            }
            nLat = nx
            nLon = ny
            extraBow = (0.075 * chordLen - gcDev).coerceAtLeast(0.0)
        }

        private fun interpolateSlerp(t: Double): Pair<Double, Double> {
            if (omega < 1e-6) return oLat to oLon
            val k1 = sin((1.0 - t) * omega) * invSinOmega
            val k2 = sin(t * omega) * invSinOmega
            val x = k1 * x1 + k2 * x2
            val y = k1 * y1 + k2 * y2
            val z = k1 * z1 + k2 * z2
            return Math.toDegrees(atan2(z, sqrt(x * x + y * y))) to Math.toDegrees(atan2(y, x))
        }

        fun sampleUnwrapped(t: Double): Pair<Double, Double> {
            val clamped = t.coerceIn(0.0, 1.0)
            val (gcLat, gcLonRaw) = interpolateSlerp(clamped)
            val gcLonU = unwrapLon(gcLonRaw, oLon)
            val offset = extraBow * sin(PI * clamped)
            return (gcLat + nLat * offset).coerceIn(-85.0, 85.0) to (gcLonU + nLon * offset)
        }

        fun sample(t: Double): Pair<Double, Double> {
            val (lat, lonU) = sampleUnwrapped(t)
            return lat to wrapLon(lonU)
        }
    }

    fun initialBearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLam = Math.toRadians(lon2 - lon1)
        val y = sin(dLam) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLam)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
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
