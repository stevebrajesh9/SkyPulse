package com.skypulse.flighttracker.feature.settings.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.ThemeMode
import com.skypulse.flighttracker.ui.design.controls.SegmentedPillSelector
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme

@Composable
internal fun AppearanceSettingsSection(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onSetReducedBlur: (Boolean) -> Unit,
    onSetSimplerAnimations: (Boolean) -> Unit,
    onSetBatterySaver: (Boolean) -> Unit
) {
    val colors = SkyPulseTheme.colors
    SettingsSectionBlock("APPEARANCE & PERFORMANCE") {
        SettingsCard {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Theme",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                SegmentedPillSelector(
                    items = ThemeMode.entries,
                    selected = settings.themeMode,
                    labelFor = { it.label },
                    onSelect = { mode ->
                        if (mode != settings.themeMode) {
                            onUpdateSettings(settings.copy(themeMode = mode))
                        }
                    },
                    height = 34.dp
                )
            }

            SettingsRowDivider()

            SettingsToggleRow(
                title = "Metric Units (km)",
                subtitle = "Switch off for imperial miles",
                checked = settings.useMetricUnits,
                onCheckedChange = { onUpdateSettings(settings.copy(useMetricUnits = it)) }
            )

            SettingsRowDivider()

            SettingsToggleRow(
                title = "24-Hour Clock",
                subtitle = "Airline standard 24h time (switch off for 12h AM/PM)",
                checked = settings.use24HourClock,
                onCheckedChange = { onUpdateSettings(settings.copy(use24HourClock = it)) }
            )

            SettingsRowDivider()

            SettingsToggleRow(
                title = "Reduce Glass Blur",
                subtitle = "Uses solid cards instead of frosted glass for smoother scrolling.",
                checked = settings.reducedBlur,
                onCheckedChange = onSetReducedBlur
            )

            SettingsRowDivider()

            SettingsToggleRow(
                title = "Simpler Animations",
                subtitle = "Skips the launch animation and makes screen transitions quicker.",
                checked = settings.simplerAnimations,
                onCheckedChange = onSetSimplerAnimations
            )

            SettingsRowDivider()

            SettingsToggleRow(
                title = "Battery Saver",
                subtitle = "Slows live map motion and live refreshes to save battery.",
                checked = settings.batterySaver,
                onCheckedChange = onSetBatterySaver
            )
        }
    }
}
