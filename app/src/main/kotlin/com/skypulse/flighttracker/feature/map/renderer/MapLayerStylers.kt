package com.skypulse.flighttracker.feature.map.renderer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.feature.map.geometry.CurvedRouteArc
import com.skypulse.flighttracker.feature.map.geometry.FlightArcGeometry
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedBlur
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotionSpec
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import kotlin.math.hypot
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.MultiLineString
import org.maplibre.geojson.Point
import kotlin.math.abs


internal fun loadThemedStyle(
    map: MapLibreMap,
    context: Context,
    styleUrl: String,
    isDarkTheme: Boolean,
    isRedDot: Boolean = false,
    onDone: (Boolean) -> Unit
) {
    runCatching {
        map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
            installSkyPulseLayers(style, context, isDarkTheme, isRedDot)
            onDone(true)
        }
    }.onFailure {
        onDone(false)
    }
}

internal fun installSkyPulseLayers(
    style: Style,
    context: Context,
    isDarkTheme: Boolean,
    isRedDot: Boolean = false
) {
    val remColor = when {
        isRedDot -> "#D71921"
        isDarkTheme -> "#3898FF"
        else -> "#0066D6"
    }
    val remGlow = when {
        isRedDot -> "#D71921"
        isDarkTheme -> "#0A84FF"
        else -> "#0066D6"
    }
    val flownColor = when {
        isRedDot -> "#FFFFFF"
        isDarkTheme -> "#30D158"
        else -> "#15803D"
    }
    val dotFill = "#FFFFFF"
    val dotStroke = when {
        isRedDot -> "#D71921"
        isDarkTheme -> "#0A84FF"
        else -> "#0066D6"
    }

    if (style.getImage(IMG_PLANE) == null) {
        style.addImage(IMG_PLANE, createAirplaneBitmap(context, isDarkTheme))
    }

    if (style.getSource(SRC_REMAINING) == null) style.addSource(GeoJsonSource(SRC_REMAINING))
    if (style.getSource(SRC_FLOWN) == null) style.addSource(GeoJsonSource(SRC_FLOWN))
    if (style.getSource(SRC_AIRPORTS) == null) style.addSource(GeoJsonSource(SRC_AIRPORTS))
    if (style.getSource(SRC_PLANES) == null) style.addSource(GeoJsonSource(SRC_PLANES))

    if (style.getLayer(LAYER_REMAINING_GLOW) == null) {
        style.addLayer(
            LineLayer(LAYER_REMAINING_GLOW, SRC_REMAINING).withProperties(
                PropertyFactory.lineColor(remGlow),
                PropertyFactory.lineOpacity(if (isDarkTheme) 0.28f else 0.20f),
                PropertyFactory.lineWidth(if (isDarkTheme) 10f else 9f),
                PropertyFactory.lineBlur(4f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(LAYER_REMAINING_CORE) == null) {
        style.addLayer(
            LineLayer(LAYER_REMAINING_CORE, SRC_REMAINING).withProperties(
                PropertyFactory.lineColor(remColor),
                PropertyFactory.lineOpacity(0.95f),
                PropertyFactory.lineWidth(3.2f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(LAYER_FLOWN_GLOW) == null) {
        style.addLayer(
            LineLayer(LAYER_FLOWN_GLOW, SRC_FLOWN).withProperties(
                PropertyFactory.lineColor(flownColor),
                PropertyFactory.lineOpacity(if (isDarkTheme) 0.32f else 0.22f),
                PropertyFactory.lineWidth(if (isDarkTheme) 11f else 9.5f),
                PropertyFactory.lineBlur(4f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(LAYER_FLOWN_CORE) == null) {
        style.addLayer(
            LineLayer(LAYER_FLOWN_CORE, SRC_FLOWN).withProperties(
                PropertyFactory.lineColor(flownColor),
                PropertyFactory.lineOpacity(0.98f),
                PropertyFactory.lineWidth(3.6f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
            )
        )
    }
    if (style.getLayer(LAYER_AIRPORT_HALO) == null) {
        style.addLayer(
            CircleLayer(LAYER_AIRPORT_HALO, SRC_AIRPORTS).withProperties(
                PropertyFactory.circleRadius(9f),
                PropertyFactory.circleColor(remGlow),
                PropertyFactory.circleOpacity(if (isDarkTheme) 0.28f else 0.22f)
            )
        )
    }
    if (style.getLayer(LAYER_AIRPORT_DOT) == null) {
        style.addLayer(
            CircleLayer(LAYER_AIRPORT_DOT, SRC_AIRPORTS).withProperties(
                PropertyFactory.circleRadius(4.2f),
                PropertyFactory.circleColor(dotFill),
                PropertyFactory.circleStrokeWidth(1.8f),
                PropertyFactory.circleStrokeColor(dotStroke)
            )
        )
    }
    if (style.getLayer(LAYER_AIRPORT_PILL) == null) {
        style.addLayer(
            SymbolLayer(LAYER_AIRPORT_PILL, SRC_AIRPORTS).withProperties(
                PropertyFactory.iconImage(Expression.get("pill_id")),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_TOP),
                PropertyFactory.iconOffset(arrayOf(0f, 10f)),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
        )
    }
    if (style.getLayer(LAYER_PLANE) == null) {
        style.addLayer(
            SymbolLayer(LAYER_PLANE, SRC_PLANES).withProperties(
                PropertyFactory.iconImage(IMG_PLANE),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                PropertyFactory.iconRotate(Expression.get("bearing")),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.iconSize(1.0f)
            )
        )
    }
}


internal fun updateFlightLayers(
    style: Style,
    context: Context,
    flights: List<Flight>,
    focusedFlight: Flight?,
    arcsByFlightId: Map<String, CurvedRouteArc>,
    isDarkTheme: Boolean,
    isRedDot: Boolean = false
) {
    val remainingFeatures = mutableListOf<Feature>()
    val flownFeatures = mutableListOf<Feature>()
    val airportFeatures = mutableListOf<Feature>()
    val planeFeatures = mutableListOf<Feature>()
    val seenAirports = HashSet<String>()
    val themeTag = when {
        isRedDot -> "reddot"
        isDarkTheme -> "dark"
        else -> "light"
    }

    for (flight in flights) {
        val arc = arcsByFlightId[flight.id] ?: FlightArcGeometry.buildRouteArc(flight)
        if (arc.flown.size >= 2) {
            toDateLineSafeLine(arc.flown)?.let { flownFeatures.add(Feature.fromGeometry(it)) }
        }
        if (arc.remaining.size >= 2) {
            toDateLineSafeLine(arc.remaining)?.let { remainingFeatures.add(Feature.fromGeometry(it)) }
        }

        val showAircraft = focusedFlight != null || (!flight.isPast && flight.progressPercent in 1..99)
        if (showAircraft) {
            val pf = Feature.fromGeometry(Point.fromLngLat(arc.aircraftPos.second, arc.aircraftPos.first))
            pf.addNumberProperty("bearing", arc.aircraftBearingDeg)
            planeFeatures.add(pf)
        }

        for (ap in listOf(flight.origin, flight.destination)) {
            if (seenAirports.add(ap.iata)) {
                val pillId = "skypulse-pill-$themeTag-${ap.iata}"
                if (style.getImage(pillId) == null) {
                    style.addImage(pillId, createAirportPillBitmap(context, ap.iata, isDarkTheme, isRedDot))
                }
                val f = Feature.fromGeometry(Point.fromLngLat(ap.lon, ap.lat))
                f.addStringProperty("pill_id", pillId)
                airportFeatures.add(f)
            }
        }
    }

    style.getSourceAs<GeoJsonSource>(SRC_REMAINING)?.setGeoJson(FeatureCollection.fromFeatures(remainingFeatures))
    style.getSourceAs<GeoJsonSource>(SRC_FLOWN)?.setGeoJson(FeatureCollection.fromFeatures(flownFeatures))
    style.getSourceAs<GeoJsonSource>(SRC_AIRPORTS)?.setGeoJson(FeatureCollection.fromFeatures(airportFeatures))
    style.getSourceAs<GeoJsonSource>(SRC_PLANES)?.setGeoJson(FeatureCollection.fromFeatures(planeFeatures))
}

/** Splits a polyline cleanly at ±180° longitude jumps so MapLibre never draws a line across the map. */
internal fun toDateLineSafeLine(pts: List<Pair<Double, Double>>): org.maplibre.geojson.Geometry? {
    if (pts.size < 2) return null
    val segments = mutableListOf<List<Point>>()
    var current = mutableListOf<Point>()
    for (i in pts.indices) {
        val (lat, lon) = pts[i]
        if (i > 0 && abs(lon - pts[i - 1].second) > 180.0) {
            if (current.size >= 2) segments.add(current)
            current = mutableListOf()
        }
        current.add(Point.fromLngLat(lon, lat))
    }
    if (current.size >= 2) segments.add(current)
    return when {
        segments.isEmpty() -> null
        segments.size == 1 -> LineString.fromLngLats(segments[0])
        else -> MultiLineString.fromLngLats(segments)
    }
}


/** Crisp themed airplane icon facing North (0° bearing) for MapLibre SymbolLayer rotation. */
internal fun createAirplaneBitmap(context: Context, isDarkTheme: Boolean): Bitmap {
    val d = context.resources.displayMetrics.density
    val size = (34 * d).toInt().coerceAtLeast(48)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val cx = size * 0.5f
    val cy = size * 0.5f
    val s = size * 0.34f

    val path = AndroidPath().apply {
        moveTo(cx, cy - s * 1.15f)                // Nose (North)
        lineTo(cx + s * 0.24f, cy - s * 0.22f)
        lineTo(cx + s * 1.08f, cy + s * 0.34f)    // Right wing
        lineTo(cx + s * 1.02f, cy + s * 0.56f)
        lineTo(cx + s * 0.20f, cy + s * 0.24f)
        lineTo(cx + s * 0.16f, cy + s * 0.88f)
        lineTo(cx + s * 0.48f, cy + s * 1.14f)    // Right tail
        lineTo(cx + s * 0.42f, cy + s * 1.24f)
        lineTo(cx, cy + s * 1.02f)
        lineTo(cx - s * 0.42f, cy + s * 1.24f)    // Left tail
        lineTo(cx - s * 0.48f, cy + s * 1.14f)
        lineTo(cx - s * 0.16f, cy + s * 0.88f)
        lineTo(cx - s * 0.20f, cy + s * 0.24f)
        lineTo(cx - s * 1.02f, cy + s * 0.56f)
        lineTo(cx - s * 1.08f, cy + s * 0.34f)    // Left wing
        lineTo(cx - s * 0.24f, cy - s * 0.22f)
        close()
    }

    val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isDarkTheme) AndroidColor.argb(120, 0, 0, 0) else AndroidColor.argb(235, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * d
        strokeJoin = Paint.Join.ROUND
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isDarkTheme) AndroidColor.WHITE else AndroidColor.rgb(10, 10, 12)
        style = Paint.Style.FILL
    }
    c.drawPath(path, outline)
    c.drawPath(path, fill)
    return bmp
}

/** Flighty-style themed IATA badge rendered as a crisp bitmap for MapLibre. */
internal fun createAirportPillBitmap(
    context: Context,
    iata: String,
    isDarkTheme: Boolean,
    isRedDot: Boolean = false
): Bitmap {
    val d = context.resources.displayMetrics.density
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isDarkTheme) AndroidColor.WHITE else AndroidColor.rgb(10, 10, 12)
        textSize = 11.5f * d
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        letterSpacing = 0.08f
    }
    val textW = textPaint.measureText(iata)
    val fm = textPaint.fontMetrics
    val textH = fm.descent - fm.ascent
    val padH = 7f * d
    val padV = 3.5f * d
    val w = (textW + padH * 2).toInt().coerceAtLeast(32)
    val h = (textH + padV * 2).toInt().coerceAtLeast(20)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = AndroidCanvas(bmp)
    val rect = RectF(1f, 1f, w - 1f, h - 1f)
    val r = 6f * d

    c.drawRoundRect(
        rect, r, r,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDarkTheme) AndroidColor.argb(220, 14, 14, 16) else AndroidColor.argb(242, 255, 255, 255)
            style = Paint.Style.FILL
        }
    )
    c.drawRoundRect(
        rect, r, r,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = when {
                isRedDot -> AndroidColor.argb(150, 215, 25, 33)
                isDarkTheme -> AndroidColor.argb(110, 255, 255, 255)
                else -> AndroidColor.argb(42, 0, 0, 0)
            }
            style = Paint.Style.STROKE
            strokeWidth = 1f * d
        }
    )
    val baseline = padV - fm.ascent
    c.drawText(iata, padH, baseline, textPaint)
    return bmp
}
