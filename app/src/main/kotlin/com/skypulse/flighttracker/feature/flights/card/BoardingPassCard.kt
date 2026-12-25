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
import androidx.compose.material.icons.rounded.QrCode2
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
import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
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
internal fun ActiveFlightBoardingCard(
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
    hasAirLabsKey: Boolean = true,
    onOpenAirLabsOnboarding: () -> Unit = {},
    onSyncRadar: () -> Unit,
    onBookingRefCopied: (String) -> Unit = {},
    onOpenYourPlane: (Flight) -> Unit = {},
    onOpenGatePass: (Flight) -> Unit = {},
    onOpenWeatherDetail: (Airport, AirportWeather?) -> Unit = { _, _ -> },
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
                            contentDescription = stringResource(R.string.cd_departure_time),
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
                            contentDescription = stringResource(R.string.cd_arrival_time),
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

            // Symmetric Origin & Destination Weather + Live Local Clock Pills (100% offline-ready)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DestinationWeatherTimeBadge(
                    airport = flight.origin,
                    weather = originWeather,
                    nowMs = clockNowMs,
                    useMetricUnits = useMetricUnits,
                    use24HourClock = use24HourClock,
                    onClick = { onOpenWeatherDetail(flight.origin, originWeather) },
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(8.dp))
                DestinationWeatherTimeBadge(
                    airport = flight.destination,
                    weather = destinationWeather,
                    nowMs = clockNowMs,
                    useMetricUnits = useMetricUnits,
                    use24HourClock = use24HourClock,
                    onClick = { onOpenWeatherDetail(flight.destination, destinationWeather) },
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
                        label = stringResource(R.string.card_boarding),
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
                    val hasAircraftInfo = flight.aircraftType.isNotBlank() ||
                        flight.tailNumber.isNotBlank() ||
                        !flight.aircraftRegistration.isNullOrBlank() ||
                        !flight.icao24Hex.isNullOrBlank()
                    val planeHaptic = LocalHapticFeedback.current
                    InfoSlot(
                        label = if (hasAircraftInfo) "${stringResource(R.string.card_aircraft)} ›" else stringResource(R.string.card_aircraft),
                        value = flight.aircraftType.ifBlank { flight.displayRegistration.ifBlank { "—" } },
                        enableMarquee = true,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .then(
                                if (hasAircraftInfo) {
                                    Modifier.clickable {
                                        planeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenYourPlane(flight)
                                    }
                                } else Modifier
                            )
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
                            "${"%,d".format(java.util.Locale.US, flight.altitudeFeet)} ft • ${flight.speedKnots} kts"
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
                        text = if (flight.isCheckInOpen) {
                            "${stringResource(R.string.status_checkin_open)} · ${flight.formattedTimeRemaining}"
                        } else {
                            flight.formattedTimeRemaining
                        },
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
                                    contentDescription = stringResource(R.string.cd_copy_pnr),
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f))

            val inboundDelay = flight.inboundDelayMinutes
            if (inboundDelay != null && inboundDelay > 0 && !flight.isPast &&
                (flight.status == FlightStatus.SCHEDULED || flight.status == FlightStatus.BOARDING || flight.status == FlightStatus.DELAYED)
            ) {
                Surface(
                    color = colors.amber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Inbound plane running ~${inboundDelay}m late",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.amber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (!hasAirLabsKey && !flight.isPast) {
                Text(
                    text = "Connect a free AirLabs key for live gates, schedules & tracking ›",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.cyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAirLabsOnboarding() }
                        .padding(vertical = 2.dp)
                )
            }

            // Clean production footer: auto live-tracking status + subtle Radar Refresh button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val updatedAgoText = flight.lastUpdatedEpochMs?.let { updatedMs ->
                    val minsAgo = ((clockNowMs - updatedMs) / 60_000L).coerceAtLeast(0L)
                    if (minsAgo >= 15L) " · Updated ${minsAgo}m ago" else ""
                }.orEmpty()
                Text(
                    text = when {
                        isLiveActive -> "Live tracking active in Now Bar$updatedAgoText"
                        flight.isPast -> "Flight completed"
                        else -> "Live tracking starts ${autoLiveLeadHours}h before departure$updatedAgoText"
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
                    if (!flight.bcbpRaw.isNullOrBlank()) {
                        val barcodeInteraction = remember { MutableInteractionSource() }
                        val barcodeHaptic = LocalHapticFeedback.current
                        Surface(
                            onClick = {
                                barcodeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenGatePass(flight)
                            },
                            interactionSource = barcodeInteraction,
                            color = colors.cardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.bouncyPress(barcodeInteraction, pressedScale = 0.94f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = "Gate Pass Barcode",
                                    tint = colors.emerald,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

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
                                contentDescription = stringResource(R.string.cd_add_calendar),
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
                                    2 -> Icon(Icons.Rounded.CheckCircle, contentDescription = stringResource(R.string.cd_synced), tint = colors.emerald, modifier = Modifier.size(15.dp))
                                    else -> Icon(Icons.Rounded.Radar, contentDescription = stringResource(R.string.cd_refresh_radar), tint = colors.textPrimary, modifier = Modifier.size(15.dp))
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
