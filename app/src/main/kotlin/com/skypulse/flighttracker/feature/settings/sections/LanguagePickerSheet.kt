package com.skypulse.flighttracker.feature.settings.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.AppLanguageManager
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.sheets.AppleSheetOverlay
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme

/**
 * Apple-style sheet picker for choosing System Default or one of the 9 supported app languages
 * displayed in their native autonyms. Uses Android 14+ [AppLanguageManager] with zero manual
 * `activity.recreate()` calls.
 */
@Composable
internal fun LanguagePickerSheet(
    visible: Boolean,
    selectedTag: String?,
    onDismiss: () -> Unit,
    onSelectLanguage: (String?) -> Unit
) {
    AppleSheetOverlay(
        visible = visible,
        onDismiss = onDismiss,
        heightFraction = 0.72f
    ) { requestClose ->
        LanguagePickerSheetContent(
            selectedTag = selectedTag,
            onClose = requestClose,
            onSelectLanguage = { tag ->
                requestClose()
                onSelectLanguage(tag)
            }
        )
    }
}

@Composable
private fun LanguagePickerSheetContent(
    selectedTag: String?,
    onClose: () -> Unit,
    onSelectLanguage: (String?) -> Unit
) {
    val colors = SkyPulseTheme.colors
    val scrollState = rememberScrollState()
    val systemDefaultLabel = stringResource(R.string.language_system_default)
    val systemDefaultSubtitle = stringResource(R.string.language_system_default_subtitle)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.sheetBackground)
            .navigationBarsPadding()
    ) {
        SheetHeader(
            title = stringResource(R.string.settings_language_title),
            subtitle = stringResource(R.string.settings_language_picker_subtitle),
            onClose = onClose
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsCard {
                LanguageOptionRow(
                    title = systemDefaultLabel,
                    subtitle = systemDefaultSubtitle,
                    selected = selectedTag == null,
                    onClick = {
                        if (selectedTag != null) {
                            onSelectLanguage(null)
                        } else {
                            onClose()
                        }
                    }
                )
            }

            SettingsCard {
                AppLanguageManager.supportedLanguages.forEachIndexed { index, option ->
                    if (index > 0) SettingsRowDivider()
                    LanguageOptionRow(
                        title = option.nativeName,
                        subtitle = null,
                        selected = selectedTag == option.tag,
                        onClick = {
                            if (selectedTag != option.tag) {
                                onSelectLanguage(option.tag)
                            } else {
                                onClose()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageOptionRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) colors.emerald else colors.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = stringResource(R.string.cd_selected),
                tint = colors.emerald,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
