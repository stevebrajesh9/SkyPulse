package com.skypulse.flighttracker.feature.settings.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.AppLanguageManager
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.ThemeMode
import com.skypulse.flighttracker.ui.design.controls.SegmentedPillSelector
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme

@Composable
internal fun AppearanceSettingsSection(
    settings: AppSettings,
    selectedLanguageTag: String?,
    onOpenLanguagePicker: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onSetReducedBlur: (Boolean) -> Unit,
    onSetSimplerAnimations: (Boolean) -> Unit,
    onSetBatterySaver: (Boolean) -> Unit
) {
    val colors = SkyPulseTheme.colors
    val themeLabels = ThemeMode.entries.associateWith { stringResource(it.labelRes()) }
    val activeLanguageLabel = AppLanguageManager.supportedLanguages
        .firstOrNull { it.tag == selectedLanguageTag }
        ?.nativeName
        ?: stringResource(R.string.language_system_default)

    SettingsSectionBlock(stringResource(R.string.settings_section_appearance)) {
        SettingsCard {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_theme_title),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                SegmentedPillSelector(
                    items = ThemeMode.entries,
                    selected = settings.themeMode,
                    labelFor = { themeLabels[it] ?: it.label },
                    onSelect = { mode ->
                        if (mode != settings.themeMode) {
                            onUpdateSettings(settings.copy(themeMode = mode))
                        }
                    },
                    height = 34.dp
                )
            }

            SettingsRowDivider()

            SettingsDisclosureRow(
                title = stringResource(R.string.settings_language_title),
                subtitle = stringResource(R.string.settings_language_picker_subtitle),
                trailingText = activeLanguageLabel,
                onClick = onOpenLanguagePicker
            )

            SettingsRowDivider()

            SettingsToggleRow(
                title = stringResource(R.string.settings_metric_title),
                subtitle = stringResource(R.string.settings_metric_subtitle),
                checked = settings.useMetricUnits,
                onCheckedChange = { onUpdateSettings(settings.copy(useMetricUnits = it)) }
            )

            SettingsRowDivider()

            SettingsToggleRow(
                title = stringResource(R.string.settings_24h_title),
                subtitle = stringResource(R.string.settings_24h_subtitle),
                checked = settings.use24HourClock,
                onCheckedChange = { onUpdateSettings(settings.copy(use24HourClock = it)) }
            )

            SettingsRowDivider()

            SettingsToggleRow(
                title = stringResource(R.string.settings_reduce_blur_title),
                subtitle = stringResource(R.string.settings_reduce_blur_subtitle),
                checked = settings.reducedBlur,
                onCheckedChange = onSetReducedBlur
            )

            SettingsRowDivider()

            SettingsToggleRow(
                title = stringResource(R.string.settings_simpler_anim_title),
                subtitle = stringResource(R.string.settings_simpler_anim_subtitle),
                checked = settings.simplerAnimations,
                onCheckedChange = onSetSimplerAnimations
            )

            SettingsRowDivider()

            SettingsToggleRow(
                title = stringResource(R.string.settings_battery_saver_title),
                subtitle = stringResource(R.string.settings_battery_saver_subtitle),
                checked = settings.batterySaver,
                onCheckedChange = onSetBatterySaver
            )
        }
    }
}
