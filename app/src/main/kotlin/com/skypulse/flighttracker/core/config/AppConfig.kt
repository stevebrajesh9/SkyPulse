package com.skypulse.flighttracker.core.config

import com.skypulse.flighttracker.BuildConfig
import com.skypulse.flighttracker.ui.animation.specs.rubberBandOffset

/**
 * Centralized runtime constants for SkyPulse: external URLs, user-agent,
 * HTTP timeouts, cache TTLs, gesture thresholds, deep-link identifiers,
 * release signing fingerprint, and license metadata.
 */
object AppConfig {

    // ---- Identity & Links ----
    const val APP_GITHUB_PROFILE_URL = "https://github.com/stevebrajesh9"
    const val APP_REPO_URL = "https://github.com/stevebrajesh9/SkyPulse"
    const val PRIVACY_POLICY_URL = "$APP_REPO_URL/blob/main/PRIVACY_POLICY.md"
    const val PLAY_CLOSED_TEST_GROUP_URL = "https://groups.google.com/g/skypulse-closed-test"
    const val PLAY_CLOSED_TEST_OPT_IN_URL = "https://play.google.com/apps/testing/com.skypulse.flighttracker"
    const val PLAY_STORE_LISTING_URL = "https://play.google.com/store/apps/details?id=com.skypulse.flighttracker"
    val USER_AGENT: String = "SkyPulse/${BuildConfig.VERSION_NAME} (Android)"

    const val RELEASE_SIGNING_SHA256 =
        "C6:7E:99:CE:CE:CE:B0:38:FB:3F:44:C8:70:4C:4D:70:3A:32:A0:6D:84:3E:DD:E3:15:48:E6:CC:77:7E:DD:E7"

    // ---- License ----
    const val LICENSE_NAME = "PolyForm Noncommercial 1.0.0"
    const val LICENSE_URL = "https://polyformproject.org/licenses/noncommercial/1.0.0"

    // ---- Deep Links ----
    const val DEEP_LINK_SCHEME = "skypulse"
    const val DEEP_LINK_HOST = "import"
    const val DEEP_LINK_PREFIX = "skypulse://import"

    // ---- Aviation Telemetry & Metadata Endpoints ----
    const val ADSB_LOL_BASE_URL = "https://api.adsb.lol"
    const val ADSB_LOL_ROUTESET_URL = "https://api.adsb.lol/api/0/routeset"
    const val ADSB_FI_BASE_URL = "https://opendata.adsb.fi/api"
    const val OPENSKY_STATES_URL = "https://opensky-network.org/api/states/all"
    const val ADSBDB_BASE_URL = "https://api.adsbdb.com/v0"
    const val HEXDB_BASE_URL = "https://hexdb.io/api/v1"
    const val AVIATION_WEATHER_METAR_URL = "https://aviationweather.gov/api/data/metar"

    const val AIRLABS_FLIGHT_URL = "https://airlabs.co/api/v9/flight"
    const val AIRLABS_ROUTES_URL = "https://airlabs.co/api/v9/routes"
    const val AIRLABS_SCHEDULES_URL = "https://airlabs.co/api/v9/schedules"
    const val AIRLABS_PING_URL = "https://airlabs.co/api/v9/ping"

    // ---- Network Timeouts & Throttling ----
    const val HTTP_CONNECT_TIMEOUT_SEC = 8L
    const val HTTP_READ_TIMEOUT_SEC = 12L
    const val HTTP_CALL_TIMEOUT_SEC = 20L
    const val ADSB_FI_MIN_INTERVAL_MS = 1_000L

    // ---- Cache TTLs & Cooldowns ----
    const val WEATHER_CACHE_TTL_MS = 25 * 60_000L
    const val PROVIDER_DEFAULT_COOLDOWN_MS = 15 * 60_000L
    const val OPENSKY_DEFAULT_COOLDOWN_MS = 3_600_000L
    const val AIRLABS_RATE_LIMIT_COOLDOWN_MS = 3_600_000L
    const val AIRLABS_QUOTA_COOLDOWN_MS = 6 * 3_600_000L
    const val LIVE_POSITION_STALE_MS = 2 * 3_600_000L
    const val TRACKING_WINDOW_BEFORE_DEP_MS = 3 * 3_600_000L
    const val TRACKING_WINDOW_AFTER_ARR_MS = 1 * 3_600_000L

    // ---- Gesture Thresholds ----
    /**
     * Deliberate pull-down-to-Map gesture thresholds.
     * With `rubberBandOffset(raw, max=220dp, damping=0.60)`, reaching `96dp` damped offset
     * requires ~284dp of raw downward drag (~31% of a typical phone height) — firm enough
     * to ignore casual bumps, yet smoothly reachable in a single swipe.
     */
    const val PULL_TO_MAP_THRESHOLD_DP = 96f
    const val PULL_TO_MAP_DAMPING = 0.60f
    const val PULL_TO_MAP_MAX_OFFSET_DP = 220f

    const val SHEET_DISMISS_FRACTION = 0.24f
    const val SHEET_HANDLE_DISMISS_FRACTION = 0.22f
    const val SHEET_DISMISS_FLING_VELOCITY = 1100f
    const val SHEET_HANDLE_DISMISS_DRAG = 28f
}
