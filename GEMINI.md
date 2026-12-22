---
description: SkyPulse workspace conventions, build/release guardrails, device targets, and UI reuse rules.
---

# SkyPulse Project Rules

## Architecture & UI Reuse
- Reuse existing core UI/motion primitives instead of reimplementing them:
  - `SkyPulseMotion` & `SkyPulseMotionSpec` in `ui/theme/Motion.kt` (120 Hz springs, `EaseOutCrisp` enter/exit, `EaseInOutTravel` A→B, `rubberBandOffset`, `LocalReducedBlur`, `LocalReducedMotion`, `bouncyPress`)
  - `SkyPulseColors` (`DarkSkyPulseColors` / `LightSkyPulseColors`) in `ui/theme/Color.kt`
  - `AppleSheetOverlay` in `ui/components/AppleSheet.kt` (replaces M3 `ModalBottomSheet`)
  - `SkyPulseUiKit.kt` for shared glass pills and surface chrome
  - `MapLibre` (`TextureView`) + `Haze` for maps and frosted overlays
- **Motion Engineering Playbook (Tartarotti & Kowalski):**
  - High-frequency utility transitions stay crisp and fast (≤ 250 ms, `utilitySpring()` with near-zero bounce).
  - Use `EaseOutCrisp` for user-initiated enter/exit and `EaseInOutTravel` for in-place A→B movement.
  - Keep animations interruptible with `VelocityTracker` / fling `initialVelocity` handoff; never block input.
  - Gate loops/durations with `LocalReducedMotion` and keep map pacing at monotonic 120 Hz (`8 ms`) normally (`16 ms` under reduced blur / battery saver).
  - Keep cold-start launch animations strictly one-shot (`ColdStartAnimationGuard`) and use subtle, non-blocking completion beats (e.g., radar sync checkmark).
- Keep light and dark themes visually verified (no light-mode border/shape artifacts).
- Flight route arcs and animated plane indicators must share the same curved path geometry in `FlightArcGeometry.kt` so they never drift apart.

## Device Targets & Live Notifications
- Primary hardware: Samsung Galaxy **S26 Ultra** and **S25 Ultra** (`arm64-v8a` only — omit `armeabi-v7a`, `x86`, `x86_64` to keep APKs slim).
- Live flight tracking notifications must stay compliant with **Samsung One UI Now Bar** / Live Notifications requirements.

## Release Hygiene
- **Three Release Flavors & Exact Parity (`githubRelease`, `betaRelease`, `playRelease`):**
  - **`githubRelease`** (`com.skypulse.flighttracker`, `"SkyPulse"`): GitHub Releases OTA (`ENABLE_IN_APP_UPDATER = true`), `REQUEST_INSTALL_PACKAGES` declared **exclusively** in `app/src/github/AndroidManifest.xml`, slim `arm64-v8a` APK signed with `skypulse-upload.jks` + v3.1 key-rotation lineage (`skypulse.lineage`).
  - **`playRelease`** (`com.skypulse.flighttracker`, `"SkyPulse"`): Google Play In-App Updates (`ENABLE_IN_APP_UPDATER = false`), NO `REQUEST_INSTALL_PACKAGES`, NO v3.1 lineage, signed `.aab`.
  - **`betaRelease`** (`com.skypulse.flighttracker.beta`, `"SkyPulse Beta"`): side-by-side test APK mirroring `play` (`ENABLE_IN_APP_UPDATER = false`), NO `REQUEST_INSTALL_PACKAGES`, NO v3.1 lineage, `arm64-v8a` APK signed with `skypulse-upload.jks`.
  - **Shared permissions across ALL 3 flavors:** optional `SCHEDULE_EXACT_ALARM` (no `USE_EXACT_ALARM` anywhere), and `ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION` stripped via `tools:node="remove"` in `app/src/main/AndroidManifest.xml` (transitive from MapLibre; app never reads GPS).
  - **Mandatory Build & Copy Rule:** On every release, build **all three** artifacts (`githubRelease` APK, `betaRelease` APK, `playRelease` AAB) and copy **both `betaRelease` APK and `playRelease` AAB** to `C:\Users\steve\Downloads\` (do **not** copy `githubRelease` APK to `Downloads`).
- Always increment `versionCode` and `versionName` cleanly on new releases and update `CHANGELOG.md`.
- GitHub release notes must include **Google Play Closed Testing** info and links (Google Group + Opt-In/Play + Play Store listing) at the very top.

## Docs & Cost Guardrails
- **`DESIGN.docx` is local-only** — never commit it to Git and never create/reference `DESIGN.md`.
- **Mandatory `DESIGN.docx` Rule:** Always inspect local-only `DESIGN.docx` before making major architecture, feature, permission, or release changes, and always update `DESIGN.docx` in-place (keeping valid OOXML) whenever features, architecture, permissions, or release rules change.
- Maintain the **`$0/month`** operational constraint (no paid backend services or required subscriptions).
