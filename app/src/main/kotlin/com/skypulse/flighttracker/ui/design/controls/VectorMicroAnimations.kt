package com.skypulse.flighttracker.ui.design.controls

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotionSpec
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme

/**
 * Pure-Compose lightweight path-trim checkmark micro-animation (0 KB external libs, 120 Hz).
 * Snaps immediately to the completed checkmark when [LocalReducedMotion] is true.
 */
@Composable
fun AnimatedCheckmarkVector(
    visible: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    color: Color = SkyPulseTheme.colors.emerald,
    strokeWidth: Dp = 2.4.dp
) {
    val reducedMotion = LocalReducedMotion.current
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 0)
        } else {
            tween(durationMillis = 280, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
        },
        label = "checkmark_trim"
    )
    if (progress <= 0.01f) return

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val fullPath = Path().apply {
            moveTo(w * 0.18f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.76f)
            lineTo(w * 0.84f, h * 0.26f)
        }
        val measure = PathMeasure()
        measure.setPath(fullPath, false)
        val trimmed = Path()
        measure.getSegment(0f, measure.length * progress, trimmed, true)
        drawPath(
            path = trimmed,
            color = color,
            style = Stroke(
                width = strokeWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

/**
 * Pure-Compose gentle climbing flight-arc vector micro-animation for empty states.
 * Renders statically when [LocalReducedMotion] is true.
 */
@Composable
fun EmptySkyPulsePlaneVector(
    modifier: Modifier = Modifier,
    width: Dp = 140.dp,
    height: Dp = 44.dp,
    arcColor: Color = SkyPulseTheme.colors.cardBorder,
    planeColor: Color = SkyPulseTheme.colors.emerald
) {
    val reducedMotion = LocalReducedMotion.current
    val t = if (reducedMotion) {
        0.58f
    } else {
        val infinite = rememberInfiniteTransition(label = "empty_plane_arc")
        val anim by infinite.animateFloat(
            initialValue = 0.08f,
            targetValue = 0.92f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "empty_plane_t"
        )
        anim
    }

    Canvas(modifier = modifier.size(width, height)) {
        val w = size.width
        val h = size.height
        val start = Offset(w * 0.06f, h * 0.82f)
        val ctrl = Offset(w * 0.48f, h * 0.04f)
        val end = Offset(w * 0.94f, h * 0.76f)

        val arcPath = Path().apply {
            moveTo(start.x, start.y)
            quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
        }
        drawPath(
            path = arcPath,
            color = arcColor,
            style = Stroke(
                width = 1.6.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )
        )

        val inv = 1f - t
        val px = inv * inv * start.x + 2f * inv * t * ctrl.x + t * t * end.x
        val py = inv * inv * start.y + 2f * inv * t * ctrl.y + t * t * end.y
        drawCircle(
            color = planeColor.copy(alpha = 0.22f),
            radius = 9.dp.toPx(),
            center = Offset(px, py)
        )
        drawCircle(
            color = planeColor,
            radius = 3.8.dp.toPx(),
            center = Offset(px, py)
        )
    }
}
