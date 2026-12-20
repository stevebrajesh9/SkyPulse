package com.skypulse.flighttracker.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Description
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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.skypulse.flighttracker.data.AirportDirectory
import com.skypulse.flighttracker.data.CalendarDetectedFlight
import com.skypulse.flighttracker.data.CalendarFlightScanner
import com.skypulse.flighttracker.data.CsvFlightRow
import com.skypulse.flighttracker.data.FlightCsvImporter
import com.skypulse.flighttracker.data.FlightFactory
import com.skypulse.flighttracker.data.FlightSearchCandidate
import com.skypulse.flighttracker.model.Airport
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.ParsedTicketResult
import com.skypulse.flighttracker.model.RouteMetadata
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.theme.bouncyPress
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class AddSheetMode { SEARCH, ROUTE, IMPORT_SYNC, MANUAL }

private val DISPLAY_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
private val CHIP_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.ENGLISH)
private val TIME_24_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

private fun parseFlexibleDate(input: String): LocalDate? {
    val s = input.trim()
    val patterns = listOf("dd MMM yyyy", "d MMM yyyy", "yyyy-MM-dd", "dd/MM/yyyy", "dd-MM-yyyy")
    for (p in patterns) {
        val parsed = runCatching { LocalDate.parse(s, DateTimeFormatter.ofPattern(p, Locale.ENGLISH)) }.getOrNull()
        if (parsed != null) return parsed
    }
    return null
}

private fun parseFlexibleTime(input: String): LocalTime? {
    val s = input.trim()
    val m = Regex("^(\\d{1,2}):(\\d{2})$").find(s) ?: return null
    val h = m.groupValues[1].toIntOrNull() ?: return null
    val min = m.groupValues[2].toIntOrNull() ?: return null
    return runCatching { LocalTime.of(h, min) }.getOrNull()
}

@Composable
fun AddFlightBottomSheet(
    visible: Boolean,
    latestUpcomingFlight: Flight?,
    isScanningTicket: Boolean,
    parsedTicket: ParsedTicketResult?,
    ticketError: String?,
    isSearchingFlights: Boolean,
    searchResults: List<FlightSearchCandidate>,
    searchError: String?,
    hasAirLabsKey: Boolean = true,
    isLookingUpRoute: Boolean = false,
    keylessRouteResult: RouteMetadata? = null,
    keylessRouteError: String? = null,
    onSearchFlightNumber: (String, LocalDate) -> Unit,
    onSearchRoute: (Airport, Airport, LocalDate) -> Unit,
    onLookupRouteKeyless: (String) -> Unit = {},
    onClearKeylessRoute: () -> Unit = {},
    onClearSearch: () -> Unit,
    onSelectSearchCandidate: (FlightSearchCandidate) -> Unit,
    onUploadTicketUri: (android.net.Uri) -> Unit,
    onImportCalendarFlights: (List<CalendarDetectedFlight>) -> Unit = {},
    onImportCsvFlights: (List<CsvFlightRow>) -> Unit = {},
    onParseBookingEmailText: (String) -> Boolean = { false },
    onOpenFractionChanged: (Float) -> Unit,
    onDismiss: () -> Unit,
    onAddManualFlight: (
        flightNumber: String,
        origin: Airport,
        dest: Airport,
        date: LocalDate,
        depTime: LocalTime,
        arrTime: LocalTime?,
        terminal: String,
        gate: String,
        seat: String,
        bookingRef: String,
        passengerName: String,
        sourceNote: String,
        autoPinNowBar: Boolean,
        boardingTimeOverride: String
    ) -> Unit
) {
    var modeName by rememberSaveable { mutableStateOf(AddSheetMode.SEARCH.name) }
    val mode = AddSheetMode.valueOf(modeName)

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedEpochDay by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    val selectedDate = remember(selectedEpochDay) { LocalDate.ofEpochDay(selectedEpochDay) }

    var routeOriginIata by rememberSaveable { mutableStateOf(latestUpcomingFlight?.origin?.iata ?: "BLR") }
    var routeDestIata by rememberSaveable { mutableStateOf(latestUpcomingFlight?.destination?.iata ?: "SIN") }

    // Manual / OCR fields
    var flightNumber by rememberSaveable { mutableStateOf("") }
    var originQuery by rememberSaveable { mutableStateOf("") }
    var destQuery by rememberSaveable { mutableStateOf("") }
    var flightDateText by rememberSaveable { mutableStateOf(LocalDate.now().format(DISPLAY_DATE_FMT)) }
    var depTimeText by rememberSaveable { mutableStateOf("09:00") }
    var arrTimeText by rememberSaveable { mutableStateOf("") }
    var terminal by rememberSaveable { mutableStateOf("") }
    var gate by rememberSaveable { mutableStateOf("") }
    var seat by rememberSaveable { mutableStateOf("") }
    var boardingTimeText by rememberSaveable { mutableStateOf("") }
    var bookingRef by rememberSaveable { mutableStateOf("") }
    var passengerName by rememberSaveable { mutableStateOf("") }
    var sourceNote by rememberSaveable { mutableStateOf("Manual Entry") }
    var pinNowBar by rememberSaveable { mutableStateOf(false) }

    // Jump into Manual Review automatically once a PDF/boarding pass finishes scanning
    LaunchedEffect(parsedTicket) {
        parsedTicket?.let { parsed ->
            parsed.flightNumber?.let { flightNumber = it }
            parsed.originIata?.let { originQuery = it }
            parsed.destinationIata?.let { destQuery = it }
            parsed.flightDate?.let { flightDateText = it.format(DISPLAY_DATE_FMT) }
            parsed.seat?.let { seat = it }
            boardingTimeText = parsed.boardingTime.orEmpty()
            parsed.bookingRef?.let { bookingRef = it }
            parsed.passengerName?.let { passengerName = it }
            sourceNote = if (parsed.parsedFromBarcode) "Boarding Pass Barcode" else "Ticket OCR Scan"
            modeName = AddSheetMode.MANUAL.name
        }
    }

    // Reset to main Search view each time sheet re-opens
    LaunchedEffect(visible) {
        if (visible) {
            modeName = AddSheetMode.SEARCH.name
            searchQuery = ""
            onClearSearch()
            onClearKeylessRoute()
        }
    }

    // Auto-fill Manual form origin/destination when keyless Layer 2 lookup succeeds while in Manual mode
    LaunchedEffect(keylessRouteResult) {
        if (keylessRouteResult != null && mode == AddSheetMode.MANUAL) {
            flightNumber = keylessRouteResult.flightNumber
            originQuery = keylessRouteResult.originIata
            destQuery = keylessRouteResult.destinationIata
            sourceNote = "Keyless Route (${keylessRouteResult.source})"
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onUploadTicketUri(uri)
    }

    AppleSheetOverlay(
        visible = visible,
        onDismiss = onDismiss,
        onOpenFractionChanged = onOpenFractionChanged
    ) { requestClose ->
        val colors = SkyPulseTheme.colors
        // Shared Apple-style sticky header with optional Back + circular X button
        SheetHeader(
            title = when (mode) {
                AddSheetMode.SEARCH -> "Add Flight"
                AddSheetMode.ROUTE -> "Find by Route"
                AddSheetMode.IMPORT_SYNC -> "Import & Sync"
                AddSheetMode.MANUAL -> if (parsedTicket != null) "Review Ticket" else "Manual Entry"
            },
            subtitle = if (mode == AddSheetMode.SEARCH) "Enter airline, airport, or flight" else null,
            onBack = if (mode != AddSheetMode.SEARCH) {
                {
                    modeName = AddSheetMode.SEARCH.name
                    onClearSearch()
                }
            } else null,
            onClose = requestClose
        )

        // Body with top fade gradient under header
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    (slideInHorizontally(SkyPulseMotion.spatialSpring()) { if (forward) it / 4 else -it / 4 } +
                        fadeIn(SkyPulseMotion.effectSpring())) togetherWith
                        (slideOutHorizontally(SkyPulseMotion.gentleSpring()) { if (forward) -it / 6 else it / 6 } +
                            fadeOut(SkyPulseMotion.effectSpring()))
                },
                label = "add_sheet_mode"
            ) { activeMode ->
                when (activeMode) {
                    AddSheetMode.SEARCH -> FlightySearchView(
                        searchQuery = searchQuery,
                        onQueryChange = {
                            searchQuery = it
                            if (it.isBlank()) {
                                onClearSearch()
                                onClearKeylessRoute()
                            }
                        },
                        selectedDate = selectedDate,
                        onSelectDate = { selectedEpochDay = it.toEpochDay() },
                        latestUpcomingFlight = latestUpcomingFlight,
                        hasAirLabsKey = hasAirLabsKey,
                        isSearching = isSearchingFlights,
                        searchResults = searchResults,
                        searchError = searchError,
                        isLookingUpRoute = isLookingUpRoute,
                        keylessRouteResult = keylessRouteResult,
                        keylessRouteError = keylessRouteError,
                        isScanningTicket = isScanningTicket,
                        ticketError = ticketError,
                        onTriggerFlightSearch = { q ->
                            if (hasAirLabsKey) onSearchFlightNumber(q, selectedDate)
                            else onLookupRouteKeyless(q)
                        },
                        onApplyKeylessRoute = { route ->
                            flightNumber = route.flightNumber
                            originQuery = route.originIata
                            destQuery = route.destinationIata
                            flightDateText = selectedDate.format(DISPLAY_DATE_FMT)
                            sourceNote = "Keyless Route (${route.source})"
                            modeName = AddSheetMode.MANUAL.name
                        },
                        onPickAirportForRoute = { ap ->
                            routeOriginIata = ap.iata
                            routeDestIata = ""
                            onClearSearch()
                            modeName = AddSheetMode.ROUTE.name
                        },
                        onReturnFlightTap = { orig, dest ->
                            routeOriginIata = orig.iata
                            routeDestIata = dest.iata
                            modeName = AddSheetMode.ROUTE.name
                            onSearchRoute(orig, dest, selectedDate)
                        },
                        onSelectCandidate = { cand ->
                            onSelectSearchCandidate(cand)
                            requestClose()
                        },
                        onOpenRouteMode = {
                            onClearSearch()
                            modeName = AddSheetMode.ROUTE.name
                        },
                        onOpenImportSyncMode = {
                            onClearSearch()
                            modeName = AddSheetMode.IMPORT_SYNC.name
                        },
                        onOpenScanTicket = { documentPicker.launch(arrayOf("application/pdf", "image/*")) },
                        onOpenManualMode = { modeName = AddSheetMode.MANUAL.name }
                    )

                    AddSheetMode.ROUTE -> FlightyRouteSearchView(
                        originIata = routeOriginIata,
                        destIata = routeDestIata,
                        onOriginChange = { routeOriginIata = it },
                        onDestChange = { routeDestIata = it },
                        selectedDate = selectedDate,
                        onSelectDate = { selectedEpochDay = it.toEpochDay() },
                        isSearching = isSearchingFlights,
                        searchResults = searchResults,
                        searchError = searchError,
                        onRunRouteSearch = { o, d -> onSearchRoute(o, d, selectedDate) },
                        onSelectCandidate = { cand ->
                            onSelectSearchCandidate(cand)
                            requestClose()
                        }
                    )

                    AddSheetMode.IMPORT_SYNC -> ImportAndSyncView(
                        onImportSelected = { items ->
                            onImportCalendarFlights(items)
                            requestClose()
                        },
                        onImportCsvSelected = { rows ->
                            onImportCsvFlights(rows)
                            requestClose()
                        },
                        onParseEmailText = { text ->
                            onParseBookingEmailText(text)
                        }
                    )

                    AddSheetMode.MANUAL -> ManualFlightFormView(
                        flightNumber = flightNumber, onFlightNumber = { flightNumber = it },
                        originQuery = originQuery, onOriginQuery = { originQuery = it },
                        destQuery = destQuery, onDestQuery = { destQuery = it },
                        flightDateText = flightDateText, onFlightDateText = { flightDateText = it },
                        depTimeText = depTimeText, onDepTimeText = { depTimeText = it },
                        arrTimeText = arrTimeText, onArrTimeText = { arrTimeText = it },
                        terminal = terminal, onTerminal = { terminal = it },
                        gate = gate, onGate = { gate = it },
                        seat = seat, onSeat = { seat = it },
                        boardingTimeText = boardingTimeText, onBoardingTimeText = { boardingTimeText = it },
                        bookingRef = bookingRef, onBookingRef = { bookingRef = it },
                        parsedTicket = parsedTicket,
                        hasAirLabsKey = hasAirLabsKey,
                        isLookingUpRoute = isLookingUpRoute,
                        keylessRouteResult = keylessRouteResult,
                        keylessRouteError = keylessRouteError,
                        onLookupRouteKeyless = onLookupRouteKeyless,
                        pinNowBar = pinNowBar, onPinNowBar = { pinNowBar = it },
                        onSubmit = { num, orig, dest, date, dep, arr, normalizedBoarding ->
                            onAddManualFlight(
                                num, orig, dest, date, dep, arr,
                                terminal, gate, seat, bookingRef, passengerName, sourceNote, pinNowBar,
                                normalizedBoarding
                            )
                            requestClose()
                        }
                    )
                }
            }

            // Smooth top scroll fade gradient right beneath the sticky sheet header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(listOf(colors.sheetBackground, Color.Transparent))
                    )
            )
        }
    }
}

@Composable
private fun FlightySearchView(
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
    val matchingAirports = remember(searchQuery, looksLikeFlightNum) {
        if (searchQuery.trim().length >= 2 && looksLikeFlightNum == null) {
            AirportDirectory.search(searchQuery, limit = 6)
        } else emptyList()
    }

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
                placeholder = { Text("SQ 509, BLR, Singapore...", color = colors.textMuted) },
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

        // Quick date chips (contiguous today..+7d)
        item {
            DateChipRow(selectedDate = selectedDate, onSelectDate = onSelectDate, allowCustomDate = false)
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

        // Matching airports from 7,913-airport directory
        if (matchingAirports.isNotEmpty()) {
            item {
                Text(
                    text = "AIRPORTS (TAP TO SEARCH ROUTE)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = colors.textSecondary
                )
            }
            items(matchingAirports, key = { it.iata }) { ap ->
                AirportResultRow(airport = ap, onClick = { onPickAirportForRoute(ap) })
            }
        }

        // Default shortcuts when query is empty
        if (searchQuery.isBlank() && searchResults.isEmpty()) {
            if (latestUpcomingFlight != null) {
                item {
                    QuickActionRow(
                        icon = Icons.Rounded.SwapHoriz,
                        title = "Return Flight",
                        subtitle = "${latestUpcomingFlight.destination.iata} → ${latestUpcomingFlight.origin.iata}",
                        accent = colors.emerald,
                        onClick = { onReturnFlightTap(latestUpcomingFlight.destination, latestUpcomingFlight.origin) }
                    )
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "MORE",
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
                            title = "Find by Route & Date",
                            subtitle = "Browse real flights between any two airports",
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
                            title = "Find by Flight Number",
                            subtitle = "Type e.g. SQ 509, 6E 1457, BA 117 above",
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
                            title = "Manual Entry",
                            subtitle = "Type custom flight details offline",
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

@Composable
private fun ImportAndSyncView(
    onImportSelected: (List<CalendarDetectedFlight>) -> Unit,
    onImportCsvSelected: (List<CsvFlightRow>) -> Unit,
    onParseEmailText: (String) -> Boolean
) {
    val colors = SkyPulseTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isScanningCalendar by remember { mutableStateOf(false) }
    var calendarScanned by remember { mutableStateOf(false) }
    var calendarPermDenied by remember { mutableStateOf(false) }
    var detectedFlights by remember { mutableStateOf<List<CalendarDetectedFlight>>(emptyList()) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    var showEmailBox by rememberSaveable { mutableStateOf(false) }
    var emailTextDraft by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }

    var csvRows by remember { mutableStateOf<List<CsvFlightRow>>(emptyList()) }
    var csvSelectedRows by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var csvError by remember { mutableStateOf<String?>(null) }
    var csvLoaded by remember { mutableStateOf(false) }

    val csvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            val parsed = FlightCsvImporter.parseCsv(content)
            csvRows = parsed
            csvSelectedRows = parsed.map { it.rowIndex }.toSet()
            csvLoaded = true
            csvError = if (parsed.isEmpty()) "No valid flights found in that CSV file." else null
        }
    }

    fun runCalendarScan() {
        scope.launch {
            isScanningCalendar = true
            calendarPermDenied = false
            val results = CalendarFlightScanner.scanDeviceCalendars(context)
            detectedFlights = results
            selectedIds = results.filter { it.canImport }.map { it.eventId }.toSet()
            calendarScanned = true
            isScanningCalendar = false
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCalendarScan()
        } else {
            calendarPermDenied = true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Pull flights into SkyPulse without leaving the app.",
                fontSize = 13.sp,
                color = colors.textSecondary
            )
        }

        // 1. Calendar Sync (working offline on-device CalendarContract scanner)
        item {
            Surface(
                color = colors.cardSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.emeraldDim)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Event,
                                contentDescription = null,
                                tint = colors.emerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Calendar Sync", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text("Offline on-device scan via CalendarContract", fontSize = 12.sp, color = colors.textSecondary)
                        }
                    }

                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_CALENDAR
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) runCalendarScan()
                            else calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                        },
                        enabled = !isScanningCalendar,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        if (isScanningCalendar) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Scanning Calendar…", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text(
                                text = if (calendarScanned) "Scan Calendar Again" else "Scan Device Calendar",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (calendarPermDenied) {
                        Text(
                            text = "Calendar permission is required to scan flight events locally. Your events never leave your device.",
                            fontSize = 12.sp,
                            color = colors.amber
                        )
                    }

                    if (calendarScanned && detectedFlights.isEmpty()) {
                        Surface(
                            color = colors.cardElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No flight events detected in your calendar (checked past 30 days to next 12 months).",
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (detectedFlights.isNotEmpty()) {
                        Text(
                            text = "DETECTED FLIGHTS (${detectedFlights.size})",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = colors.textMuted
                        )

                        detectedFlights.forEach { item ->
                            val dateStr = remember(item.departureEpochMs) {
                                Instant.ofEpochMilli(item.departureEpochMs)
                                    .atZone(item.origin?.zone ?: ZoneId.systemDefault())
                                    .toLocalDate()
                                    .format(CHIP_DATE_FMT)
                            }
                            val checked = item.eventId in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.cardElevated)
                                    .clickable(enabled = item.canImport) {
                                        selectedIds = if (checked) selectedIds - item.eventId else selectedIds + item.eventId
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    enabled = item.canImport,
                                    onCheckedChange = { isChecked ->
                                        selectedIds = if (isChecked) selectedIds + item.eventId else selectedIds - item.eventId
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = colors.emerald, checkmarkColor = Color.White)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    val titleLine = buildString {
                                        append(item.flightNumber ?: item.eventTitle)
                                        if (item.origin != null && item.destination != null) {
                                            append(" • ${item.origin.iata} → ${item.destination.iata}")
                                        }
                                    }
                                    Text(titleLine, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (item.canImport) {
                                            "$dateStr • ${item.eventTitle}"
                                        } else {
                                            "$dateStr • Airport codes missing (add manually)"
                                        },
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        val importable = detectedFlights.filter { it.eventId in selectedIds && it.canImport }
                        Button(
                            onClick = { onImportSelected(importable) },
                            enabled = importable.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                            modifier = Modifier.fillMaxWidth().height(42.dp)
                        ) {
                            Text(
                                text = "Import Selected (${importable.size})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 2. Scan Email / Share Sheet Import (100% on-device, $0, zero OAuth)
        item {
            Surface(
                onClick = { showEmailBox = !showEmailBox },
                color = colors.cardSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.cyanDim)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = null,
                                tint = colors.cyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Booking Email / Share Sheet", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text("Share or paste confirmation text offline (\$0)", fontSize = 12.sp, color = colors.textSecondary)
                        }
                    }

                    if (showEmailBox) {
                        Text(
                            text = "Tip: Share any booking email text, .eml, or PDF directly from your mail app to SkyPulse — processed 100% on-device with zero OAuth.",
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                            lineHeight = 16.sp
                        )
                        OutlinedTextField(
                            value = emailTextDraft,
                            onValueChange = { emailTextDraft = it; emailError = null },
                            placeholder = { Text("Paste confirmation text (e.g. Flight SQ 509 BLR -> SIN, PNR...)", fontSize = 12.sp, color = colors.textMuted) },
                            minLines = 3,
                            maxLines = 5,
                            colors = themedFieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (emailError != null) {
                            Text(emailError.orEmpty(), fontSize = 11.sp, color = colors.rose)
                        }
                        Button(
                            onClick = {
                                val ok = onParseEmailText(emailTextDraft)
                                if (!ok) emailError = "No flight number or airport pair detected."
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.cyan, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(40.dp)
                        ) {
                            Text("Parse Email Text", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 3. Working On-Device CSV Importer (Flighty, myFlightradar24 & Generic Trip Logs)
        item {
            Surface(
                color = colors.cardSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.cardElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = colors.violet,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Import from Other Apps (.CSV)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text("Flighty, myFlightradar24 & standard trip logs", fontSize = 12.sp, color = colors.textSecondary)
                        }
                    }

                    Button(
                        onClick = {
                            csvPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain"))
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.violet, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Text(
                            text = if (csvLoaded) "Choose Another .CSV File" else "Select .CSV File",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (csvError != null) {
                        Text(csvError.orEmpty(), fontSize = 12.sp, color = colors.amber)
                    }

                    if (csvRows.isNotEmpty()) {
                        Text(
                            text = "PREVIEW (${csvRows.size} FLIGHTS • ${csvRows.first().sourceFormat})",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = colors.textMuted
                        )
                        csvRows.take(25).forEach { row ->
                            val checked = row.rowIndex in csvSelectedRows
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.cardElevated)
                                    .clickable {
                                        csvSelectedRows = if (checked) csvSelectedRows - row.rowIndex else csvSelectedRows + row.rowIndex
                                    }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        csvSelectedRows = if (isChecked) csvSelectedRows + row.rowIndex else csvSelectedRows - row.rowIndex
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = colors.violet, checkmarkColor = Color.White)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${row.flightNumber} • ${row.origin.iata} → ${row.destination.iata}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${row.date.format(CHIP_DATE_FMT)} • ${row.departureLocal.format(TIME_24_FMT)}",
                                        fontSize = 11.sp,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                        if (csvRows.size > 25) {
                            Text("Showing first 25 of ${csvRows.size} parsed rows; all selected will import.", fontSize = 11.sp, color = colors.textMuted)
                        }
                        val chosen = csvRows.filter { it.rowIndex in csvSelectedRows }
                        Button(
                            onClick = { onImportCsvSelected(chosen) },
                            enabled = chosen.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                            modifier = Modifier.fillMaxWidth().height(42.dp)
                        ) {
                            Text("Import Selected (${chosen.size})", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlightyRouteSearchView(
    originIata: String,
    destIata: String,
    onOriginChange: (String) -> Unit,
    onDestChange: (String) -> Unit,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    isSearching: Boolean,
    searchResults: List<FlightSearchCandidate>,
    searchError: String?,
    onRunRouteSearch: (Airport, Airport) -> Unit,
    onSelectCandidate: (FlightSearchCandidate) -> Unit
) {
    val colors = SkyPulseTheme.colors
    val origin = remember(originIata) { AirportDirectory.findByIata(originIata) }
    val dest = remember(destIata) { AirportDirectory.findByIata(destIata) }
    val originHints = remember(originIata, origin) {
        if (origin == null && originIata.trim().length >= 2) AirportDirectory.search(originIata, 4) else emptyList()
    }
    val destHints = remember(destIata, dest) {
        if (dest == null && destIata.trim().length >= 2) AirportDirectory.search(destIata, 4) else emptyList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Route pill inputs + swap button
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = originIata,
                    onValueChange = { onOriginChange(it.uppercase()) },
                    label = { Text("From") },
                    placeholder = { Text("BLR") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    colors = themedFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = {
                        val tmp = originIata
                        onOriginChange(destIata)
                        onDestChange(tmp)
                    },
                    color = colors.cardElevated,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap airports", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                    }
                }
                OutlinedTextField(
                    value = destIata,
                    onValueChange = { onDestChange(it.uppercase()) },
                    label = { Text("To") },
                    placeholder = { Text("SIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    colors = themedFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (originHints.isNotEmpty() || destHints.isNotEmpty()) {
            items(originHints, key = { "o_${it.iata}" }) { ap ->
                AirportResultRow(airport = ap, onClick = { onOriginChange(ap.iata) })
            }
            items(destHints, key = { "d_${it.iata}" }) { ap ->
                AirportResultRow(airport = ap, onClick = { onDestChange(ap.iata) })
            }
        }

        item {
            DateChipRow(selectedDate = selectedDate, onSelectDate = onSelectDate, allowCustomDate = true)
        }

        item {
            val ready = origin != null && dest != null && origin.iata != dest.iata
            Button(
                onClick = { if (origin != null && dest != null && origin.iata != dest.iata) onRunRouteSearch(origin, dest) },
                enabled = ready && !isSearching,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.inverseSurface,
                    contentColor = colors.inverseOnSurface
                ),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (isSearching) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.inverseOnSurface)
                    Spacer(Modifier.width(8.dp))
                    Text("Searching ${origin?.iata} → ${dest?.iata}…", fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        text = if (origin != null && dest != null && origin.iata != dest.iata) {
                            "Find Flights • ${origin.iata} → ${dest.iata} (${selectedDate.format(CHIP_DATE_FMT)})"
                        } else "Enter Origin & Destination IATA",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (searchError != null) {
            item { Text(searchError, fontSize = 12.sp, color = colors.rose) }
        }

        if (searchResults.isNotEmpty()) {
            item {
                Text(
                    text = "${searchResults.size} FLIGHTS FOUND • TAP TO ADD",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = colors.textSecondary
                )
            }
            items(searchResults, key = { "${it.flightNumber}_${it.departureLocal}" }) { cand ->
                FlightSearchResultCard(candidate = cand, onClick = { onSelectCandidate(cand) })
            }
        }
    }
}

@Composable
private fun FlightSearchResultCard(
    candidate: FlightSearchCandidate,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val durH = candidate.durationMinutes / 60
    val durM = candidate.durationMinutes % 60
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        color = colors.cardSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .bouncyPress(interaction, pressedScale = 0.97f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Flighty duration column
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(56.dp)
            ) {
                Text(
                    text = if (durH > 0) "${durH}h" else "${durM}m",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                if (durH > 0) {
                    Text(
                        text = "${durM}m",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${candidate.flightNumber} • ${candidate.airlineName}",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = candidate.statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (candidate.delayMinutes > 10 || candidate.statusLabel == "Cancelled") colors.rose else colors.emerald
                    )
                }
                Text(
                    text = "${candidate.origin.iata} to ${candidate.destination.iata}",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FlightTakeoff, contentDescription = null, tint = colors.emerald, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = candidate.departureLocal.format(TIME_24_FMT),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.emerald
                    )
                    candidate.arrivalLocal?.let { arr ->
                        Spacer(Modifier.width(14.dp))
                        Icon(Icons.Rounded.FlightLand, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = arr.format(TIME_24_FMT),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.cyan
                        )
                    }
                    if (candidate.gate.isNotBlank()) {
                        Spacer(Modifier.width(12.dp))
                        Text("Gate ${candidate.gate}", fontSize = 11.sp, color = colors.textSecondary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateChipRow(
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    allowCustomDate: Boolean = false
) {
    val colors = SkyPulseTheme.colors
    val today = remember { LocalDate.now() }
    val offsets = remember { (0..7).toList() }
    val isCustomDate = remember(selectedDate, today) {
        val diff = java.time.temporal.ChronoUnit.DAYS.between(today, selectedDate)
        diff !in 0L..7L
    }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker && allowCustomDate) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { ms ->
                            val picked = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                            onSelectDate(picked)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK", color = colors.cyan, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            },
            colors = DatePickerDefaults.colors(containerColor = colors.cardSurface)
        ) {
            DatePicker(
                state = pickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = colors.cardSurface,
                    titleContentColor = colors.textPrimary,
                    headlineContentColor = colors.textPrimary,
                    weekdayContentColor = colors.textSecondary,
                    subheadContentColor = colors.textSecondary,
                    yearContentColor = colors.textPrimary,
                    currentYearContentColor = colors.cyan,
                    selectedYearContentColor = Color.White,
                    selectedYearContainerColor = colors.cyan,
                    dayContentColor = colors.textPrimary,
                    selectedDayContentColor = Color.White,
                    selectedDayContainerColor = colors.cyan,
                    todayContentColor = colors.cyan,
                    todayDateBorderColor = colors.cyan
                )
            )
        }
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (allowCustomDate) {
            item(key = "pick_date") {
                Surface(
                    onClick = { showDatePicker = true },
                    color = if (isCustomDate) colors.cyan else colors.cardElevated,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, if (isCustomDate) colors.cyan else colors.cyan.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Pick any date",
                            tint = if (isCustomDate) Color.White else colors.cyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isCustomDate) selectedDate.format(DISPLAY_DATE_FMT) else "Pick Date",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCustomDate) Color.White else colors.textPrimary
                        )
                    }
                }
            }
        }

        items(offsets) { offset ->
            val date = today.plusDays(offset.toLong())
            val label = when (offset) {
                0 -> "Today"
                1 -> "Tomorrow"
                else -> date.format(CHIP_DATE_FMT)
            }
            val selected = date == selectedDate
            Surface(
                onClick = { onSelectDate(date) },
                color = if (selected) colors.inverseSurface else colors.cardElevated,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, if (selected) colors.inverseSurface else colors.cardBorder)
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) colors.inverseOnSurface else colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        color = colors.cardSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .bouncyPress(interaction, pressedScale = 0.98f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                Text(subtitle, fontSize = 12.sp, color = colors.textSecondary)
            }
        }
    }
}

@Composable
private fun MoreMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.cyan)
        } else {
            Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            Text(subtitle, fontSize = 12.sp, color = colors.textSecondary)
        }
    }
}

@Composable
private fun AirportResultRow(airport: Airport, onClick: () -> Unit) {
    val colors = SkyPulseTheme.colors
    Surface(
        onClick = onClick,
        color = colors.cardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(color = colors.cardElevated, shape = RoundedCornerShape(8.dp)) {
                Text(
                    text = airport.iata,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(airport.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${airport.iata} • ${airport.icao} • ${airport.city}", fontSize = 12.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManualFlightFormView(
    flightNumber: String, onFlightNumber: (String) -> Unit,
    originQuery: String, onOriginQuery: (String) -> Unit,
    destQuery: String, onDestQuery: (String) -> Unit,
    flightDateText: String, onFlightDateText: (String) -> Unit,
    depTimeText: String, onDepTimeText: (String) -> Unit,
    arrTimeText: String, onArrTimeText: (String) -> Unit,
    terminal: String, onTerminal: (String) -> Unit,
    gate: String, onGate: (String) -> Unit,
    seat: String, onSeat: (String) -> Unit,
    boardingTimeText: String, onBoardingTimeText: (String) -> Unit,
    bookingRef: String, onBookingRef: (String) -> Unit,
    parsedTicket: ParsedTicketResult?,
    hasAirLabsKey: Boolean = true,
    isLookingUpRoute: Boolean = false,
    keylessRouteResult: RouteMetadata? = null,
    keylessRouteError: String? = null,
    onLookupRouteKeyless: (String) -> Unit = {},
    pinNowBar: Boolean, onPinNowBar: (Boolean) -> Unit,
    onSubmit: (String, Airport, Airport, LocalDate, LocalTime, LocalTime?, String) -> Unit
) {
    val colors = SkyPulseTheme.colors
    var validationError by remember { mutableStateOf<String?>(null) }
    val resolvedOrigin = remember(originQuery) { AirportDirectory.findByIata(originQuery) }
    val resolvedDest = remember(destQuery) { AirportDirectory.findByIata(destQuery) }
    val originSuggestions = remember(originQuery, resolvedOrigin) {
        if (resolvedOrigin == null) AirportDirectory.search(originQuery, 4) else emptyList()
    }
    val destSuggestions = remember(destQuery, resolvedDest) {
        if (resolvedDest == null) AirportDirectory.search(destQuery, 4) else emptyList()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (parsedTicket != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.emeraldDim, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (parsedTicket.parsedFromBarcode) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colors.emerald,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(parsedTicket.rawSummary, fontSize = 12.sp, color = colors.emerald, fontWeight = FontWeight.Medium)
            }
        }

        val fieldColors = themedFieldColors()
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = flightNumber, onValueChange = { onFlightNumber(it.uppercase()); validationError = null },
                label = { Text("Flight #") }, placeholder = { Text("SQ 509") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1.1f)
            )
            OutlinedTextField(
                value = flightDateText, onValueChange = { onFlightDateText(it); validationError = null },
                label = { Text("Date") }, singleLine = true,
                colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)
            )
        }

        if (!hasAirLabsKey) {
            val normalizedNum = remember(flightNumber) { FlightFactory.normalizeFlightNumber(flightNumber) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    onClick = { normalizedNum?.let(onLookupRouteKeyless) },
                    enabled = normalizedNum != null && !isLookingUpRoute,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLookingUpRoute) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = colors.cyan)
                        Spacer(Modifier.width(8.dp))
                        Text("Looking up route…", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.cyan)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (normalizedNum != null) "Auto-fill $normalizedNum route (free)" else "Type flight # to auto-fill route",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (normalizedNum != null) colors.cyan else colors.textMuted
                        )
                    }
                }
                Text(
                    text = when {
                        keylessRouteError != null -> keylessRouteError
                        keylessRouteResult != null -> "Route filled via ${keylessRouteResult.source}. Enter departure time & gate manually or add an AirLabs key."
                        else -> "Route auto-fill works without a key. Times & gates require manual entry or an AirLabs key."
                    },
                    fontSize = 11.sp,
                    color = if (keylessRouteError != null) colors.amber else colors.textMuted,
                    lineHeight = 15.sp
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = originQuery, onValueChange = { onOriginQuery(it.uppercase()); validationError = null },
                label = { Text("From (IATA)") },
                supportingText = { Text(resolvedOrigin?.city ?: "e.g. BLR", color = if (resolvedOrigin != null) colors.emerald else colors.textMuted, fontSize = 11.sp) },
                singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = destQuery, onValueChange = { onDestQuery(it.uppercase()); validationError = null },
                label = { Text("To (IATA)") },
                supportingText = { Text(resolvedDest?.city ?: "e.g. SIN", color = if (resolvedDest != null) colors.emerald else colors.textMuted, fontSize = 11.sp) },
                singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)
            )
        }

        if (originSuggestions.isNotEmpty() || destSuggestions.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                originSuggestions.forEach { ap ->
                    OutlinedButton(onClick = { onOriginQuery(ap.iata) }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("From: ${ap.iata} • ${ap.city}", fontSize = 11.sp, color = colors.textPrimary)
                    }
                }
                destSuggestions.forEach { ap ->
                    OutlinedButton(onClick = { onDestQuery(ap.iata) }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("To: ${ap.iata} • ${ap.city}", fontSize = 11.sp, color = colors.textPrimary)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = depTimeText, onValueChange = { onDepTimeText(it); validationError = null },
                label = { Text("Dep (HH:mm)") }, singleLine = true,
                colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = arrTimeText, onValueChange = { onArrTimeText(it); validationError = null },
                label = { Text("Arr (Optional)") }, placeholder = { Text("Auto") }, singleLine = true,
                colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = terminal, onValueChange = onTerminal, label = { Text("Term") }, singleLine = true, colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
            OutlinedTextField(value = gate, onValueChange = { onGate(it.uppercase()) }, label = { Text("Gate") }, singleLine = true, colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
            OutlinedTextField(value = seat, onValueChange = { onSeat(it.uppercase()) }, label = { Text("Seat") }, singleLine = true, colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(0.9f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = bookingRef, onValueChange = { onBookingRef(it.uppercase()) },
                label = { Text("Booking Ref / PNR") }, singleLine = true,
                colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1.2f)
            )
            OutlinedTextField(
                value = boardingTimeText, onValueChange = { onBoardingTimeText(it); validationError = null },
                label = { Text("Boarding (Opt.)") }, placeholder = { Text("Auto") }, singleLine = true,
                colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.cardSurface, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Pin to Now Bar", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                Text("Start Live Update immediately", fontSize = 11.sp, color = colors.textSecondary)
            }
            Switch(
                checked = pinNowBar,
                onCheckedChange = onPinNowBar,
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.emerald)
            )
        }

        if (validationError != null) {
            Text(validationError.orEmpty(), fontSize = 12.sp, color = colors.rose, fontWeight = FontWeight.Medium)
        }

        Button(
            onClick = {
                val norm = FlightFactory.normalizeFlightNumber(flightNumber)
                val o = AirportDirectory.findByIata(originQuery)
                val d = AirportDirectory.findByIata(destQuery)
                val dt = parseFlexibleDate(flightDateText)
                val dep = parseFlexibleTime(depTimeText)
                val arr = if (arrTimeText.isBlank()) null else parseFlexibleTime(arrTimeText)
                val brd = if (boardingTimeText.isBlank()) null else parseFlexibleTime(boardingTimeText)
                validationError = when {
                    norm == null -> "Enter a valid flight number (e.g. SQ 509)."
                    o == null -> "Unknown origin IATA '${originQuery.trim()}'."
                    d == null -> "Unknown destination IATA '${destQuery.trim()}'."
                    o.iata == d.iata -> "Origin and destination must differ."
                    dt == null -> "Use date format e.g. 18 Dec 2026."
                    dep == null -> "Use 24h HH:mm for departure time."
                    arrTimeText.isNotBlank() && arr == null -> "Use HH:mm for arrival time or leave blank."
                    boardingTimeText.isNotBlank() && brd == null -> "Enter boarding time as HH:mm (or leave blank for auto)."
                    else -> null
                }
                if (validationError == null) {
                    val normalizedBoarding = brd?.let { "%02d:%02d".format(Locale.ENGLISH, it.hour, it.minute) }.orEmpty()
                    onSubmit(norm!!, o!!, d!!, dt!!, dep!!, arr, normalizedBoarding)
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text("Add Flight", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun themedFieldColors() = skyPulseTextFieldColors(focusedAccent = SkyPulseTheme.colors.textPrimary)
