<div align="center">

# ✈️ SkyPulse

**A $0/month, offline-first, privacy-first flight tracker for Android 12+ (`arm64-v8a`) phones & tablets** *(with progressive enhancements on Android 13+ for per-app language and Android 16+ for Live Updates & Samsung Now Bar)*.

Live keyless ADS-B tracking · Aircraft & route metadata · NOAA airport weather · GPU vector maps with adaptive frosted glass · On-device multi-leg ticket & itinerary import · Zero-server flight sharing

<p>
  <strong>Join the Google Group:</strong> <a href="https://groups.google.com/g/skypulse-closed-test">https://groups.google.com/g/skypulse-closed-test</a><br />
  <strong>Opt in on the web:</strong> <a href="https://play.google.com/apps/testing/com.skypulse.flighttracker">https://play.google.com/apps/testing/com.skypulse.flighttracker</a><br />
  <strong>Install from PlayStore:</strong> <a href="https://play.google.com/apps/testing/com.skypulse.flighttracker">https://play.google.com/apps/testing/com.skypulse.flighttracker</a>
</p>

<p>
  <a href="https://github.com/stevebrajesh9/SkyPulse/releases/latest">
    <img src="https://img.shields.io/badge/Release-v4.4.2-0A84FF?style=for-the-badge&logo=github" alt="Release v4.4.2" />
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
  <img src="docs/screenshots/hero-showcase.png" alt="SkyPulse v4.3.5 Dark and Light Mode Showcase" width="100%" />
</div>

<br />

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/flights-dark.png" alt="Flights Boarding Card — Dark Mode" width="240" /><br />
      <sub><b>Flights · Dark Mode</b><br />Softened dark palette, decluttered boarding card &amp; NOAA METAR weather</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/flights-light.png" alt="Flights Boarding Card — Light Mode" width="240" /><br />
      <sub><b>Flights · Light Mode</b><br />Semantic Light palette with adaptive frosted glass chrome</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/passport-dark.png" alt="Flight Passport — Dark Mode" width="240" /><br />
      <sub><b>Flight Passport · Dark Mode</b><br />Offline lifetime stats, logbook &amp; long-press flight sharing</sub>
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

Download **`SkyPulse-v4.4.2-arm64-v8a.apk`** from [**GitHub Releases**](https://github.com/stevebrajesh9/SkyPulse/releases/latest) — includes a built-in **SHA-256 & signing-certificate verified OTA updater** inside Settings with seamless **Android v3 signing-key rotation** (`minSdk = 31`, preserving data when upgrading from older debug-signed GitHub builds).

```powershell
adb install -r SkyPulse-v4.4.2-arm64-v8a.apk
```

### 3. Google Play Store *(Closed Testing Open)*

> **Google Play Closed Testing has begun!** If you'd like to try SkyPulse on Google Play and join the closed testing track, please **DM me directly** with your Google account email so I can add you to the tester list.
>
> SkyPulse ships a dedicated `play` distribution flavor (`.aab` bundle) with `REQUEST_INSTALL_PACKAGES`, `SCHEDULE_EXACT_ALARM`, `ACCESS_COARSE_LOCATION`, and `ACCESS_FINE_LOCATION` stripped, 16 KB ELF memory page-size alignment verified across all native libraries, and a public [Privacy Policy](PRIVACY_POLICY.md).

---

## ✨ Highlights

- **Keyless $0/Month Aviation Stack (Layers 1–3, Zero API Keys Required)**
  - **Layer 1 — Live Airborne ADS-B:** Multi-provider failover across [`adsb.lol`](https://www.adsb.lol/), [`adsb.fi`](https://adsb.fi/), and [`OpenSky Network`](https://opensky-network.org/) using a bundled 778-carrier offline IATA→ICAO directory (`assets/airlines.json`), per-provider HTTP 429 cooldowns, and autonomous `IN_FLIGHT`, live ground-speed ETA, and `LANDED` detection.
  - **Layer 2 — Route Auto-Fill & Aircraft Metadata:** Keyless failover across [`ADSBdb`](https://www.adsbdb.com/), `adsb.lol` Routeset, and [`HexDB.io`](https://hexdb.io/) for route lookup when adding a flight without an API key, plus aircraft type, registration, manufacturer, and operator enrichment.
  - **Layer 3 — Worldwide Airport Weather:** Keyless live METAR observations from **NOAA / FAA [AviationWeather.gov](https://aviationweather.gov/)** (25-minute in-memory cache) rendered as monochrome-clean origin & destination temperature/condition badges respecting your Metric/Imperial preference.
- **Optional AirLabs Free Tier (Schedules, Gates & Delays)**
  - Optionally connect a free [AirLabs](https://airlabs.co) account (1,000 req/month, $0, no credit card) via native in-app onboarding with one-tap **focus-guarded clipboard UUID key detection** (zero unwanted clipboard-denial logs), **Open in Browser** / **Open Email App** shortcuts, or manual key entry for live flight search, terminal/gate assignments, baggage belts, and delay updates.
  - Offloading airborne cruise tracking and weather to keyless Layers 1–3 trims typical usage to **~3–4 AirLabs calls per flight** (tracked live via Settings → Quota Meter + Refresh).
- **Calm Dark-Mode Palette, Decluttered Boarding Card & Aligned Controls *(v4.2.1–v4.3.0)***
  - Softened OLED-friendly dark accents and primary text (`#ECECF1`), single status-aware progress fill, compact terminal labels (`Terminal 5` → `T5`, `Term. 2a` → `T2A`), scrolling `AIRCRAFT` marquee for long aircraft names, dead-level aligned `38dp` `PREVIEW & TESTING` buttons in Settings, and a calibrated **pull-down Flight Banner gesture** (`96dp` damped / `~284dp` raw pull, `Pull further for Map` → `Release for Map`) that ignores casual bumps and springs smoothly to the Map tab.
- **Typo-Tolerant Offline Search, Persistent Route Selector & Full Date Pickers *(v4.3.0)***
  - Pure-Kotlin Damerau-Levenshtein fuzzy parser resolves natural queries offline in milliseconds (e.g., `"flgiht frm signapore to melborne 20th decmeber"` → `SIN → MEL · 20 Dec`, `"emriates 406 1st jan"` → `EK 406 · 1 Jan`) while keeping 3-letter IATA / 2-letter airline codes exact.
  - **Find by Route** keeps airport suggestions visible even on exact 3-letter matches until confirmed, locking into sleek compact **`54dp` removable selector pills** (`DXB · Dubai International`) above a single-row calendar date selector (`Today`, `Tomorrow`, `+2d`, + `Pick Date`).
- **Multi-Leg PDF & Barcode Scanner + Upgraded Gmail Calendar Hub Resolver *(v4.2.2–v4.3.0)***
  - **Uncapped Offline ML Kit Scanner:** Scans *every* page of multi-page e-ticket PDFs off-main-thread with per-page bitmap recycling (no OOM on low-RAM phones), parses multi-leg IATA M-type BCBP barcodes (`M2`–`M9`), and presents a selectable **Multi-Flight Checklist** (`Add All X Flights` + inline per-leg edit).
  - **Gmail & Airline Auto-Calendar Import:** Resolves arrow-free Gmail / airline events (e.g., `"Flight to Dubai (EK 569)"` + `EVENT_LOCATION: "Bengaluru BLR"` → `BLR → DXB`) using a commercial-hub ranker and optional keyless online route fallback, preserving exact `DTSTART`/`DTEND` time zones.
- **Zero-Server Passport Sharing & Exclusive Settings `.CSV` Export *(v4.3.0)***
  - **Long-Press Flight Sharing (`skypulse://import`):** Long-press any flight in **Passport** to share a compact self-contained deep link + summary (stripping seat & booking ref/PNR by default) or a single-flight `.CSV`. Recipients import via `ACTION_VIEW`, `ACTION_SEND`, or pasting into **Import & Sync** with duplicate detection.
  - **Universal `.CSV` Export & Import:** Export your full logbook exclusively from **Settings → Data, Backup & Sync → Export Flights (.CSV)** using RFC-4180 headers compatible with **Flighty**, **myFlightradar24**, and **byAir** (lossless round-trip with **Import `.CSV`**).
- **Real GPU Vector Map & Adaptive Frosted Glass**
  - Powered by **MapLibre Native (`13.8.0`)** in `TextureView` mode with **CARTO Dark Matter / Positron** vector tiles (automatic **OpenFreeMap** fallback), date-line-safe curved great-circle arcs, true monotonic **120 Hz (`8 ms`)** A → B aircraft gliding (`60 Hz` under reduced blur / battery saver), 7,913 bundled worldwide airports with IANA time zones, **Haze `1.6.10`** live-map frosted glass refraction, and an **adaptive reduced-blur fallback** that swaps heavy blur for crisp hardware-composited scrims in Power Saver, low-RAM devices, or via **Settings → Appearance & Performance**.
- **Tactile 120 Hz Motion Playbook *(v4.3.3)***
  - Built on Tartarotti & Kowalski's animation-engineering principles: crisp **`ease-out`** (`≤ 160 ms`) on user-initiated enter/exit overlays, **`ease-in-out`** on in-place A → B aircraft travel, near-critically damped **`utilitySpring()`** on repeat actions, **`VelocityTracker`** momentum handoff and mid-flight interruptibility across sheets/tab-bar scrubbing/pull-to-map, subtle non-blocking radar **"Synced"** checkmark beat, one-shot cold-start takeoff (`920 ms`), and live **`LocalReducedMotion`** honoring `ANIMATOR_DURATION_SCALE == 0f`.
- **16 Native Languages & Localized Help/FAQ *(v4.4.2)***
  - Supports **16 native languages** (`en`, `es`, `fr`, `de`, `pt-BR`, `it`, `tr`, `ru`, `ar`, `hi`, `ml`, `id`, `ko`, `ja`, `zh-Hans`, `zh-Hant`) via Android 13+ native `LocaleManager` with zero external libraries or cloud translation APIs, including a fully translated **62-Q&A Help & FAQ** sheet.
- **4-Size One UI Glance Widget Suite (`Glass` / `Black` / `White` / `REDdOt` / `System`) & Flighty-Style Live Notifications *(v4.3.0–v4.4.2)***
  - **Jetpack Glance Widgets (`1.1.1`):** Four dedicated receivers selectable directly from the One UI / launcher long-press **`Widgets`** menu — sleek centered **`2×1` Pill** (`62dp` height, `999dp` stadium corners, 3-line Flighty-grade info density, `SizeMode.Exact`), **`2×2` Squircle** (`28dp`), **`4×2` Medium** (`28dp`), and **`4×3` Banner** (`28dp`) — with **`Glass` (`Transparent`) default** plus **`Black`**, **`White`**, and **`System`** themes, live Compose config preview, `@RemoteView`-safe initial/preview layouts, hardened WorkManager/Glance R8 keep rules, per-widget persistence, and diff-gated updates. *(Upgrading a `2×1` widget placed prior to `v4.3.1`? Remove & re-add it once so One UI refreshes its cached host frame.)*
  - **Flighty-Style Phase-Aware Live Updates (`Notification.ProgressStyle`):** T−3h scheduled `AlarmManager` wake triggers (surviving reboots) backed by a foreground service (`specialUse` on Android 14+) rendering clutter-free, phase-specific content (`SCHEDULED`, `BOARDING`, `DEPARTED`, `IN_FLIGHT`/`APPROACH`, `LANDED`, `CANCELLED`), strictly `≤ 7`-char Now Bar chips (`G·B14`, `BOARD`, `TAXI`, `2h14m`, `Belt 7`, `CANCEL`), **2** crisp actions (`Refresh`, `Stop`), zero placeholder tokens, live keyless destination METAR refresh, and thread-safe diff-gating (rich `BigTextStyle` + progress bar fallback on Android 12–15).
- **Hardware-Adaptive Corners & 120 Hz Cold-Start Takeoff Animation**
  - Semantic `System | Light | Dark | REDdOt` theme palette paired with `WindowInsets.getRoundedCorner()` (`LocalDisplayCornerRadii`, API 31+) and a one-shot 920 ms pure-Compose `Canvas` Bezier takeoff contrail sequence respecting reduced-motion settings.
- **Seamless v3 Proof-of-Rotation APK Signing *(GitHub Flavor Only)***
  - Direct-download `github` release APKs embed an Android **v3 proof-of-rotation signing lineage** (`minSdk = 31`, `--rotation-min-sdk-version 31`) alongside a signing-certificate history pre-check in `AppUpdateManager`, allowing clean upgrades from older debug-signed GitHub installs while preserving local flight logs (`playRelease` untouched).

---

## 🔒 Privacy & Security

SkyPulse is strictly **client-only** with **zero developer servers, zero analytics, zero ads, and zero trackers**. Read the full [**PRIVACY_POLICY.md**](PRIVACY_POLICY.md) for complete details.

- **HTTPS-Only Transport:** Global `network_security_config.xml` enforces `cleartextTrafficPermitted="false"`.
- **Hardware-Backed Keystore Encryption:** Your optional AirLabs API key is encrypted at rest using **AES-256-GCM** inside the **Android Keystore** (`skypulse_key_v1.bin`) and excluded from cloud backups and device transfers.
- **In-App WebView Session Purge:** Immediately after capturing your AirLabs key — or whenever the onboarding sheet is dismissed — SkyPulse purges `CookieManager` cookies, `WebStorage`, cache, history, and form data.
- **Zero-Server Flight Sharing & Backups:** Passport share links (`skypulse://import`) strip seat & PNR by default; `backup_rules.xml` and `data_extraction_rules.xml` allow-list only `skypulse_flights_v2.json`.
- **Zero Personal Data in Network Calls:** Outbound HTTPS requests send only public aviation identifiers (ICAO callsigns, flight numbers, aircraft hex/registration codes, airport ICAO codes, or map tile coordinates) — never your PNR, seat, name, email, calendar, or ticket images.

---

## 📡 Automatic T−3h Live Tracking & Free Quota

When **Auto Live Updates (3h Before)** is enabled, background UI tickers pause when outside the foreground service and notification/widget updates are diff-gated to save battery, while smart phase-based polling keeps live telemetry fresh at **$0/month**:

| Flight Phase | Optional AirLabs Poll *(1,000 req/mo free)* | Layer 1 Keyless ADS-B *(adsb.lol → adsb.fi → OpenSky)* |
| :--- | :--- | :--- |
| **T−3h to T−1h** *(Check-in / Gate)* | Every 30 min | — *(Layer 3 METAR cached ~25 min)* |
| **T−1h to T+15m** *(Boarding / Pushback)* | Every 15 min | Every 10 min *(autonomous takeoff detection)* |
| **Airborne Cruise** | Offloaded to Layer 1 ADS-B | Every 10 min *(live GPS, altitude, ground-speed ETA)* |
| **Arr−45m to Arr+30m** *(Approach / Baggage)* | Every 15 min *(if key set)* | Every 10 min *(autonomous landing detection)* |
| **30 min after LANDED** | Stops automatically *(~3–4 req/flight)* | Stops automatically |

---

## 🌟 Optional Bonus: Samsung One UI Now Bar

SkyPulse is built for **all Android 12+ (`arm64-v8a`) phones and tablets** (with Android 13+ native per-app language and Android 16+ Live Updates as progressive OS enhancements) and requires no Samsung hardware. As an optional OEM enhancement on **Samsung Galaxy devices running One UI 8.5 / 9.0 (Android 16/17)**, SkyPulse's promoted `Notification.ProgressStyle` Live Updates also appear directly in the **Now Bar** (Lock Screen pill, Always-On Display pill, and status bar live chip):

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
# Unit tests across both flavors (85/85 unit tests passed, 0 lint errors)
.\gradlew.bat testGithubDebugUnitTest testPlayDebugUnitTest --console=plain

# Lint checks
.\gradlew.bat lintGithubDebug lintVitalGithubRelease lintVitalPlayRelease --console=plain

# GitHub / Obtainium Release APK (in-app SHA-256 + v3 proof-of-rotation lineage OTA updater enabled)
.\gradlew.bat assembleGithubRelease --console=plain

# Google Play Release AAB (in-app updater disabled, REQUEST_INSTALL_PACKAGES & SCHEDULE_EXACT_ALARM stripped)
.\gradlew.bat bundlePlayRelease --console=plain
```
- **GitHub Release APK:** `app\build\outputs\apk\github\release\SkyPulse-v4.4.2-arm64-v8a.apk` (`arm64-v8a` only, 16 KB aligned, `DEFAULT_AIRLABS_API_KEY = ""`)
- **Google Play AAB:** `app\build\outputs\bundle\playRelease\app-play-release.aab`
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
