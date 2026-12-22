package com.skypulse.flighttracker.core.directory.world

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.InputStream
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.tan

/**
 * Conformal Web Mercator projection helper + loader for bundled Natural Earth 110m coastlines
 * (`assets/world_land.json`). Every polygon is pre-projected into Mercator `(mx, my)` units
 * where 1.0 = full equatorial circumference, guaranteeing a true 1:1 aspect ratio on all screens.
 */
object WorldLandDirectory {

    /** Each polygon is packed as `[mx0, my0, mx1, my1, ...]` to avoid per-vertex object allocations. */
    @Volatile
    var landPolygons: List<FloatArray> = emptyList()
        private set

    val isLoaded: Boolean get() = landPolygons.isNotEmpty()

    fun loadFromAssets(context: Context) {
        if (isLoaded) return
        context.assets.open("world_land.json").use { load(it) }
    }

    fun load(input: InputStream) {
        val text = input.bufferedReader(Charsets.UTF_8).readText()
        val root = Json.parseToJsonElement(text).jsonArray
        val list = ArrayList<FloatArray>(root.size)
        for (polyEl in root) {
            val ring = polyEl.jsonArray
            if (ring.size < 3) continue
            val packed = FloatArray(ring.size * 2)
            var count = 0
            for (ptEl in ring) {
                val pair = ptEl.jsonArray
                if (pair.size < 2) continue
                val lat = pair[0].jsonPrimitive.doubleOrNull ?: continue
                val lon = pair[1].jsonPrimitive.doubleOrNull ?: continue
                packed[count++] = lonToMercatorX(lon)
                packed[count++] = latToMercatorY(lat)
            }
            if (count >= 6) {
                list.add(if (count == packed.size) packed else packed.copyOf(count))
            }
        }
        landPolygons = list
    }

    /** Longitude in degrees -> normalized Mercator X in [-0.5, 0.5] (supports unwrapped longitudes outside ±180). */
    fun lonToMercatorX(lonDeg: Double): Float = (lonDeg / 360.0).toFloat()

    /** Latitude in degrees (clamped to ±82°) -> conformal Mercator Y (0 at equator, negative north). */
    fun latToMercatorY(latDeg: Double): Float {
        val clamped = latDeg.coerceIn(-82.0, 82.0)
        val rad = Math.toRadians(clamped)
        return (-ln(tan(PI / 4.0 + rad / 2.0)) / (2.0 * PI)).toFloat()
    }
}
