# SkyPulse — Architecture, Design & System Structure

**Version:** `3.1.2` (`versionCode = 9`)  
**Platform:** Android (Kotlin `2.3.20`, Jetpack Compose BOM `2026.03.01`, Material 3, Gradle AGP `9.0.1`)  
**Target Hardware:** Android 14+ (`minSdk = 34`, `targetSdk = 36`, `arm64-v8a`), with enhanced Android 16/17 Live Updates & Samsung Now Bar support  
**Operating Cost:** **\$0/month** (100% free-tier APIs, open vector map tiles, and on-device ML Kit)

---

## 1. High-Level System Architecture

SkyPulse uses a **Unidirectional Data Flow (UDF) / MVVM** architecture with an **offline-first local backend**, hardware-encrypted secret storage, an adaptive background Live Update engine, and a single-Activity Jetpack Compose frontend anchored by one persistent GPU vector map surface.

```mermaid
flowchart TB
    subgraph Frontend["Frontend Layer (Jetpack Compose • 120 Hz)"]
        MA["MainActivity\n(Single Activity + Persistent Map Host + FloatingStatusBanner)"]
        FS["FlightsScreen\n(Boarding Card / Empty Arrow Cue)"]
        MS["MapScreen\n(Full-Screen HUD + Permanent Top Fade)"]
        PS["PassportScreen\n(Completed Stats + Logbook)"]
        AS["AppleSheetOverlay\n(Zero-Bounce Single-Spring Modal)"]
        ADD["AddFlightSheet\n(Live Search / Route / PDF / Manual)"]
        SET["SettingsScreen\n(Now Bar Diagnostics + App Updates + Preview)"]
        BAR["AppleLiquidGlassBottomBar\n(3-Tab Slide-to-Select + Search Pill)"]
        MAP["SkyPulseMapView\n(Persistent MapLibre 13.8.0 GPU Surface)"]
    end

    subgraph State["State & Coordination Layer"]
        VM["SkyPulseViewModel\n(StateFlows + 15s Clock Ticker)"]
        APP["SkyPulseApplication\n(DI Container + Auto-Scheduler Observer)"]
    end

    subgraph Domain["Domain & On-Device Processing Layer"]
        FC["FlightClock\n(UTC Epoch + IANA TZ State Machine)"]
        ARC["FlightArcGeometry\n(Hermite Splines + Bowed Great-Circle)"]
        FF["FlightFactory & LegacyMigration\n(Validation + v1→v2 Schema Upgrade)"]
        TS["TicketScanner & TicketTextExtractor\n(ML Kit Barcode BCBP + Multi-Page PDF OCR)"]
    end

    subgraph LocalBackend["Local Data & Security Backend"]
        REPO["FlightRepository\n(Mutex + Atomic Temp-Move JSON + Corrupt Backup)"]
        KS["KeystoreSecretStore\n(Android Keystore AES-256-GCM)"]
        AIR["AirportDirectory\n(7,913 Bundled Airports + IANA TZ)"]
        LAND["WorldLandDirectory\n(Natural Earth 110m Polygons — Preview/Fallback)"]
        UPD["AppUpdateManager\n(GitHub Releases OTA + SHA-256 + FileProvider)"]
    end

    subgraph LiveEngine["Background Live Tracking & Now Bar Engine"]
        SCH["FlightLiveScheduler + Boot Receiver\n(AlarmManager T−3h Wake + Reboot Sync)"]
        SVC["LiveFlightService\n(specialUse FGS + TelemetryPollPolicy)"]
        NOTI["LiveFlightNotificationManager\n(Notification.ProgressStyle + PROMOTED_ONGOING)"]
    end

    subgraph External["External $0 Cloud Backends"]
        AL["AirLabs API v9\n(Free 1,000 req/mo: Schedules, Gates, Live)"]
        OS["OpenSky Network ADS-B\n(Free Unlimited: Live GPS/Altitude/Speed)"]
        TILES["CARTO Dark Matter / OpenFreeMap Dark\n(Free Vector Map Tiles)"]
    end

    MA --> MAP
    MA --> FS & MS & PS & BAR & AS
    AS --> ADD & SET
    MA <--> VM
    VM --> REPO & TS & FF & UPD
    VM --> FC
    MAP --> ARC
    APP --> REPO & SCH
    SCH --> SVC
    SVC --> NOTI
    SVC --> REPO
    REPO --> KS
    FF --> AIR
    SVC & VM --> AL & OS
    MAP --> TILES
    MAP -. "Compose Preview Mode" .-> LAND
```

### Architectural Principles
1. **Single Source of Truth:** `FlightRepository.flights` (`StateFlow<List<Flight>>`) combined with a 15-second UTC clock ticker (`FlightClock.resolve`) and any live simulation override drives every screen, map arc, passport stat, and Live Update notification.
2. **Offline-First Resilience:** Flights, 7,913 airports, boarding pass scanning (ML Kit), and real-time countdown/progress interpolation all work with zero network connectivity. Network telemetry enriches flights opportunistically without blocking UI state.
3. **Zero-Cost Sustainability:** Every external dependency (AirLabs free tier, OpenSky anonymous ADS-B, CARTO Dark Matter, OpenFreeMap Dark) requires \$0 and no payment card.
4. **Hardware-Matched Efficiency:** Strictly compiled for `arm64-v8a` and English resources, keeping the R8-minified APK lean while driving 120 Hz spring physics without unnecessary recompositions.

---

## 2. Project & Package Structure

```text
SkyPulse/
├── app/
│   ├── build.gradle.kts                   # AGP 9.0.1, minSdk 34 / targetSdk 36, arm64-v8a, R8, GitHub repo BuildConfig
│   ├── proguard-rules.pro                 # Keep rules for Kotlinx Serialization, ML Kit, MapLibre
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml        # Permissions (incl. REQUEST_INSTALL_PACKAGES), singleTop MainActivity, specialUse FGS, BOOT_COMPLETED, FileProvider
│       │   ├── assets/
│       │   │   ├── airports.json          # 7,913 worldwide airports (IATA, ICAO, lat/lon, country, IANA TZ)
│       │   │   └── world_land.json        # Natural Earth 110m coastlines (119 polygons, 55 KB)
│       │   ├── res/
│       │   │   ├── drawable/              # iOS 27 Liquid Glass adaptive icon, monochrome icon & notification icons
│       │   │   ├── mipmap-*/              # Adaptive launcher icon entries
│       │   │   ├── values/                # strings.xml, Theme.SkyPulse (pure black splash/window)
│       │   │   └── xml/                   # Allow-list backup_rules.xml, data_extraction_rules.xml & update_file_paths.xml
│       │   └── kotlin/com/skypulse/flighttracker/
│       │       ├── SkyPulseApplication.kt # App-scoped singletons, one-time Keystore seed, T−3h auto-sync
│       │       ├── MainActivity.kt        # Persistent MapLibre host, tab transitions, Liquid Glass bottom bar
│       │       ├── model/
│       │       │   ├── FlightModels.kt    # @Serializable Flight, Airport, AppSettings, PassportStats, Enums
│       │       │   └── FlightClock.kt     # Deterministic UTC epoch + IANA TZ phase & progress resolver
│       │       ├── data/
│       │       │   ├── AirportDirectory.kt        # Lazy JSON airport loader & O(1) IATA lookup + autocomplete
│       │       │   ├── WorldLandDirectory.kt      # Offline vector landmass loader for preview/fallback
│       │       │   ├── FlightArcGeometry.kt       # C1-continuous Cubic Hermite spline through live GPS fix, bowed great-circle fallback & bearing
│       │       │   ├── AppUpdateManager.kt        # GitHub Releases OTA check, streaming APK download, SHA-256 verify & FileProvider install
│       │       │   ├── FlightFactory.kt           # Safe Flight construction, haversine distance, TZ formatting
│       │       │   ├── LegacyMigration.kt         # Automatic v1 string-date → v2 UTC epoch migration
│       │       │   ├── SecretStore.kt             # Android Keystore AES-256-GCM encrypted key persistence
│       │       │   ├── FlightRepository.kt        # Mutex-guarded atomic JSON persistence & corrupt quarantine
│       │       │   ├── FlightTelemetryService.kt  # AirLabs v9 + OpenSky ADS-B client, search, 429 backoff
│       │       │   └── DemoFlights.kt             # Debug/preview sample flights (never auto-seeded in Release)
│       │       ├── live/
│       │       │   ├── FlightLiveScheduler.kt         # AlarmManager T−3h trigger + BOOT_COMPLETED receiver
│       │       │   ├── LiveFlightService.kt           # specialUse foreground service + TelemetryPollPolicy
│       │       │   └── LiveFlightNotificationManager.kt # Android 16/17 ProgressStyle & Now Bar diagnostics
│       │       ├── ticket/
│       │       │   ├── TicketScanner.kt           # Camera/Gallery/PDF (up to 3 pages) ML Kit runner
│       │       │   └── TicketTextExtractor.kt     # IATA BCBP parser (Dec→Jan rollover) + OCR stopword filter
│       │       └── ui/
│       │           ├── SkyPulseViewModel.kt       # UDF ViewModel: flights, search, scan, radar, banners
│       │           ├── SkyPulsePreviews.kt        # @Preview suite for Galaxy Ultra dimensions (412×915 dp)
│       │           ├── theme/
│       │           │   ├── Color.kt               # Pure obsidian palette + semi-transparent Liquid Glass tokens
│       │           │   ├── Motion.kt              # 120 Hz spring specs + Modifier.bouncyPress
│       │           │   └── Theme.kt               # Dark-only MaterialTheme wired to obsidian surfaces
│       │           ├── components/
│       │           │   ├── SkyPulseMapView.kt     # Persistent MapLibre Native view + GeoJSON arcs + icons
│       │           │   ├── WorldRouteMapCanvas.kt # 1:1 conformal Web Mercator canvas (Compose Preview fallback)
│       │           │   ├── AppleSheet.kt          # Custom zero-bounce iOS sheet + single-authority nested scroll
│       │           │   └── AddFlightSheet.kt      # Flighty-style live search, route lookup, PDF scan & manual
│       │           └── screens/
│       │               ├── FlightsScreen.kt       # Active boarding card / clean empty banner + organic arrow
│       │               ├── MapScreen.kt           # Full-screen map HUD + permanent top fade + route filter
│       │               ├── PassportScreen.kt      # Completed-only lifetime stats, airport stamps & logbook
│       │               └── SettingsScreen.kt      # Now Bar diagnostics, scroll fades & Live Preview/Testing
│       └── test/kotlin/com/skypulse/flighttracker/
│           └── SkyPulseUnitTests.kt               # 31 deterministic JUnit + Coroutines unit tests
├── LICENSE                                # MIT License
├── gradle/libs.versions.toml              # Centralized dependency catalog
├── CHANGELOG.md                           # Chronological change & context log
├── DESIGN.md                              # This architecture & design reference
└── README.md                              # Setup, Now Bar guide & build instructions
```

---

## 3. Frontend Architecture (Jetpack Compose & Visual Design)

### 3.1 Single-Activity Layout & Persistent Vector Map
Earlier prototypes attempted to morph a map between `FlightsScreen` and `MapScreen` using `SharedTransitionLayout`, which caused boarding-card clipping and transient HUD disappearance during rapid tab switches.

SkyPulse v2.x adopts the **persistent base-layer architecture** (matching Flighty):
- **`MainActivity`** mounts a single `SkyPulseMapView` underneath the entire screen stack whenever the active tab is `Flights` or `Map`.
- On **Flights**, the map camera frames the selected flight in the upper viewport while a vertical obsidian gradient dissolves seamlessly into the pure `#000000` canvas behind the boarding card.
- On **Map**, the camera smoothly animates to fit all routes (or active route) across the full screen with pinch, drag, and 3D tilt gestures enabled, while a permanent Samsung-style black gradient protects the top status bar.
- On **Passport**, the pure `#000000` logbook fades smoothly over the stack without destroying or reloading MapLibre GL textures.

### 3.2 Visual Design Tokens (`ui/theme/Color.kt`)
Built for OLED contrast, zero visual clutter, and subtle depth:

| Token | Value | Role |
| :--- | :--- | :--- |
| `OledBlack` | `#000000` | Primary OLED background canvas & fade scrim endpoints |
| `CardGlassDark` | `#121214` | Primary obsidian cards (boarding card, settings groups, empty state) |
| `CardGlassElevated` | `#1C1C1F` | Nested surfaces, badges, icon circles, secondary buttons |
| `CardBorderSubtle` | `#28282D` | 1 dp hairline borders separating obsidian layers |
| `GateBadgeAmber` | `#F5B700` | High-contrast amber gate pill (`↗ B36`) with `#0A0A0C` ink |
| `CyanRadar` / `EmeraldPulse` / `VioletApproach` | `#38BDF8` / `#22C55E` / `#A78BFA` | Flight progress gradient, active status pills, live Now Bar dot |
| `GlassPillFillTop` / `GlassPillFillBottom` | `#1F2026` @ 74% / `#121318` @ 68% | Semi-transparent Apple Liquid Glass pill vertical specular fill |
| `GlassPillBorder` / `GlassPillBorderBottom` | `#FFFFFF` @ 22% / `#FFFFFF` @ 7% | Glass specular rim gradient (brighter top catch-light) |
| `GlassPillLensBorder` | `#FFFFFF` @ 30% | Active/scrubbing lens capsule highlight inside bottom bar |

All flight times, durations, distances, and countdowns use **OpenType tabular numerals** (`fontFeatureSettings = "tnum"`) so ticking numbers never jitter horizontally.

### 3.3 Motion & Gesture Architecture (`Motion.kt`, `AppleSheet.kt`, `MainActivity.kt`)
- **120 Hz Spring Physics (`SkyPulseMotion`):** Replaces rigid linear tweens with critically/under-damped spring specs (`spatialSpring`, `gentleSpring`, `snappySpring`, `effectSpring`) plus a `Modifier.bouncyPress` micro-interaction (`0.94f–0.96f` press scale).
- **iOS 26/27 Slide-to-Select Bottom Pill (`AppleLiquidGlassBottomBar`):**
  - Left pill houses `Flights`, `Map`, and `Passport` with optically centered icons and `includeFontPadding = false` typography.
  - Horizontal drag gestures use `pointerInput(slotWidthPx)` paired with `rememberUpdatedState(currentTab)` so scrubbing across tabs never cancels the gesture pointer stream.
  - While dragging, the active Liquid Glass lens slides continuously with finger position, scales slightly (`1.06f` magnification), and triggers `HapticFeedbackType.TextHandleMove` when crossing tab boundaries.
  - Right circular **Search (`🔍`)** pill sits detached beside the tab bar with matching semi-transparent specular glass styling.
- **Custom Zero-Bounce `AppleSheetOverlay` (`AppleSheet.kt`):**
  - Material 3's `ModalBottomSheet` caused a two-stage top-edge stall and an infinite scroll-down bounce loop.
  - `AppleSheetOverlay` replaces it with a single-authority `NestedScrollConnection` (only dragging the sheet when inner scrollable content is at `scrollOffset == 0`), a subtle background scale-down (`0.948f`) + dimming scrim, and calibrated silky springs (`dampingRatio = 0.90f, stiffness = 235f` open; `stiffness = 340f` dismiss).

### 3.4 Screen Breakdown
- **`FlightsScreen` & `FloatingStatusBanner`:**
  - *Populated state:* Permanent top status-bar fade gradient (matching `MapScreen`), `SkyPulse` title + device subtitle with Settings Gear aligned to the exact vertical center of `SkyPulse` (`hasAvailableUpdate` badge dot), interactive `ActiveFlightBoardingCard` (amber gate pill, origin/destination local times, **2×4 flight details grid** including **Boarding Time** via `boardingTimeOverride` or derived `effectiveDeparture - 45m`, animated progress gradient, inbound/PNR row, `"Live tracking starts 3h before departure"` status + `Refresh` button), and horizontal trip carousel.
  - *Empty state (Release default):* Single `EmptyFlightsGuidanceBanner` card. When no AirLabs key is configured, displays two concise items (1. add a free `airlabs.co` key in Settings, 2. tap Search to add a flight) paired with an up-right curved arrow toward the Settings gear and a down-right curved arrow toward the Search pill. When a key is present, shows only the Search guidance and bottom arrow.
  - *Top Floating Liquid Glass Status Banner (`FloatingStatusBanner` in `MainActivity`):* Displays transient notices, Undo delete actions, and a one-tap `"UPDATE"` action that opens Settings when a new OTA version is detected.
- **`MapScreen` & `SkyPulseMapView`:**
  - Full-screen interactive `SkyPulseMapView` (CARTO Dark Matter vector tiles, date-line-safe GeoJSON arcs, custom crisp plane & IATA pin bitmaps).
  - Route arcs are generated by `FlightArcGeometry.buildRouteArc(flight)` (C1-continuous Cubic Hermite spline anchored at `(liveLat, liveLon)` with conservative 92% dead-reckoning along the outgoing spline between polls; bowed great-circle otherwise) and pushed to MapLibre GeoJSON layers (`SRC_FLOWN`, `SRC_REMAINING`, `SRC_PLANES`, `SRC_AIRPORTS`).
  - *Smooth A → B Animation:* `SkyPulseMapView` tracks the last rendered `(pos, bearing)` per flight and animates position (date-line-safe), shortest-angle bearing, and attached `flown`/`remaining` Hermite trails smoothly over 750–1500 ms (16 ms frame-throttled) whenever a live update or progress jump occurs.
  - Always-on Samsung-style top vertical black fade (`statusBarsPadding() + 26.dp`) ensuring status bar legibility over bright labels/oceans at all times.
  - Floating semi-transparent Liquid Glass header card, `All / Active` route filter chip, and `Recenter` button.
- **`PassportScreen`:**
  - Computes lifetime distance, flight hours, countries visited, and airport stamps strictly from **completed (`isPast`) flights** so upcoming trips never inflate stats.
  - Includes delete confirmation dialog + repeatable Undo banner.
- **`SettingsScreen` (presented in `AppleSheetOverlay`):**
  - Compact, grouped layout with smooth top & bottom vertical scroll fade overlays and dynamic `Build.MODEL` / Android version subtitle:
    1. **API & Updates:** Masked AirLabs API key entry (Keystore AES-256-GCM) with `airlabs.co` link & Monthly Quota meter, plus GitHub Releases **App Updates** card.
    2. **Live Tracking & Notifications:** Cross-device (Android 14–17) permissions, API 36+ Promoted Live Updates, Exact Alarm (`canScheduleExactAlarms()`), Battery Unrestricted shortcut, and `Auto Live Updates (3h Before)` toggle.
    3. **Samsung One UI (Now Bar):** Shown conditionally on Samsung devices (`Build.MANUFACTURER == "samsung"`), using `canPostPromoted` as ground truth to avoid false-negatives across One UI variants.
    4. **Preferences & Live Preview:** `Metric Units (km)` toggle and compact `Now Bar / Live Test`, `Sim Live`, `Load Sample Flights` controls.
- **`AddFlightSheet` (presented in `AppleSheetOverlay`):**
  - Unified Flighty-inspired entry: live AirLabs lookup by **Flight Number** (contiguous `Today..+7d` date chips) or **Route + Date** (contiguous `Today..+7d` chips + full Material 3 `DatePickerDialog` for any booked date) with 1-tap add, **Return Flight** shortcut, offline **Scan Boarding Pass / PDF**, and **Manual Entry** with live 7,913-airport autocomplete.

---

## 4. Backend, Data, Security & Telemetry Layer

SkyPulse has no paid proprietary cloud server — its "backend" consists of a **hardened on-device data/domain engine** coupled directly to **free public aviation & map endpoints**.

### 4.1 Domain & Time-Zone Engine (`FlightModels.kt`, `FlightClock.kt`)
- Every flight stores real **UTC epoch milliseconds** (`departureEpochMs`, `arrivalEpochMs`, `delayMinutes`, optional `boardingTimeOverride`, and optional `live: LiveFix?`) alongside origin & destination **IANA time zones** (`ZoneId`, e.g., `Asia/Kolkata`, `Asia/Singapore`).
- `FlightClock.resolve(f, nowMs, simProgress)` is a pure, deterministic function that:
  1. Transitions flight lifecycle automatically: `SCHEDULED → BOARDING → DEPARTED → IN_FLIGHT → APPROACH → LANDED` (while respecting `CANCELLED`).
  2. Uses conservative **92% time pacing** (`timeProgress`, capped at `98%` until arrival) ticked every 15 seconds by `SkyPulseViewModel.clockTicker` with zero API calls, so real GPS fixes advance the aircraft forward along the arc rather than snapping backward.
  3. When a `LiveFix` is present, anchors at `(liveLat, liveLon)` and dead-reckons smoothly forward along the remaining Hermite spline (`liveAdvanceFraction` at 92% of remaining schedule), while `LIVE_FIX_MAX_AGE_MS = 15 minutes` governs live altitude/speed freshness.
  4. Formats local departure/arrival clocks accurately in each airport's respective IANA time zone (DST-safe).
- **`LegacyMigration.kt`** automatically upgrades any legacy v1 string-based flights to v2 UTC epoch records on startup.

### 4.2 Local Persistence & Concurrency (`FlightRepository.kt`)
- Persists flights (`skypulse_flights_v2.json`) and non-secret preferences (`skypulse_settings_v2.json`) in `context.filesDir` using `kotlinx.serialization.json`.
- **Thread & Crash Safety:** All reads/writes are serialized via a `kotlinx.coroutines.sync.Mutex` on `Dispatchers.IO`. Writes serialize to a `.tmp` file first and atomically replace the target file (`Files.move` with `ATOMIC_MOVE` fallback) to prevent half-written JSON on sudden power loss.
- **Corruption Quarantine:** If a file fails JSON deserialization, it is moved aside to `*.corrupt.bak` rather than crashing the app or silently destroying evidence.
- **Release vs. Debug Seeding:** Controlled by `seedDemoOnFirstLaunch = BuildConfig.DEBUG`. Release builds write an empty `[]` on first launch and **never** re-seed demo flights if the user deletes all flights.

### 4.3 Security & Secret Management (`SecretStore.kt`, Backup XMLs)
- The optional AirLabs free API key is **never** stored in plaintext SharedPreferences or JSON.
- `KeystoreSecretStore` generates a hardware-backed AES-256-GCM key (`skypulse_secret_aes_key`) inside `AndroidKeyStore`, encrypts the API key with a fresh 12-byte random IV per write, and stores `[IV || Ciphertext]` in `skypulse_key_v1.bin`.
- **Public-Safe Release Build:** `app/build.gradle.kts` uses a single `release` build type with `BuildConfig.DEFAULT_AIRLABS_API_KEY = ""` (no personal key is ever baked into APK bytecode) and `BuildConfig.GITHUB_REPO` derived from the git remote. Users enter their own free AirLabs key in Settings, persisted encrypted in `KeystoreSecretStore` across updates.
- **Allow-List Cloud Backup Rules:** Both `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` use strict allow-listing (`<include domain="file" path="skypulse_flights_v2.json" />`), automatically excluding encrypted keys and device-specific settings from Android Auto Backup and device-to-device transfers.

### 4.4 Telemetry & Free-Tier Networking (`FlightTelemetryService.kt`)
- Built on **OkHttp 4.12** with explicit connect/read timeouts and resilient JSON parsing (`ignoreUnknownKeys = true`).
- **Two-Tier Zero-Dollar Strategy:**
  1. **AirLabs REST API v9** (1,000 free requests/month): Used for live flight search (`/schedules`, `/flight`), gate/terminal assignments, real-time status/delays, and ETA updates.
  2. **OpenSky Network ADS-B** (`/api/states/all`, \$0 unlimited anonymous): Automatic silent fallback when AirLabs has no key, fails, or hits quota — and also used via `syncAirbornePositionFree(flight)` for zero-credit live GPS/altitude/ground-speed refreshes during cruise.
- **HTTP 429 Backoff:** Detects rate limits (`429`) and records an exponential cooldown timestamp so background loops never hammer either endpoint.

### 4.5 On-Device Ticket & PDF Pipeline (`TicketScanner.kt`, `TicketTextExtractor.kt`)
- **Zero cloud uploads:** All parsing happens locally via Google ML Kit Barcode Scanning (`17.3.0`) and Text Recognition (`16.0.1`).
- **IATA BCBP Barcode Parsing:** Extracts passenger name, PNR, origin/destination IATA, airline, flight number, Julian day-of-year (with **December → January rollover** logic), and seat number.
- **Multi-Page PDF & High-MP Photo Hardening:**
  - Renders up to **3 PDF pages** via `PdfRenderer` with uniform aspect-ratio scaling.
  - Downsamples high-megapixel camera photos (e.g., 200 MP S26 Ultra shots) to max **2,400 px** before ML Kit inference to prevent OOM.
  - Filters OCR noise against aviation stopwords before matching IATA/flight regexes, and extracts boarding time (`boardingTime` in `ParsedTicketResult` → `boardingTimeOverride` on `Flight`).
  - Always closes ML Kit clients and calls `bitmap.recycle()` inside `finally` blocks.

### 4.6 GitHub Releases OTA Updater (`AppUpdateManager.kt`)
- Queries `https://api.github.com/repos/<owner>/<repo>/releases/latest`, compares semver tags (and optional `versionCode` metadata in release notes), locates the `.apk` asset, streams the download with progress, verifies SHA-256 when provided, checks `REQUEST_INSTALL_PACKAGES`, and launches Android's package installer via `FileProvider` (`res/xml/update_file_paths.xml`).

---

## 5. Background Live Tracking & Samsung Now Bar Pipeline

```mermaid
sequenceDiagram
    autonumber
    participant User as User / Search Sheet
    participant Repo as FlightRepository
    participant App as SkyPulseApplication
    participant Sched as FlightLiveScheduler
    participant Recv as LiveFlightTriggerReceiver
    participant Svc as LiveFlightService (specialUse FGS)
    participant Net as AirLabs / OpenSky
    participant OS as Samsung One UI 9.0 Now Bar

    User->>Repo: Add upcoming flight (e.g. T−14h)
    Repo-->>App: Emit updated flights StateFlow
    App->>Sched: syncSchedule(flights, settings)
    Sched->>OS: AlarmManager.setAndAllowWhileIdle(T − 3h)
    Note over Sched,OS: Survives reboot via BOOT_COMPLETED receiver

    OS-->>Recv: Alarm fires at T − 3h
    Recv->>Svc: startForegroundService(ACTION_START, flightId)
    Svc->>OS: startForeground(7701, ProgressStyle + PROMOTED_ONGOING)
    OS-->>User: Now Bar pill + Lock Screen Live Update appears

    loop Every 30 seconds while active
        Svc->>Svc: FlightClock.resolve() (local countdown & progress)
        Svc->>OS: Update Notification.ProgressStyle
        alt AirLabs cadence due (30m / 15m / 60m)
            Svc->>Net: AirLabs /flight (gates, delays, ETA)
            Net-->>Repo: Persist updated telemetry
        else Airborne & OpenSky cadence due (10m)
            Svc->>Net: OpenSky ADS-B (0 credits: GPS/alt/speed)
            Net-->>Repo: Persist live position
        end
    end

    Note over Svc: 30 min after LANDED (or onTimeout)
    Svc->>OS: stopForeground() & stopSelf()
```

### Android 16/17 Promoted Ongoing (`Notification.ProgressStyle`) Compliance
`LiveFlightNotificationManager` constructs notifications strictly adhering to Android 16/17 Live Updates and Samsung One UI 9.0 Now Bar requirements:
- **Foreground Service Type:** `specialUse` with declared `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` (supports long-haul flights exceeding 6 hours) and graceful `onTimeout()` shutdown.
- **Required Notification Characteristics:**
  - `Notification.ProgressStyle` with multi-segment progress bar (departure → cruise → approach) and custom airplane tracker icon.
  - `android.requestPromotedOngoing = true` bundle extra + `POST_PROMOTED_NOTIFICATIONS` manifest permission.
  - `setOngoing(true)`, `setOnlyAlertOnce(true)`, `setCategory(Notification.CATEGORY_TRANSPORT)`.
  - Proper timestamp anchor (`setWhen(...)`, `setShowWhen(true)`), concise `shortCriticalText` (e.g., `"4h 27m"` / `"Gate B38"`), and matte-black app badge `largeIcon`.
  - Validated at runtime via `notification.hasPromotableCharacteristics()`.
- **Quota-Smart `TelemetryPollPolicy.cadenceFor`:** Dynamically chooses intervals by flight phase so a full international flight consumes only ~10–14 AirLabs calls (~1% of the 1,000/month free budget).

---

## 6. Build Hardening, Performance & Verification

### 6.1 Build Configuration (`app/build.gradle.kts`)
- **SDK Levels:** `compileSdk = 36`, `minSdk = 34` (Android 14+), `targetSdk = 36`. `Notification.ProgressStyle` and `canPostPromotedNotifications()` are guarded behind `Build.VERSION.SDK_INT >= 36`, falling back gracefully to standard ongoing `Notification.Builder.setProgress(...)` on Android 14–15.
- **ABI & Resource Trimming:** `abiFilters += "arm64-v8a"` and `localeFilters += "en"` strip all 32-bit ARM (`armeabi-v7a`) and emulator (`x86`, `x86_64`) native `.so` libraries from MapLibre and ML Kit.
- **R8 Minification & Shrink:** Enabled in `release` (`isMinifyEnabled = true`, `isShrinkResources = true`) with explicit keep rules in `app/proguard-rules.pro` for:
  - `kotlinx.serialization` generated `$$serializer` classes and companions.
  - ML Kit (`com.google.mlkit.**`) & Firebase `ComponentRegistrar` constructors (preventing R8 from stripping `VisionCommonRegistrar.<init>()`).
  - MapLibre Native JNI callbacks (`org.maplibre.android.**`).

### 6.2 Automated & Hardware Verification
- **Unit Test Suite (`SkyPulseUnitTests.kt` — 31 tests):**
  - Bundled 7,913-airport asset loading & Mercator coastline integrity
  - International Date Line unwrapping (`±180°`)
  - IATA BCBP December → January rollover, OCR stopword filtering & boarding time extraction/derivation
  - `FlightClock` conservative 92% pacing, dead-reckoning & stale live-fix expiry
  - `FlightArcGeometry` C1-continuous Hermite splines, dead-reckoning advance, date-line-safe interpolation & shortest-angle bearing helpers
  - `AppUpdateManager` GitHub Releases semver comparison, asset parsing & SHA-256 verification
  - AirLabs monthly quota parsing, persistence & UTC month rollover reset
  - `LiveFlightNotificationManager` signature & API-level support checks
  - Repository Release empty first-launch, empty-list persistence, corrupt-file backup, concurrent mutations + undo
  - Keystore secret isolation & one-time `BuildConfig` seeding
  - Completed-only Passport statistics
  - Mocked AirLabs & OpenSky telemetry parsing + HTTP 429 cooldown backoff
  - `FlightLiveScheduler.computeNextTrigger` (T−3h scheduling, skip past/cancelled/disabled)
  - `TelemetryPollPolicy.cadenceFor` (phase-based AirLabs/OpenSky intervals & auto-stop)
- **Static Analysis:** `lintDebug` and `lintVitalRelease` with `abortOnError = true` (0 errors).
- **Device Verification:** Tested directly on Galaxy S26 Ultra (`SM-S948B`, Android 17 / One UI 9.0, 120 Hz) validating release APK startup, MapLibre tile rendering, Now Bar `PROMOTED_ONGOING` flags, and UI visual fidelity.
