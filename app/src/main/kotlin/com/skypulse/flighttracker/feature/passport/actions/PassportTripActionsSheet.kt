package com.skypulse.flighttracker.feature.passport.actions

import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.format.FlightFormatters

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import com.skypulse.flighttracker.feature.importexport.calendar.FlightCalendarExporter
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.feature.settings.airlabs.logic.AirLabsOnboardingLogic
import com.skypulse.flighttracker.core.updater.AppUpdateState
import com.skypulse.flighttracker.feature.importexport.share.FlightShareCodec
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateController
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateControllerFactory
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateState
import com.skypulse.flighttracker.feature.importexport.share.SharedFlightPayload
import com.skypulse.flighttracker.feature.live.scheduler.FlightLiveScheduler
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.ui.animation.launch.ColdStartAnimationGuard
import com.skypulse.flighttracker.ui.animation.launch.ColdStartLaunchOverlay
import com.skypulse.flighttracker.core.state.SkyPulseViewModel
import com.skypulse.flighttracker.core.state.StatusBanner
import com.skypulse.flighttracker.feature.addflight.sheet.AddFlightBottomSheet
import com.skypulse.flighttracker.app.LauncherShortcuts
import com.skypulse.flighttracker.app.ShortcutDestination
import com.skypulse.flighttracker.feature.addflight.sheet.AddFlightInitialMode
import com.skypulse.flighttracker.feature.settings.airlabs.ui.AirLabsOnboardingSheet
import com.skypulse.flighttracker.ui.design.sheets.AppleSheetOverlay
import com.skypulse.flighttracker.feature.settings.attributions.AttributionsSheet
import com.skypulse.flighttracker.ui.design.controls.FlightDateSelector
import com.skypulse.flighttracker.ui.design.surface.LiquidGlassCircleButton
import com.skypulse.flighttracker.ui.design.surface.LiquidGlassSurface
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii
import com.skypulse.flighttracker.feature.map.renderer.MapTileSource
import com.skypulse.flighttracker.ui.design.surface.ProvideDisplayCornerRadii
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.feature.map.renderer.SkyPulseMapView
import com.skypulse.flighttracker.ui.design.controls.skyPulseTextFieldColors
import com.skypulse.flighttracker.feature.flights.screen.FlightsScreen
import com.skypulse.flighttracker.feature.map.hud.MapScreen
import com.skypulse.flighttracker.feature.passport.screen.PassportScreen
import com.skypulse.flighttracker.feature.settings.screen.SettingsScreen
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.ProvideReducedBlur
import com.skypulse.flighttracker.ui.animation.specs.ProvideReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.design.theme.applySkyPulseSystemBarAppearance
import com.skypulse.flighttracker.ui.design.theme.enableSkyPulseEdgeToEdge
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.design.theme.rememberSkyPulseLayoutMetrics
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

internal enum class TripActionSheetMode { MENU, EDIT, SHARE }

internal fun parseEditClockTime(input: String): LocalTime? {
    val s = input.trim()
    val m = Regex("^(\\d{1,2}):(\\d{2})$").find(s) ?: return null
    val h = m.groupValues[1].toIntOrNull() ?: return null
    val min = m.groupValues[2].toIntOrNull() ?: return null
    return runCatching { LocalTime.of(h, min) }.getOrNull()
}

@Composable
internal fun PassportTripActionsSheet(
    flight: Flight?,
    use24HourClock: Boolean = true,
    onSaveEdits: (
        flightId: String,
        departureDate: LocalDate,
        departureLocal: LocalTime,
        arrivalLocal: LocalTime?,
        terminal: String,
        gate: String,
        arrivalTerminal: String,
        arrivalGate: String,
        baggageBelt: String,
        seat: String,
        bookingRef: String,
        aircraftType: String
    ) -> Unit,
    onShareLink: (Flight, Boolean) -> Unit,
    onShareCsv: (Flight) -> Unit,
    onDeleteFlight: (String) -> Unit,
    onOpenFractionChanged: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    var lastFlight by remember { mutableStateOf<Flight?>(null) }
    SideEffect { if (flight != null) lastFlight = flight }
    val target = flight ?: lastFlight

    var mode by remember(flight?.id) { mutableStateOf(TripActionSheetMode.MENU) }
    var includePrivate by remember(flight?.id) { mutableStateOf(false) }
    var confirmDelete by remember(flight?.id) { mutableStateOf(false) }

    val time24Fmt = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH) }
    val initialDepZdt = remember(target?.id, target?.departureEpochMs) {
        target?.let { Instant.ofEpochMilli(it.departureEpochMs).atZone(it.origin.zone) }
    }
    val initialArrZdt = remember(target?.id, target?.arrivalEpochMs) {
        target?.let { Instant.ofEpochMilli(it.arrivalEpochMs).atZone(it.destination.zone) }
    }

    var editDate by remember(target?.id) { mutableStateOf(initialDepZdt?.toLocalDate() ?: LocalDate.now()) }
    var editDepTime by remember(target?.id) { mutableStateOf(initialDepZdt?.toLocalTime()?.format(time24Fmt) ?: "09:00") }
    var editArrTime by remember(target?.id) { mutableStateOf(initialArrZdt?.toLocalTime()?.format(time24Fmt).orEmpty()) }
    var editTerminal by remember(target?.id) { mutableStateOf(target?.terminal.orEmpty()) }
    var editGate by remember(target?.id) { mutableStateOf(target?.gate.orEmpty()) }
    var editArrTerminal by remember(target?.id) { mutableStateOf(target?.arrivalTerminal.orEmpty()) }
    var editArrGate by remember(target?.id) { mutableStateOf(target?.arrivalGate.orEmpty()) }
    var editBelt by remember(target?.id) { mutableStateOf(target?.baggageBelt.orEmpty()) }
    var editSeat by remember(target?.id) { mutableStateOf(target?.seat.orEmpty()) }
    var editPnr by remember(target?.id) { mutableStateOf(target?.bookingRef.orEmpty()) }
    var editAircraft by remember(target?.id) { mutableStateOf(target?.aircraftType.orEmpty()) }
    var editError by remember(target?.id) { mutableStateOf<String?>(null) }

    AppleSheetOverlay(
        visible = flight != null,
        onDismiss = onDismiss,
        onOpenFractionChanged = onOpenFractionChanged,
        heightFraction = if (mode == TripActionSheetMode.EDIT) 0.88f else 0.54f
    ) { requestClose ->
        BackHandler(enabled = flight != null && mode != TripActionSheetMode.MENU) {
            mode = TripActionSheetMode.MENU
            editError = null
        }

        SheetHeader(
            title = when (mode) {
                TripActionSheetMode.MENU -> "Trip Actions"
                TripActionSheetMode.EDIT -> stringResource(R.string.passport_action_edit)
                TripActionSheetMode.SHARE -> stringResource(R.string.passport_action_share)
            },
            subtitle = target?.let { "${it.flightNumber} • ${it.origin.iata} → ${it.destination.iata}" },
            onBack = if (mode != TripActionSheetMode.MENU) {
                {
                    mode = TripActionSheetMode.MENU
                    editError = null
                }
            } else null,
            onClose = requestClose
        )

        if (target != null) {
            when (mode) {
                TripActionSheetMode.MENU -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = colors.cardSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = FlightFormatters.routeLabel(target.origin.iata, target.destination.iata),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "${target.flightNumber} • ${target.airlineName}",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = "${target.flightDate} • Dep ${target.formatDepartureTime(use24HourClock)} → Arr ${target.formatArrivalTime(use24HourClock)}",
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        Surface(
                            color = colors.cardSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                TripActionRow(
                                    icon = Icons.Rounded.Edit,
                                    title = stringResource(R.string.passport_action_edit),
                                    subtitle = stringResource(R.string.passport_action_edit_sub),
                                    tint = colors.textPrimary,
                                    onClick = { mode = TripActionSheetMode.EDIT }
                                )
                                androidx.compose.material3.HorizontalDivider(
                                    modifier = Modifier.padding(start = 52.dp),
                                    color = colors.cardBorder.copy(alpha = 0.65f)
                                )
                                TripActionRow(
                                    icon = Icons.Rounded.Share,
                                    title = stringResource(R.string.passport_action_share),
                                    subtitle = stringResource(R.string.passport_action_share_sub),
                                    tint = colors.textPrimary,
                                    onClick = { mode = TripActionSheetMode.SHARE }
                                )
                                androidx.compose.material3.HorizontalDivider(
                                    modifier = Modifier.padding(start = 52.dp),
                                    color = colors.cardBorder.copy(alpha = 0.65f)
                                )
                                val actionContext = LocalContext.current
                                val actionHaptic = LocalHapticFeedback.current
                                val copiedToast = stringResource(R.string.passport_action_copy_summary_done)
                                TripActionRow(
                                    icon = Icons.Rounded.ContentCopy,
                                    title = stringResource(R.string.passport_action_copy_summary),
                                    subtitle = stringResource(R.string.passport_action_copy_summary_sub),
                                    tint = colors.textPrimary,
                                    onClick = {
                                        val summary = FlightShareCodec.buildPlainTextSummary(target, use24HourClock)
                                        runCatching {
                                            val cm = actionContext.getSystemService(ClipboardManager::class.java)
                                            cm?.setPrimaryClip(ClipData.newPlainText(target.flightNumber, summary))
                                        }
                                        actionHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        Toast.makeText(actionContext, copiedToast, Toast.LENGTH_SHORT).show()
                                        requestClose()
                                    }
                                )
                                androidx.compose.material3.HorizontalDivider(
                                    modifier = Modifier.padding(start = 52.dp),
                                    color = colors.cardBorder.copy(alpha = 0.65f)
                                )
                                TripActionRow(
                                    icon = Icons.Rounded.CalendarMonth,
                                    title = stringResource(R.string.passport_action_add_calendar),
                                    subtitle = stringResource(R.string.passport_action_add_calendar_sub),
                                    tint = colors.textPrimary,
                                    onClick = {
                                        runCatching {
                                            actionContext.startActivity(
                                                FlightCalendarExporter.buildInsertIntent(target, use24HourClock)
                                            )
                                        }
                                        requestClose()
                                    }
                                )
                                androidx.compose.material3.HorizontalDivider(
                                    modifier = Modifier.padding(start = 52.dp),
                                    color = colors.cardBorder.copy(alpha = 0.65f)
                                )
                                TripActionRow(
                                    icon = Icons.Rounded.DeleteOutline,
                                    title = stringResource(R.string.passport_action_delete),
                                    subtitle = stringResource(R.string.passport_action_delete_sub),
                                    tint = colors.rose,
                                    onClick = { confirmDelete = true }
                                )
                            }
                        }
                    }
                }

                TripActionSheetMode.EDIT -> {
                    val fieldColors = skyPulseTextFieldColors(focusedAccent = colors.textPrimary)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FlightDateSelector(
                            selectedDate = editDate,
                            onDateSelected = {
                                editDate = it
                                editError = null
                            },
                            label = "DEPARTURE DATE"
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editDepTime,
                                onValueChange = { editDepTime = it; editError = null },
                                label = { Text("Dep (HH:mm)") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editArrTime,
                                onValueChange = { editArrTime = it; editError = null },
                                label = { Text("Arr (HH:mm)") },
                                placeholder = { Text("Auto") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editTerminal,
                                onValueChange = { editTerminal = it },
                                label = { Text("Terminal") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editGate,
                                onValueChange = { editGate = it.uppercase() },
                                label = { Text("Gate") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editArrTerminal,
                                onValueChange = { editArrTerminal = it },
                                label = { Text("Arr Terminal") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editArrGate,
                                onValueChange = { editArrGate = it.uppercase() },
                                label = { Text("Arr Gate") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editBelt,
                                onValueChange = { editBelt = it.uppercase() },
                                label = { Text("Baggage Belt") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editSeat,
                                onValueChange = { editSeat = it.uppercase() },
                                label = { Text("Seat") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editPnr,
                                onValueChange = { editPnr = it.uppercase() },
                                label = { Text("Booking Ref (PNR)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editAircraft,
                                onValueChange = { editAircraft = it },
                                label = { Text("Aircraft") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (editError != null) {
                            Text(editError.orEmpty(), fontSize = 12.sp, color = colors.rose, fontWeight = FontWeight.Medium)
                        }

                        Button(
                            onClick = {
                                val parsedDep = parseEditClockTime(editDepTime)
                                val parsedArr = if (editArrTime.isBlank()) null else parseEditClockTime(editArrTime)
                                when {
                                    parsedDep == null -> editError = "Enter departure time in 24h HH:mm format."
                                    editArrTime.isNotBlank() && parsedArr == null -> editError = "Enter arrival time as HH:mm or leave blank."
                                    else -> {
                                        onSaveEdits(
                                            target.id,
                                            editDate,
                                            parsedDep,
                                            parsedArr,
                                            editTerminal,
                                            editGate,
                                            editArrTerminal,
                                            editArrGate,
                                            editBelt,
                                            editSeat,
                                            editPnr,
                                            editAircraft
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.inverseSurface,
                                contentColor = colors.inverseOnSurface
                            ),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text(stringResource(R.string.action_save_changes), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                TripActionSheetMode.SHARE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.cardElevated, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.share_include_private),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.share_include_private_sub),
                                    fontSize = 11.sp,
                                    color = colors.textSecondary
                                )
                            }
                            Switch(
                                checked = includePrivate,
                                onCheckedChange = { includePrivate = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.inverseOnSurface,
                                    checkedTrackColor = colors.emerald,
                                    uncheckedThumbColor = colors.textSecondary,
                                    uncheckedTrackColor = colors.cardElevated,
                                    uncheckedBorderColor = colors.cardBorder
                                )
                            )
                        }

                        Button(
                            onClick = { onShareLink(target, includePrivate) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.inverseSurface,
                                contentColor = colors.inverseOnSurface
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.share_link_cta), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { onShareCsv(target) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.share_csv_cta), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete && target != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.sheetBackground,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text(stringResource(R.string.passport_remove_title, target.flightNumber)) },
            text = {
                Text(stringResource(R.string.passport_remove_body, target.origin.iata, target.destination.iata, target.flightDate))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDeleteFlight(target.id)
                    }
                ) {
                    Text(stringResource(R.string.action_remove), color = colors.rose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
internal fun TripActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.cardElevated)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = tint)
            Text(subtitle, fontSize = 11.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
