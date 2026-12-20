# SkyPulse Changelog

Every change to the project is logged here with the reason (context) behind it.
Newest entries are at the top. Format: **what changed** — *why*.

## Project context

- Android app (Kotlin, Jetpack Compose) that tracks flights, renders them on a GPU-accelerated vector world map with real frosted glass (`Haze`), scans boarding passes/e-tickets offline (ML Kit barcode + OCR), imports CSV/Calendar/Share Sheet itineraries on-device, and pins live progress via Android Live Updates (`Notification.ProgressStyle` on API 36+, with Samsung One UI Now Bar as a conditional OEM enhancement).
- **Target devices:** Android 14+ (`minSdk = 34`, `arm64-v8a` only; 32-bit ARM and x86/x86_64 emulator binaries stripped) with hardware-adaptive `WindowInsets.getRoundedCorner()` display geometry and optional Samsung One UI Now Bar support on Samsung devices.
- **Cost rule ($0):** 100% free data sources only — keyless Layers 1–3 aviation stack (`adsb.lol`, `adsb.fi`, `OpenSky Network` ADS-B; `ADSBdb`, `adsb.lol` Routeset, `HexDB.io` route/aircraft metadata; `NOAA / FAA AviationWeather.gov` METAR weather) plus optional AirLabs free tier (1,000 req/month) for schedules, gates, and delays. Paid-only and cleartext-HTTP providers are excluded.
- **Build note:** Requires JDK 21 (`JAVA_HOME`). `gradlew.bat` auto-detects `%LOCALAPPDATA%\Programs\temurin-21` or Android Studio JBR if `JAVA_HOME` is unset.

---

## [4.2.2] – 2026-12-21

### In-App Updater Signing Key Pre-Check & Gmail / Airline Auto-Calendar Import Upgrade
- **Signing-certificate pre-check before launching the system installer** (`AppUpdateManager.kt`, `SkyPulseViewModel.kt`, `SkyPulseUnitTests.kt`) — *compares the installed package's SHA-256 signing certificate against the downloaded release APK (`GET_SIGNING_CERTIFICATES`) before presenting "Install Update", catching mismatches (such as upgrading from an older debug-signed build to a release-signed build) with a clear actionable message instead of Android's generic "App not installed" failure.*
- **Expanded Gmail & airline auto-calendar flight parsing (United, Delta, AA, etc.)** (`CalendarFlightScanner.kt`, `SkyPulseUnitTests.kt`) — *upgraded `CalendarFlightScanner.parseCalendarEvent()` to recognize arrow-free calendar events automatically created by Gmail or airline "Add to Calendar" exports (e.g., `"Flight to San Francisco (UA 1234)"`, `From: Chicago (ORD) / To: Newark (EWR)`, `"Departure: Denver (DEN) / Arrival: San Francisco (SFO)"`, and `"Confirmation number / Confirmation code"`) while keeping non-flight meetings strictly filtered out.*

---

## [4.2.1] – 2026-12-21

### Calm Dark-Mode Palette, Decluttered Boarding Card, Scrolling Aircraft Marquee & Simplified AirLabs Onboarding
- **Softened Dark-Mode Signal Palette** (`Color.kt`) — *tuned dark-mode accents and primary text to reduce OLED eye strain while keeping the lighter green and blue aviation highlights (`EmeraldPulse` → `#64D29A`, `EmeraldDim` → `#13261D`, `CyanRadar` → `#66B2FF`, `CyanDim` → `#132438`, `AmberDelay` → `#E0B84D`, `VioletApproach` → `#A78BFA`, `RoseAlert` → `#E56A61`, `TextPrimary` → `#ECECF1`). Light Mode unchanged.*
- **Decluttered `ActiveFlightBoardingCard` & Marquee Aircraft Slot** (`FlightsScreen.kt`, `FlightModels.kt`, `SkyPulseUnitTests.kt`) — *removed the duplicate top amber gate badge (`↗ B36`), removed the aircraft model from the header subtitle so only the airline name shows, replaced the 3-color progress bar gradient with a single status-aware fill (lighter green on time, amber boarding, rose delayed/cancelled), kept sunny/cloudy weather icons monochrome, added `formatTerminalShort(raw)` (`Terminal 5` → `T5`, `Terminal 8` → `T8`, `Term. 2a` → `T2A`, etc.) with unit tests, added `6.dp` grid column spacing, and enabled `Modifier.basicMarquee()` on the `AIRCRAFT` slot so long aircraft names scroll cleanly instead of truncating.*
- **Simplified AirLabs Onboarding UX & Preview Support** (`AirLabsOnboardingSheet.kt`, `AppleSheet.kt`, `SkyPulsePreviews.kt`) — *added one-tap clipboard UUID API key detection on sheet open and `ON_RESUME` (`AirLabsClipboardDetectedBanner`, never auto-submitting without user confirmation), **Open in Browser** shortcuts on both the main form and WebView fallback bar for smoother password-manager & human-check flows, **Open Email App** on the confirmation step, and `colors.inverseOnSurface` button text contrast on emerald buttons across Dark & Light modes. Also enabled `LocalInspectionMode` initial sheet offset `0f` in `AppleSheetOverlay` and added Dark, Light, and Clipboard Banner `@Preview` renders for `AirLabsOnboardingSheet`.*

---

## [4.2.0] – 2026-12-20

### Keyless Layers 1–3 Aviation Stack, Hardware-Adaptive Corners, Cold-Start Takeoff Animation, Attributions, Security Hardening & Dual Distribution Flavors
- **Keyless Layer 1 Live Airborne ADS-B Chain & Offline IATA→ICAO Directory** (`assets/airlines.json`, `AirlineDirectory.kt`, `FlightTelemetryService.kt`, `FlightClock.kt`, `LiveFlightService.kt`, `SkyPulseApplication.kt`) — *bundled 778 active global/regional IATA→ICAO airline mappings (`23.4 KB` + built-in top-80 fallback and airport ICAO lookup) and refactored `FlightTelemetryService` into injectable modular interfaces (`HttpFetcher`/`OkHttpFetcher`, `LiveAdsBProvider`: `AdsbLolProvider` → `AdsbFiProvider` ≤ 1 req/s → `OpenSkyAdsBProvider`) with per-provider HTTP 429 cooldowns. Added autonomous phase & ETA detection in `FlightClock` (`altitudeFeet > 0 && !onGround` → `IN_FLIGHT`/`APPROACH`, live ground-speed ETA via `computeLiveRemainingMinutes`, `isNearDestination` + `onGround` → `LANDED`) and routed airborne live/manual refreshes through Layer 1 keyless ADS-B so optional AirLabs quota is preserved strictly for search, gates, delays, and baggage (~3–4 req/flight instead of ~10–14).*
- **Keyless Layer 2 Route Auto-Fill & Aircraft Metadata Enrichment** (`FlightModels.kt`, `FlightTelemetryService.kt`, `FlightRepository.kt`, `SkyPulseViewModel.kt`, `AddFlightSheet.kt`, `FlightsScreen.kt`) — *implemented `MetadataProvider` failover (`AdsbDbMetadataProvider` → `AdsbLolRoutesetProvider` → `HexDbMetadataProvider`) and backwards-compatible nullable aircraft fields on `Flight` & `LiveFix` (`aircraftRegistration`, `aircraftManufacturer`, `aircraftOperator`, `aircraftPhotoUrl`, `icao24Hex`, `displayAircraftLabel`, `mergeAircraftMetadata`). Users without an AirLabs key can now auto-fill routes from a typed flight number in `AddFlightSheet` (noting times & gates require manual entry or AirLabs), and `ActiveFlightBoardingCard` subtly displays enriched aircraft type/registration.*
- **Keyless Layer 3 Worldwide Airport METAR Weather** (`FlightModels.kt`, `FlightTelemetryService.kt`, `SkyPulseViewModel.kt`, `FlightsScreen.kt`) — *implemented `WeatherProvider` (`AviationWeatherProvider` querying `NOAA / FAA AviationWeather.gov` `/api/data/metar` with `User-Agent: SkyPulse/4.2.0 (Android)` and a 25-minute in-memory cache), exposed `airportWeather: StateFlow<Map<String, AirportWeather>>` auto-fetched for the active flight's origin & destination, and rendered compact metric/imperial `AirportWeatherBadge` chips on `ActiveFlightBoardingCard`.*
- **Hardware-Adaptive Display Corner Radii Across All Android 14+ Phones** (`SkyPulseUiKit.kt`, `AppleSheet.kt`, `MainActivity.kt`, `FlightsScreen.kt`, `MapScreen.kt`, `SettingsScreen.kt`) — *added `DisplayCornerRadii`, pure unit-testable `computeAdaptiveDisplayCornerRadii(...)`, `LocalDisplayCornerRadii`, and API 31+ `ProvideDisplayCornerRadii` reading physical screen radii via `WindowInsets.getRoundedCorner()` so sheets, cards, viewport clips, and bottom floating bars adapt concentrically from sharp-cornered devices to high-radius flagships without bezel clipping.*
- **Upgraded 1,020 ms 120 Hz Canvas Cold-Start Takeoff Animation & Isolated Vector Motion** (`ColdStartLaunchOverlay.kt`, `ColdStartAnimationGuard.kt`, `MainActivity.kt`, `FlightsScreen.kt`) — *built a pure Jetpack Compose `Canvas` Bezier takeoff contrail sequence (`PathMeasure` Cyan `#38BDF8` → Emerald `#22C55E` contrail, subtle banking, origin radar pulse rings, `SkyPulseMotion.gentleSpring()` wordmark, seamless SplashScreen handoff & dissolve; strictly one-shot and respecting `ANIMATOR_DURATION_SCALE == 0f`), plus zero-parent-recomposition `EmptyFlightArcBeacon` and `InFlightRadarPingIndicator` micro-animations.*
- **Visible Map & Data Attributions** (`SkyPulseMapView.kt`, `MapScreen.kt`, `AttributionsSheet.kt`, `SettingsScreen.kt`) — *added `MapTileSource` reporting and an always-visible frosted attribution chip on `MapScreen` (`© OSM · CARTO` / `© OSM · OpenFreeMap`) that opens `AttributionsSheet` (also reachable via **Settings → About & Attributions → Data Sources & Attributions**) with clickable credits & licenses for OpenStreetMap (ODbL 1.0), CARTO, OpenFreeMap/OpenMapTiles, ADSB.lol (ODbL 1.0), adsb.fi, OpenSky Network, ADSBdb, HexDB.io, NOAA/FAA AviationWeather.gov, AirLabs, and bundled Natural Earth / OpenFlights / standing-data, plus a non-navigation disclaimer.*
- **WebView Session Hygiene & HTTPS-Only Transport Hardening** (`AirLabsOnboardingSheet.kt`, `app/src/main/res/xml/network_security_config.xml`, `app/src/main/AndroidManifest.xml`) — *extracted unit-testable `AirLabsWebViewCleaner` + `purgeAirLabsWebViewSession()` purging `CookieManager` (+ flush), `WebStorage`, cache, history, and form data immediately on `AuthStep.SUCCESS`, sheet dismiss, and `DisposableEffect` dispose; enforced `<base-config cleartextTrafficPermitted="false" />` globally.*
- **Dual `github` / `play` Distribution Flavors, 16 KB Alignment, Obtainium & Privacy Policy** (`app/build.gradle.kts`, `app/src/play/AndroidManifest.xml`, `AppUpdateManager.kt`, `app/proguard-rules.pro`, `docs/obtainium/com.skypulse.flighttracker.json`, `PRIVACY_POLICY.md`) — *bumped unified version to `4.2.0` (`versionCode = 15`), added `distribution` flavors (`github`: `ENABLE_IN_APP_UPDATER = true`, Configuration-Cache-safe `RenameReleaseApkTask` outputting `SkyPulse-v4.2.0-arm64-v8a.apk`, GitHub Releases OTA + Obtainium config; `play`: `ENABLE_IN_APP_UPDATER = false`, `REQUEST_INSTALL_PACKAGES` stripped via `tools:node="remove"`, `.aab` bundle), enabled `jniLibs.useLegacyPackaging = false` for 16 KB ELF page-size alignment, expanded R8 keep rules for all new `@Serializable` models, and published `PRIVACY_POLICY.md`.*
- **Documentation & Roadmap Cleanup** (`DESIGN.docx`, `CHANGELOG.md`, `README.md`) — *updated `DESIGN.docx` to v4.2.0 (`versionCode = 15`) with refreshed ER, outbound HTTPS data-flow, and storage/threat-model tables, moved Layers 1–3, WebView/HTTPS hardening, and vector motion into Shipped in v4.2.0, removed Layer 4 multi-provider pools & multi-key rotation, kept **Wear OS Companion App ($0/month)** as the sole active planned blueprint, and modernized `README.md` for all Android 14+ phones with Dark & Light showcase screenshots (`docs/screenshots/`) and Obtainium / GitHub Releases / Play Coming Soon install flows.*
- **Verified Builds, 53/53 Unit Tests, 16 KB Alignment & Live Hardware Check** (`SkyPulseUnitTests.kt`, `docs/screenshots/`) — *expanded unit test suite to 53/53 passing on both `githubDebug` and `playDebug`, verified 0 lint errors (`lintGithubDebug`, `lintVitalGithubRelease`, `lintVitalPlayRelease`), built `SkyPulse-v4.2.0-arm64-v8a.apk` (36.38 MB) and `app-play-release.aab` (20.11 MB) with identical `4.2.0` / `15`, `arm64-v8a` only, zero `REQUEST_INSTALL_PACKAGES` in `playRelease`, 16 KB ELF `PT_LOAD` (`p_align == 0x4000`) & ZIP offset alignment on all 4 native `.so` binaries, and verified live on Android hardware with 0 crashes/cleartext violations.*

---

## [4.1.2] – 2026-12-19

### Fix Release Startup Crash (`WorkDatabase_Impl`)
- **Added R8 keep rules for WorkManager & Room** (`app/proguard-rules.pro`) — *fixed immediate startup crash in minified Release builds (`Failed to create an instance of androidx.work.impl.WorkDatabase` inside `androidx.work.WorkManagerInitializer`, pulled in transitively by Jetpack Glance `1.1.1`) by keeping `WorkDatabase`, `WorkDatabase_Impl`, and `RoomDatabase` subclass no-arg constructors.*
- **Bumped unified version to `4.1.2` (`versionCode = 14`)** (`app/build.gradle.kts`) — *Debug and Release match identically.*

---

## [4.1.1] – 2026-12-19

### Release Clean-Start Fix, Unified Versioning, Manual Quota Refresh & Architecture Docs
- **Guaranteed zero pre-loaded flights in Release builds** (`FlightModels.kt`, `FlightRepository.kt`) — *root cause: Debug and Release share `applicationId`, and `backup_rules.xml` / `data_extraction_rules.xml` restore `skypulse_flights_v2.json` without `skypulse_settings_v2.json`, allowing Debug-seeded `isDemo` (`demo-*`) flights to leak into Release via Auto Backup or in-place Release-over-Debug installs. Added `demoFlightsOptIn` to `AppSettings` (persisted on explicit Settings "Load Sample Flights" tap, cleared when all demo flights are deleted); Release `initialize()` now strips unrequested `isDemo` / `demo-*` flights and rewrites `skypulse_flights_v2.json` atomically while preserving 100% of real user flights.*
- **Unified version across Debug and Release builds** (`app/build.gradle.kts`) — *bumped `versionCode = 13` and `versionName = "4.1.1"` with identical versioning across Debug and Release (no `versionNameSuffix` divergence) and `DEFAULT_AIRLABS_API_KEY` left empty.*
- **Manual AirLabs Quota Refresh button in Settings** (`FlightTelemetryService.kt`, `SkyPulseViewModel.kt`, `SettingsScreen.kt`, `MainActivity.kt`) — *extracted shared `pingAirLabs()` helper (`/api/v9/ping`) with `requests_left` parsing fallback and added a compact **Refresh** button next to **Save Key** / **Clear** inside Settings → AirLabs Live Feed so users can re-sync remaining monthly quota on demand.*
- **Expanded `DESIGN.docx` to v4.1.1 & corrected Haze version note** (`DESIGN.docx`, `README.md`) — *corrected Haze note from `1.7.3` to `1.6.10` (pinned for `compileSdk 36` / AGP `9.0.1`), fixed OOXML `sectPr` placement, and added the ER diagram, end-to-end data flow & API call diagram, 9-category storage & data-leak threat model (with WebView cookie/storage hardening note), and the docs-only Future Pluggable $0 Multi-API Aviation Stack blueprint.*

---

## [4.1.0] – 2026-12-19

### Code Reuse Refactor, Real Haze Blur, Working CSV & Share Sheet Import, Calendar Write-Back, Glance Widget & Wear OS Blueprint
- **Shared reusable UI kit & code audit** (`SkyPulseUiKit.kt`, `MainActivity.kt`, `FlightsScreen.kt`, `MapScreen.kt`, `SettingsScreen.kt`, `AddFlightSheet.kt`, `AirLabsOnboardingSheet.kt`) — *consolidated duplicated `SheetHeader`, `SegmentedPillSelector`, `TopStatusBarFade`, `LiquidGlassSurface`, `LiquidGlassCircleButton`, and `skyPulseTextFieldColors()` into one shared module.*
- **Real backdrop blur (`Haze 1.6.10`) & MapLibre `TextureView` mode** (`SkyPulseMapView.kt`, `SkyPulseUiKit.kt`, `MainActivity.kt`) — *enabled `textureMode(true)` so MapLibre composites cleanly with live frosted glass refraction (`Haze`) and smooth `AppleSheetOverlay` rounded-corner scale-down with zero artifacts.*
- **Working modular on-device CSV importer** (`FlightCsvImporter.kt`, `AddFlightSheet.kt`, `SkyPulseViewModel.kt`) — *pure Kotlin RFC-4180 CSV parser supporting **Flighty**, **myFlightradar24**, and standard trip log exports via `OpenDocument` with preview checkboxes and 1-tap import.*
- **On-device Share Sheet & pasted email booking import (`ACTION_SEND`, \$0/month)** (`AndroidManifest.xml`, `MainActivity.kt`, `AddFlightSheet.kt`, `SkyPulseViewModel.kt`) — *share any confirmation email text, `.eml`, PDF, or image directly to SkyPulse or paste text inline inside **Import & Sync** with zero OAuth or servers.*
- **Opt-in Calendar write-back (`Intent.ACTION_INSERT`)** (`FlightsScreen.kt`) — *compact Add to Calendar button on the boarding card requiring zero `WRITE_CALENDAR` permission.*
- **Jetpack Glance Home Screen Widget (`1.1.1`)** (`SkyPulseFlightWidget.kt`, `skypulse_widget_info.xml`, `SkyPulseApplication.kt`) — *reads directly from `skypulse_flights_v2.json` and refreshes automatically when flights change.*
- **Lightweight empty-state vector motif & Wear OS companion blueprint** (`FlightsScreen.kt`, `DESIGN.docx`) — *added subtle Canvas arc flourish in `EmptyFlightsGuidanceBanner` and documented the standalone Wear OS architecture blueprint in `DESIGN.docx`.*

---

## [4.0.0] – 2026-12-19

### Full Light & Dark Mode, Takeoff Logo, Cold-Start Animation, Import & Sync & In-App AirLabs Auth
- **Clean takeoff adaptive launcher & splash icons** (`ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `ic_splash_logo*.xml`) — *solid `#FFFFFF` backdrop with a crisp pure black 3/4 climbing takeoff silhouette (`-28°` pitch inside the 66dp safe zone) and matching Material You monochrome icon.*
- **Full Light Mode & Dark Mode (Default: `System`)** (`Color.kt`, `Theme.kt`, `FlightModels.kt`, `SettingsScreen.kt`, `SkyPulseMapView.kt`, `WorldRouteMapCanvas.kt`) — *semantic `LocalSkyPulseColors` palette with soft `#F6F7F9` Light Mode canvas, `#FFFFFF` cards, frosted translucent Liquid Glass pills, dynamic system bar ink, CARTO/OpenFreeMap Positron light map tiles with automatic GeoJSON layer re-attachment, and `System | Light | Dark` selector in Settings. Removed translucent `shadowElevation` to eliminate Light Mode polygon/bar shadow artifacts.*
- **Cold-start takeoff opening animation** (`MainActivity.kt`, `ColdStartAnimationGuard.kt`, `themes.xml`) — *integrated `androidx.core:core-splashscreen:1.2.0` with a process-scoped one-shot spring glide/dissolve transition that never replays on warm resume or config changes.*
- **Import & Sync submenu** (`AddFlightSheet.kt`, `CalendarFlightScanner.kt`) — *added an offline `CalendarContract` flight scanner (`READ_CALENDAR` requested only on tap) with selectable preview & 1-tap import, plus modular placeholders for email confirmation import and CSV flight logs.*
- **Custom in-app AirLabs onboarding, registration & login** (`AirLabsOnboardingSheet.kt`, `AirLabsOnboardingLogic.kt`, `FlightTelemetryService.kt`) — *native Compose sheet + lazy-mounted `.clipToBounds()` embedded `WebView` JS bridge (zero external browser redirects) with inline CAPTCHA/verification fallback, `/api/v9/ping` verification, Keystore encryption, **Skip for now** persistence, and **Settings → Login / Register** re-entry. Unmounts `SettingsScreen` during auth and adds explicit Autofill `ContentType` semantics so Android Autofill targets only the onboarding email/password fields.*
- **Removed `DESIGN.md`** — *standardized architecture documentation on `DESIGN.docx`.*

---

## [3.1.3] – 2026-12-18

### Flights Header Polish
- **Restored balanced Settings gear alignment on Flights screen** (`FlightsScreen.kt`) — *kept the raised `SkyPulse` title and permanent top status-bar fade gradient while restoring the Settings gear icon's vertical centering against the `SkyPulse` + device subtitle block.*

---

## [3.1.2] – 2026-12-18

### Curved Remaining Path, Flights Header Alignment & Full Route Date Picker
- **Preserved natural great-circle + poleward aviation bow on the blue remaining path** (`FlightArcGeometry.kt`) — *replaced flat Euclidean Hermite chord tangents with a C1-continuous smoothstep offset blend anchored to the live/animated aircraft coordinate, so both the green flown trail and blue remaining trail curve organically with zero stiffness or angular kink.*
- **Added top status-bar gradient & aligned header on Flights screen** (`FlightsScreen.kt`) — *matched `MapScreen`'s permanent top black fade gradient behind the status bar, raised the `SkyPulse` title slightly to sit at the same vertical level as `Global Flight Map`, and aligned the Settings gear icon's vertical center to the exact center of the `SkyPulse` title.*
- **Fixed missing date chips & added full calendar picker in Find by Route & Date** (`AddFlightSheet.kt`) — *changed quick date chips from skipped offsets (`0, 1, 2, 3, 5, 7`) to contiguous daily chips (`0..7`, fixing missing dates like Dec 22 and Dec 24) and added a `Pick Date` Material 3 calendar `DatePickerDialog` in **Find by Route & Date** so flights booked on any future or past date can be searched and added.*

---

## [3.0.1] – 2026-12-18

### Sim Live Map Fix
- **Cleared prior live fix during `Sim Live` simulation** (`FlightClock.kt`) — *ensures `Sim Live` always animates smoothly from 0%→100% along the route arc even when a flight already has a saved landed `LiveFix`.*

---

## [3.0.0] – 2026-12-18

### Public Release, Hybrid Dead-Reckoning, Smooth Map Glide, Android 14+ Support & iOS 27 Liquid Glass Icon
- **Single public-safe release architecture & Android 14+ (`minSdk = 34`) support** (`app/build.gradle.kts`, `LiveFlightNotificationManager.kt`, `FlightLiveScheduler.kt`) — *removed build-time personal API key seeding (`DEFAULT_AIRLABS_API_KEY = ""`) and private update server config, switched OTA updates to GitHub Releases (`BuildConfig.GITHUB_REPO`), lowered `minSdk` to `34` (Android 14+) with graceful `setProgress` notification fallback on API 34–35 and `Notification.ProgressStyle` on API 36+, and made `FlightsScreen` / bottom bar layouts responsive for 360dp–390dp phones.*
- **Hybrid 92% time-based pacing & live GPS dead-reckoning** (`FlightClock.kt`, `FlightArcGeometry.kt`, `SkyPulseViewModel.kt`) — *tightened `clockTicker` to 15s, paced time-based progress at 92% (capped at 98% until arrival) so real GPS fixes advance forward rather than snapping backward, and anchored live fixes to dead-reckon smoothly forward along the remaining C1-continuous Cubic Hermite spline between polls.*
- **Smooth A → B map animation** (`SkyPulseMapView.kt`, `FlightArcGeometry.kt`) — *interpolates aircraft coordinates (date-line-safe), shortest-angle bearing, and flown/remaining GeoJSON trail endpoints over 750–1500 ms with 16 ms frame throttling instead of snapping instantaneously.*
- **iOS 27 Liquid Glass adaptive app icon** (`ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`) — *redesigned adaptive & Material You monochrome launcher icons with an obsidian-sapphire backdrop, translucent specular glass lens, emerald/cyan arc, and pearl-white jet silhouette.*
- **GitHub Releases OTA updater & AirLabs quota meter** (`AppUpdateManager.kt`, `FlightTelemetryService.kt`, `FlightRepository.kt`, `SettingsScreen.kt`) — *queries GitHub `/releases/latest` with semver comparison and SHA-256 verification; added AirLabs API key entry (Keystore AES-256-GCM), `airlabs.co` link, and monthly quota tracking (`request.key.limits_by_month` + local monthly counter fallback).*
- **Compact Settings redesign, S25 Ultra diagnostic fix & empty-state onboarding** (`SettingsScreen.kt`, `FlightsScreen.kt`, `MainActivity.kt`) — *grouped Settings into 5 compact sections, fixed false-negative One UI live notification checks via `canPostPromoted` ground truth, made Samsung Now Bar card conditional on Samsung devices, and added dual-arrow onboarding inside `EmptyFlightsGuidanceBanner` when no API key is set.*
- **Pre-public repo hygiene, MIT `LICENSE`, `README.md` & 31 unit tests** (`SkyPulseUnitTests.kt`, `README.md`, `DESIGN.md`, `LICENSE`) — *scrubbed personal paths/hostnames, added MIT license, rewrote `README.md` for public users, and expanded unit tests to 31.*

---

## [2.1.0] – 2026-12-18

### Clean Release First Launch, T−3h Auto Live Updates, Semi-Transparent Liquid Glass & Map/Settings Polish
- **Zero pre-added flights in Release builds & clean empty-state guidance** (`FlightRepository.kt`, `SkyPulseApplication.kt`, `FlightsScreen.kt`) — *`FlightRepository` now takes `seedDemoOnFirstLaunch = BuildConfig.DEBUG`, so Release installs start completely clean with zero sample flights while Debug builds keep demos for rapid UI testing. Replaced the empty-state button pill with a clean `"To get started, search your flight"` card and a softly swaying organic curved bezier arrow pointing directly toward the separated circular Search pill.*
- **Moved `Now Bar` & `Sim Live` testing controls to the bottom of Settings** (`FlightsScreen.kt`, `SettingsScreen.kt`, `MainActivity.kt`) — *removed debug-style `Now Bar` and `Sim Live` buttons from the main Flights boarding card, replacing them with a subtle `"Live tracking starts 3h before departure"` status line + `Refresh` button. Placed `Now Bar`, `Sim Live`, and `Load Sample Flights` cleanly inside a **LIVE PREVIEW & TESTING** section at the very bottom of Settings.*
- **Automatic T−3h Live Notification scheduler & quota-smart real-time polling** (`FlightLiveScheduler.kt`, `LiveFlightService.kt`, `FlightTelemetryService.kt`, `AndroidManifest.xml`, `SkyPulseApplication.kt`) — *automatically schedules `AlarmManager.setAndAllowWhileIdle` (surviving reboots via `RECEIVE_BOOT_COMPLETED`) to activate the Samsung Now Bar Live Update 3 hours before departure whenever `Auto Live Updates (3h Before)` is enabled. Added `TelemetryPollPolicy` tiered polling (local clock ticks every 30s; AirLabs every 30m at T−3h..T−1h, 15m at T−1h..T+15m, 60m during cruise supplemented by zero-credit OpenSky ADS-B every 10m via `syncAirbornePositionFree`, 15m during approach/landing, and automatic stop 30m after landing) to keep live data fresh within the 1,000 req/month free tier.*
- **Apple semi-transparent Liquid Glass pills** (`Color.kt`, `MainActivity.kt`, `FlightsScreen.kt`, `MapScreen.kt`) — *switched the 3-tab slide-to-select pill, separated circular Search pill, top-right Settings gear, and Map pills to calibrated semi-transparent specular glass (`~68–74%` alpha with subtle vertical light sheen and bright top rim border) so the dark vector map subtly shows through.*
- **Permanent Samsung-style top status-bar gradient on Map + top/bottom scroll fades in Settings** (`MapScreen.kt`, `SettingsScreen.kt`) — *added an always-on vertical black fade at the top of the Map screen (`statusBars + 26.dp`, matching ~3/4 of the `SkyPulse` title clearance above the header) and matching smooth top/bottom scroll fade overlays inside the Settings sheet.*
- **Slightly slower, silkier Apple sheet opening motion** (`AppleSheet.kt`) — *tuned sheet open/close springs (`dampingRatio = 0.90f, stiffness = 235f` open; `stiffness = 340f` close) for a calmer, weightier presentation.*
- **Expanded unit tests & verified live on Galaxy S26 Ultra (`SM-S948B`, Android 17 / One UI 9.0)** (`SkyPulseUnitTests.kt`) — *20/20 unit tests passing (including Release empty first launch, `FlightLiveScheduler.computeNextTrigger`, and `TelemetryPollPolicy.cadenceFor`), `lintDebug` & `lintVitalRelease` 0 errors, `app-release.apk` is 35.21 MB (`arm64-v8a` only), live screenshots verified on device with zero crashes.*
- **Added `README.md`, `DESIGN.md`, and GitHub Release `v2.1.0` with `arm64-v8a` APK** (`README.md`, `DESIGN.md`) — *documented full Samsung One UI 9.0 Now Bar setup (`Live notifications for all apps`, Battery Unrestricted, Good Lock QuickStar note, local build & AirLabs `local.properties` guide), authored complete frontend/backend architecture & design specs in `DESIGN.md` with Mermaid diagrams, and published `SkyPulse-v2.1.0-arm64-v8a.apk` on GitHub Releases.*

---

## [2.0.0] – 2026-12-17

### Flighty Pure Obsidian Redesign, Real Black Vector Map, iOS 26 Liquid Glass Pill & Live Search
- **Integrated MapLibre Native Android (`13.8.0`) + CARTO Dark Matter black vector map** (`SkyPulseMapView.kt`, `build.gradle.kts`, `libs.versions.toml`, `proguard-rules.pro`) — *replaces the flat custom canvas on device with a real 120 Hz GPU-rendered matte-black vector map (\$0 forever, no API key / no billing card) featuring real city/country/ocean/airport labels, 3D tilt, date-line-safe GeoJSON great-circle arcs, custom crisp airplane/IATA bitmaps, and automatic OpenFreeMap Dark fallback. Keeping one persistent map underneath Flights & Map completely eliminates the `SharedTransitionLayout` card-slicing and missing-HUD glitches (`ss 225816` & `ss 225819`).*
- **Built Apple iOS 26/27 Liquid Glass bottom bar with slide-to-select + separate circular Search pill** (`MainActivity.kt`) — *removed Settings from the bottom pill (now 3 tabs: `Flights`, `Map`, `Passport`), added a separated circular Liquid Glass Search button (`🔍`), implemented continuous horizontal drag-to-scrub across tabs with Liquid Glass lens magnification & haptic ticks, optically centered icons/labels with `includeFontPadding = false`, and added smooth top & bottom vertical black fade gradients across scrollable screens.*
- **Replaced top-right Add button with circular Settings Gear & removed Flight Data Source picker** (`FlightsScreen.kt`, `SettingsScreen.kt`, `FlightTelemetryService.kt`) — *Settings opens cleanly via the top-right Gear icon in an Apple-style sheet; telemetry automatically uses the pre-configured AirLabs free key with silent fallback to OpenSky ADS-B.*
- **Built custom Apple zero-bounce presentation sheet & Flighty live Flight Search** (`AppleSheet.kt`, `AddFlightSheet.kt`, `SkyPulseViewModel.kt`, `FlightTelemetryService.kt`) — *replaced Material 3's buggy `ModalBottomSheet` (fixing the two-stage slow top-edge creep and infinite scroll-down bounce glitch) with a single-spring iOS sheet + subtle background scale-down (`0.948f`). Added live AirLabs Search by Flight Number and Search by Route + Date (with 1-tap add), Return Flight shortcut, offline boarding-pass/PDF scan, and manual entry fallback.*
- **Adopted Flighty pure obsidian matte black palette & custom SkyPulse app icon** (`Color.kt`, `ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `FlightsScreen.kt`, `PassportScreen.kt`) — *pure `#000000` canvas, `#121214` cards, `#28282D` hairlines, vivid amber gate badge pill (`↗ B36`), tabular numerals (`tnum`), and a custom matte-black aviation icon replacing the default green Android robot.*
- **Hardened Samsung Now Bar Live Updates** (`LiveFlightNotificationManager.kt`, `SettingsScreen.kt`) — *added `setWhen`, `setShowWhen(true)`, `CATEGORY_TRANSPORT`, app badge `largeIcon`, `hasPromotableCharacteristics()` check, and One UI "Live notifications for all apps" diagnostic in Settings.*
- **Verified builds & tests:** *17/17 unit tests passing, `lintDebug` & `lintVitalRelease` 0 errors, `app-release.apk` is 35.21 MB (`arm64-v8a` only — even with full MapLibre Native included).*

---

## [1.2.3] – 2026-12-17

### Galaxy S26 Ultra Hardware Verification Fixes
- **Added ML Kit & Firebase `ComponentRegistrar` ProGuard keep rules** (`app/proguard-rules.pro`) — *live release-APK testing on `SM-S948B` caught R8 stripping `VisionCommonRegistrar.<init>()` at startup; keeping registrar constructors eliminates the warning and keeps offline barcode/OCR ticket scanning working in minified release builds.*
- **Added `navigationBarsPadding()` and tightened map spacing on Flights screen** (`FlightsScreen.kt`) — *improves bottom flight carousel clearance above the floating glass nav bar on tall 20:9 displays.*
- **Verified live on Galaxy S26 Ultra (`SM-S948B`, Android 17 / One UI 9.0, `arm64-v8a`):** *R8 release APK installed & launched cleanly, 120 Hz active, `Notification.ProgressStyle` accepted with `PROMOTED_ONGOING` flag in Samsung Now Bar, AirLabs free key auto-seeded into Keystore, zero crashes.*

---

## [1.2.1] – 2026-12-17

### Pre-configured AirLabs Free Key & Compose Previews
- **Auto-seeded AirLabs API key from gitignored `local.properties`** (`app/build.gradle.kts`, `FlightModels.kt`, `FlightRepository.kt`, `SkyPulseApplication.kt`) — *reads `airlabs.api.key` at build time into `BuildConfig.DEFAULT_AIRLABS_API_KEY` (kept 100% out of git) and seeds it once into Android Keystore AES-256-GCM on first launch with `DataProviderMode.AIRLABS` enabled, so neither phone needs manual entry while still respecting any future user changes.*
- **Added Jetpack Compose `@Preview` screens for all 4 tabs and verified live renders** (`ui/SkyPulsePreviews.kt`, `LiveFlightNotificationManager.kt`, `WorldRouteMapCanvas.kt`, `gradlew.bat`) — *renders Flights, Global Map, Passport, and Settings at Galaxy Ultra dimensions (`412×915 dp`) in Antigravity's Android Compose Preview pane; made `NotificationManager` checks null-safe for preview layoutlib, hid parked aircraft icons on completed flights in All Routes map view so airport pins stay uncluttered, and added a portable Temurin-21 / Android Studio JBR auto-detect fallback to `gradlew.bat`.*
- **Added unit test for one-time API key auto-seeding** (`SkyPulseUnitTests.kt`) — *16/16 unit tests passing, `lintDebug` & `lintVitalRelease` clean.*

---

## [1.2.0] – 2026-12-17

### Conformal Global Map & Flowy Compose Shared-Element Motion
*Inspired by Android Developers' "Advanced layout animations in Compose (Shared elements)" (`PR6rz1QUkAM`).*

- **Fixed severe vertical map distortion with true 1:1 Web Mercator projection + Natural Earth 110m coastlines** (`WorldLandDirectory.kt`, `assets/world_land.json`, `WorldRouteMapCanvas.kt`) — *the old projection multiplied longitude by width/360 and latitude by height×1.15/180, stretching continents 2×–5× vertically on tall phones and drawing 10-vertex jagged shapes. The map now loads 119 real-world continent & island polygons (55 KB offline asset), uses one uniform pixel scale for X and Y (1:1 conformal aspect ratio), wraps seamlessly across ±180°, pinch-zooms around the user's fingers, double-taps or taps "Recenter" to spring-fit, and draws legible pill-backed IATA badges.*
- **Created unified spring physics system (`SkyPulseMotion`)** (`ui/theme/Motion.kt`) — *tuned for 120 Hz LTPO OLED screens with flowy spatial springs (`spatialSpring`, `gentleSpring`, `snappySpring`) and subtle bounce, plus a `Modifier.bouncyPress` micro-interaction.*
- **Added `SharedTransitionLayout` map morphing & smooth directional page transitions** (`MainActivity.kt`, `FlightsScreen.kt`, `MapScreen.kt`) — *wrapped navigation in `SharedTransitionLayout` + `AnimatedContent` so switching between Flights and Map morphs the globe seamlessly via `sharedBounds`, tapping the Flights map window expands straight into the Global Map, and switching across other tabs slides directionally with gentle spring bounce and depth scaling.*
- **Upgraded static/snapping UI elements to flowy animated motion** (`MainActivity.kt`, `FlightsScreen.kt`, `MapScreen.kt`, `PassportScreen.kt`, `SettingsScreen.kt`, `WorldRouteMapCanvas.kt`) — *physically gliding bouncy indicator capsule in the floating glass nav bar; smooth spring camera & aircraft progress glide along the great-circle curve with dual staggered radar waves; `AnimatedContent` + `animateContentSize` boarding card swaps; spring-animated progress bar & Passport lifetime stat counters; `animateItem` logbook placement; bouncy toast banner; and smooth expand/collapse for the AirLabs API key field.*
- **Added Mercator conformal scale & coastline asset unit test** (`SkyPulseUnitTests.kt`) — *15/15 unit tests passing, `lintDebug` / `lintVitalRelease` clean, release APK verified.*

---

## [1.1.0] – 2026-12-17

### Phase 4 – Tests, Lint & Build Verification
- **Expanded unit test suite from 3 to 14 tests** (`SkyPulseUnitTests.kt`) — *covers airport asset loading (~7,900 airports), Date Line unwrapping, BCBP December→January year rollover, OCR stopword filtering, `FlightClock` state transitions and stale live-fix expiry, repository empty-list persistence, corrupt-file backup, Keystore secret isolation, concurrent mutations + undo, completed-only passport stats, and mocked OpenSky/AirLabs telemetry + HTTP 429 backoff.*
- **Verified `testDebugUnitTest`, `assembleDebug`, `assembleRelease` (R8 + `shrinkResources`), and `lintDebug` / `lintVitalRelease`** — *caught and fixed redundant `<exclude>` rules in backup XMLs; zero lint errors, zero compiler warnings.*
- **Verified APK ABI stripping** — *confirmed both debug and release APKs contain only `lib/arm64-v8a/` (no `armeabi-v7a`, `x86`, or `x86_64`). Release APK shrunk to 21.36 MB.*

### Phase 3 – S26 / S25 Ultra Polish, ABI Trimming & Release Hardening
- **Restricted native ABIs to `arm64-v8a` and locales to `en`; enabled R8 minification & resource shrinking; raised `minSdk` to 36** (`app/build.gradle.kts`, `proguard-rules.pro`) — *removes unused 32-bit ARM and x86/x86_64 libraries from ML Kit and AndroidX, cutting release APK size dramatically for the S26 Ultra & S25 Ultra.*
- **Added `proguard-rules.pro` and optional `keystore.properties` release signing config** — *keeps `kotlinx.serialization` serializers intact under R8 and allows personal sideload builds without committing secrets.*
- **Removed hardcoded `"Galaxy S26 Ultra"` strings across UI and banners** (`FlightsScreen.kt`, `SettingsScreen.kt`, `SkyPulseViewModel.kt`) — *displays actual `Build.MODEL` dynamically so both S26 Ultra and S25 Ultra show accurate device info.*
- **Optimised `WorldRouteMapCanvas` for 120 Hz LTPO displays and fixed Date Line rendering** (`WorldRouteMapCanvas.kt`, `MapScreen.kt`) — *memoises unwrapped great-circle paths, wraps landmass copies across ±180° so trans-Pacific routes render cleanly, and isolates the infinite radar pulse to a tiny overlay `Canvas` so static continents/arcs aren't redrawn at 120 Hz. "Active Only" toggle in `MapScreen` now genuinely filters to the active flight.*
- **Preserved UI state and fixed navigation/intents** (`MainActivity.kt`, `AddFlightSheet.kt`, `MapScreen.kt`) — *switched tab, sheet, filter, and form fields to `rememberSaveable`; wired `MainActivity.onCreate` and `onNewIntent` to select `flight_id` when tapping the Now Bar; enabled `enableOnBackInvokedCallback` with `BackHandler` to return to Flights tab; moved `windowSoftInputMode="adjustResize"` onto `<activity>`.*
- **Proportional map sizing on Flights screen** (`FlightsScreen.kt`) — *replaced rigid `410.dp` height / `215.dp` spacer with `BoxWithConstraints` proportions so display zoom and large font scaling work cleanly on both phones; properly displays `CANCELLED` pills and hides empty inbound notes.*
- **Delete confirmation + Undo banner; repeatable banner IDs** (`PassportScreen.kt`, `MainActivity.kt`, `SkyPulseViewModel.kt`) — *prevents accidental logbook deletion and ensures identical repeated status messages still re-show.*
- **Live Settings diagnostics & Samsung battery guidance** (`SettingsScreen.kt`, `LiveFlightNotificationManager.kt`) — *refreshes notification & promoted-Live-Update permission states automatically on `ON_RESUME`, masks the AirLabs key with a show/hide toggle, wires up the `autoSyncLiveNotification` switch, and adds a shortcut to App Battery Settings to prevent One UI's Sleeping Apps from killing long-haul tracking.*
- **Hardened offline ticket scanner** (`TicketScanner.kt`) — *downsamples high-megapixel camera photos (max 2400 px) to prevent OOM, preserves PDF aspect ratio uniformly, scans up to 3 PDF pages (not just page 1), and always closes ML Kit clients and recycles bitmaps in `finally`.*

### Phase 2 – Real Time-Zone Model, Worldwide Airports & Accurate Stats
- **Replaced free-text dates/times with UTC epoch instants + airport IANA time zones (`FlightClock`)** (`FlightModels.kt`, `FlightClock.kt`, `FlightFactory.kt`, `DemoFlights.kt`, `LegacyMigration.kt`) — *flights now start `SCHEDULED` (no fake 42% / 37,000 ft defaults), transition automatically through `SCHEDULED → BOARDING → DEPARTED → IN_FLIGHT → APPROACH → LANDED`, and automatically migrate v1 user flights on first launch.*
- **Bundled ~7,900 worldwide airports with IANA time zones** (`assets/airports.json`, `AirportDirectory.kt`) — *replaces the 75-airport list and removes the silent Sahara fallback (`25°N, 10°E`); `AddFlightBottomSheet` now validates IATA codes and provides live city/code autocomplete chips.*
- **Fixed Passport stats to count completed flights only** (`FlightRepository.kt`, `PassportScreen.kt`) — *upcoming and active flights no longer inflate lifetime distance, flight hours, countries, or airport stamps.*
- **Fixed BCBP Julian date rollover and OCR airport stopwords** (`TicketTextExtractor.kt`) — *resolves Julian day-of-year to the nearest date across `(year-1, year, year+1)` (fixes Dec→Jan rollover), returns consistent `LocalDate?`, and filters common 3-letter English/ticket stopwords so the larger airport database doesn't cause false route matches.*

### Phase 1 – Stability, Live Now Bar & Free Telemetry Fixes
- **Made `FlightRepository` crash-safe and fixed empty-list re-seeding** (`FlightRepository.kt`, `SkyPulseApplication.kt`) — *serialises mutations with a `Mutex`, writes atomically via temp file + rename, backs up corrupt JSON (`*.corrupt-<timestamp>`) with a user notice instead of silently overwriting, seeds demo flights only on first launch, and keeps user flights when restoring samples.*
- **Moved API key into Android Keystore (`SecretStore`) and locked down cloud backup** (`SecretStore.kt`, `data_extraction_rules.xml`, `backup_rules.xml`) — *encrypts the optional AirLabs key with AES-256-GCM in a separate file excluded from cloud backup and device transfer.*
- **Hardened `LiveFlightService` and made pinned Now Bar mode genuinely live** (`LiveFlightService.kt`, `LiveFlightNotificationManager.kt`, `AndroidManifest.xml`) — *calls `startForeground()` immediately on every path (`START_REDELIVER_INTENT`), switches from `dataSync` (6 h cap) to `specialUse` with `onTimeout()` implemented, uses `stopService()` to stop cleanly, auto-stops after landing, ticks real clock progress every 30 s, and optionally refreshes free radar telemetry while pinned. Shared repository in `SkyPulseApplication` fixes stale UI after radar sync.*
- **Free-only telemetry with quota protection** (`FlightTelemetryService.kt`) — *removed cleartext `http://` AviationStack provider, uses local expected-position bounding boxes (split across ±180° when needed) instead of full-world OpenSky pulls, skips lookups outside `[-3h, +1h]` of the flight window, backs off on HTTP 429, and redacts any API key from error strings.*

### 0.0 – Baseline (audit start)
- **Initialized git repository (`SkyPulse`) and `CHANGELOG.md`** — *captured exact pre-audit baseline before modifying code.*
