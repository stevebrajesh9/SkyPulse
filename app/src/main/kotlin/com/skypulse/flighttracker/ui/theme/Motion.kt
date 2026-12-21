package com.skypulse.flighttracker.ui.theme

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.content.ContextCompat
import com.skypulse.flighttracker.config.AppConfig
import kotlin.math.abs
import kotlin.math.sign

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

    /** Silky critically-damped presentation curve for Apple-style sheets at 120 Hz. */
    fun <T> sheetOpenSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.90f,
        stiffness = 235f,
        visibilityThreshold = visibilityThreshold
    )

    /** Clean, no-bounce dismissal curve for Apple-style sheets. */
    fun <T> sheetCloseSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.95f,
        stiffness = 340f,
        visibilityThreshold = visibilityThreshold
    )

    /** Tactile snap-back spring for rubber-band overscroll and pull-to-map gestures. */
    fun <T> rubberBandSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = 0.78f,
        stiffness = 320f,
        visibilityThreshold = visibilityThreshold
    )

    @OptIn(ExperimentalSharedTransitionApi::class)
    val SharedBoundsTransform = BoundsTransform { _, _ ->
        spring(dampingRatio = 0.76f, stiffness = 320f)
    }
}

/**
 * Asymptotic iOS-style rubber-band overscroll displacement.
 * Approaches [maxOffset] smoothly as [rawDrag] grows without ever hard-clamping abruptly.
 */
fun rubberBandOffset(
    rawDrag: Float,
    maxOffset: Float,
    damping: Float = 0.55f
): Float {
    if (!rawDrag.isFinite() || !maxOffset.isFinite() || maxOffset <= 0f || rawDrag == 0f) {
        return 0f
    }
    val absDrag = abs(rawDrag)
    val factor = damping.coerceAtLeast(0.01f)
    val damped = (1f - (1f / ((absDrag * factor / maxOffset) + 1f))) * maxOffset
    return damped * sign(rawDrag)
}

/**
 * Stronger rubber-band damping tuned specifically for the deliberate pull-down-to-Map gesture
 * on the Flights screen so casual scrolling never triggers a tab switch.
 */
fun pullToMapOffset(
    rawPullPx: Float,
    maxOffsetPx: Float,
    damping: Float = AppConfig.PULL_TO_MAP_DAMPING
): Float {
    if (!rawPullPx.isFinite() || rawPullPx <= 0f) return 0f
    return rubberBandOffset(rawDrag = rawPullPx, maxOffset = maxOffsetPx, damping = damping)
        .coerceAtLeast(0f)
}

/**
 * Returns true when SkyPulse should swap heavy backdrop blur for lightweight hardware-composited
 * frosted scrims (user preference, Android Battery Saver, or low-RAM devices).
 */
fun shouldUseReducedBlur(
    context: Context,
    reducedBlur: Boolean = false
): Boolean {
    if (reducedBlur) return true
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    if (powerManager?.isPowerSaveMode == true) return true
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    return activityManager?.isLowRamDevice == true
}

/**
 * CompositionLocal propagating the active adaptive reduced-blur state down the UI tree so
 * glass primitives and sheets stay consistent without threading flags through every call site.
 */
val LocalReducedBlur = staticCompositionLocalOf { false }

/**
 * Reactive Compose helper combining user [reducedBlur] preference, `ActivityManager.isLowRamDevice`,
 * and live `PowerManager.ACTION_POWER_SAVE_MODE_CHANGED` updates.
 */
@Composable
fun rememberShouldUseReducedBlur(reducedBlur: Boolean = false): Boolean {
    if (LocalInspectionMode.current) return reducedBlur
    val context = LocalContext.current
    val isLowRam = remember(context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.isLowRamDevice == true
    }
    var isPowerSave by remember(context) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        mutableStateOf(pm?.isPowerSaveMode == true)
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val pm = (ctx ?: context).getSystemService(Context.POWER_SERVICE) as? PowerManager
                isPowerSave = pm?.isPowerSaveMode == true
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.registerReceiver(
                context,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        // Sync immediately in case battery saver changed before receiver registration
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        isPowerSave = pm?.isPowerSaveMode == true
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    return reducedBlur || isLowRam || isPowerSave
}

/**
 * Evaluates adaptive reduced-blur state once at the app/screen root and provides [LocalReducedBlur].
 */
@Composable
fun ProvideReducedBlur(
    reducedBlur: Boolean = false,
    content: @Composable () -> Unit
) {
    val active = rememberShouldUseReducedBlur(reducedBlur = reducedBlur)
    CompositionLocalProvider(LocalReducedBlur provides active, content = content)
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
