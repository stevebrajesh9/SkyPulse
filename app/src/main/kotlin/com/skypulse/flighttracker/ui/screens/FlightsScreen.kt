package com.skypulse.flighttracker.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.FlightLand
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.live.LiveFlightNotificationManager
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightStatus
import com.skypulse.flighttracker.ui.theme.AmberDelay
import com.skypulse.flighttracker.ui.theme.CardBorderSubtle
import com.skypulse.flighttracker.ui.theme.CardGlassDark
import com.skypulse.flighttracker.ui.theme.CardGlassElevated
import com.skypulse.flighttracker.ui.theme.CyanRadar
import com.skypulse.flighttracker.ui.theme.EmeraldDim
import com.skypulse.flighttracker.ui.theme.EmeraldPulse
import com.skypulse.flighttracker.ui.theme.GlassPillBorder
import com.skypulse.flighttracker.ui.theme.GlassPillBorderBottom
import com.skypulse.flighttracker.ui.theme.GlassPillFillBottom
import com.skypulse.flighttracker.ui.theme.GlassPillFillTop
import com.skypulse.flighttracker.ui.theme.OledBlack
import com.skypulse.flighttracker.ui.theme.RoseAlert
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.TextMuted
import com.skypulse.flighttracker.ui.theme.TextPrimary
import com.skypulse.flighttracker.ui.theme.TextSecondary
import com.skypulse.flighttracker.ui.theme.VioletApproach
import com.skypulse.flighttracker.ui.theme.bouncyPress
import java.util.Locale

/**
 * Flighty-inspired pure obsidian Flights foreground sitting over the persistent real black
 * MapLibre vector map.
 * - Clean production boarding card (Now Bar / Sim Live test controls live at the bottom of Settings).
 * - Clean empty state with an organic curved cue arrow pointing gently toward the Search pill.
 */
@Composable
fun FlightsScreen(
    flights: List<Flight>,
    selectedFlight: Flight?,
    activeLiveFlight: Flight?,
    isSyncingRadar: Boolean,
    hasAvailableUpdate: Boolean = false,
    hasApiKey: Boolean = true,
    onSelectFlight: (String) -> Unit,
    onExpandMap: () -> Unit,
    onOpenSettings: () -> Unit,
    onSyncRadar: () -> Unit
) {
    val deviceLabel = Build.MODEL.ifBlank { "ANDROID" }.uppercase(Locale.ROOT)
    val isSamsung = remember { LiveFlightNotificationManager.isSamsungDevice() }
    val supportsPromoted = remember { LiveFlightNotificationManager.supportsPromotedLiveUpdates() }
    val scrollState = rememberScrollState()
    val glassFill = remember { Brush.verticalGradient(listOf(GlassPillFillTop, GlassPillFillBottom)) }
    val glassBorder = remember { Brush.verticalGradient(listOf(GlassPillBorder, GlassPillBorderBottom)) }

    val livePulse = rememberInfiniteTransition(label = "live_dot")
    val liveDotAlpha by livePulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isCompact = maxWidth < 385.dp
        val sidePad = if (isCompact) 14.dp else 20.dp
        val mapWindowHeight = (maxHeight * 0.36f).coerceIn(200.dp, 340.dp)
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

        // Permanent top status-bar fade gradient (matching MapScreen)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarTop + 26.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to OledBlack,
                        0.55f to OledBlack.copy(alpha = 0.80f),
                        1.0f to Color.Transparent
                    )
                )
        )

        // Smooth vertical fade from transparent upper map window into pure OLED black below
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = (mapWindowHeight - 64.dp).coerceAtLeast(120.dp))
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.18f to OledBlack.copy(alpha = 0.88f),
                        0.32f to OledBlack,
                        1.0f to OledBlack
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 112.dp)
        ) {
            // Top bar with SkyPulse title + semi-transparent Liquid Glass Settings Gear button
            // Gear center aligns with the exact vertical center of the SkyPulse title
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = sidePad, end = sidePad, top = 4.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SkyPulse",
                        fontSize = if (isCompact) 22.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        letterSpacing = (-0.5).sp
                    )

                    val gearInteraction = remember { MutableInteractionSource() }
                    Box {
                        Surface(
                            onClick = onOpenSettings,
                            interactionSource = gearInteraction,
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, glassBorder),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .size(42.dp)
                                .bouncyPress(gearInteraction, pressedScale = 0.90f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(glassFill, CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        if (hasAvailableUpdate) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 2.dp, end = 2.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldPulse)
                            )
                        }
                    }
                }

                Text(
                    text = if (activeLiveFlight != null) {
                        val liveSurface = if (isSamsung && supportsPromoted) "LIVE IN NOW BAR" else "LIVE TRACKING"
                        "$liveSurface • ${activeLiveFlight.flightNumber}"
                    } else {
                        "$deviceLabel • LIVE"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = if (activeLiveFlight != null) EmeraldPulse else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.offset(y = (-6).dp)
                )
            }

            // Open interactive window showing the live black MapLibre map (tap to expand full-screen)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((mapWindowHeight - 86.dp).coerceAtLeast(135.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onExpandMap
                    )
            )

            // Main Boarding Card OR Clean Empty Banner with Organic Curved Arrow Cue
            AnimatedContent(
                targetState = selectedFlight?.id,
                transitionSpec = {
                    (slideInVertically(SkyPulseMotion.spatialSpring()) { it / 14 } +
                        scaleIn(initialScale = 0.965f, animationSpec = SkyPulseMotion.spatialSpring()) +
                        fadeIn(SkyPulseMotion.effectSpring())) togetherWith
                        (slideOutVertically(SkyPulseMotion.gentleSpring()) { -it / 16 } +
                            scaleOut(targetScale = 0.97f, animationSpec = SkyPulseMotion.gentleSpring()) +
                            fadeOut(SkyPulseMotion.effectSpring()))
                },
                label = "selected_flight_card_transition"
            ) { targetId ->
                val displayed = flights.firstOrNull { it.id == targetId } ?: selectedFlight
                if (displayed != null) {
                    val isThisLive = activeLiveFlight?.id == displayed.id
                    ActiveFlightBoardingCard(
                        flight = displayed,
                        isLiveActive = isThisLive,
                        isSyncingRadar = isSyncingRadar,
                        isCompact = isCompact,
                        onSyncRadar = onSyncRadar,
                        modifier = Modifier.padding(horizontal = if (isCompact) 12.dp else 16.dp)
                    )
                } else {
                    EmptyFlightsGuidanceBanner(
                        hasApiKey = hasApiKey,
                        isCompact = isCompact,
                        modifier = Modifier.padding(horizontal = if (isCompact) 12.dp else 16.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Horizontal Trip Switcher Carousel
            if (flights.isNotEmpty()) {
                Text(
                    text = "MY FLIGHTS (${flights.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(flights, key = { it.id }) { item ->
                        val isSelected = item.id == selectedFlight?.id
                        val isLive = item.id == activeLiveFlight?.id
                        val cardScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.02f else 0.985f,
                            animationSpec = SkyPulseMotion.snappySpring(),
                            label = "trip_card_scale"
                        )
                        val borderColor by animateColorAsState(
                            targetValue = when {
                                isLive -> EmeraldPulse
                                isSelected -> TextPrimary.copy(alpha = 0.75f)
                                else -> CardBorderSubtle
                            },
                            animationSpec = SkyPulseMotion.effectSpring(),
                            label = "trip_card_border"
                        )
                        val cardBg by animateColorAsState(
                            targetValue = if (isSelected) CardGlassElevated else CardGlassDark,
                            animationSpec = SkyPulseMotion.effectSpring(),
                            label = "trip_card_bg"
                        )
                        val cardInteraction = remember { MutableInteractionSource() }

                        Surface(
                            color = cardBg,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(if (isSelected) 1.4.dp else 1.dp, borderColor),
                            modifier = Modifier
                                .animateItem(placementSpec = SkyPulseMotion.spatialSpring())
                                .width(168.dp)
                                .graphicsLayer {
                                    scaleX = cardScale
                                    scaleY = cardScale
                                }
                                .bouncyPress(cardInteraction, pressedScale = 0.95f)
                                .clickable(interactionSource = cardInteraction, indication = null) {
                                    onSelectFlight(item.id)
                                }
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
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isLive) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(EmeraldPulse.copy(alpha = liveDotAlpha))
                                        )
                                    } else {
                                        Text(
                                            text = if (item.isPast) "PAST" else item.status.label.take(9),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when {
                                                item.status == FlightStatus.CANCELLED -> RoseAlert
                                                item.isPast -> TextMuted
                                                else -> EmeraldPulse
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                                Text(
                                    text = "${item.origin.iata} → ${item.destination.iata}",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${item.flightDate} • ${item.departureTime}",
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Smooth top fade scrim under status bar when scrolled
        val topFadeAlpha by animateFloatAsState(
            targetValue = (scrollState.value / 120f).coerceIn(0f, 1f),
            animationSpec = SkyPulseMotion.effectSpring(),
            label = "flights_top_fade"
        )
        if (topFadeAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                OledBlack.copy(alpha = 0.94f * topFadeAlpha),
                                OledBlack.copy(alpha = 0.55f * topFadeAlpha),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

/**
 * Clean Release empty state (no extra button pill): invites the user to search their flight and
 * draws an organic, gently swaying curved bezier arrow pointing toward the bottom-right Search pill.
 */
@Composable
private fun EmptyFlightsGuidanceBanner(
    hasApiKey: Boolean,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    val swayTransition = rememberInfiniteTransition(label = "arrow_sway")
    val swayY by swayTransition.animateFloat(
        initialValue = -3f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrow_sway_y"
    )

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
                        .graphicsLayer { translationY = -swayY * 0.7f }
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
                            TextMuted.copy(alpha = 0.20f),
                            CyanRadar.copy(alpha = 0.55f),
                            CyanRadar.copy(alpha = 0.85f)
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
                        color = CyanRadar.copy(alpha = 0.85f),
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }

        Surface(
            color = CardGlassDark,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, CardBorderSubtle),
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
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(CardGlassElevated)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AirplanemodeActive,
                        contentDescription = null,
                        tint = TextPrimary.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = "No Upcoming Flights",
                    fontSize = if (isCompact) 18.sp else 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    letterSpacing = (-0.3).sp
                )
                if (!hasApiKey) {
                    Text(
                        text = "1. Add a free airlabs.co API key in Settings (⚙) for live flight search & gate data.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = CyanRadar.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "2. Tap Search (🔍) below to look up a flight or scan a boarding pass PDF.",
                        fontSize = 12.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 17.sp
                    )
                } else {
                    Text(
                        text = "To get started, search your flight",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Look up by flight number, route & date, or scan a boarding pass PDF. Live tracking activates automatically 3 hours before departure.",
                        fontSize = 12.sp,
                        color = TextSecondary,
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
                    .graphicsLayer { translationY = swayY }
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
                        TextMuted.copy(alpha = 0.18f),
                        TextSecondary.copy(alpha = 0.55f),
                        TextPrimary.copy(alpha = 0.78f)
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
                    color = TextPrimary.copy(alpha = 0.78f),
                    style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun ActiveFlightBoardingCard(
    flight: Flight,
    isLiveActive: Boolean,
    isSyncingRadar: Boolean,
    isCompact: Boolean,
    onSyncRadar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (flight.progressPercent.coerceIn(0, 100)) / 100f,
        animationSpec = SkyPulseMotion.gentleSpring(),
        label = "card_progress_bar"
    )
    val tnum = remember { TextStyle(fontFeatureSettings = "tnum") }

    Surface(
        color = CardGlassDark,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, CardBorderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = SkyPulseMotion.spatialSpring())
    ) {
        Column(
            modifier = Modifier.padding(if (isCompact) 16.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 11.dp else 14.dp)
        ) {
            // Header: Flight Number + Airline + Signature Flighty Gate Pill & Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = flight.flightNumber,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    val subtitle = buildString {
                        append(flight.airlineName)
                        if (flight.aircraftType.isNotBlank()) append(" • ${flight.aircraftType}")
                    }
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (flight.gate.isNotBlank()) {
                        Surface(
                            color = AmberDelay,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "↗ ${flight.gate}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = OledBlack,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val (pillBg, pillFg, pillText) = when {
                        flight.status == FlightStatus.CANCELLED ->
                            Triple(RoseAlert.copy(alpha = 0.18f), RoseAlert, "CANCELLED")
                        !flight.isOnTime ->
                            Triple(RoseAlert.copy(alpha = 0.18f), RoseAlert, "+${flight.delayMinutes}M")
                        else ->
                            Triple(EmeraldDim, EmeraldPulse, "ON TIME")
                    }

                    Surface(
                        color = pillBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, pillFg.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = pillText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            color = pillFg,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Hero Route: LHR → JFK
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.Start, modifier = Modifier.weight(1f)) {
                    Text(
                        text = flight.origin.iata,
                        fontSize = if (isCompact) 32.sp else 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        letterSpacing = (-1).sp,
                        maxLines = 1
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FlightTakeoff,
                            contentDescription = "Departure time",
                            tint = EmeraldPulse,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = flight.departureTime,
                            style = tnum,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (flight.isOnTime) EmeraldPulse else RoseAlert
                        )
                    }
                    Text(
                        text = flight.origin.city,
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AirplanemodeActive,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = flight.status.label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = TextSecondary,
                        maxLines = 1
                    )
                }

                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                    Text(
                        text = flight.destination.iata,
                        fontSize = if (isCompact) 32.sp else 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        letterSpacing = (-1).sp,
                        maxLines = 1
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FlightLand,
                            contentDescription = "Arrival time",
                            tint = CyanRadar,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = flight.arrivalTime,
                            style = tnum,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = flight.destination.city,
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Terminal / Gate / Baggage / Seat + Boarding / Arr Gate / Duration / Aircraft 2x4 grid
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardGlassElevated, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    InfoSlot("TERMINAL", flight.terminal.ifBlank { "—" }, modifier = Modifier.weight(1f))
                    InfoSlot("GATE", flight.gate.ifBlank { "—" }, modifier = Modifier.weight(1f))
                    InfoSlot("BAGGAGE", flight.baggageBelt.ifBlank { "—" }, modifier = Modifier.weight(1f))
                    InfoSlot("SEAT", flight.seat.ifBlank { "—" }, modifier = Modifier.weight(1f))
                }
                HorizontalDivider(color = CardBorderSubtle.copy(alpha = 0.45f), thickness = 0.5.dp)
                Row(modifier = Modifier.fillMaxWidth()) {
                    val boardingLabel = if (flight.hasExplicitBoardingTime) flight.boardingTime else "~${flight.boardingTime}"
                    InfoSlot(
                        label = "BOARDING",
                        value = boardingLabel,
                        valueColor = if (flight.status == FlightStatus.BOARDING) AmberDelay else TextPrimary,
                        useTabularNums = true,
                        modifier = Modifier.weight(1f)
                    )
                    val (arrSlotLabel, arrSlotValue) = when {
                        flight.arrivalGate.isNotBlank() -> "ARR GATE" to flight.arrivalGate
                        flight.arrivalTerminal.isNotBlank() -> "ARR TERM" to flight.arrivalTerminal
                        else -> "ARR GATE" to "—"
                    }
                    InfoSlot(arrSlotLabel, arrSlotValue, modifier = Modifier.weight(1f))
                    InfoSlot("DURATION", flight.formattedDuration, useTabularNums = true, modifier = Modifier.weight(1f))
                    InfoSlot("AIRCRAFT", flight.aircraftType.ifBlank { flight.tailNumber.ifBlank { "—" } }, modifier = Modifier.weight(1f))
                }
            }

            // Progress Bar + Tabular Countdown
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (flight.altitudeFeet > 0) {
                            "${"%,d".format(flight.altitudeFeet)} ft • ${flight.speedKnots} kts"
                        } else {
                            flight.flightDate
                        },
                        style = tnum,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = flight.formattedTimeRemaining,
                        style = tnum,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPulse,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF232327))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(CyanRadar, EmeraldPulse, VioletApproach)
                                )
                            )
                    )
                }
            }

            if (flight.inboundAircraftNote.isNotBlank() || flight.bookingRef.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CardGlassElevated, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = flight.inboundAircraftNote.ifBlank { flight.sourceNote },
                        fontSize = 11.sp,
                        color = EmeraldPulse,
                        modifier = Modifier.weight(1f)
                    )
                    if (flight.bookingRef.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "PNR ${flight.bookingRef}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary
                        )
                    }
                }
            }

            HorizontalDivider(color = CardBorderSubtle.copy(alpha = 0.55f))

            // Clean production footer: auto live-tracking status + subtle Radar Refresh button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        isLiveActive -> "Live tracking active in Now Bar"
                        flight.isPast -> "Flight completed"
                        else -> "Live tracking starts 3h before departure"
                    },
                    fontSize = 11.sp,
                    color = if (isLiveActive) EmeraldPulse else TextSecondary,
                    fontWeight = if (isLiveActive) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                val radarInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onSyncRadar,
                    enabled = !isSyncingRadar,
                    interactionSource = radarInteraction,
                    color = CardGlassElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CardBorderSubtle),
                    modifier = Modifier.bouncyPress(radarInteraction, pressedScale = 0.94f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSyncingRadar) {
                            CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = TextPrimary)
                        } else {
                            Icon(Icons.Rounded.Radar, contentDescription = "Refresh radar", tint = TextPrimary, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text("Refresh", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoSlot(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = TextPrimary,
    useTabularNums: Boolean = false
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            color = TextMuted,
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
            overflow = TextOverflow.Ellipsis
        )
    }
}
