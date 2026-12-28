package com.skypulse.flighttracker.feature.settings.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme

@Composable
internal fun DataBackupSettingsSection(
    flightCount: Int,
    exportExpanded: Boolean,
    expandEnter: EnterTransition,
    expandExit: ExitTransition,
    onToggleExportExpanded: () -> Unit,
    onLaunchSaveCsv: () -> Unit,
    onShareCsvBackup: () -> Unit,
    onOpenImportSync: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    SettingsSectionBlock(stringResource(R.string.settings_section_data)) {
        SettingsCard {
            SettingsDisclosureRow(
                title = stringResource(R.string.settings_export_csv_title),
                subtitle = if (flightCount > 0) {
                    stringResource(R.string.settings_export_csv_sub_ready)
                } else {
                    stringResource(R.string.settings_export_csv_sub_empty)
                },
                trailingText = when (flightCount) {
                    0 -> stringResource(R.string.status_empty)
                    1 -> stringResource(R.string.settings_flight_count_one, flightCount)
                    else -> stringResource(R.string.settings_flight_count_many, flightCount)
                },
                expanded = exportExpanded,
                onClick = { if (flightCount > 0) onToggleExportExpanded() }
            )

            AnimatedVisibility(
                visible = exportExpanded && flightCount > 0,
                enter = expandEnter,
                exit = expandExit
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.cardElevated.copy(alpha = 0.45f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onLaunchSaveCsv,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.inverseSurface,
                            contentColor = colors.inverseOnSurface
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(stringResource(R.string.action_save_csv), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = onShareCsvBackup,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).height(36.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(stringResource(R.string.action_share_csv), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1)
                    }
                }
            }

            SettingsRowDivider()

            SettingsDisclosureRow(
                title = stringResource(R.string.settings_import_sync_title),
                subtitle = stringResource(R.string.settings_import_sync_sub),
                onClick = onOpenImportSync
            )
        }
    }
}
