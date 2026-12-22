package com.skypulse.flighttracker.feature.flights.card

import com.skypulse.flighttracker.core.model.format.FlightFormatters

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
internal fun TripSwitcherMiniCard(
    item: Flight,
    isSelected: Boolean,
    isLive: Boolean,
    use24HourClock: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val cornerRadii = LocalDisplayCornerRadii.current
    val cardScale by animateFloatAsState(
        targetValue = if (isSelected) 1.02f else 0.985f,
        animationSpec = SkyPulseMotion.snappySpring(),
        label = "trip_card_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isLive -> colors.emerald
            isSelected -> colors.textPrimary.copy(alpha = 0.72f)
            else -> colors.cardBorder
        },
        animationSpec = SkyPulseMotion.effectSpring(),
        label = "trip_card_border"
    )
    val cardBg by animateColorAsState(
        targetValue = if (isSelected) colors.cardElevated else colors.cardSurface,
        animationSpec = SkyPulseMotion.effectSpring(),
        label = "trip_card_bg"
    )
    val cardInteraction = remember { MutableInteractionSource() }

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(cornerRadii.compactCardCornerRadius),
        border = BorderStroke(if (isSelected) 1.4.dp else 1.dp, borderColor),
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .bouncyPress(cardInteraction, pressedScale = 0.95f)
            .clickable(interactionSource = cardInteraction, indication = null, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.flightNumber,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isLive || item.status == FlightStatus.IN_FLIGHT) {
                    InFlightRadarPingIndicator(
                        color = colors.emerald,
                        modifier = Modifier.size(13.dp)
                    )
                } else {
                    Text(
                        text = if (item.isPast) "LANDED" else item.status.label.take(9),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            item.status == FlightStatus.CANCELLED -> colors.rose
                            item.isPast -> colors.emerald
                            else -> colors.cyan
                        },
                        maxLines = 1
                    )
                }
            }
            Text(
                text = FlightFormatters.routeLabel(item.origin.iata, item.destination.iata),
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary,
                maxLines = 1
            )
            Text(
                text = "${item.flightDate} • ${item.formatDepartureTime(use24HourClock)}",
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontSize = 11.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Clean Release empty state (no extra button pill): invites the user to search their flight and
 * draws an organic, gently swaying curved bezier arrow pointing toward the bottom-right Search pill.
 */
@Composable
internal fun EmptyFlightsGuidanceBanner(
    hasApiKey: Boolean,
    autoLiveLeadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val swayY = if (reducedMotion) {
        remember { mutableFloatStateOf(0f) }
    } else {
        val swayTransition = rememberInfiniteTransition(label = "arrow_sway")
        swayTransition.animateFloat(
            initialValue = -3f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "arrow_sway_y"
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!hasApiKey) {
            // Subtle swaying curved arrow pointing up-right toward the top-right Settings gear
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 58.dp else 68.dp)
                    .padding(end = if (isCompact) 12.dp else 16.dp),
                contentAlignment = Alignment.BottomEnd
            ) {
                Canvas(
                    modifier = Modifier
                        .width(88.dp)
                        .height(if (isCompact) 54.dp else 64.dp)
                        .graphicsLayer { translationY = -swayY.value * 0.7f }
                ) {
                    val w = size.width
                    val h = size.height
                    val start = Offset(w * 0.18f, h * 0.88f)
                    val end = Offset(w * 0.82f, h * 0.12f)

                    val curve = Path().apply {
                        moveTo(start.x, start.y)
                        cubicTo(
                            w * 0.28f, h * 0.36f,
                            w * 0.64f, h * 0.44f,
                            end.x, end.y
                        )
                    }
                    val strokeBrush = Brush.linearGradient(
                        colors = listOf(
                            colors.textMuted.copy(alpha = 0.20f),
                            colors.cyan.copy(alpha = 0.55f),
                            colors.cyan.copy(alpha = 0.85f)
                        ),
                        start = start,
                        end = end
                    )
                    drawPath(
                        path = curve,
                        brush = strokeBrush,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    val head = Path().apply {
                        moveTo(end.x - 18f, end.y + 4f)
                        quadraticTo(end.x - 5f, end.y + 2f, end.x, end.y)
                        quadraticTo(end.x - 1f, end.y + 9f, end.x + 4f, end.y + 19f)
                    }
                    drawPath(
                        path = head,
                        color = colors.cyan.copy(alpha = 0.85f),
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }

        Surface(
            color = colors.cardSurface,
            shape = RoundedCornerShape(LocalDisplayCornerRadii.current.cardCornerRadius),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = if (isCompact) 18.dp else 24.dp, vertical = if (isCompact) 20.dp else 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.cardElevated)
                ) {
                    EmptyFlightArcBeacon(
                        arcColor = colors.cyan.copy(alpha = 0.28f),
                        beaconColor = colors.emerald,
                        modifier = Modifier.size(44.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.AirplanemodeActive,
                        contentDescription = null,
                        tint = colors.textPrimary.copy(alpha = 0.88f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = "No Upcoming Flights",
                    fontSize = if (isCompact) 18.sp else 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    letterSpacing = (-0.3).sp
                )
                if (!hasApiKey) {
                    Text(
                        text = "1. Connect your free airlabs.co account in Settings (⚙) for live flight search & gate data.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.cyan.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "2. Tap Search (🔍) below to look up a flight or scan a boarding pass PDF.",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )
                } else {
                    Text(
                        text = "To get started, search your flight",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Look up by flight number, route & date, or scan a boarding pass PDF. Live tracking activates automatically $autoLiveLeadHours hours before departure.",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // Organic curved visual-cue arrow sweeping smoothly down-right toward the circular Search pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 104.dp else 132.dp)
                .padding(end = 18.dp),
            contentAlignment = Alignment.TopEnd
        ) {
            Canvas(
                modifier = Modifier
                    .width(120.dp)
                    .height(if (isCompact) 96.dp else 120.dp)
                    .graphicsLayer { translationY = swayY.value }
            ) {
                val w = size.width
                val h = size.height
                val start = Offset(w * 0.20f, h * 0.12f)
                val end = Offset(w * 0.80f, h * 0.86f)

                val curve = Path().apply {
                    moveTo(start.x, start.y)
                    cubicTo(
                        w * 0.14f, h * 0.56f,
                        w * 0.68f, h * 0.44f,
                        end.x, end.y
                    )
                }

                val strokeBrush = Brush.linearGradient(
                    colors = listOf(
                        colors.textMuted.copy(alpha = 0.18f),
                        colors.textSecondary.copy(alpha = 0.55f),
                        colors.textPrimary.copy(alpha = 0.78f)
                    ),
                    start = start,
                    end = end
                )

                drawPath(
                    path = curve,
                    brush = strokeBrush,
                    style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Soft curved organic arrowhead (matches final tangent direction down-right)
                val head = Path().apply {
                    moveTo(end.x - 24f, end.y - 12f)
                    quadraticTo(end.x - 8f, end.y - 4f, end.x, end.y)
                    quadraticTo(end.x + 2f, end.y - 10f, end.x + 11f, end.y - 25f)
                }
                drawPath(
                    path = head,
                    color = colors.textPrimary.copy(alpha = 0.78f),
                    style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}
