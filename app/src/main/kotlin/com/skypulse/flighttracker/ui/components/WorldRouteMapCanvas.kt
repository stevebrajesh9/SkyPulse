package com.skypulse.flighttracker.ui.components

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
import com.skypulse.flighttracker.data.AirportDirectory
import com.skypulse.flighttracker.data.WorldLandDirectory
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.ui.theme.CyanRadar
import com.skypulse.flighttracker.ui.theme.EmeraldPulse
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min

private const val ARC_STEPS = 60

private data class MercatorCamera(
    val centerX: Float,
    val centerY: Float,
    val zoom: Float,
    val anchorY: Float
)

private fun MercatorCamera.project(mx: Float, my: Float, w: Float, h: Float): Offset {
    // Uniform scale for BOTH X and Y guarantees a true 1:1 conformal map (zero vertical stretching).
    val worldPx = w * zoom
    return Offset(
        x = w * 0.5f + (mx - centerX) * worldPx,
        y = h * anchorY + (my - centerY) * worldPx
    )
}

/** Shifts a Mercator X value by integer multiples of 1.0 to sit closest to [referenceX]. */
private fun unwrapMercatorNear(mx: Float, referenceX: Float): Float {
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

@Composable
private fun RoutesAndAircraftLayer(
    routesToRender: List<Flight>,
    focusedFlight: Flight?,
    animatedFocusedProgress: Float,
    mercatorCurves: Map<String, FloatArray>,
    camera: MercatorCamera,
    textMeasurer: TextMeasurer,
    isDarkTheme: Boolean,
    emeraldColor: Color,
    cyanColor: Color,
    pillTextColor: Color
) {
    // Dual staggered radar waves with smooth easing (no harsh linear jump)
    val pulseTransition = rememberInfiniteTransition(label = "radar_pulse")
    val wavePhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Draw secondary routes first, primary routes on top
        val sorted = routesToRender.sortedBy { focusedFlight == null || it.id == focusedFlight.id }
        for (flight in sorted) {
            val packed = mercatorCurves[flight.id] ?: continue
            val isPrimary = focusedFlight == null || flight.id == focusedFlight.id
            val progressPct = if (focusedFlight != null && flight.id == focusedFlight.id) {
                animatedFocusedProgress
            } else {
                flight.progressPercent.toFloat()
            }.coerceIn(0f, 100f)

            // Choose the world copy (-1, 0, +1) whose route midpoint is closest to the camera center
            val midIdx = (packed.size / 4) * 2
            val rawMidX = packed[midIdx]
            val shift = unwrapMercatorNear(rawMidX, camera.centerX) - rawMidX

            val pointCount = packed.size / 2
            val points = Array(pointCount) { idx ->
                camera.project(packed[idx * 2] + shift, packed[idx * 2 + 1], w, h)
            }

            val exactIdx = (progressPct / 100f) * (pointCount - 1)
            val baseIdx = exactIdx.toInt().coerceIn(0, pointCount - 1)
            val nextIdx = (baseIdx + 1).coerceAtMost(pointCount - 1)
            val segFrac = exactIdx - baseIdx
            val interpolatedPlanePt = Offset(
                x = points[baseIdx].x + (points[nextIdx].x - points[baseIdx].x) * segFrac,
                y = points[baseIdx].y + (points[nextIdx].y - points[baseIdx].y) * segFrac
            )

            // Remaining path (cyan glow)
            if (progressPct < 100f) {
                val remaining = Path().apply {
                    moveTo(interpolatedPlanePt.x, interpolatedPlanePt.y)
                    for (i in nextIdx until pointCount) {
                        lineTo(points[i].x, points[i].y)
                    }
                }
                drawPath(
                    path = remaining,
                    color = if (isPrimary) cyanColor.copy(alpha = 0.28f) else cyanColor.copy(alpha = 0.12f),
                    style = Stroke(width = if (isPrimary) 10f else 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = remaining,
                    color = if (isPrimary) cyanColor else cyanColor.copy(alpha = 0.45f),
                    style = Stroke(width = if (isPrimary) 3.2f else 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Completed path (emerald glow)
            if (progressPct > 0f) {
                val flown = Path().apply {
                    moveTo(points[0].x, points[0].y)
                    for (i in 1..baseIdx) {
                        lineTo(points[i].x, points[i].y)
                    }
                    lineTo(interpolatedPlanePt.x, interpolatedPlanePt.y)
                }
                drawPath(
                    path = flown,
                    color = if (isPrimary) emeraldColor.copy(alpha = 0.30f) else emeraldColor.copy(alpha = 0.14f),
                    style = Stroke(width = if (isPrimary) 12f else 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = flown,
                    color = if (isPrimary) emeraldColor else emeraldColor.copy(alpha = 0.55f),
                    style = Stroke(width = if (isPrimary) 4.0f else 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            val originPt = points.first()
            val destPt = points.last()

            // Origin & destination pins
            drawCircle(color = emeraldColor.copy(alpha = 0.28f), radius = if (isPrimary) 11f else 6f, center = originPt)
            drawCircle(color = emeraldColor, radius = if (isPrimary) 5f else 3f, center = originPt)
            drawCircle(color = cyanColor.copy(alpha = 0.28f), radius = if (isPrimary) 11f else 6f, center = destPt)
            drawCircle(color = cyanColor, radius = if (isPrimary) 5f else 3f, center = destPt)

            if (isPrimary) {
                val close = abs(originPt.x - destPt.x) < 56f && abs(originPt.y - destPt.y) < 34f
                drawAirportPill(textMeasurer, flight.origin.iata, originPt, above = false, accent = emeraldColor, textColor = pillTextColor, isDarkTheme = isDarkTheme)
                drawAirportPill(textMeasurer, flight.destination.iata, destPt, above = close, accent = cyanColor, textColor = pillTextColor, isDarkTheme = isDarkTheme)

                // In All Routes mode, only draw live pulsing aircraft for active (non-past) flights
                // so completed history arcs don't clutter destination airport pins.
                val showAircraft = focusedFlight != null || (!flight.isPast && progressPct in 1f..99f)
                if (showAircraft) {
                    val planePt = if (flight.liveLat != null && flight.liveLon != null) {
                        val liveMx = unwrapMercatorNear(WorldLandDirectory.lonToMercatorX(flight.liveLon!!), camera.centerX)
                        val liveMy = WorldLandDirectory.latToMercatorY(flight.liveLat!!)
                        camera.project(liveMx, liveMy, w, h)
                    } else {
                        interpolatedPlanePt
                    }

                    val prevPt = points[(baseIdx - 1).coerceAtLeast(0)]
                    val aheadPt = points[(baseIdx + 1).coerceAtMost(pointCount - 1)]
                    val angleDeg = Math.toDegrees(
                        atan2((aheadPt.y - prevPt.y).toDouble(), (aheadPt.x - prevPt.x).toDouble())
                    ).toFloat()

                    // Dual staggered radar waves
                    drawRadarWave(planePt, FastOutSlowInEasing.transform(wavePhase), emeraldColor)
                    drawRadarWave(planePt, FastOutSlowInEasing.transform((wavePhase + 0.5f) % 1f), emeraldColor)
                    drawAirplaneIcon(center = planePt, rotationDeg = angleDeg, isDarkTheme = isDarkTheme, accent = emeraldColor)
                }
            }
        }
    }
}

private fun DrawScope.drawRadarWave(center: Offset, t: Float, accent: Color) {
    val radius = 9f + t * 22f
    val alpha = (1f - t) * (1f - t) * 0.55f
    drawCircle(color = accent.copy(alpha = alpha * 0.5f), radius = radius, center = center)
    drawCircle(
        color = accent.copy(alpha = alpha),
        radius = radius,
        center = center,
        style = Stroke(width = 1.6f)
    )
}

private fun DrawScope.drawAirportPill(
    textMeasurer: TextMeasurer,
    iata: String,
    pin: Offset,
    above: Boolean,
    accent: Color,
    textColor: Color,
    isDarkTheme: Boolean
) {
    val result = textMeasurer.measure(
        text = iata,
        style = TextStyle(
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp
        )
    )
    val padH = 8f
    val padV = 3f
    val boxW = result.size.width + padH * 2
    val boxH = result.size.height + padV * 2
    val topLeft = Offset(
        x = (pin.x - boxW * 0.5f).coerceIn(8f, (size.width - boxW - 8f).coerceAtLeast(8f)),
        y = if (above) pin.y - boxH - 10f else pin.y + 10f
    )
    drawRoundRect(
        color = if (isDarkTheme) Color(0xCC06101A) else Color(0xF0FFFFFF),
        topLeft = topLeft,
        size = Size(boxW, boxH),
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(
        color = accent.copy(alpha = if (isDarkTheme) 0.55f else 0.45f),
        topLeft = topLeft,
        size = Size(boxW, boxH),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 1.2f)
    )
    drawText(
        textLayoutResult = result,
        topLeft = Offset(topLeft.x + padH, topLeft.y + padV)
    )
}

private fun DrawScope.drawAirplaneIcon(center: Offset, rotationDeg: Float, isDarkTheme: Boolean, accent: Color) {
    rotate(degrees = rotationDeg, pivot = center) {
        val s = 14f
        val plane = Path().apply {
            moveTo(center.x + s * 1.15f, center.y)               // Nose
            lineTo(center.x + s * 0.2f, center.y - s * 0.25f)
            lineTo(center.x - s * 0.35f, center.y - s * 1.05f)   // Top wingtip
            lineTo(center.x - s * 0.6f, center.y - s * 1.0f)
            lineTo(center.x - s * 0.25f, center.y - s * 0.2f)
            lineTo(center.x - s * 0.9f, center.y - s * 0.16f)
            lineTo(center.x - s * 1.15f, center.y - s * 0.48f)   // Top tail
            lineTo(center.x - s * 1.25f, center.y - s * 0.42f)
            lineTo(center.x - s * 1.05f, center.y)
            lineTo(center.x - s * 1.25f, center.y + s * 0.42f)   // Bottom tail
            lineTo(center.x - s * 1.15f, center.y + s * 0.48f)
            lineTo(center.x - s * 0.9f, center.y + s * 0.16f)
            lineTo(center.x - s * 0.25f, center.y + s * 0.2f)
            lineTo(center.x - s * 0.6f, center.y + s * 1.0f)
            lineTo(center.x - s * 0.35f, center.y + s * 1.05f)   // Bottom wingtip
            lineTo(center.x + s * 0.2f, center.y + s * 0.25f)
            close()
        }
        drawPath(
            plane,
            color = if (isDarkTheme) accent.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.92f),
            style = Stroke(width = 4f, join = StrokeJoin.Round)
        )
        drawPath(plane, color = if (isDarkTheme) Color.White else Color(0xFF0A0A0C))
    }
}
