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
import com.skypulse.flighttracker.ui.design.surface.SkyPulseFormatters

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
                        contentDescription = stringResource(R.string.cd_pick_date),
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
                        text = stringResource(R.string.action_select),
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(text = stringResource(R.string.action_cancel), color = colors.textSecondary)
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
