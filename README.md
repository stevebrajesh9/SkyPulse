<div align="center">

# ✈️ SkyPulse

**A $0/month, offline-first, privacy-first flight tracker for Android 12+ (`arm64-v8a`) phones & tablets** *(with progressive enhancements on Android 13+ for per-app language, Android 14+ for rich haptics, and Android 16+ for Live Updates & Samsung Now Bar)*.

Live keyless ADS-B tracking · On-demand AirLabs schedules & gates · Animated NOAA METAR weather · GPU vector maps with adaptive frosted glass · On-device multi-leg ticket & barcode scanner · 4-size Glance widgets with mini-cards · 16 native languages · Zero-server flight sharing

<p>
  <strong>Join the Google Group:</strong> <a href="https://groups.google.com/g/skypulse-closed-test">https://groups.google.com/g/skypulse-closed-test</a><br />
  <strong>Opt in on the web:</strong> <a href="https://play.google.com/apps/testing/com.skypulse.flighttracker">https://play.google.com/apps/testing/com.skypulse.flighttracker</a><br />
  <strong>Install from Google Play:</strong> <a href="https://play.google.com/store/apps/details?id=com.skypulse.flighttracker">https://play.google.com/store/apps/details?id=com.skypulse.flighttracker</a>
</p>

<p>
  <a href="https://github.com/stevebrajesh9/SkyPulse/releases/latest">
    <img src="https://img.shields.io/badge/Release-v4.4.4-0A84FF?style=for-the-badge&logo=github" alt="Release v4.4.4" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-PolyForm%20Noncommercial%201.0.0-64748B?style=for-the-badge" alt="PolyForm Noncommercial 1.0.0 License" />
  </a>
  <img src="https://img.shields.io/badge/Android-12%2B%20(arm64--v8a)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 12+ arm64-v8a" />
  <img src="https://img.shields.io/badge/Cost-%240%2FMonth-38BDF8?style=for-the-badge" alt="$0/Month" />
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.skypulse.flighttracker%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fstevebrajesh9%2FSkyPulse%22%2C%22author%22%3A%22stevebrajesh9%22%2C%22name%22%3A%22SkyPulse%22%7D">
    <img src="https://img.shields.io/badge/Get%20it%20on-Obtainium-8B5CF6?style=for-the-badge" alt="Get it on Obtainium" />
  </a>
</p>

<p>
  <a href="#-install">Install</a> •
  <a href="#-highlights">Highlights</a> •
  <a href="#-privacy--security">Privacy</a> •
  <a href="#-map--data-attributions">Attributions</a> •
  <a href="#-future-releases--planned-roadmap">Roadmap</a> •
  <a href="CHANGELOG.md">Changelog</a> •
  <a href="PRIVACY_POLICY.md">Privacy Policy</a>
</p>

</div>

---

## 📱 Showcase — Launch Film & Dark / Light Mode

<div align="center">
  <a href="https://github.com/stevebrajesh9/SkyPulse/releases/download/v4.4.2/SkyPulse-Launch-Film.mp4">
    <img src="docs/screenshots/showcase-preview.gif" alt="SkyPulse Launch Film Preview" width="540" />
  </a><br />
  <sub>
    <a href="https://github.com/stevebrajesh9/SkyPulse/releases/download/v4.4.2/SkyPulse-Launch-Film.mp4">
      <b>▶ Watch / Download Full Launch Film (1080p · 2:26 · with audio)</b>
    </a>
  </sub>
</div>

<br />

<div align="center">
  <img src="docs/screenshots/hero-showcase.png" alt="SkyPulse v4.4.4 Dark and Light Mode Showcase" width="100%" />
</div>

<br />

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/flights-dark.png" alt="Flights Boarding Card — Dark Mode" width="240" /><br />
      <sub><b>Flights · Dark Mode</b><br />OLED-friendly dark palette, decluttered boarding card &amp; NOAA METAR weather</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/flights-light.png" alt="Flights Boarding Card — Light Mode" width="240" /><br />
      <sub><b>Flights · Light Mode</b><br />Semantic Light palette with adaptive frosted glass chrome</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/passport-dark.png" alt="Flight Passport — Dark Mode" width="240" /><br />
      <sub><b>Flight Passport · Dark Mode</b><br />Offline lifetime stats, filters, breakdowns &amp; long-press trip actions</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%" colspan="1">
      <img src="docs/screenshots/map-dark.png" alt="Global Flight Map — Dark Mode" width="240" /><br />
      <sub><b>Global Map · Dark Mode</b><br />CARTO Dark Matter vector map with precomputed 120 Hz arcs</sub>
    </td>
    <td align="center" width="50%" colspan="2">
      <img src="docs/screenshots/map-light.png" alt="Global Flight Map — Light Mode" width="240" /><br />
      <sub><b>Global Map · Light Mode</b><br />CARTO Positron light vector tiles &amp; curved great-circle arcs</sub>
    </td>
  </tr>
</table>

---

## 📦 Install

### 1. Obtainium *(Recommended — Automatic GitHub Updates)*

Install directly and track every GitHub release automatically with **Obtainium**:

[![Add SkyPulse to Obtainium](https://img.shields.io/badge/One--Click%20Install%20via-Obtainium-8B5CF6?style=for-the-badge)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.skypulse.flighttracker%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fstevebrajesh9%2FSkyPulse%22%2C%22author%22%3A%22stevebrajesh9%22%2C%22name%22%3A%22SkyPulse%22%7D)

*(Crowd-sourced Obtainium configuration is also included at [`docs/obtainium/com.skypulse.flighttracker.json`](docs/obtainium/com.skypulse.flighttracker.json).)*

### 2. Direct APK *(GitHub Releases)*

Download **`SkyPulse-v4.4.4-arm64-v8a.apk`** from [**GitHub Releases**](https://github.com/stevebrajesh9/SkyPulse/releases/latest) — includes a built-in **SHA-256 & signing-certificate verified OTA updater** inside Settings with seamless **Android v3 signing-key rotation** (`minSdk = 31`, preserving data when upgrading from older debug-signed GitHub builds).

```powershell
adb install -r SkyPulse-v4.4.4-arm64-v8a.apk
```

### 3. Google Play Store *(Closed Testing Open)*

Join the closed testing track in 3 quick steps:

1. **Join the Google Group:** [groups.google.com/g/skypulse-closed-test](https://groups.google.com/g/skypulse-closed-test)
2. **Opt in on the web:** [play.google.com/apps/testing/com.skypulse.flighttracker](https://play.google.com/apps/testing/com.skypulse.flighttracker)
3. **Install from Google Play:** [play.google.com/store/apps/details?id=com.skypulse.flighttracker](https://play.google.com/store/apps/details?id=com.skypulse.flighttracker)

SkyPulse ships a dedicated `play` distribution flavor (`.aab` bundle) with `REQUEST_INSTALL_PACKAGES` and transitive location permissions stripped, optional `SCHEDULE_EXACT_ALARM` (`USE_EXACT_ALARM` never declared), Play In-App Updates API, 16 KB ELF memory page-size alignment verified across all native libraries, and a public [Privacy Policy](PRIVACY_POLICY.md).

---

## ✨ Highlights

- **Keyless $0/Month Aviation Stack (Layers 1–3, Zero API Keys Required)**
  - **Layer 1 — Live Airborne ADS-B:** Multi-provider failover across [`adsb.lol`](https://www.adsb.lol/), [`adsb.fi`](https://adsb.fi/), and [`OpenSky Network`](https://opensky-network.org/) using a bundled 778-carrier offline IATA→ICAO directory (`assets/airlines.json`), per-provider HTTP 429 cooldowns, and autonomous `IN_FLIGHT`, live ground-speed ETA, and `LANDED` detection.
  - **Layer 2 — Route Auto-Fill & Aircraft Metadata:** Keyless failover across [`ADSBdb`](https://www.adsbdb.com/), `adsb.lol` Routeset, and [`HexDB.io`](https://hexdb.io/) for route lookup without an API key, plus aircraft type, registration, manufacturer, operator, and photo enrichment.
  - **Layer 3 — Worldwide Airport Weather:** Keyless live METAR observations from **NOAA / FAA [AviationWeather.gov](https://aviationweather.gov/)** (25-minute in-memory cache) paired with offline IANA airport local clocks on both origin & destination pills.
- **Optional AirLabs Free Tier + AirLabs-First On-Demand Refresh *(v4.4.3–v4.4.4)***
  - Optionally connect a free [AirLabs](https://airlabs.co) account (1,000 req/month, $0, no credit card) via guided in-app onboarding with focus-guarded clipboard UUID detection, waitlist notice, or manual key entry — plus an optional **secondary backup AirLabs key** (and optional Power-User OAG key) for automatic quota/429 failover.
  - **AirLabs-First Manual Refresh & Schedule Time-Change Sync:** Tapping **Refresh** on any flight card prioritizes AirLabs (`/flight` → `/schedules` → 7-day-cached `/routes` including plural `dep_terminals`/`arr_terminals` arrays, strictly matched by airport-local date & route) even before the T−3h live tracking window or after landing — populating terminals, gates, baggage belts, aircraft, delays, and updated airline schedule times via `FlightTelemetryMerger` while preserving your saved seat & PNR. Background polling stays strictly window-gated to conserve quota (~3–4 AirLabs calls/flight).
- **Flagship Boarding Card & Interactive Detail Sheets *(v4.4.0–v4.4.2)***
  - **Your Plane Dossier:** Tap `AIRCRAFT ›` on the boarding card to inspect a framed 16:10 aircraft photo hero (zero-wait Coil 3 preloading with immediate RAM eviction on switch), 2×2 spec meter cards, and inbound aircraft radar status.
  - **Animated Weather Detail Sheet:** Tap either the origin or destination weather/time pill to open a pure-Compose animated METAR atmospheric view (8 phenomena — clear day/night, cloudy, rain, thunderstorm, snow, fog/haze, high wind; auto-frozen under Battery Saver / Simpler Animations) with a live wind compass dial and visibility/ceiling tiles.
  - **Offline Gate Pass Barcode & Traveler QoL:** Renders scanned IATA BCBP boarding pass barcodes offline via ZXing, plus 1-tap PNR copy, smart `Check-in open ·` countdown cues (T−24h..T−3h), overnight `⁺¹/⁻¹` day-offset superscripts, layover & tight-connection chips, 1-tap **Add to Calendar** (zero `WRITE_CALENDAR` permission), and privacy-safe **Copy Flight Summary**.
- **Themes, REDdOt Mode, App Icon Chooser & Tablet Landscape *(v4.4.1–v4.4.2)***
  - Choose from **System**, **Light**, **Dark**, and **REDdOt** (pure OLED `#000000` + `#D71921` crimson accent across UI, MapLibre route arcs, switches, and Glance widgets), plus an opt-in **Extra Contrast** toggle and a collapsible **App Icon Chooser** (`White` / `Black` / `REDdOt`).
  - Full split-pane **tablet & landscape layouts** keep the vector map clear alongside the boarding card, constrain modal sheets to a centered `580dp` width, and use hardware-adaptive display corner radii.
- **4-Size Glance Widgets with Phase-Aware Mini-Cards *(v4.4.3)***
  - Four dedicated Jetpack Glance (`1.1.1`) widgets — sleek `62dp` **`2×1` Pill**, **`2×2` Squircle**, **`4×2` Medium**, and **`4×3` Banner** — across **`Glass`**, **`Black`**, **`White`**, **`REDdOt`**, and **`System`** themes with live Compose previews and diff-gated refreshes.
  - `2×2`, `4×2`, and `4×3` render phase-aware **mini-cards** (`TERMINAL`, `GATE`, `BELT`, `SEAT`, `ETA`, `AIRCRAFT`) with zero empty placeholders (`"—"` never shown).
- **Live Updates, Mini-Banners & Cross-OEM Dynamic Surfaces *(v4.4.3)***
  - Configurable early Auto Live Updates (`3h | 6h | 12h | 24h`) backed by a 3-tier Play-safe wake scheduler (optional exact alarm → buffered inexact + `WorkManager` → 1-tap `Start Live Tracking` fallback).
  - Phase-aware `Notification.ProgressStyle` Live Updates (API 36+) with concise **`≤34`-char mini-banner pills** (`Gate`, `Terminal`, `ETA`, `Belt`), `≤7`-char status chips, Samsung One UI **Now Bar** support, and cross-OEM dynamic-pill surface diagnostics for Xiaomi/HyperOS, OPPO/OnePlus/Realme, Vivo, Honor, and Nothing devices.
- **Passport Logbook, Filters & Zero-Server Sharing *(v4.3.7–v4.4.2)***
  - Animated 2×2 lifetime hero stats, Earth/Moon distance comparison pill, scrollable `Year` / `Airline` / `Aircraft` / `Airport` filter chips, proportional Top Airports / Airlines / Aircraft / Flight Records breakdowns, long-press Trip Actions (inline Edit, `skypulse://import` share link stripping seat/PNR by default, Calendar export, Delete), and lossless RFC-4180 `.CSV` export/import compatible with **Flighty**, **byAir**, and **myFlightradar24**.
- **5-Stage Spatial OCR, Multi-Leg PDF Scanner & Typo-Tolerant Search**
  - On-device ML Kit text + barcode scanning (plus PDFBox digital PDF extraction) parses multi-page e-tickets and multi-leg IATA BCBP barcodes with smart merge on re-scan, alongside Gmail/Calendar import and offline Damerau-Levenshtein fuzzy search.
- **16 Native Languages & Searchable 62-Q&A Help & FAQ *(v4.4.2–v4.4.3)***
  - Supports **16 languages** (`en`, `es`, `fr`, `de`, `pt-BR`, `it`, `tr`, `ru`, `ar`, `hi`, `ml`, `id`, `ko`, `ja`, `zh-Hans`, `zh-Hant`) via Android 13+ native `LocaleManager` with zero external translation libraries or cloud APIs — including a fully localized, searchable **62-Q&A Help & FAQ** sheet inside Settings.
- **Zero-Recomposition 120 Hz Engine & Micro-Optimizations *(v4.4.3)***
  - MapLibre Native (`13.8.0`) `TextureView` with CARTO Dark Matter / Positron tiles (OpenFreeMap fallback), Haze `1.6.10` frosted glass, precomputed SLERP flight arcs, ART Baseline Profile, single-pass IO startup, zero-lag map frame gate (`120`/`60`/`30` fps), Battery Saver, Reduce Glass Blur, and Simpler Animations (`LocalReducedMotion`).

---

## 🔒 Privacy & Security

SkyPulse is strictly **client-only** with **zero developer servers, zero analytics, zero ads, and zero trackers**. Read the full [**PRIVACY_POLICY.md**](PRIVACY_POLICY.md) for complete details.

- **HTTPS-Only Transport:** Global `network_security_config.xml` enforces `cleartextTrafficPermitted="false"`.
- **Hardware-Backed Keystore Encryption:** Your optional AirLabs (and optional backup/OAG) keys are encrypted at rest using **AES-256-GCM** inside the **Android Keystore** (`skypulse_key_v1.bin`) and excluded from cloud backups and device transfers.
- **In-App WebView Session Purge:** Immediately after capturing your AirLabs key — or whenever the onboarding sheet is dismissed — SkyPulse purges `CookieManager` cookies, `WebStorage`, cache, history, and form data.
- **Zero-Server Flight Sharing & Backups:** Passport share links (`skypulse://import`) strip seat & PNR by default; `backup_rules.xml` and `data_extraction_rules.xml` allow-list only `skypulse_flights_v2.json`.
- **Zero Personal Data in Network Calls:** Outbound HTTPS requests send only public aviation identifiers (ICAO callsigns, flight numbers, aircraft hex/registration codes, airport ICAO codes, or map tile coordinates) — never your PNR, seat, name, email, calendar, or ticket images.

---

## 📡 Automatic Live Tracking & Free Quota

When **Auto Live Updates** (`3h | 6h | 12h | 24h` configurable lead time) is enabled, background UI tickers pause outside the foreground service and notification/widget updates are diff-gated to save battery, while smart phase-based polling keeps live telemetry fresh at **$0/month**:

| Flight Phase | Optional AirLabs Poll *(1,000 req/mo free)* | Layer 1 Keyless ADS-B *(adsb.lol → adsb.fi → OpenSky)* |
| :--- | :--- | :--- |
| **T−24h to T−6h** *(Early lead, if enabled)* | Every 120 min | — *(Layer 3 METAR cached ~25 min)* |
| **T−6h to T−3h** *(Early lead, if enabled)* | Every 60 min | — |
| **T−3h to T−1h** *(Check-in / Gate)* | Every 30 min | — |
| **T−1h to T+15m** *(Boarding / Pushback)* | Every 15 min | Every 10 min *(autonomous takeoff detection)* |
| **Airborne Cruise** | Offloaded to Layer 1 ADS-B | Every 10 min *(20 min under Battery Saver)* |
| **Arr−45m to Arr+30m** *(Approach / Baggage)* | Every 15 min *(1-shot post-landing belt check)* | Every 10 min *(autonomous landing detection)* |
| **30 min after LANDED** | Stops automatically *(~3–4 req/flight)* | Stops automatically |

---

## 🌟 Cross-OEM Live Surfaces & Samsung One UI Now Bar

SkyPulse is built for **all Android 12+ (`arm64-v8a`) phones and tablets** and requires no specific OEM hardware:
- **Android 16+ Promoted Live Updates:** Renders native `Notification.ProgressStyle` with mini-banner info pills on all Android 16+ devices.
- **Samsung One UI 8.5 / 9.0 Now Bar (Optional OEM Enhancement):** Appears directly in the Lock Screen pill, Always-On Display pill, and status bar chip.
  1. Enable **Settings → About phone → Software information** (tap **Build number** 7×) → **Developer options → Live notifications for all apps** (or `adb shell settings put secure enable_one_lock_ongoing 1`).
  2. Verify **Notifications**, **Promoted Live Updates**, **Exact Alarm**, and **Battery → Unrestricted** inside SkyPulse Settings (`⚙`).
- **Other Dynamic-Pill OEMs:** Built-in surface detection & setup guidance in Settings for **Xiaomi / Redmi / POCO (HyperOS)**, **OPPO / OnePlus / Realme**, **Vivo**, **Honor**, and **Nothing** devices.

---

## 🛠️ Building From Source

### Prerequisites
- **JDK 21** (e.g., Eclipse Temurin 21 — `gradlew.bat` auto-detects `%LOCALAPPDATA%\Programs\temurin-21` or Android Studio JBR if `JAVA_HOME` is unset).
- **Android SDK** with Platform `android-36` and Build-Tools installed.

### Run Unit Tests, Lint & Build All 3 Distribution Flavors
```powershell
# Unit tests across all 3 flavors (190 JVM unit tests, 0 failures)
.\gradlew.bat testGithubDebugUnitTest testPlayDebugUnitTest testBetaDebugUnitTest --console=plain

# Lint checks
.\gradlew.bat lintGithubDebug lintVitalGithubRelease lintVitalPlayRelease lintVitalBetaRelease --console=plain

# GitHub / Obtainium Release APK (OTA updater enabled, v3.1 proof-of-rotation signing lineage)
.\gradlew.bat assembleGithubRelease --console=plain

# Google Play Release AAB (Play In-App Updates API, REQUEST_INSTALL_PACKAGES & location stripped)
.\gradlew.bat bundlePlayRelease --console=plain

# Side-by-Side Beta Release APK (com.skypulse.flighttracker.beta, installs alongside Play Store SkyPulse)
.\gradlew.bat assembleBetaRelease --console=plain
```
- **GitHub Release APK:** `app\build\outputs\apk\github\release\SkyPulse-v4.4.4-arm64-v8a.apk` (`arm64-v8a`, 16 KB aligned, `DEFAULT_AIRLABS_API_KEY = ""`)
- **Google Play AAB:** `app\build\outputs\bundle\playRelease\app-play-release.aab`
- **Side-by-Side Beta APK:** `app\build\outputs\apk\beta\release\SkyPulse-v4.4.4-beta-arm64-v8a.apk`
- **Optional Release Signing Keystore:** Add a gitignored `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) in the project root (and optional gitignored `skypulse.lineage` for GitHub v3 proof-of-rotation signing).

---

## 🗺️ Future Releases & Planned Roadmap

### 1. Wear OS Companion App (`$0/month`)
- **Module Split:** Extract `model/` (`Flight`, `Airport`, `FlightClock`, `ThemeMode`) and `data/` (`FlightArcGeometry`, `FlightFactory`) into a pure Kotlin `:shared-core` module shared by `:app` and `:wear` (Wear OS 4+ / 5+).
- **Watch Surfaces:** Jetpack Compose for Wear OS (`ScalingLazyColumn`, curved `TimeText`), glanceable **Wear OS Tile** (route, countdown, gate, delay badge), and **Watch Face Complications** (`SHORT_TEXT` / `RANGED_VALUE` flight progress).
- **Zero-Cost Sync & Releases:** Mirror `skypulse_flights_v2.json` phone-to-watch via Google Play Services `Wearable Data Layer API` (`DataClient`) — zero cloud servers and zero API keys required on the watch — published alongside the phone APK with an independent `versionCode` offset (`20000+`).

### 2. Clean Speedtest Alternative
- A minimal, ad-free, "it just works" alternative to `speedtest.com` with clean design — follow upcoming releases at [github.com/stevebrajesh9](https://github.com/stevebrajesh9).

---

## 📄 Map & Data Attributions

SkyPulse displays live map and open-data attributions directly inside the app (via the map attribution chip and **Settings → About, License & Future Projects → About & Attributions → Data Sources & Attributions**):

- **Map Vector Tiles:** © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors ([ODbL 1.0](https://opendatacommons.org/licenses/odbl/)), © [CARTO](https://carto.com/attributions), and [OpenFreeMap](https://openfreemap.org/) / OpenMapTiles.
- **Keyless Live ADS-B Telemetry:** Contains data from [ADSB.lol](https://www.adsb.lol/) ([ODbL 1.0](https://opendatacommons.org/licenses/odbl/)), [adsb.fi](https://adsb.fi/) (personal/non-commercial open data), and [OpenSky Network](https://opensky-network.org/).
- **Keyless Route & Aircraft Metadata:** [ADSBdb](https://www.adsbdb.com/), [ADSB.lol Routeset](https://www.adsb.lol/), and [HexDB.io](https://hexdb.io/).
- **Keyless Worldwide Airport Weather:** [NOAA / FAA AviationWeather.gov](https://aviationweather.gov/) (METAR observations).
- **Optional Schedule, Gate & Delay Data:** [AirLabs](https://airlabs.co/) (free tier BYOK).
- **Bundled Offline Reference Datasets:** [Natural Earth](https://www.naturalearthdata.com/) coastlines, [OpenFlights](https://openflights.org/data.html), and `vradarserver/standing-data` airline/airport reference data.

> *Disclaimer: SkyPulse is intended solely for personal flight tracking and informational awareness — not for aviation navigation or safety-of-life use.*

---

## ⚖️ License

**Source-Available — [PolyForm Noncommercial License 1.0.0](LICENSE)**  
Required Notice: Copyright (c) 2026 [Steve Brajesh](https://github.com/stevebrajesh9) ([https://github.com/stevebrajesh9/SkyPulse](https://github.com/stevebrajesh9/SkyPulse))

In plain English: you are free to inspect, build, modify, and share SkyPulse for **personal, educational, research, hobby, charitable, and other noncommercial purposes** (including keeping the license URL and `Required Notice:` line intact). **Commercial use requires prior written permission from the copyright holder.**

Third-party libraries and datasets remain governed by their respective licenses (listed above under **Map & Data Attributions**).
