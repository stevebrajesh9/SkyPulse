package com.skypulse.flighttracker.feature.settings.attributions

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.ThemeMode
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.sheets.AppleSheetOverlay
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii

@Immutable
private data class AttributionEntry(
    val name: String,
    val credit: String,
    val badge: String,
    val url: String
)

private val MapAttributions = listOf(
    AttributionEntry(
        name = "OpenStreetMap",
        credit = "© OpenStreetMap contributors — open global map data (ODbL 1.0).",
        badge = "ODbL 1.0",
        url = "https://www.openstreetmap.org/copyright"
    ),
    AttributionEntry(
        name = "CARTO",
        credit = "© CARTO — Dark Matter & Positron vector basemap styles.",
        badge = "Basemap",
        url = "https://carto.com/attributions"
    ),
    AttributionEntry(
        name = "OpenFreeMap / OpenMapTiles",
        credit = "Open-source vector tile fallback infrastructure & schema.",
        badge = "Fallback",
        url = "https://openfreemap.org"
    )
)

private val TelemetryAttributions = listOf(
    AttributionEntry(
        name = "ADSB.lol",
        credit = "Contains data from ADSB.lol — ODbL 1.0 live keyless ADS-B feed.",
        badge = "ODbL 1.0",
        url = "https://adsb.lol"
    ),
    AttributionEntry(
        name = "adsb.fi",
        credit = "Community ADS-B radar feed (personal & non-commercial use).",
        badge = "Non-Comm",
        url = "https://adsb.fi"
    ),
    AttributionEntry(
        name = "OpenSky Network",
        credit = "Crowdsourced academic & open ADS-B aircraft state vectors.",
        badge = "Open Data",
        url = "https://opensky-network.org"
    ),
    AttributionEntry(
        name = "ADSBdb",
        credit = "Open aircraft metadata & callsign-to-route lookup API.",
        badge = "Open API",
        url = "https://www.adsbdb.com"
    ),
    AttributionEntry(
        name = "HexDB.io",
        credit = "ICAO 24-bit hex, aircraft type & registration enrichment.",
        badge = "Metadata",
        url = "https://hexdb.io"
    ),
    AttributionEntry(
        name = "NOAA / FAA AviationWeather.gov",
        credit = "Official U.S. government public-domain airport METAR observations.",
        badge = "Public",
        url = "https://aviationweather.gov"
    ),
    AttributionEntry(
        name = "AirLabs",
        credit = "Optional user-provided free API key for schedules, gates & delays.",
        badge = "Optional",
        url = "https://airlabs.co"
    ),
    AttributionEntry(
        name = "OAG Flight Info API",
        credit = "Optional power-user future-date schedule API (1,000 free calls/month).",
        badge = "Optional",
        url = "https://developers.oag.com"
    )
)

private val BundledAttributions = listOf(
    AttributionEntry(
        name = "Natural Earth",
        credit = "Public-domain offline vector world coastlines & landmasses.",
        badge = "Public",
        url = "https://www.naturalearthdata.com"
    ),
    AttributionEntry(
        name = "OpenFlights & standing-data",
        credit = "Bundled offline airport coordinates, timezones & airline ICAO/IATA mappings.",
        badge = "Offline",
        url = "https://openflights.org/data.html"
    )
)

/**
 * Visible map & data-source attribution sheet opened from the Map screen attribution chip
 * or from Settings -> Data Sources & Attributions.
 */
@Composable
fun AttributionsSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenFractionChanged: (Float) -> Unit = {}
) {
    AppleSheetOverlay(
        visible = visible,
        onDismiss = onDismiss,
        onOpenFractionChanged = onOpenFractionChanged,
        heightFraction = 0.88f
    ) { requestClose ->
        AttributionsSheetContent(onClose = requestClose)
    }
}

@Composable
internal fun AttributionsSheetContent(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val cornerRadii = LocalDisplayCornerRadii.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.sheetBackground)
            .navigationBarsPadding()
    ) {
        SheetHeader(
            title = stringResource(R.string.attr_title),
            subtitle = stringResource(R.string.attr_subtitle),
            onClose = onClose
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .padding(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AttributionGroup(
                    header = "MAP TILES & BASEMAPS",
                    entries = MapAttributions,
                    cardRadius = cornerRadii.compactCardCornerRadius,
                    onOpenUrl = ::openUrl
                )

                AttributionGroup(
                    header = "LIVE RADAR, WEATHER & ENRICHMENT",
                    entries = TelemetryAttributions,
                    cardRadius = cornerRadii.compactCardCornerRadius,
                    onOpenUrl = ::openUrl
                )

                AttributionGroup(
                    header = "BUNDLED OFFLINE DATASETS",
                    entries = BundledAttributions,
                    cardRadius = cornerRadii.compactCardCornerRadius,
                    onOpenUrl = ::openUrl
                )

                // Concise 1-line non-navigation disclaimer
                Surface(
                    color = colors.cardElevated,
                    shape = RoundedCornerShape(cornerRadii.compactCardCornerRadius),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.attr_disclaimer),
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                            lineHeight = 15.sp
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, colors.sheetBackground)
                        )
                    )
            )
        }
    }
}

@Composable
private fun AttributionGroup(
    header: String,
    entries: List<AttributionEntry>,
    cardRadius: androidx.compose.ui.unit.Dp,
    onOpenUrl: (String) -> Unit
) {
    val colors = SkyPulseTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = header,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.1.sp,
            color = colors.textMuted,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            color = colors.cardSurface,
            shape = RoundedCornerShape(cardRadius),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                entries.forEachIndexed { idx, entry ->
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bouncyPress(interaction, pressedScale = 0.985f)
                            .clickable(interactionSource = interaction, indication = null) {
                                onOpenUrl(entry.url)
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = entry.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    color = colors.cardElevated,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = entry.badge,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.cyan,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = entry.credit,
                                fontSize = 11.sp,
                                color = colors.textSecondary,
                                lineHeight = 15.sp
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = "Open ${entry.name}",
                            tint = colors.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    if (idx < entries.lastIndex) {
                        HorizontalDivider(
                            color = colors.cardBorder.copy(alpha = 0.65f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Attributions Sheet Dark", widthDp = 412, heightDp = 820)
@Composable
private fun AttributionsSheetDarkPreview() {
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        AttributionsSheetContent(onClose = {})
    }
}

@Preview(name = "Attributions Sheet Light", widthDp = 412, heightDp = 820)
@Composable
private fun AttributionsSheetLightPreview() {
    SkyPulseTheme(themeMode = ThemeMode.LIGHT) {
        AttributionsSheetContent(onClose = {})
    }
}
