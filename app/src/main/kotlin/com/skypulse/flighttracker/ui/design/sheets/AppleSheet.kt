package com.skypulse.flighttracker.ui.design.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedBlur
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.design.theme.rememberSkyPulseLayoutMetrics
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.skypulse.flighttracker.ui.design.surface.adaptiveFrostedSurface
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii
import com.skypulse.flighttracker.ui.design.surface.rememberAdaptiveGlassFill
import com.skypulse.flighttracker.ui.design.surface.rememberGlassHazeStyle

/**
 * True Apple iOS-style presentation sheet (replaces Material 3 ModalBottomSheet).
 *
 * - Tightened critically-damped 120 Hz spring rise with zero two-stage slow creep.
 * - Always interruptible & dismissible (scrim tap, Back, close button, or drag down).
 * - Single-authority NestedScrollConnection + VelocityTracker grabber handoff so flings carry
 *   real finger velocity straight into open/close springs with zero bounce loop.
 * - Reports `onOpenFractionChanged(0f..1f)` so the underlying screen scales down subtly like iOS.
 */
@Composable
fun AppleSheetOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenFractionChanged: (Float) -> Unit = {},
    heightFraction: Float = 0.92f,
    hazeState: HazeState? = null,
    reducedBlur: Boolean = LocalReducedBlur.current,
    content: @Composable ColumnScope.(requestClose: () -> Unit) -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    var mounted by remember { mutableStateOf(visible) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    val isPreview = LocalInspectionMode.current
    val offsetY = remember { Animatable(if (isPreview && visible) 0f else 2400f) }
    val scope = rememberCoroutineScope()
    var activeMotionJob by remember { mutableStateOf<Job?>(null) }

    val openSpring = remember { SkyPulseMotion.sheetOpenSpring<Float>() }
    val closeSpring = remember { SkyPulseMotion.sheetCloseSpring<Float>() }

    fun animateToOpen(initialVelocity: Float = 0f) {
        activeMotionJob?.cancel()
        activeMotionJob = scope.launch {
            if (reducedMotion) {
                offsetY.snapTo(0f)
            } else {
                offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = openSpring,
                    initialVelocity = initialVelocity
                )
            }
        }
    }

    fun animateClose(initialVelocity: Float = 0f) {
        activeMotionJob?.cancel()
        activeMotionJob = scope.launch {
            try {
                val target = sheetHeightPx.coerceAtLeast(1800f)
                if (reducedMotion) {
                    offsetY.snapTo(target)
                } else {
                    offsetY.animateTo(
                        targetValue = target,
                        animationSpec = closeSpring,
                        initialVelocity = initialVelocity.coerceAtLeast(0f)
                    )
                }
                mounted = false
                onOpenFractionChanged(0f)
                onDismiss()
            } catch (_: CancellationException) {
                // Interrupted by a mid-close drag-up or reopen — retarget seamlessly.
            }
        }
    }

    LaunchedEffect(visible, sheetHeightPx, reducedMotion) {
        if (visible) {
            val wasUnmounted = !mounted
            mounted = true
            if (sheetHeightPx > 0f) {
                if (wasUnmounted || offsetY.value > sheetHeightPx) {
                    offsetY.snapTo(sheetHeightPx)
                }
                if (reducedMotion) {
                    offsetY.snapTo(0f)
                } else {
                    offsetY.animateTo(0f, openSpring)
                }
            }
        } else if (mounted) {
            val target = sheetHeightPx.coerceAtLeast(1800f)
            if (reducedMotion) {
                offsetY.snapTo(target)
            } else {
                offsetY.animateTo(target, closeSpring)
            }
            mounted = false
            onOpenFractionChanged(0f)
        }
    }

    val latestOnOpenFractionChanged by rememberUpdatedState(onOpenFractionChanged)

    LaunchedEffect(mounted) {
        if (!mounted) {
            latestOnOpenFractionChanged(0f)
            return@LaunchedEffect
        }
        snapshotFlow {
            if (sheetHeightPx > 0f) (1f - (offsetY.value / sheetHeightPx)).coerceIn(0f, 1f) else 0f
        }.collect { fraction ->
            latestOnOpenFractionChanged(fraction)
        }
    }

    if (!mounted) return

    BackHandler(enabled = visible) { animateClose() }

    // Single-authority nested scroll: when the inner list is at top and user drags downward,
    // we take over and pull the sheet down smoothly 1:1; when releasing, hand off real velocity.
    val nestedScroll = remember(sheetHeightPx, reducedMotion) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && offsetY.value > 0f) {
                    activeMotionJob?.cancel()
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    val consumed = next - offsetY.value
                    scope.launch { offsetY.snapTo(next) }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    activeMotionJob?.cancel()
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    scope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offsetY.value > 0f) {
                    val dismiss = offsetY.value > sheetHeightPx * AppConfig.SHEET_DISMISS_FRACTION ||
                        available.y > AppConfig.SHEET_DISMISS_FLING_VELOCITY
                    if (dismiss) {
                        animateClose(initialVelocity = available.y)
                    } else {
                        animateToOpen(initialVelocity = available.y)
                    }
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (offsetY.value > 0f) {
                    val dismiss = offsetY.value > sheetHeightPx * AppConfig.SHEET_DISMISS_FRACTION ||
                        available.y > AppConfig.SHEET_DISMISS_FLING_VELOCITY
                    if (dismiss) {
                        animateClose(initialVelocity = available.y)
                    } else {
                        animateToOpen(initialVelocity = available.y)
                    }
                }
                return Velocity.Zero
            }
        }
    }

    val palette = SkyPulseTheme.colors
    val cornerRadii = LocalDisplayCornerRadii.current
    val layout = rememberSkyPulseLayoutMetrics()
    val sheetShape = RoundedCornerShape(
        topStart = cornerRadii.sheetTopCornerRadius,
        topEnd = cornerRadii.sheetTopCornerRadius,
        bottomStart = 0.dp,
        bottomEnd = 0.dp
    )
    val sheetBorderColor = palette.cardBorder.copy(alpha = 0.85f)
    val sheetBleedFill = if (hazeState != null) Color.Transparent else palette.sheetBackground
    val useBackdropBlur = hazeState != null && !reducedBlur
    val hazeStyle = if (useBackdropBlur) rememberGlassHazeStyle() else null
    val fallbackFill = rememberAdaptiveGlassFill(reducedBlur = reducedBlur)

    Box(modifier = Modifier.fillMaxSize()) {
        // Dimmed backdrop scrim (tap anywhere above sheet to close immediately; draw-phase alpha read)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val f = if (sheetHeightPx > 0f) {
                        (1f - (offsetY.value / sheetHeightPx)).coerceIn(0f, 1f)
                    } else 0f
                    if (f > 0.001f) {
                        drawRect(color = palette.scrim, alpha = palette.scrim.alpha * f)
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { animateClose() }
                )
        )

        // Sheet container anchored flush at bottom: bottom corners 0.dp, hairline stroked strictly
        // along left/top/right (zero bottom lip), plus subtle overscroll bleed skirt below viewport.
        Surface(
            color = if (hazeState != null) Color.Transparent else palette.sheetBackground,
            shape = sheetShape,
            border = null,
            shadowElevation = if (hazeState != null) 0.dp else 24.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .statusBarsPadding()
                .then(
                    if (layout.widthDp >= 600 || layout.widthDp > layout.heightDp) {
                        Modifier
                            .padding(horizontal = 24.dp)
                            .widthIn(max = 580.dp)
                            .fillMaxWidth()
                    } else {
                        Modifier.fillMaxWidth()
                    }
                )
                .fillMaxHeight(heightFraction)
                .onSizeChanged { size ->
                    val h = size.height.toFloat()
                    if (h > 0f && sheetHeightPx != h) {
                        sheetHeightPx = h
                    }
                }
                .offset { IntOffset(0, offsetY.value.roundToInt().coerceAtLeast(0)) }
                .drawWithCache {
                    val strokePx = 1.dp.toPx()
                    val half = strokePx * 0.5f
                    val bleedPx = 8.dp.toPx()
                    val r = cornerRadii.sheetTopCornerRadius.toPx()
                        .coerceIn(0f, minOf(size.width, size.height) * 0.5f)
                    val path = Path().apply {
                        moveTo(half, size.height + 6.dp.toPx())
                        lineTo(half, r)
                        if (r > 0f) {
                            arcTo(
                                rect = Rect(half, half, r * 2f - half, r * 2f - half),
                                startAngleDegrees = 180f,
                                sweepAngleDegrees = 90f,
                                forceMoveTo = false
                            )
                        }
                        lineTo(size.width - r, half)
                        if (r > 0f) {
                            arcTo(
                                rect = Rect(size.width - r * 2f + half, half, size.width - half, r * 2f - half),
                                startAngleDegrees = 270f,
                                sweepAngleDegrees = 90f,
                                forceMoveTo = false
                            )
                        }
                        lineTo(size.width - half, size.height + 6.dp.toPx())
                    }
                    val borderStroke = Stroke(width = strokePx)
                    onDrawWithContent {
                        if (sheetBleedFill.alpha > 0f) {
                            drawRect(
                                color = sheetBleedFill,
                                topLeft = Offset(0f, size.height - 1f),
                                size = Size(size.width, bleedPx)
                            )
                        }
                        drawContent()
                        drawPath(
                            path = path,
                            color = sheetBorderColor,
                            style = borderStroke
                        )
                    }
                }
                .nestedScroll(nestedScroll)
                .imePadding()
        ) {
            val columnModifier = Modifier
                .fillMaxSize()
                .let { mod ->
                    if (hazeState != null) {
                        mod.adaptiveFrostedSurface(
                            shape = sheetShape,
                            fallbackFill = fallbackFill,
                            hazeState = hazeState,
                            hazeStyle = hazeStyle,
                            reducedBlur = reducedBlur,
                            blurOverlayColor = palette.sheetBackground.copy(
                                alpha = if (palette.isDark) 0.80f else 0.86f
                            )
                        )
                    } else {
                        mod
                    }
                }
            Column(modifier = columnModifier) {
                // Dedicated Apple drag grabber pill with VelocityTracker handoff
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(sheetHeightPx, reducedMotion) {
                            val tracker = VelocityTracker()
                            detectVerticalDragGestures(
                                onDragStart = {
                                    activeMotionJob?.cancel()
                                    tracker.resetTracking()
                                },
                                onDragEnd = {
                                    val velocityY = tracker.calculateVelocity().y
                                    val dismiss = offsetY.value > sheetHeightPx * AppConfig.SHEET_HANDLE_DISMISS_FRACTION ||
                                        velocityY > AppConfig.SHEET_DISMISS_FLING_VELOCITY
                                    if (dismiss) {
                                        animateClose(initialVelocity = velocityY)
                                    } else {
                                        animateToOpen(initialVelocity = velocityY)
                                    }
                                },
                                onDragCancel = {
                                    animateToOpen(initialVelocity = 0f)
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    scope.launch {
                                        offsetY.snapTo((offsetY.value + dragAmount).coerceAtLeast(0f))
                                    }
                                }
                            )
                        }
                        .padding(top = 10.dp, bottom = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.5.dp)
                            .background(palette.sheetHandle, RoundedCornerShape(50))
                    )
                }

                content { animateClose() }
            }
        }
    }
}
