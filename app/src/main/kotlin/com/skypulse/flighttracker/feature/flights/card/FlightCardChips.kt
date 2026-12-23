package com.skypulse.flighttracker.feature.flights.card

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.provider.CalendarContract
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FlightLand
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.core.model.clock.LayoverInfo
import com.skypulse.flighttracker.core.model.clock.LayoverSeverity
import com.skypulse.flighttracker.core.model.flight.formatTerminalShort
import com.skypulse.flighttracker.ui.design.surface.AdaptiveFrostedCard
import com.skypulse.flighttracker.ui.design.surface.LiquidGlassCircleButton
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii
import com.skypulse.flighttracker.ui.design.surface.TopStatusBarFade
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotionSpec
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.animation.specs.pullToMapOffset
import com.skypulse.flighttracker.ui.design.theme.rememberSkyPulseLayoutMetrics
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun EmptyFlightArcBeacon(
    arcColor: Color,
    beaconColor: Color,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val progress = if (reducedMotion) {
        remember { mutableFloatStateOf(0.5f) }
    } else {
        val transition = rememberInfiniteTransition(label = "empty_arc_beacon")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "empty_arc_beacon_t"
        )
    }
    val arcPath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val p0x = w * 0.14f
        val p0y = h * 0.72f
        val p1x = w * 0.48f
        val p1y = h * 0.18f
        val p2x = w * 0.86f
        val p2y = h * 0.34f

        arcPath.reset()
        arcPath.moveTo(p0x, p0y)
        arcPath.quadraticTo(p1x, p1y, p2x, p2y)
        drawPath(
            path = arcPath,
            color = arcColor,
            style = Stroke(width = 2.5f, cap = StrokeCap.Round)
        )

        // Read animated value strictly inside draw phase so parent tree never recomposes
        val t = progress.value
        val oneMinusT = 1f - t
        val bx = oneMinusT * oneMinusT * p0x + 2f * oneMinusT * t * p1x + t * t * p2x
        val by = oneMinusT * oneMinusT * p0y + 2f * oneMinusT * t * p1y + t * t * p2y
        val edgeEnvelope = sin(t * PI).toFloat().coerceIn(0f, 1f)

        drawCircle(
            color = beaconColor.copy(alpha = 0.34f * edgeEnvelope),
            radius = 4.5.dp.toPx(),
            center = Offset(bx, by)
        )
        drawCircle(
            color = beaconColor.copy(alpha = 0.92f * edgeEnvelope),
            radius = 2.0.dp.toPx(),
            center = Offset(bx, by)
        )
    }
}

/**
 * Isolated tiny 120 Hz concentric radar ping for active `IN_FLIGHT` status pills.
 * Reads its infinite animation state exclusively inside the `Canvas` draw lambda so parent
 * boarding cards and LazyRow items never recompose.
 */
@Composable
internal fun InFlightRadarPingIndicator(
    color: Color,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    val pulse = if (reducedMotion) {
        remember { mutableFloatStateOf(0.35f) }
    } else {
        val transition = rememberInfiniteTransition(label = "in_flight_radar_ping")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "in_flight_radar_pulse"
        )
    }

    Canvas(modifier = modifier) {
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val maxR = size.minDimension * 0.48f
        val coreR = (size.minDimension * 0.19f).coerceAtLeast(2.dp.toPx())
        val p1 = pulse.value
        val p2 = (p1 + 0.5f) % 1f

        val r1 = coreR + (maxR - coreR) * p1
        drawCircle(
            color = color.copy(alpha = (1f - p1) * 0.65f),
            radius = r1,
            center = center,
            style = Stroke(width = 1.1.dp.toPx())
        )
        val r2 = coreR + (maxR - coreR) * p2
        drawCircle(
            color = color.copy(alpha = (1f - p2) * 0.42f),
            radius = r2,
            center = center,
            style = Stroke(width = 0.9.dp.toPx())
        )
        drawCircle(
            color = color,
            radius = coreR,
            center = center
        )
    }
}

@Composable
internal fun AirportWeatherBadge(
    weather: AirportWeather,
    useMetricUnits: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val summaryLower = weather.conditionSummary.lowercase(Locale.ROOT)
    val icon = when {
        summaryLower.contains("storm") || summaryLower.contains("thunder") -> Icons.Rounded.Thunderstorm
        summaryLower.contains("rain") || summaryLower.contains("drizzle") || summaryLower.contains("shower") -> Icons.Rounded.WaterDrop
        summaryLower.contains("wind") || summaryLower.contains("gust") -> Icons.Rounded.Air
        summaryLower.contains("cloud") || summaryLower.contains("overcast") || summaryLower.contains("fog") || summaryLower.contains("mist") -> Icons.Rounded.Cloud
        else -> Icons.Rounded.WbSunny
    }
    val tint = when (icon) {
        Icons.Rounded.Thunderstorm -> colors.rose
        Icons.Rounded.WaterDrop -> colors.cyan
        else -> colors.textSecondary
    }
    val coreText = weather.compactBadgeText(useMetricUnits)
    val windText = weather.formatWind(useMetricUnits)
    val label = if (!compact && windText.isNotBlank() && windText != "Calm") "$coreText · $windText" else coreText

    Surface(
        color = colors.cardElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.5.dp, colors.cardBorder),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = label,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DestinationWeatherTimeBadge(
    airport: Airport,
    weather: AirportWeather?,
    nowMs: Long,
    useMetricUnits: Boolean,
    use24HourClock: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val haptic = LocalHapticFeedback.current
    val summaryLower = weather?.conditionSummary?.lowercase(Locale.ROOT).orEmpty()
    val icon = when {
        weather == null -> Icons.Rounded.Schedule
        summaryLower.contains("storm") || summaryLower.contains("thunder") -> Icons.Rounded.Thunderstorm
        summaryLower.contains("rain") || summaryLower.contains("drizzle") || summaryLower.contains("shower") -> Icons.Rounded.WaterDrop
        summaryLower.contains("wind") || summaryLower.contains("gust") -> Icons.Rounded.Air
        summaryLower.contains("cloud") || summaryLower.contains("overcast") || summaryLower.contains("fog") || summaryLower.contains("mist") -> Icons.Rounded.Cloud
        else -> Icons.Rounded.WbSunny
    }
    val tint = when (icon) {
        Icons.Rounded.Thunderstorm -> colors.rose
        Icons.Rounded.WaterDrop -> colors.cyan
        else -> colors.textSecondary
    }
    val label = remember(airport.zoneId, weather, nowMs / 15_000L, useMetricUnits, use24HourClock) {
        FlightClock.formatDestinationWeatherTimeLabel(
            airport = airport,
            weather = weather,
            nowMs = nowMs,
            useMetricUnits = useMetricUnits,
            use24HourClock = use24HourClock
        )
    }

    Surface(
        color = colors.cardElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.5.dp, colors.cardBorder),
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (onClick != null) {
                    Modifier.clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                } else Modifier
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = label,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun InfoSlot(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = SkyPulseTheme.colors.textPrimary,
    useTabularNums: Boolean = false,
    enableMarquee: Boolean = false
) {
    val colors = SkyPulseTheme.colors
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = if (useTabularNums) TextStyle(fontFeatureSettings = "tnum") else TextStyle.Default,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1,
            overflow = if (enableMarquee) TextOverflow.Clip else TextOverflow.Ellipsis,
            modifier = if (enableMarquee) {
                Modifier
                    .fillMaxWidth()
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 1200,
                        repeatDelayMillis = 2000,
                        spacing = MarqueeSpacing(20.dp),
                        velocity = 28.dp
                    )
            } else {
                Modifier
            }
        )
    }
}

@Composable
internal fun TripConnectionChip(
    layover: LayoverInfo,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val (bg, fg, border) = when (layover.severity) {
        LayoverSeverity.MISSED -> Triple(colors.rose.copy(alpha = 0.14f), colors.rose, colors.rose.copy(alpha = 0.42f))
        LayoverSeverity.TIGHT -> Triple(colors.amberDim, colors.amber, colors.amber.copy(alpha = 0.42f))
        LayoverSeverity.NORMAL -> Triple(colors.cardElevated, colors.textSecondary, colors.cardBorder)
    }
    val topLabel = when (layover.severity) {
        LayoverSeverity.MISSED -> "MISSED"
        LayoverSeverity.TIGHT -> "${layover.airportIata} TIGHT"
        LayoverSeverity.NORMAL -> layover.airportIata
    }
    val subLabel = when (layover.severity) {
        LayoverSeverity.MISSED -> layover.airportIata
        else -> Flight.formatDuration(layover.durationMinutes.toInt())
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.75.dp, border),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = topLabel,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
                color = fg,
                maxLines = 1
            )
            Text(
                text = subLabel,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1
            )
            if (layover.fromTerminal != null && layover.toTerminal != null) {
                Text(
                    text = "${layover.fromTerminal}→${layover.toTerminal}",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = fg.copy(alpha = 0.85f),
                    maxLines = 1
                )
            }
        }
    }
}
