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
import com.skypulse.flighttracker.ui.design.controls.FlightDateSelector

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ManualFlightFormView(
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
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.inverseOnSurface,
                    checkedTrackColor = colors.emerald,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.cardElevated,
                    uncheckedBorderColor = colors.cardBorder
                )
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
