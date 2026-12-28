package com.skypulse.flighttracker.feature.flights.sheets

import java.util.Locale

/** Atmospheric condition bucket driving the pure-Compose Canvas layer in [WeatherDetailSheet]. */
enum class WeatherPhenomenon {
    CLEAR_DAY,
    CLEAR_NIGHT,
    CLOUDY,
    RAIN,
    THUNDERSTORM,
    SNOW,
    FOG_HAZE,
    HIGH_WIND
}

/**
 * Pure-Kotlin METAR weather phenomenon classifier and visibility/ceiling decoder.
 * Zero Android dependencies so every condition and accessibility fallback is unit-testable.
 */
object WeatherPhenomenonClassifier {

    /** Returns false when Simpler Animations (`reducedMotion`) or Battery Saver is active. */
    fun shouldAnimate(reducedMotion: Boolean, batterySaver: Boolean): Boolean =
        !reducedMotion && !batterySaver

    /**
     * Classifies decoded METAR + summary + wind + airport local hour into a visual phenomenon.
     * Priority: Thunderstorm > Snow > Rain/Showers/Drizzle > Fog/Mist/Haze > High Wind (dry) > Cloudy > Clear Day/Night.
     */
    fun classify(
        rawMetar: String?,
        conditionSummary: String?,
        windSpeedKnots: Int?,
        windGustKnots: Int?,
        localHour: Int
    ): WeatherPhenomenon {
        val rawUpper = rawMetar.orEmpty().uppercase(Locale.US)
        val tokens = rawUpper.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val summary = conditionSummary.orEmpty().lowercase(Locale.US)

        // Exclude station ICAO / date-time / remark prefix when checking weather phenomena tokens
        val wxTokens = tokens.drop(2)

        val hasThunder = wxTokens.any { it.contains("TS") || it == "VCTS" } ||
            summary.contains("thunder") || summary.contains("storm") || summary.contains("lightning")
        if (hasThunder) return WeatherPhenomenon.THUNDERSTORM

        val hasSnow = wxTokens.any { token ->
            Regex("^([+-]|VC)?(BL|DR|SH|FZ)?(SN|SG|PL|IC|GR|GS)$").matches(token)
        } || summary.contains("snow") || summary.contains("sleet") || summary.contains("blizzard") || summary.contains("hail")
        if (hasSnow) return WeatherPhenomenon.SNOW

        val hasRain = wxTokens.any { token ->
            Regex("^([+-]|VC)?(SH|FZ|MI)?(RA|DZ)$").matches(token)
        } || summary.contains("rain") || summary.contains("drizzle") || summary.contains("shower")
        if (hasRain) return WeatherPhenomenon.RAIN

        val hasFogHaze = wxTokens.any { token ->
            Regex("^(MI|PR|BC|DR|BL|FZ)?(FG|BR|HZ|FU|VA|DU|SA)$").matches(token)
        } || summary.contains("fog") || summary.contains("mist") || summary.contains("haze") || summary.contains("smoke")
        if (hasFogHaze) return WeatherPhenomenon.FOG_HAZE

        val strongWind = (windSpeedKnots ?: 0) >= 22 || (windGustKnots ?: 0) >= 28 ||
            summary.contains("windy") || summary.contains("breezy") || summary.contains("gale")
        if (strongWind) return WeatherPhenomenon.HIGH_WIND

        val hasClouds = wxTokens.any { token ->
            token.startsWith("OVC") || token.startsWith("BKN") || token.startsWith("SCT") || token.startsWith("FEW")
        } || summary.contains("cloud") || summary.contains("overcast") || summary.contains("broken") ||
            summary.contains("scattered") || summary.contains("few")
        if (hasClouds) return WeatherPhenomenon.CLOUDY

        val hour = ((localHour % 24) + 24) % 24
        return if (hour in 6..18) WeatherPhenomenon.CLEAR_DAY else WeatherPhenomenon.CLEAR_NIGHT
    }

    /** Extracts a human-readable visibility value from raw METAR (e.g., `"10+ km"` or `"10 SM"`). */
    fun parseVisibilityLabel(rawMetar: String?, useMetricUnits: Boolean): String {
        val raw = rawMetar?.uppercase(Locale.US)?.trim().orEmpty()
        if (raw.isEmpty()) return "—"
        if (raw.contains("CAVOK")) return if (useMetricUnits) "10+ km" else "6+ mi"
        val smMatch = Regex("\\b(P?\\d+(?:/\\d+)?)SM\\b").find(raw)
        if (smMatch != null) {
            val rawVal = smMatch.groupValues[1]
            val plus = rawVal.startsWith("P")
            val numStr = rawVal.removePrefix("P")
            val miles = if (numStr.contains("/")) {
                val parts = numStr.split("/")
                val a = parts.getOrNull(0)?.toDoubleOrNull() ?: 1.0
                val b = parts.getOrNull(1)?.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 1.0
                a / b
            } else {
                numStr.toDoubleOrNull() ?: 10.0
            }
            return if (useMetricUnits) {
                val km = (miles * 1.60934).toInt().coerceAtLeast(1)
                if (plus) "$km+ km" else "$km km"
            } else {
                if (plus) "${numStr}+ mi" else "$numStr mi"
            }
        }
        val metersMatch = Regex("\\b(\\d{4})\\b").findAll(raw)
            .drop(1) // skip potential station/time token
            .firstOrNull { m ->
                val v = m.groupValues[1].toIntOrNull() ?: -1
                v in 50..9999 && !raw.substring(maxOf(0, m.range.first - 1), minOf(raw.length, m.range.last + 2)).contains("Q")
            }
        if (metersMatch != null) {
            val meters = metersMatch.groupValues[1].toInt()
            if (meters >= 9999) return if (useMetricUnits) "10+ km" else "6+ mi"
            return if (useMetricUnits) {
                if (meters >= 1000) String.format(Locale.US, "%.1f km", meters / 1000.0) else "$meters m"
            } else {
                String.format(Locale.US, "%.1f mi", meters / 1609.34)
            }
        }
        return "—"
    }

    /** Extracts the lowest cloud ceiling (BKN/OVC/VV) or clear sky label from raw METAR. */
    fun parseCeilingLabel(rawMetar: String?): String {
        val raw = rawMetar?.uppercase(Locale.US)?.trim().orEmpty()
        if (raw.isEmpty()) return "—"
        if (raw.contains("CAVOK") || raw.contains("CLR") || raw.contains("SKC") || raw.contains("NSC") || raw.contains("NCD")) {
            return "Unlimited"
        }
        val ceilingMatches = Regex("\\b(BKN|OVC|VV)(\\d{3})\\b").findAll(raw).toList()
        val lowestFeet = ceilingMatches.mapNotNull { it.groupValues[2].toIntOrNull()?.times(100) }.minOrNull()
        if (lowestFeet != null) {
            return String.format(Locale.US, "%,d ft", lowestFeet)
        }
        val scattered = Regex("\\b(SCT|FEW)(\\d{3})\\b").find(raw)
        if (scattered != null) {
            val ft = (scattered.groupValues[2].toIntOrNull() ?: 0) * 100
            return String.format(Locale.US, "Few %,d ft", ft)
        }
        return "—"
    }
}
