# SkyPulse Privacy Policy

**Effective Date:** December 31, 2026  
**Application:** SkyPulse (`com.skypulse.flighttracker`) — v4.4.4 (`versionCode 31`)  
**License:** Source-Available ([PolyForm Noncommercial 1.0.0](https://polyformproject.org/licenses/noncommercial/1.0.0))  
**Source Repository:** [https://github.com/stevebrajesh9/SkyPulse](https://github.com/stevebrajesh9/SkyPulse)  
**Canonical Policy URL:** [https://github.com/stevebrajesh9/SkyPulse/blob/main/PRIVACY_POLICY.md](https://github.com/stevebrajesh9/SkyPulse/blob/main/PRIVACY_POLICY.md)

---

## 1. Zero-Server, Zero-Analytics Commitment

SkyPulse is a strictly **client-only, privacy-first** Android flight tracker.

- **No developer servers:** SkyPulse does not operate any backend server, cloud database, or telemetry collector.
- **No analytics, ads, or trackers:** SkyPulse contains zero advertising SDKs, zero analytics SDKs, zero crash-reporting trackers, and collects zero behavioral or device fingerprinting data.
- **No account required:** Core flight logging, live ADS-B tracking, aircraft/route metadata enrichment, airport weather, interactive vector maps, and home-screen widgets work out of the box without creating any account.

---

## 2. On-Device Data Processing

All personal flight records and import parsers run **100% locally on your device**:

- **Flight Logbook Storage:** Your trips, booking references (PNRs), seat numbers, and notes are stored solely in private app storage (`skypulse_flights_v2.json`).
- **On-Device Ticket & Boarding Pass Scanning (ML Kit):** Photos, multi-page PDFs, and boarding pass barcodes (including multi-leg IATA M-type BCBP) are processed locally on-device off the main thread using Google ML Kit's bundled text recognition and barcode scanning models. Ticket images and extracted passenger text are never uploaded to any server.
- **Calendar Import (`READ_CALENDAR` — Opt-In):** If you explicitly grant calendar permission and trigger a calendar scan, SkyPulse reads flight-related calendar events locally on-device to suggest trips for import. Calendar event text, titles, and locations never leave your device. If an imported flight's route is still ambiguous, an optional keyless route lookup may query only the public flight number (never personal details).
- **CSV Export & Import + Share Sheet (`ACTION_SEND` / `ACTION_VIEW`):** Shared booking emails, text snippets, PDFs, images, and `.CSV` files are parsed strictly on-device. Exporting your flight logbook via **Settings → Data, Backup & Sync → Export Flights (.CSV)** writes directly to the location you pick with Android's document picker.
- **Zero-Server Passport Flight Sharing (`skypulse://import`):** Long-pressing a flight in **Passport** encodes a compact, self-contained `skypulse://import?v=1&d=...` link (or single-flight temporary `.CSV` inside private app cache shared via `FileProvider`). No server relays or stores shared flights, and sensitive fields (seat number and booking reference/PNR) are **stripped by default** unless you explicitly opt in.

---

## 3. Optional AirLabs BYOK (Bring Your Own Key)

You may optionally connect your own free [AirLabs](https://airlabs.co) API key for live flight number schedule search, terminal/gate assignments, and delay status:

- **Hardware-Backed Encryption:** Your AirLabs API key is encrypted at rest using **AES-256-GCM** backed by the **Android Keystore** (`skypulse_key_v1.bin`). It is never written to logs, never included in backups, and never shared with anyone other than direct HTTPS requests to `airlabs.co`.
- **In-App Onboarding WebView Hygiene:** If you sign in or register via the optional in-app AirLabs onboarding sheet, SkyPulse immediately purges all WebView cookies (`CookieManager.removeAllCookies` + `flush`), web storage (`WebStorage.deleteAllData`), cache, history, and form data as soon as the key is captured or when the sheet is dismissed.
- **Third-Party Terms:** Requests sent with your optional key are subject to AirLabs' own privacy policy.

---

## 4. Outbound HTTPS Network Requests (No Personal Identifiers)

All network traffic in SkyPulse is strictly **HTTPS-only** (`cleartextTrafficPermitted="false"` enforced via Android `network_security_config.xml`). Outbound API requests contain only public aviation identifiers (such as ICAO callsigns, flight numbers, aircraft hex/registration codes, airport ICAO codes, or map tile coordinates) — **never** your name, email address, PNR, seat number, device ID, or GPS location:

- **Keyless Live Airborne ADS-B Telemetry:**
  - `adsb.lol` (`https://api.adsb.lol`)
  - `adsb.fi` (`https://opendata.adsb.fi`)
  - `OpenSky Network` (`https://opensky-network.org`)
- **Keyless Route & Aircraft Metadata:**
  - `ADSBdb` (`https://api.adsbdb.com`)
  - `adsb.lol` Routeset (`https://api.adsb.lol`)
  - `HexDB.io` (`https://hexdb.io`)
- **Keyless Worldwide Airport Weather:**
  - `NOAA / FAA AviationWeather.gov` (`https://aviationweather.gov`) — METAR weather observations requested by airport ICAO codes.
- **Interactive Vector Map Tiles:**
  - MapLibre Native loads vector map styles and tiles directly from OpenStreetMap-derived public tile endpoints (CARTO / OpenFreeMap).
- **Optional App Updates (`github` Direct-Download Flavor Only):**
  - The GitHub/Obtainium build checks `https://api.github.com/repos/stevebrajesh9/SkyPulse/releases/latest` for new release APKs and verifies SHA-256 and signing-key compatibility (including Android v3 proof-of-rotation signing lineage, `minSdk = 31`) locally before launching the installer. The Google Play build completely disables in-app update checks and removes `REQUEST_INSTALL_PACKAGES`; `ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION` are stripped across all builds.

---

## 5. Android Auto Backup Allow-List

SkyPulse uses an explicit Android Auto Backup and Device-to-Device transfer allow-list (`backup_rules.xml` and `data_extraction_rules.xml`):

- **Included:** Only your flight logbook (`skypulse_flights_v2.json`).
- **Excluded:** Android Keystore secrets (`skypulse_key_v1.bin`), encrypted API keys, cached files, and WebView data are strictly excluded from cloud backups and device transfers.

---

## 6. Permissions Used

- `INTERNET`: Required to fetch public aviation telemetry, airport weather, vector map tiles, and optional AirLabs schedules over HTTPS.
- `POST_NOTIFICATIONS` & `POST_PROMOTED_NOTIFICATIONS`: Optional; used to display active flight progress notifications, Android Live Updates, and Samsung Now Bar pills.
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE`: Used while actively tracking a live flight notification so progress updates stay accurate during long-haul flights.
- `RECEIVE_BOOT_COMPLETED` & `SCHEDULE_EXACT_ALARM`: Optional; restores scheduled live tracking wakeups after a device reboot (`SCHEDULE_EXACT_ALARM` is optional on Android 14+ and gracefully falls back to buffered inexact alarms + `WorkManager`; `USE_EXACT_ALARM` is never declared).
- `READ_CALENDAR`: Optional, runtime opt-in only; used strictly on-device when you trigger Calendar flight import.
- `REQUEST_INSTALL_PACKAGES`: Included **only** in the direct GitHub / Obtainium distribution build for user-initiated APK updates; **removed** from Google Play and Beta builds.
- `ACCESS_COARSE_LOCATION` & `ACCESS_FINE_LOCATION`: SkyPulse never requests or uses device location. These transitive MapLibre permissions are explicitly **removed** across all distribution builds via `tools:node="remove"`.

---

## 7. Data Deletion & User Control

Because SkyPulse stores all data locally on your device and runs no remote servers, you have complete, immediate control over your data:

- **Delete individual flights:** Swipe or delete any flight directly inside the app.
- **Remove your AirLabs API key:** Open **Settings → AirLabs Live Feed → Clear** to wipe the encrypted key immediately.
- **Delete all app data:** Use Android **Settings → Apps → SkyPulse → Storage → Clear storage**, or uninstall the app. If Android Auto Backup is enabled on your device, you may also delete cloud app backups from your Google Account / device backup settings.

---

## 8. Children's Privacy

SkyPulse does not knowingly collect personal information from children or any other users.

---

## 9. Changes to This Policy

Material updates to this privacy policy will be published at this URL alongside the corresponding SkyPulse release notes.

---

## 10. Contact

For privacy questions, security disclosures, or data-handling inquiries, please open an issue or review the **Source-Available (PolyForm Noncommercial 1.0.0)** code at:

- **GitHub Repository:** [https://github.com/stevebrajesh9/SkyPulse](https://github.com/stevebrajesh9/SkyPulse)
- **Issue Tracker:** [https://github.com/stevebrajesh9/SkyPulse/issues](https://github.com/stevebrajesh9/SkyPulse/issues)
