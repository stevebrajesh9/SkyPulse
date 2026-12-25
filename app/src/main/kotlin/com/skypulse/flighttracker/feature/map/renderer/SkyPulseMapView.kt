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
import com.skypulse.flighttracker.core.config.PerformancePolicy
import com.skypulse.flighttracker.ui.animation.specs.LocalBatterySaver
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
import com.skypulse.flighttracker.feature.map.hud.MapScreen

internal const val STYLE_CARTO_DARK = "https://basemaps.cartocdn.com/gl/dark-matter-gl-style/style.json"
internal const val STYLE_OPENFREEMAP_DARK = "https://tiles.openfreemap.org/styles/dark"
internal const val STYLE_CARTO_LIGHT = "https://basemaps.cartocdn.com/gl/positron-gl-style/style.json"
internal const val STYLE_OPENFREEMAP_LIGHT = "https://tiles.openfreemap.org/styles/positron"

/** Active basemap vector tile source reported to [com.skypulse.flighttracker.feature.map.hud.MapScreen]. */
enum class MapTileSource(val attributionChipText: String) {
    CARTO("© OSM · CARTO"),
    OPENFREEMAP("© OSM · OpenFreeMap")
}

internal const val SRC_REMAINING = "skypulse-src-remaining"
internal const val SRC_FLOWN = "skypulse-src-flown"
internal const val SRC_AIRPORTS = "skypulse-src-airports"
internal const val SRC_PLANES = "skypulse-src-planes"

internal const val LAYER_REMAINING_GLOW = "skypulse-layer-rem-glow"
internal const val LAYER_REMAINING_CORE = "skypulse-layer-rem-core"
internal const val LAYER_FLOWN_GLOW = "skypulse-layer-flown-glow"
internal const val LAYER_FLOWN_CORE = "skypulse-layer-flown-core"
internal const val LAYER_AIRPORT_HALO = "skypulse-layer-airport-halo"
internal const val LAYER_AIRPORT_DOT = "skypulse-layer-airport-dot"
internal const val LAYER_AIRPORT_PILL = "skypulse-layer-airport-pill"
internal const val LAYER_PLANE = "skypulse-layer-plane"
internal const val IMG_PLANE = "skypulse-img-plane"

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
    isMapTabActive: Boolean = true,
    pullToMapOffsetDp: Float = 0f,
    isDarkTheme: Boolean = SkyPulseTheme.colors.isDark,
    isRedDot: Boolean = SkyPulseTheme.colors.isRedDot,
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
    val batterySaver = LocalBatterySaver.current
    val mapLive = PerformancePolicy.isMapLive(isMapTabActive, pullToMapOffsetDp)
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
    val updateGate = remember { MapUpdateGate() }

    // Render-on-demand stays on; this only caps the ceiling (120 normal / 60 reduced blur / 30 battery saver).
    LaunchedEffect(mapView, batterySaver, reducedBlur) {
        mapView.setMaximumFps(PerformancePolicy.mapMaxFps(batterySaver, reducedBlur))
    }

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

    // Load & reload CARTO/OpenFreeMap style cleanly whenever theme switches (Dark <-> Light <-> REDdOt)
    LaunchedEffect(mapRef, isDarkTheme, isRedDot) {
        val map = mapRef ?: return@LaunchedEffect
        styleReady = false
        val primaryStyle = if (isDarkTheme) STYLE_CARTO_DARK else STYLE_CARTO_LIGHT
        val fallbackStyle = if (isDarkTheme) STYLE_OPENFREEMAP_DARK else STYLE_OPENFREEMAP_LIGHT
        loadThemedStyle(map, context, primaryStyle, isDarkTheme, isRedDot) { loaded ->
            if (loaded) {
                styleReady = true
                styleVersion++
                latestOnTileSourceChanged(MapTileSource.CARTO)
            } else {
                loadThemedStyle(map, context, fallbackStyle, isDarkTheme, isRedDot) { fallbackLoaded ->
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

    // Push GeoJSON flight arcs, airport pills & aircraft positions to GPU layers.
    // Map live (Map tab or Pull-to-Map drag): smooth A -> B glide. Otherwise: zero glide and zero position
    // redraws; only structural changes (routes, selection, theme) are pushed. Identical frames are skipped.
    LaunchedEffect(mapRef, styleReady, styleVersion, isDarkTheme, isRedDot, visibleFlights, focusedFlight, showAllRoutes, reducedBlur, reducedMotion, mapLive, batterySaver) {
        val map = mapRef ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        val focusedArg = if (showAllRoutes) null else focusedFlight
        val targetArcs = visibleFlights.associate { it.id to FlightArcGeometry.buildRouteArc(it) }
        val structure = mapStructureSignature(visibleFlights, focusedArg?.id, showAllRoutes, isDarkTheme, styleVersion, isRedDot)
        val position = mapPositionSignature(visibleFlights, targetArcs)

        if (!mapLive) {
            if (updateGate.structure != structure) {
                updateFlightLayers(style, context, visibleFlights, focusedArg, targetArcs, isDarkTheme, isRedDot)
                syncRenderedAircraft(renderedAircraft, visibleFlights, targetArcs)
                updateGate.record(structure, position)
            } else if (updateGate.position != position) {
                updateGate.skippedWhileHidden = true
            }
            return@LaunchedEffect
        }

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

        // Waking after a hidden stretch: snap to the live position on frame 0 instead of a long catch-up glide.
        if (updateGate.skippedWhileHidden) fromStates.clear()

        val shouldGlide = PerformancePolicy.shouldRunMapGlide(
            isMapTabActive = isMapTabActive,
            pullToMapOffsetDp = pullToMapOffsetDp,
            hasMovingAirborneFlights = fromStates.isNotEmpty(),
            reducedMotion = reducedMotion
        )
        if (!shouldGlide) {
            if (!updateGate.isUnchanged(structure, position)) {
                updateFlightLayers(style, context, visibleFlights, focusedArg, targetArcs, isDarkTheme, isRedDot)
                syncRenderedAircraft(renderedAircraft, visibleFlights, targetArcs)
                updateGate.record(structure, position)
            }
            return@LaunchedEffect
        }

        val durationMs = when {
            maxJumpDeg < 0.15 -> 750
            maxJumpDeg < 1.5 -> 1150
            else -> 1500
        }
        val minFrameIntervalNs = PerformancePolicy.mapFrameIntervalNs(batterySaver, reducedBlur)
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
            updateFlightLayers(style, context, visibleFlights, focusedArg, frameArcs, isDarkTheme, isRedDot)
        }

        updateFlightLayers(style, context, visibleFlights, focusedArg, targetArcs, isDarkTheme, isRedDot)
        syncRenderedAircraft(renderedAircraft, visibleFlights, targetArcs)
        updateGate.record(structure, position)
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

internal data class RenderedAircraftState(
    val routeKey: String,
    val pos: Pair<Double, Double>,
    val bearingDeg: Double
)

internal fun syncRenderedAircraft(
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

internal fun easeCameraToFlights(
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
