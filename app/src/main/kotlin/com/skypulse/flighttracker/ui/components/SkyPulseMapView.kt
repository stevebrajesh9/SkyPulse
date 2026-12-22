package com.skypulse.flighttracker.ui.components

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
import com.skypulse.flighttracker.data.AirportDirectory
import com.skypulse.flighttracker.data.CurvedRouteArc
import com.skypulse.flighttracker.data.FlightArcGeometry
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.ui.theme.LocalReducedBlur
import com.skypulse.flighttracker.ui.theme.LocalReducedMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseMotionSpec
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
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

private const val STYLE_CARTO_DARK = "https://basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json"
private const val STYLE_OPENFREEMAP_DARK = "https://tiles.openfreemap.org/styles/dark"
private const val STYLE_CARTO_LIGHT = "https://basemaps.cartocdn.com/gl/positron-gl-style/style.json"
private const val STYLE_OPENFREEMAP_LIGHT = "https://tiles.openfreemap.org/styles/positron"

/** Active basemap vector tile source reported to [com.skypulse.flighttracker.ui.screens.MapScreen]. */
enum class MapTileSource(val attributionChipText: String) {
    CARTO("© OSM · CARTO"),
    OPENFREEMAP("© OSM · OpenFreeMap")
}

private const val SRC_REMAINING = "skypulse-src-remaining"
private const val SRC_FLOWN = "skypulse-src-flown"
private const val SRC_AIRPORTS = "skypulse-src-airports"
private const val SRC_PLANES = "skypulse-src-planes"

private const val LAYER_REMAINING_GLOW = "skypulse-layer-rem-glow"
private const val LAYER_REMAINING_CORE = "skypulse-layer-rem-core"
private const val LAYER_FLOWN_GLOW = "skypulse-layer-flown-glow"
private const val LAYER_FLOWN_CORE = "skypulse-layer-flown-core"
private const val LAYER_AIRPORT_HALO = "skypulse-layer-airport-halo"
private const val LAYER_AIRPORT_DOT = "skypulse-layer-airport-dot"
private const val LAYER_AIRPORT_PILL = "skypulse-layer-airport-pill"
private const val LAYER_PLANE = "skypulse-layer-plane"
private const val IMG_PLANE = "skypulse-img-plane"

/**
 * Hardware-accelerated black vector map backed by MapLibre Native Android + CARTO Dark Matter
 * ($0, no API key / no billing card, real city/ocean/country labels, smooth 3D camera tilt).
 * Falls back cleanly to our monochrome offline [WorldRouteMapCanvas] inside Compose Previews.
 */
@Composable
fun SkyPulseMapView(
    flights: List<Flight>,
    focusedFlight: Flight?,
    showAllRoutes: Boolean,
    interactive: Boolean,
    isDarkTheme: Boolean = SkyPulseTheme.colors.isDark,
    topPadding: Dp = 96.dp,
    bottomPadding: Dp = 360.dp,
    endPadding: Dp = 52.dp,
    cameraResetKey: Int = 0,
    onMapTap: (() -> Unit)? = null,
    onActiveTileSourceChanged: (MapTileSource) -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (LocalInspectionMode.current) {
        WorldRouteMapCanvas(
            flights = if (showAllRoutes) flights else listOfNotNull(focusedFlight),
            focusedFlight = if (showAllRoutes) null else focusedFlight,
            interactive = interactive,
            isDarkTheme = isDarkTheme,
            cameraResetKey = cameraResetKey,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val reducedBlur = LocalReducedBlur.current
    val reducedMotion = LocalReducedMotion.current
    val latestOnMapTap by rememberUpdatedState(onMapTap)
    val latestOnTileSourceChanged by rememberUpdatedState(onActiveTileSourceChanged)

    val topPadPx = with(density) { topPadding.roundToPx() }
    val bottomPadPx = with(density) { bottomPadding.roundToPx() }
    val sidePadPx = with(density) { 52.dp.roundToPx() }
    val endPadPx = with(density) { endPadding.roundToPx() }

    val mapView = remember {
        MapLibre.getInstance(context.applicationContext)
        // TextureView mode lets MapLibre compose cleanly with Haze live blur and sheet scale-down transforms.
        val opts = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
        MapView(context, opts).apply { onCreate(null) }
    }

    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var styleVersion by remember { mutableIntStateOf(0) }
    val renderedAircraft = remember { mutableMapOf<String, RenderedAircraftState>() }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onStart()
        mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    val visibleFlights = remember(flights, focusedFlight, showAllRoutes) {
        if (showAllRoutes) flights else listOfNotNull(focusedFlight ?: flights.firstOrNull())
    }

    // Acquire MapLibre reference & register a single tap listener
    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            map.uiSettings.apply {
                isCompassEnabled = false
                isLogoEnabled = false
                isAttributionEnabled = false
            }
            map.addOnMapClickListener {
                val tap = latestOnMapTap
                tap?.invoke()
                tap != null
            }
            mapRef = map
        }
    }

    // Load & reload CARTO/OpenFreeMap style cleanly whenever theme switches (Dark <-> Light)
    LaunchedEffect(mapRef, isDarkTheme) {
        val map = mapRef ?: return@LaunchedEffect
        styleReady = false
        val primaryStyle = if (isDarkTheme) STYLE_CARTO_DARK else STYLE_CARTO_LIGHT
        val fallbackStyle = if (isDarkTheme) STYLE_OPENFREEMAP_DARK else STYLE_OPENFREEMAP_LIGHT
        loadThemedStyle(map, context, primaryStyle, isDarkTheme) { loaded ->
            if (loaded) {
                styleReady = true
                styleVersion++
                latestOnTileSourceChanged(MapTileSource.CARTO)
            } else {
                loadThemedStyle(map, context, fallbackStyle, isDarkTheme) { fallbackLoaded ->
                    styleReady = fallbackLoaded
                    if (fallbackLoaded) {
                        styleVersion++
                        latestOnTileSourceChanged(MapTileSource.OPENFREEMAP)
                    }
                }
            }
        }
    }

    // Update gesture interactivity dynamically as user switches Flights <-> Map
    LaunchedEffect(mapRef, interactive) {
        val map = mapRef ?: return@LaunchedEffect
        map.uiSettings.apply {
            isScrollGesturesEnabled = interactive
            isZoomGesturesEnabled = interactive
            isRotateGesturesEnabled = interactive
            isTiltGesturesEnabled = interactive
            isDoubleTapGesturesEnabled = interactive
        }
    }

    // Push updated GeoJSON flight arcs, airport pills & aircraft positions to GPU layers with smooth A -> B glide
    LaunchedEffect(mapRef, styleReady, styleVersion, isDarkTheme, visibleFlights, focusedFlight, showAllRoutes, reducedBlur, reducedMotion) {
        val map = mapRef ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        val focusedArg = if (showAllRoutes) null else focusedFlight
        val targetArcs = visibleFlights.associate { it.id to FlightArcGeometry.buildRouteArc(it) }

        val fromStates = mutableMapOf<String, RenderedAircraftState>()
        var maxJumpDeg = 0.0
        for (flight in visibleFlights) {
            val targetArc = targetArcs[flight.id] ?: continue
            val routeKey = "${flight.origin.iata}-${flight.destination.iata}"
            val isAirborne = !flight.isPast && flight.progressPercent in 1..99
            val prev = renderedAircraft[flight.id]
            if (isAirborne && prev != null && prev.routeKey == routeKey) {
                val dLat = targetArc.aircraftPos.first - prev.pos.first
                var dLon = targetArc.aircraftPos.second - prev.pos.second
                while (dLon > 180.0) dLon -= 360.0
                while (dLon < -180.0) dLon += 360.0
                val jump = hypot(dLat, dLon)
                if (jump > 0.0005) {
                    fromStates[flight.id] = prev
                    if (jump > maxJumpDeg) maxJumpDeg = jump
                }
            }
        }

        if (fromStates.isEmpty() || reducedMotion) {
            updateFlightLayers(style, context, visibleFlights, focusedArg, targetArcs, isDarkTheme)
            syncRenderedAircraft(renderedAircraft, visibleFlights, targetArcs)
            return@LaunchedEffect
        }

        val durationMs = when {
            maxJumpDeg < 0.15 -> 750
            maxJumpDeg < 1.5 -> 1150
            else -> 1500
        }
        val minFrameIntervalNs = SkyPulseMotionSpec.mapFrameIntervalNs(reducedBlur)
        val anim = Animatable(0f)
        var lastFrameNs = 0L
        anim.animateTo(
            targetValue = 1f,
            // In-place A -> B aircraft travel keeps ease-in-out momentum across the route arc.
            animationSpec = tween(durationMillis = durationMs, easing = SkyPulseMotion.EaseInOutTravel)
        ) {
            val nowFrameNs = System.nanoTime()
            if (value < 0.999f && nowFrameNs - lastFrameNs < minFrameIntervalNs) return@animateTo
            lastFrameNs = nowFrameNs

            val t = value.toDouble()
            val frameArcs = visibleFlights.associate { flight ->
                val target = targetArcs.getValue(flight.id)
                val from = fromStates[flight.id]
                if (from == null) {
                    flight.id to target
                } else {
                    val interpPos = FlightArcGeometry.interpolatePositionDateLineSafe(from.pos, target.aircraftPos, t)
                    val interpBearing = FlightArcGeometry.interpolateBearingDeg(from.bearingDeg, target.aircraftBearingDeg, t)
                    val frameArc = FlightArcGeometry.buildRouteArcThroughPosition(
                        flight = flight,
                        posLat = interpPos.first,
                        posLon = interpPos.second,
                        bearingOverrideDeg = interpBearing
                    )
                    renderedAircraft[flight.id] = RenderedAircraftState(from.routeKey, interpPos, interpBearing)
                    flight.id to frameArc
                }
            }
            updateFlightLayers(style, context, visibleFlights, focusedArg, frameArcs, isDarkTheme)
        }

        updateFlightLayers(style, context, visibleFlights, focusedArg, targetArcs, isDarkTheme)
        syncRenderedAircraft(renderedAircraft, visibleFlights, targetArcs)
    }

    // Smooth camera fly-to whenever focused flight, tab mode (padding), or Recenter changes
    LaunchedEffect(mapRef, styleReady, focusedFlight?.id, showAllRoutes, visibleFlights.size, bottomPadPx, endPadPx, cameraResetKey, reducedMotion) {
        val map = mapRef ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val targetFlights = if (!showAllRoutes && focusedFlight != null) listOf(focusedFlight) else visibleFlights
        easeCameraToFlights(map, targetFlights, sidePadPx, topPadPx, endPadPx, bottomPadPx, interactive, reducedMotion)
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier.fillMaxSize()
    )
}

private fun loadThemedStyle(
    map: MapLibreMap,
    context: Context,
    styleUrl: String,
    isDarkTheme: Boolean,
    onDone: (Boolean) -> Unit
) {
    runCatching {
        map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
            installSkyPulseLayers(style, context, isDarkTheme)
            onDone(true)
        }
    }.onFailure {
        onDone(false)
    }
}

private fun installSkyPulseLayers(style: Style, context: Context, isDarkTheme: Boolean) {
    val remColor = if (isDarkTheme) "#3898FF" else "#0066D6"
    val remGlow = if (isDarkTheme) "#0A84FF" else "#0066D6"
    val flownColor = if (isDarkTheme) "#30D158" else "#15803D"
    val dotFill = if (isDarkTheme) "#FFFFFF" else "#FFFFFF"
    val dotStroke = if (isDarkTheme) "#0A84FF" else "#0066D6"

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

private data class RenderedAircraftState(
    val routeKey: String,
    val pos: Pair<Double, Double>,
    val bearingDeg: Double
)

private fun syncRenderedAircraft(
    cache: MutableMap<String, RenderedAircraftState>,
    flights: List<Flight>,
    arcsByFlightId: Map<String, CurvedRouteArc>
) {
    val activeIds = HashSet<String>(flights.size)
    for (flight in flights) {
        activeIds.add(flight.id)
        val arc = arcsByFlightId[flight.id] ?: continue
        val routeKey = "${flight.origin.iata}-${flight.destination.iata}"
        if (!flight.isPast && flight.progressPercent in 1..99) {
            cache[flight.id] = RenderedAircraftState(routeKey, arc.aircraftPos, arc.aircraftBearingDeg)
        } else {
            cache.remove(flight.id)
        }
    }
    cache.keys.retainAll(activeIds)
}

private fun updateFlightLayers(
    style: Style,
    context: Context,
    flights: List<Flight>,
    focusedFlight: Flight?,
    arcsByFlightId: Map<String, CurvedRouteArc>,
    isDarkTheme: Boolean
) {
    val remainingFeatures = mutableListOf<Feature>()
    val flownFeatures = mutableListOf<Feature>()
    val airportFeatures = mutableListOf<Feature>()
    val planeFeatures = mutableListOf<Feature>()
    val seenAirports = HashSet<String>()
    val themeTag = if (isDarkTheme) "dark" else "light"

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
                    style.addImage(pillId, createAirportPillBitmap(context, ap.iata, isDarkTheme))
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
private fun toDateLineSafeLine(pts: List<Pair<Double, Double>>): org.maplibre.geojson.Geometry? {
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

private fun easeCameraToFlights(
    map: MapLibreMap,
    flights: List<Flight>,
    sidePadPx: Int,
    topPadPx: Int,
    endPadPx: Int,
    bottomPadPx: Int,
    interactive: Boolean,
    reducedMotion: Boolean = false
) {
    val durationMs = SkyPulseMotionSpec.durationMs(560, reducedMotion)
    if (flights.isEmpty()) {
        val pos = CameraPosition.Builder()
            .target(LatLng(20.0, 45.0))
            .zoom(1.8)
            .tilt(if (interactive) 20.0 else 0.0)
            .build()
        val update = CameraUpdateFactory.newCameraPosition(pos)
        if (durationMs == 0) map.moveCamera(update) else map.easeCamera(update, durationMs)
        return
    }

    val builder = LatLngBounds.Builder()
    var count = 0
    for (f in flights) {
        builder.include(LatLng(f.origin.lat, f.origin.lon))
        builder.include(LatLng(f.destination.lat, f.destination.lon))
        val liveLat = f.liveLat
        val liveLon = f.liveLon
        if (liveLat != null && liveLon != null) {
            builder.include(LatLng(liveLat, liveLon))
            count += 3
        } else {
            val mid = AirportDirectory.interpolateGreatCircle(f.origin, f.destination, 0.5)
            builder.include(LatLng(mid.first, mid.second))
            count += 3
        }
    }
    if (count < 2) return
    runCatching {
        val bounds = builder.build()
        val update = CameraUpdateFactory.newLatLngBounds(
            bounds,
            sidePadPx,
            topPadPx,
            endPadPx,
            bottomPadPx
        )
        if (durationMs == 0) map.moveCamera(update) else map.easeCamera(update, durationMs)
    }
}

/** Crisp themed airplane icon facing North (0° bearing) for MapLibre SymbolLayer rotation. */
private fun createAirplaneBitmap(context: Context, isDarkTheme: Boolean): Bitmap {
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
private fun createAirportPillBitmap(context: Context, iata: String, isDarkTheme: Boolean): Bitmap {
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
            color = if (isDarkTheme) AndroidColor.argb(110, 255, 255, 255) else AndroidColor.argb(42, 0, 0, 0)
            style = Paint.Style.STROKE
            strokeWidth = 1f * d
        }
    )
    val baseline = padV - fm.ascent
    c.drawText(iata, padH, baseline, textPaint)
    return bmp
}
