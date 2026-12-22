package com.skypulse.flighttracker.ui.components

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
import com.skypulse.flighttracker.data.AirportDirectory
import com.skypulse.flighttracker.data.CalendarDetectedFlight
import com.skypulse.flighttracker.data.CalendarFlightScanner
import com.skypulse.flighttracker.data.CsvFlightRow
import com.skypulse.flighttracker.data.FlightCsvImporter
import com.skypulse.flighttracker.data.FlightFactory
import com.skypulse.flighttracker.data.FlightQueryParser
import com.skypulse.flighttracker.data.FlightSearchCandidate
import com.skypulse.flighttracker.data.MultiFlightTicketResult
import com.skypulse.flighttracker.data.ParsedFlightLeg
import com.skypulse.flighttracker.data.ParsedFlightQuery
import com.skypulse.flighttracker.data.findMatchingSavedFlight
import com.skypulse.flighttracker.model.Airport
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.ParsedTicketResult
import com.skypulse.flighttracker.model.RouteMetadata
import com.skypulse.flighttracker.ui.theme.LocalReducedMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.theme.bouncyPress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class AddFlightInitialMode { SEARCH, IMPORT_SYNC, SCAN }

private enum class AddSheetMode { SEARCH, ROUTE, IMPORT_SYNC, MULTI_FLIGHT, MANUAL }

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
    initialMode: AddFlightInitialMode = AddFlightInitialMode.SEARCH,
    latestUpcomingFlight: Flight?,
    savedFlights: List<Flight> = emptyList(),
    isScanningTicket: Boolean,
    parsedTicket: ParsedTicketResult?,
    parsedMultiTicket: MultiFlightTicketResult? = null,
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
    onImportMultiTicketLegs: (List<ParsedFlightLeg>) -> Unit = {},
    onParseBookingEmailText: (String) -> Boolean = { false },
    onDidParseSharedLink: () -> Unit = {},
    onScanShortcutLaunched: () -> Unit = {},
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
    var routeOriginConfirmed by rememberSaveable { mutableStateOf(AirportDirectory.findByIata(routeOriginIata) != null) }
    var routeDestConfirmed by rememberSaveable { mutableStateOf(AirportDirectory.findByIata(routeDestIata) != null) }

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

    // Jump into Manual Review automatically once a single-leg PDF/boarding pass finishes scanning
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

    // Jump into Multi-Flight Checklist automatically when a multi-leg PDF/BCBP finishes scanning
    LaunchedEffect(parsedMultiTicket) {
        if (parsedMultiTicket != null && parsedMultiTicket.isMultiFlight) {
            modeName = AddSheetMode.MULTI_FLIGHT.name
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onUploadTicketUri(uri)
    }

    // Reset to requested initial view each time sheet re-opens
    LaunchedEffect(visible, initialMode) {
        if (visible) {
            modeName = when (initialMode) {
                AddFlightInitialMode.IMPORT_SYNC, AddFlightInitialMode.SCAN -> AddSheetMode.IMPORT_SYNC.name
                AddFlightInitialMode.SEARCH -> AddSheetMode.SEARCH.name
            }
            searchQuery = ""
            onClearSearch()
            onClearKeylessRoute()
            if (initialMode == AddFlightInitialMode.SCAN) {
                onScanShortcutLaunched()
                documentPicker.launch(arrayOf("application/pdf", "image/*"))
            }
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

    AppleSheetOverlay(
        visible = visible,
        onDismiss = onDismiss,
        onOpenFractionChanged = onOpenFractionChanged
    ) { requestClose ->
        val colors = SkyPulseTheme.colors
        val reducedMotion = LocalReducedMotion.current
        // Inner BackHandler composed AFTER AppleSheetOverlay's outer BackHandler so Android
        // back swipe / Back button on any "More" subpage pops cleanly back to ROOT instead of
        // closing the entire sheet.
        BackHandler(enabled = visible && mode != AddSheetMode.SEARCH) {
            modeName = AddSheetMode.SEARCH.name
            onClearSearch()
        }
        // Shared Apple-style sticky header with optional Back + circular X button
        SheetHeader(
            title = when (mode) {
                AddSheetMode.SEARCH -> "Add Flight"
                AddSheetMode.ROUTE -> "Find by Route"
                AddSheetMode.IMPORT_SYNC -> "Import & Sync"
                AddSheetMode.MULTI_FLIGHT -> "${parsedMultiTicket?.legs?.size ?: 0} Flights Found"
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
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        val forward = targetState.ordinal > initialState.ordinal
                        (slideInHorizontally(SkyPulseMotion.utilitySpring()) { if (forward) it / 6 else -it / 6 } +
                            fadeIn(SkyPulseMotion.utilityFadeTween())) togetherWith
                            (slideOutHorizontally(SkyPulseMotion.utilitySpring()) { if (forward) -it / 8 else it / 8 } +
                                fadeOut(SkyPulseMotion.tabExitTween()))
                    }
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
                        onApplySmartQuery = { smart ->
                            when (smart) {
                                is ParsedFlightQuery.RouteQuery -> {
                                    routeOriginIata = smart.origin.iata
                                    routeOriginConfirmed = true
                                    routeDestIata = smart.destination.iata
                                    routeDestConfirmed = true
                                    smart.date?.let { selectedEpochDay = it.toEpochDay() }
                                    val targetDate = smart.date ?: selectedDate
                                    onClearSearch()
                                    modeName = AddSheetMode.ROUTE.name
                                    if (hasAirLabsKey) {
                                        onSearchRoute(smart.origin, smart.destination, targetDate)
                                    }
                                }
                                is ParsedFlightQuery.FlightNumberQuery -> {
                                    smart.date?.let { selectedEpochDay = it.toEpochDay() }
                                    val targetDate = smart.date ?: selectedDate
                                    if (hasAirLabsKey) {
                                        onSearchFlightNumber(smart.flightNumber, targetDate)
                                    } else {
                                        flightNumber = smart.flightNumber
                                        flightDateText = targetDate.format(DISPLAY_DATE_FMT)
                                        onLookupRouteKeyless(smart.flightNumber)
                                    }
                                }
                            }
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
                            routeOriginConfirmed = true
                            routeDestIata = ""
                            routeDestConfirmed = false
                            onClearSearch()
                            modeName = AddSheetMode.ROUTE.name
                        },
                        onReturnFlightTap = { orig, dest ->
                            routeOriginIata = orig.iata
                            routeOriginConfirmed = true
                            routeDestIata = dest.iata
                            routeDestConfirmed = true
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
                        originQuery = routeOriginIata,
                        destQuery = routeDestIata,
                        originConfirmed = routeOriginConfirmed,
                        destConfirmed = routeDestConfirmed,
                        onOriginQueryChange = {
                            routeOriginIata = it
                            routeOriginConfirmed = false
                        },
                        onDestQueryChange = {
                            routeDestIata = it
                            routeDestConfirmed = false
                        },
                        onConfirmOrigin = { ap ->
                            routeOriginIata = ap.iata
                            routeOriginConfirmed = true
                        },
                        onConfirmDest = { ap ->
                            routeDestIata = ap.iata
                            routeDestConfirmed = true
                        },
                        onClearOrigin = {
                            routeOriginIata = ""
                            routeOriginConfirmed = false
                        },
                        onClearDest = {
                            routeDestIata = ""
                            routeDestConfirmed = false
                        },
                        onSwapAirports = {
                            val tmpQ = routeOriginIata
                            val tmpC = routeOriginConfirmed
                            routeOriginIata = routeDestIata
                            routeOriginConfirmed = routeDestConfirmed
                            routeDestIata = tmpQ
                            routeDestConfirmed = tmpC
                        },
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
                            val isShareLink = text.contains("skypulse://import", ignoreCase = true)
                            val ok = onParseBookingEmailText(text)
                            if (ok && isShareLink) {
                                onDidParseSharedLink()
                                requestClose()
                            }
                            ok
                        }
                    )

                    AddSheetMode.MULTI_FLIGHT -> MultiFlightChecklistView(
                        multiTicket = parsedMultiTicket,
                        savedFlights = savedFlights,
                        onAddLegs = { selectedLegs ->
                            onImportMultiTicketLegs(selectedLegs)
                            requestClose()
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
                        savedFlights = savedFlights,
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
    val matchingAirports = remember(searchQuery, looksLikeFlightNum, smartParsedQuery) {
        if (searchQuery.trim().length >= 2 && looksLikeFlightNum == null && smartParsedQuery !is ParsedFlightQuery.RouteQuery) {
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
    var editingCalEventId by remember { mutableStateOf<Long?>(null) }
    var editingCsvRowIndex by remember { mutableStateOf<Int?>(null) }

    val csvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
            }
            val parsed = withContext(Dispatchers.Default) {
                FlightCsvImporter.parseCsv(content)
            }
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
            val initial = CalendarFlightScanner.scanDeviceCalendars(context)
            val results = if (initial.any { it.needsRouteEnrichment }) {
                CalendarFlightScanner.enrichMissingRoutes(initial)
            } else {
                initial
            }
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
                                .background(colors.cardElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Event,
                                contentDescription = null,
                                tint = colors.textPrimary,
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
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.inverseSurface,
                            contentColor = colors.inverseOnSurface
                        ),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        if (isScanningCalendar) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.inverseOnSurface)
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
                            val itemZone = item.origin?.zone ?: ZoneId.systemDefault()
                            val itemDate = remember(item.departureEpochMs, itemZone) {
                                Instant.ofEpochMilli(item.departureEpochMs).atZone(itemZone).toLocalDate()
                            }
                            val dateStr = remember(itemDate) { itemDate.format(CHIP_DATE_FMT) }
                            val checked = item.eventId in selectedIds
                            val isEditingDate = editingCalEventId == item.eventId
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.cardElevated)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = item.canImport) {
                                            selectedIds = if (checked) selectedIds - item.eventId else selectedIds + item.eventId
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        enabled = item.canImport,
                                        onCheckedChange = { isChecked ->
                                            selectedIds = if (isChecked) selectedIds + item.eventId else selectedIds - item.eventId
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = colors.inverseSurface,
                                            checkmarkColor = colors.inverseOnSurface
                                        )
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
                                    if (item.canImport) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit date",
                                            tint = if (isEditingDate) colors.textPrimary else colors.textMuted,
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    editingCalEventId = if (isEditingDate) null else item.eventId
                                                }
                                                .padding(6.dp)
                                        )
                                    }
                                }
                                if (isEditingDate) {
                                    FlightDateSelector(
                                        selectedDate = itemDate,
                                        onDateSelected = { newDate ->
                                            val depLocal = Instant.ofEpochMilli(item.departureEpochMs).atZone(itemZone).toLocalTime()
                                            val newDepMs = newDate.atTime(depLocal).atZone(itemZone).toInstant().toEpochMilli()
                                            val durationMs = (item.arrivalEpochMs - item.departureEpochMs).coerceAtLeast(30 * 60_000L)
                                            detectedFlights = detectedFlights.map {
                                                if (it.eventId == item.eventId) it.copy(
                                                    departureEpochMs = newDepMs,
                                                    arrivalEpochMs = newDepMs + durationMs
                                                ) else it
                                            }
                                            editingCalEventId = null
                                        }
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
                                .background(colors.cardElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Email,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Booking Email / Share Sheet", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text("Paste confirmation text or skypulse://import link (\$0)", fontSize = 12.sp, color = colors.textSecondary)
                        }
                    }

                    if (showEmailBox) {
                        Text(
                            text = "Tip: Share any booking email, PDF, or skypulse://import link directly to SkyPulse — processed 100% on-device with zero servers or OAuth.",
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                            lineHeight = 16.sp
                        )
                        OutlinedTextField(
                            value = emailTextDraft,
                            onValueChange = { emailTextDraft = it; emailError = null },
                            placeholder = { Text("Paste confirmation text or skypulse://import?v=1&d=…", fontSize = 12.sp, color = colors.textMuted) },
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
                                if (!ok) emailError = "No flight number, airport pair, or share link detected."
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.inverseSurface,
                                contentColor = colors.inverseOnSurface
                            ),
                            modifier = Modifier.fillMaxWidth().height(40.dp)
                        ) {
                            Text("Parse Email or Share Link", fontSize = 13.sp, fontWeight = FontWeight.Bold)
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
                                tint = colors.textPrimary,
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
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.inverseSurface,
                            contentColor = colors.inverseOnSurface
                        ),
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
                            val isEditingDate = editingCsvRowIndex == row.rowIndex
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.cardElevated)
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            csvSelectedRows = if (checked) csvSelectedRows - row.rowIndex else csvSelectedRows + row.rowIndex
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            csvSelectedRows = if (isChecked) csvSelectedRows + row.rowIndex else csvSelectedRows - row.rowIndex
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = colors.inverseSurface,
                                            checkmarkColor = colors.inverseOnSurface
                                        )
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
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit date",
                                        tint = if (isEditingDate) colors.textPrimary else colors.textMuted,
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                editingCsvRowIndex = if (isEditingDate) null else row.rowIndex
                                            }
                                            .padding(6.dp)
                                    )
                                }
                                if (isEditingDate) {
                                    FlightDateSelector(
                                        selectedDate = row.date,
                                        onDateSelected = { newDate ->
                                            csvRows = csvRows.map {
                                                if (it.rowIndex == row.rowIndex) it.copy(date = newDate) else it
                                            }
                                            editingCsvRowIndex = null
                                        }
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

private enum class RouteFieldTarget { ORIGIN, DEST }

@Composable
private fun FlightyRouteSearchView(
    originQuery: String,
    destQuery: String,
    originConfirmed: Boolean,
    destConfirmed: Boolean,
    onOriginQueryChange: (String) -> Unit,
    onDestQueryChange: (String) -> Unit,
    onConfirmOrigin: (Airport) -> Unit,
    onConfirmDest: (Airport) -> Unit,
    onClearOrigin: () -> Unit,
    onClearDest: () -> Unit,
    onSwapAirports: () -> Unit,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    isSearching: Boolean,
    searchResults: List<FlightSearchCandidate>,
    searchError: String?,
    onRunRouteSearch: (Airport, Airport) -> Unit,
    onSelectCandidate: (FlightSearchCandidate) -> Unit
) {
    val colors = SkyPulseTheme.colors
    val focusManager = LocalFocusManager.current
    var activeField by remember { mutableStateOf<RouteFieldTarget?>(null) }

    val origin = remember(originQuery, originConfirmed) {
        if (originConfirmed) AirportDirectory.findByIata(originQuery) else null
    }
    val dest = remember(destQuery, destConfirmed) {
        if (destConfirmed) AirportDirectory.findByIata(destQuery) else null
    }
    val originExactMatch = remember(originQuery) { AirportDirectory.findByIata(originQuery.trim()) }
    val destExactMatch = remember(destQuery) { AirportDirectory.findByIata(destQuery.trim()) }

    // Persistent suggestion selector: stays visible EVEN on exact 3-letter IATA matches (e.g. DXB)
    // until user explicitly taps an airport row or presses IME Done.
    val originHints = remember(originQuery, originConfirmed, originExactMatch) {
        if (!originConfirmed && originQuery.trim().length >= 2) {
            val searched = AirportDirectory.search(originQuery, 5)
            if (originExactMatch != null && searched.none { it.iata == originExactMatch.iata }) {
                listOf(originExactMatch) + searched.take(4)
            } else {
                searched
            }
        } else emptyList()
    }
    val destHints = remember(destQuery, destConfirmed, destExactMatch) {
        if (!destConfirmed && destQuery.trim().length >= 2) {
            val searched = AirportDirectory.search(destQuery, 5)
            if (destExactMatch != null && searched.none { it.iata == destExactMatch.iata }) {
                listOf(destExactMatch) + searched.take(4)
            } else {
                searched
            }
        } else emptyList()
    }

    val showOriginHints = originHints.isNotEmpty() && (activeField == RouteFieldTarget.ORIGIN || destHints.isEmpty())
    val showDestHints = destHints.isNotEmpty() && !showOriginHints

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Persistent confirmed airport selector pills / inputs + swap button
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (origin != null) {
                        ConfirmedAirportPill(
                            label = "FROM",
                            airport = origin,
                            onEdit = {
                                onClearOrigin()
                                activeField = RouteFieldTarget.ORIGIN
                            },
                            onClear = {
                                onClearOrigin()
                                activeField = RouteFieldTarget.ORIGIN
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        OutlinedTextField(
                            value = originQuery,
                            onValueChange = {
                                activeField = RouteFieldTarget.ORIGIN
                                onOriginQueryChange(it.uppercase())
                            },
                            label = { Text("From") },
                            placeholder = { Text("BLR or city") },
                            singleLine = true,
                            trailingIcon = if (originQuery.isNotBlank()) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear origin",
                                        tint = colors.textSecondary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable {
                                                onClearOrigin()
                                                activeField = RouteFieldTarget.ORIGIN
                                            }
                                    )
                                }
                            } else null,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (originExactMatch != null) {
                                        onConfirmOrigin(originExactMatch)
                                        activeField = if (dest == null) RouteFieldTarget.DEST else null
                                        focusManager.clearFocus()
                                    }
                                }
                            ),
                            colors = themedFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        onClick = {
                            onSwapAirports()
                            activeField = null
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

                    if (dest != null) {
                        ConfirmedAirportPill(
                            label = "TO",
                            airport = dest,
                            onEdit = {
                                onClearDest()
                                activeField = RouteFieldTarget.DEST
                            },
                            onClear = {
                                onClearDest()
                                activeField = RouteFieldTarget.DEST
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        OutlinedTextField(
                            value = destQuery,
                            onValueChange = {
                                activeField = RouteFieldTarget.DEST
                                onDestQueryChange(it.uppercase())
                            },
                            label = { Text("To") },
                            placeholder = { Text("DXB or city") },
                            singleLine = true,
                            trailingIcon = if (destQuery.isNotBlank()) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear destination",
                                        tint = colors.textSecondary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable {
                                                onClearDest()
                                                activeField = RouteFieldTarget.DEST
                                            }
                                    )
                                }
                            } else null,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (destExactMatch != null) {
                                        onConfirmDest(destExactMatch)
                                        activeField = null
                                        focusManager.clearFocus()
                                    }
                                }
                            ),
                            colors = themedFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (showOriginHints) {
            item {
                Text(
                    text = "SELECT ORIGIN AIRPORT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = colors.textMuted
                )
            }
            items(originHints, key = { "o_${it.iata}" }) { ap ->
                AirportResultRow(
                    airport = ap,
                    isExactMatch = ap.iata.equals(originQuery.trim(), ignoreCase = true),
                    onClick = {
                        onConfirmOrigin(ap)
                        activeField = if (dest == null) RouteFieldTarget.DEST else null
                        focusManager.clearFocus()
                    }
                )
            }
        } else if (showDestHints) {
            item {
                Text(
                    text = "SELECT DESTINATION AIRPORT",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = colors.textMuted
                )
            }
            items(destHints, key = { "d_${it.iata}" }) { ap ->
                AirportResultRow(
                    airport = ap,
                    isExactMatch = ap.iata.equals(destQuery.trim(), ignoreCase = true),
                    onClick = {
                        onConfirmDest(ap)
                        activeField = null
                        focusManager.clearFocus()
                    }
                )
            }
        }

        item {
            FlightDateSelector(
                selectedDate = selectedDate,
                onDateSelected = onSelectDate,
                label = "DEPARTURE DATE"
            )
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
private fun ConfirmedAirportPill(
    label: String,
    airport: Airport,
    onEdit: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Surface(
        onClick = onEdit,
        color = colors.cardElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier.height(54.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = airport.iata,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "$label selected",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = airport.city.ifBlank { airport.name },
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(colors.cardSurface)
                    .clickable(onClick = onClear)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear $label airport",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun AirportResultRow(
    airport: Airport,
    isExactMatch: Boolean = false,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    Surface(
        onClick = onClick,
        color = colors.cardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isExactMatch) 1.2.dp else 1.dp,
            color = if (isExactMatch) colors.textPrimary.copy(alpha = 0.55f) else colors.cardBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (isExactMatch) colors.inverseSurface else colors.cardElevated,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = airport.iata,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isExactMatch) colors.inverseOnSurface else colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isExactMatch) "${airport.iata} · ${airport.name}" else airport.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${airport.city}${if (airport.country.isNotBlank()) ", ${airport.country}" else ""} • ${airport.icao}",
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isExactMatch) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "TAP TO SELECT",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = colors.textSecondary
                )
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
    savedFlights: List<Flight> = emptyList(),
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

    val parsedManualDate = remember(flightDateText) { parseFlexibleDate(flightDateText) ?: LocalDate.now() }
    val matchedSavedFlight = remember(savedFlights, flightNumber, parsedManualDate, originQuery, destQuery) {
        findMatchingSavedFlight(
            existingFlights = savedFlights,
            flightNumber = flightNumber,
            departureDate = parsedManualDate,
            originIata = originQuery,
            destinationIata = destQuery
        )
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
        if (matchedSavedFlight != null) {
            Surface(
                color = colors.cyanDim,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Matches saved flight · Will update with new boarding details",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.cyan
                    )
                }
            }
        }

        val fieldColors = themedFieldColors()
        OutlinedTextField(
            value = flightNumber, onValueChange = { onFlightNumber(it.uppercase()); validationError = null },
            label = { Text("Flight #") }, placeholder = { Text("SQ 509") }, singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
            colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
        )
        FlightDateSelector(
            selectedDate = parsedManualDate,
            onDateSelected = { picked ->
                onFlightDateText(picked.format(DISPLAY_DATE_FMT))
                validationError = null
            },
            label = "FLIGHT DATE"
        )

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
            Text(
                text = if (matchedSavedFlight != null) "Update Existing" else "Add Flight",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MultiFlightChecklistView(
    multiTicket: MultiFlightTicketResult?,
    savedFlights: List<Flight> = emptyList(),
    onAddLegs: (List<ParsedFlightLeg>) -> Unit
) {
    val colors = SkyPulseTheme.colors
    if (multiTicket == null || multiTicket.legs.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("No flight legs detected in this ticket.", fontSize = 14.sp, color = colors.textSecondary)
        }
        return
    }

    var legs by remember(multiTicket) { mutableStateOf(multiTicket.legs) }
    var editingIndex by remember(multiTicket) { mutableStateOf<Int?>(null) }
    val selectedLegs = remember(legs) { legs.filter { it.isSelected && it.canImport } }
    val matchingSelectedCount = remember(selectedLegs, savedFlights) {
        selectedLegs.count { leg ->
            findMatchingSavedFlight(savedFlights, leg.flightNumber, leg.flightDate, leg.originIata, leg.destinationIata) != null
        }
    }
    val newSelectedCount = (selectedLegs.size - matchingSelectedCount).coerceAtLeast(0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = colors.cardElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = buildString {
                            append("Scanned ${multiTicket.totalPagesScanned} ${if (multiTicket.totalPagesScanned == 1) "page" else "pages"}")
                            if (multiTicket.barcodeCount > 0) append(" • ${multiTicket.barcodeCount} BCBP")
                            multiTicket.sharedBookingRef?.let { append(" • PNR $it") }
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Review detected legs, toggle or edit any leg inline, then add all at once.",
                        fontSize = 11.sp,
                        color = colors.textSecondary
                    )
                }
            }
        }

        legs.forEachIndexed { idx, leg ->
            item(key = "leg_${idx}_${leg.flightNumber}_${leg.originIata}_${leg.destinationIata}") {
                val isEditing = editingIndex == idx
                val matchesSaved = remember(savedFlights, leg) {
                    findMatchingSavedFlight(savedFlights, leg.flightNumber, leg.flightDate, leg.originIata, leg.destinationIata) != null
                }
                val fieldColors = themedFieldColors()
                Surface(
                    color = colors.cardSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, if (leg.isSelected && leg.canImport) colors.textPrimary.copy(alpha = 0.25f) else colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = leg.isSelected && leg.canImport,
                                enabled = leg.canImport,
                                onCheckedChange = { checked ->
                                    legs = legs.mapIndexed { i, item ->
                                        if (i == idx) item.copy(isSelected = checked) else item
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = colors.inverseSurface,
                                    checkmarkColor = colors.inverseOnSurface
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${leg.originIata ?: "???"} → ${leg.destinationIata ?: "???"}",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.textPrimary
                                    )
                                    leg.flightNumber?.let { fn ->
                                        Surface(
                                            color = colors.cardElevated,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = fn,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                val meta = buildString {
                                    leg.flightDate?.let { append(it.format(CHIP_DATE_FMT)) } ?: append("Date needed")
                                    leg.departureTime?.let { append(" • ${it.format(TIME_24_FMT)}") }
                                    leg.arrivalTime?.let { append("→${it.format(TIME_24_FMT)}") }
                                    if (leg.overnightDayOffset > 0) append(" (+${leg.overnightDayOffset})")
                                }
                                Text(meta, fontSize = 11.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val details = buildList {
                                    if (!leg.terminal.isNullOrBlank()) {
                                        val shortT = com.skypulse.flighttracker.model.formatTerminalShort(leg.terminal)
                                        if (shortT != "—") add(shortT)
                                    }
                                    if (!leg.gate.isNullOrBlank()) add("Gate ${leg.gate}")
                                    if (!leg.seat.isNullOrBlank()) add("Seat ${leg.seat}")
                                    if (!leg.aircraftType.isNullOrBlank()) add(leg.aircraftType)
                                    if (!leg.cabinClass.isNullOrBlank()) add(leg.cabinClass)
                                    if (!leg.sectionHint.isNullOrBlank()) add(leg.sectionHint)
                                }.joinToString(" • ")
                                if (details.isNotBlank()) {
                                    Text(details, fontSize = 10.sp, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (matchesSaved) {
                                    Spacer(Modifier.height(3.dp))
                                    Surface(
                                        color = colors.cyanDim,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(0.6.dp, colors.cyan.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = "Matches saved flight · Will update",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.cyan,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit leg",
                                tint = if (isEditing) colors.textPrimary else colors.textMuted,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable { editingIndex = if (isEditing) null else idx }
                                    .padding(6.dp)
                            )
                        }

                        if (isEditing) {
                            HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = leg.flightNumber.orEmpty(),
                                    onValueChange = { v ->
                                        legs = legs.mapIndexed { i, it -> if (i == idx) it.copy(flightNumber = v.uppercase()) else it }
                                    },
                                    label = { Text("Flight #") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1.1f)
                                )
                                OutlinedTextField(
                                    value = leg.originIata.orEmpty(),
                                    onValueChange = { v ->
                                        legs = legs.mapIndexed { i, it -> if (i == idx) it.copy(originIata = v.uppercase().take(3)) else it }
                                    },
                                    label = { Text("From") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(0.9f)
                                )
                                OutlinedTextField(
                                    value = leg.destinationIata.orEmpty(),
                                    onValueChange = { v ->
                                        legs = legs.mapIndexed { i, it -> if (i == idx) it.copy(destinationIata = v.uppercase().take(3)) else it }
                                    },
                                    label = { Text("To") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(0.9f)
                                )
                            }
                            FlightDateSelector(
                                selectedDate = leg.flightDate ?: LocalDate.now(),
                                onDateSelected = { picked ->
                                    legs = legs.mapIndexed { i, it -> if (i == idx) it.copy(flightDate = picked) else it }
                                },
                                label = "LEG DATE"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                var depDraft by remember(idx, leg.departureTime) {
                                    mutableStateOf(leg.departureTime?.format(TIME_24_FMT).orEmpty())
                                }
                                OutlinedTextField(
                                    value = depDraft,
                                    onValueChange = { v ->
                                        depDraft = v
                                        parseFlexibleTime(v)?.let { parsedTime ->
                                            legs = legs.mapIndexed { i, it -> if (i == idx) it.copy(departureTime = parsedTime) else it }
                                        }
                                    },
                                    label = { Text("Dep HH:mm") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = leg.terminal.orEmpty(),
                                    onValueChange = { v ->
                                        legs = legs.mapIndexed { i, it -> if (i == idx) it.copy(terminal = v) else it }
                                    },
                                    label = { Text("Term") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(0.8f)
                                )
                                OutlinedTextField(
                                    value = leg.seat.orEmpty(),
                                    onValueChange = { v ->
                                        legs = legs.mapIndexed { i, it -> if (i == idx) it.copy(seat = v.uppercase()) else it }
                                    },
                                    label = { Text("Seat") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Button(
                onClick = { onAddLegs(selectedLegs) },
                enabled = selectedLegs.isNotEmpty(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.inverseSurface,
                    contentColor = colors.inverseOnSurface
                ),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                val ctaLabel = when {
                    selectedLegs.isEmpty() -> "Select Flights"
                    matchingSelectedCount == selectedLegs.size && selectedLegs.size == 1 -> "Update Existing"
                    matchingSelectedCount == selectedLegs.size -> "Update Existing (${selectedLegs.size})"
                    matchingSelectedCount > 0 && newSelectedCount > 0 -> "Add & Update ${selectedLegs.size} Flights"
                    selectedLegs.size == 1 -> "Add 1 Flight"
                    else -> "Add All ${selectedLegs.size} Flights"
                }
                Text(
                    text = ctaLabel,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun themedFieldColors() = skyPulseTextFieldColors(focusedAccent = SkyPulseTheme.colors.textPrimary)
