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

@Composable
internal fun ImportAndSyncView(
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
            csvSelectedRows = parsed.filter { it.defaultSelected }.map { it.rowIndex }.toSet()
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
                            Text("Flighty, byAir, myFlightradar24 & standard trip logs", fontSize = 12.sp, color = colors.textSecondary)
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
