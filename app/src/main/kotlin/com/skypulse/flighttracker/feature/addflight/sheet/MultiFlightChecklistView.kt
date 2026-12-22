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
import com.skypulse.flighttracker.core.model.flight.formatTerminalShort
import com.skypulse.flighttracker.ui.design.controls.FlightDateSelector
import com.skypulse.flighttracker.ui.design.controls.skyPulseTextFieldColors

@Composable
internal fun MultiFlightChecklistView(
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
                                        val shortT = com.skypulse.flighttracker.core.model.flight.formatTerminalShort(leg.terminal)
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
internal fun themedFieldColors() = skyPulseTextFieldColors(focusedAccent = SkyPulseTheme.colors.textPrimary)
