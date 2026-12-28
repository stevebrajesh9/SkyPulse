package com.skypulse.flighttracker.feature.importexport.share

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.ui.design.sheets.AppleSheetOverlay
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun ImportSharedFlightSheet(
    payload: SharedFlightPayload?,
    isDuplicate: Boolean,
    use24HourClock: Boolean = true,
    onConfirmAdd: (SharedFlightPayload) -> Unit,
    onOpenFractionChanged: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    var lastPayload by remember { mutableStateOf<SharedFlightPayload?>(null) }
    SideEffect { if (payload != null) lastPayload = payload }
    val target = payload ?: lastPayload
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH) }
    val timeFmt = remember(use24HourClock) {
        DateTimeFormatter.ofPattern(if (use24HourClock) "HH:mm" else "h:mm a", Locale.ENGLISH)
    }

    AppleSheetOverlay(
        visible = payload != null,
        onDismiss = onDismiss,
        onOpenFractionChanged = onOpenFractionChanged,
        heightFraction = 0.56f
    ) { requestClose ->
        SheetHeader(
            title = stringResource(R.string.import_shared_title),
            subtitle = stringResource(R.string.import_shared_sub),
            onClose = requestClose
        )
        if (target != null) {
            val depZone = remember(target.orgTz) {
                runCatching { ZoneId.of(target.orgTz) }.getOrDefault(ZoneId.systemDefault())
            }
            val arrZone = remember(target.dstTz) {
                runCatching { ZoneId.of(target.dstTz) }.getOrDefault(depZone)
            }
            val depZdt = remember(target.departureEpochMs, depZone) {
                Instant.ofEpochMilli(target.departureEpochMs).atZone(depZone)
            }
            val arrZdt = remember(target.arrivalEpochMs, arrZone) {
                Instant.ofEpochMilli(target.arrivalEpochMs).atZone(arrZone)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isDuplicate) {
                    Surface(
                        color = colors.cyanDim,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Matches saved flight · Will update",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.cyan
                            )
                        }
                    }
                }

                Surface(
                    color = colors.cardSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = target.flightNumber,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = target.airlineName,
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${target.originIata} → ${target.destinationIata}",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary
                        )
                        if (target.orgCity.isNotBlank() || target.dstCity.isNotBlank()) {
                            Text(
                                text = "${target.orgCity.ifBlank { target.originIata }} to ${target.dstCity.ifBlank { target.destinationIata }}",
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = "${depZdt.format(dateFmt)} • ${depZdt.format(timeFmt)} → ${arrZdt.format(timeFmt)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary
                        )
                        val extras = buildList {
                            if (target.terminal.isNotBlank()) add("Term ${target.terminal}")
                            if (target.gate.isNotBlank()) add("Gate ${target.gate}")
                            if (target.aircraftType.isNotBlank()) add(target.aircraftType)
                            if (target.seat.isNotBlank()) add("Seat ${target.seat}")
                            if (target.bookingRef.isNotBlank()) add("PNR ${target.bookingRef}")
                        }.joinToString(" • ")
                        if (extras.isNotBlank()) {
                            Text(extras, fontSize = 11.sp, color = colors.textMuted)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = requestClose,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.weight(0.9f).height(48.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel), fontSize = 14.sp, color = colors.textSecondary)
                    }
                    Button(
                        onClick = { onConfirmAdd(target) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.inverseSurface,
                            contentColor = colors.inverseOnSurface
                        ),
                        modifier = Modifier.weight(1.3f).height(48.dp)
                    ) {
                        Text(
                            text = if (isDuplicate) "Update Existing" else "Add to My Flights",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
