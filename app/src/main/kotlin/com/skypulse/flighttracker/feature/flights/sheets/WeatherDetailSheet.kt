package com.skypulse.flighttracker.feature.flights.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import java.time.Instant

/**
 * Tap-to-expand full airport METAR weather sheet sourced 100% keyless from NOAA/FAA AviationWeather.gov,
 * with a pure-Compose atmospheric Canvas hero, live wind compass, visibility/ceiling tiles, and smooth
 * collapsible raw METAR.
 */
@Composable
fun WeatherDetailSheet(
    airport: Airport,
    weather: AirportWeather?,
    useMetricUnits: Boolean,
    use24HourClock: Boolean,
    nowMs: Long,
    onClose: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    var rawExpanded by remember { mutableStateOf(false) }

    val localTime = remember(nowMs, airport.zoneId, use24HourClock) {
        FlightClock.formatTime(nowMs, airport.zone, use24HourClock)
    }
    val localHour = remember(nowMs, airport.zoneId) {
        Instant.ofEpochMilli(nowMs).atZone(airport.zone).hour
    }
    val phenomenon = remember(
        weather?.rawMetar,
        weather?.conditionSummary,
        weather?.windSpeedKnots,
        weather?.windGustKnots,
        localHour
    ) {
        WeatherPhenomenonClassifier.classify(
            rawMetar = weather?.rawMetar,
            conditionSummary = weather?.conditionSummary,
            windSpeedKnots = weather?.windSpeedKnots,
            windGustKnots = weather?.windGustKnots,
            localHour = localHour
        )
    }
    val visibilityLabel = remember(weather?.rawMetar, useMetricUnits) {
        WeatherPhenomenonClassifier.parseVisibilityLabel(weather?.rawMetar, useMetricUnits)
    }
    val ceilingLabel = remember(weather?.rawMetar) {
        WeatherPhenomenonClassifier.parseCeilingLabel(weather?.rawMetar)
    }

    val fltCat = weather?.flightCategory?.uppercase()?.takeIf { it.isNotBlank() }
    val catColor = when (fltCat) {
        "VFR" -> colors.emerald
        "MVFR" -> colors.cyan
        "IFR" -> colors.amber
        "LIFR" -> colors.rose
        else -> colors.textSecondary
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (rawExpanded) 180f else 0f,
        animationSpec = SkyPulseMotion.menuExpandSpec(reducedMotion),
        label = "metar_chevron"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SheetHeader(
            title = "${airport.iata} Weather",
            subtitle = "${airport.name} · Local $localTime",
            onClose = onClose
        )

        // Rich Atmospheric Hero Card with isolated Canvas animation behind it
        Surface(
            color = colors.cardSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Subtle phenomenon tint gradient
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(atmosphericBackdropBrush(phenomenon, colors.isDark))
                )
                // Isolated Canvas weather animation (never triggers parent recomposition)
                WeatherAnimationCanvas(
                    phenomenon = phenomenon,
                    isDark = colors.isDark,
                    windSpeedKnots = weather?.windSpeedKnots ?: 10,
                    modifier = Modifier.matchParentSize()
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = weather?.formatTemperature(useMetricUnits) ?: "—",
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                fontSize = 40.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.textPrimary,
                                letterSpacing = (-1).sp
                            )
                            Text(
                                text = weather?.conditionSummary?.ifBlank { "Live observation" }
                                    ?: "No live METAR available",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (fltCat != null) {
                                Surface(
                                    color = catColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, catColor.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = fltCat,
                                        color = catColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.7.sp,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Surface(
                                color = colors.cardElevated.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, colors.cardBorder)
                            ) {
                                Text(
                                    text = "Local $localTime",
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Decoded flight rules helper caption
                    val categoryHint = when (fltCat) {
                        "VFR" -> "Visual Flight Rules · Clear & good visibility"
                        "MVFR" -> "Marginal VFR · Low ceiling or moderate visibility"
                        "IFR" -> "Instrument Flight Rules · Low cloud ceiling or reduced visibility"
                        "LIFR" -> "Low IFR · Very low ceiling or fog — expect delays"
                        else -> "${airport.city} · Station ${weather?.icao?.ifBlank { airport.icao } ?: airport.iata}"
                    }
                    Text(
                        text = categoryHint,
                        fontSize = 11.sp,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Wind Compass Card + Station Tile
        val windDir = weather?.windDirDegrees
        val windSpeed = weather?.formatWind(useMetricUnits)?.takeIf { it.isNotBlank() } ?: "—"
        val windKnots = weather?.formatWindKnots()?.takeIf { it.isNotBlank() }
        val gust = weather?.windGustKnots?.takeIf { it > 0 }?.let { "G${it} kt" }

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                WindCompassDial(
                    windDirDegrees = windDir,
                    accent = colors.cyan,
                    ringColor = colors.cardBorder,
                    modifier = Modifier.size(50.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "WIND",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = colors.textMuted
                    )
                    Text(
                        text = listOfNotNull(
                            windDir?.let { "${it}°" },
                            windSpeed
                        ).joinToString(" · "),
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    val windSub = listOfNotNull(windKnots, gust?.let { "Gusts $it" }).joinToString(" · ")
                    if (windSub.isNotBlank()) {
                        Text(
                            text = windSub,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "STATION",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = colors.textMuted
                    )
                    Text(
                        text = weather?.icao?.ifBlank { airport.icao } ?: airport.icao.ifBlank { airport.iata },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = airport.city,
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Visibility & Ceiling Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WeatherMetricTile(
                label = "VISIBILITY",
                value = visibilityLabel,
                sub = "Surface horizontal",
                modifier = Modifier.weight(1f)
            )
            WeatherMetricTile(
                label = "CEILING",
                value = ceilingLabel,
                sub = "Lowest cloud base",
                modifier = Modifier.weight(1f)
            )
        }

        // Smooth collapsible Raw METAR accordion
        val raw = weather?.rawMetar?.takeIf { it.isNotBlank() }
        if (raw != null) {
            Surface(
                color = colors.cardSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { rawExpanded = !rawExpanded }
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RAW METAR",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = colors.textSecondary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (rawExpanded) "Hide" else "Show",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.cyan
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.cyan,
                                modifier = Modifier
                                    .size(16.dp)
                                    .rotate(chevronRotation)
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = rawExpanded,
                        enter = SkyPulseMotion.menuEnterTransition(reducedMotion),
                        exit = SkyPulseMotion.menuExitTransition(reducedMotion)
                    ) {
                        Text(
                            text = raw,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = colors.textPrimary,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }

        Text(
            text = "Source: NOAA / FAA AviationWeather.gov (keyless)",
            fontSize = 11.sp,
            color = colors.textMuted,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

private fun atmosphericBackdropBrush(phenomenon: WeatherPhenomenon, isDark: Boolean): Brush {
    val colors = when (phenomenon) {
        WeatherPhenomenon.CLEAR_DAY -> if (isDark) listOf(Color(0x28F5B700), Color(0x0A66B2FF)) else listOf(Color(0x24F5B700), Color(0x1066B2FF))
        WeatherPhenomenon.CLEAR_NIGHT -> if (isDark) listOf(Color(0x2C2D468A), Color(0x10131A2E)) else listOf(Color(0x1E2D468A), Color(0x0A131A2E))
        WeatherPhenomenon.RAIN -> if (isDark) listOf(Color(0x260070E0), Color(0x121B2838)) else listOf(Color(0x1E0070E0), Color(0x0C3A4E66))
        WeatherPhenomenon.THUNDERSTORM -> if (isDark) listOf(Color(0x2EA78BFA), Color(0x181B182C)) else listOf(Color(0x226D4AFF), Color(0x102A2240))
        WeatherPhenomenon.SNOW -> if (isDark) listOf(Color(0x22CFE6FF), Color(0x0E1B2838)) else listOf(Color(0x2085B8F0), Color(0x0CFFFFFF))
        WeatherPhenomenon.FOG_HAZE -> if (isDark) listOf(Color(0x209AA6B8), Color(0x0A1B1F26)) else listOf(Color(0x1C8B98A8), Color(0x08FFFFFF))
        WeatherPhenomenon.HIGH_WIND -> if (isDark) listOf(Color(0x2466B2FF), Color(0x0E162230)) else listOf(Color(0x1C0070E0), Color(0x0AFFFFFF))
        WeatherPhenomenon.CLOUDY -> if (isDark) listOf(Color(0x1E8A9BB0), Color(0x0A151A22)) else listOf(Color(0x187A8B9E), Color(0x08FFFFFF))
    }
    return Brush.linearGradient(colors)
}

@Composable
private fun WindCompassDial(
    windDirDegrees: Int?,
    accent: Color,
    ringColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.08f))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val r = size.minDimension * 0.44f
            drawCircle(
                color = ringColor,
                radius = r,
                style = Stroke(width = 1.4.dp.toPx())
            )
            // Cardinal ticks
            val tickLen = 3.dp.toPx()
            drawLine(ringColor, Offset(center.x, center.y - r), Offset(center.x, center.y - r + tickLen), 1.4.dp.toPx())
            drawLine(ringColor, Offset(center.x, center.y + r), Offset(center.x, center.y + r - tickLen), 1.4.dp.toPx())
            drawLine(ringColor, Offset(center.x - r, center.y), Offset(center.x - r + tickLen, center.y), 1.4.dp.toPx())
            drawLine(ringColor, Offset(center.x + r, center.y), Offset(center.x + r - tickLen, center.y), 1.4.dp.toPx())

            val deg = (windDirDegrees ?: 0).toFloat()
            rotate(degrees = deg) {
                val arrow = Path().apply {
                    moveTo(center.x, center.y - r * 0.68f)
                    lineTo(center.x + 4.5.dp.toPx(), center.y + r * 0.28f)
                    lineTo(center.x, center.y + r * 0.08f)
                    lineTo(center.x - 4.5.dp.toPx(), center.y + r * 0.28f)
                    close()
                }
                drawPath(path = arrow, color = if (windDirDegrees != null) accent else ringColor)
            }
        }
    }
}

@Composable
private fun WeatherMetricTile(
    label: String,
    value: String,
    sub: String? = null,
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
            verticalArrangement = Arrangement.spacedBy(3.dp)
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
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!sub.isNullOrBlank()) {
                Text(
                    text = sub,
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
