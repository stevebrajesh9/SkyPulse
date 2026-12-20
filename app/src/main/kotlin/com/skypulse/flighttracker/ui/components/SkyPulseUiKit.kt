package com.skypulse.flighttracker.ui.components

import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.theme.bouncyPress
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Hardware-adaptive display corner metrics derived from Android 12+ `WindowInsets.getRoundedCorner`.
 * Scales sheet corners, background viewport clip, card concentricity, and floating bottom-bar
 * clearance cleanly across sharp Samsung Ultra corners, high-radius Pixel/Galaxy S/OnePlus/Nothing
 * screens, and emulator/preview fallbacks.
 */
@Immutable
data class DisplayCornerRadii(
    val topRadiusDp: Dp,
    val bottomRadiusDp: Dp,
    val backgroundCornerRadius: Dp,
    val sheetTopCornerRadius: Dp,
    val cardCornerRadius: Dp,
    val compactCardCornerRadius: Dp,
    val bottomBarExtraHorizontalPadding: Dp,
    val bottomBarExtraBottomPadding: Dp
) {
    companion object {
        val Default: DisplayCornerRadii = computeAdaptiveDisplayCornerRadii(
            topLeftPx = 0f,
            topRightPx = 0f,
            bottomLeftPx = 0f,
            bottomRightPx = 0f,
            density = 1f,
            hasHardwareCorners = false
        )
    }
}

/**
 * Pure, unit-testable helper that clamps physical screen corner radii (in px) and computes
 * visually concentric radii & safe bottom-bar clearance for any flagship Android display.
 */
fun computeAdaptiveDisplayCornerRadii(
    topLeftPx: Float,
    topRightPx: Float,
    bottomLeftPx: Float,
    bottomRightPx: Float,
    density: Float,
    hasHardwareCorners: Boolean = true
): DisplayCornerRadii {
    val safeDensity = if (density.isFinite() && density > 0f) density else 1f
    val topPx = maxOf(
        if (topLeftPx.isFinite()) topLeftPx.coerceAtLeast(0f) else 0f,
        if (topRightPx.isFinite()) topRightPx.coerceAtLeast(0f) else 0f
    )
    val bottomPx = maxOf(
        if (bottomLeftPx.isFinite()) bottomLeftPx.coerceAtLeast(0f) else 0f,
        if (bottomRightPx.isFinite()) bottomRightPx.coerceAtLeast(0f) else 0f
    )

    val clampedTop = (topPx / safeDensity).coerceIn(0f, 56f)
    val clampedBottom = (bottomPx / safeDensity).coerceIn(0f, 56f)

    if (!hasHardwareCorners) {
        return DisplayCornerRadii(
            topRadiusDp = 0.dp,
            bottomRadiusDp = 0.dp,
            backgroundCornerRadius = 22.dp,
            sheetTopCornerRadius = 28.dp,
            cardCornerRadius = 24.dp,
            compactCardCornerRadius = 16.dp,
            bottomBarExtraHorizontalPadding = 0.dp,
            bottomBarExtraBottomPadding = 0.dp
        )
    }

    val dominantCorner = maxOf(clampedTop, clampedBottom)

    // Scaled-down background viewport (0.948x) stays concentric with the physical bezel
    val backgroundRadius = if (clampedTop <= 14f) {
        (14f + clampedTop * 0.25f).coerceIn(14f, 18f)
    } else {
        (clampedTop - 8f).coerceIn(16f, 36f)
    }

    // Sheet top corners soften gracefully on high-radius displays while staying crisp on Ultra
    val sheetTopRadius = (22f + dominantCorner * 0.24f).coerceIn(22f, 34f)

    // Primary & compact cards maintain balanced concentric geometry across 360dp–412dp+ widths
    val cardRadius = (20f + clampedBottom * 0.16f).coerceIn(20f, 28f)
    val compactCardRadius = (14f + clampedBottom * 0.10f).coerceIn(14f, 19f)

    // High-radius displays (>24dp bottom corners) get extra bottom-pill clearance so curved bezels
    // never clip or crowd the floating Liquid Glass nav bar or detached Search pill
    val extraHorizontal = ((clampedBottom - 24f) * 0.30f).coerceIn(0f, 8f)
    val extraBottom = ((clampedBottom - 24f) * 0.22f).coerceIn(0f, 6f)

    return DisplayCornerRadii(
        topRadiusDp = clampedTop.dp,
        bottomRadiusDp = clampedBottom.dp,
        backgroundCornerRadius = backgroundRadius.dp,
        sheetTopCornerRadius = sheetTopRadius.dp,
        cardCornerRadius = cardRadius.dp,
        compactCardCornerRadius = compactCardRadius.dp,
        bottomBarExtraHorizontalPadding = extraHorizontal.dp,
        bottomBarExtraBottomPadding = extraBottom.dp
    )
}

val LocalDisplayCornerRadii = staticCompositionLocalOf { DisplayCornerRadii.Default }

/**
 * Reads physical rounded display corners via `WindowInsets.getRoundedCorner` (API 31+)
 * without replacing Compose's own insets listener, and provides [LocalDisplayCornerRadii].
 */
@Composable
fun ProvideDisplayCornerRadii(content: @Composable () -> Unit) {
    if (LocalInspectionMode.current || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        CompositionLocalProvider(
            LocalDisplayCornerRadii provides DisplayCornerRadii.Default,
            content = content
        )
        return
    }

    val view = LocalView.current
    val density = LocalDensity.current.density

    fun readCurrentRadii(): DisplayCornerRadii {
        val insets = view.rootWindowInsets ?: return DisplayCornerRadii.Default
        val tl = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
        val tr = insets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)
        val bl = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)
        val br = insets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)
        val hasHardware = tl != null || tr != null || bl != null || br != null
        return computeAdaptiveDisplayCornerRadii(
            topLeftPx = tl?.radius?.toFloat() ?: 0f,
            topRightPx = tr?.radius?.toFloat() ?: 0f,
            bottomLeftPx = bl?.radius?.toFloat() ?: 0f,
            bottomRightPx = br?.radius?.toFloat() ?: 0f,
            density = density,
            hasHardwareCorners = hasHardware
        )
    }

    var radii by remember(view, density) { mutableStateOf(readCurrentRadii()) }

    DisposableEffect(view, density) {
        fun refresh() {
            val latest = readCurrentRadii()
            if (latest != radii) radii = latest
        }
        val layoutListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> refresh() }
        val attachListener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = refresh()
            override fun onViewDetachedFromWindow(v: View) = Unit
        }
        view.addOnLayoutChangeListener(layoutListener)
        view.addOnAttachStateChangeListener(attachListener)
        refresh()
        onDispose {
            view.removeOnLayoutChangeListener(layoutListener)
            view.removeOnAttachStateChangeListener(attachListener)
        }
    }

    CompositionLocalProvider(
        LocalDisplayCornerRadii provides radii,
        content = content
    )
}

/**
 * Shared reusable UI primitives for SkyPulse v4.1.0+:
 * - Zero `shadowElevation` on translucent surfaces to eliminate Light Mode HWUI polygon artifacts.
 * - Real backdrop blur via [dev.chrisbanes.haze] when a [HazeState] is supplied.
 */
@Composable
fun rememberGlassHazeStyle(): HazeStyle {
    val colors = SkyPulseTheme.colors
    return remember(colors.isDark) {
        if (colors.isDark) {
            HazeDefaults.style(
                backgroundColor = Color(0xFF141418),
                tint = HazeTint(Color(0x9C16161C)),
                blurRadius = 20.dp,
                noiseFactor = 0.03f
            )
        } else {
            HazeDefaults.style(
                backgroundColor = Color(0xFFF6F7F9),
                tint = HazeTint(Color(0xB8FFFFFF)),
                blurRadius = 18.dp,
                noiseFactor = 0.025f
            )
        }
    }
}

@Composable
fun LiquidGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = SkyPulseTheme.colors
    val glassFill = remember(colors) {
        Brush.verticalGradient(listOf(colors.glassPillFillTop, colors.glassPillFillBottom))
    }
    val glassBorder = remember(colors) {
        Brush.verticalGradient(listOf(colors.glassPillBorderTop, colors.glassPillBorderBottom))
    }
    val hazeStyle = if (hazeState != null) rememberGlassHazeStyle() else null

    Surface(
        color = Color.Transparent,
        shape = shape,
        border = BorderStroke(1.dp, glassBorder),
        shadowElevation = 0.dp,
        modifier = modifier
    ) {
        val baseModifier = Modifier
            .clip(shape)
            .let { m ->
                if (hazeState != null && hazeStyle != null) {
                    m.hazeEffect(state = hazeState, style = hazeStyle)
                        .background(
                            if (colors.isDark) Color(0x2818181E) else Color(0x38FFFFFF),
                            shape
                        )
                } else {
                    m.background(glassFill, shape)
                }
            }
        Box(modifier = baseModifier, content = content)
    }
}

@Composable
fun LiquidGlassCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = 20.dp,
    hazeState: HazeState? = null
) {
    val colors = SkyPulseTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val glassFill = remember(colors) {
        Brush.verticalGradient(listOf(colors.glassPillFillTop, colors.glassPillFillBottom))
    }
    val glassBorder = remember(colors) {
        Brush.verticalGradient(listOf(colors.glassPillBorderTop, colors.glassPillBorderBottom))
    }
    val hazeStyle = if (hazeState != null) rememberGlassHazeStyle() else null

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, glassBorder),
        shadowElevation = 0.dp,
        modifier = modifier
            .size(size)
            .bouncyPress(interaction, pressedScale = 0.90f)
    ) {
        val bgMod = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .let { m ->
                if (hazeState != null && hazeStyle != null) {
                    m.hazeEffect(state = hazeState, style = hazeStyle)
                        .background(
                            if (colors.isDark) Color(0x2818181E) else Color(0x38FFFFFF),
                            CircleShape
                        )
                } else {
                    m.background(glassFill, CircleShape)
                }
            }
        Box(contentAlignment = Alignment.Center, modifier = bgMod) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.textPrimary,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
fun TopStatusBarFade(modifier: Modifier = Modifier) {
    val colors = SkyPulseTheme.colors
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(statusBarTop + 26.dp)
            .background(
                Brush.verticalGradient(
                    0.0f to colors.canvas,
                    0.55f to colors.canvas.copy(alpha = 0.80f),
                    1.0f to Color.Transparent
                )
            )
    )
}

@Composable
fun SheetHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            if (onBack != null) {
                Surface(
                    onClick = onBack,
                    color = colors.cardElevated,
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
            }
            androidx.compose.foundation.layout.Column {
                Text(
                    text = title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (onClose != null) {
            Spacer(Modifier.width(8.dp))
            val closeInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = onClose,
                interactionSource = closeInteraction,
                color = colors.cardElevated,
                shape = CircleShape,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .size(34.dp)
                    .bouncyPress(closeInteraction, pressedScale = 0.90f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun <T> SegmentedPillSelector(
    items: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.cardElevated, RoundedCornerShape(12.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.inverseSurface else Color.Transparent,
                animationSpec = SkyPulseMotion.effectSpring(),
                label = "seg_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.inverseOnSurface else colors.textSecondary,
                animationSpec = SkyPulseMotion.effectSpring(),
                label = "seg_fg"
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .clip(RoundedCornerShape(9.dp))
                    .background(bg)
                    .clickable { onSelect(item) }
            ) {
                Text(
                    text = labelFor(item),
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun skyPulseTextFieldColors(focusedAccent: Color = SkyPulseTheme.colors.cyan) =
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = focusedAccent,
        unfocusedBorderColor = SkyPulseTheme.colors.cardBorder,
        focusedContainerColor = SkyPulseTheme.colors.cardSurface,
        unfocusedContainerColor = SkyPulseTheme.colors.cardSurface,
        focusedTextColor = SkyPulseTheme.colors.textPrimary,
        unfocusedTextColor = SkyPulseTheme.colors.textPrimary,
        focusedLabelColor = focusedAccent,
        unfocusedLabelColor = SkyPulseTheme.colors.textSecondary,
        cursorColor = focusedAccent
    )
