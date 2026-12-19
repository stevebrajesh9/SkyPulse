package com.skypulse.flighttracker.ui.components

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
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
