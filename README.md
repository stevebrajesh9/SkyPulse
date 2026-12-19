# SkyPulse

A matte-black, 120 Hz Android flight tracker built for **Android 14+ (API 34+)** with enhanced **Android 16/17 Live Updates & Samsung Now Bar** support. Features a real GPU-rendered black vector map, iOS 26/27-inspired Liquid Glass slide-to-select navigation, offline boarding pass / PDF scanning, and hybrid time + live GPS tracking on **\$0/month** infrastructure.

> **Version History:** See [CHANGELOG.md](CHANGELOG.md) for release notes and implementation context.

---

## Highlights

- **Pure Obsidian Design & Real Black Vector Map** — Powered by MapLibre Native (`13.8.0`) + CARTO Dark Matter vector tiles (\$0, no billing card, automatic OpenFreeMap Dark fallback) with date-line-safe Cubic Hermite arcs, smooth A → B aircraft gliding, 3D tilt, and 7,913 bundled worldwide airports with IANA time zones.
- **Hybrid Time + Live GPS Progression** — Paces clock-based progress conservatively (~92%) so flights continue advancing smoothly with zero network calls and glide forward cleanly whenever a live radar GPS fix arrives, dead-reckoning along the remaining curve between polls.
- **Apple-Style Semi-Transparent Liquid Glass Navigation** — 3-tab bottom pill (`Flights`, `Map`, `Passport`) with continuous horizontal drag-to-scrub selection and haptic ticks, paired with a separated circular Search pill (`🔍`) and top-right Settings gear (`⚙`).
- **Live Flight Lookup & Offline Ticket Scanning** — Search by Flight Number or Route + Date via AirLabs free tier (1,000 req/month with built-in monthly quota meter and automatic OpenSky Network ADS-B fallback), or scan boarding pass barcodes (IATA BCBP) and multi-page e-ticket PDFs completely offline via ML Kit.
- **Automatic T−3h Live Updates & Samsung Now Bar** — Activates 3 hours before departure via `AlarmManager` + `specialUse` foreground service: renders `Notification.ProgressStyle` (`PROMOTED_ONGOING`) on Android 16/17 & Samsung One UI Now Bar, and standard ongoing progress notifications on Android 14–15.
- **Lean `arm64-v8a` Release** — Strictly 64-bit ARM (`arm64-v8a`), English locale only, R8 minified and resource-shrunk.

---

## Getting Started (Public Release APK)

1. Download **`SkyPulse-v4.1.2-arm64-v8a.apk`** from the **Releases** page of this repository.
2. **Install on phone** (open from *Files* / *My Files* and allow installation if prompted), or install via ADB:
   ```powershell
   adb install -r SkyPulse-v4.1.2-arm64-v8a.apk
   ```
3. Launch **SkyPulse** and allow **Notifications** when prompted.
4. **Add your free AirLabs API key (Recommended for Flight Search, Gates & Delays):**
   - Create a free account at [airlabs.co](https://airlabs.co) (1,000 requests/month, \$0, no credit card).
   - Open **SkyPulse → Settings (`⚙`) → API & Updates → AirLabs Live Feed**.
   - Paste your key and tap **Save Key** (stored encrypted in Android Keystore AES-256-GCM).
5. **What works without an AirLabs key?**
   - Offline boarding pass / PDF scanning, manual flight entry, 7,913-airport lookup, conservative clock-paced tracking, and anonymous **OpenSky Network ADS-B** live radar fallback all work at \$0 with no key.

---

## Samsung Now Bar Setup (One UI 8.5 / 9.0, Android 16/17)

On Samsung Galaxy devices running Android 16/17, third-party apps appear in the **Now Bar** (Lock Screen pill, Always-On Display pill, and status bar live chip) when promoted live notifications are enabled:

1. **Enable *Live notifications for all apps* (One-Time Developer Option):**
   - On phone: **Settings → About phone → Software information** (tap **Build number** 7 times) → **Developer options → Live notifications for all apps**.
   - Or via ADB:
     ```powershell
     adb shell settings put secure enable_one_lock_ongoing 1
     ```
2. **Verify in SkyPulse Settings (`⚙`):**
   - Under **Live Tracking & Notifications** and **Samsung One UI (Now Bar)**, confirm **Notifications Permission**, **Promoted Live Updates**, and **Exact Alarm** are active.
   - Set **Battery** to **Unrestricted** so One UI's *Sleeping Apps* does not pause long-haul tracking.

---

## Automatic T−3h Live Tracking & Free API Quota

When **Auto Live Updates (3h Before)** is enabled:
- SkyPulse schedules an `AlarmManager` wake trigger **3 hours before scheduled departure** (re-registered after reboot via `BOOT_COMPLETED`).
- Once active, the local UI and notification progress update every **15–30 seconds** at zero network cost, while throttling API calls by flight phase:

| Flight Phase | AirLabs Polling (1,000 req/mo free) | OpenSky ADS-B (Free, no key) |
| :--- | :--- | :--- |
| **T−3h to T−1h** (Check-in / Gate watch) | Every 30 min | — |
| **T−1h to T+15m** (Boarding / Pushback) | Every 15 min | Every 10 min |
| **Airborne Cruise** | Every 60 min | Every 10 min (live GPS/alt/speed) |
| **Arr−45m to Arr+30m** (Approach / Baggage) | Every 15 min | Every 10 min |
| **30 min after landing** | Stops automatically | Stops automatically |

A typical 4–6 hour flight uses **~10–14 AirLabs requests** (~1% of the 1,000/month free quota), tracked live inside **Settings → AirLabs Live Feed**.

---

## Building From Source

### Prerequisites
- **JDK 21** (e.g., Eclipse Temurin 21 — `gradlew.bat` auto-detects `%LOCALAPPDATA%\Programs\temurin-21` or Android Studio JBR if `JAVA_HOME` is unset).
- **Android SDK** with Platform `android-36` and Build-Tools installed.

### Run Tests, Lint & Build Release APK
```powershell
.\gradlew.bat testDebugUnitTest lintVitalRelease assembleRelease --console=plain
```
- **Release APK output:** `app\build\outputs\apk\release\app-release.apk` (`arm64-v8a` only, `DEFAULT_AIRLABS_API_KEY = ""`)
- **Debug APK (includes demo flights on first launch):** `.\gradlew.bat assembleDebug`
- **Optional Release Signing Keystore:** Add a gitignored `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) in the project root.

---

## Future Releases & Planned Roadmap (`$0/month`)

Items below are **planned blueprints (not yet implemented)** designed to keep SkyPulse completely free (`$0/month`), offline-capable, and privacy-first:

### 1. Pluggable `$0` Multi-API Aviation Stack
Refactor `FlightTelemetryService` into a keyless-first + pluggable BYOK 4-layer pipeline to cut schedule-provider usage from **~10–14 calls/flight** down to **~3–4 calls/flight**:

- **Layer 1 — Keyless Live Airborne ADS-B:** Primary `adsb.lol` (`/v2/callsign`, `/reg`, `/hex`, 500 req/day/IP, ODbL 1.0), failover `adsb.fi` (`opendata.adsb.fi/api/`, 1 req/s personal/non-commercial), secondary `OpenSky Network` (400 credits/day anonymous; 4,000/day with optional free OAuth2), plus optional `FlyItalyADSB` (free key, 300k/mo + 7-day tracks) and `AvioADSB` (keyless 100/day, CC BY-NC 4.0, ACARS/ADS-C). Includes a bundled `assets/airlines.json` (~40 KB) for offline IATA → ICAO callsign translation and autonomous phase/ETA detection (`alt_baro > 0` → `IN_FLIGHT`, `remainingDistance / groundSpeed`, `"ground"` near destination → `LANDED`).
- **Layer 2 — Keyless Route & Aircraft Metadata:** Primary `ADSBdb` (`/v0/callsign`, `/v0/aircraft`) for route, aircraft type, operator, and photo URL, with `adsb.lol` Routeset (`POST /api/0/routeset`) and `HexDB.io` fallbacks (no future timetables, gates, terminals, or delays).
- **Layer 3 — Keyless Worldwide Airport Weather:** `AviationWeather.gov` (NOAA/FAA `/api/data/metar` & `/taf`, JSON, 100 req/min with custom `User-Agent`) for live origin/destination conditions.
- **Layer 4 — Pluggable `$0` Schedule, Gate & Delay Pool (BYOK):** User-selectable priority/fallback across **OAG Flight Info API** (1,000 Flight Info + 1,000 Connections/mo, no credit card), **AirLabs v9** (1,000/mo, no credit card), **AeroDataBox** RapidAPI Basic (400 units/mo / 1,600 req cap, no credit card, ±365d, FIDS, attribution required), **Aviationstack** (100/mo, 1 req/60s backup), and optional **Lufthansa Open API** / **FlightAware AeroAPI Personal** (`$5/mo` credit, billing profile required).
  - **Deprecation Note:** Do **not** integrate Amadeus Self-Service API (permanently shut down July 2026).
- **Planned Interfaces & Multi-Key Storage:** `LiveAdsBProvider`, `MetadataProvider`, `WeatherProvider`, and `ScheduleProvider` with per-provider HTTP 429 cooldowns, Settings attribution strings, and a backwards-compatible encrypted multi-key map extension in `KeystoreSecretStore` (automatically migrating the existing AirLabs key).

### 2. Wear OS Companion App (`$0/month`)
- **Module Split:** Extract `model/` (`Flight`, `Airport`, `FlightClock`, `ThemeMode`) and `data/` (`FlightArcGeometry`, `FlightFactory`) into a pure Kotlin `:shared-core` module shared by `:app` and `:wear` (Wear OS 4+ / 5+).
- **Watch Surfaces:** Jetpack Compose for Wear OS (`ScalingLazyColumn`, curved `TimeText`), glanceable **Wear OS Tile** (route, countdown, gate, delay badge), and **Watch Face Complications** (`SHORT_TEXT` / `RANGED_VALUE` flight progress).
- **Zero-Cost Sync & Releases:** Sync `skypulse_flights_v2.json` phone-to-watch via `Wearable Data Layer API` (`DataClient`) — zero cloud servers and zero API keys required on the watch — shipped alongside the phone APK with an independent `versionCode` offset (`20000+`).

### 3. Multi-API-Key Rotation
- Optional support for multiple free-tier AirLabs keys with automatic quota-aware rotation.

### 4. Security & Privacy Hardening
- **In-App WebView Hygiene:** Automatically clear `CookieManager` cookies, `WebStorage`, and WebView cache immediately after capturing the AirLabs API key in `AirLabsOnboardingSheet` (currently the WebView is destroyed on dispose and excluded from cloud backups, but cookies/cache remain inside internal `app_webview/`).

### 5. Lightweight Vector Motion
- Keep animations lean using pure Compose Canvas / `graphics-shapes` vector motion rather than heavy MP4 assets or bulky PDFBox CMaps.

> **Already Shipped (v4.1.x):** Real backdrop blur (`Haze 1.6.10` + MapLibre `TextureView`), modular offline CSV importer (`OpenDocument`), on-device `ACTION_SEND` email/PDF/image parsing, zero-permission `Intent.ACTION_INSERT` calendar write-back, and the Jetpack Glance Home Screen Widget (`1.1.1`) are already live in the current release. See [CHANGELOG.md](CHANGELOG.md) for details.

---

## Map & Data Attribution

- **Map Vector Tiles:** © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, © [CARTO](https://carto.com/attributions), and [OpenFreeMap](https://openfreemap.org/).
- **Flight & Radar Data:** [AirLabs](https://airlabs.co/) and [OpenSky Network](https://opensky-network.org/).

## License

Released under the [MIT License](LICENSE).
