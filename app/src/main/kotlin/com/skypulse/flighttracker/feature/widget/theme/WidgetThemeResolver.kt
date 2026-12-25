package com.skypulse.flighttracker.feature.widget.theme

import com.skypulse.flighttracker.core.model.format.FlightFormatters

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.glance.unit.ColorProvider as FixedColorProvider
import com.skypulse.flighttracker.app.MainActivity
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import kotlinx.serialization.json.Json
import java.io.File
import com.skypulse.flighttracker.feature.widget.receivers.SkyPulseWidget2x1Receiver
import com.skypulse.flighttracker.feature.widget.receivers.SkyPulseWidget2x2Receiver
import com.skypulse.flighttracker.feature.widget.receivers.SkyPulseWidget4x2Receiver

/** User-selectable widget surface theme persisted per appWidgetId. Default is [TRANSPARENT]. */
enum class WidgetTheme(val storageKey: String, val label: String) {
    TRANSPARENT("transparent", "Transparent"),
    BLACK("black", "Black"),
    WHITE("white", "White"),
    RED_DOT("red_dot", "REDdOt"),
    SYSTEM("system", "System")
}

/** Distinct widget receivers exposed in the One UI / launcher Widgets picker. */
enum class WidgetFormFactor(
    val key: String,
    val label: String,
    val cornerRadiusDp: Int
) {
    SIZE_2X1("2x1", "2×1 Pill", 44),
    SIZE_2X2("2x2", "2×2 Squircle", 28),
    SIZE_4X2("4x2", "4×2 Medium", 28),
    SIZE_4X3("4x3", "4×3 Banner", 28)
}

/** Pure-Kotlin ARGB color palette for widget rendering & JVM unit tests. */
data class WidgetPalette(
    val isDark: Boolean,
    val backgroundArgb: Long,
    val surfaceElevatedArgb: Long,
    val borderArgb: Long,
    val trackRemainingArgb: Long,
    val primaryTextArgb: Long,
    val secondaryTextArgb: Long,
    val mutedTextArgb: Long,
    val accentEmeraldArgb: Long,
    val accentCyanArgb: Long,
    val accentAmberArgb: Long,
    val accentRoseArgb: Long,
    val onAmberArgb: Long,
    val pillBgArgb: Long,
    val pillTextArgb: Long
)

/** Pure-Kotlin theme, corner-radius, form-factor, status-color, and update diff-gate helpers. */
object WidgetThemeResolver {

    val TRANSPARENT_DARK_PALETTE = WidgetPalette(
        isDark = true,
        backgroundArgb = 0xA61C1C1EL,
        surfaceElevatedArgb = 0x22FFFFFFL,
        borderArgb = 0x26FFFFFFL,
        trackRemainingArgb = 0x47FFFFFFL,
        primaryTextArgb = 0xFFFFFFFFL,
        secondaryTextArgb = 0xD1EBEBF5L,
        mutedTextArgb = 0x99EBEBF5L,
        accentEmeraldArgb = 0xFF64D29AL,
        accentCyanArgb = 0xFF66B2FFL,
        accentAmberArgb = 0xFFE0B84DL,
        accentRoseArgb = 0xFFE56A61L,
        onAmberArgb = 0xFF0A0A0CL,
        pillBgArgb = 0x29FFFFFFL,
        pillTextArgb = 0xFFFFFFFFL
    )

    val TRANSPARENT_LIGHT_PALETTE = WidgetPalette(
        isDark = false,
        backgroundArgb = 0xB8FFFFFFL,
        surfaceElevatedArgb = 0x14000000L,
        borderArgb = 0x24000000L,
        trackRemainingArgb = 0x29000000L,
        primaryTextArgb = 0xFF0A0A0CL,
        secondaryTextArgb = 0xCC3A3A3CL,
        mutedTextArgb = 0x995A5F6AL,
        accentEmeraldArgb = 0xFF16A34AL,
        accentCyanArgb = 0xFF0070E0L,
        accentAmberArgb = 0xFFE5A900L,
        accentRoseArgb = 0xFFDC2626L,
        onAmberArgb = 0xFF0A0A0CL,
        pillBgArgb = 0x1A000000L,
        pillTextArgb = 0xFF0A0A0CL
    )

    val BLACK_PALETTE = WidgetPalette(
        isDark = true,
        backgroundArgb = 0xFF0A0A0CL,
        surfaceElevatedArgb = 0xFF17171BL,
        borderArgb = 0xFF26262CL,
        trackRemainingArgb = 0xFF2E2E35L,
        primaryTextArgb = 0xFFECECF1L,
        secondaryTextArgb = 0xFF9CA3AFL,
        mutedTextArgb = 0xFF6E717AL,
        accentEmeraldArgb = 0xFF64D29AL,
        accentCyanArgb = 0xFF66B2FFL,
        accentAmberArgb = 0xFFE0B84DL,
        accentRoseArgb = 0xFFE56A61L,
        onAmberArgb = 0xFF0A0A0CL,
        pillBgArgb = 0xFF1E1E24L,
        pillTextArgb = 0xFFECECF1L
    )

    val WHITE_PALETTE = WidgetPalette(
        isDark = false,
        backgroundArgb = 0xFFFFFFFFL,
        surfaceElevatedArgb = 0xFFF2F4F7L,
        borderArgb = 0x1A000000L,
        trackRemainingArgb = 0xFFD9DEE6L,
        primaryTextArgb = 0xFF0A0A0CL,
        secondaryTextArgb = 0xFF5A5F6AL,
        mutedTextArgb = 0xFF7B818EL,
        accentEmeraldArgb = 0xFF16A34AL,
        accentCyanArgb = 0xFF0070E0L,
        accentAmberArgb = 0xFFF5B700L,
        accentRoseArgb = 0xFFDC2626L,
        onAmberArgb = 0xFF0A0A0CL,
        pillBgArgb = 0xFFEEF1F5L,
        pillTextArgb = 0xFF0A0A0CL
    )

    val RED_DOT_PALETTE = WidgetPalette(
        isDark = true,
        backgroundArgb = 0xFF000000L,
        surfaceElevatedArgb = 0xFF141414L,
        borderArgb = 0x66D71921L,
        trackRemainingArgb = 0xFF282828L,
        primaryTextArgb = 0xFFFFFFFFL,
        secondaryTextArgb = 0xFFA8A8A8L,
        mutedTextArgb = 0xFF6E6E6EL,
        accentEmeraldArgb = 0xFFFFFFFFL,
        accentCyanArgb = 0xFFD71921L,
        accentAmberArgb = 0xFFD4D4D4L,
        accentRoseArgb = 0xFFD71921L,
        onAmberArgb = 0xFF000000L,
        pillBgArgb = 0x29D71921L,
        pillTextArgb = 0xFFFFFFFFL
    )

    fun fromStorageKey(raw: String?): WidgetTheme =
        WidgetTheme.entries.firstOrNull { it.storageKey.equals(raw?.trim(), ignoreCase = true) }
            ?: WidgetTheme.TRANSPARENT

    fun resolveIsDark(theme: WidgetTheme, systemIsDark: Boolean): Boolean = when (theme) {
        WidgetTheme.BLACK, WidgetTheme.RED_DOT -> true
        WidgetTheme.WHITE -> false
        WidgetTheme.SYSTEM, WidgetTheme.TRANSPARENT -> systemIsDark
    }

    fun resolvePalette(theme: WidgetTheme, systemIsDark: Boolean): WidgetPalette = when (theme) {
        WidgetTheme.TRANSPARENT -> if (systemIsDark) TRANSPARENT_DARK_PALETTE else TRANSPARENT_LIGHT_PALETTE
        WidgetTheme.BLACK -> BLACK_PALETTE
        WidgetTheme.WHITE -> WHITE_PALETTE
        WidgetTheme.RED_DOT -> RED_DOT_PALETTE
        WidgetTheme.SYSTEM -> if (systemIsDark) BLACK_PALETTE else WHITE_PALETTE
    }

    fun resolveCornerRadiusDp(formFactor: WidgetFormFactor): Int = formFactor.cornerRadiusDp

    fun resolveFormFactor(providerClassName: String?): WidgetFormFactor = when {
        providerClassName == null -> WidgetFormFactor.SIZE_4X3
        providerClassName.endsWith("SkyPulseWidget2x1Receiver") -> WidgetFormFactor.SIZE_2X1
        providerClassName.endsWith("SkyPulseWidget2x2Receiver") -> WidgetFormFactor.SIZE_2X2
        providerClassName.endsWith("SkyPulseWidget4x2Receiver") -> WidgetFormFactor.SIZE_4X2
        else -> WidgetFormFactor.SIZE_4X3
    }

    fun resolveStatusColorArgb(
        palette: WidgetPalette,
        status: FlightStatus,
        isOnTime: Boolean
    ): Long = when {
        status == FlightStatus.CANCELLED || !isOnTime -> palette.accentRoseArgb
        status == FlightStatus.BOARDING -> palette.accentAmberArgb
        status == FlightStatus.LANDED -> palette.accentCyanArgb
        else -> palette.accentEmeraldArgb
    }

    fun computeSignature(
        flight: Flight?,
        theme: WidgetTheme,
        extraMeta: String = "",
        use24HourClock: Boolean = true
    ): String {
        if (flight == null) return "empty|${theme.storageKey}|$extraMeta|$use24HourClock"
        return buildString {
            append(flight.id).append('|')
            append(theme.storageKey).append('|')
            append(flight.flightNumber).append('|')
            append(flight.status.name).append('|')
            append(flight.progressPercent.coerceIn(0, 100)).append('|')
            append(flight.origin.iata).append('>').append(flight.destination.iata).append('|')
            append(flight.formatDepartureTime(use24HourClock)).append('-').append(FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock)).append('|')
            append(flight.formattedTimeRemaining).append('|')
            append(flight.shortTerminal).append('|')
            append(flight.gate).append('|')
            append(flight.baggageBelt).append('|')
            append(flight.delayMinutes).append('|')
            append(flight.displayAircraftLabel).append('|')
            append(flight.flightDate).append('|')
            append(use24HourClock).append('|')
            append(extraMeta)
        }
    }

    /**
     * Resolves which flight home-screen widgets should display:
     * 1. If [selectedFlightId] matches a flight that is upcoming, active/in-flight, or landed within the last 12h, return it.
     * 2. Otherwise fall back to [FlightClock.pickDefaultUpcomingFlight] (next active/upcoming, then most recent).
     */
    fun resolveWidgetFlight(
        flights: List<Flight>,
        selectedFlightId: String?,
        nowMs: Long
    ): Flight? {
        if (flights.isEmpty()) return null
        val twelveHoursMs = 12L * 60L * 60L * 1000L
        if (!selectedFlightId.isNullOrBlank()) {
            val selected = flights.firstOrNull { it.id == selectedFlightId }
            if (selected != null) {
                val effArr = FlightClock.effectiveArrival(selected)
                val isUpcomingOrActive = selected.status != FlightStatus.LANDED &&
                    selected.status != FlightStatus.CANCELLED &&
                    !selected.isPast
                val landedWithin12h = effArr >= (nowMs - twelveHoursMs)
                if (isUpcomingOrActive || landedWithin12h) {
                    return selected
                }
            }
        }
        return FlightClock.pickDefaultUpcomingFlight(flights, nowMs)
    }

    fun shouldUpdateWidget(previousSignature: String?, nextSignature: String): Boolean =
        previousSignature != nextSignature

    /** Pure-Kotlin status badge label for the sleek 3-line `2×1` pill (<= 7 chars). */
    fun compact2x1StatusBadge(flight: Flight): String = when (flight.status) {
        FlightStatus.CANCELLED -> "CNCL"
        FlightStatus.LANDED -> flight.baggageBelt.trim()
            .takeIf { it.isNotBlank() }
            ?.let { "Belt ${it.filter(Char::isLetterOrDigit)}".take(7) }
            ?: "LANDED"
        FlightStatus.BOARDING -> flight.gate.trim()
            .takeIf { it.isNotBlank() }
            ?.let { gate -> if ("Gate $gate".length <= 7) "Gate $gate" else "G·$gate".take(7) }
            ?: "BOARD"
        FlightStatus.DELAYED -> FlightFormatters.delayBadge(flight.delayMinutes) ?: "DELAY"
        FlightStatus.DEPARTED -> "TAXI"
        FlightStatus.IN_FLIGHT, FlightStatus.APPROACH ->
            FlightFormatters.pillCountdown(flight.remainingMinutes.coerceAtLeast(1))
        FlightStatus.SCHEDULED ->
            FlightFormatters.delayBadge(flight.delayMinutes)
                ?: FlightFormatters.pillCountdown(flight.minutesToDeparture.coerceAtLeast(1))
    }

    /** Pure-Kotlin byAir-style actionable phase line for the `2×2` squircle widget. */
    fun buildCompact2x2PhaseLine(flight: Flight, use24HourClock: Boolean = true): String = when (flight.status) {
        FlightStatus.BOARDING -> "Boards ${flight.formatBoardingTime(use24HourClock)}"
        FlightStatus.SCHEDULED, FlightStatus.DELAYED -> {
            if (flight.minutesToDeparture > 45) {
                val cutoffMs = FlightClock.effectiveDeparture(flight) - 40L * 60_000L
                val cutoff = FlightClock.formatTime(cutoffMs, flight.origin.zone, use24HourClock)
                "Check-in · Until $cutoff"
            } else {
                "Boards ${flight.formatBoardingTime(use24HourClock)}"
            }
        }
        FlightStatus.DEPARTED -> "Taxi · Dep ${flight.formatDepartureTime(use24HourClock)}"
        FlightStatus.IN_FLIGHT, FlightStatus.APPROACH ->
            "Lands ${FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock)}"
        FlightStatus.LANDED ->
            "Arrived ${FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock)}"
        FlightStatus.CANCELLED -> "Cancelled · Rebook"
    }

    /** Pure-Kotlin phase-aware Row 3 info line for the sleek `2×1` pill (zero placeholders). */
    fun buildCompact2x1Subline(flight: Flight, use24HourClock: Boolean = true): String = when (flight.status) {
        FlightStatus.SCHEDULED, FlightStatus.BOARDING, FlightStatus.DELAYED -> {
            val termGate = listOf(
                flight.shortTerminal.takeIf { it != "—" && it.isNotBlank() }.orEmpty(),
                flight.gate.trim()
            ).filter { it.isNotBlank() }.joinToString(" ")
            val seatPart = flight.seat.trim().takeIf { it.isNotBlank() }?.let { "Seat $it" }
            buildList {
                add("Dep ${flight.formatDepartureTime(use24HourClock)}")
                if (termGate.isNotBlank()) add(termGate)
                else if (seatPart != null) add(seatPart)
            }.joinToString(" · ")
        }
        FlightStatus.DEPARTED -> "Taxi · Arr ${FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock)} ${flight.destination.iata}"
        FlightStatus.IN_FLIGHT, FlightStatus.APPROACH -> {
            val arrTermGate = listOf(
                flight.shortArrivalTerminal.takeIf { it != "—" && it.isNotBlank() }.orEmpty(),
                flight.arrivalGate.trim()
            ).filter { it.isNotBlank() }.joinToString(" ")
            val liveAlt = if (flight.altitudeFeet > 0) "${flight.altitudeFeet / 1000}k ft" else ""
            buildList {
                add("Arr ${FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock)} ${flight.destination.iata}")
                if (arrTermGate.isNotBlank()) add(arrTermGate)
                else if (liveAlt.isNotBlank()) add(liveAlt)
            }.joinToString(" · ")
        }
        FlightStatus.LANDED -> {
            val belt = flight.baggageBelt.trim()
            val detail = when {
                belt.isNotBlank() -> "Belt $belt"
                flight.delayMinutes > 5 -> "+${flight.delayMinutes}m late"
                else -> "On time"
            }
            "Arr ${FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock)} · $detail"
        }
        FlightStatus.CANCELLED -> "Cancelled · Rebook"
    }
}

object SkyPulseWidgetPreferences {
    val THEME_KEY = stringPreferencesKey("widget_theme")
    val SIGNATURE_KEY = stringPreferencesKey("last_render_signature")
}

internal data class GlanceWidgetColors(
    val background: ColorProvider,
    val surfaceElevated: ColorProvider,
    val border: ColorProvider,
    val primaryText: ColorProvider,
    val secondaryText: ColorProvider,
    val mutedText: ColorProvider,
    val emerald: ColorProvider,
    val cyan: ColorProvider,
    val amber: ColorProvider,
    val rose: ColorProvider,
    val onAmber: ColorProvider,
    val pillBg: ColorProvider,
    val pillText: ColorProvider
) {
    fun statusColor(status: FlightStatus, isOnTime: Boolean): ColorProvider = when {
        status == FlightStatus.CANCELLED || !isOnTime -> rose
        status == FlightStatus.BOARDING -> amber
        status == FlightStatus.LANDED -> cyan
        else -> emerald
    }

    companion object {
        fun forTheme(theme: WidgetTheme): GlanceWidgetColors {
            val dark = WidgetThemeResolver.resolvePalette(theme, systemIsDark = true)
            val light = WidgetThemeResolver.resolvePalette(theme, systemIsDark = false)
            fun pick(darkArgb: Long, lightArgb: Long): ColorProvider = when (theme) {
                WidgetTheme.BLACK, WidgetTheme.RED_DOT -> FixedColorProvider(Color(darkArgb))
                WidgetTheme.WHITE -> FixedColorProvider(Color(lightArgb))
                WidgetTheme.SYSTEM, WidgetTheme.TRANSPARENT ->
                    DayNightColorProvider(day = Color(lightArgb), night = Color(darkArgb))
            }
            return GlanceWidgetColors(
                background = pick(dark.backgroundArgb, light.backgroundArgb),
                surfaceElevated = pick(dark.surfaceElevatedArgb, light.surfaceElevatedArgb),
                border = pick(dark.borderArgb, light.borderArgb),
                primaryText = pick(dark.primaryTextArgb, light.primaryTextArgb),
                secondaryText = pick(dark.secondaryTextArgb, light.secondaryTextArgb),
                mutedText = pick(dark.mutedTextArgb, light.mutedTextArgb),
                emerald = pick(dark.accentEmeraldArgb, light.accentEmeraldArgb),
                cyan = pick(dark.accentCyanArgb, light.accentCyanArgb),
                amber = pick(dark.accentAmberArgb, light.accentAmberArgb),
                rose = pick(dark.accentRoseArgb, light.accentRoseArgb),
                onAmber = pick(dark.onAmberArgb, light.onAmberArgb),
                pillBg = pick(dark.pillBgArgb, light.pillBgArgb),
                pillText = pick(dark.pillTextArgb, light.pillTextArgb)
            )
        }
    }
}

@DrawableRes
internal fun widgetBackgroundRes(theme: WidgetTheme, formFactor: WidgetFormFactor): Int =
    if (formFactor == WidgetFormFactor.SIZE_2X1) {
        when (theme) {
            WidgetTheme.TRANSPARENT -> R.drawable.widget_bg_pill_transparent
            WidgetTheme.BLACK -> R.drawable.widget_bg_pill_black
            WidgetTheme.WHITE -> R.drawable.widget_bg_pill_white
            WidgetTheme.RED_DOT -> R.drawable.widget_bg_pill_reddot
            WidgetTheme.SYSTEM -> R.drawable.widget_bg_pill_system
        }
    } else {
        when (theme) {
            WidgetTheme.TRANSPARENT -> R.drawable.widget_bg_squircle_transparent
            WidgetTheme.BLACK -> R.drawable.widget_bg_squircle_black
            WidgetTheme.WHITE -> R.drawable.widget_bg_squircle_white
            WidgetTheme.RED_DOT -> R.drawable.widget_bg_squircle_reddot
            WidgetTheme.SYSTEM -> R.drawable.widget_bg_squircle_system
        }
    }
