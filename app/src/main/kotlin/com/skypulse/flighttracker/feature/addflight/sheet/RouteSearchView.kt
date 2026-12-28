package com.skypulse.flighttracker.feature.addflight.sheet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.telemetry.providers.FlightSearchCandidate
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import java.time.LocalDate
import com.skypulse.flighttracker.ui.design.controls.FlightDateSelector

internal enum class RouteFieldTarget { ORIGIN, DEST }

@Composable
internal fun FlightyRouteSearchView(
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
