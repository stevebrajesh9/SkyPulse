package com.skypulse.flighttracker.feature.importexport.share

import android.Manifest
import android.content.Intent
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
import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.feature.settings.airlabs.logic.AirLabsOnboardingLogic
import com.skypulse.flighttracker.core.updater.AppUpdateState
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateController
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateControllerFactory
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateState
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

@Composable
internal fun ImportSharedFlightSheet(
    payload: SharedFlightPayload?,
    isDuplicate: Boolean,
    use24HourClock: Boolean = true,
    onConfirmAdd: (SharedFlightPayload) -> Unit,
    onOpenFractionChanged: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    var lastPayload by remember { mutableStateOf<SharedFlightPayload?>(null) }
    SideEffect { if (payload != null) lastPayload = payload }
    val target = payload ?: lastPayload
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH) }
    val timeFmt = remember(use24HourClock) {
        DateTimeFormatter.ofPattern(if (use24HourClock) "HH:mm" else "h:mm a", Locale.ENGLISH)
    }

    AppleSheetOverlay(
        visible = payload != null,
        onDismiss = onDismiss,
        onOpenFractionChanged = onOpenFractionChanged,
        heightFraction = 0.56f
    ) { requestClose ->
        SheetHeader(
            title = stringResource(R.string.import_shared_title),
            subtitle = stringResource(R.string.import_shared_sub),
            onClose = requestClose
        )
        if (target != null) {
            val depZone = remember(target.orgTz) {
                runCatching { ZoneId.of(target.orgTz) }.getOrDefault(ZoneId.systemDefault())
            }
            val arrZone = remember(target.dstTz) {
                runCatching { ZoneId.of(target.dstTz) }.getOrDefault(depZone)
            }
            val depZdt = remember(target.departureEpochMs, depZone) {
                Instant.ofEpochMilli(target.departureEpochMs).atZone(depZone)
            }
            val arrZdt = remember(target.arrivalEpochMs, arrZone) {
                Instant.ofEpochMilli(target.arrivalEpochMs).atZone(arrZone)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isDuplicate) {
                    Surface(
                        color = colors.cyanDim,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Matches saved flight · Will update",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.cyan
                            )
                        }
                    }
                }

                Surface(
                    color = colors.cardSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = target.flightNumber,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = target.airlineName,
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${target.originIata} → ${target.destinationIata}",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary
                        )
                        if (target.orgCity.isNotBlank() || target.dstCity.isNotBlank()) {
                            Text(
                                text = "${target.orgCity.ifBlank { target.originIata }} to ${target.dstCity.ifBlank { target.destinationIata }}",
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = "${depZdt.format(dateFmt)} • ${depZdt.format(timeFmt)} → ${arrZdt.format(timeFmt)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary
                        )
                        val extras = buildList {
                            if (target.terminal.isNotBlank()) add("Term ${target.terminal}")
                            if (target.gate.isNotBlank()) add("Gate ${target.gate}")
                            if (target.aircraftType.isNotBlank()) add(target.aircraftType)
                            if (target.seat.isNotBlank()) add("Seat ${target.seat}")
                            if (target.bookingRef.isNotBlank()) add("PNR ${target.bookingRef}")
                        }.joinToString(" • ")
                        if (extras.isNotBlank()) {
                            Text(extras, fontSize = 11.sp, color = colors.textMuted)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = requestClose,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.weight(0.9f).height(48.dp)
                    ) {
                        Text(stringResource(R.string.action_cancel), fontSize = 14.sp, color = colors.textSecondary)
                    }
                    Button(
                        onClick = { onConfirmAdd(target) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.inverseSurface,
                            contentColor = colors.inverseOnSurface
                        ),
                        modifier = Modifier.weight(1.3f).height(48.dp)
                    ) {
                        Text(
                            text = if (isDuplicate) "Update Existing" else "Add to My Flights",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
