package com.skypulse.flighttracker.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.skypulse.flighttracker.config.AppConfig
import com.skypulse.flighttracker.ui.theme.LocalReducedBlur
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * True Apple iOS-style presentation sheet (replaces Material 3 ModalBottomSheet).
 *
 * Fixes both Material 3 bugs completely:
 *  - Single continuous critically-damped spring rise (zero two-stage slow creep at top edge).
 *  - Always dismissible at any instant (scrim tap, Back, close button, or drag down).
 *  - Single-authority NestedScrollConnection: dragging down from the handle OR from anywhere inside
 *    scrollable content once at scroll-top smoothly tracks your finger 1:1 with ZERO bounce loop.
 *  - Reports `onOpenFractionChanged(0f..1f)` so the underlying screen can scale down subtly like iOS.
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
    var mounted by remember { mutableStateOf(visible) }
    var sheetHeightPx by remember { mutableFloatStateOf(0f) }
    val isPreview = LocalInspectionMode.current
    val offsetY = remember { Animatable(if (isPreview && visible) 0f else 2400f) }
    val scope = rememberCoroutineScope()

    // Slightly slower, silkier Apple presentation curve at 120 Hz
    val openSpring = remember { SkyPulseMotion.sheetOpenSpring<Float>() }
    val closeSpring = remember { SkyPulseMotion.sheetCloseSpring<Float>() }

    fun animateClose() {
        scope.launch {
            val target = sheetHeightPx.coerceAtLeast(1800f)
            offsetY.animateTo(target, closeSpring)
            mounted = false
            onOpenFractionChanged(0f)
            onDismiss()
        }
    }

    LaunchedEffect(visible, sheetHeightPx) {
        if (visible) {
            mounted = true
            if (sheetHeightPx > 0f) {
                if (offsetY.value > sheetHeightPx) offsetY.snapTo(sheetHeightPx)
                offsetY.animateTo(0f, openSpring)
            }
        } else if (mounted) {
            val target = sheetHeightPx.coerceAtLeast(1800f)
            offsetY.animateTo(target, closeSpring)
            mounted = false
            onOpenFractionChanged(0f)
        }
    }

    val openFraction = if (sheetHeightPx > 0f) {
        (1f - (offsetY.value / sheetHeightPx)).coerceIn(0f, 1f)
    } else 0f

    LaunchedEffect(openFraction, mounted) {
        onOpenFractionChanged(if (mounted) openFraction else 0f)
    }

    if (!mounted) return

    BackHandler(enabled = visible) { animateClose() }

    // Single-authority nested scroll: when the inner list is at top and user drags downward,
    // we take over and pull the sheet down smoothly 1:1; when releasing, snap cleanly open or closed.
    val nestedScroll = remember(sheetHeightPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // If sheet is already pulled down partially and user pushes back UP, push sheet up first
                if (available.y < 0f && offsetY.value > 0f) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    val consumed = next - offsetY.value
                    scope.launch { offsetY.snapTo(next) }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Inner scroll hit top edge and still has downward drag -> pull sheet down cleanly
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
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
                    if (dismiss) animateClose() else offsetY.animateTo(0f, openSpring)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (offsetY.value > 0f) {
                    val dismiss = offsetY.value > sheetHeightPx * AppConfig.SHEET_DISMISS_FRACTION ||
                        available.y > AppConfig.SHEET_DISMISS_FLING_VELOCITY
                    if (dismiss) animateClose() else offsetY.animateTo(0f, openSpring)
                }
                return Velocity.Zero
            }
        }
    }

    val palette = SkyPulseTheme.colors
    val cornerRadii = LocalDisplayCornerRadii.current
    val sheetShape = RoundedCornerShape(
        topStart = cornerRadii.sheetTopCornerRadius,
        topEnd = cornerRadii.sheetTopCornerRadius
    )
    val useBackdropBlur = hazeState != null && !reducedBlur
    val hazeStyle = if (useBackdropBlur) rememberGlassHazeStyle() else null
    val fallbackFill = rememberAdaptiveGlassFill(reducedBlur = reducedBlur)

    Box(modifier = Modifier.fillMaxSize()) {
        // Dimmed backdrop scrim (tap anywhere above sheet to close)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.scrim.copy(alpha = palette.scrim.alpha * openFraction))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::animateClose
                )
        )

        // Sheet container anchored at bottom with hardware-adaptive concentric top corners
        Surface(
            color = if (hazeState != null) Color.Transparent else palette.sheetBackground,
            shape = sheetShape,
            border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.85f)),
            shadowElevation = if (hazeState != null) 0.dp else 24.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .fillMaxHeight(heightFraction)
                .onSizeChanged { size ->
                    val h = size.height.toFloat()
                    if (sheetHeightPx == 0f && h > 0f) {
                        sheetHeightPx = h
                        scope.launch {
                            offsetY.snapTo(h)
                            if (visible) offsetY.animateTo(0f, openSpring)
                        }
                    } else if (h > 0f) {
                        sheetHeightPx = h
                    }
                }
                .offset { IntOffset(0, offsetY.value.roundToInt().coerceAtLeast(0)) }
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
                // Dedicated Apple drag grabber pill (works anytime regardless of scroll position)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(sheetHeightPx) {
                            var dragVelocityHint = 0f
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        val dismiss = offsetY.value > sheetHeightPx * AppConfig.SHEET_HANDLE_DISMISS_FRACTION ||
                                            dragVelocityHint > AppConfig.SHEET_HANDLE_DISMISS_DRAG
                                        if (dismiss) animateClose() else offsetY.animateTo(0f, openSpring)
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { offsetY.animateTo(0f, openSpring) }
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    dragVelocityHint = dragAmount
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

                content(::animateClose)
            }
        }
    }
}
