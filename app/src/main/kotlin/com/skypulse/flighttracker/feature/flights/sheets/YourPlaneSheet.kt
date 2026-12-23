package com.skypulse.flighttracker.feature.flights.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.skypulse.flighttracker.core.directory.aircraft.AircraftSpecsDirectory
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import kotlin.math.roundToInt

/**
 * Tap-to-peek "Your Plane" sheet powered by Coil 3 (keyless ADSBdb aircraft photo + disk cache)
 * and the offline bundled `assets/aircraft_specs.json` directory.
 */
@Composable
fun YourPlaneSheet(
    flight: Flight,
    useMetricUnits: Boolean,
    onClose: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val spec = remember(flight.aircraftType) { AircraftSpecsDirectory.find(flight.aircraftType) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SheetHeader(
            title = "Your Plane",
            subtitle = "${flight.flightNumber} · ${flight.origin.iata} → ${flight.destination.iata}",
            onClose = onClose
        )

        // Photo Banner (Coil 3 with graceful offline fallback vector card)
        val photoUrl = flight.aircraftPhotoUrl?.takeIf { it.isNotBlank() }
        if (photoUrl != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SubcomposeAsyncImage(
                    model = photoUrl,
                    contentDescription = flight.displayAircraftLabel.ifBlank { "Aircraft photo" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(188.dp)
                        .clip(RoundedCornerShape(18.dp)),
                    loading = {
                        AircraftFallbackBanner(
                            label = flight.displayAircraftLabel.ifBlank { spec?.modelName ?: "Aircraft" }
                        )
                    },
                    error = {
                        AircraftFallbackBanner(
                            label = flight.displayAircraftLabel.ifBlank { spec?.modelName ?: "Aircraft" }
                        )
                    }
                )
                Text(
                    text = "Photo via ADSBdb",
                    fontSize = 11.sp,
                    color = colors.textMuted,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        } else {
            AircraftFallbackBanner(
                label = flight.displayAircraftLabel.ifBlank {
                    listOfNotNull(spec?.manufacturer, spec?.modelName).joinToString(" ").ifBlank { "Aircraft Details" }
                }
            )
        }

        // Body Type & Model Headline Card
        Surface(
            color = colors.cardSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = spec?.let { "${it.manufacturer} ${it.modelName}" }
                            ?: flight.displayAircraftLabel.ifBlank { flight.aircraftType.ifBlank { "Unknown Aircraft" } },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (spec != null) {
                        Surface(
                            color = colors.cyan.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = spec.bodyType,
                                color = colors.cyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                if (spec != null) {
                    Text(
                        text = spec.engines,
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
            }
        }

        // Offline Specs Grid
        val cruiseText = spec?.let {
            if (useMetricUnits) "${it.cruiseSpeedKmh} km/h"
            else "${(it.cruiseSpeedKmh * 0.539957).roundToInt()} kt"
        } ?: "—"
        val rangeText = spec?.let {
            if (useMetricUnits) "${"%,d".format(it.rangeKm)} km"
            else "${"%,d".format((it.rangeKm * 0.621371).roundToInt())} mi"
        } ?: "—"

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpecTile(label = "CRUISE SPEED", value = cruiseText, modifier = Modifier.weight(1f))
                SpecTile(label = "MAX RANGE", value = rangeText, modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpecTile(label = "CAPACITY", value = spec?.typicalSeats ?: "—", modifier = Modifier.weight(1f))
                SpecTile(
                    label = "FIRST FLIGHT",
                    value = spec?.firstFlightYear?.toString() ?: "—",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpecTile(
                    label = "REGISTRATION",
                    value = flight.displayRegistration.ifBlank { "—" },
                    modifier = Modifier.weight(1f)
                )
                SpecTile(
                    label = "ICAO24 HEX",
                    value = flight.icao24Hex?.uppercase() ?: "—",
                    modifier = Modifier.weight(1f)
                )
            }
            val operatorName = flight.aircraftOperator?.takeIf { it.isNotBlank() } ?: flight.airlineName
            if (operatorName.isNotBlank()) {
                SpecTile(label = "OPERATOR", value = operatorName, modifier = Modifier.fillMaxWidth())
            }
        }

        // Inbound Aircraft Status (when pre-departure & inbound delay or origin exists)
        if (!flight.isPast && (flight.inboundDelayMinutes != null || !flight.inboundOriginIata.isNullOrBlank())) {
            val delay = flight.inboundDelayMinutes ?: 0
            Surface(
                color = if (delay > 15) colors.amber.copy(alpha = 0.12f) else colors.emerald.copy(alpha = 0.12f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(
                    1.dp,
                    if (delay > 15) colors.amber.copy(alpha = 0.35f) else colors.emerald.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = if (delay > 15) colors.amber else colors.emerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Inbound Aircraft",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        val fromPart = flight.inboundOriginIata?.let { "from $it · " }.orEmpty()
                        val delayPart = if (delay > 0) "Running +${delay}m late" else "On time"
                        Text(
                            text = "$fromPart$delayPart",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AircraftFallbackBanner(label: String) {
    val colors = SkyPulseTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.cardElevated),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Flight,
                contentDescription = null,
                tint = colors.cyan,
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SpecTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Surface(
        color = colors.cardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = colors.textMuted
            )
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
