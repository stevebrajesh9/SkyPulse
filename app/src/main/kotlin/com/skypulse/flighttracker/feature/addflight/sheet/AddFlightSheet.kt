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
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.feature.importexport.calendar.CalendarDetectedFlight
import com.skypulse.flighttracker.feature.importexport.calendar.CalendarFlightScanner
import com.skypulse.flighttracker.feature.importexport.csv.CsvFlightRow
import com.skypulse.flighttracker.feature.importexport.csv.FlightCsvImporter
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
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.sheets.AppleSheetOverlay

enum class AddFlightInitialMode { SEARCH, IMPORT_SYNC, SCAN }

internal enum class AddSheetMode { SEARCH, ROUTE, IMPORT_SYNC, MULTI_FLIGHT, MANUAL }

internal val DISPLAY_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
internal val CHIP_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.ENGLISH)
internal val TIME_24_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

internal fun parseFlexibleDate(input: String): LocalDate? {
    val s = input.trim()
    val patterns = listOf("dd MMM yyyy", "d MMM yyyy", "yyyy-MM-dd", "dd/MM/yyyy", "dd-MM-yyyy")
    for (p in patterns) {
        val parsed = runCatching { LocalDate.parse(s, DateTimeFormatter.ofPattern(p, Locale.ENGLISH)) }.getOrNull()
        if (parsed != null) return parsed
    }
    return null
}

internal fun parseFlexibleTime(input: String): LocalTime? {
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
                            if (!cand.hasScheduleTimes) {
                                flightNumber = cand.flightNumber
                                originQuery = cand.origin.iata
                                destQuery = cand.destination.iata
                                flightDateText = cand.date.format(DISPLAY_DATE_FMT)
                                depTimeText = ""
                                arrTimeText = ""
                                sourceNote = "Route found offline — enter departure time, share your booking email, or connect a free AirLabs key for automatic times."
                                modeName = AddSheetMode.MANUAL.name
                            } else {
                                onSelectSearchCandidate(cand)
                                requestClose()
                            }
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
                            if (!cand.hasScheduleTimes) {
                                flightNumber = cand.flightNumber
                                originQuery = cand.origin.iata
                                destQuery = cand.destination.iata
                                flightDateText = cand.date.format(DISPLAY_DATE_FMT)
                                depTimeText = ""
                                arrTimeText = ""
                                sourceNote = "Route found offline — enter departure time, share your booking email, or connect a free AirLabs key for automatic times."
                                modeName = AddSheetMode.MANUAL.name
                            } else {
                                onSelectSearchCandidate(cand)
                                requestClose()
                            }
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
