package com.skypulse.flighttracker.ui.screens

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
import com.skypulse.flighttracker.config.AppConfig
import com.skypulse.flighttracker.live.LiveFlightNotificationManager
import com.skypulse.flighttracker.model.Airport
import com.skypulse.flighttracker.model.AirportWeather
import com.skypulse.flighttracker.model.AppSettings
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import com.skypulse.flighttracker.model.FlightStatus
import com.skypulse.flighttracker.model.LayoverInfo
import com.skypulse.flighttracker.model.LayoverSeverity
import com.skypulse.flighttracker.model.formatTerminalShort
import com.skypulse.flighttracker.ui.components.AdaptiveFrostedCard
import com.skypulse.flighttracker.ui.components.LiquidGlassCircleButton
import com.skypulse.flighttracker.ui.components.LocalDisplayCornerRadii
import com.skypulse.flighttracker.ui.components.TopStatusBarFade
import com.skypulse.flighttracker.ui.theme.LocalReducedMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseMotionSpec
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.theme.bouncyPress
import com.skypulse.flighttracker.ui.theme.pullToMapOffset
import com.skypulse.flighttracker.ui.theme.rememberSkyPulseLayoutMetrics
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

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
    useMetricUnits: Boolean = true,
    use24HourClock: Boolean = true,
    autoLiveLeadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS,
    clockNowMs: Long = System.currentTimeMillis(),
    airportWeather: Map<String, AirportWeather> = emptyMap(),
    hazeState: HazeState? = null,
    onSelectFlight: (String) -> Unit,
    onExpandMap: () -> Unit,
    onOpenSettings: () -> Unit,
    onSyncRadar: () -> Unit,
    onBookingRefCopied: (String) -> Unit = {}
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val cornerRadii = LocalDisplayCornerRadii.current
    val layout = rememberSkyPulseLayoutMetrics()
    val nowMs = clockNowMs
    val orderedFlights = remember(flights, nowMs) {
        FlightClock.sortForPassport(flights, nowMs)
    }
    val deviceLabel = Build.MODEL.ifBlank { "ANDROID" }.uppercase(Locale.ROOT)
    val isSamsung = remember { LiveFlightNotificationManager.isSamsungDevice() }
    val supportsPromoted = remember { LiveFlightNotificationManager.supportsPromotedLiveUpdates() }
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnExpandMap by rememberUpdatedState(onExpandMap)

    if (layout.isTabletLandscape) {
        TabletLandscapeFlightsScreen(
            orderedFlights = orderedFlights,
            selectedFlight = selectedFlight,
            activeLiveFlight = activeLiveFlight,
            isSyncingRadar = isSyncingRadar,
            hasAvailableUpdate = hasAvailableUpdate,
            hasApiKey = hasApiKey,
            useMetricUnits = useMetricUnits,
            use24HourClock = use24HourClock,
            autoLiveLeadHours = autoLiveLeadHours,
            clockNowMs = nowMs,
            airportWeather = airportWeather,
            hazeState = hazeState,
            rightPaneWidth = layout.flightsRightPaneWidth,
            deviceLabel = deviceLabel,
            isSamsung = isSamsung,
            supportsPromoted = supportsPromoted,
            onSelectFlight = onSelectFlight,
            onExpandMap = onExpandMap,
            onOpenSettings = onOpenSettings,
            onSyncRadar = onSyncRadar,
            onBookingRefCopied = onBookingRefCopied
        )
        return
    }

    // Deliberate high-effort pull-down gesture to open full Map tab (only at scroll top).
    val pullThresholdDp = AppConfig.PULL_TO_MAP_THRESHOLD_DP
    val maxVisualPullPx = with(density) { AppConfig.PULL_TO_MAP_MAX_OFFSET_DP.dp.toPx() }

    val isAtScrollTop by remember { derivedStateOf { scrollState.value == 0 } }
    var rawPullPx by remember { mutableFloatStateOf(0f) }
    val settleAnim = remember { Animatable(0f) }
    var isSettling by remember { mutableStateOf(false) }
    var thresholdHapticFired by remember { mutableStateOf(false) }

    val activePullPx by remember {
        derivedStateOf { if (isSettling) settleAnim.value else rawPullPx }
    }
    val dampedPullDp by remember(density, maxVisualPullPx) {
        derivedStateOf {
            val raw = activePullPx.coerceAtLeast(0f)
            if (raw <= 0f) 0f
            else {
                val dampedPx = pullToMapOffset(raw, maxVisualPullPx)
                with(density) { dampedPx.toDp().value }
            }
        }
    }
    val mapThresholdReached by remember {
        derivedStateOf { dampedPullDp >= pullThresholdDp }
    }
    val pullProgress by remember {
        derivedStateOf { (dampedPullDp / pullThresholdDp).coerceIn(0f, 1f) }
    }

    LaunchedEffect(mapThresholdReached, isSettling) {
        if (!isSettling) {
            if (mapThresholdReached && !thresholdHapticFired) {
                thresholdHapticFired = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else if (!mapThresholdReached && thresholdHapticFired) {
                thresholdHapticFired = false
            }
        }
    }

    fun settlePull(allowTrigger: Boolean, initialVelocityPxPerSec: Float = 0f) {
        if (rawPullPx <= 0f || isSettling) return
        val shouldOpenMap = allowTrigger && mapThresholdReached
        val startPx = rawPullPx
        isSettling = true
        thresholdHapticFired = false
        rawPullPx = 0f
        if (shouldOpenMap) {
            latestOnExpandMap()
        }
        scope.launch {
            try {
                settleAnim.snapTo(startPx)
                if (reducedMotion) {
                    settleAnim.snapTo(0f)
                } else {
                    settleAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = SkyPulseMotion.rubberBandSpring(),
                        initialVelocity = initialVelocityPxPerSec.coerceIn(-4000f, 4000f)
                    )
                }
            } finally {
                isSettling = false
            }
        }
    }

    val pullToMapConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && rawPullPx > 0f && available.y < 0f) {
                    val consumedY = available.y.coerceAtLeast(-rawPullPx)
                    rawPullPx = (rawPullPx + consumedY).coerceAtLeast(0f)
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && isAtScrollTop && available.y > 0f && consumed.y == 0f) {
                    if (isSettling) {
                        scope.launch { settleAnim.stop() }
                        isSettling = false
                    }
                    rawPullPx += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (rawPullPx > 0f) {
                    settlePull(allowTrigger = true, initialVelocityPxPerSec = available.y)
                    return Velocity(0f, available.y)
                }
                return Velocity.Zero
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(pullToMapConnection)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (rawPullPx > 0f && event.changes.none { it.pressed }) {
                            settlePull(allowTrigger = true)
                        }
                    }
                }
            }
    ) {
        val isCompact = maxWidth < 385.dp
        val sidePad = if (isCompact) 14.dp else 20.dp
        val mapWindowHeight = (maxHeight * 0.30f).coerceIn(180.dp, 280.dp)

        // Shared permanent top status-bar fade gradient
        TopStatusBarFade(modifier = Modifier.align(Alignment.TopCenter))

        // Smooth vertical fade from transparent upper map window into theme canvas below
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = with(density) { dampedPullDp.dp.toPx() }
                }
                .padding(top = (mapWindowHeight - 64.dp).coerceAtLeast(120.dp))
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.18f to colors.canvas.copy(alpha = 0.88f),
                        0.32f to colors.canvas,
                        1.0f to colors.canvas
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = with(density) { dampedPullDp.dp.toPx() }
                }
                .verticalScroll(scrollState)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 128.dp + cornerRadii.bottomBarExtraBottomPadding)
        ) {
            // Top bar with SkyPulse title + semi-transparent Liquid Glass Settings Gear button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = sidePad, end = sidePad, top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SkyPulse",
                        fontSize = if (isCompact) 22.sp else 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        letterSpacing = (-0.5).sp
                    )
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
                        color = if (activeLiveFlight != null) colors.emerald else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(10.dp))

                Box {
                    LiquidGlassCircleButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        onClick = onOpenSettings,
                        size = 42.dp,
                        iconSize = 20.dp,
                        hazeState = hazeState
                    )
                    if (hasAvailableUpdate) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 2.dp, end = 2.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(colors.emerald)
                        )
                    }
                }
            }

            // Open interactive window showing the live black MapLibre map (tap to expand full-screen)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((mapWindowHeight - 86.dp).coerceAtLeast(112.dp))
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
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (slideInVertically(SkyPulseMotion.utilitySpring()) { it / 18 } +
                            scaleIn(initialScale = 0.975f, animationSpec = SkyPulseMotion.utilitySpring()) +
                            fadeIn(SkyPulseMotion.utilityFadeTween())) togetherWith
                            (slideOutVertically(SkyPulseMotion.utilitySpring()) { -it / 22 } +
                                scaleOut(targetScale = 0.98f, animationSpec = SkyPulseMotion.utilitySpring()) +
                                fadeOut(SkyPulseMotion.tabExitTween()))
                    }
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
                        useMetricUnits = useMetricUnits,
                        use24HourClock = use24HourClock,
                        autoLiveLeadHours = autoLiveLeadHours,
                        clockNowMs = nowMs,
                        originWeather = airportWeather[displayed.origin.iata.uppercase(Locale.ROOT)],
                        destinationWeather = airportWeather[displayed.destination.iata.uppercase(Locale.ROOT)],
                        isCompact = isCompact,
                        onSyncRadar = onSyncRadar,
                        onBookingRefCopied = onBookingRefCopied,
                        modifier = Modifier.padding(horizontal = if (isCompact) 12.dp else 16.dp)
                    )
                } else {
                    EmptyFlightsGuidanceBanner(
                        hasApiKey = hasApiKey,
                        autoLiveLeadHours = autoLiveLeadHours,
                        isCompact = isCompact,
                        modifier = Modifier.padding(horizontal = if (isCompact) 12.dp else 16.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Horizontal Trip Switcher Carousel (upcoming flight first)
            if (orderedFlights.isNotEmpty()) {
                Text(
                    text = "MY FLIGHTS (${orderedFlights.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(orderedFlights, key = { _, item -> item.id }) { index, item ->
                        val layover = if (index > 0) {
                            val prev = orderedFlights[index - 1]
                            val bothUpcoming = !prev.isPast && !item.isPast &&
                                prev.status != FlightStatus.LANDED && item.status != FlightStatus.LANDED
                            if (bothUpcoming) FlightClock.layoverBetweenAdjacent(prev, item) else null
                        } else null
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.animateItem(placementSpec = SkyPulseMotion.spatialSpring())
                        ) {
                            if (layover != null) {
                                TripConnectionChip(layover = layover)
                            }
                            TripSwitcherMiniCard(
                                item = item,
                                isSelected = item.id == selectedFlight?.id,
                                isLive = item.id == activeLiveFlight?.id,
                                use24HourClock = use24HourClock,
                                onClick = { onSelectFlight(item.id) },
                                modifier = Modifier.width(168.dp)
                            )
                        }
                    }
                }
            }
        }

        // Subtle frosted Pull-to-Map pill revealed during deliberate downward pull at scroll top
        if (dampedPullDp > 8f) {
            val pillAlpha = ((dampedPullDp - 8f) / 36f).coerceIn(0f, 1f)
            val pillScale = 0.90f + 0.10f * pullProgress
            val pillBg by animateColorAsState(
                targetValue = if (mapThresholdReached) colors.inverseSurface else colors.cardElevated.copy(alpha = 0.88f),
                animationSpec = SkyPulseMotion.effectSpring(),
                label = "pull_map_pill_bg"
            )
            val pillFg by animateColorAsState(
                targetValue = if (mapThresholdReached) colors.inverseOnSurface else colors.textPrimary,
                animationSpec = SkyPulseMotion.effectSpring(),
                label = "pull_map_pill_fg"
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = (16f + dampedPullDp * 0.34f).coerceAtMost(72f).dp)
                    .graphicsLayer {
                        alpha = pillAlpha
                        scaleX = pillScale
                        scaleY = pillScale
                    }
            ) {
                if (mapThresholdReached) {
                    Surface(
                        color = pillBg,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, colors.inverseSurface)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = null,
                                tint = pillFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Release for Map",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = pillFg
                            )
                        }
                    }
                } else {
                    AdaptiveFrostedCard(
                        shape = RoundedCornerShape(50),
                        hazeState = hazeState,
                        borderColor = colors.cardBorder
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = pillFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Pull further for Map",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = pillFg
                            )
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
                                colors.canvas.copy(alpha = 0.94f * topFadeAlpha),
                                colors.canvas.copy(alpha = 0.55f * topFadeAlpha),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun TripSwitcherMiniCard(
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
                text = "${item.origin.iata} → ${item.destination.iata}",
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
 * Split-pane side-by-side Flights layout for tablet landscape:
 *  - Left pane leaves the live MapLibre route map completely open (tap to expand).
 *  - Right pane holds the Settings gear, compact boarding card, and a 2-column grid of flights.
 */
@Composable
private fun TabletLandscapeFlightsScreen(
    orderedFlights: List<Flight>,
    selectedFlight: Flight?,
    activeLiveFlight: Flight?,
    isSyncingRadar: Boolean,
    hasAvailableUpdate: Boolean,
    hasApiKey: Boolean,
    useMetricUnits: Boolean,
    use24HourClock: Boolean = true,
    autoLiveLeadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS,
    clockNowMs: Long = System.currentTimeMillis(),
    airportWeather: Map<String, AirportWeather>,
    hazeState: HazeState?,
    rightPaneWidth: androidx.compose.ui.unit.Dp,
    deviceLabel: String,
    isSamsung: Boolean,
    supportsPromoted: Boolean,
    onSelectFlight: (String) -> Unit,
    onExpandMap: () -> Unit,
    onOpenSettings: () -> Unit,
    onSyncRadar: () -> Unit,
    onBookingRefCopied: (String) -> Unit = {}
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val cornerRadii = LocalDisplayCornerRadii.current
    val scrollState = rememberScrollState()

    Row(modifier = Modifier.fillMaxSize()) {
        // Left: open live MapLibre window with floating SkyPulse wordmark
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onExpandMap
                )
        ) {
            TopStatusBarFade(modifier = Modifier.align(Alignment.TopCenter))
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "SkyPulse",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    letterSpacing = (-0.5).sp
                )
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
                    color = if (activeLiveFlight != null) colors.emerald else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            // Subtle bottom-left "Tap map to explore" frosted hint
            Surface(
                color = colors.cardSurface.copy(alpha = 0.82f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 24.dp, bottom = 24.dp + cornerRadii.bottomBarExtraBottomPadding)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Map,
                        contentDescription = null,
                        tint = colors.cyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Tap map for full view",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                }
            }
        }

        // Right: sleek scrollable boarding card + 2-column side-by-side flights grid
        Box(
            modifier = Modifier
                .width(rightPaneWidth)
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.08f to colors.canvas.copy(alpha = 0.88f),
                        0.18f to colors.canvas,
                        1.0f to colors.canvas
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(
                        start = 22.dp,
                        end = 20.dp + cornerRadii.bottomBarExtraHorizontalPadding,
                        top = 10.dp,
                        bottom = 112.dp + cornerRadii.bottomBarExtraBottomPadding
                    ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header row with section label + Settings gear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ACTIVE FLIGHT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        color = colors.textSecondary
                    )
                    Box {
                        LiquidGlassCircleButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            onClick = onOpenSettings,
                            size = 42.dp,
                            iconSize = 20.dp,
                            hazeState = hazeState
                        )
                        if (hasAvailableUpdate) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 2.dp, end = 2.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(colors.emerald)
                            )
                        }
                    }
                }

                // Boarding card
                AnimatedContent(
                    targetState = selectedFlight?.id,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (slideInVertically(SkyPulseMotion.utilitySpring()) { it / 18 } +
                                scaleIn(initialScale = 0.975f, animationSpec = SkyPulseMotion.utilitySpring()) +
                                fadeIn(SkyPulseMotion.utilityFadeTween())) togetherWith
                                (slideOutVertically(SkyPulseMotion.utilitySpring()) { -it / 22 } +
                                    scaleOut(targetScale = 0.98f, animationSpec = SkyPulseMotion.utilitySpring()) +
                                    fadeOut(SkyPulseMotion.tabExitTween()))
                        }
                    },
                    label = "tablet_selected_flight_transition"
                ) { targetId ->
                    val displayed = orderedFlights.firstOrNull { it.id == targetId } ?: selectedFlight
                    if (displayed != null) {
                        val isThisLive = activeLiveFlight?.id == displayed.id
                        ActiveFlightBoardingCard(
                            flight = displayed,
                            isLiveActive = isThisLive,
                            isSyncingRadar = isSyncingRadar,
                            useMetricUnits = useMetricUnits,
                            use24HourClock = use24HourClock,
                            autoLiveLeadHours = autoLiveLeadHours,
                            clockNowMs = clockNowMs,
                            originWeather = airportWeather[displayed.origin.iata.uppercase(Locale.ROOT)],
                            destinationWeather = airportWeather[displayed.destination.iata.uppercase(Locale.ROOT)],
                            isCompact = true,
                            onSyncRadar = onSyncRadar,
                            onBookingRefCopied = onBookingRefCopied
                        )
                    } else {
                        EmptyFlightsGuidanceBanner(
                            hasApiKey = hasApiKey,
                            autoLiveLeadHours = autoLiveLeadHours,
                            isCompact = true
                        )
                    }
                }

                // Side-by-side 2-column grid of smaller flight cards
                if (orderedFlights.isNotEmpty()) {
                    Text(
                        text = "MY FLIGHTS (${orderedFlights.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        color = colors.textSecondary
                    )
                    orderedFlights.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { item ->
                                TripSwitcherMiniCard(
                                    item = item,
                                    isSelected = item.id == selectedFlight?.id,
                                    isLive = item.id == activeLiveFlight?.id,
                                    use24HourClock = use24HourClock,
                                    onClick = { onSelectFlight(item.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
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

@Composable
private fun ActiveFlightBoardingCard(
    flight: Flight,
    isLiveActive: Boolean,
    isSyncingRadar: Boolean,
    useMetricUnits: Boolean,
    use24HourClock: Boolean = true,
    autoLiveLeadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS,
    clockNowMs: Long = System.currentTimeMillis(),
    originWeather: AirportWeather?,
    destinationWeather: AirportWeather?,
    isCompact: Boolean,
    onSyncRadar: () -> Unit,
    onBookingRefCopied: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val cornerRadii = LocalDisplayCornerRadii.current
    val animatedProgress by animateFloatAsState(
        targetValue = (flight.progressPercent.coerceIn(0, 100)) / 100f,
        animationSpec = if (reducedMotion) snap() else SkyPulseMotion.gentleSpring(),
        label = "card_progress_bar"
    )
    var wasSyncingRadar by remember { mutableStateOf(isSyncingRadar) }
    var showSyncedBeat by remember { mutableStateOf(false) }
    LaunchedEffect(isSyncingRadar) {
        if (SkyPulseMotionSpec.shouldTriggerSyncCompleteBeat(wasSyncingRadar, isSyncingRadar)) {
            showSyncedBeat = true
            delay(SkyPulseMotionSpec.RADAR_SYNCED_BEAT_MS)
            showSyncedBeat = false
        }
        wasSyncingRadar = isSyncingRadar
    }
    val tnum = remember { TextStyle(fontFeatureSettings = "tnum") }

    Surface(
        color = colors.cardSurface,
        shape = RoundedCornerShape(cornerRadii.cardCornerRadius),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = SkyPulseMotion.spatialSpring())
    ) {
        Column(
            modifier = Modifier.padding(if (isCompact) 16.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 11.dp else 14.dp)
        ) {
            // Header: Flight Number + Airline + Status Pill (gate & aircraft live once in the grid below)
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
                        color = colors.textPrimary
                    )
                    Text(
                        text = flight.airlineName,
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                val (pillBg, pillFg, pillText) = when {
                    flight.status == FlightStatus.CANCELLED ->
                        Triple(colors.rose.copy(alpha = 0.16f), colors.rose, "CANCELLED")
                    !flight.isOnTime ->
                        Triple(colors.rose.copy(alpha = 0.16f), colors.rose, "+${flight.delayMinutes}M")
                    else ->
                        Triple(colors.emeraldDim, colors.emerald, "ON TIME")
                }

                val isInFlight = flight.status == FlightStatus.IN_FLIGHT
                Surface(
                    color = pillBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, pillFg.copy(alpha = 0.35f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        if (isInFlight) {
                            InFlightRadarPingIndicator(
                                color = pillFg,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = pillText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            color = pillFg,
                            maxLines = 1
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
                        color = colors.textPrimary,
                        letterSpacing = (-1).sp,
                        maxLines = 1
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FlightTakeoff,
                            contentDescription = "Departure time",
                            tint = colors.emerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = flight.formatDepartureTime(use24HourClock),
                            style = tnum,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (flight.isOnTime) colors.emerald else colors.rose
                        )
                    }
                    Text(
                        text = flight.origin.city,
                        fontSize = 11.sp,
                        color = colors.textSecondary,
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
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = flight.status.label,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = colors.textSecondary,
                        maxLines = 1
                    )
                }

                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                    Text(
                        text = flight.destination.iata,
                        fontSize = if (isCompact) 32.sp else 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                        letterSpacing = (-1).sp,
                        maxLines = 1
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FlightLand,
                            contentDescription = "Arrival time",
                            tint = colors.cyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock),
                            style = tnum,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = flight.destination.city,
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Compact Origin METAR + Destination Weather & Live Local Clock Pills (100% offline-ready)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (originWeather != null) {
                    AirportWeatherBadge(
                        weather = originWeather,
                        useMetricUnits = useMetricUnits,
                        compact = isCompact,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Spacer(Modifier.width(8.dp))
                DestinationWeatherTimeBadge(
                    airport = flight.destination,
                    weather = destinationWeather,
                    nowMs = clockNowMs,
                    useMetricUnits = useMetricUnits,
                    use24HourClock = use24HourClock,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            // Terminal / Gate / Baggage / Seat + Boarding / Arr Gate / Duration / Aircraft 2x4 grid
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.cardElevated, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InfoSlot("TERMINAL", formatTerminalShort(flight.terminal), modifier = Modifier.weight(1f))
                    InfoSlot("GATE", flight.gate.ifBlank { "—" }, modifier = Modifier.weight(1f))
                    InfoSlot("BAGGAGE", flight.baggageBelt.ifBlank { "—" }, modifier = Modifier.weight(1f))
                    InfoSlot("SEAT", flight.seat.ifBlank { "—" }, modifier = Modifier.weight(1f))
                }
                HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.65f), thickness = 0.5.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val formattedBoarding = flight.formatBoardingTime(use24HourClock)
                    val boardingLabel = if (flight.hasExplicitBoardingTime) formattedBoarding else "~$formattedBoarding"
                    InfoSlot(
                        label = "BOARDING",
                        value = boardingLabel,
                        valueColor = if (flight.status == FlightStatus.BOARDING) colors.amber else colors.textPrimary,
                        useTabularNums = true,
                        modifier = Modifier.weight(1f)
                    )
                    val (arrSlotLabel, arrSlotValue) = when {
                        flight.arrivalGate.isNotBlank() -> "ARR GATE" to flight.arrivalGate
                        flight.arrivalTerminal.isNotBlank() -> "ARR TERM" to formatTerminalShort(flight.arrivalTerminal)
                        else -> "ARR GATE" to "—"
                    }
                    InfoSlot(arrSlotLabel, arrSlotValue, modifier = Modifier.weight(1f))
                    InfoSlot("DURATION", flight.formattedDuration, useTabularNums = true, modifier = Modifier.weight(1f))
                    InfoSlot(
                        label = "AIRCRAFT",
                        value = flight.aircraftType.ifBlank { flight.displayRegistration.ifBlank { "—" } },
                        enableMarquee = true,
                        modifier = Modifier.weight(1f)
                    )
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
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = flight.formattedTimeRemaining,
                        style = tnum,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.emerald,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.progressTrack)
                ) {
                    val progressColor = when {
                        flight.status == FlightStatus.CANCELLED || !flight.isOnTime -> colors.rose
                        flight.status == FlightStatus.BOARDING -> colors.amber
                        else -> colors.emerald
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                            .background(progressColor)
                    )
                }
            }

            if (flight.inboundAircraftNote.isNotBlank() || flight.bookingRef.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.cardElevated, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = flight.inboundAircraftNote.ifBlank { flight.sourceNote },
                        fontSize = 11.sp,
                        color = colors.emerald,
                        modifier = Modifier.weight(1f)
                    )
                    if (flight.bookingRef.isNotBlank()) {
                        val pnr = flight.bookingRef.trim()
                        val copyContext = LocalContext.current
                        val copyHaptic = LocalHapticFeedback.current
                        val copyInteraction = remember { MutableInteractionSource() }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = colors.cardSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.6.dp, colors.cardBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .bouncyPress(copyInteraction, pressedScale = 0.94f)
                                .clickable(
                                    interactionSource = copyInteraction,
                                    indication = null,
                                    onClickLabel = "Copy booking ref $pnr"
                                ) {
                                    runCatching {
                                        val cm = copyContext.getSystemService(ClipboardManager::class.java)
                                        cm?.setPrimaryClip(ClipData.newPlainText("Booking Ref", pnr))
                                    }
                                    copyHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onBookingRefCopied(pnr)
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "PNR $pnr",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy booking ref",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f))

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
                        else -> "Live tracking starts ${autoLiveLeadHours}h before departure"
                    },
                    fontSize = 11.sp,
                    color = if (isLiveActive) colors.emerald else colors.textSecondary,
                    fontWeight = if (isLiveActive) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                val context = LocalContext.current
                val calInteraction = remember { MutableInteractionSource() }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Opt-in Calendar write-back via ACTION_INSERT (zero WRITE_CALENDAR permission)
                    Surface(
                        onClick = {
                            val title = "${flight.flightNumber} • ${flight.origin.iata} → ${flight.destination.iata}"
                            val desc = buildString {
                                append(flight.airlineName)
                                if (flight.terminal.isNotBlank()) append("\nTerminal: ${flight.terminal}")
                                if (flight.gate.isNotBlank()) append("\nGate: ${flight.gate}")
                                if (flight.seat.isNotBlank()) append("\nSeat: ${flight.seat}")
                                if (flight.bookingRef.isNotBlank()) append("\nPNR: ${flight.bookingRef}")
                            }
                            val insertIntent = Intent(Intent.ACTION_INSERT).apply {
                                data = CalendarContract.Events.CONTENT_URI
                                putExtra(CalendarContract.Events.TITLE, title)
                                putExtra(CalendarContract.Events.DESCRIPTION, desc)
                                putExtra(CalendarContract.Events.EVENT_LOCATION, "${flight.origin.name} (${flight.origin.iata})")
                                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, flight.departureEpochMs)
                                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, flight.arrivalEpochMs)
                            }
                            runCatching { context.startActivity(insertIntent) }
                        },
                        interactionSource = calInteraction,
                        color = colors.cardElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.bouncyPress(calInteraction, pressedScale = 0.94f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EventAvailable,
                                contentDescription = "Add to Calendar",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    val radarInteraction = remember { MutableInteractionSource() }
                    val radarTint by animateColorAsState(
                        targetValue = if (showSyncedBeat) colors.emerald else colors.textPrimary,
                        animationSpec = if (reducedMotion) snap() else SkyPulseMotion.effectSpring(),
                        label = "radar_sync_tint"
                    )
                    Surface(
                        onClick = {
                            showSyncedBeat = false
                            onSyncRadar()
                        },
                        enabled = !isSyncingRadar,
                        interactionSource = radarInteraction,
                        color = colors.cardElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (showSyncedBeat) colors.emerald.copy(alpha = 0.55f) else colors.cardBorder),
                        modifier = Modifier.bouncyPress(radarInteraction, pressedScale = 0.94f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AnimatedContent(
                                targetState = when {
                                    isSyncingRadar -> 1
                                    showSyncedBeat -> 2
                                    else -> 0
                                },
                                transitionSpec = {
                                    if (reducedMotion) {
                                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                    } else {
                                        (fadeIn(SkyPulseMotion.utilityFadeTween()) +
                                            scaleIn(initialScale = 0.72f, animationSpec = SkyPulseMotion.snappySpring())) togetherWith
                                            (fadeOut(SkyPulseMotion.tabExitTween()) +
                                                scaleOut(targetScale = 0.72f, animationSpec = SkyPulseMotion.tabExitTween()))
                                    }
                                },
                                label = "radar_sync_icon"
                            ) { state ->
                                when (state) {
                                    1 -> CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = colors.textPrimary)
                                    2 -> Icon(Icons.Rounded.CheckCircle, contentDescription = "Synced", tint = colors.emerald, modifier = Modifier.size(15.dp))
                                    else -> Icon(Icons.Rounded.Radar, contentDescription = "Refresh radar", tint = colors.textPrimary, modifier = Modifier.size(15.dp))
                                }
                            }
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (showSyncedBeat) "Synced" else "Refresh",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = radarTint
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFlightArcBeacon(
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
private fun InFlightRadarPingIndicator(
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
private fun AirportWeatherBadge(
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
private fun DestinationWeatherTimeBadge(
    airport: Airport,
    weather: AirportWeather?,
    nowMs: Long,
    useMetricUnits: Boolean,
    use24HourClock: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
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
private fun InfoSlot(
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
private fun TripConnectionChip(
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
