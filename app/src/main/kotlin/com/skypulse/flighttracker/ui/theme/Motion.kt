package com.skypulse.flighttracker.ui.theme

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Unified spring physics tuned for 120 Hz LTPO OLED screens (Galaxy S26 / S25 Ultra):
 * flowy, continuous, and with a subtle tactile bounce inspired by Compose Shared Elements motion.
 */
object SkyPulseMotion {

    /** Flowy spatial movement with a slight, pleasant bounce (cards, tabs, shared elements). */
    fun <T> spatialSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.74f,
        stiffness = 360f,
        visibilityThreshold = visibilityThreshold
    )

    /** Smooth, graceful motion for larger elements & map camera pan/zoom. */
    fun <T> gentleSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.80f,
        stiffness = 260f,
        visibilityThreshold = visibilityThreshold
    )

    /** Snappy micro-bounce for nav pill glide, icon pops, and press feedback. */
    fun <T> snappySpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.68f,
        stiffness = 460f,
        visibilityThreshold = visibilityThreshold
    )

    /** Soft critically-damped fade/alpha transitions (no flicker/overshoot on alpha). */
    fun <T> effectSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 420f
    )

    /** Smooth, nearly critically damped entrance for the floating Liquid Glass status banner. */
    fun <T> bannerEnterSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.88f,
        stiffness = 300f,
        visibilityThreshold = visibilityThreshold
    )

    /** Smooth, un-bouncy exit glide for the floating Liquid Glass status banner. */
    fun <T> bannerExitTween(): TweenSpec<T> = tween(
        durationMillis = 220,
        easing = FastOutSlowInEasing
    )

    /** Smooth opacity curve for the floating status banner. */
    fun <T> bannerFadeTween(): TweenSpec<T> = tween(
        durationMillis = 200,
        easing = FastOutSlowInEasing
    )

    @OptIn(ExperimentalSharedTransitionApi::class)
    val SharedBoundsTransform = BoundsTransform { _, _ ->
        spring(dampingRatio = 0.76f, stiffness = 320f)
    }
}

/**
 * Adds a gentle spring scale-down on press that bounces smoothly back to 1.0 on release.
 */
fun Modifier.bouncyPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = SkyPulseMotion.snappySpring(),
        label = "press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
