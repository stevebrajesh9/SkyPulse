package com.skypulse.flighttracker.feature.passport.screen

import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.format.FlightFormatters

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.clock.LayoverInfo
import com.skypulse.flighttracker.core.model.clock.LayoverSeverity
import com.skypulse.flighttracker.core.model.flight.PassportStats
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.design.theme.rememberSkyPulseLayoutMetrics
import java.util.Locale

@Composable
internal fun PassportLayoverChip(
    layover: LayoverInfo,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val (bg, fg, border) = when (layover.severity) {
        LayoverSeverity.MISSED -> Triple(colors.rose.copy(alpha = 0.14f), colors.rose, colors.rose.copy(alpha = 0.42f))
        LayoverSeverity.TIGHT -> Triple(colors.amberDim, colors.amber, colors.amber.copy(alpha = 0.42f))
        LayoverSeverity.NORMAL -> Triple(colors.cardElevated, colors.textSecondary, colors.cardBorder)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.75.dp, border),
        modifier = modifier
    ) {
        Text(
            text = layover.label,
            style = TextStyle(fontFeatureSettings = "tnum"),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun AirportStampChip(code: String) {
    val colors = SkyPulseTheme.colors
    Surface(
        color = colors.cardElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.35f))
    ) {
        Text(
            text = code,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.emerald,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PassportFlightCard(
    flight: Flight,
    nowMs: Long,
    useMetricUnits: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val km = AirportDirectory.distanceKm(flight.origin, flight.destination)
    val distText = if (useMetricUnits) "${km.toInt()} km" else "${(km * 0.621371).toInt()} mi"
    val tag = FlightClock.passportTagFor(flight, nowMs)
    val rowInteraction = remember { MutableInteractionSource() }

    val (tagBg, tagFg) = when (tag.kind) {
        FlightClock.PassportTagKind.LANDED -> colors.emeraldDim to colors.emerald
        FlightClock.PassportTagKind.LIVE -> colors.amberDim to colors.amber
        FlightClock.PassportTagKind.CANCELLED -> colors.rose.copy(alpha = 0.16f) to colors.rose
        FlightClock.PassportTagKind.UPCOMING -> colors.cyanDim to colors.cyan
    }

    Surface(
        color = colors.cardSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
            .bouncyPress(rowInteraction, pressedScale = 0.98f)
            .combinedClickable(
                interactionSource = rowInteraction,
                indication = null,
                onClickLabel = stringResource(R.string.cd_open_flight),
                onLongClickLabel = stringResource(R.string.cd_trip_actions),
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 14.dp else 16.dp, vertical = if (compact) 12.dp else 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = FlightFormatters.routeLabel(flight.origin.iata, flight.destination.iata),
                        fontSize = if (compact) 16.sp else 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    Surface(
                        color = colors.cardElevated,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = flight.flightNumber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = tagBg,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.6.dp, tagFg.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = tag.label,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp,
                            color = tagFg,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${flight.airlineName} • ${flight.flightDate} • $distText",
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val detail = buildString {
                    if (flight.aircraftType.isNotBlank()) append("${flight.aircraftType} • ")
                    append(flight.sourceNote)
                }
                Text(
                    text = detail,
                    fontSize = 11.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_flight, flight.flightNumber),
                    tint = colors.textMuted
                )
            }
        }
    }
}
