package com.skypulse.flighttracker.feature.addflight.sheet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlightLand
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.telemetry.providers.FlightSearchCandidate
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress

@Composable
internal fun FlightSearchResultCard(
    candidate: FlightSearchCandidate,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val durH = candidate.durationMinutes / 60
    val durM = candidate.durationMinutes % 60
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        color = colors.cardSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .bouncyPress(interaction, pressedScale = 0.97f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Flighty duration column
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(56.dp)
            ) {
                Text(
                    text = if (durH > 0) "${durH}h" else "${durM}m",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                if (durH > 0) {
                    Text(
                        text = "${durM}m",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${candidate.flightNumber} • ${candidate.airlineName}",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = candidate.statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (candidate.delayMinutes > 10 || candidate.statusLabel == "Cancelled") colors.rose else colors.emerald
                    )
                }
                Text(
                    text = "${candidate.origin.iata} to ${candidate.destination.iata}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FlightTakeoff, contentDescription = null, tint = colors.emerald, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = candidate.departureLocal.format(TIME_24_FMT),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.emerald
                    )
                    candidate.arrivalLocal?.let { arr ->
                        Spacer(Modifier.width(14.dp))
                        Icon(Icons.Rounded.FlightLand, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = arr.format(TIME_24_FMT),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.cyan
                        )
                    }
                    if (candidate.gate.isNotBlank()) {
                        Spacer(Modifier.width(12.dp))
                        Text("Gate ${candidate.gate}", fontSize = 11.sp, color = colors.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuickActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        color = colors.cardSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .bouncyPress(interaction, pressedScale = 0.98f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                Text(subtitle, fontSize = 12.sp, color = colors.textSecondary)
            }
        }
    }
}

@Composable
internal fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.cyan)
        } else {
            Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            Text(subtitle, fontSize = 12.sp, color = colors.textSecondary)
        }
    }
}

@Composable
internal fun ConfirmedAirportPill(
    label: String,
    airport: Airport,
    onEdit: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Surface(
        onClick = onEdit,
        color = colors.cardElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier.height(54.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = airport.iata,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "$label selected",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = airport.city.ifBlank { airport.name },
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(colors.cardSurface)
                    .clickable(onClick = onClear)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear $label airport",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
internal fun AirportResultRow(
    airport: Airport,
    isExactMatch: Boolean = false,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    Surface(
        onClick = onClick,
        color = colors.cardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isExactMatch) 1.2.dp else 1.dp,
            color = if (isExactMatch) colors.textPrimary.copy(alpha = 0.55f) else colors.cardBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (isExactMatch) colors.inverseSurface else colors.cardElevated,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = airport.iata,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isExactMatch) colors.inverseOnSurface else colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isExactMatch) "${airport.iata} · ${airport.name}" else airport.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${airport.city}${if (airport.country.isNotBlank()) ", ${airport.country}" else ""} • ${airport.icao}",
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isExactMatch) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "TAP TO SELECT",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}
