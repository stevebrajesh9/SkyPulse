package com.skypulse.flighttracker.ui.animation.launch

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.model.flight.ThemeMode
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotionSpec
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sin
import com.skypulse.flighttracker.core.model.flight.Flight

private const val TOTAL_DURATION_MS = SkyPulseMotionSpec.COLD_START_TOTAL_MS
private const val HANDOFF_END_FRACTION = 100f / TOTAL_DURATION_MS   // ~0.109 (0–100 ms)
private const val CLIMB_END_FRACTION = 650f / TOTAL_DURATION_MS     // ~0.706 (100–650 ms)
private const val INITIAL_SPLASH_ROTATION_DEG = -28f

private val ContrailCyan = Color(0xFF38BDF8)
private val ContrailEmerald = Color(0xFF22C55E)

/**
 * Pure 120 Hz Jetpack Compose `Canvas` cold-start takeoff sequence (~1,020 ms total):
 * - 0–120 ms: exact Light/Dark OS SplashScreen icon handoff (zero flash, exact scale & angle).
 * - 120–720 ms: smooth upward-right Bezier climb with subtle banking, tapered luminous
 *   Cyan -> Emerald (`#38BDF8` -> `#22C55E`) contrail via `PathMeasure`, expanding origin radar
 *   pulse ring, and spring-settled `SkyPulse` wordmark reveal.
 * - 720–1,020 ms: aircraft exits cleanly upper-right as contrail fades tail-to-tip and backdrop
 *   dissolves smoothly onto the live persistent MapLibre map & Flights screen.
 */
@Composable
fun ColdStartLaunchOverlay(
    isDark: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    previewProgress: Float? = null
) {
    val bgColor = if (isDark) Color(0xFF000000) else Color(0xFFF6F7F9)
    val planeColor = if (isDark) Color(0xFFFFFFFF) else Color(0xFF000000)
    val wordmarkColor = if (isDark) Color(0xFFFFFFFF) else Color(0xFF0A0A0C)

    val timeline = remember { Animatable(previewProgress ?: 0f) }
    val wordmarkSpring = remember { Animatable(if (previewProgress != null) 1f else 0f) }

    // Pre-allocated mutable path objects so 120 Hz Canvas drawing causes zero per-frame allocations
    val airplanePath = remember { buildSplashAirplanePath() }
    val flightPath = remember { Path() }
    val contrailSegPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }

    if (previewProgress == null) {
        LaunchedEffect(Unit) {
            launch {
                delay(120L)
                wordmarkSpring.animateTo(1f, SkyPulseMotion.spatialSpring())
            }
            timeline.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = TOTAL_DURATION_MS, easing = LinearEasing)
            )
            onFinished()
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val t = timeline.value
                val dissolve = ((t - CLIMB_END_FRACTION) / (1f - CLIMB_END_FRACTION)).coerceIn(0f, 1f)
                // Smooth cubic fade-out during 720–1,020 ms
                val easedDissolve = dissolve * dissolve * (3f - 2f * dissolve)
                alpha = 1f - easedDissolve
            }
            .background(bgColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = timeline.value.coerceIn(0f, 1f)
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f

            // Build upward-right cubic Bezier takeoff curve whose initial tangent at P0 matches -28 deg
            // tan(-28 deg) ≈ -0.5317 so P1 = (cx + dx, cy - dx * 0.5317) guarantees zero angular jump!
            val p1Dx = w * 0.20f
            val p1Dy = -p1Dx * 0.5317f
            val exitMargin = 104.dp.toPx()

            flightPath.reset()
            flightPath.moveTo(cx, cy)
            flightPath.cubicTo(
                cx + p1Dx, cy + p1Dy,
                cx + w * 0.36f, cy - h * 0.25f,
                w + exitMargin, cy - h * 0.50f
            )
            pathMeasure.setPath(flightPath, forceClosed = false)
            val totalLen = pathMeasure.length.coerceAtLeast(1f)

            // Flight progression begins at 120 ms and reaches exit edge cleanly near 940 ms
            val flightLinear = ((t - HANDOFF_END_FRACTION) / (0.93f - HANDOFF_END_FRACTION)).coerceIn(0f, 1f)
            // Aviation takeoff acceleration (gentle ease-in, gliding climb-out)
            val flightProgress = easeTakeoffCurve(flightLinear)
            val headDist = totalLen * flightProgress

            // Subtle expanding concentric radar pulse rings emitted at origin (120–680 ms)
            val pulse1 = ((t - HANDOFF_END_FRACTION) / 0.52f).coerceIn(0f, 1f)
            if (pulse1 > 0f && pulse1 < 1f) {
                val easedP1 = 1f - (1f - pulse1) * (1f - pulse1)
                val radius1 = 22.dp.toPx() + 108.dp.toPx() * easedP1
                val alpha1 = (1f - pulse1) * (1f - pulse1) * if (isDark) 0.42f else 0.34f
                drawCircle(
                    color = lerp(ContrailCyan, ContrailEmerald, easedP1).copy(alpha = alpha1),
                    radius = radius1,
                    center = Offset(cx, cy),
                    style = Stroke(width = (2.2f - 1.0f * easedP1).dp.toPx())
                )
            }
            val pulse2 = ((t - (HANDOFF_END_FRACTION + 0.09f)) / 0.50f).coerceIn(0f, 1f)
            if (pulse2 > 0f && pulse2 < 1f) {
                val easedP2 = 1f - (1f - pulse2) * (1f - pulse2)
                val radius2 = 18.dp.toPx() + 86.dp.toPx() * easedP2
                val alpha2 = (1f - pulse2) * (1f - pulse2) * if (isDark) 0.28f else 0.22f
                drawCircle(
                    color = ContrailCyan.copy(alpha = alpha2),
                    radius = radius2,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }

            // Tapered luminous Cyan -> Emerald contrail arc via PathMeasure (fades tail-to-tip in Phase 3)
            if (headDist > 2f) {
                val tailRetractLinear = ((t - 0.56f) / (0.98f - 0.56f)).coerceIn(0f, 1f)
                val tailRetract = tailRetractLinear * tailRetractLinear * (3f - 2f * tailRetractLinear)
                // Keep contrail trailing gracefully behind the aircraft, then sweeping cleanly tail-to-tip
                val naturalTail = (headDist - totalLen * 0.56f).coerceAtLeast(0f)
                val tailDist = (naturalTail + (headDist - naturalTail) * tailRetract).coerceIn(0f, headDist)

                val visibleLen = headDist - tailDist
                if (visibleLen > 2f) {
                    val segments = 18
                    val segLen = visibleLen / segments
                    val baseWidth = 4.4.dp.toPx()
                    val tailFade = (1f - ((t - 0.78f) / 0.22f).coerceIn(0f, 1f))

                    for (i in 0 until segments) {
                        val s0 = tailDist + i * segLen
                        val s1 = (s0 + segLen + 1.5f).coerceAtMost(headDist)
                        val frac = (i + 0.5f) / segments // 0 at tail -> 1 at tip

                        contrailSegPath.reset()
                        if (pathMeasure.getSegment(s0, s1, contrailSegPath, true)) {
                            val segColor = lerp(ContrailCyan, ContrailEmerald, frac)
                            val taper = 0.20f + 0.80f * frac
                            val segAlpha = (frac * frac * 0.92f * tailFade).coerceIn(0f, 1f)

                            // Soft luminous outer halo
                            drawPath(
                                path = contrailSegPath,
                                color = segColor.copy(alpha = segAlpha * if (isDark) 0.30f else 0.22f),
                                style = Stroke(
                                    width = baseWidth * taper * 2.55f,
                                    cap = StrokeCap.Round
                                )
                            )
                            // Crisp core contrail arc
                            drawPath(
                                path = contrailSegPath,
                                color = segColor.copy(alpha = segAlpha),
                                style = Stroke(
                                    width = baseWidth * taper,
                                    cap = StrokeCap.Round
                                )
                            )
                        }
                    }
                }
            }

            // Compute aircraft pose: exact SplashScreen center/scale/angle in 0–120 ms,
            // then smooth Bezier heading + subtle banking during climb & exit.
            val planePos = if (flightProgress <= 0f) {
                Offset(cx, cy)
            } else {
                pathMeasure.getPosition(headDist)
            }
            val tangentAngleDeg = if (flightProgress <= 0.002f) {
                INITIAL_SPLASH_ROTATION_DEG
            } else {
                val tan = pathMeasure.getTangent(headDist)
                (atan2(tan.y.toDouble(), tan.x.toDouble()) * (180.0 / PI)).toFloat()
            }

            // Exact 160dp viewport handoff scale matching OS SplashScreen (108 viewport units)
            val splashSizePx = 160.dp.toPx()
            val baseScale = splashSizePx / 108f
            val climbScaleBoost = 1f + 0.08f * sin(flightProgress * PI).toFloat()
            // Subtle aerodynamic wing-bank foreshortening on Y axis mid-turn
            val bankScaleY = 1f - 0.07f * sin(flightProgress * PI).toFloat()
            val planeAlpha = (1f - ((t - 0.86f) / 0.14f).coerceIn(0f, 1f))

            if (planeAlpha > 0.01f) {
                withTransform({
                    translate(left = planePos.x, top = planePos.y)
                    rotate(degrees = tangentAngleDeg, pivot = Offset.Zero)
                    scale(
                        scaleX = baseScale * climbScaleBoost,
                        scaleY = baseScale * climbScaleBoost * bankScaleY,
                        pivot = Offset.Zero
                    )
                    // Center the 108x108 splash vector around (54, 54) with exact splash offset
                    translate(left = -54f + 1.4f, top = -54f + 0.4f)
                }) {
                    drawPath(
                        path = airplanePath,
                        color = planeColor.copy(alpha = planeAlpha)
                    )
                }
            }
        }

        // Crisp SkyPulse wordmark with gentle spring settle below origin (deferred draw/layout reads)
        Text(
            text = "SkyPulse",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.6).sp,
            color = wordmarkColor,
            modifier = Modifier
                .offset {
                    val springVal = wordmarkSpring.value
                    val baseOffsetPx = 76.dp.roundToPx()
                    val slidePx = ((1f - springVal) * 14.dp.toPx()).roundToInt()
                    IntOffset(0, baseOffsetPx + slidePx)
                }
                .graphicsLayer {
                    val springVal = wordmarkSpring.value
                    val t = timeline.value
                    val fadeOut = 1f - ((t - 0.70f) / 0.24f).coerceIn(0f, 1f)
                    alpha = (springVal.coerceIn(0f, 1f) * fadeOut).coerceIn(0f, 1f)
                    val s = 0.94f + 0.06f * springVal
                    scaleX = s
                    scaleY = s
                }
        )
    }
}

/** Smooth aviation acceleration curve: gentle runway roll -> confident climb -> brisk glide-off. */
private fun easeTakeoffCurve(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    // Cubic ease-in-out slightly weighted toward confident climb acceleration
    return if (c < 0.5f) {
        2.6f * c * c * c + 0.35f * c * c
    } else {
        val inv = 1f - c
        1f - 2.0f * inv * inv * inv
    }.coerceIn(0f, 1f)
}

/**
 * Exact takeoff airplane silhouette path matching `res/drawable/ic_splash_logo.xml`
 * (108x108 viewport, nose pointing +X before rotation).
 */
private fun buildSplashAirplanePath(): Path = Path().apply {
    moveTo(81.5f, 53.8f)
    cubicTo(81.5f, 55.6f, 78.0f, 57.2f, 72.5f, 57.4f)
    lineTo(57.5f, 57.7f)
    cubicTo(53.5f, 59.5f, 45.5f, 65.8f, 41.6f, 67.2f)
    cubicTo(39.6f, 67.9f, 38.5f, 67.0f, 39.8f, 65.5f)
    lineTo(48.0f, 57.6f)
    cubicTo(40.5f, 57.3f, 33.5f, 56.4f, 29.5f, 55.0f)
    cubicTo(28.2f, 54.5f, 28.2f, 53.5f, 29.4f, 52.8f)
    lineTo(25.8f, 41.4f)
    cubicTo(25.4f, 40.2f, 26.6f, 39.6f, 28.2f, 40.2f)
    lineTo(39.6f, 50.4f)
    lineTo(49.8f, 50.2f)
    lineTo(45.6f, 45.4f)
    cubicTo(44.9f, 44.6f, 45.6f, 43.8f, 47.0f, 44.2f)
    lineTo(57.8f, 49.8f)
    lineTo(71.0f, 49.8f)
    cubicTo(76.8f, 49.9f, 81.5f, 51.6f, 81.5f, 53.8f)
    close()
}

@Preview(name = "Cold Start Takeoff (Dark)", widthDp = 412, heightDp = 915)
@Composable
private fun ColdStartLaunchOverlayDarkPreview() {
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        ColdStartLaunchOverlay(isDark = true, onFinished = {}, previewProgress = 0.48f)
    }
}

@Preview(name = "Cold Start Takeoff (Light)", widthDp = 412, heightDp = 915)
@Composable
private fun ColdStartLaunchOverlayLightPreview() {
    SkyPulseTheme(themeMode = ThemeMode.LIGHT) {
        ColdStartLaunchOverlay(isDark = false, onFinished = {}, previewProgress = 0.48f)
    }
}
