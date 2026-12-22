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

@Composable
internal fun RoutesAndAircraftLayer(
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

internal fun DrawScope.drawRadarWave(center: Offset, t: Float, accent: Color) {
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

internal fun DrawScope.drawAirportPill(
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

internal fun DrawScope.drawAirplaneIcon(center: Offset, rotationDeg: Float, isDarkTheme: Boolean, accent: Color) {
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
