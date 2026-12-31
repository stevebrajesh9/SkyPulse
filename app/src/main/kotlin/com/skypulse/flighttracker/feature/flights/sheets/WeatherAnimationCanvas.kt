package com.skypulse.flighttracker.feature.flights.sheets

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.skypulse.flighttracker.ui.animation.specs.LocalBatterySaver
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Isolated pure-Compose Canvas weather background layer for [WeatherDetailSheet].
 *
 * Self-contained recomposition boundary (0 KB external libraries) so parent sheet UI never recomposes.
 * Automatically freezes to a calm static atmospheric graphic when `LocalReducedMotion` or
 * `LocalBatterySaver` is enabled.
 */
@Composable
fun WeatherAnimationCanvas(
    phenomenon: WeatherPhenomenon,
    isDark: Boolean,
    windSpeedKnots: Int = 10,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val batterySaver = LocalBatterySaver.current
    val animate = WeatherPhenomenonClassifier.shouldAnimate(reducedMotion, batterySaver)

    val phaseState: State<Float> = if (animate) {
        val transition = rememberInfiniteTransition(label = "weather_canvas_loop")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (phenomenon) {
                        WeatherPhenomenon.RAIN -> 1_400
                        WeatherPhenomenon.THUNDERSTORM -> 3_400
                        WeatherPhenomenon.HIGH_WIND -> 2_200
                        WeatherPhenomenon.SNOW -> 4_800
                        WeatherPhenomenon.CLEAR_DAY -> 9_000
                        WeatherPhenomenon.CLEAR_NIGHT -> 5_500
                        WeatherPhenomenon.CLOUDY -> 11_000
                        WeatherPhenomenon.FOG_HAZE -> 8_000
                    },
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "weather_phase"
        )
    } else {
        remember { mutableFloatStateOf(0.35f) }
    }
    val windPath = remember { Path() }

    Canvas(modifier = modifier) {
        val phase = phaseState.value
        when (phenomenon) {
            WeatherPhenomenon.CLEAR_DAY -> drawClearDay(phase, isDark)
            WeatherPhenomenon.CLEAR_NIGHT -> drawClearNight(phase, isDark)
            WeatherPhenomenon.CLOUDY -> drawCloudy(phase, isDark)
            WeatherPhenomenon.RAIN -> drawRain(phase, isDark)
            WeatherPhenomenon.THUNDERSTORM -> drawThunderstorm(phase, isDark)
            WeatherPhenomenon.SNOW -> drawSnow(phase, isDark)
            WeatherPhenomenon.FOG_HAZE -> drawFogHaze(phase, isDark)
            WeatherPhenomenon.HIGH_WIND -> drawHighWind(phase, isDark, windSpeedKnots, windPath)
        }
    }
}

private val NIGHT_STARS: List<Triple<Float, Float, Float>> = listOf(
    Triple(0.14f, 0.22f, 0.0f),
    Triple(0.32f, 0.16f, 0.3f),
    Triple(0.48f, 0.34f, 0.6f),
    Triple(0.62f, 0.20f, 0.15f),
    Triple(0.74f, 0.46f, 0.48f),
    Triple(0.24f, 0.62f, 0.72f),
    Triple(0.56f, 0.68f, 0.25f),
    Triple(0.88f, 0.58f, 0.85f),
    Triple(0.40f, 0.78f, 0.40f),
    Triple(0.70f, 0.14f, 0.55f)
)

private fun DrawScope.drawClearDay(phase: Float, isDark: Boolean) {
    val sunCenter = Offset(size.width * 0.84f, size.height * 0.24f)
    val breathe = 1f + 0.08f * sin(phase * 2f * PI.toFloat())
    val sunTint = if (isDark) Color(0xFFF5B700) else Color(0xFFE09F1F)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                sunTint.copy(alpha = if (isDark) 0.30f else 0.24f),
                sunTint.copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = sunCenter,
            radius = size.minDimension * 0.92f * breathe
        ),
        radius = size.minDimension * 0.92f * breathe,
        center = sunCenter
    )
    drawCircle(
        color = sunTint.copy(alpha = if (isDark) 0.45f else 0.36f),
        radius = 18.dp.toPx() * breathe,
        center = sunCenter
    )
    val rayCount = 10
    val baseAngle = phase * 2f * PI.toFloat()
    val innerR = 24.dp.toPx()
    val outerR = 38.dp.toPx() * breathe
    for (i in 0 until rayCount) {
        val a = baseAngle + (i * 2f * PI.toFloat() / rayCount)
        drawLine(
            color = sunTint.copy(alpha = if (isDark) 0.28f else 0.24f),
            start = Offset(sunCenter.x + cos(a) * innerR, sunCenter.y + sin(a) * innerR),
            end = Offset(sunCenter.x + cos(a) * outerR, sunCenter.y + sin(a) * outerR),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawClearNight(phase: Float, isDark: Boolean) {
    val starColor = if (isDark) Color(0xFFD6E4FF) else Color(0xFF3A5282)
    val moonCenter = Offset(size.width * 0.84f, size.height * 0.28f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(
                Color(0xFF7B9BFF).copy(alpha = if (isDark) 0.22f else 0.14f),
                Color.Transparent
            ),
            center = moonCenter,
            radius = size.minDimension * 0.65f
        ),
        radius = size.minDimension * 0.65f,
        center = moonCenter
    )
    NIGHT_STARS.forEachIndexed { idx, (fx, fy, offset) ->
        val twinkle = 0.25f + 0.75f * (0.5f + 0.5f * sin((phase + offset) * 2f * PI.toFloat()))
        val r = (1.3f + (idx % 3) * 0.55f).dp.toPx()
        drawCircle(
            color = starColor.copy(alpha = twinkle * (if (isDark) 0.70f else 0.35f)),
            radius = r,
            center = Offset(size.width * fx, size.height * fy)
        )
    }
}

private fun DrawScope.drawCloudy(phase: Float, isDark: Boolean) {
    val cloudColor = if (isDark) Color(0xFFB4C2D8) else Color(0xFF6B7D96)
    val baseAlpha = if (isDark) 0.14f else 0.12f
    drawDriftingCloud(
        xFrac = ((0.18f + phase) % 1.35f) - 0.18f,
        yFrac = 0.28f,
        scale = 1.0f,
        color = cloudColor.copy(alpha = baseAlpha)
    )
    drawDriftingCloud(
        xFrac = ((0.68f + phase * 0.7f) % 1.35f) - 0.18f,
        yFrac = 0.58f,
        scale = 1.25f,
        color = cloudColor.copy(alpha = baseAlpha * 0.85f)
    )
    drawDriftingCloud(
        xFrac = ((0.96f + phase * 1.15f) % 1.35f) - 0.18f,
        yFrac = 0.20f,
        scale = 0.78f,
        color = cloudColor.copy(alpha = baseAlpha * 0.70f)
    )
}

private fun DrawScope.drawDriftingCloud(xFrac: Float, yFrac: Float, scale: Float, color: Color) {
    val cx = size.width * xFrac
    val cy = size.height * yFrac
    val w = 78.dp.toPx() * scale
    val h = 24.dp.toPx() * scale
    drawRoundRect(
        color = color,
        topLeft = Offset(cx - w * 0.5f, cy),
        size = Size(w, h),
        cornerRadius = CornerRadius(h * 0.5f, h * 0.5f)
    )
    drawCircle(color = color, radius = 17.dp.toPx() * scale, center = Offset(cx - w * 0.18f, cy + 2f))
    drawCircle(color = color, radius = 21.dp.toPx() * scale, center = Offset(cx + w * 0.08f, cy - 3f))
}

private fun DrawScope.drawRain(phase: Float, isDark: Boolean) {
    val dropColor = if (isDark) Color(0xFF66B2FF) else Color(0xFF0070E0)
    val count = 18
    val streakLen = 18.dp.toPx()
    val slantX = -5.dp.toPx()
    for (i in 0 until count) {
        val xBase = ((i * 0.067f + 0.03f) % 1.0f) * size.width
        val yFrac = ((phase * 1.6f + (i * 0.23f)) % 1.2f) - 0.1f
        val y = yFrac * size.height
        val alpha = (if (isDark) 0.34f else 0.28f) * (0.6f + 0.4f * (i % 3) / 2f)
        drawLine(
            color = dropColor.copy(alpha = alpha),
            start = Offset(xBase, y),
            end = Offset(xBase + slantX, y + streakLen),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawThunderstorm(phase: Float, isDark: Boolean) {
    drawCloudy(phase * 0.5f, isDark)
    drawRain((phase * 2.4f) % 1f, isDark)
    // Soft ambient lightning glow pulse twice per cycle (subtle, never harsh strobe)
    val flash1 = if (phase in 0.16f..0.24f) sin(((phase - 0.16f) / 0.08f) * PI.toFloat()) else 0f
    val flash2 = if (phase in 0.62f..0.68f) sin(((phase - 0.62f) / 0.06f) * PI.toFloat()) * 0.7f else 0f
    val flashAlpha = (flash1 + flash2).coerceIn(0f, 1f) * (if (isDark) 0.26f else 0.18f)
    if (flashAlpha > 0.01f) {
        drawRect(
            brush = Brush.radialGradient(
                listOf(Color(0xFFE0D4FF).copy(alpha = flashAlpha), Color.Transparent),
                center = Offset(size.width * 0.72f, size.height * 0.25f),
                radius = size.maxDimension * 0.75f
            )
        )
    }
}

private fun DrawScope.drawSnow(phase: Float, isDark: Boolean) {
    val flakeColor = if (isDark) Color(0xFFEAF2FF) else Color(0xFF4F78A8)
    val count = 18
    for (i in 0 until count) {
        val seedX = ((i * 0.137f + 0.05f) % 0.94f)
        val yFrac = ((phase + i * 0.19f) % 1.15f) - 0.08f
        val sway = sin((phase * 2f * PI.toFloat()) + i) * 8.dp.toPx()
        val x = seedX * size.width + sway
        val y = yFrac * size.height
        val radius = (1.8f + (i % 3) * 0.85f).dp.toPx()
        drawCircle(
            color = flakeColor.copy(alpha = if (isDark) 0.45f else 0.30f),
            radius = radius,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawFogHaze(phase: Float, isDark: Boolean) {
    val fogColor = if (isDark) Color(0xFFBAC4D4) else Color(0xFF7A8799)
    val bandAlpha = if (isDark) 0.14f else 0.12f
    for (i in 0 until 4) {
        val shift = sin((phase * 2f * PI.toFloat()) + i * 1.4f) * 18.dp.toPx()
        val y = size.height * (0.20f + i * 0.20f)
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, fogColor.copy(alpha = bandAlpha), Color.Transparent)
            ),
            topLeft = Offset(-20.dp.toPx() + shift, y),
            size = Size(size.width + 40.dp.toPx(), 16.dp.toPx()),
            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
        )
    }
}

private fun DrawScope.drawHighWind(phase: Float, isDark: Boolean, windSpeedKnots: Int, path: Path) {
    val ribbonColor = if (isDark) Color(0xFF66B2FF) else Color(0xFF0070E0)
    val intensity = (windSpeedKnots / 35f).coerceIn(0.6f, 1.3f)
    val strokeW = (1.6f * intensity).dp.toPx()
    for (i in 0 until 4) {
        val y = size.height * (0.22f + i * 0.18f)
        val startX = (((phase + i * 0.27f) % 1.3f) - 0.3f) * size.width
        val len = (72.dp.toPx() + (i % 2) * 28.dp.toPx()) * intensity
        path.reset()
        path.moveTo(startX, y)
        path.quadraticTo(
            startX + len * 0.45f,
            y - 7.dp.toPx(),
            startX + len,
            y + 2.dp.toPx()
        )
        drawPath(
            path = path,
            color = ribbonColor.copy(alpha = if (isDark) 0.28f else 0.22f),
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )
    }
}
