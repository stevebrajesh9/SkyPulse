package com.skypulse.flighttracker.ui.animation.specs

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.graphics.Color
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
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.core.config.PerformancePolicy
import kotlin.math.abs
import kotlin.math.sign

/**
 * Pure, unit-testable motion invariants derived from Tartarotti & Kowalski's animation playbook:
 * - Enter / Exit transitions use strong `ease-out` (immediate start, crisp settle).
 * - In-place travel (A -> B on screen) uses `ease-in-out` (`FastOutSlowInEasing`).
 * - High-frequency utility actions settle faster than spatial hero transitions with zero bounce.
 * - Frame pacing targets 120 Hz (`8 ms`) normally and `60 Hz` (`16 ms`) under reduced-blur / battery saver.
 */
object SkyPulseMotionSpec {
    // Curves
    val EaseOutControlPoints = floatArrayOf(0.22f, 1.0f, 0.36f, 1.0f)
    val EaseInOutControlPoints = floatArrayOf(0.42f, 0.0f, 0.58f, 1.0f)

    // Spring parameters
    const val SPATIAL_DAMPING = 0.78f
    const val SPATIAL_STIFFNESS = 420f

    const val GENTLE_DAMPING = 0.84f
    const val GENTLE_STIFFNESS = 290f

    const val SNAPPY_DAMPING = 0.72f
    const val SNAPPY_STIFFNESS = 520f

    const val UTILITY_DAMPING = 0.96f
    const val UTILITY_STIFFNESS = 620f

    const val EFFECT_DAMPING = Spring.DampingRatioNoBouncy
    const val EFFECT_STIFFNESS = 680f

    const val SHEET_OPEN_DAMPING = 0.92f
    const val SHEET_OPEN_STIFFNESS = 380f

    const val SHEET_CLOSE_DAMPING = Spring.DampingRatioNoBouncy
    const val SHEET_CLOSE_STIFFNESS = 480f

    const val RUBBER_BAND_DAMPING = 0.82f
    const val RUBBER_BAND_STIFFNESS = 380f

    // Durations (high-frequency utility UI stays well under 300 ms)
    const val BANNER_ENTER_DAMPING = 0.90f
    const val BANNER_ENTER_STIFFNESS = 420f
    const val BANNER_EXIT_MS = 160
    const val BANNER_FADE_MS = 150
    const val UTILITY_FADE_MS = 140
    const val TAB_EXIT_MS = 150
    const val MENU_EXPAND_MS = 320
    const val MENU_COLLAPSE_MS = 250
    const val TOGGLE_COLOR_MS = 220
    const val RADAR_SYNCED_BEAT_MS = 1_400L

    // Cold-start launch timing
    const val COLD_START_TOTAL_MS = 920

    /** Returns true when system animator scale effectively disables animations. */
    fun shouldReduceMotion(animatorDurationScale: Float): Boolean =
        !animatorDurationScale.isFinite() || animatorDurationScale <= 0f

    /** Collapses transition durations to 0 ms when reduced motion is enabled. */
    fun durationMs(baseMs: Int, reducedMotion: Boolean): Int =
        if (reducedMotion || baseMs <= 0) 0 else baseMs

    /** Selects 120 Hz frame pacing normally, stepping down to 60 Hz when reduced blur / power saver is active. */
    fun mapFrameIntervalNs(reducedBlur: Boolean): Long =
        PerformancePolicy.mapFrameIntervalNs(batterySaver = false, reducedBlur = reducedBlur)

    /** Non-blocking completion cue triggers strictly on a `syncing: true -> false` edge. */
    fun shouldTriggerSyncCompleteBeat(wasSyncing: Boolean, isSyncing: Boolean): Boolean =
        wasSyncing && !isSyncing

    /** Evaluates cubic-Bezier easing curve mathematically for deterministic unit verification. */
    fun evalCubicBezier(t: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val target = t.coerceIn(0f, 1f)
        if (target == 0f || target == 1f) return target
        var lo = 0f
        var hi = 1f
        var u = target
        repeat(16) {
            u = 0.5f * (lo + hi)
            val x = sampleBezier(u, x1, x2)
            if (x < target) lo = u else hi = u
        }
        return sampleBezier(u, y1, y2)
    }

    private fun sampleBezier(u: Float, p1: Float, p2: Float): Float {
        val inv = 1f - u
        return 3f * inv * inv * u * p1 + 3f * inv * u * u * p2 + u * u * u
    }
}

/**
 * Unified spring & easing physics tuned for 120 Hz LTPO OLED screens (Galaxy S26 / S25 Ultra):
 * responsive on high-frequency actions, spatially coherent across tabs/sheets/map,
 * interruptible with velocity handoff, and respectful of reduced-motion accessibility.
 */
object SkyPulseMotion {

    /** Crisp ease-out curve for user-initiated enter/exit transitions (immediate start, soft settle). */
    val EaseOutCrisp: Easing = CubicBezierEasing(
        SkyPulseMotionSpec.EaseOutControlPoints[0],
        SkyPulseMotionSpec.EaseOutControlPoints[1],
        SkyPulseMotionSpec.EaseOutControlPoints[2],
        SkyPulseMotionSpec.EaseOutControlPoints[3]
    )

    /** Balanced ease-in-out curve for in-place A -> B travel already visible on screen. */
    val EaseInOutTravel: Easing = FastOutSlowInEasing

    /** Smooth deceleration curve for collapsible menu dismissal. */
    val EaseCollapse: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    /** Silky ease-out quintic feel for expanding accordions, chevrons, and menus. */
    fun <T> menuExpandSpec(reducedMotion: Boolean = false): TweenSpec<T> = tween(
        durationMillis = SkyPulseMotionSpec.durationMs(SkyPulseMotionSpec.MENU_EXPAND_MS, reducedMotion),
        easing = EaseOutCrisp
    )

    /** Crisp, unhurried ease-out collapse spec for closing accordions and menus. */
    fun <T> menuCollapseSpec(reducedMotion: Boolean = false): TweenSpec<T> = tween(
        durationMillis = SkyPulseMotionSpec.durationMs(SkyPulseMotionSpec.MENU_COLLAPSE_MS, reducedMotion),
        easing = EaseCollapse
    )

    /** Silky spring for unified toggle switch thumb glide (snaps when reducedMotion is active). */
    fun <T> toggleThumbSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 420f)

    /** Smooth track color blend for unified toggle switches. */
    fun toggleColorSpec(reducedMotion: Boolean = false): TweenSpec<Color> = tween(
        durationMillis = SkyPulseMotionSpec.durationMs(SkyPulseMotionSpec.TOGGLE_COLOR_MS, reducedMotion),
        easing = FastOutSlowInEasing
    )

    /** Standard enter transition for all collapsible Settings / FAQ / Weather / Filter menus. */
    fun menuEnterTransition(reducedMotion: Boolean): EnterTransition =
        if (reducedMotion) {
            fadeIn(snap())
        } else {
            expandVertically(animationSpec = menuExpandSpec(false)) +
                fadeIn(animationSpec = menuExpandSpec(false))
        }

    /** Standard exit transition for all collapsible Settings / FAQ / Weather / Filter menus. */
    fun menuExitTransition(reducedMotion: Boolean): ExitTransition =
        if (reducedMotion) {
            fadeOut(snap())
        } else {
            shrinkVertically(animationSpec = menuCollapseSpec(false)) +
                fadeOut(animationSpec = menuCollapseSpec(false))
        }

    /** Spatial movement with subtle, controlled bounce (cards, pull-back, shared elements). */
    fun <T> spatialSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = SkyPulseMotionSpec.SPATIAL_DAMPING,
        stiffness = SkyPulseMotionSpec.SPATIAL_STIFFNESS,
        visibilityThreshold = visibilityThreshold
    )

    /** Graceful motion for larger containers & map camera pan/zoom. */
    fun <T> gentleSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = SkyPulseMotionSpec.GENTLE_DAMPING,
        stiffness = SkyPulseMotionSpec.GENTLE_STIFFNESS,
        visibilityThreshold = visibilityThreshold
    )

    /** Snappy micro-bounce for nav pill glide, icon pops, and tactile press feedback. */
    fun <T> snappySpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = SkyPulseMotionSpec.SNAPPY_DAMPING,
        stiffness = SkyPulseMotionSpec.SNAPPY_STIFFNESS,
        visibilityThreshold = visibilityThreshold
    )

    /** Fast, nearly critically damped spring for high-frequency repeat UI (mode/card/tab switches). */
    fun <T> utilitySpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = SkyPulseMotionSpec.UTILITY_DAMPING,
        stiffness = SkyPulseMotionSpec.UTILITY_STIFFNESS,
        visibilityThreshold = visibilityThreshold
    )

    /** Crisp zero-bounce fade/color/alpha transitions (no overshoot flicker). */
    fun <T> effectSpring(): SpringSpec<T> = spring(
        dampingRatio = SkyPulseMotionSpec.EFFECT_DAMPING,
        stiffness = SkyPulseMotionSpec.EFFECT_STIFFNESS
    )

    /** Fast, critically damped entrance for the floating Liquid Glass status banner. */
    fun <T> bannerEnterSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = SkyPulseMotionSpec.BANNER_ENTER_DAMPING,
        stiffness = SkyPulseMotionSpec.BANNER_ENTER_STIFFNESS,
        visibilityThreshold = visibilityThreshold
    )

    /** Immediate ease-out exit glide for the floating Liquid Glass status banner (no slow start). */
    fun <T> bannerExitTween(reducedMotion: Boolean = false): TweenSpec<T> = tween(
        durationMillis = SkyPulseMotionSpec.durationMs(SkyPulseMotionSpec.BANNER_EXIT_MS, reducedMotion),
        easing = EaseOutCrisp
    )

    /** Crisp ease-out opacity curve for floating overlays and banners. */
    fun <T> bannerFadeTween(reducedMotion: Boolean = false): TweenSpec<T> = tween(
        durationMillis = SkyPulseMotionSpec.durationMs(SkyPulseMotionSpec.BANNER_FADE_MS, reducedMotion),
        easing = EaseOutCrisp
    )

    /** Tight ease-out fade for repeated chip/mode/tab transitions. */
    fun <T> utilityFadeTween(reducedMotion: Boolean = false): TweenSpec<T> = tween(
        durationMillis = SkyPulseMotionSpec.durationMs(SkyPulseMotionSpec.UTILITY_FADE_MS, reducedMotion),
        easing = EaseOutCrisp
    )

    /** Tight ease-out exit duration for tab overlays so repeat tab switches feel instantaneous. */
    fun <T> tabExitTween(reducedMotion: Boolean = false): TweenSpec<T> = tween(
        durationMillis = SkyPulseMotionSpec.durationMs(SkyPulseMotionSpec.TAB_EXIT_MS, reducedMotion),
        easing = EaseOutCrisp
    )

    /** Tightened critically damped presentation curve for Apple-style sheets at 120 Hz. */
    fun <T> sheetOpenSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = SkyPulseMotionSpec.SHEET_OPEN_DAMPING,
        stiffness = SkyPulseMotionSpec.SHEET_OPEN_STIFFNESS,
        visibilityThreshold = visibilityThreshold
    )

    /** Crisp zero-bounce dismissal curve for Apple-style sheets. */
    fun <T> sheetCloseSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = SkyPulseMotionSpec.SHEET_CLOSE_DAMPING,
        stiffness = SkyPulseMotionSpec.SHEET_CLOSE_STIFFNESS,
        visibilityThreshold = visibilityThreshold
    )

    /** Tactile snap-back spring for rubber-band overscroll and pull-to-map gestures. */
    fun <T> rubberBandSpring(visibilityThreshold: T? = null): SpringSpec<T> = spring(
        dampingRatio = SkyPulseMotionSpec.RUBBER_BAND_DAMPING,
        stiffness = SkyPulseMotionSpec.RUBBER_BAND_STIFFNESS,
        visibilityThreshold = visibilityThreshold
    )

    @OptIn(ExperimentalSharedTransitionApi::class)
    val SharedBoundsTransform = BoundsTransform { _, _ ->
        spring(dampingRatio = 0.80f, stiffness = 400f)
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
 * CompositionLocal propagating system reduced-motion (`ANIMATOR_DURATION_SCALE == 0f`) live across
 * Compose trees so ambient loops, sheets, and map transitions honor accessibility settings.
 */
val LocalReducedMotion = staticCompositionLocalOf { false }

/**
 * Reads Android's live `ANIMATOR_DURATION_SCALE` and exposes `true` when motion is disabled.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
    fun readScale(): Float = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }.getOrDefault(1f)

    var reduced by remember(context) {
        mutableStateOf(SkyPulseMotionSpec.shouldReduceMotion(readScale()))
    }

    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = SkyPulseMotionSpec.shouldReduceMotion(readScale())
            }
        }
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        runCatching {
            context.contentResolver.registerContentObserver(uri, false, observer)
        }
        reduced = SkyPulseMotionSpec.shouldReduceMotion(readScale())
        onDispose {
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }

    return reduced
}

/**
 * Evaluates reduced motion once at the app/screen root and provides [LocalReducedMotion].
 * Active when the system animation scale is off OR the user enabled "Simpler Animations".
 */
@Composable
fun ProvideReducedMotion(
    simplerAnimations: Boolean = false,
    content: @Composable () -> Unit
) {
    val active = rememberReducedMotion() || simplerAnimations
    CompositionLocalProvider(LocalReducedMotion provides active, content = content)
}

/** True when the Battery Saver toggle or Android power-save mode is active (see [PerformancePolicy]). */
val LocalBatterySaver = staticCompositionLocalOf { false }

/** Live Android power-save state, updated from `ACTION_POWER_SAVE_MODE_CHANGED`. */
@Composable
fun rememberSystemPowerSave(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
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
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        // Sync immediately in case power-save changed before receiver registration
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        isPowerSave = pm?.isPowerSaveMode == true
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
    return isPowerSave
}

/** Provides [LocalBatterySaver] from the user toggle OR Android power-save mode. */
@Composable
fun ProvideBatterySaver(
    batterySaver: Boolean = false,
    content: @Composable () -> Unit
) {
    val active = PerformancePolicy.isBatterySaverActive(batterySaver, rememberSystemPowerSave())
    CompositionLocalProvider(LocalBatterySaver provides active, content = content)
}

/**
 * Reactive Compose helper combining user [reducedBlur] preference, `ActivityManager.isLowRamDevice`,
 * and live power-save mode.
 */
@Composable
fun rememberShouldUseReducedBlur(reducedBlur: Boolean = false): Boolean {
    if (LocalInspectionMode.current) return reducedBlur
    val context = LocalContext.current
    val isLowRam = remember(context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        am?.isLowRamDevice == true
    }
    return reducedBlur || isLowRam || rememberSystemPowerSave()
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
 * Adds a crisp spring scale-down on press that rebounds cleanly to 1.0 on release.
 * Skips animation automatically when [LocalReducedMotion] is active.
 */
fun Modifier.bouncyPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (reducedMotion) snap() else SkyPulseMotion.snappySpring(),
        label = "press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
