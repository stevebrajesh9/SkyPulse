package com.skypulse.flighttracker.feature.settings.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.app.LauncherIconSwitcher
import com.skypulse.flighttracker.core.config.AppLanguageManager
import com.skypulse.flighttracker.core.model.flight.AppIconStyle
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.ThemeMode
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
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
    val context = LocalContext.current
    val reducedMotion = LocalReducedMotion.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var iconChooserExpanded by rememberSaveable { mutableStateOf(false) }

    val themeLabels = ThemeMode.entries.associateWith { stringResource(it.labelRes()) }
    val activeLanguageLabel = AppLanguageManager.supportedLanguages
        .firstOrNull { it.tag == selectedLanguageTag }
        ?.nativeName
        ?: stringResource(R.string.language_system_default)
    val clockSummary = if (settings.use24HourClock) "24h" else "12h"
    val summaryText = "${themeLabels[settings.themeMode] ?: settings.themeMode.label} · $clockSummary"

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) snap() else SkyPulseMotion.snappySpring(),
        label = "appearance_chevron"
    )
    val iconChevronRotation by animateFloatAsState(
        targetValue = if (iconChooserExpanded) 180f else 0f,
        animationSpec = if (reducedMotion) snap() else SkyPulseMotion.snappySpring(),
        label = "app_icon_chevron"
    )

    SettingsSectionBlock(stringResource(R.string.settings_section_appearance)) {
        SettingsCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_theme_title),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (expanded) "Hide appearance & display options" else summaryText,
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = colors.textSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(if (reducedMotion) snap() else SkyPulseMotion.effectSpring()),
                exit = shrinkVertically(if (reducedMotion) snap() else SkyPulseMotion.effectSpring())
            ) {
                Column {
                    SettingsRowDivider()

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

                    // Collapsible App Icon chooser — stays closed by default even when Appearance expands.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { iconChooserExpanded = !iconChooserExpanded }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_app_icon_title),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (iconChooserExpanded) {
                                    stringResource(R.string.settings_app_icon_subtitle_open)
                                } else {
                                    stringResource(R.string.settings_app_icon_subtitle)
                                },
                                fontSize = 11.sp,
                                color = colors.textSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Image(
                            painter = painterResource(LauncherIconSwitcher.previewDrawableRes(settings.appIconStyle)),
                            contentDescription = stringResource(LauncherIconSwitcher.labelRes(settings.appIconStyle)),
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(LauncherIconSwitcher.labelRes(settings.appIconStyle)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (iconChooserExpanded) "Collapse" else "Expand",
                            tint = colors.textSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(iconChevronRotation)
                        )
                    }

                    AnimatedVisibility(
                        visible = iconChooserExpanded,
                        enter = expandVertically(if (reducedMotion) snap() else SkyPulseMotion.effectSpring()),
                        exit = shrinkVertically(if (reducedMotion) snap() else SkyPulseMotion.effectSpring())
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.cardElevated.copy(alpha = 0.45f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppIconStyle.entries.forEach { style ->
                                val isSelected = settings.appIconStyle == style
                                val borderColor = when {
                                    isSelected && style == AppIconStyle.RED_DOT -> colors.rose
                                    isSelected -> colors.textPrimary
                                    else -> colors.cardBorder
                                }
                                Surface(
                                    color = if (isSelected) colors.cardSurface else colors.cardSurface.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (style != settings.appIconStyle) {
                                                onUpdateSettings(settings.copy(appIconStyle = style))
                                                LauncherIconSwitcher.apply(context, style)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Image(
                                            painter = painterResource(LauncherIconSwitcher.previewDrawableRes(style)),
                                            contentDescription = stringResource(LauncherIconSwitcher.labelRes(style)),
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(LauncherIconSwitcher.labelRes(style)),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary
                                            )
                                            Text(
                                                text = stringResource(LauncherIconSwitcher.subtitleRes(style)),
                                                fontSize = 11.sp,
                                                color = colors.textSecondary,
                                                lineHeight = 14.sp
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            imageVector = if (isSelected) {
                                                Icons.Rounded.CheckCircle
                                            } else {
                                                Icons.Rounded.RadioButtonUnchecked
                                            },
                                            contentDescription = if (isSelected) stringResource(R.string.cd_selected) else null,
                                            tint = when {
                                                isSelected && style == AppIconStyle.RED_DOT -> colors.rose
                                                isSelected -> colors.textPrimary
                                                else -> colors.textMuted
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = stringResource(R.string.settings_app_icon_hint),
                                fontSize = 10.sp,
                                color = colors.textMuted,
                                lineHeight = 14.sp,
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                            )
                        }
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
                        title = "Extra Contrast",
                        subtitle = "Makes card edges and secondary labels clearer to read.",
                        checked = settings.extraContrast,
                        onCheckedChange = { onUpdateSettings(settings.copy(extraContrast = it)) }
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
                        title = stringResource(R.string.settings_haptics_title),
                        subtitle = stringResource(R.string.settings_haptics_subtitle),
                        checked = settings.hapticFeedback,
                        onCheckedChange = { onUpdateSettings(settings.copy(hapticFeedback = it)) }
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
    }
}
