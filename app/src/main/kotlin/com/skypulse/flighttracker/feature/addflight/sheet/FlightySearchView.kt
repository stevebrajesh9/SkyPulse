package com.skypulse.flighttracker.feature.addflight.sheet

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FlightLand
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.feature.importexport.calendar.CalendarDetectedFlight
import com.skypulse.flighttracker.feature.importexport.calendar.CalendarFlightScanner
import com.skypulse.flighttracker.feature.importexport.csv.CsvFlightRow
import com.skypulse.flighttracker.feature.importexport.csv.FlightCsvImporter
import com.skypulse.flighttracker.feature.addflight.search.CategorizedSearchHelper
import com.skypulse.flighttracker.feature.addflight.search.FlightFactory
import com.skypulse.flighttracker.feature.addflight.search.FlightQueryParser
import com.skypulse.flighttracker.core.telemetry.providers.FlightSearchCandidate
import com.skypulse.flighttracker.feature.importexport.ticket.parser.MultiFlightTicketResult
import com.skypulse.flighttracker.feature.importexport.ticket.parser.ParsedFlightLeg
import com.skypulse.flighttracker.feature.addflight.search.ParsedFlightQuery
import com.skypulse.flighttracker.core.storage.flights.findMatchingSavedFlight
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.ParsedTicketResult
import com.skypulse.flighttracker.core.model.flight.RouteMetadata
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.skypulse.flighttracker.ui.design.controls.FlightDateSelector

@Composable
internal fun FlightySearchView(
    searchQuery: String,
    onQueryChange: (String) -> Unit,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    latestUpcomingFlight: Flight?,
    hasAirLabsKey: Boolean,
    isSearching: Boolean,
    searchResults: List<FlightSearchCandidate>,
    searchError: String?,
    isLookingUpRoute: Boolean,
    keylessRouteResult: RouteMetadata?,
    keylessRouteError: String?,
    isScanningTicket: Boolean,
    ticketError: String?,
    onTriggerFlightSearch: (String) -> Unit,
    onApplySmartQuery: (ParsedFlightQuery) -> Unit = {},
    onApplyKeylessRoute: (RouteMetadata) -> Unit,
    onPickAirportForRoute: (Airport) -> Unit,
    onReturnFlightTap: (Airport, Airport) -> Unit,
    onSelectCandidate: (FlightSearchCandidate) -> Unit,
    onOpenRouteMode: () -> Unit,
    onOpenImportSyncMode: () -> Unit,
    onOpenScanTicket: () -> Unit,
    onOpenManualMode: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val looksLikeFlightNum = remember(searchQuery) { FlightFactory.normalizeFlightNumber(searchQuery) }
    val smartParsedQuery = remember(searchQuery) {
        if (searchQuery.trim().length >= 4) FlightQueryParser.parse(searchQuery) else null
    }
    val categorizedResults = remember(searchQuery, looksLikeFlightNum, smartParsedQuery) {
        if (searchQuery.trim().length >= 2 && looksLikeFlightNum == null && smartParsedQuery !is ParsedFlightQuery.RouteQuery) {
            CategorizedSearchHelper.categorizedSearch(searchQuery)
        } else null
    }
    val matchingAirlines = categorizedResults?.airlines.orEmpty()
    val matchingAirports = categorizedResults?.airports.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Unified search bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.search_placeholder), color = colors.textMuted) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = colors.textSecondary,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable { onQueryChange("") }
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        looksLikeFlightNum?.let(onTriggerFlightSearch)
                    }
                ),
                shape = RoundedCornerShape(16.dp),
                colors = themedFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Full Date Picker (Today, Tomorrow, +2d + theme-matched Calendar dialog)
        item {
            FlightDateSelector(
                selectedDate = selectedDate,
                onDateSelected = onSelectDate
            )
        }

        // Offline Smart Parse Action Chip (typo-tolerant Route / Flight + Date extraction)
        if (smartParsedQuery != null && (looksLikeFlightNum == null || smartParsedQuery.dateWasExplicit)) {
            item {
                val smartInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onApplySmartQuery(smartParsedQuery) },
                    interactionSource = smartInteraction,
                    color = colors.inverseSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyPress(smartInteraction, pressedScale = 0.97f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.inverseOnSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = smartParsedQuery.chipLabel,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.inverseOnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when (smartParsedQuery) {
                                    is ParsedFlightQuery.RouteQuery ->
                                        "${smartParsedQuery.origin.city} to ${smartParsedQuery.destination.city} · Tap to open route"
                                    is ParsedFlightQuery.FlightNumberQuery ->
                                        if (hasAirLabsKey) "${smartParsedQuery.airlineName} · Tap to search"
                                        else "${smartParsedQuery.airlineName} · Free keyless route lookup"
                                },
                                fontSize = 11.sp,
                                color = colors.inverseOnSurface.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Direct live flight number lookup trigger (AirLabs schedule OR keyless Layer 2 route auto-fill)
        if (looksLikeFlightNum != null) {
            item {
                val interaction = remember { MutableInteractionSource() }
                val busy = if (hasAirLabsKey) isSearching else isLookingUpRoute
                Surface(
                    onClick = { onTriggerFlightSearch(looksLikeFlightNum) },
                    interactionSource = interaction,
                    color = colors.cyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.50f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyPress(interaction, pressedScale = 0.97f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (hasAirLabsKey) Icons.Rounded.Search else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = colors.cyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (hasAirLabsKey) {
                                        "Search flight $looksLikeFlightNum"
                                    } else {
                                        "Auto-fill route for $looksLikeFlightNum"
                                    },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = if (hasAirLabsKey) {
                                        "Live schedule for ${selectedDate.format(CHIP_DATE_FMT)}"
                                    } else {
                                        "Free route lookup (no key) · Times & gates require manual entry or an AirLabs key"
                                    },
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        if (busy) {
                            Spacer(Modifier.width(8.dp))
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.cyan)
                        }
                    }
                }
            }
        }

        if (!hasAirLabsKey && keylessRouteError != null) {
            item {
                Text(keylessRouteError, fontSize = 12.sp, color = colors.amber)
            }
        }

        if (!hasAirLabsKey && keylessRouteResult != null) {
            item {
                val origAirport = remember(keylessRouteResult.originIata) { AirportDirectory.findByIata(keylessRouteResult.originIata) }
                val destAirport = remember(keylessRouteResult.destinationIata) { AirportDirectory.findByIata(keylessRouteResult.destinationIata) }
                val interaction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onApplyKeylessRoute(keylessRouteResult) },
                    interactionSource = interaction,
                    color = colors.cardSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyPress(interaction, pressedScale = 0.97f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${keylessRouteResult.flightNumber} • ${keylessRouteResult.airlineName}",
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "TAP TO AUTO-FILL",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = colors.emerald
                            )
                        }
                        Text(
                            text = "${keylessRouteResult.originIata} → ${keylessRouteResult.destinationIata}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        if (origAirport != null && destAirport != null) {
                            Text(
                                text = "${origAirport.city} to ${destAirport.city}",
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = "Route found via ${keylessRouteResult.source}. Departure time & gate require manual entry or an AirLabs key.",
                            fontSize = 11.sp,
                            color = colors.textMuted,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }

        if (isSearching && looksLikeFlightNum == null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.cyan)
                    Spacer(Modifier.width(10.dp))
                    Text("Searching live flights…", fontSize = 13.sp, color = colors.textSecondary)
                }
            }
        }

        if (searchError != null) {
            item {
                Text(searchError, fontSize = 12.sp, color = colors.rose)
            }
        }

        // Live flight search results (tap 1x to add!)
        if (searchResults.isNotEmpty()) {
            item {
                Text(
                    text = "TAP FLIGHT TO ADD",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = colors.textSecondary
                )
            }
            items(searchResults, key = { "${it.flightNumber}_${it.origin.iata}_${it.departureLocal}" }) { cand ->
                FlightSearchResultCard(candidate = cand, onClick = { onSelectCandidate(cand) })
            }
        }

        // Dual-section Airlines + Airports (byAir-style simultaneous search)
        if (matchingAirlines.isNotEmpty()) {
            item {
                Text(
                    text = "AIRLINES",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = colors.textSecondary
                )
            }
            items(matchingAirlines, key = { "al_${it.airline.iata}" }) { hit ->
                val rec = hit.airline
                val badgeColor = remember(rec.iata) { Color(CategorizedSearchHelper.airlineBrandColorHex(rec.iata)) }
                val badgeTextColor = if (rec.iata == "TR") Color.Black else Color.White
                val interaction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onQueryChange("${rec.iata} ") },
                    interactionSource = interaction,
                    color = colors.cardSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyPress(interaction, pressedScale = 0.98f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(badgeColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = rec.iata,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeTextColor
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rec.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${rec.iata} · ${rec.icao}",
                                fontSize = 11.sp,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = "→",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textMuted
                        )
                    }
                }
            }
        }

        // Matching airports from 7,913-airport directory (with country flag emojis)
        if (matchingAirports.isNotEmpty()) {
            item {
                Text(
                    text = "AIRPORTS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = colors.textSecondary
                )
            }
            items(matchingAirports, key = { "ap_${it.airport.iata}" }) { hit ->
                val ap = hit.airport
                val flag = remember(ap.country) { CategorizedSearchHelper.countryFlagEmoji(ap.country) }
                val interaction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { onPickAirportForRoute(ap) },
                    interactionSource = interaction,
                    color = colors.cardSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyPress(interaction, pressedScale = 0.98f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(text = flag, fontSize = 20.sp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ap.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${ap.iata} · ${ap.city}, ${ap.country}",
                                fontSize = 11.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "→",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textMuted
                        )
                    }
                }
            }
        }

        // Default shortcuts when query is empty
        if (searchQuery.isBlank() && searchResults.isEmpty()) {
            if (latestUpcomingFlight != null) {
                item {
                    QuickActionRow(
                        icon = Icons.Rounded.SwapHoriz,
                        title = stringResource(R.string.search_return_flight),
                        subtitle = "${latestUpcomingFlight.destination.iata} → ${latestUpcomingFlight.origin.iata}",
                        accent = colors.emerald,
                        onClick = { onReturnFlightTap(latestUpcomingFlight.destination, latestUpcomingFlight.origin) }
                    )
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.search_more),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = colors.textMuted
                )
            }

            item {
                Surface(
                    color = colors.cardSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Column {
                        MoreMenuRow(
                            icon = Icons.Rounded.Route,
                            title = stringResource(R.string.search_by_route),
                            subtitle = stringResource(R.string.search_by_route_sub),
                            onClick = onOpenRouteMode
                        )
                        HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f), modifier = Modifier.padding(horizontal = 16.dp))
                        MoreMenuRow(
                            icon = Icons.Rounded.Sync,
                            title = "Import & Sync",
                            subtitle = "Calendar sync, email scan & CSV imports",
                            onClick = onOpenImportSyncMode
                        )
                        HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f), modifier = Modifier.padding(horizontal = 16.dp))
                        MoreMenuRow(
                            icon = Icons.Rounded.ConfirmationNumber,
                            title = stringResource(R.string.search_by_number),
                            subtitle = stringResource(R.string.search_by_number_sub),
                            onClick = { onQueryChange("SQ ") }
                        )
                        HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f), modifier = Modifier.padding(horizontal = 16.dp))
                        MoreMenuRow(
                            icon = Icons.Rounded.QrCodeScanner,
                            title = if (isScanningTicket) "Scanning Ticket…" else "Scan Boarding Pass / PDF",
                            subtitle = "100% offline IATA barcode & multi-page OCR",
                            loading = isScanningTicket,
                            onClick = { if (!isScanningTicket) onOpenScanTicket() }
                        )
                        HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f), modifier = Modifier.padding(horizontal = 16.dp))
                        MoreMenuRow(
                            icon = Icons.Rounded.EditNote,
                            title = stringResource(R.string.search_manual_title),
                            subtitle = stringResource(R.string.search_manual_sub),
                            onClick = onOpenManualMode
                        )
                    }
                }
            }

            if (ticketError != null) {
                item {
                    Text(ticketError, fontSize = 12.sp, color = colors.rose)
                }
            }
        }
    }
}
