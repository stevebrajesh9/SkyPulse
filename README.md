<div align="center">

# ✈️ SkyPulse

**A $0/month, offline-first, privacy-first flight tracker for Android 14+ (`arm64-v8a`) phones.**

Live keyless ADS-B tracking · Aircraft & route metadata · NOAA airport weather · GPU vector maps with real frosted glass · On-device boarding pass & itinerary import

<p>
  <a href="https://github.com/stevebrajesh9/SkyPulse/releases/latest">
    <img src="https://img.shields.io/badge/Release-v4.2.0-0A84FF?style=for-the-badge&logo=github" alt="Release v4.2.0" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-All%20Rights%20Reserved-64748B?style=for-the-badge" alt="All Rights Reserved" />
  </a>
  <img src="https://img.shields.io/badge/Android-14%2B%20(arm64--v8a)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 14+ arm64-v8a" />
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
  <a href="CHANGELOG.md">Changelog</a> •
  <a href="PRIVACY_POLICY.md">Privacy Policy</a>
</p>

</div>

---

## 📱 Showcase — Dark & Light Mode

<div align="center">
  <img src="docs/screenshots/hero-showcase.png" alt="SkyPulse v4.2.0 Dark and Light Mode Showcase" width="100%" />
</div>

<br />

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/flights-dark.png" alt="Flights Boarding Card — Dark Mode" width="240" /><br />
      <sub><b>Flights · Dark Mode</b><br />Live boarding card, NOAA METAR weather &amp; pulsing radar pill</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/flights-light.png" alt="Flights Boarding Card — Light Mode" width="240" /><br />
      <sub><b>Flights · Light Mode</b><br />Semantic Light palette with frosted Liquid Glass chrome</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/passport-dark.png" alt="Flight Passport — Dark Mode" width="240" /><br />
      <sub><b>Flight Passport · Dark Mode</b><br />Offline lifetime stats, countries &amp; logbook</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="50%" colspan="1">
      <img src="docs/screenshots/map-dark.png" alt="Global Flight Map — Dark Mode" width="240" /><br />
      <sub><b>Global Map · Dark Mode</b><br />CARTO Dark Matter vector map with visible OSM attribution</sub>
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

Download **`SkyPulse-v4.2.0-arm64-v8a.apk`** from [**GitHub Releases**](https://github.com/stevebrajesh9/SkyPulse/releases/latest) — includes a built-in **SHA-256 verified OTA updater** inside Settings.

```powershell
adb install -r SkyPulse-v4.2.0-arm64-v8a.apk
```

### 3. Google Play Store

> **Coming Soon** — SkyPulse ships a dedicated `play` distribution flavor (`.aab` bundle) with `REQUEST_INSTALL_PACKAGES` stripped, 16 KB ELF memory page-size alignment verified across all native libraries, and a public [Privacy Policy](PRIVACY_POLICY.md).

---

## ✨ Highlights

- **Keyless $0/Month Aviation Stack (Layers 1–3, Zero API Keys Required)**
  - **Layer 1 — Live Airborne ADS-B:** Multi-provider failover across [`adsb.lol`](https://www.adsb.lol/), [`adsb.fi`](https://adsb.fi/), and [`OpenSky Network`](https://opensky-network.org/) using a bundled 778-carrier offline IATA→ICAO directory (`assets/airlines.json`), per-provider HTTP 429 cooldowns, and autonomous `IN_FLIGHT`, live ground-speed ETA, and `LANDED` detection.
  - **Layer 2 — Route Auto-Fill & Aircraft Metadata:** Keyless failover across [`ADSBdb`](https://www.adsbdb.com/), `adsb.lol` Routeset, and [`HexDB.io`](https://hexdb.io/) for route lookup when adding a flight without an API key, plus aircraft type, registration, manufacturer, and operator enrichment.
  - **Layer 3 — Worldwide Airport Weather:** Keyless live METAR observations from **NOAA / FAA [AviationWeather.gov](https://aviationweather.gov/)** (25-minute in-memory cache) rendered as compact origin & destination temperature/condition badges respecting your Metric/Imperial preference.
- **Optional AirLabs Free Tier (Schedules, Gates & Delays)**
  - Optionally connect a free [AirLabs](https://airlabs.co) account (1,000 req/month, $0, no credit card) via native in-app onboarding or manual key entry for live flight search, terminal/gate assignments, baggage belts, and delay updates.
  - Offloading airborne cruise tracking and weather to keyless Layers 1–3 trims typical usage to **~3–4 AirLabs calls per flight** (tracked live via Settings → Quota Meter + Refresh).
- **Real GPU Vector Map & Haze Frosted Glass**
  - Powered by **MapLibre Native (`13.8.0`)** in `TextureView` mode with **CARTO Dark Matter / Positron** vector tiles (automatic **OpenFreeMap** fallback), date-line-safe curved great-circle arcs, smooth 120 Hz A → B aircraft gliding, 7,913 bundled worldwide airports with IANA time zones, real live-map frosted glass refraction (**Haze `1.6.10`**), and an always-visible attribution chip (`© OSM · CARTO` / `© OSM · OpenFreeMap`).
- **Full Light & Dark Modes + Hardware-Adaptive Corner Geometry**
  - Semantic `System | Light | Dark` theme palette paired with Android `WindowInsets.getRoundedCorner()` (`LocalDisplayCornerRadii`) so sheets, cards, viewport clips, and floating Liquid Glass bars adapt concentrically to every Android 14+ phone — from sharp-cornered displays to high-radius curved bezels.
- **1,020 ms 120 Hz Canvas Cold-Start Takeoff Animation & Vector Motion**
  - Pure Jetpack Compose `Canvas` Bezier takeoff contrail sequence (`PathMeasure` Cyan → Emerald contrail, radar pulse rings, seamless SplashScreen handoff & dissolve; strictly one-shot and respecting system reduced-motion), plus isolated zero-parent-recomposition beacon and `IN_FLIGHT` radar ping indicators.
- **100% On-Device Ticket & Itinerary Import + Home Screen Widget**
  - **Offline ML Kit Scanning:** Scan boarding pass barcodes (IATA BCBP) and multi-page e-ticket PDFs/photos with zero cloud uploads.
  - **CSV, Calendar & Share Sheet (`ACTION_SEND`):** Import Flighty / myFlightradar24 / standard CSV logs via `OpenDocument`, scan local calendar flights on tap (`READ_CALENDAR` opt-in), share confirmation emails/PDFs directly to SkyPulse, or write flights back to your calendar via zero-permission `Intent.ACTION_INSERT`.
  - **Jetpack Glance Home Screen Widget (`1.1.1`):** Reads directly from local storage and refreshes automatically when flights change.
- **Automatic T−3h Android Live Updates**
  - Schedules an `AlarmManager` wake trigger 3 hours before departure (surviving reboots via `BOOT_COMPLETED`) backed by a `specialUse` foreground service rendering `Notification.ProgressStyle` (`PROMOTED_ONGOING`) on Android 16/17 and rich ongoing progress notifications on Android 14–15.

---

## 🔒 Privacy & Security

SkyPulse is strictly **client-only** with **zero developer servers, zero analytics, zero ads, and zero trackers**. Read the full [**PRIVACY_POLICY.md**](PRIVACY_POLICY.md) for complete details.

- **HTTPS-Only Transport:** Global `network_security_config.xml` enforces `cleartextTrafficPermitted="false"`.
- **Hardware-Backed Keystore Encryption:** Your optional AirLabs API key is encrypted at rest using **AES-256-GCM** inside the **Android Keystore** (`skypulse_key_v1.bin`) and excluded from cloud backups and device transfers.
- **In-App WebView Session Purge:** Immediately after capturing your AirLabs key — or whenever the onboarding sheet is dismissed — SkyPulse purges `CookieManager` cookies, `WebStorage`, cache, history, and form data.
- **Strict Backup Allow-List:** `backup_rules.xml` and `data_extraction_rules.xml` allow-list only your flight logbook (`skypulse_flights_v2.json`); secrets, settings, caches, and WebView data are excluded.
- **Zero Personal Data in Network Calls:** Outbound HTTPS requests send only public aviation identifiers (ICAO callsigns, aircraft hex/registration codes, airport ICAO codes, or map tile coordinates) — never your PNR, seat, name, email, calendar, or ticket images.

---

## 📡 Automatic T−3h Live Tracking & Free Quota

When **Auto Live Updates (3h Before)** is enabled, local UI and notification progress tick every **15–30 seconds** with zero network calls, while smart phase-based polling keeps live telemetry fresh at **$0/month**:

| Flight Phase | Optional AirLabs Poll *(1,000 req/mo free)* | Layer 1 Keyless ADS-B *(adsb.lol → adsb.fi → OpenSky)* |
| :--- | :--- | :--- |
| **T−3h to T−1h** *(Check-in / Gate)* | Every 30 min | — *(Layer 3 METAR cached ~25 min)* |
| **T−1h to T+15m** *(Boarding / Pushback)* | Every 15 min | Every 10 min *(autonomous takeoff detection)* |
| **Airborne Cruise** | Offloaded to Layer 1 ADS-B | Every 10 min *(live GPS, altitude, ground-speed ETA)* |
| **Arr−45m to Arr+30m** *(Approach / Baggage)* | Every 15 min *(if key set)* | Every 10 min *(autonomous landing detection)* |
| **30 min after LANDED** | Stops automatically *(~3–4 req/flight)* | Stops automatically |

---

## 🌟 Optional Bonus: Samsung One UI Now Bar

SkyPulse is built for **all Android 14+ (`arm64-v8a`) phones** and requires no Samsung hardware. As an optional OEM enhancement on **Samsung Galaxy devices running One UI 8.5 / 9.0 (Android 16/17)**, SkyPulse's promoted `Notification.ProgressStyle` Live Updates also appear directly in the **Now Bar** (Lock Screen pill, Always-On Display pill, and status bar live chip):

1. **Enable *Live notifications for all apps* (One-Time Developer Option):**
   - On phone: **Settings → About phone → Software information** (tap **Build number** 7 times) → **Developer options → Live notifications for all apps**.
   - Or via ADB:
     ```powershell
     adb shell settings put secure enable_one_lock_ongoing 1
     ```
2. **Verify in SkyPulse Settings (`⚙`):**
   - Confirm **Notifications Permission**, **Promoted Live Updates**, and **Exact Alarm** are active, and set **Battery** to **Unrestricted** so One UI's *Sleeping Apps* does not pause long-haul tracking.

---

## 🛠️ Building From Source

### Prerequisites
- **JDK 21** (e.g., Eclipse Temurin 21 — `gradlew.bat` auto-detects `%LOCALAPPDATA%\Programs\temurin-21` or Android Studio JBR if `JAVA_HOME` is unset).
- **Android SDK** with Platform `android-36` and Build-Tools installed.

### Run Unit Tests, Lint & Build Both Distribution Flavors
```powershell
# Unit tests across both flavors (53 tests)
.\gradlew.bat testGithubDebugUnitTest testPlayDebugUnitTest --console=plain

# Lint checks
.\gradlew.bat lintGithubDebug lintVitalGithubRelease lintVitalPlayRelease --console=plain

# GitHub / Obtainium Release APK (in-app SHA-256 OTA updater enabled)
.\gradlew.bat assembleGithubRelease --console=plain

# Google Play Release AAB (in-app updater disabled, REQUEST_INSTALL_PACKAGES stripped)
.\gradlew.bat bundlePlayRelease --console=plain
```
- **GitHub Release APK:** `app\build\outputs\apk\github\release\SkyPulse-v4.2.0-arm64-v8a.apk` (`arm64-v8a` only, 16 KB aligned, `DEFAULT_AIRLABS_API_KEY = ""`)
- **Google Play AAB:** `app\build\outputs\bundle\playRelease\app-play-release.aab`
- **Optional Release Signing Keystore:** Add a gitignored `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) in the project root.

---

## 🗺️ Future Releases & Planned Roadmap (`$0/month`)

### Wear OS Companion App (`$0/month`)
- **Module Split:** Extract `model/` (`Flight`, `Airport`, `FlightClock`, `ThemeMode`) and `data/` (`FlightArcGeometry`, `FlightFactory`) into a pure Kotlin `:shared-core` module shared by `:app` and `:wear` (Wear OS 4+ / 5+).
- **Watch Surfaces:** Jetpack Compose for Wear OS (`ScalingLazyColumn`, curved `TimeText`), glanceable **Wear OS Tile** (route, countdown, gate, delay badge), and **Watch Face Complications** (`SHORT_TEXT` / `RANGED_VALUE` flight progress).
- **Zero-Cost Sync & Releases:** Mirror `skypulse_flights_v2.json` phone-to-watch via Google Play Services `Wearable Data Layer API` (`DataClient`) — zero cloud servers and zero API keys required on the watch — published alongside the phone APK with an independent `versionCode` offset (`20000+`).

---

## 📄 Map & Data Attributions

SkyPulse displays live map and open-data attributions directly inside the app (via the map attribution chip and **Settings → About & Attributions → Data Sources & Attributions**):

- **Map Vector Tiles:** © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors ([ODbL 1.0](https://opendatacommons.org/licenses/odbl/)), © [CARTO](https://carto.com/attributions), and [OpenFreeMap](https://openfreemap.org/) / OpenMapTiles.
- **Keyless Live ADS-B Telemetry:** Contains data from [ADSB.lol](https://www.adsb.lol/) ([ODbL 1.0](https://opendatacommons.org/licenses/odbl/)), [adsb.fi](https://adsb.fi/) (personal/non-commercial open data), and [OpenSky Network](https://opensky-network.org/).
- **Keyless Route & Aircraft Metadata:** [ADSBdb](https://www.adsbdb.com/), [ADSB.lol Routeset](https://www.adsb.lol/), and [HexDB.io](https://hexdb.io/).
- **Keyless Worldwide Airport Weather:** [NOAA / FAA AviationWeather.gov](https://aviationweather.gov/) (METAR observations).
- **Optional Schedule, Gate & Delay Data:** [AirLabs](https://airlabs.co/) (free tier BYOK).
- **Bundled Offline Reference Datasets:** [Natural Earth](https://www.naturalearthdata.com/) coastlines, [OpenFlights](https://openflights.org/data.html), and `vradarserver/standing-data` airline/airport reference data.

> *Disclaimer: SkyPulse is intended solely for personal flight tracking and informational awareness — not for aviation navigation or safety-of-life use.*

---

## ⚖️ License

Copyright © 2026 SkyPulse. **All rights reserved.** See [LICENSE](LICENSE) for details.

No copying, modification, redistribution, sublicensing, or republishing is permitted without prior written permission. Third-party open-source libraries and datasets remain governed by their respective licenses (listed above under **Map & Data Attributions**).
