package com.skypulse.flighttracker.ui.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.skypulse.flighttracker.MainActivity
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Lightweight $0/month Jetpack Glance Home Screen Widget reading directly from SkyPulse's local
 * `skypulse_flights_v2.json` store and opening the tapped flight in [MainActivity].
 */
class SkyPulseFlightWidget : GlanceAppWidget() {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val nextFlight = loadNextFlight(context)
        provideContent {
            WidgetContent(context = context, flight = nextFlight)
        }
    }

    private fun loadNextFlight(context: Context): Flight? {
        val file = File(context.filesDir, "skypulse_flights_v2.json")
        if (!file.exists()) return null
        val saved = runCatching { json.decodeFromString<List<Flight>>(file.readText()) }.getOrNull()
            ?: return null
        val now = System.currentTimeMillis()
        val resolved = saved.map { FlightClock.resolve(it, now) }
        return resolved.firstOrNull { !it.isPast } ?: resolved.firstOrNull()
    }
}

@Composable
private fun WidgetContent(context: Context, flight: Flight?) {
    val openIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (flight != null) putExtra(MainActivity.EXTRA_FLIGHT_ID, flight.id)
    }

    val bg = ColorProvider(Color(0xFF121214))
    val primaryText = ColorProvider(Color(0xFFFFFFFF))
    val secondaryText = ColorProvider(Color(0xFF9CA3AF))
    val emerald = ColorProvider(Color(0xFF30D158))
    val amber = ColorProvider(Color(0xFFF5B700))
    val amberInk = ColorProvider(Color(0xFF0A0A0C))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(20.dp)
            .background(bg)
            .padding(14.dp)
            .clickable(actionStartActivity(openIntent)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (flight == null) {
            Text(
                text = "SkyPulse",
                style = TextStyle(color = emerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            )
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = "No upcoming flights",
                style = TextStyle(color = primaryText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Tap to search or scan a ticket",
                style = TextStyle(color = secondaryText, fontSize = 11.sp)
            )
        } else {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = flight.flightNumber,
                    style = TextStyle(color = primaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.defaultWeight()
                )
                if (flight.gate.isNotBlank()) {
                    Text(
                        text = "Gate ${flight.gate}",
                        style = TextStyle(color = amberInk, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier
                            .background(amber)
                            .cornerRadius(6.dp)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    Spacer(GlanceModifier.width(6.dp))
                }
                Text(
                    text = flight.formattedTimeRemaining,
                    style = TextStyle(color = emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                )
            }
            Spacer(GlanceModifier.height(6.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = flight.origin.iata,
                        style = TextStyle(color = primaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = flight.departureTime,
                        style = TextStyle(color = emerald, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    )
                }
                Text(
                    text = "→",
                    style = TextStyle(color = secondaryText, fontSize = 18.sp)
                )
                Column(
                    modifier = GlanceModifier.defaultWeight(),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = flight.destination.iata,
                        style = TextStyle(color = primaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = flight.arrivalTime,
                        style = TextStyle(color = secondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    )
                }
            }
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = "${flight.flightDate} • ${flight.status.label}",
                style = TextStyle(color = secondaryText, fontSize = 10.sp)
            )
        }
    }
}

class SkyPulseFlightWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SkyPulseFlightWidget()
}
