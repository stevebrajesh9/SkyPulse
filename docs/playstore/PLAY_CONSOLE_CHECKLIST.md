# Google Play Console Release Checklist — SkyPulse v4.3.5

Use this copy-paste guide when creating and submitting **SkyPulse** (`com.skypulse.flighttracker`) on Google Play Console.

> **Flavor Parity Note:** **`REQUEST_INSTALL_PACKAGES`** is declared **exclusively** in `app/src/github/AndroidManifest.xml` (never in `play` or `beta`). **`ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION`** (transitive from MapLibre) are stripped across **all three** flavors in `app/src/main/AndroidManifest.xml`. All three flavors (`github`, `play`, `beta`) declare **`SCHEDULE_EXACT_ALARM` strictly as an optional opt-in** (denied by default on Android 14+ Play installs; zero Play Console alarm-clock declaration required, with automatic inexact + `WorkManager` + 1-tap *"Start Live Tracking"* notification fallback when denied). **`USE_EXACT_ALARM` is never declared in any flavor.** The **`github`** flavor retains the in-app OTA updater and v3.1 key-rotation lineage; the **`beta`** flavor uses `applicationId = "com.skypulse.flighttracker.beta"` (`SkyPulse Beta`) for side-by-side testing.

---

## 1. Upload Bundle & Signing

- **Artifact to upload:** `app/build/outputs/bundle/playRelease/app-play-release.aab`
- **Version:** `versionName = "4.3.5"`, `versionCode = 25`
- **License:** **Source-Available (PolyForm Noncommercial 1.0.0)** (`https://polyformproject.org/licenses/noncommercial/1.0.0`)
- **Target SDK:** `36` (Android 16) · **Min SDK:** `34` (Android 14) · **ABI:** `arm64-v8a` only · **16 KB page-size aligned:** Yes
- **Upload Keystore:** `skypulse-upload.jks` (gitignored, alias: `skypulse-upload`, RSA-4096 PKCS12, valid 10,000 days)
- **Credentials file:** `keystore.properties` (gitignored — **back up both `skypulse-upload.jks` and `keystore.properties` securely offline; never commit them**)
- **Play App Signing:** Opt in to **Google Play App Signing** on first upload (Google manages the final distribution key; your local `.jks` becomes the upload key). *(Note: v3 proof-of-rotation signing lineage, `minSdk = 34`, applies strictly to the direct `github` release APK — `playRelease` is untouched.)*

---

## 2. Store Listing Copy

- **App name (≤30 chars):** `SkyPulse`
- **Category:** Travel & Local
- **Pricing:** Free (non-commercial, no ads, no in-app purchases)
- **Short description (≤80 chars):**
  `Free, privacy-first live flight tracker with ADS-B radar, weather & maps.`
- **Full description:**

```text
SkyPulse is a free, privacy-first, client-only flight tracker for Android 14+ phones.

Track live flights on crisp vector maps with zero ads, zero tracking, zero developer servers, and no account required.

KEY FEATURES
• Keyless Live ADS-B Radar: Real-time airborne position, altitude, speed, heading, and live ETA powered by public keyless ADS-B feeds (adsb.lol, adsb.fi, OpenSky Network) with automatic failover.
• Route & Aircraft Enrichment: Automatic aircraft type, manufacturer, registration, and route lookup via ADSBdb and HexDB.io.
• Live Airport Weather: Origin and destination METAR weather badges from NOAA / FAA AviationWeather.gov (°C/°F & metric/imperial support).
• Full-Screen Vector Maps: Hardware-accelerated Dark & Light vector maps (OpenStreetMap, CARTO, OpenFreeMap) with great-circle routes, adaptive frosted glass controls, and a pull-down Flight Banner gesture to jump straight to the Map.
• Offline Boarding Pass, Multi-Leg PDF & Trip Import: Scan multi-page e-ticket PDFs, photos, and multi-leg boarding pass barcodes (IATA BCBP) 100% on-device with Google ML Kit, use typo-tolerant offline search, import or export universal .CSV trip logs, share booking emails or calendar events opt-in, and share flights directly with zero servers via skypulse://import links.
• Live Updates & 4-Size Home Screen Widget Suite: Persistent phase-aware live flight progress notifications (Android 16+ ProgressStyle with segments, milestones & chips) and four Jetpack Glance widget sizes (2×1 pill, 2×2 squircle, 4×2 medium, 4×3 banner) with Glass (Transparent) default plus Black / White / System themes.
• Flight Passport & Tablet Support: Upcoming-first logbook ordering with explicit LANDED / live-phase / UPCOMING badges, adaptive tablet landscape split-pane view with compact right-aligned navigation pill, and long-press zero-server flight sharing.
• Optional AirLabs Integration: Optionally connect your own free AirLabs API key (encrypted with Android Keystore AES-256-GCM) for flight schedule search, terminal/gate info, and delay updates.

PRIVACY & PERMISSIONS
• Zero developer servers, zero analytics, zero ads.
• All personal flight data stays locally on your device.
• Optional permissions (Notifications, Calendar read) are only used when you enable them.
• Strictly HTTPS-only network connections.

Disclaimer: SkyPulse is for personal flight tracking and informational awareness only — not for aviation navigation or safety-of-life use.
```

---

## 3. Store Listing Graphic Assets

All generated locally and verified:
- **App icon (512×512 PNG, opaque):** `docs/playstore/icon-512.png`
- **Feature graphic (1024×500 PNG):** `docs/playstore/feature-graphic-1024x500.png`
- **Phone screenshots (demo data only):**
  - `docs/screenshots/flights-dark.png`
  - `docs/screenshots/flights-light.png`
  - `docs/screenshots/map-dark.png`
  - `docs/screenshots/map-light.png`
  - `docs/screenshots/passport-dark.png`

---

## 4. App Content Declarations

- **Privacy Policy URL:**
  `https://github.com/stevebrajesh9/SkyPulse/blob/main/PRIVACY_POLICY.md`
- **Ads:** No, my app does not contain ads.
- **App access:** All core functionality is available without login or special access.
- **Content rating (IARC):** Utility / Travel & Local — no violence, no user-generated public social content, no purchases, no location sharing → **Everyone / PEGI 3**.
- **Target audience:** 13+ / General audience (not designed specifically for children).
- **Government apps / Financial / Health:** No to all.

### Data Safety Form
- **Does your app collect or share any of the required user data types?** **No**
  - All flight records, PNRs, seat numbers, scanned boarding passes/PDFs/images, CSV exports, and calendar events are processed **strictly on-device** and never transmitted to the developer or third-party trackers.
  - Zero-server Passport flight sharing encodes flights locally into `skypulse://import` links (stripping seat & PNR by default) or temporary single-flight `.CSV` files shared directly via Android's share sheet.
  - Outbound HTTPS requests send only public aviation identifiers (ICAO callsigns, flight numbers, aircraft hex/registration, airport ICAO codes, map tile coordinates).
  - If a user opts in to connect their own AirLabs API key, requests go directly from the device to `airlabs.co` using their key (encrypted at rest in Android Keystore).
- **Is data encrypted in transit?** Yes (HTTPS-only enforced via `network_security_config.xml`).
- **Do you provide a way for users to request data deletion?** Users can delete all flights/settings anytime in-app or by clearing app storage / uninstalling; no developer server stores any copy.

### Exact Alarms (`SCHEDULE_EXACT_ALARM`) — Optional Opt-In Only
- **`USE_EXACT_ALARM`:** **NOT declared** in any flavor (`github`, `play`, `beta`).
- **`SCHEDULE_EXACT_ALARM`:** Declared as a **strictly optional user opt-in** (denied by default on Android 14+ Play installs; **no Play Console alarm-clock / calendar declaration required**).
  - When granted: schedules exact `setExactAndAllowWhileIdle(...)` wake with OS background FGS exemption.
  - When denied: falls back cleanly to 10-minute lead-buffered inexact alarm + `WorkManager` backup + foreground catch-up, and posts a high-priority 1-tap **`Start Live Tracking`** alert (`PendingIntent.getForegroundService`) whenever Android blocks a background FGS start.

### Foreground Service Declaration (`FOREGROUND_SERVICE_SPECIAL_USE`)
- **Permission:** `FOREGROUND_SERVICE_SPECIAL_USE`
- **Demo video (local, gitignored):** Upload `scratch/playstore/skypulse-live-update-demo.mp4` (720×1560 H.264 MP4, ~14 MB, 24s; recorded via `scratch/record_play_demo.ps1`) — or upload as an unlisted YouTube video if Play Console requests a URL.
- **Copy-paste justification:**

```text
SkyPulse uses a specialUse foreground service (LiveFlightService) to display a continuous, user-initiated real-time flight progress notification (Android 16+ Notification.ProgressStyle Live Update / ongoing progress bar) from T-3 hours before departure through landing. Commercial and long-haul flights routinely exceed Android's 6-hour dataSync foreground service limit (up to 16+ hours nonstop), so specialUse is required to keep live elapsed progress, remaining flight time, live ADS-B position updates, and gate/arrival status continuously visible on the lock screen and notification shade without premature OS termination. The service stops automatically shortly after landing or immediately when dismissed by the user.
```

---

## 5. Rollout Note

- **Personal Google Play developer accounts created after Nov 2023:** Run a **Closed Testing** track with at least **12 testers opted in continuously for 14 days** before applying for Production access.
- **License / API reminder:** SkyPulse is **Source-Available (PolyForm Noncommercial 1.0.0)** and distributed as a **free, non-commercial app**. Keep it free/ad-free to stay aligned with `adsb.fi` and `OpenSky Network` personal/non-commercial data terms.
