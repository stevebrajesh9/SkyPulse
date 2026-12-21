package com.skypulse.flighttracker.ui.components

import android.os.Build
import android.view.RoundedCorner
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.model.ThemeMode
import com.skypulse.flighttracker.ui.theme.LocalReducedBlur
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.theme.bouncyPress
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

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
 * Shared date/time formatters used across SkyPulse screens and components.
 */
object SkyPulseFormatters {
    val DATE_FULL: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)
    val DATE_MEDIUM: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    val DATE_SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    val TIME_24H: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    fun formatShortDate(date: LocalDate): String = DATE_SHORT.format(date)
    fun formatMediumDate(date: LocalDate): String = DATE_MEDIUM.format(date)
    fun formatFullDate(date: LocalDate): String = DATE_FULL.format(date)
    fun formatTime(time: LocalTime): String = TIME_24H.format(time)

    fun formatRelativeDateLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        today.minusDays(1) -> "Yesterday"
        else -> formatShortDate(date)
    }
}

/**
 * Shared reusable UI primitives for SkyPulse v4.3.0+:
 * - Zero `shadowElevation` on translucent surfaces to eliminate Light Mode HWUI polygon artifacts.
 * - Real backdrop blur via [dev.chrisbanes.haze] when a [HazeState] is supplied and reduced blur is off.
 * - Automatic hardware-composited frosted scrim fallback when [LocalReducedBlur] or `reducedBlur` is active.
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

/**
 * Returns a vertical translucent frosted scrim brush matching `LocalSkyPulseColors` tints.
 * Slightly denser when [reducedBlur] is true so legibility stays crisp without backdrop blur.
 */
@Composable
fun rememberAdaptiveGlassFill(reducedBlur: Boolean = LocalReducedBlur.current): Brush {
    val colors = SkyPulseTheme.colors
    return remember(colors, reducedBlur) {
        if (reducedBlur) {
            val top = if (colors.isDark) Color(0xDC1C1C21) else Color(0xECFFFFFF)
            val bottom = if (colors.isDark) Color(0xE8131317) else Color(0xE6F2F4F7)
            Brush.verticalGradient(listOf(top, bottom))
        } else {
            Brush.verticalGradient(listOf(colors.glassPillFillTop, colors.glassPillFillBottom))
        }
    }
}

/**
 * Modifier helper that applies real Haze backdrop blur when [hazeState] and [hazeStyle] are
 * available and [reducedBlur] is false; otherwise falls back cleanly to a hardware-composited
 * translucent frosted scrim with zero offscreen blur passes.
 */
fun Modifier.adaptiveFrostedSurface(
    shape: Shape,
    fallbackFill: Brush,
    hazeState: HazeState? = null,
    hazeStyle: HazeStyle? = null,
    reducedBlur: Boolean = false,
    blurOverlayColor: Color = Color.Transparent
): Modifier = clip(shape).let { clipped ->
    if (hazeState != null && hazeStyle != null && !reducedBlur) {
        clipped
            .hazeEffect(state = hazeState, style = hazeStyle)
            .let { if (blurOverlayColor.alpha > 0f) it.background(blurOverlayColor, shape) else it }
    } else {
        clipped.background(fallbackFill, shape)
    }
}

@Composable
fun LiquidGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    reducedBlur: Boolean = LocalReducedBlur.current,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = SkyPulseTheme.colors
    val glassFill = rememberAdaptiveGlassFill(reducedBlur = reducedBlur)
    val glassBorder = remember(colors) {
        Brush.verticalGradient(listOf(colors.glassPillBorderTop, colors.glassPillBorderBottom))
    }
    val useBlur = hazeState != null && !reducedBlur
    val hazeStyle = if (useBlur) rememberGlassHazeStyle() else null

    Surface(
        color = Color.Transparent,
        shape = shape,
        border = BorderStroke(1.dp, glassBorder),
        shadowElevation = 0.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.adaptiveFrostedSurface(
                shape = shape,
                fallbackFill = glassFill,
                hazeState = hazeState,
                hazeStyle = hazeStyle,
                reducedBlur = reducedBlur,
                blurOverlayColor = if (colors.isDark) Color(0x2818181E) else Color(0x38FFFFFF)
            ),
            content = content
        )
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
    hazeState: HazeState? = null,
    reducedBlur: Boolean = LocalReducedBlur.current
) {
    val colors = SkyPulseTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val glassFill = rememberAdaptiveGlassFill(reducedBlur = reducedBlur)
    val glassBorder = remember(colors) {
        Brush.verticalGradient(listOf(colors.glassPillBorderTop, colors.glassPillBorderBottom))
    }
    val useBlur = hazeState != null && !reducedBlur
    val hazeStyle = if (useBlur) rememberGlassHazeStyle() else null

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
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .adaptiveFrostedSurface(
                    shape = CircleShape,
                    fallbackFill = glassFill,
                    hazeState = hazeState,
                    hazeStyle = hazeStyle,
                    reducedBlur = reducedBlur,
                    blurOverlayColor = if (colors.isDark) Color(0x2818181E) else Color(0x38FFFFFF)
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.textPrimary,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Reusable frosted card container with 1dp hairline border that automatically drops
 * backdrop blur in favor of a translucent scrim when [reducedBlur] is active.
 */
@Composable
fun AdaptiveFrostedCard(
    shape: Shape = RoundedCornerShape(LocalDisplayCornerRadii.current.cardCornerRadius),
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    reducedBlur: Boolean = LocalReducedBlur.current,
    borderColor: Color = SkyPulseTheme.colors.cardBorder,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = SkyPulseTheme.colors
    val fallbackFill = rememberAdaptiveGlassFill(reducedBlur = reducedBlur)
    val hazeStyle = if (hazeState != null && !reducedBlur) rememberGlassHazeStyle() else null

    Surface(
        color = Color.Transparent,
        shape = shape,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.adaptiveFrostedSurface(
                shape = shape,
                fallbackFill = fallbackFill,
                hazeState = hazeState,
                hazeStyle = hazeStyle,
                reducedBlur = reducedBlur,
                blurOverlayColor = if (colors.isDark) Color(0x2218181E) else Color(0x2EFFFFFF)
            ),
            content = content
        )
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

/**
 * Compact status/metadata pill styled strictly with `LocalSkyPulseColors`.
 */
@Composable
fun SkyPulseBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = SkyPulseTheme.colors.cardElevated,
    contentColor: Color = SkyPulseTheme.colors.textPrimary,
    borderColor: Color? = SkyPulseTheme.colors.cardBorder
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        border = borderColor?.let { BorderStroke(1.dp, it) },
        modifier = modifier
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Shared airport lookup chip displaying bold IATA code and optional city label.
 */
@Composable
fun AirportCodeChip(
    iata: String,
    modifier: Modifier = Modifier,
    city: String? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = SkyPulseTheme.colors
    val container = if (selected) colors.inverseSurface else colors.cardElevated
    val primary = if (selected) colors.inverseOnSurface else colors.textPrimary
    val secondary = if (selected) colors.inverseOnSurface.copy(alpha = 0.78f) else colors.textSecondary
    val border = if (selected) null else BorderStroke(1.dp, colors.cardBorder)

    val chipContent: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = iata.uppercase(Locale.ENGLISH),
                color = primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (!city.isNullOrBlank()) {
                Text(
                    text = city,
                    color = secondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            color = container,
            shape = RoundedCornerShape(10.dp),
            border = border,
            modifier = modifier
        ) { chipContent() }
    } else {
        Surface(
            color = container,
            shape = RoundedCornerShape(10.dp),
            border = border,
            modifier = modifier
        ) { chipContent() }
    }
}

/**
 * High-contrast monochrome primary action button matching SkyPulse's Light/Dark visual system.
 */
@Composable
fun SkyPulsePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val colors = SkyPulseTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.inverseSurface,
            contentColor = colors.inverseOnSurface,
            disabledContainerColor = colors.cardElevated,
            disabledContentColor = colors.textMuted
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        modifier = modifier.bouncyPress(interaction, pressedScale = 0.97f)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Reusable flight date selector combining quick chips (`Today`, `Tomorrow`, `+2d`) with a
 * prominent `Pick Date` pill that opens a theme-matched Material 3 calendar [DatePickerDialog]
 * supporting any past or future date with zero theme clash.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlightDateSelector(
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    today: LocalDate = LocalDate.now()
) {
    val colors = SkyPulseTheme.colors
    var showPicker by remember { mutableStateOf(false) }

    val quickOptions = remember(today) {
        listOf(
            "Today" to today,
            "Tomorrow" to today.plusDays(1),
            "+2d" to today.plusDays(2)
        )
    }
    val isCustomDate = quickOptions.none { it.second == selectedDate }

    Column(modifier = modifier.fillMaxWidth()) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            quickOptions.forEach { (chipLabel, date) ->
                val isSelected = selectedDate == date
                val bg by animateColorAsState(
                    targetValue = if (isSelected) colors.inverseSurface else colors.cardElevated,
                    animationSpec = SkyPulseMotion.effectSpring(),
                    label = "date_chip_bg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) colors.inverseOnSurface else colors.textPrimary,
                    animationSpec = SkyPulseMotion.effectSpring(),
                    label = "date_chip_fg"
                )
                Surface(
                    onClick = { onDateSelected(date) },
                    color = bg,
                    shape = RoundedCornerShape(10.dp),
                    border = if (isSelected) null else BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Text(
                        text = chipLabel,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            // Prominent Pick Date pill (displays selected custom date when outside quick chips)
            val pickBg by animateColorAsState(
                targetValue = if (isCustomDate) colors.inverseSurface else colors.cardSurface,
                animationSpec = SkyPulseMotion.effectSpring(),
                label = "pick_date_bg"
            )
            val pickFg by animateColorAsState(
                targetValue = if (isCustomDate) colors.inverseOnSurface else colors.textPrimary,
                animationSpec = SkyPulseMotion.effectSpring(),
                label = "pick_date_fg"
            )
            Surface(
                onClick = { showPicker = true },
                color = pickBg,
                shape = RoundedCornerShape(10.dp),
                border = if (isCustomDate) null else BorderStroke(1.dp, colors.textPrimary.copy(alpha = 0.24f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = "Pick date",
                        tint = pickFg,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isCustomDate) SkyPulseFormatters.formatShortDate(selectedDate) else "Pick Date",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pickFg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }

    if (showPicker) {
        val initialUtcMillis = remember(selectedDate) {
            selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        val pickerColors = DatePickerDefaults.colors(
            containerColor = colors.sheetBackground,
            titleContentColor = colors.textSecondary,
            headlineContentColor = colors.textPrimary,
            weekdayContentColor = colors.textSecondary,
            subheadContentColor = colors.textPrimary,
            yearContentColor = colors.textPrimary,
            currentYearContentColor = colors.cyan,
            selectedYearContentColor = colors.inverseOnSurface,
            selectedYearContainerColor = colors.inverseSurface,
            dayContentColor = colors.textPrimary,
            disabledDayContentColor = colors.textMuted,
            selectedDayContentColor = colors.inverseOnSurface,
            selectedDayContainerColor = colors.inverseSurface,
            todayContentColor = colors.cyan,
            todayDateBorderColor = colors.cyan,
            dayInSelectionRangeContentColor = colors.textPrimary,
            dayInSelectionRangeContainerColor = colors.cardElevated,
            dividerColor = colors.cardBorder,
            navigationContentColor = colors.textPrimary,
            dateTextFieldColors = skyPulseTextFieldColors()
        )

        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            val picked = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
                            onDateSelected(picked)
                        }
                        showPicker = false
                    }
                ) {
                    Text(
                        text = "Select",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(text = "Cancel", color = colors.textSecondary)
                }
            },
            colors = pickerColors,
            shape = RoundedCornerShape(24.dp)
        ) {
            DatePicker(
                state = datePickerState,
                colors = pickerColors,
                showModeToggle = true
            )
        }
    }
}

@Preview(name = "FlightDateSelector - Light")
@Composable
private fun FlightDateSelectorLightPreview() {
    SkyPulseTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = SkyPulseTheme.colors.sheetBackground) {
            FlightDateSelector(
                selectedDate = LocalDate.of(2026, 12, 21),
                onDateSelected = {},
                today = LocalDate.of(2026, 12, 21),
                label = "Departure date",
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(name = "FlightDateSelector - Dark Custom Date")
@Composable
private fun FlightDateSelectorDarkCustomPreview() {
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        Surface(color = SkyPulseTheme.colors.sheetBackground) {
            FlightDateSelector(
                selectedDate = LocalDate.of(2027, 1, 14),
                onDateSelected = {},
                today = LocalDate.of(2026, 12, 21),
                label = "Departure date",
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
