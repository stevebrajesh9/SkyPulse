package com.skypulse.flighttracker.ui.design.controls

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
import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.ThemeMode
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedBlur
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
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
import com.skypulse.flighttracker.ui.design.theme.LocalSkyPulseColors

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
                            contentDescription = stringResource(R.string.cd_back),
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
                        contentDescription = stringResource(R.string.cd_close),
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
                    fontSize = if (items.size >= 4) 11.sp else 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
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
