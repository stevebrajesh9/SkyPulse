package com.skypulse.flighttracker.feature.widget.config

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.lifecycleScope
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.design.theme.enableSkyPulseEdgeToEdge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.skypulse.flighttracker.feature.widget.receivers.SkyPulseFlightWidget
import com.skypulse.flighttracker.feature.widget.theme.SkyPulseWidgetPreferences
import com.skypulse.flighttracker.feature.widget.theme.WidgetFormFactor
import com.skypulse.flighttracker.feature.widget.theme.WidgetTheme
import com.skypulse.flighttracker.feature.widget.theme.WidgetThemeResolver

/**
 * Widget configuration & reconfiguration Activity allowing per-widget theme selection
 * (`TRANSPARENT`, `BLACK` `#0A0A0C`, `WHITE` `#FFFFFF`, `SYSTEM`) with a live miniature
 * preview matching the exact widget shape (`2×1` pill, `2×2` squircle, `4×2`, or `4×3`).
 */
class SkyPulseWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var formFactor: WidgetFormFactor = WidgetFormFactor.SIZE_4X3

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableSkyPulseEdgeToEdge(this)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(
            Activity.RESULT_CANCELED,
            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val providerClass = runCatching {
            AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className
        }.getOrNull()
        formFactor = WidgetThemeResolver.resolveFormFactor(providerClass)

        setContent {
            SkyPulseTheme {
                WidgetConfigScreen(
                    appWidgetId = appWidgetId,
                    formFactor = formFactor,
                    onCancel = { finish() },
                    onSave = { selectedTheme ->
                        saveAndFinish(selectedTheme)
                    }
                )
            }
        }
    }

    private fun saveAndFinish(selectedTheme: WidgetTheme) {
        val resultIntent = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                val manager = GlanceAppWidgetManager(this@SkyPulseWidgetConfigActivity)
                val glanceId = runCatching { manager.getGlanceIdBy(appWidgetId) }.getOrNull()
                if (glanceId != null) {
                    updateAppWidgetState(
                        this@SkyPulseWidgetConfigActivity,
                        PreferencesGlanceStateDefinition,
                        glanceId
                    ) { prefs ->
                        prefs.toMutablePreferences().apply {
                            this[SkyPulseWidgetPreferences.THEME_KEY] = selectedTheme.storageKey
                            remove(SkyPulseWidgetPreferences.SIGNATURE_KEY)
                        }
                    }
                    SkyPulseFlightWidget.forceUpdate(
                        context = this@SkyPulseWidgetConfigActivity,
                        glanceId = glanceId,
                        formFactor = formFactor
                    )
                }
            }
            setResult(Activity.RESULT_OK, resultIntent)
            finish()
        }
    }
}
