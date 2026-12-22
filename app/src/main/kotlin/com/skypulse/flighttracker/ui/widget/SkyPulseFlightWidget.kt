package com.skypulse.flighttracker.ui.widget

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
import com.skypulse.flighttracker.MainActivity
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.model.AppSettings
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import com.skypulse.flighttracker.model.FlightStatus
import kotlinx.serialization.json.Json
import java.io.File

/** User-selectable widget surface theme persisted per appWidgetId. Default is [TRANSPARENT]. */
enum class WidgetTheme(val storageKey: String, val label: String) {
    TRANSPARENT("transparent", "Transparent"),
    BLACK("black", "Black"),
    WHITE("white", "White"),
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

    fun fromStorageKey(raw: String?): WidgetTheme =
        WidgetTheme.entries.firstOrNull { it.storageKey.equals(raw?.trim(), ignoreCase = true) }
            ?: WidgetTheme.TRANSPARENT

    fun resolveIsDark(theme: WidgetTheme, systemIsDark: Boolean): Boolean = when (theme) {
        WidgetTheme.BLACK -> true
        WidgetTheme.WHITE -> false
        WidgetTheme.SYSTEM, WidgetTheme.TRANSPARENT -> systemIsDark
    }

    fun resolvePalette(theme: WidgetTheme, systemIsDark: Boolean): WidgetPalette = when (theme) {
        WidgetTheme.TRANSPARENT -> if (systemIsDark) TRANSPARENT_DARK_PALETTE else TRANSPARENT_LIGHT_PALETTE
        WidgetTheme.BLACK -> BLACK_PALETTE
        WidgetTheme.WHITE -> WHITE_PALETTE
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
        FlightStatus.DELAYED -> if (flight.delayMinutes > 0) "+${flight.delayMinutes}m" else "DELAY"
        FlightStatus.DEPARTED -> "TAXI"
        FlightStatus.IN_FLIGHT, FlightStatus.APPROACH ->
            compactPillDuration(flight.remainingMinutes.coerceAtLeast(1))
        FlightStatus.SCHEDULED ->
            if (flight.delayMinutes > 0) "+${flight.delayMinutes}m"
            else compactPillDuration(flight.minutesToDeparture.coerceAtLeast(1))
    }

    private fun compactPillDuration(totalMinutes: Int): String {
        val mins = totalMinutes.coerceAtLeast(0)
        val d = mins / (24 * 60)
        val h = (mins % (24 * 60)) / 60
        val m = mins % 60
        return when {
            d > 0 -> "${d}d${h}h"
            h > 0 -> "${h}h${m.toString().padStart(2, '0')}m"
            else -> "${m}m"
        }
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

private data class GlanceWidgetColors(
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
                WidgetTheme.BLACK -> FixedColorProvider(Color(darkArgb))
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
private fun widgetBackgroundRes(theme: WidgetTheme, formFactor: WidgetFormFactor): Int =
    if (formFactor == WidgetFormFactor.SIZE_2X1) {
        when (theme) {
            WidgetTheme.TRANSPARENT -> R.drawable.widget_bg_pill_transparent
            WidgetTheme.BLACK -> R.drawable.widget_bg_pill_black
            WidgetTheme.WHITE -> R.drawable.widget_bg_pill_white
            WidgetTheme.SYSTEM -> R.drawable.widget_bg_pill_system
        }
    } else {
        when (theme) {
            WidgetTheme.TRANSPARENT -> R.drawable.widget_bg_squircle_transparent
            WidgetTheme.BLACK -> R.drawable.widget_bg_squircle_black
            WidgetTheme.WHITE -> R.drawable.widget_bg_squircle_white
            WidgetTheme.SYSTEM -> R.drawable.widget_bg_squircle_system
        }
    }

/** Shared base widget rendering one of the 4 One UI / launcher form factors. */
abstract class BaseSkyPulseFlightWidget(
    private val defaultFormFactor: WidgetFormFactor
) : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(SIZE_2X1_DP, SIZE_2X2_DP, SIZE_4X2_DP, SIZE_4X3_DP)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val nextFlight = runCatching { SkyPulseFlightWidget.loadNextFlight(context) }.getOrNull()
        val use24HourClock = runCatching { SkyPulseFlightWidget.loadUse24HourClock(context) }.getOrDefault(true)
        val savedThemeKey = runCatching {
            getAppWidgetState(context, PreferencesGlanceStateDefinition, id)[SkyPulseWidgetPreferences.THEME_KEY]
        }.getOrNull()
        val theme = WidgetThemeResolver.fromStorageKey(savedThemeKey)
        provideContent {
            val resolvedFormFactor = resolveActiveFormFactor(defaultFormFactor, LocalSize.current)
            WidgetContent(
                context = context,
                flight = nextFlight,
                theme = theme,
                formFactor = resolvedFormFactor,
                use24HourClock = use24HourClock
            )
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable
    ) {
        Log.e("SkyPulseWidget", "Composition error for widget $appWidgetId ($defaultFormFactor)", throwable)
    }

    companion object {
        val SIZE_2X1_DP = DpSize(110.dp, 50.dp)
        val SIZE_2X2_DP = DpSize(110.dp, 110.dp)
        val SIZE_4X2_DP = DpSize(250.dp, 110.dp)
        val SIZE_4X3_DP = DpSize(250.dp, 180.dp)
    }
}

private fun resolveActiveFormFactor(default: WidgetFormFactor, size: DpSize): WidgetFormFactor =
    when (default) {
        WidgetFormFactor.SIZE_2X1 -> WidgetFormFactor.SIZE_2X1
        else -> when {
            size.height < 86.dp -> WidgetFormFactor.SIZE_2X1
            size.width < 200.dp -> WidgetFormFactor.SIZE_2X2
            size.height >= 160.dp -> WidgetFormFactor.SIZE_4X3
            else -> WidgetFormFactor.SIZE_4X2
        }
    }

/** 2×1 full-pill widget receiver target (uses SizeMode.Exact for crisp 1:1 One UI pill sizing). */
class SkyPulseWidget2x1 : BaseSkyPulseFlightWidget(WidgetFormFactor.SIZE_2X1) {
    override val sizeMode: SizeMode = SizeMode.Exact
}

/** 2×2 squircle widget receiver target. */
class SkyPulseWidget2x2 : BaseSkyPulseFlightWidget(WidgetFormFactor.SIZE_2X2) {
    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SIZE_2X2_DP, SIZE_4X2_DP, SIZE_4X3_DP))
}

/** 4×2 medium squircle widget receiver target. */
class SkyPulseWidget4x2 : BaseSkyPulseFlightWidget(WidgetFormFactor.SIZE_4X2) {
    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SIZE_2X2_DP, SIZE_4X2_DP, SIZE_4X3_DP))
}

/** 4×3 expanded banner squircle widget (also hosts shared companion update helpers). */
class SkyPulseFlightWidget : BaseSkyPulseFlightWidget(WidgetFormFactor.SIZE_4X3) {

    companion object {
        val COMPACT_SIZE = SIZE_2X2_DP
        val MEDIUM_SIZE = SIZE_4X2_DP
        val EXPANDED_SIZE = SIZE_4X3_DP

        private val json = Json { ignoreUnknownKeys = true }

        private fun allWidgets(): List<BaseSkyPulseFlightWidget> = listOf(
            SkyPulseWidget2x1(),
            SkyPulseWidget2x2(),
            SkyPulseWidget4x2(),
            SkyPulseFlightWidget()
        )

        fun widgetForFormFactor(formFactor: WidgetFormFactor): BaseSkyPulseFlightWidget = when (formFactor) {
            WidgetFormFactor.SIZE_2X1 -> SkyPulseWidget2x1()
            WidgetFormFactor.SIZE_2X2 -> SkyPulseWidget2x2()
            WidgetFormFactor.SIZE_4X2 -> SkyPulseWidget4x2()
            WidgetFormFactor.SIZE_4X3 -> SkyPulseFlightWidget()
        }

        fun loadUse24HourClock(context: Context): Boolean = runCatching {
            val file = File(context.filesDir, "skypulse_settings_v2.json")
            if (!file.exists()) return@runCatching true
            json.decodeFromString<AppSettings>(file.readText()).use24HourClock
        }.getOrDefault(true)

        fun loadNextFlight(context: Context): Flight? = runCatching {
            val file = File(context.filesDir, "skypulse_flights_v2.json")
            if (!file.exists()) return@runCatching null
            val saved = runCatching { json.decodeFromString<List<Flight>>(file.readText()) }.getOrNull()
                ?: return@runCatching null
            val now = System.currentTimeMillis()
            val resolved = saved.map { FlightClock.resolve(it, now) }
            FlightClock.pickDefaultUpcomingFlight(resolved, now)
        }.getOrNull()

        /** Updates every placed SkyPulse widget across all 4 receivers (`2x1`, `2x2`, `4x2`, `4x3`). */
        suspend fun updateAllWidgets(context: Context) {
            val manager = GlanceAppWidgetManager(context)
            val flight = loadNextFlight(context)
            val use24h = loadUse24HourClock(context)
            for (widget in allWidgets()) {
                val ids = runCatching { manager.getGlanceIds(widget.javaClass) }.getOrDefault(emptyList())
                for (glanceId in ids) {
                    runCatching {
                        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                        val theme = WidgetThemeResolver.fromStorageKey(prefs[SkyPulseWidgetPreferences.THEME_KEY])
                        val nextSig = WidgetThemeResolver.computeSignature(flight, theme, use24HourClock = use24h)
                        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { cur ->
                            cur.toMutablePreferences().apply {
                                this[SkyPulseWidgetPreferences.SIGNATURE_KEY] = nextSig
                            }
                        }
                        widget.update(context, glanceId)
                    }
                }
            }
        }

        /** Diff-gated update across all 4 receivers: redraws only instances whose signature changed. */
        suspend fun updateAllIfChanged(context: Context) {
            val manager = GlanceAppWidgetManager(context)
            val flight = loadNextFlight(context)
            val use24h = loadUse24HourClock(context)
            for (widget in allWidgets()) {
                val ids = runCatching { manager.getGlanceIds(widget.javaClass) }.getOrDefault(emptyList())
                for (glanceId in ids) {
                    runCatching {
                        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                        val theme = WidgetThemeResolver.fromStorageKey(prefs[SkyPulseWidgetPreferences.THEME_KEY])
                        val prevSig = prefs[SkyPulseWidgetPreferences.SIGNATURE_KEY]
                        val nextSig = WidgetThemeResolver.computeSignature(flight, theme, use24HourClock = use24h)
                        if (WidgetThemeResolver.shouldUpdateWidget(prevSig, nextSig)) {
                            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { cur ->
                                cur.toMutablePreferences().apply {
                                    this[SkyPulseWidgetPreferences.SIGNATURE_KEY] = nextSig
                                }
                            }
                            widget.update(context, glanceId)
                        }
                    }
                }
            }
        }

        /** Forces an immediate redraw for one widget instance (used after config save). */
        suspend fun forceUpdate(
            context: Context,
            glanceId: GlanceId,
            formFactor: WidgetFormFactor = WidgetFormFactor.SIZE_4X3
        ) {
            val flight = loadNextFlight(context)
            val use24h = loadUse24HourClock(context)
            val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
            val theme = WidgetThemeResolver.fromStorageKey(prefs[SkyPulseWidgetPreferences.THEME_KEY])
            val nextSig = WidgetThemeResolver.computeSignature(flight, theme, use24HourClock = use24h)
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { cur ->
                cur.toMutablePreferences().apply {
                    this[SkyPulseWidgetPreferences.SIGNATURE_KEY] = nextSig
                }
            }
            widgetForFormFactor(formFactor).update(context, glanceId)
        }
    }
}

@Composable
private fun WidgetContent(
    context: Context,
    flight: Flight?,
    theme: WidgetTheme,
    formFactor: WidgetFormFactor,
    use24HourClock: Boolean = true
) {
    val widgetColors = GlanceWidgetColors.forTheme(theme)
    val systemIsDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val resolvedPalette = WidgetThemeResolver.resolvePalette(theme, systemIsDark)
    val bgRes = widgetBackgroundRes(theme, formFactor)
    val outerRadius = if (formFactor == WidgetFormFactor.SIZE_2X1) 999.dp else formFactor.cornerRadiusDp.dp
    val innerRadius: Dp = when (formFactor) {
        WidgetFormFactor.SIZE_2X1 -> 8.dp
        WidgetFormFactor.SIZE_2X2 -> 10.dp
        else -> 12.dp
    }

    val openIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (flight != null) putExtra(MainActivity.EXTRA_FLIGHT_ID, flight.id)
    }

    if (formFactor == WidgetFormFactor.SIZE_2X1) {
        // Sleek ~62dp pill visually centered inside the 168×76.9dp One UI 2×1 cell
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .clickable(actionStartActivity(openIntent)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .cornerRadius(999.dp)
                    .background(ImageProvider(bgRes))
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (flight == null) {
                    EmptyWidgetBody(
                        widgetColors = widgetColors,
                        formFactor = formFactor,
                        innerRadius = innerRadius
                    )
                } else {
                    Pill2x1FlightBody(
                        context = context,
                        flight = flight,
                        widgetColors = widgetColors,
                        palette = resolvedPalette,
                        use24HourClock = use24HourClock
                    )
                }
            }
        }
        return
    }

    // Single-layer XML shape drawable guarantees razor-sharp 1dp glass stroke & exact squircle
    // corner radius with zero double-alpha muddiness on translucent themes.
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(outerRadius)
            .background(ImageProvider(bgRes))
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .clickable(actionStartActivity(openIntent)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (flight == null) {
            EmptyWidgetBody(
                widgetColors = widgetColors,
                formFactor = formFactor,
                innerRadius = innerRadius
            )
        } else {
            when (formFactor) {
                WidgetFormFactor.SIZE_2X1 -> Pill2x1FlightBody(
                    context = context,
                    flight = flight,
                    widgetColors = widgetColors,
                    palette = resolvedPalette,
                    use24HourClock = use24HourClock
                )
                WidgetFormFactor.SIZE_2X2 -> Compact2x2FlightBody(
                    context = context,
                    flight = flight,
                    widgetColors = widgetColors,
                    palette = resolvedPalette,
                    use24HourClock = use24HourClock
                )
                WidgetFormFactor.SIZE_4X2 -> Medium4x2FlightBody(
                    context = context,
                    flight = flight,
                    widgetColors = widgetColors,
                    palette = resolvedPalette,
                    innerRadius = innerRadius,
                    use24HourClock = use24HourClock
                )
                WidgetFormFactor.SIZE_4X3 -> Expanded4x3FlightBody(
                    context = context,
                    flight = flight,
                    widgetColors = widgetColors,
                    palette = resolvedPalette,
                    innerRadius = innerRadius,
                    use24HourClock = use24HourClock
                )
            }
        }
    }
}

@Composable
private fun EmptyWidgetBody(
    widgetColors: GlanceWidgetColors,
    formFactor: WidgetFormFactor,
    innerRadius: Dp
) {
    when (formFactor) {
        WidgetFormFactor.SIZE_2X1 -> {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "SKYPULSE",
                        style = TextStyle(color = widgetColors.emerald, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Text(
                        text = "No flights · Tap to add",
                        style = TextStyle(color = widgetColors.primaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }
        }
        else -> {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SKYPULSE",
                    style = TextStyle(color = widgetColors.emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = if (formFactor == WidgetFormFactor.SIZE_2X2) "No flights" else "No upcoming flights",
                    style = TextStyle(
                        color = widgetColors.primaryText,
                        fontSize = if (formFactor == WidgetFormFactor.SIZE_2X2) 14.sp else 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(GlanceModifier.height(3.dp))
                Text(
                    text = if (formFactor == WidgetFormFactor.SIZE_2X2) "Tap to add"
                    else "Tap to search or scan a boarding pass",
                    style = TextStyle(color = widgetColors.secondaryText, fontSize = 11.sp),
                    maxLines = 2
                )
                if (formFactor == WidgetFormFactor.SIZE_4X2 || formFactor == WidgetFormFactor.SIZE_4X3) {
                    Spacer(GlanceModifier.height(10.dp))
                    Text(
                        text = "Add Flight →",
                        style = TextStyle(color = widgetColors.pillText, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier
                            .background(widgetColors.pillBg)
                            .cornerRadius(innerRadius)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun Pill2x1FlightBody(
    context: Context,
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    palette: WidgetPalette,
    use24HourClock: Boolean = true
) {
    val statusColor = widgetColors.statusColor(flight.status, flight.isOnTime)
    val statusColorArgb = WidgetThemeResolver.resolveStatusColorArgb(palette, flight.status, flight.isOnTime)
    val trackBmp = renderProgressTrackBitmap(
        context = context,
        widthPx = 150,
        heightPx = 22,
        progressPercent = flight.progressPercent,
        activeColorArgb = statusColorArgb.toInt(),
        trackColorArgb = palette.trackRemainingArgb.toInt()
    )
    val subline = WidgetThemeResolver.buildCompact2x1Subline(flight, use24HourClock = use24HourClock)

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Row 1: flight number + compact status/countdown badge
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = flight.flightNumber,
                style = TextStyle(color = widgetColors.secondaryText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = WidgetThemeResolver.compact2x1StatusBadge(flight),
                style = TextStyle(color = statusColor, fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.height(1.dp))
        // Row 2: BLR -> progress track + plane -> DXB
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = flight.origin.iata,
                style = TextStyle(color = widgetColors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(GlanceModifier.width(7.dp))
            Image(
                provider = ImageProvider(trackBmp),
                contentDescription = "Flight progress ${flight.progressPercent}%",
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier.defaultWeight().height(11.dp)
            )
            Spacer(GlanceModifier.width(7.dp))
            Text(
                text = flight.destination.iata,
                style = TextStyle(color = widgetColors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.height(1.dp))
        // Row 3: phase-aware info line (zero placeholders)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = subline,
                style = TextStyle(color = widgetColors.secondaryText, fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun Compact2x2FlightBody(
    context: Context,
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    palette: WidgetPalette,
    use24HourClock: Boolean = true
) {
    val statusColor = widgetColors.statusColor(flight.status, flight.isOnTime)
    val statusColorArgb = WidgetThemeResolver.resolveStatusColorArgb(palette, flight.status, flight.isOnTime)
    val trackBmp = renderProgressTrackBitmap(
        context = context,
        widthPx = 220,
        heightPx = 30,
        progressPercent = flight.progressPercent,
        activeColorArgb = statusColorArgb.toInt(),
        trackColorArgb = palette.trackRemainingArgb.toInt()
    )

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = flight.flightNumber,
                style = TextStyle(color = widgetColors.pillText, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier
                    .background(widgetColors.pillBg)
                    .cornerRadius(7.dp)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = shortCompactStatus(flight),
                style = TextStyle(color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.height(8.dp))
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = flight.origin.iata,
                style = TextStyle(color = widgetColors.primaryText, fontSize = 19.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = flight.destination.iata,
                style = TextStyle(color = widgetColors.primaryText, fontSize = 19.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.height(3.dp))
        Image(
            provider = ImageProvider(trackBmp),
            contentDescription = "Flight progress ${flight.progressPercent}%",
            contentScale = ContentScale.Fit,
            modifier = GlanceModifier.fillMaxWidth().height(16.dp)
        )
        Spacer(GlanceModifier.height(6.dp))
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = flight.formatDepartureTime(use24HourClock),
                style = TextStyle(color = widgetColors.secondaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = if (flight.gate.isNotBlank()) "Gate ${flight.gate}" else FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock),
                style = TextStyle(color = widgetColors.mutedText, fontSize = 10.sp, fontWeight = FontWeight.Medium),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun Medium4x2FlightBody(
    context: Context,
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    palette: WidgetPalette,
    innerRadius: Dp,
    use24HourClock: Boolean = true
) {
    val statusColor = widgetColors.statusColor(flight.status, flight.isOnTime)
    val statusColorArgb = WidgetThemeResolver.resolveStatusColorArgb(palette, flight.status, flight.isOnTime)
    val trackBmp = renderProgressTrackBitmap(
        context = context,
        widthPx = 320,
        heightPx = 34,
        progressPercent = flight.progressPercent,
        activeColorArgb = statusColorArgb.toInt(),
        trackColorArgb = palette.trackRemainingArgb.toInt()
    )

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WidgetHeaderRow(flight = flight, widgetColors = widgetColors, statusColor = statusColor, innerRadius = innerRadius)
        Spacer(GlanceModifier.height(8.dp))
        WidgetRouteRow(flight = flight, widgetColors = widgetColors, trackBmp = trackBmp, iataSizeSp = 22, use24HourClock = use24HourClock)
        Spacer(GlanceModifier.height(8.dp))
        WidgetBottomStrip(flight = flight, widgetColors = widgetColors)
    }
}

@Composable
private fun Expanded4x3FlightBody(
    context: Context,
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    palette: WidgetPalette,
    innerRadius: Dp,
    use24HourClock: Boolean = true
) {
    val statusColor = widgetColors.statusColor(flight.status, flight.isOnTime)
    val statusColorArgb = WidgetThemeResolver.resolveStatusColorArgb(palette, flight.status, flight.isOnTime)
    val trackBmp = renderProgressTrackBitmap(
        context = context,
        widthPx = 360,
        heightPx = 36,
        progressPercent = flight.progressPercent,
        activeColorArgb = statusColorArgb.toInt(),
        trackColorArgb = palette.trackRemainingArgb.toInt()
    )

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WidgetHeaderRow(flight = flight, widgetColors = widgetColors, statusColor = statusColor, innerRadius = innerRadius)
        Spacer(GlanceModifier.height(10.dp))
        WidgetRouteRow(flight = flight, widgetColors = widgetColors, trackBmp = trackBmp, iataSizeSp = 26, use24HourClock = use24HourClock)
        Spacer(GlanceModifier.height(6.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                text = flight.origin.city.ifBlank { flight.origin.name },
                style = TextStyle(color = widgetColors.mutedText, fontSize = 11.sp),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = flight.formattedDuration,
                style = TextStyle(color = widgetColors.secondaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = flight.destination.city.ifBlank { flight.destination.name },
                style = TextStyle(color = widgetColors.mutedText, fontSize = 11.sp),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.height(10.dp))
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .background(widgetColors.border)
        ) {}
        Spacer(GlanceModifier.height(8.dp))
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpandedMetaCell(
                label = "TERMINAL",
                value = flight.shortTerminal,
                widgetColors = widgetColors,
                modifier = GlanceModifier.defaultWeight()
            )
            ExpandedMetaCell(
                label = "GATE",
                value = flight.gate.ifBlank { "—" },
                widgetColors = widgetColors,
                modifier = GlanceModifier.defaultWeight()
            )
            ExpandedMetaCell(
                label = if (flight.baggageBelt.isNotBlank()) "BELT" else "SEAT",
                value = flight.baggageBelt.ifBlank { flight.seat.ifBlank { "—" } },
                widgetColors = widgetColors,
                modifier = GlanceModifier.defaultWeight()
            )
        }
        Spacer(GlanceModifier.height(8.dp))
        WidgetBottomStrip(flight = flight, widgetColors = widgetColors)
    }
}

@Composable
private fun ExpandedMetaCell(
    label: String,
    value: String,
    widgetColors: GlanceWidgetColors,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = TextStyle(color = widgetColors.mutedText, fontSize = 9.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
        Text(
            text = value,
            style = TextStyle(color = widgetColors.primaryText, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
    }
}

@Composable
private fun WidgetHeaderRow(
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    statusColor: ColorProvider,
    innerRadius: Dp
) {
    val badgeText = when {
        flight.status == FlightStatus.CANCELLED -> "CANCELLED"
        !flight.isOnTime && flight.delayMinutes > 0 -> "+${flight.delayMinutes}M DELAY"
        flight.status == FlightStatus.BOARDING -> "BOARDING"
        flight.status == FlightStatus.LANDED -> "LANDED"
        flight.status == FlightStatus.IN_FLIGHT || flight.status == FlightStatus.APPROACH -> "IN FLIGHT"
        else -> "ON TIME"
    }

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = flight.flightNumber,
            style = TextStyle(color = widgetColors.pillText, fontSize = 11.sp, fontWeight = FontWeight.Bold),
            modifier = GlanceModifier
                .background(widgetColors.pillBg)
                .cornerRadius(innerRadius.coerceAtMost(8.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp),
            maxLines = 1
        )
        Spacer(GlanceModifier.width(6.dp))
        Text(
            text = badgeText,
            style = TextStyle(color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(GlanceModifier.defaultWeight())
        Text(
            text = flight.formattedTimeRemaining,
            style = TextStyle(color = widgetColors.secondaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
    }
}

@Composable
private fun WidgetRouteRow(
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    trackBmp: Bitmap,
    iataSizeSp: Int,
    use24HourClock: Boolean = true
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                text = flight.origin.iata,
                style = TextStyle(
                    color = widgetColors.primaryText,
                    fontSize = iataSizeSp.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Text(
                text = flight.formatDepartureTime(use24HourClock),
                style = TextStyle(
                    color = widgetColors.secondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.width(10.dp))
        Image(
            provider = ImageProvider(trackBmp),
            contentDescription = "Flight progress ${flight.progressPercent}%",
            contentScale = ContentScale.Fit,
            modifier = GlanceModifier.defaultWeight().height(20.dp)
        )
        Spacer(GlanceModifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = flight.destination.iata,
                style = TextStyle(
                    color = widgetColors.primaryText,
                    fontSize = iataSizeSp.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Text(
                text = FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock),
                style = TextStyle(
                    color = widgetColors.secondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WidgetBottomStrip(
    flight: Flight,
    widgetColors: GlanceWidgetColors
) {
    val leftParts = buildList {
        flight.shortTerminal.takeIf { it != "—" }?.let { add(it) }
        if (flight.gate.isNotBlank()) add("Gate ${flight.gate}")
        if (isEmpty() && flight.baggageBelt.isNotBlank()) add("Belt ${flight.baggageBelt}")
        if (isEmpty()) add(flight.flightDate)
    }
    val rightText = flight.displayAircraftLabel.ifBlank { flight.flightDate }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(widgetColors.surfaceElevated)
            .cornerRadius(9.dp)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = leftParts.joinToString(" · "),
            style = TextStyle(color = widgetColors.primaryText, fontSize = 10.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
        Spacer(GlanceModifier.defaultWeight())
        Text(
            text = rightText,
            style = TextStyle(color = widgetColors.mutedText, fontSize = 10.sp),
            maxLines = 1
        )
    }
}

private fun shortCompactStatus(flight: Flight): String = when (flight.status) {
    FlightStatus.CANCELLED -> "CNCL"
    FlightStatus.LANDED -> "LANDED"
    FlightStatus.BOARDING -> "BOARD"
    FlightStatus.DELAYED -> if (flight.delayMinutes > 0) "+${flight.delayMinutes}m" else "DELAY"
    FlightStatus.DEPARTED, FlightStatus.IN_FLIGHT, FlightStatus.APPROACH ->
        Flight.compactDuration(flight.remainingMinutes.coerceAtLeast(1))
    FlightStatus.SCHEDULED -> Flight.compactDuration(flight.minutesToDeparture.coerceAtLeast(1))
}

/** Renders a crisp proportional progress track bitmap with rounded caps, endpoint dots, and plane icon. */
internal fun renderProgressTrackBitmap(
    context: Context,
    widthPx: Int,
    heightPx: Int,
    progressPercent: Int,
    activeColorArgb: Int,
    trackColorArgb: Int
): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val fraction = (progressPercent.coerceIn(0, 100)) / 100f
    val cy = heightPx / 2f
    val padX = heightPx * 0.42f
    val trackLeft = padX
    val trackRight = widthPx - padX
    val trackSpan = (trackRight - trackLeft).coerceAtLeast(1f)
    val trackHeight = (heightPx * 0.16f).coerceAtLeast(4f)
    val halfTrack = trackHeight / 2f
    val planeX = trackLeft + trackSpan * fraction

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Remaining background track
    paint.color = trackColorArgb
    canvas.drawRoundRect(
        RectF(trackLeft, cy - halfTrack, trackRight, cy + halfTrack),
        halfTrack,
        halfTrack,
        paint
    )

    // Active flown track
    if (fraction > 0f) {
        paint.color = activeColorArgb
        canvas.drawRoundRect(
            RectF(trackLeft, cy - halfTrack, planeX.coerceAtLeast(trackLeft + trackHeight), cy + halfTrack),
            halfTrack,
            halfTrack,
            paint
        )
    }

    // Origin & destination endpoint dots
    val dotR = (heightPx * 0.13f).coerceAtLeast(3.5f)
    paint.color = activeColorArgb
    canvas.drawCircle(trackLeft, cy, dotR, paint)
    paint.color = if (fraction >= 0.99f) activeColorArgb else trackColorArgb
    canvas.drawCircle(trackRight, cy, dotR, paint)

    // Plane tracker glyph (ic_flight_tracker points right along +X)
    runCatching {
        val rawDrawable = ContextCompat.getDrawable(context, R.drawable.ic_flight_tracker)
        if (rawDrawable != null) {
            val drawable = DrawableCompat.wrap(rawDrawable.mutate())
            DrawableCompat.setTint(drawable, activeColorArgb)
            val iconHalf = (heightPx * 0.42f).toInt().coerceAtLeast(7)
            val cx = planeX.toInt().coerceIn(iconHalf, widthPx - iconHalf)
            val cyInt = cy.toInt()
            drawable.setBounds(cx - iconHalf, cyInt - iconHalf, cx + iconHalf, cyInt + iconHalf)
            drawable.draw(canvas)
        }
    }
    return bmp
}

class SkyPulseWidget2x1Receiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SkyPulseWidget2x1()
}

class SkyPulseWidget2x2Receiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SkyPulseWidget2x2()
}

class SkyPulseWidget4x2Receiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SkyPulseWidget4x2()
}

class SkyPulseFlightWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SkyPulseFlightWidget()
}
