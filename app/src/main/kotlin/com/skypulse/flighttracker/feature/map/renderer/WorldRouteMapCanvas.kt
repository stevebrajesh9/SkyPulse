package com.skypulse.flighttracker.feature.map.renderer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.directory.world.WorldLandDirectory
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.ui.design.theme.CyanRadar
import com.skypulse.flighttracker.ui.design.theme.EmeraldPulse
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

internal const val ARC_STEPS = 60

internal data class MercatorCamera(
    val centerX: Float,
    val centerY: Float,
    val zoom: Float,
    val anchorY: Float
)

internal fun MercatorCamera.project(mx: Float, my: Float, w: Float, h: Float): Offset {
    // Uniform scale for BOTH X and Y guarantees a true 1:1 conformal map (zero vertical stretching).
    val worldPx = w * zoom
    return Offset(
        x = w * 0.5f + (mx - centerX) * worldPx,
        y = h * anchorY + (my - centerY) * worldPx
    )
}

/** Shifts a Mercator X value by integer multiples of 1.0 to sit closest to [referenceX]. */
internal fun unwrapMercatorNear(mx: Float, referenceX: Float): Float {
    var v = mx
    while (v - referenceX > 0.5f) v -= 1f
    while (v - referenceX < -0.5f) v += 1f
    return v
}

/**
 * Conformal Web Mercator dark-OLED World Flight Map.
 *
 * - Uses bundled Natural Earth 110m coastlines (`WorldLandDirectory`) with a strict 1:1 scale
 *   ratio so continents are crisp and never stretched on portrait phones.
 * - Unwraps great-circle routes across the International Date Line and tiles landmasses smoothly.
 * - Camera pan/zoom and aircraft progress animate with flowy spring physics (`SkyPulseMotion`).
 * - Static landmasses and animated aircraft pulse live on separate Canvas layers for 120 Hz efficiency.
 */
@Composable
fun WorldRouteMapCanvas(
    flights: List<Flight>,
    focusedFlight: Flight?,
    interactive: Boolean = false,
    isDarkTheme: Boolean = SkyPulseTheme.colors.isDark,
    cameraResetKey: Int = 0,
    modifier: Modifier = Modifier
) {
    val palette = SkyPulseTheme.colors
    val textMeasurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val routesToRender = remember(flights, focusedFlight, interactive) {
        if (focusedFlight != null && !interactive) listOf(focusedFlight) else flights
    }

    // Precompute unwrapped Mercator curves for each rendered flight
    val mercatorCurves = remember(routesToRender) {
        routesToRender.associate { f ->
            val geo = AirportDirectory.greatCirclePath(f.origin, f.destination, ARC_STEPS)
            val packed = FloatArray(geo.size * 2)
            for (i in geo.indices) {
                packed[i * 2] = WorldLandDirectory.lonToMercatorX(geo[i].second)
                packed[i * 2 + 1] = WorldLandDirectory.latToMercatorY(geo[i].first)
            }
            f.id to packed
        }
    }

    // Compute ideal camera target framing either the focused flight or all visible routes
    val targetCamera = remember(routesToRender, focusedFlight, interactive, canvasSize, mercatorCurves) {
        val w = canvasSize.width.toFloat().coerceAtLeast(1f)
        val h = canvasSize.height.toFloat().coerceAtLeast(1f)
        val anchorY = if (interactive) 0.50f else 0.42f

        val framingCurves = when {
            focusedFlight != null -> listOfNotNull(mercatorCurves[focusedFlight.id])
            mercatorCurves.isNotEmpty() -> mercatorCurves.values.toList()
            else -> emptyList()
        }

        if (framingCurves.isEmpty()) {
            MercatorCamera(
                centerX = WorldLandDirectory.lonToMercatorX(20.0),
                centerY = WorldLandDirectory.latToMercatorY(18.0),
                zoom = 1.15f,
                anchorY = anchorY
            )
        } else {
            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            for (curve in framingCurves) {
                var i = 0
                while (i < curve.size) {
                    val mx = curve[i]
                    val my = curve[i + 1]
                    if (mx < minX) minX = mx
                    if (mx > maxX) maxX = mx
                    if (my < minY) minY = my
                    if (my > maxY) maxY = my
                    i += 2
                }
            }
            val spanX = (maxX - minX).coerceAtLeast(0.08f)
            val spanY = (maxY - minY).coerceAtLeast(0.05f)
            val usableWFrac = if (interactive) 0.78f else 0.74f
            val usableHFrac = if (interactive) 0.54f else 0.48f
            val zoomX = usableWFrac / spanX
            val zoomY = (usableHFrac * (h / w)) / spanY
            val fitZoom = min(zoomX, zoomY).coerceIn(if (interactive) 1.05f else 1.25f, 5.2f)
            MercatorCamera(
                centerX = (minX + maxX) * 0.5f,
                centerY = ((minY + maxY) * 0.5f).coerceIn(-0.35f, 0.35f),
                zoom = fitZoom,
                anchorY = anchorY
            )
        }
    }

    val camX = remember { Animatable(targetCamera.centerX) }
    val camY = remember { Animatable(targetCamera.centerY) }
    val camZoom = remember { Animatable(targetCamera.zoom) }
    var hasSnappedInitially by remember { mutableStateOf(false) }

    // Smoothly glide camera whenever focus, viewport size, or reset trigger changes
    LaunchedEffect(focusedFlight?.id, routesToRender.size, cameraResetKey, canvasSize != IntSize.Zero) {
        if (canvasSize == IntSize.Zero) return@LaunchedEffect
        val targetX = unwrapMercatorNear(targetCamera.centerX, camX.value)
        if (!hasSnappedInitially) {
            hasSnappedInitially = true
            camX.snapTo(targetX)
            camY.snapTo(targetCamera.centerY)
            camZoom.snapTo(targetCamera.zoom)
        } else {
            launch { camX.animateTo(targetX, SkyPulseMotion.gentleSpring()) }
            launch { camY.animateTo(targetCamera.centerY, SkyPulseMotion.gentleSpring()) }
            launch { camZoom.animateTo(targetCamera.zoom, SkyPulseMotion.gentleSpring()) }
        }
    }

    val activeCamera = MercatorCamera(
        centerX = camX.value,
        centerY = camY.value,
        zoom = camZoom.value,
        anchorY = targetCamera.anchorY
    )

    // Smoothly animate focused flight progress so live/sim ticks glide cleanly instead of jumping
    val focusedProgressTarget = focusedFlight?.progressPercent?.toFloat() ?: 0f
    val animatedFocusedProgress by animateFloatAsState(
        targetValue = focusedProgressTarget,
        animationSpec = SkyPulseMotion.gentleSpring(),
        label = "flight_progress_glide"
    )

    val gestureMod = if (interactive) {
        modifier
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoomChange, _ ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val oldZoom = camZoom.value
                    val newZoom = (oldZoom * zoomChange).coerceIn(0.95f, 8.0f)
                    val oldWorldPx = w * oldZoom
                    val newWorldPx = w * newZoom

                    // Keep the geographic point under the user's fingers anchored during pinch-zoom
                    val anchorScreenX = w * 0.5f
                    val anchorScreenY = h * targetCamera.anchorY
                    val geoAtCentroidX = camX.value + (centroid.x - anchorScreenX) / oldWorldPx
                    val geoAtCentroidY = camY.value + (centroid.y - anchorScreenY) / oldWorldPx

                    var nextX = geoAtCentroidX - (centroid.x - anchorScreenX + pan.x) / newWorldPx
                    val nextY = (geoAtCentroidY - (centroid.y - anchorScreenY + pan.y) / newWorldPx)
                        .coerceIn(-0.42f, 0.42f)
                    // Keep camX normalized in [-0.5, 0.5] so panning wraps endlessly around the globe
                    while (nextX > 0.5f) nextX -= 1f
                    while (nextX < -0.5f) nextX += 1f

                    scope.launch {
                        camZoom.snapTo(newZoom)
                        camX.snapTo(nextX)
                        camY.snapTo(nextY)
                    }
                }
            }
            .pointerInput(targetCamera) {
                detectTapGestures(
                    onDoubleTap = {
                        val targetX = unwrapMercatorNear(targetCamera.centerX, camX.value)
                        scope.launch {
                            launch { camX.animateTo(targetX, SkyPulseMotion.gentleSpring()) }
                            launch { camY.animateTo(targetCamera.centerY, SkyPulseMotion.gentleSpring()) }
                            launch { camZoom.animateTo(targetCamera.zoom, SkyPulseMotion.gentleSpring()) }
                        }
                    }
                )
            }
    } else modifier

    Box(
        modifier = gestureMod
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
    ) {
        // Layer 1: Static deep ocean, graticules, Natural Earth 110m landmasses
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            drawRect(
                brush = Brush.radialGradient(
                    colors = if (isDarkTheme) {
                        listOf(Color(0xFF141417), Color(0xFF0A0A0C), Color(0xFF000000))
                    } else {
                        listOf(Color(0xFFEAF0F6), Color(0xFFE1E8F0), Color(0xFFD8E1EC))
                    },
                    center = Offset(w * 0.5f, h * activeCamera.anchorY),
                    radius = max(w, h) * 0.85f
                )
            )

            // Subtle lat/lon graticule lines
            val gridColor = if (isDarkTheme) {
                Color(0xFF242429).copy(alpha = 0.35f)
            } else {
                Color(0xFF94A3B8).copy(alpha = 0.25f)
            }
            for (lat in listOf(-60, -30, 0, 30, 60)) {
                val my = WorldLandDirectory.latToMercatorY(lat.toDouble())
                val y = activeCamera.project(0f, my, w, h).y
                if (y in -20f..(h + 20f)) {
                    drawLine(
                        color = if (lat == 0) gridColor.copy(alpha = 0.52f) else gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = if (lat == 0) 1.3f else 1f
                    )
                }
            }
            val northY = activeCamera.project(0f, WorldLandDirectory.latToMercatorY(82.0), w, h).y.coerceAtLeast(0f)
            val southY = activeCamera.project(0f, WorldLandDirectory.latToMercatorY(-62.0), w, h).y.coerceAtMost(h)
            for (lon in -540..540 step 30) {
                val mx = WorldLandDirectory.lonToMercatorX(lon.toDouble())
                val x = activeCamera.project(mx, 0f, w, h).x
                if (x in -20f..(w + 20f)) {
                    drawLine(gridColor, Offset(x, northY), Offset(x, southY), strokeWidth = 1f)
                }
            }

            // Natural Earth 110m landmasses
            val landFill = if (isDarkTheme) Color(0xFF1A1A1E) else Color(0xFFF8FAFC)
            val landStroke = if (isDarkTheme) Color(0xFF303036).copy(alpha = 0.78f) else Color(0xFFCBD5E1)
            val polygons = WorldLandDirectory.landPolygons
            val path = Path()
            for (shift in floatArrayOf(-1f, 0f, 1f)) {
                for (packed in polygons) {
                    var minPxX = Float.POSITIVE_INFINITY
                    var maxPxX = Float.NEGATIVE_INFINITY
                    var minPxY = Float.POSITIVE_INFINITY
                    var maxPxY = Float.NEGATIVE_INFINITY
                    var i = 0
                    while (i < packed.size) {
                        val pt = activeCamera.project(packed[i] + shift, packed[i + 1], w, h)
                        if (pt.x < minPxX) minPxX = pt.x
                        if (pt.x > maxPxX) maxPxX = pt.x
                        if (pt.y < minPxY) minPxY = pt.y
                        if (pt.y > maxPxY) maxPxY = pt.y
                        i += 2
                    }
                    if (maxPxX < -30f || minPxX > w + 30f || maxPxY < -30f || minPxY > h + 30f) continue

                    path.reset()
                    var j = 0
                    while (j < packed.size) {
                        val pt = activeCamera.project(packed[j] + shift, packed[j + 1], w, h)
                        if (j == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                        j += 2
                    }
                    path.close()
                    drawPath(path, color = landFill)
                    drawPath(path, color = landStroke, style = Stroke(width = 1.25f, join = StrokeJoin.Round))
                }
            }
        }

        // Layer 2: Flight routes, airport pill badges & dual-wave radar aircraft overlay
        RoutesAndAircraftLayer(
            routesToRender = routesToRender,
            focusedFlight = focusedFlight,
            animatedFocusedProgress = animatedFocusedProgress,
            mercatorCurves = mercatorCurves,
            camera = activeCamera,
            textMeasurer = textMeasurer,
            isDarkTheme = isDarkTheme,
            emeraldColor = palette.emerald,
            cyanColor = palette.cyan,
            pillTextColor = palette.textPrimary
        )
    }
}
