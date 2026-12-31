package com.skypulse.flighttracker.feature.flights.sheets

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirlineSeatReclineNormal
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.skypulse.flighttracker.core.directory.aircraft.AircraftSpecsDirectory
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.ui.animation.specs.LocalBatterySaver
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import kotlin.math.roundToInt

/**
 * Tap-to-peek "Your Plane" dossier powered by zero-wait preloaded Coil 3 ADSBdb aircraft photos
 * and the offline bundled `assets/aircraft_specs.json` directory.
 */
@Composable
fun YourPlaneSheet(
    flight: Flight,
    useMetricUnits: Boolean,
    onClose: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val context = LocalContext.current
    var specsLoaded by remember { mutableStateOf(AircraftSpecsDirectory.isLoaded) }
    LaunchedEffect(Unit) {
        if (!specsLoaded) {
            withContext(Dispatchers.IO) { AircraftSpecsDirectory.loadFromAssets(context) }
            specsLoaded = AircraftSpecsDirectory.isLoaded
        }
    }
    val spec = remember(flight.aircraftType, specsLoaded) { AircraftSpecsDirectory.find(flight.aircraftType) }
    val scrollState = rememberScrollState()
    val modelHeadline = remember(spec, flight.displayAircraftLabel, flight.aircraftType) {
        spec?.let { "${it.manufacturer} ${it.modelName}" }
            ?: flight.displayAircraftLabel.ifBlank { flight.aircraftType.ifBlank { "Aircraft Details" } }
    }
    val operatorName = flight.aircraftOperator?.takeIf { it.isNotBlank() } ?: flight.airlineName
    val registration = flight.displayRegistration.trim()
    val photoUrl = flight.aircraftPhotoUrl?.trim()?.takeIf { it.isNotEmpty() }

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

        // Framed Hero Aircraft Photo Card (or Blueprint Aviation Fallback)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.cardSurface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (photoUrl != null) {
                        val cacheKey = remember(photoUrl) { AircraftPhotoPreloadTracker.memoryCacheKey(photoUrl) }
                        val imageRequest = remember(photoUrl, cacheKey, context) {
                            ImageRequest.Builder(context)
                                .data(photoUrl)
                                .memoryCacheKey(cacheKey)
                                .diskCacheKey(cacheKey)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .build()
                        }
                        SubcomposeAsyncImage(
                            model = imageRequest,
                            contentDescription = modelHeadline,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = {
                                AircraftBlueprintCanvas(accent = colors.cyan)
                            },
                            error = {
                                AircraftBlueprintCanvas(accent = colors.cyan)
                            }
                        )
                    } else {
                        AircraftBlueprintCanvas(accent = colors.cyan)
                    }

                    // Soft bottom gradient scrim for legible overlay headline
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to Color.Black.copy(alpha = 0.20f),
                                    0.42f to Color.Transparent,
                                    0.72f to Color.Black.copy(alpha = 0.52f),
                                    1.0f to Color.Black.copy(alpha = 0.84f)
                                )
                            )
                    )

                    // Floating top pills: Registration / Tail & Airline
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (registration.isNotBlank()) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.62f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                            ) {
                                Text(
                                    text = registration.uppercase(),
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }

                        if (operatorName.isNotBlank()) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.56f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
                            ) {
                                Text(
                                    text = operatorName,
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Bottom aircraft type headline + engine specs
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = modelHeadline,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitleLine = listOfNotNull(
                            spec?.engines?.takeIf { it.isNotBlank() },
                            spec?.firstFlightYear?.let { "First flight $it" }
                        ).joinToString(" · ")
                        if (subtitleLine.isNotBlank()) {
                            Text(
                                text = subtitleLine,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            if (photoUrl != null) {
                Text(
                    text = "Photo via ADSBdb · cached locally",
                    fontSize = 11.sp,
                    color = colors.textMuted,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }
        }

        // Visual 2x2 Spec Grid with proportional meter bars
        val cruiseText = spec?.let {
            if (useMetricUnits) "${it.cruiseSpeedKmh} km/h"
            else "${(it.cruiseSpeedKmh * 0.539957).roundToInt()} kt"
        } ?: "—"
        val rangeText = spec?.let {
            if (useMetricUnits) "${"%,d".format(it.rangeKm)} km"
            else "${"%,d".format((it.rangeKm * 0.621371).roundToInt())} mi"
        } ?: "—"

        val speedRatio = spec?.let { (it.cruiseSpeedKmh / 1_000f).coerceIn(0.15f, 1f) } ?: 0f
        val rangeRatio = spec?.let { (it.rangeKm / 17_500f).coerceIn(0.12f, 1f) } ?: 0f
        val capacityRatio = spec?.let { parseMaxCapacityRatio(it.typicalSeats) } ?: 0f
        val bodyRatio = spec?.let { bodyClassRatio(it.bodyType) } ?: 0f

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VisualSpecCard(
                    icon = Icons.Rounded.Speed,
                    accent = colors.cyan,
                    label = "CRUISE SPEED",
                    value = cruiseText,
                    meterRatio = speedRatio,
                    modifier = Modifier.weight(1f)
                )
                VisualSpecCard(
                    icon = Icons.Rounded.Public,
                    accent = colors.emerald,
                    label = "MAX RANGE",
                    value = rangeText,
                    meterRatio = rangeRatio,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VisualSpecCard(
                    icon = Icons.Rounded.AirlineSeatReclineNormal,
                    accent = colors.violet,
                    label = "TYPICAL CAPACITY",
                    value = spec?.typicalSeats ?: "—",
                    meterRatio = capacityRatio,
                    modifier = Modifier.weight(1f)
                )
                VisualSpecCard(
                    icon = Icons.Rounded.Category,
                    accent = colors.amber,
                    label = "BODY CLASS",
                    value = spec?.bodyType ?: "—",
                    meterRatio = bodyRatio,
                    modifier = Modifier.weight(1f)
                )
            }

            // Compact Airframe Telemetry Strip
            Surface(
                color = colors.cardSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AirframeMetaCell(
                        label = "REGISTRATION",
                        value = registration.ifBlank { "—" },
                        modifier = Modifier.weight(1f)
                    )
                    AirframeMetaCell(
                        label = "ICAO24 HEX",
                        value = flight.icao24Hex?.uppercase() ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    AirframeMetaCell(
                        label = "TYPE CODE",
                        value = spec?.icao ?: flight.aircraftType.ifBlank { "—" },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Inbound Aircraft Card with subtle live radar pulse dot
        if (!flight.isPast && (flight.inboundDelayMinutes != null || !flight.inboundOriginIata.isNullOrBlank())) {
            val delay = flight.inboundDelayMinutes ?: 0
            val tight = delay > 15
            val statusColor = if (tight) colors.amber else colors.emerald
            InboundAircraftPulseCard(
                originIata = flight.inboundOriginIata,
                delayMinutes = delay,
                statusColor = statusColor
            )
        }
    }
}

private fun parseMaxCapacityRatio(typicalSeats: String): Float {
    val nums = Regex("\\d+").findAll(typicalSeats).mapNotNull { it.value.toIntOrNull() }.toList()
    val maxSeats = nums.maxOrNull() ?: return 0f
    return (maxSeats / 550f).coerceIn(0.15f, 1f)
}

private fun bodyClassRatio(bodyType: String): Float = when {
    bodyType.contains("wide", ignoreCase = true) -> 0.92f
    bodyType.contains("narrow", ignoreCase = true) -> 0.58f
    bodyType.contains("regional", ignoreCase = true) -> 0.34f
    else -> 0.50f
}

@Composable
private fun AircraftBlueprintCanvas(accent: Color) {
    val colors = SkyPulseTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    if (colors.isDark) {
                        listOf(Color(0xFF0A1422), Color(0xFF101826), Color(0xFF0B0E14))
                    } else {
                        listOf(Color(0xFF1B2B44), Color(0xFF233856), Color(0xFF162336))
                    }
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val gridStep = 26.dp.toPx()
            val gridColor = Color.White.copy(alpha = 0.06f)
            var x = 0f
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += gridStep
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += gridStep
            }
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            drawCircle(
                color = accent.copy(alpha = 0.24f),
                radius = size.minDimension * 0.34f,
                center = Offset(size.width * 0.5f, size.height * 0.44f),
                style = Stroke(width = 1.2.dp.toPx(), pathEffect = dash)
            )
            drawCircle(
                color = accent.copy(alpha = 0.14f),
                radius = size.minDimension * 0.50f,
                center = Offset(size.width * 0.5f, size.height * 0.44f),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Icon(
            imageVector = Icons.Rounded.Flight,
            contentDescription = null,
            tint = accent.copy(alpha = 0.90f),
            modifier = Modifier
                .padding(bottom = 18.dp)
                .size(48.dp)
        )
    }
}

@Composable
private fun VisualSpecCard(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    meterRatio: Float,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Surface(
        color = colors.cardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.15f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = label,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.progressTrack)
            ) {
                if (meterRatio > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(meterRatio)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(accent)
                    )
                }
            }
        }
    }
}

@Composable
private fun AirframeMetaCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = colors.textMuted,
            maxLines = 1
        )
        Text(
            text = value,
            style = TextStyle(fontFeatureSettings = "tnum"),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InboundAircraftPulseCard(
    originIata: String?,
    delayMinutes: Int,
    statusColor: Color
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val batterySaver = LocalBatterySaver.current
    val animatePulse = !reducedMotion && !batterySaver

    val pulsePhase = if (animatePulse) {
        val transition = rememberInfiniteTransition(label = "inbound_radar_pulse")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "inbound_pulse_phase"
        )
        p
    } else 0.4f

    Surface(
        color = statusColor.copy(alpha = 0.12f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(22.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (animatePulse) {
                        drawCircle(
                            color = statusColor.copy(alpha = (1f - pulsePhase) * 0.45f),
                            radius = size.minDimension * (0.24f + 0.26f * pulsePhase)
                        )
                    } else {
                        drawCircle(
                            color = statusColor.copy(alpha = 0.22f),
                            radius = size.minDimension * 0.42f
                        )
                    }
                    drawCircle(
                        color = statusColor,
                        radius = 4.dp.toPx()
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (delayMinutes > 15) "Inbound Aircraft · Tight Turnaround" else "Inbound Aircraft · On Schedule",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                val fromPart = originIata?.let { "Arriving from $it · " }.orEmpty()
                val delayPart = if (delayMinutes > 0) "Running +${delayMinutes}m late" else "Tracking on time"
                Text(
                    text = "$fromPart$delayPart",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}
