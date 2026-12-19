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

1. Download **`SkyPulse-v4.1.1-arm64-v8a.apk`** from the **Releases** page of this repository.
2. **Install on phone** (open from *Files* / *My Files* and allow installation if prompted), or install via ADB:
   ```powershell
   adb install -r SkyPulse-v4.1.1-arm64-v8a.apk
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

## Actionable, \$0/Month Takeaways for Future SkyPulse Updates

1. **Real Backdrop Blur (`Haze`):** Adding `dev.chrisbanes.haze` (Apache-2.0, \$0) to `AppleLiquidGlassBottomBar`, detached Search pill, `MapScreen` HUD, and `FloatingStatusBanner` to upgrade translucent fills to genuine live-map frosted glass refraction on API 34+.
2. **Modular On-Device CSV Importers:** A pure Kotlin parser module mapping **Flighty**, **myFlightradar24**, and standard trip log `.csv` header schemas via `ActivityResultContracts.OpenDocument` (\$0/month, zero permissions, 100% offline).
3. **Lightweight Vector Empty-State Animations:** Keep SkyPulse lean (avoid heavy MP4 onboarding videos or bulky PDFBox CMaps); prefer pure Compose Canvas / `graphics-shapes` vector motion.
4. **Email Scanning Strategy (\$0/Month Friendly):** Rather than `gmail.readonly` OAuth (which requires CASA audits and paid backend hosting), support **Android Share Sheet (`ACTION_SEND`) for `.eml`/`.pdf`/confirmation text** completely on-device — zero OAuth, zero servers, \$0/month, maximum privacy.
5. **Home Screen Widget (`Glance`):** `androidx.glance:glance-appwidget` (\$0) reading directly from `skypulse_flights_v2.json`.
6. **Optional Calendar Write-Back:** Building on the offline `READ_CALENDAR` scanner, an opt-in **"Add to Calendar"** button using `Intent.ACTION_INSERT` (no `WRITE_CALENDAR` permission required).
7. **Wear OS Companion App:** Explore a lightweight standalone Wear OS companion build sharing flight models and clock logic.
8. **Multi-API-Key Rotation:** Optional multiple free-tier AirLabs keys with automatic quota-aware rotation.
9. **Pluggable \$0 Multi-API Aviation Stack (Planned Blueprint):** Keyless-first 4-layer pipeline combining keyless live ADS-B (`adsb.lol`, `adsb.fi`, OpenSky), aircraft/route metadata (`ADSBdb`, `HexDB.io`), NOAA/FAA worldwide airport weather (`AviationWeather.gov`), and pluggable free-tier schedule/gate/delay providers (OAG, AirLabs, AeroDataBox, Aviationstack) to cut schedule-provider usage from ~10–14 to ~3–4 calls/flight. See `DESIGN.docx` for full specs.

---

## Map & Data Attribution

- **Map Vector Tiles:** © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, © [CARTO](https://carto.com/attributions), and [OpenFreeMap](https://openfreemap.org/).
- **Flight & Radar Data:** [AirLabs](https://airlabs.co/) and [OpenSky Network](https://opensky-network.org/).

## License

Released under the [MIT License](LICENSE).
