package com.skypulse.flighttracker.feature.addflight.search

import com.skypulse.flighttracker.core.model.flight.Airport
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airlines.AirlineRecord
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.feature.addflight.sheet.CHIP_DATE_FMT
import com.skypulse.flighttracker.feature.importexport.calendar.CalendarFlightScanner

/**
 * Result of parsing a free-form natural-language flight query (deterministic, pure Kotlin, <2ms).
 */
sealed interface ParsedFlightQuery {
    val rawQuery: String
    val date: LocalDate?
    val dateWasExplicit: Boolean
    val chipLabel: String

    data class RouteQuery(
        override val rawQuery: String,
        val origin: Airport,
        val destination: Airport,
        override val date: LocalDate?,
        override val dateWasExplicit: Boolean,
        val airlineCode: String? = null,
        val airlineName: String? = null,
        override val chipLabel: String
    ) : ParsedFlightQuery

    data class FlightNumberQuery(
        override val rawQuery: String,
        val flightNumber: String,
        val airlineCode: String,
        val airlineName: String,
        val digits: String,
        override val date: LocalDate?,
        override val dateWasExplicit: Boolean,
        override val chipLabel: String
    ) : ParsedFlightQuery
}

/**
 * Deterministic, pure-Kotlin natural-language flight query parser.
 *
 * Supports:
 * - Route queries with typos and noisy connectors (`"flgiht frm signapore to melborne 20th decmeber"`, `"blr to dubia tomorow"`)
 * - Flight-number queries with airline names or IATA codes (`"emriates 406 1st jan"`, `"sq 509 tomorrow"`, `"ek569"`)
 * - Allocation-free Damerau-Levenshtein fuzzy matching (adjacent swap = distance 1) bucketed by token length
 * - Exact-only matching for 3-letter IATA airport codes and 2-letter airline codes (never mutating `SIN` into `SGN`)
 * - Primary commercial hub ranking for ambiguous city names
 * - Smart next-occurrence year rollover when year is omitted
 *
 * Accepts injectable providers so JVM unit tests work without loading Android assets.
 */
class FlightQueryParser(
    private val airportsProvider: () -> Collection<Airport> = { AirportDirectory.allAirports() },
    private val airlinesProvider: () -> Collection<AirlineRecord> = { AirlineDirectory.allAirlines() }
) {

    private class IndexSnapshot(
        val airportCount: Int,
        val airlineCount: Int,
        val byIata: Map<String, Airport>,
        val byCityExact: Map<String, Airport>,
        val cityKeysByLen: Map<Int, List<String>>,
        val airlineByIata: Map<String, AirlineRecord>,
        val airlineByNameExact: Map<String, AirlineRecord>,
        val airlineKeysByLen: Map<Int, List<String>>,
        val airlineFirstWordKeysByLen: Map<Int, List<String>>,
        val airlineByFirstWord: Map<String, AirlineRecord>
    )

    @Volatile
    private var cachedIndex: IndexSnapshot? = null

    private fun index(): IndexSnapshot {
        val airports = airportsProvider()
        val airlines = airlinesProvider()
        val existing = cachedIndex
        if (existing != null &&
            existing.airportCount == airports.size &&
            existing.airlineCount == airlines.size
        ) {
            return existing
        }
        synchronized(this) {
            val recheck = cachedIndex
            if (recheck != null &&
                recheck.airportCount == airports.size &&
                recheck.airlineCount == airlines.size
            ) {
                return recheck
            }
            val built = buildIndex(airports, airlines)
            cachedIndex = built
            return built
        }
    }

    private fun buildIndex(
        airports: Collection<Airport>,
        airlines: Collection<AirlineRecord>
    ): IndexSnapshot {
        val byIata = HashMap<String, Airport>(airports.size * 2 + 16)
        val cityCandidates = HashMap<String, MutableList<Airport>>(airports.size + 16)

        for (apt in airports) {
            val code = apt.iata.trim().uppercase(Locale.ROOT)
            if (code.length != 3) continue
            byIata[code] = apt
            val cityKey = normalizeAlphaPhrase(apt.city)
            if (cityKey.length >= 3) {
                cityCandidates.getOrPut(cityKey) { mutableListOf() }.add(apt)
            }
        }

        val byCityExact = HashMap<String, Airport>(cityCandidates.size + CITY_ALIASES.size)
        for ((cityKey, list) in cityCandidates) {
            byCityExact[cityKey] = list.minWithOrNull(AIRPORT_RANK_COMPARATOR) ?: list.first()
        }

        // Apply curated city aliases (always winning primary commercial hub for ambiguous cities)
        for ((alias, iata) in CITY_ALIASES) {
            byIata[iata]?.let { byCityExact[alias] = it }
        }

        val cityKeysByLen = HashMap<Int, MutableList<String>>()
        for (k in byCityExact.keys) {
            if (k.length >= 4) {
                cityKeysByLen.getOrPut(k.length) { mutableListOf() }.add(k)
            }
        }

        val airlineByIata = HashMap<String, AirlineRecord>(airlines.size * 2 + 16)
        val airlineByNameExact = HashMap<String, AirlineRecord>(airlines.size * 2 + AIRLINE_ALIASES.size)
        val airlineByFirstWord = HashMap<String, AirlineRecord>(airlines.size + AIRLINE_ALIASES.size)

        for (rec in airlines) {
            val iata = rec.iata.trim().uppercase(Locale.ROOT)
            if (iata.length != 2) continue
            airlineByIata[iata] = rec
            val normName = normalizeAlphaPhrase(rec.name)
            if (normName.isNotEmpty()) {
                airlineByNameExact.putIfAbsent(normName, rec)
                val stripped = stripAirlineSuffix(normName)
                if (stripped.length >= 4) {
                    airlineByNameExact.putIfAbsent(stripped, rec)
                }
                val firstWord = normName.substringBefore(' ')
                if (firstWord.length >= 4 && firstWord !in GENERIC_AIRLINE_FIRST_WORDS) {
                    airlineByFirstWord.putIfAbsent(firstWord, rec)
                }
            }
        }

        for ((alias, iata) in AIRLINE_ALIASES) {
            val rec = airlineByIata[iata] ?: continue
            airlineByNameExact[alias] = rec
            val firstWord = alias.substringBefore(' ')
            if (firstWord.length >= 4 && firstWord !in GENERIC_AIRLINE_FIRST_WORDS) {
                airlineByFirstWord[firstWord] = rec
            }
        }

        val airlineKeysByLen = HashMap<Int, MutableList<String>>()
        for (k in airlineByNameExact.keys) {
            if (k.length >= 4 && ' ' !in k) {
                airlineKeysByLen.getOrPut(k.length) { mutableListOf() }.add(k)
            }
        }

        val airlineFirstWordKeysByLen = HashMap<Int, MutableList<String>>()
        for (k in airlineByFirstWord.keys) {
            if (k.length >= 4) {
                airlineFirstWordKeysByLen.getOrPut(k.length) { mutableListOf() }.add(k)
            }
        }

        return IndexSnapshot(
            airportCount = airports.size,
            airlineCount = airlines.size,
            byIata = byIata,
            byCityExact = byCityExact,
            cityKeysByLen = cityKeysByLen,
            airlineByIata = airlineByIata,
            airlineByNameExact = airlineByNameExact,
            airlineKeysByLen = airlineKeysByLen,
            airlineFirstWordKeysByLen = airlineFirstWordKeysByLen,
            airlineByFirstWord = airlineByFirstWord
        )
    }

    /** Parses a user query into a [ParsedFlightQuery], or null if unrecognized. */
    fun parse(query: String, today: LocalDate = LocalDate.now()): ParsedFlightQuery? {
        val trimmed = query.trim()
        if (trimmed.length < 2) return null

        val idx = index()
        val rawTokens = tokenize(trimmed)
        if (rawTokens.isEmpty()) return null

        val consumed = BooleanArray(rawTokens.size)
        val parsedDate = extractDate(rawTokens, consumed, today)

        // 1. Check for explicit flight number (IATA code + digits, e.g. "EK 406", "ek406", "6E 1457",
        //    or airline name + digits, e.g. "emriates 406", "singapore airlines 509")
        val flightMatch = extractFlightNumber(rawTokens, consumed, idx)

        // 2. Check for route (origin -> destination)
        val routeMatch = extractRoute(rawTokens, consumed, idx)

        return when {
            routeMatch != null -> {
                val (origin, dest) = routeMatch
                ParsedFlightQuery.RouteQuery(
                    rawQuery = trimmed,
                    origin = origin,
                    destination = dest,
                    date = parsedDate,
                    dateWasExplicit = parsedDate != null,
                    airlineCode = flightMatch?.airlineCode,
                    airlineName = flightMatch?.airlineName,
                    chipLabel = formatRouteChip(origin.iata, dest.iata, parsedDate)
                )
            }
            flightMatch != null -> {
                ParsedFlightQuery.FlightNumberQuery(
                    rawQuery = trimmed,
                    flightNumber = flightMatch.flightNumber,
                    airlineCode = flightMatch.airlineCode,
                    airlineName = flightMatch.airlineName,
                    digits = flightMatch.digits,
                    date = parsedDate,
                    dateWasExplicit = parsedDate != null,
                    chipLabel = formatFlightChip(flightMatch.flightNumber, parsedDate)
                )
            }
            else -> null
        }
    }

    /** Resolves an exact 3-letter IATA code, exact 3-letter metro alias (e.g. NYC), OR exact/fuzzy city name. */
    fun resolveAirport(token: String): Airport? {
        val cleaned = token.trim()
        if (cleaned.isEmpty()) return null
        val idx = index()
        if (cleaned.length == 3 && cleaned.all { it.isLetter() }) {
            // Exact match ONLY for 3-letter tokens (never fuzzy-match SIN -> SGN)
            return idx.byIata[cleaned.uppercase(Locale.ROOT)]
                ?: idx.byCityExact[cleaned.lowercase(Locale.ROOT)]
        }
        return resolveAirportByCityInternal(cleaned, idx)
    }

    /** Resolves a city name or alias (e.g. "bangalore", "melborne", "new york") to its primary hub. */
    fun resolveAirportByCity(cityText: String): Airport? =
        resolveAirportByCityInternal(cityText, index())

    private fun resolveAirportByCityInternal(cityText: String, idx: IndexSnapshot): Airport? {
        val norm = normalizeAlphaPhrase(cityText)
        if (norm.length < 3) return null
        idx.byCityExact[norm]?.let { return it }
        if (norm.length <= 3) return null

        val matchKey = findBestFuzzyKey(norm, idx.cityKeysByLen) ?: return null
        return idx.byCityExact[matchKey]
    }

    /** Resolves an airline by exact 2-letter IATA code or exact/fuzzy airline name. */
    fun resolveAirline(phrase: String): AirlineRecord? {
        val cleaned = phrase.trim()
        if (cleaned.isEmpty()) return null
        val idx = index()
        if (cleaned.length == 2 && cleaned.all { it.isLetterOrDigit() }) {
            // Exact match ONLY for 2-letter airline codes
            return idx.airlineByIata[cleaned.uppercase(Locale.ROOT)]
        }
        return resolveAirlineNameInternal(cleaned, idx)
    }

    private fun resolveAirlineNameInternal(phrase: String, idx: IndexSnapshot): AirlineRecord? {
        val norm = normalizeAlphaPhrase(phrase)
        if (norm.length < 4) return null
        idx.airlineByNameExact[norm]?.let { return it }
        if (' ' !in norm) {
            idx.airlineByFirstWord[norm]?.let { return it }
            val fuzzyFull = findBestFuzzyKey(norm, idx.airlineKeysByLen)
            if (fuzzyFull != null) return idx.airlineByNameExact[fuzzyFull]
            val fuzzyFirst = findBestFuzzyKey(norm, idx.airlineFirstWordKeysByLen)
            if (fuzzyFirst != null) return idx.airlineByFirstWord[fuzzyFirst]
        } else {
            // Multi-word airline name fuzzy fallback on concatenated first words or direct match
            val words = norm.split(' ')
            if (words.size in 2..3) {
                for ((candidate, rec) in idx.airlineByNameExact) {
                    if (' ' !in candidate) continue
                    val dist = damerauLevenshteinWithin(norm, candidate, 2)
                    if (isAcceptableFuzzyDistance(norm.length, candidate.length, dist)) {
                        return rec
                    }
                }
            }
        }
        return null
    }

    /** Extracts a date from natural-language text using smart next-occurrence year rollover. */
    fun resolveFlightDate(text: String, today: LocalDate = LocalDate.now()): LocalDate? {
        val tokens = tokenize(text)
        if (tokens.isEmpty()) return null
        return extractDate(tokens, BooleanArray(tokens.size), today)
    }

    // ---------------------------------------------------------------- internals

    private data class FlightMatch(
        val flightNumber: String,
        val airlineCode: String,
        val airlineName: String,
        val digits: String
    )

    private fun tokenize(input: String): List<String> {
        // Normalize arrows and separators while keeping ISO/slash dates intact
        val prepped = input
            .replace("->", " -> ")
            .replace("→", " -> ")
            .replace("—", " - ")
            .replace("–", " - ")
            .replace(',', ' ')
        val out = mutableListOf<String>()
        val raw = prepped.split(Regex("\\s+")).filter { it.isNotBlank() }
        for (part in raw) {
            // Split compact hyphen routes like "BLR-DXB" or "SIN-MEL" without splitting "2026-12-20"
            val hyphenRoute = COMPACT_ROUTE_REGEX.matchEntire(part)
            if (hyphenRoute != null) {
                out.add(hyphenRoute.groupValues[1])
                out.add("->")
                out.add(hyphenRoute.groupValues[2])
            } else {
                out.add(part.trim('(', ')', '[', ']', '.', ';', '!', '?'))
            }
        }
        return out.filter { it.isNotEmpty() }
    }

    private fun extractDate(
        tokens: List<String>,
        consumed: BooleanArray,
        today: LocalDate
    ): LocalDate? {
        // Pass 1: Explicit ISO yyyy-MM-dd or dd/MM/yyyy
        for (i in tokens.indices) {
            val t = tokens[i]
            ISO_DATE_REGEX.matchEntire(t)?.let { m ->
                val d = safeDate(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
                if (d != null) {
                    consumed[i] = true
                    return d
                }
            }
            SLASH_DATE_REGEX.matchEntire(t)?.let { m ->
                val d = safeDate(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt())
                if (d != null) {
                    consumed[i] = true
                    return d
                }
            }
            COMPACT_DMY_REGEX.matchEntire(t)?.let { m ->
                val day = m.groupValues[1].toIntOrNull() ?: return@let
                val month = matchMonth(m.groupValues[2]) ?: return@let
                val year = m.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull()
                val d = if (year != null) safeDate(year, month.value, day) else nextOccurrence(month, day, today)
                if (d != null) {
                    consumed[i] = true
                    return d
                }
            }
        }

        // Pass 2: Day + Month (+ optional Year), e.g. "20th decmeber", "1st jan 2027"
        for (i in 0 until tokens.size - 1) {
            val day = parseOrdinalDay(tokens[i]) ?: continue
            val month = matchMonth(tokens[i + 1]) ?: continue
            val explicitYear = tokens.getOrNull(i + 2)?.takeIf { YEAR_REGEX.matches(it) }?.toIntOrNull()
            val d = if (explicitYear != null) {
                safeDate(explicitYear, month.value, day)
            } else {
                nextOccurrence(month, day, today)
            }
            if (d != null) {
                consumed[i] = true
                consumed[i + 1] = true
                if (explicitYear != null) consumed[i + 2] = true
                return d
            }
        }

        // Pass 3: Month + Day (+ optional Year), e.g. "decmeber 20th", "jan 1 2027"
        for (i in 0 until tokens.size - 1) {
            val month = matchMonth(tokens[i]) ?: continue
            val day = parseOrdinalDay(tokens[i + 1]) ?: continue
            val explicitYear = tokens.getOrNull(i + 2)?.takeIf { YEAR_REGEX.matches(it) }?.toIntOrNull()
            val d = if (explicitYear != null) {
                safeDate(explicitYear, month.value, day)
            } else {
                nextOccurrence(month, day, today)
            }
            if (d != null) {
                consumed[i] = true
                consumed[i + 1] = true
                if (explicitYear != null) consumed[i + 2] = true
                return d
            }
        }

        // Pass 4: Relative keywords ("day after tomorrow", "tomorrow", "today", "yesterday")
        for (i in tokens.indices) {
            if (consumed[i]) continue
            val lower = tokens[i].lowercase(Locale.ROOT)
            if (lower == "day" &&
                i + 2 < tokens.size &&
                tokens[i + 1].equals("after", ignoreCase = true) &&
                isTomorrowToken(tokens[i + 2].lowercase(Locale.ROOT))
            ) {
                consumed[i] = true
                consumed[i + 1] = true
                consumed[i + 2] = true
                return today.plusDays(2)
            }
            when {
                isTodayToken(lower) -> {
                    consumed[i] = true
                    return today
                }
                isTomorrowToken(lower) -> {
                    consumed[i] = true
                    return today.plusDays(1)
                }
                isYesterdayToken(lower) -> {
                    consumed[i] = true
                    return today.minusDays(1)
                }
            }
        }

        return null
    }

    private fun extractFlightNumber(
        tokens: List<String>,
        consumed: BooleanArray,
        idx: IndexSnapshot
    ): FlightMatch? {
        // Priority 1: Joined flight number token (e.g. "EK406", "6E1457", "BA0117")
        for (i in tokens.indices) {
            if (consumed[i]) continue
            val upper = tokens[i].uppercase(Locale.ROOT)
            if (upper in AIRCRAFT_FALSE_POSITIVES) continue
            val m = JOINED_FLIGHT_REGEX.matchEntire(upper) ?: continue
            val prefix = m.groupValues[1]
            val digits = m.groupValues[2].trimStart('0').ifEmpty { "0" }
            if (digits == "0" || prefix in FLIGHT_PREFIX_STOPWORDS) continue
            val rec = idx.airlineByIata[prefix]
            if (rec != null) {
                consumed[i] = true
                return FlightMatch("${rec.iata} $digits", rec.iata, rec.name, digits)
            }
        }

        // Priority 2: Split IATA code + digits (e.g. "EK 406", "SQ 509", "6E 1457")
        for (i in 0 until tokens.size - 1) {
            if (consumed[i] || consumed[i + 1]) continue
            val prefix = tokens[i].uppercase(Locale.ROOT)
            val next = tokens[i + 1]
            if (prefix.length != 2 || prefix in FLIGHT_PREFIX_STOPWORDS) continue
            if (!DIGITS_FLIGHT_REGEX.matches(next)) continue
            val digits = next.trimStart('0').ifEmpty { "0" }
            if (digits == "0" || "$prefix$digits" in AIRCRAFT_FALSE_POSITIVES) continue
            val rec = idx.airlineByIata[prefix] ?: continue
            consumed[i] = true
            consumed[i + 1] = true
            return FlightMatch("${rec.iata} $digits", rec.iata, rec.name, digits)
        }

        // Priority 3: Airline name (1 to 3 words, exact or fuzzy) + digits (e.g. "emriates 406", "singapore airlines 509")
        for (i in tokens.indices) {
            if (consumed[i]) continue
            if (!DIGITS_FLIGHT_REGEX.matches(tokens[i])) continue
            val digits = tokens[i].trimStart('0').ifEmpty { "0" }
            if (digits == "0") continue
            // Try longest preceding phrase (3 -> 2 -> 1 words)
            for (span in 3 downTo 1) {
                val start = i - span
                if (start < 0) continue
                if ((start until i).any { consumed[it] || isConnectorToken(tokens[it]) }) continue
                val phrase = tokens.subList(start, i).joinToString(" ")
                val rec = resolveAirlineNameInternal(phrase, idx) ?: continue
                for (k in start..i) consumed[k] = true
                return FlightMatch("${rec.iata} $digits", rec.iata, rec.name, digits)
            }
        }

        return null
    }

    private fun extractRoute(
        tokens: List<String>,
        consumed: BooleanArray,
        idx: IndexSnapshot
    ): Pair<Airport, Airport>? {
        val locations = mutableListOf<Pair<Airport, IntRange>>()
        var i = 0
        while (i < tokens.size) {
            if (consumed[i] || isConnectorToken(tokens[i], tokens, i)) {
                i++
                continue
            }
            var matched: Airport? = null
            var matchLen = 0
            // Prefer longest multi-word city match first ("new york", "san francisco", "kuala lumpur", etc.)
            for (span in 3 downTo 2) {
                if (i + span > tokens.size) continue
                if ((i until i + span).any { consumed[it] || isConnectorToken(tokens[it], tokens, it) }) continue
                val phrase = tokens.subList(i, i + span).joinToString(" ")
                val apt = idx.byCityExact[normalizeAlphaPhrase(phrase)]
                if (apt != null) {
                    matched = apt
                    matchLen = span
                    break
                }
            }
            if (matched == null) {
                val token = tokens[i]
                if (!YEAR_REGEX.matches(token) && token.any { it.isLetter() }) {
                    matched = if (token.length == 3 && token.all { it.isLetter() }) {
                        // Exact-only for 3-letter tokens (IATA code or exact metro alias like "NYC")
                        idx.byIata[token.uppercase(Locale.ROOT)]
                            ?: idx.byCityExact[token.lowercase(Locale.ROOT)]
                    } else {
                        resolveAirportByCityInternal(token, idx)
                    }
                    if (matched != null) matchLen = 1
                }
            }
            if (matched != null) {
                locations.add(matched to (i until i + matchLen))
                i += matchLen
            } else {
                i++
            }
        }

        if (locations.size < 2) return null
        val origin = locations[0].first
        val dest = locations.firstOrNull { it.first.iata != origin.iata }?.first ?: return null
        return origin to dest
    }

    private fun isConnectorToken(
        token: String,
        allTokens: List<String> = emptyList(),
        index: Int = -1
    ): Boolean {
        val lower = token.lowercase(Locale.ROOT)
        if (lower in EXACT_CONNECTORS) return true
        // Treat numeric "2" as "to" only when situated between non-consumed tokens
        if (lower == "2" && index > 0 && index < allTokens.lastIndex) {
            return allTokens[index - 1].any { it.isLetter() } &&
                allTokens[index + 1].any { it.isLetter() }
        }
        if (lower.length in 4..8) {
            for (c in FUZZY_CONNECTORS) {
                val dist = damerauLevenshteinWithin(lower, c, 2)
                if (isAcceptableFuzzyDistance(lower.length, c.length, dist)) return true
            }
        }
        return false
    }

    private fun findBestFuzzyKey(norm: String, buckets: Map<Int, List<String>>): String? {
        val len = norm.length
        val maxLenDelta = if (len <= 5) 1 else 2
        var bestKey: String? = null
        var bestDist = Int.MAX_VALUE
        var bestSim = -1.0

        for (candidateLen in max(4, len - maxLenDelta)..(len + maxLenDelta)) {
            val candidates = buckets[candidateLen] ?: continue
            val maxAllowed = maxDistanceForLength(max(len, candidateLen))
            if (maxAllowed == 0) continue
            for (cand in candidates) {
                val dist = damerauLevenshteinWithin(norm, cand, maxAllowed)
                if (dist > maxAllowed) continue
                if (!isAcceptableFuzzyDistance(len, cand.length, dist)) continue
                val sim = 1.0 - dist.toDouble() / max(len, cand.length).toDouble()
                if (dist < bestDist || (dist == bestDist && sim > bestSim)) {
                    bestDist = dist
                    bestSim = sim
                    bestKey = cand
                    if (dist == 0) return cand
                }
            }
        }
        return bestKey
    }

    private fun matchMonth(raw: String): Month? {
        val lower = raw.lowercase(Locale.ROOT).filter { it.isLetter() }
        if (lower.length < 3) return null
        MONTH_EXACT[lower]?.let { return it }
        if (lower.length <= 3) return null
        var bestMonth: Month? = null
        var bestDist = Int.MAX_VALUE
        for ((name, month) in MONTH_FUZZY_TARGETS) {
            val maxAllowed = maxDistanceForLength(max(lower.length, name.length))
            val dist = damerauLevenshteinWithin(lower, name, maxAllowed)
            if (dist <= maxAllowed && isAcceptableFuzzyDistance(lower.length, name.length, dist) && dist < bestDist) {
                bestDist = dist
                bestMonth = month
            }
        }
        return bestMonth
    }

    private fun parseOrdinalDay(raw: String): Int? {
        val m = DAY_ORDINAL_REGEX.matchEntire(raw.lowercase(Locale.ROOT)) ?: return null
        val d = m.groupValues[1].toIntOrNull() ?: return null
        return d.takeIf { it in 1..31 }
    }

    private fun isTodayToken(lower: String): Boolean {
        if (lower == "today" || lower == "tday") return true
        return lower.length in 4..6 && damerauLevenshteinWithin(lower, "today", 1) <= 1
    }

    private fun isTomorrowToken(lower: String): Boolean {
        if (lower == "tomorrow" || lower == "tmrw" || lower == "tmr" || lower == "tom") return true
        if (lower.length !in 5..9) return false
        val dist = damerauLevenshteinWithin(lower, "tomorrow", 2)
        return isAcceptableFuzzyDistance(lower.length, "tomorrow".length, dist)
    }

    private fun isYesterdayToken(lower: String): Boolean {
        if (lower == "yesterday" || lower == "yest") return true
        if (lower.length !in 6..10) return false
        val dist = damerauLevenshteinWithin(lower, "yesterday", 2)
        return isAcceptableFuzzyDistance(lower.length, "yesterday".length, dist)
    }

    private fun nextOccurrence(month: Month, day: Int, today: LocalDate): LocalDate? {
        for (offset in 0..4) {
            val candidate = safeDate(today.year + offset, month.value, day) ?: continue
            if (!candidate.isBefore(today)) return candidate
        }
        return null
    }

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? =
        runCatching { LocalDate.of(year, month, day) }.getOrNull()

    private fun normalizeAlphaPhrase(raw: String): String =
        raw.trim()
            .lowercase(Locale.ROOT)
            .replace(NON_ALPHA_SPACE_REGEX, " ")
            .trim()

    private fun stripAirlineSuffix(normName: String): String =
        normName.replace(AIRLINE_SUFFIX_REGEX, "").trim()

    companion object {
        private val CHIP_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        private val NON_ALPHA_SPACE_REGEX = Regex("[^a-z\\s]+")
        private val AIRLINE_SUFFIX_REGEX = Regex("\\s+(airlines?|airways?|air\\s+lines?|intl|international)$")
        private val COMPACT_ROUTE_REGEX = Regex("^([A-Za-z]{3})-([A-Za-z]{3})$")
        private val ISO_DATE_REGEX = Regex("^(20\\d{2})-(\\d{1,2})-(\\d{1,2})$")
        private val SLASH_DATE_REGEX = Regex("^(\\d{1,2})/(\\d{1,2})/(20\\d{2})$")
        private val COMPACT_DMY_REGEX = Regex("^(\\d{1,2})(?:st|nd|rd|th)?([A-Za-z]{3,9})(20\\d{2})?$", RegexOption.IGNORE_CASE)
        private val DAY_ORDINAL_REGEX = Regex("^(\\d{1,2})(?:st|nd|rd|th)?$")
        private val YEAR_REGEX = Regex("^20\\d{2}$")
        private val JOINED_FLIGHT_REGEX = Regex("^([A-Z0-9]{2})0*(\\d{1,4})[A-Z]?$")
        private val DIGITS_FLIGHT_REGEX = Regex("^\\d{1,4}$")

        private val EXACT_CONNECTORS = setOf(
            "to", "from", "frm", "fr", "via", "on", "in", "at", "for", "of", "the",
            "flight", "flights", "flt", "lookup", "search", "find", "check", "status",
            "depart", "departing", "departure", "arrive", "arriving", "arrival",
            "->", "-"
        )
        private val FUZZY_CONNECTORS = listOf("flight", "flights", "from", "search", "lookup", "depart", "arrive")

        private val FLIGHT_PREFIX_STOPWORDS = setOf(
            "TO", "ON", "AT", "IN", "BY", "OF", "OR", "IS", "IT", "NO", "ID", "HR",
            "AM", "PM", "RM", "EX", "UP", "GO", "DO", "SO", "IF", "OK"
        )

        private val AIRCRAFT_FALSE_POSITIVES = setOf(
            "A319", "A320", "A321", "A330", "A340", "A350", "A380",
            "B737", "B738", "B739", "B747", "B757", "B767", "B777", "B787", "B788", "B789"
        )

        private val GENERIC_AIRLINE_FIRST_WORDS = setOf(
            "air", "royal", "china", "japan", "korean", "virgin", "british", "american",
            "united", "delta", "south", "north", "west", "east", "pacific", "atlantic",
            "express", "global", "national", "international", "trans", "aero", "fly", "jet"
        )

        private val MONTH_EXACT = mapOf(
            "jan" to Month.JANUARY, "january" to Month.JANUARY,
            "feb" to Month.FEBRUARY, "february" to Month.FEBRUARY,
            "mar" to Month.MARCH, "march" to Month.MARCH,
            "apr" to Month.APRIL, "april" to Month.APRIL,
            "may" to Month.MAY,
            "jun" to Month.JUNE, "june" to Month.JUNE,
            "jul" to Month.JULY, "july" to Month.JULY,
            "aug" to Month.AUGUST, "august" to Month.AUGUST,
            "sep" to Month.SEPTEMBER, "sept" to Month.SEPTEMBER, "september" to Month.SEPTEMBER,
            "oct" to Month.OCTOBER, "october" to Month.OCTOBER,
            "nov" to Month.NOVEMBER, "november" to Month.NOVEMBER,
            "dec" to Month.DECEMBER, "december" to Month.DECEMBER
        )

        private val MONTH_FUZZY_TARGETS = listOf(
            "january" to Month.JANUARY, "february" to Month.FEBRUARY, "march" to Month.MARCH,
            "april" to Month.APRIL, "june" to Month.JUNE, "july" to Month.JULY,
            "august" to Month.AUGUST, "september" to Month.SEPTEMBER, "october" to Month.OCTOBER,
            "november" to Month.NOVEMBER, "december" to Month.DECEMBER
        )

        /** Primary commercial hub priority order (lower index = higher priority). */
        private val PRIMARY_HUB_ORDER: Map<String, Int> = listOf(
            "SIN", "MEL", "DXB", "BLR", "LHR", "JFK", "SYD", "DEL", "BOM", "MAA",
            "HYD", "CCU", "COK", "DOH", "AUH", "HKG", "HND", "NRT", "ICN", "PVG",
            "PEK", "BKK", "KUL", "CGK", "MNL", "SGN", "HAN", "TPE", "FRA", "CDG",
            "AMS", "MUC", "ZRH", "IST", "MAD", "BCN", "FCO", "LGW", "DUB", "CPH",
            "ARN", "OSL", "HEL", "VIE", "BRU", "LIS", "ATH", "LAX", "SFO", "ORD",
            "ATL", "DFW", "DEN", "SEA", "MIA", "BOS", "EWR", "IAD", "IAH", "LAS",
            "YYZ", "YVR", "YUL", "MEX", "GRU", "EZE", "SCL", "BOG", "BNE", "PER",
            "AKL", "JNB", "CAI", "ADD", "NBO", "CMB", "MCT", "RUH", "JED", "KIX",
            "DPS", "GOI", "PNQ", "AMD", "TRV", "MXP", "BER", "HKT", "MLE", "KWI",
            "BAH", "DAC", "KTM", "LHE", "ISB", "KHI", "MAN", "EDI", "STN", "ORY"
        ).withIndex().associate { (index, code) -> code to index }

        private val AIRPORT_RANK_COMPARATOR = Comparator<Airport> { a, b ->
            val rankA = hubPriority(a.iata)
            val rankB = hubPriority(b.iata)
            if (rankA != rankB) return@Comparator rankA.compareTo(rankB)
            val intlA = if (a.name.contains("International", ignoreCase = true) || a.name.contains("Intl", ignoreCase = true)) 0 else 1
            val intlB = if (b.name.contains("International", ignoreCase = true) || b.name.contains("Intl", ignoreCase = true)) 0 else 1
            if (intlA != intlB) return@Comparator intlA.compareTo(intlB)
            a.iata.compareTo(b.iata)
        }

        private val CITY_ALIASES: Map<String, String> = mapOf(
            "bangalore" to "BLR", "bengaluru" to "BLR", "blr" to "BLR",
            "mumbai" to "BOM", "bombay" to "BOM",
            "delhi" to "DEL", "new delhi" to "DEL",
            "chennai" to "MAA", "madras" to "MAA",
            "kolkata" to "CCU", "calcutta" to "CCU",
            "hyderabad" to "HYD", "kochi" to "COK", "cochin" to "COK",
            "goa" to "GOI", "pune" to "PNQ", "ahmedabad" to "AMD",
            "trivandrum" to "TRV", "thiruvananthapuram" to "TRV",
            "dubai" to "DXB", "abu dhabi" to "AUH", "doha" to "DOH",
            "muscat" to "MCT", "riyadh" to "RUH", "jeddah" to "JED",
            "kuwait" to "KWI", "bahrain" to "BAH",
            "singapore" to "SIN", "changi" to "SIN",
            "melbourne" to "MEL", "tullamarine" to "MEL",
            "sydney" to "SYD", "brisbane" to "BNE", "perth" to "PER", "auckland" to "AKL",
            "london" to "LHR", "heathrow" to "LHR", "gatwick" to "LGW",
            "paris" to "CDG", "frankfurt" to "FRA", "amsterdam" to "AMS",
            "munich" to "MUC", "zurich" to "ZRH", "istanbul" to "IST",
            "madrid" to "MAD", "barcelona" to "BCN", "rome" to "FCO",
            "milan" to "MXP", "vienna" to "VIE", "brussels" to "BRU",
            "dublin" to "DUB", "lisbon" to "LIS", "athens" to "ATH",
            "berlin" to "BER", "copenhagen" to "CPH", "stockholm" to "ARN",
            "oslo" to "OSL", "helsinki" to "HEL", "manchester" to "MAN",
            "nyc" to "JFK", "new york" to "JFK", "new york city" to "JFK",
            "newark" to "EWR", "los angeles" to "LAX", "la" to "LAX",
            "san francisco" to "SFO", "sf" to "SFO", "chicago" to "ORD",
            "atlanta" to "ATL", "dallas" to "DFW", "denver" to "DEN",
            "seattle" to "SEA", "miami" to "MIA", "boston" to "BOS",
            "houston" to "IAH", "washington" to "IAD", "las vegas" to "LAS",
            "toronto" to "YYZ", "vancouver" to "YVR", "montreal" to "YUL",
            "tokyo" to "HND", "haneda" to "HND", "narita" to "NRT",
            "osaka" to "KIX", "seoul" to "ICN", "incheon" to "ICN",
            "hong kong" to "HKG", "taipei" to "TPE",
            "beijing" to "PEK", "shanghai" to "PVG",
            "bangkok" to "BKK", "kuala lumpur" to "KUL", "kl" to "KUL",
            "jakarta" to "CGK", "bali" to "DPS", "denpasar" to "DPS",
            "manila" to "MNL", "hanoi" to "HAN", "saigon" to "SGN",
            "ho chi minh" to "SGN", "ho chi minh city" to "SGN",
            "phuket" to "HKT", "colombo" to "CMB", "male" to "MLE", "maldives" to "MLE",
            "cairo" to "CAI", "johannesburg" to "JNB", "nairobi" to "NBO",
            "addis ababa" to "ADD", "sao paulo" to "GRU", "buenos aires" to "EZE",
            "santiago" to "SCL", "bogota" to "BOG", "mexico city" to "MEX",
            "dhaka" to "DAC", "kathmandu" to "KTM", "lahore" to "LHE",
            "karachi" to "KHI", "islamabad" to "ISB"
        )

        private val AIRLINE_ALIASES: Map<String, String> = mapOf(
            "emirates" to "EK", "fly emirates" to "EK",
            "indigo" to "6E", "indi go" to "6E",
            "singapore" to "SQ", "singapore airlines" to "SQ", "sia" to "SQ",
            "air india" to "AI", "air india express" to "IX",
            "akasa" to "QP", "akasa air" to "QP",
            "spicejet" to "SG", "vistara" to "UK",
            "qatar" to "QR", "qatar airways" to "QR",
            "etihad" to "EY", "etihad airways" to "EY",
            "british airways" to "BA", "lufthansa" to "LH",
            "air france" to "AF", "klm" to "KL", "swiss" to "LX",
            "turkish" to "TK", "turkish airlines" to "TK",
            "virgin atlantic" to "VS", "virgin australia" to "VA",
            "united" to "UA", "united airlines" to "UA",
            "delta" to "DL", "american" to "AA", "american airlines" to "AA",
            "air canada" to "AC", "qantas" to "QF", "air new zealand" to "NZ",
            "ana" to "NH", "jal" to "JL", "japan airlines" to "JL",
            "korean air" to "KE", "asiana" to "OZ",
            "cathay" to "CX", "cathay pacific" to "CX",
            "scoot" to "TR", "airasia" to "AK", "air asia" to "AK",
            "malaysia airlines" to "MH", "thai" to "TG", "thai airways" to "TG",
            "vietnam airlines" to "VN", "eva air" to "BR", "china airlines" to "CI",
            "jetstar" to "JQ", "ryanair" to "FR", "easyjet" to "U2",
            "flydubai" to "FZ", "oman air" to "WY", "saudia" to "SV",
            "air arabia" to "G9", "srilankan" to "UL", "finnair" to "AY",
            "southwest" to "WN", "jetblue" to "B6", "alaska" to "AS",
            "iberia" to "IB", "austrian" to "OS", "sas" to "SK",
            "ethiopian" to "ET", "egyptair" to "MS", "garuda" to "GA"
        )

        private class DlBuffers {
            var prevPrev = IntArray(64)
            var prev = IntArray(64)
            var curr = IntArray(64)

            fun ensureCapacity(size: Int) {
                if (prev.size < size) {
                    val newCap = max(size, prev.size * 2)
                    prevPrev = IntArray(newCap)
                    prev = IntArray(newCap)
                    curr = IntArray(newCap)
                }
            }
        }

        private val dlBuffers: ThreadLocal<DlBuffers> = ThreadLocal.withInitial { DlBuffers() }

        val default: FlightQueryParser = FlightQueryParser()

        /** Parses a query using the bundled [AirportDirectory] and [AirlineDirectory]. */
        fun parse(query: String, today: LocalDate = LocalDate.now()): ParsedFlightQuery? =
            default.parse(query, today)

        /** Formats a clean action chip label for a parsed route query. */
        fun formatRouteChip(originIata: String, destIata: String, date: LocalDate?): String {
            val base = "Search Route: ${originIata.uppercase(Locale.ROOT)} → ${destIata.uppercase(Locale.ROOT)}"
            return if (date != null) "$base · ${CHIP_DATE_FMT.format(date)}" else base
        }

        /** Formats a clean action chip label for a parsed flight-number query. */
        fun formatFlightChip(flightNumber: String, date: LocalDate?): String {
            val base = "Lookup Flight: ${flightNumber.trim().uppercase(Locale.ROOT)}"
            return if (date != null) "$base · ${CHIP_DATE_FMT.format(date)}" else base
        }

        /** Commercial hub rank (lower = higher priority; unknown = [Int.MAX_VALUE]). */
        fun hubPriority(iata: String): Int =
            PRIMARY_HUB_ORDER[iata.trim().uppercase(Locale.ROOT)] ?: Int.MAX_VALUE

        /** Direct static airport/city resolver for callers like [CalendarFlightScanner]. */
        fun resolveAirportStatic(token: String, airports: Collection<Airport>): Airport? {
            val cleaned = token.trim()
            if (cleaned.isEmpty()) return null
            val parser = if (airports === AirportDirectory.allAirports()) {
                default
            } else {
                FlightQueryParser(airportsProvider = { airports })
            }
            return parser.resolveAirport(cleaned)
        }

        private fun maxDistanceForLength(len: Int): Int = when {
            len <= 3 -> 0
            len in 4..5 -> 1
            else -> 2
        }

        private fun isAcceptableFuzzyDistance(lenA: Int, lenB: Int, dist: Int): Boolean {
            if (dist == 0) return true
            val maxLen = max(lenA, lenB)
            return when {
                maxLen <= 3 -> false
                maxLen in 4..5 -> dist <= 1
                dist == 1 -> true
                dist == 2 -> maxLen >= 8 && (1.0 - dist.toDouble() / maxLen.toDouble()) >= 0.75
                else -> false
            }
        }

        /**
         * Allocation-free Optimal String Alignment (Damerau-Levenshtein) distance with early exit.
         * Adjacent character transposition counts as edit distance 1.
         * Returns `maxDist + 1` immediately when the distance is proven to exceed [maxDist].
         */
        fun damerauLevenshteinWithin(a: CharSequence, b: CharSequence, maxDist: Int): Int {
            val m = a.length
            val n = b.length
            if (abs(m - n) > maxDist) return maxDist + 1
            if (m == 0) return if (n <= maxDist) n else maxDist + 1
            if (n == 0) return if (m <= maxDist) m else maxDist + 1

            val bufs = dlBuffers.get() ?: DlBuffers()
            bufs.ensureCapacity(n + 1)
            var prevPrev = bufs.prevPrev
            var prev = bufs.prev
            var curr = bufs.curr

            for (j in 0..n) prev[j] = j

            for (i in 1..m) {
                curr[0] = i
                var rowMin = curr[0]
                val aCh = a[i - 1].lowercaseChar()
                val aPrevCh = if (i > 1) a[i - 2].lowercaseChar() else '\u0000'

                for (j in 1..n) {
                    val bCh = b[j - 1].lowercaseChar()
                    val cost = if (aCh == bCh) 0 else 1
                    var best = min(
                        min(curr[j - 1] + 1, prev[j] + 1),
                        prev[j - 1] + cost
                    )
                    if (i > 1 && j > 1 && aCh == b[j - 2].lowercaseChar() && aPrevCh == bCh) {
                        val transposition = prevPrev[j - 2] + 1
                        if (transposition < best) best = transposition
                    }
                    curr[j] = best
                    if (best < rowMin) rowMin = best
                }

                if (rowMin > maxDist) return maxDist + 1

                val temp = prevPrev
                prevPrev = prev
                prev = curr
                curr = temp
            }

            val result = prev[n]
            return if (result <= maxDist) result else maxDist + 1
        }
    }
}
