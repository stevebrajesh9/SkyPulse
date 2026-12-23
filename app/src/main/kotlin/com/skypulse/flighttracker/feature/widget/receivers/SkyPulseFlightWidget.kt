package com.skypulse.flighttracker.feature.widget.receivers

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
import com.skypulse.flighttracker.feature.widget.layouts.WidgetContent
import com.skypulse.flighttracker.feature.widget.theme.SkyPulseWidgetPreferences
import com.skypulse.flighttracker.feature.widget.theme.WidgetFormFactor
import com.skypulse.flighttracker.feature.widget.theme.WidgetThemeResolver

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

internal fun resolveActiveFormFactor(default: WidgetFormFactor, size: DpSize): WidgetFormFactor =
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

        fun loadSettingsSnapshot(context: Context): AppSettings = runCatching {
            val file = File(context.filesDir, "skypulse_settings_v2.json")
            if (!file.exists()) return@runCatching AppSettings()
            json.decodeFromString<AppSettings>(file.readText())
        }.getOrDefault(AppSettings())

        fun loadUse24HourClock(context: Context): Boolean =
            loadSettingsSnapshot(context).use24HourClock

        fun loadNextFlight(context: Context): Flight? = runCatching {
            val file = File(context.filesDir, "skypulse_flights_v2.json")
            if (!file.exists()) return@runCatching null
            val saved = runCatching { json.decodeFromString<List<Flight>>(file.readText()) }.getOrNull()
                ?: return@runCatching null
            val now = System.currentTimeMillis()
            val resolved = saved.map { FlightClock.resolve(it, now) }
            val selectedId = loadSettingsSnapshot(context).selectedFlightId
            WidgetThemeResolver.resolveWidgetFlight(resolved, selectedId, now)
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
