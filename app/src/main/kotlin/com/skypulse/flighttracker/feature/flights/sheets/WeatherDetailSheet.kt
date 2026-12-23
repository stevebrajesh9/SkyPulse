package com.skypulse.flighttracker.feature.flights.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme

/**
 * Tap-to-expand full airport METAR weather sheet sourced 100% keyless from NOAA/FAA AviationWeather.gov.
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
    var rawExpanded by remember { mutableStateOf(false) }
    val localTime = remember(nowMs, airport.zoneId, use24HourClock) {
        FlightClock.formatTime(nowMs, airport.zone, use24HourClock)
    }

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

        // Headline temp & flight category card
        Surface(
            color = colors.cardSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = weather?.formatTemperature(useMetricUnits) ?: "—",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = weather?.conditionSummary?.ifBlank { "Live observation" }
                            ?: "No live METAR available",
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                }

                val fltCat = weather?.flightCategory?.uppercase()?.takeIf { it.isNotBlank() }
                if (fltCat != null) {
                    val catColor = when (fltCat) {
                        "VFR" -> colors.emerald
                        "MVFR" -> colors.cyan
                        "IFR" -> colors.amber
                        "LIFR" -> colors.rose
                        else -> colors.textSecondary
                    }
                    Surface(
                        color = catColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, catColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = fltCat,
                            color = catColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Wind & metadata grid
        val windDir = weather?.windDirDegrees?.let { "${it}° " }.orEmpty()
        val windSpeed = weather?.formatWind(useMetricUnits)?.takeIf { it.isNotBlank() } ?: "—"
        val windKnots = weather?.formatWindKnots()?.takeIf { it.isNotBlank() }
        val gust = weather?.windGustKnots?.takeIf { it > 0 }?.let { " (G${it} kt)" }.orEmpty()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WeatherMetricTile(
                label = "WIND",
                value = "$windDir$windSpeed$gust",
                sub = windKnots,
                modifier = Modifier.weight(1f)
            )
            WeatherMetricTile(
                label = "STATION",
                value = weather?.icao?.ifBlank { airport.icao } ?: airport.icao.ifBlank { airport.iata },
                sub = airport.city,
                modifier = Modifier.weight(1f)
            )
        }

        // Collapsible raw METAR
        val raw = weather?.rawMetar?.takeIf { it.isNotBlank() }
        if (raw != null) {
            Surface(
                color = colors.cardSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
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
                        Text(
                            text = if (rawExpanded) "Hide" else "Show",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.cyan
                        )
                    }
                    AnimatedVisibility(visible = rawExpanded) {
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
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            if (!sub.isNullOrBlank()) {
                Text(
                    text = sub,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}
