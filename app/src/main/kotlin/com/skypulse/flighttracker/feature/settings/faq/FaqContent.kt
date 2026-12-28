package com.skypulse.flighttracker.feature.settings.faq

import androidx.compose.runtime.Immutable

@Immutable
data class FaqItem(
    val id: String,
    val question: String,
    val answer: String
)

@Immutable
data class FaqCategory(
    val id: String,
    val title: String,
    val items: List<FaqItem>
)

/**
 * Pure-Kotlin catalog of practical user questions explaining how SkyPulse works
 * and why key architectural, privacy, and telemetry decisions were made.
 */
object FaqCatalog {

    val categories: List<FaqCategory> = listOf(
        FaqCategory(
            id = "cost_accounts_privacy",
            title = "COST, ACCOUNTS & PRIVACY",
            items = listOf(
                FaqItem(
                    id = "why_sign_in_zero_cost",
                    question = "I thought SkyPulse was \$0/month — why does it ask to sign in to AirLabs?",
                    answer = "SkyPulse itself is 100% free with zero subscriptions, ads, or paid servers. Live ADS-B radar, airport weather, offline maps, boarding-pass scanning, widgets, and manual flights all work without signing in. AirLabs is an optional, free personal API key (1,000 requests/month) that unlocks airline schedules, gates, terminals, and delay feeds — you connect directly to your own free AirLabs account, never a SkyPulse account."
                ),
                FaqItem(
                    id = "why_no_google_auth",
                    question = "Why is there no Google Sign-In or cloud account sync for now?",
                    answer = "SkyPulse follows a strict \$0/month rule with zero paid cloud backends or user databases to host accounts. Keeping your flights locally on-device avoids server costs and account tracking while still letting Android Auto Backup preserve your flight logbook automatically — and you can export or share a .CSV backup anytime in Settings."
                ),
                FaqItem(
                    id = "airlabs_waitlist_and_google_login",
                    question = "Why did AirLabs mention a waitlist or not let me use Google Sign-In in-app?",
                    answer = "AirLabs occasionally queues new free-tier registrations and emails an activation link — tap Open Email to check your inbox. Google also blocks OAuth inside embedded app WebViews for security, so if you created your AirLabs account with Google, sign in via your external browser, copy your API key, and return to SkyPulse to auto-capture it."
                ),
                FaqItem(
                    id = "why_no_gps",
                    question = "Why does SkyPulse never ask for GPS or location permissions?",
                    answer = "Location permissions are intentionally stripped from the app manifest. SkyPulse tracks aircraft using public ADS-B receivers and calculates airport local times from bundled offline timezone data, so it never needs to know where you are."
                ),
                FaqItem(
                    id = "where_data_stored",
                    question = "Where are my flights and API keys stored?",
                    answer = "Your flight logbook is saved locally in atomic JSON storage (included in Android Auto Backup). Optional AirLabs and OAG API keys are encrypted on-device with Android Keystore AES-GCM and excluded from cloud backups."
                ),
                FaqItem(
                    id = "move_to_new_phone",
                    question = "How do I move my flight history to a new phone?",
                    answer = "Android Auto Backup restores your saved flights automatically when you sign into the same Google device backup on a new phone. For a guaranteed manual transfer, open Settings → Data, Backup & Sync → Export .CSV, save or share the file, and import it on your new device."
                ),
                FaqItem(
                    id = "what_works_offline",
                    question = "What works offline in Airplane Mode versus online?",
                    answer = "Offline: your saved flights, boarding-pass barcode (Gate Mode), offline aircraft specs, bundled world map coastlines, airport local-time clocks, Passport stats, layover alerts, OCR/barcode scanning, and skypulse://import links. Online: live ADS-B radar positions, METAR weather updates, aircraft photos, vector map tiles, and AirLabs/OAG schedule lookups."
                ),
                FaqItem(
                    id = "analytics_ads_tracking",
                    question = "Does SkyPulse collect analytics, crash telemetry, or show ads?",
                    answer = "No. SkyPulse has zero ad SDKs, zero analytics trackers, and zero third-party telemetry beacons. Network calls only happen when fetching public radar, weather, map tiles, or optional schedule lookups."
                ),
                FaqItem(
                    id = "polyform_license",
                    question = "Is SkyPulse open source, and what does PolyForm Noncommercial 1.0.0 mean?",
                    answer = "SkyPulse is source-available on GitHub under the PolyForm Noncommercial 1.0.0 license. Anyone can inspect the code, verify privacy claims, and use or build it for personal non-commercial use, while commercial resale or re-branding is prohibited."
                ),
                FaqItem(
                    id = "android14_arm64_only",
                    question = "Why does SkyPulse require Android 12+ and 64-bit (arm64-v8a) devices?",
                    answer = "Targeting Android 12+ (API 31+) and arm64-v8a brings real RenderEffect frosted glass, hardware display corner radii, and 16 KB page alignment to modern devices — while progressively unlocking native per-app LocaleManager on Android 13+, enhanced haptics on Android 14+, and promoted Live Updates / Samsung Now Bar on Android 16+ without carrying heavy 32-bit/x86 binaries."
                ),
                FaqItem(
                    id = "calendar_privacy",
                    question = "Does Calendar Scan or Add to Calendar read or modify my private events?",
                    answer = "Calendar Scan only runs on-device when you tap it and only looks for flight patterns after you grant read permission. Adding a flight to Calendar opens your system Calendar app with a pre-filled draft via Android's standard insert intent — SkyPulse never asks for Calendar write permission."
                )
            )
        ),
        FaqCategory(
            id = "using_app_ui_guide",
            title = "USING THE APP & UI GUIDE",
            items = listOf(
                FaqItem(
                    id = "weather_local_time_pills",
                    question = "What are the weather and time pills on the boarding card?",
                    answer = "Each flight displays symmetric origin and destination pills showing live NOAA/FAA METAR temperature alongside each airport's live local time. Tap either pill to open the full Airport Weather sheet (wind, visibility, flight category, and raw METAR). In Airplane Mode, both local clocks still tick accurately offline."
                ),
                FaqItem(
                    id = "overnight_badges",
                    question = "What do the small ⁺¹, ⁺², or ⁻¹ badges next to arrival times mean?",
                    answer = "They show calendar-day offsets in the destination airport's local timezone. For example, ⁺¹ means you land the following calendar day, while ⁻¹ appears on eastbound flights that cross the International Date Line."
                ),
                FaqItem(
                    id = "checkin_open_cue",
                    question = "What does the \"Check-in open\" cue on the boarding card mean?",
                    answer = "Between 24 hours and 3 hours before a scheduled flight, SkyPulse automatically adds a subtle \"Check-in open\" prefix next to your departure countdown so you remember to check in online and pick your seat as soon as the 24-hour window opens."
                ),
                FaqItem(
                    id = "interactive_card_chips",
                    question = "What happens when I tap the aircraft chip, barcode icon, or booking ref (PNR)?",
                    answer = "Tap the aircraft/tail chip to open Your Plane with offline aircraft specs and an ADSBdb photo when available. Tap the barcode icon to open Gate Mode for an offline full-brightness Aztec/QR/PDF417 boarding pass. Tap your booking ref (PNR) chip to copy it to your clipboard in one tap."
                ),
                FaqItem(
                    id = "gate_mode_brightness",
                    question = "Why does Gate Mode turn up screen brightness?",
                    answer = "Airport e-gates and handheld laser scanners often struggle with dim OLED screens. Opening Gate Mode temporarily boosts brightness and renders a high-contrast offline barcode so you can scan quickly, then restores your normal brightness when closed."
                ),
                FaqItem(
                    id = "copy_summary_and_calendar",
                    question = "How do I copy a flight summary for WhatsApp/SMS or add a flight to Calendar?",
                    answer = "Long-press any flight in the Passport tab to open Trip Actions. Tap Copy Flight Summary to copy a clean one-line itinerary (route, date, times, terminal, gate — with seat and PNR kept private) for family or pickup drivers, or tap Add to Calendar to save it directly in your Calendar app."
                ),
                FaqItem(
                    id = "layover_chips",
                    question = "What are the slim layover chips between flights?",
                    answer = "When two consecutive flights connect at the same airport, SkyPulse automatically computes the connection duration, shows terminal changes (such as T3 → T1), and highlights tight or missed connections."
                ),
                FaqItem(
                    id = "inbound_late_banner",
                    question = "What is the \"Inbound plane running late\" banner on the boarding card?",
                    answer = "When live telemetry detects that the physical aircraft flying your leg is arriving late from its previous flight, SkyPulse surfaces an early amber heads-up even before the airline posts an official gate delay."
                ),
                FaqItem(
                    id = "gestures_edit_shortcuts",
                    question = "How do I open the Map quickly, edit a flight, or use app shortcuts?",
                    answer = "Pull down from the top of the Flights screen to glide straight into the Map. To edit, share, or delete a trip, long-press any flight in the Passport tab (this keeps the main Flights screen clean). You can also long-press the SkyPulse app icon on your home screen for Search Flight, Scan Ticket, and Live Map shortcuts."
                ),
                FaqItem(
                    id = "auto_focus_upcoming",
                    question = "Why does the Flights tab automatically jump to my soonest upcoming flight?",
                    answer = "On launch — or when a trip enters its pre-departure live window — SkyPulse automatically focuses your most imminent active or upcoming flight so your boarding pass is ready without scrolling. You can still tap any other trip in MY FLIGHTS afterward."
                ),
                FaqItem(
                    id = "undo_accidental_delete",
                    question = "What if I delete a flight by accident?",
                    answer = "Right after deleting a flight, a status banner pops up with a one-tap UNDO button for 6 seconds so you can restore the exact flight immediately."
                ),
                FaqItem(
                    id = "home_screen_widgets",
                    question = "What are the 4 Home Screen widgets (2×1, 2×2, 4×2, 4×3)?",
                    answer = "SkyPulse includes four Glance widgets ranging from a compact 2×1 stadium pill to a 4×3 expanded boarding banner. Add one from your launcher's widget picker and choose its style (Glass, Black, White, REDdOt, or System) on the configuration screen."
                ),
                FaqItem(
                    id = "blank_gate_terminal_belt",
                    question = "Why is a flight's gate, terminal, or baggage belt blank (\"—\")?",
                    answer = "Airlines typically assign gates and baggage belts only a few hours before departure or shortly before landing. Free keyless ADS-B feeds do not carry airport terminal data, so gate, terminal, and belt slots populate automatically when AirLabs has them or when you scan/edit the flight."
                ),
                FaqItem(
                    id = "tablet_landscape_layout",
                    question = "How does SkyPulse adapt to tablets in landscape mode?",
                    answer = "On wide landscape screens, Flights switches to a split-pane view keeping the live route map unobstructed on the left while placing the boarding card and a 2-column flight grid on the right, and sheets center cleanly instead of stretching edge-to-edge."
                ),
                FaqItem(
                    id = "offline_map_mode",
                    question = "Why does the Map still work in Airplane Mode?",
                    answer = "SkyPulse bundles offline world coastlines, airport coordinates, and airline directories inside the app. When vector map tiles cannot be reached, it seamlessly falls back to its built-in offline world map."
                ),
                FaqItem(
                    id = "why_24h_clock_default",
                    question = "Why does SkyPulse use a 24-hour clock by default?",
                    answer = "Airlines, boarding passes, and flight boards worldwide use 24-hour time (14:30) to prevent AM/PM mistakes across timezones. You can switch to 12-hour AM/PM anytime in Settings → Appearance & Performance → 24-Hour Clock."
                )
            )
        ),
        FaqCategory(
            id = "adding_scanning_importing",
            title = "ADDING, SCANNING & IMPORTING FLIGHTS",
            items = listOf(
                FaqItem(
                    id = "route_only_manual_entry",
                    question = "Why did tapping a search result open Manual Entry instead of saving immediately?",
                    answer = "Without AirLabs or OAG connected, SkyPulse's keyless Layer 2 lookup knows the airline and route airports (Origin → Destination) but not exact departure times. Rather than saving a placeholder time, it pre-fills Manual Entry so you can enter the real schedule."
                ),
                FaqItem(
                    id = "codeshare_deduplication",
                    question = "Why does a search result show a codeshare flight number alongside the operating airline?",
                    answer = "Partner airlines often sell seats on the same physical plane under multiple flight numbers. SkyPulse automatically groups codeshares together, prefers the actual operating carrier so live radar matches the real aircraft, and displays the codeshare numbers for reference."
                ),
                FaqItem(
                    id = "flight_number_formats",
                    question = "Do I need a space in flight numbers like SQ 509 vs SQ509?",
                    answer = "Either format works. SkyPulse normalizes IATA codes (like SQ 509, 6E 1457, BA 117), maps ICAO callsigns using its bundled airline directory, and even tolerates minor city or airport typos."
                ),
                FaqItem(
                    id = "ticket_ocr_privacy",
                    question = "How does Ticket / PDF scanning work, and does it upload my boarding pass?",
                    answer = "Scanning runs 100% on-device using ML Kit barcode (IATA BCBP) and spatial text recognition (OCR) for photos, screenshots, and multi-leg PDFs. Your ticket is never uploaded to any server."
                ),
                FaqItem(
                    id = "multi_leg_pdf_import",
                    question = "Can I scan a multi-leg PDF itinerary with different airlines?",
                    answer = "Yes. SkyPulse's 5-stage spatial OCR reconstructs itinerary tables, filters out check-in decoy times and fare boilerplate, detects each connecting leg, and presents a checklist where you can select which legs to import."
                ),
                FaqItem(
                    id = "share_sheet_intake",
                    question = "Can I share a ticket, PDF, CSV, or booking email into SkyPulse from another app?",
                    answer = "Yes. Tap Share in Gmail, Files, WhatsApp, or your browser and pick SkyPulse — it automatically detects boarding-pass images/PDFs, .CSV files, skypulse://import links, or pasted booking confirmation text."
                ),
                FaqItem(
                    id = "smart_merge_rescan",
                    question = "What happens if I re-scan or re-import a flight I already added?",
                    answer = "Smart Merge detects matching saved flights and enriches missing fields — like Seat, Gate, Terminal, Boarding Time, PNR, or Aircraft — without creating duplicates or wiping live radar data."
                ),
                FaqItem(
                    id = "csv_import_export",
                    question = "Which trip logs can I import, and why is Export .CSV only in Settings?",
                    answer = "Import & Sync natively reads Flighty, byAir, myFlightradar24, and standard .CSV exports, plus on-device Calendar scans and pasted booking emails. Export .CSV lives exclusively in Settings → Data, Backup & Sync to keep the main screens uncluttered."
                ),
                FaqItem(
                    id = "share_link_privacy",
                    question = "What is included when I share a skypulse://import flight link?",
                    answer = "Share links are encoded directly into the URL and work completely offline with zero servers. For privacy, your seat number and booking reference (PNR) are stripped by default unless you opt in on the Share sheet."
                ),
                FaqItem(
                    id = "dst_and_timezones",
                    question = "How does SkyPulse handle Daylight Saving Time and multi-timezone flights?",
                    answer = "Every flight stores exact UTC instants (epoch milliseconds) internally, and each airport maps to its real IANA ZoneId in the bundled airport database. Departure, arrival, overnight badges, and layovers automatically stay accurate across DST switches."
                )
            )
        ),
        FaqCategory(
            id = "live_updates_permissions",
            title = "LIVE UPDATES, NOW BAR & PERMISSIONS",
            items = listOf(
                FaqItem(
                    id = "auto_live_lead_time_quota",
                    question = "How does Auto Live Updates (3h–24h) work without burning my AirLabs quota?",
                    answer = "Auto Live Updates arms tracking ahead of departure at your chosen lead window (3h, 6h, 12h, or 24h). Early windows poll lightly (every 120 min from T−24h to T−6h, and 60 min from T−6h to T−3h), and once airborne SkyPulse relies on free keyless ADS-B radar so your 1,000/month AirLabs quota stays safe."
                ),
                FaqItem(
                    id = "now_bar_vs_live_updates",
                    question = "What is the difference between Android Live Updates and Samsung One UI Now Bar?",
                    answer = "On Android 16+, SkyPulse posts native promoted Live Updates (Notification.ProgressStyle) on your lock screen and status bar. On supported Samsung Galaxy devices, One UI automatically elevates that same promoted notification into the Now Bar pill."
                ),
                FaqItem(
                    id = "exact_alarm_battery_fallback",
                    question = "Why does Settings mention Exact Alarms, Battery Unrestricted, and a 1-tap alert?",
                    answer = "Android restricts apps from starting foreground services in the background. Granting either Exact Alarms or Battery Unrestricted allows hands-free starts right on time. If neither is enabled, SkyPulse schedules a buffered backup and posts a 1-tap Start Live Tracking alert so you can launch it instantly."
                ),
                FaqItem(
                    id = "persistent_fgs_notification",
                    question = "Why does Android show an ongoing notification while Live Tracking is active?",
                    answer = "Android requires any app performing live background flight updates to display a visible foreground notification. That same ongoing notification is what powers the Lock Screen progress bar and Samsung One UI Now Bar."
                ),
                FaqItem(
                    id = "reboot_and_timezone_resync",
                    question = "What happens to scheduled Live Updates if my phone restarts or changes timezone?",
                    answer = "SkyPulse listens for device reboot, app update, and timezone-change events and automatically re-arms your upcoming flight wakes so nothing is missed while traveling."
                ),
                FaqItem(
                    id = "stop_live_early",
                    question = "How do I stop an active Live Update or Now Bar notification early?",
                    answer = "Expand the Live Flight notification and tap Stop, or stop it from Settings → Power-User Tools. Live Tracking also ends automatically about an hour after landing."
                ),
                FaqItem(
                    id = "estimated_vs_live_radar",
                    question = "Why does a flight say ESTIMATED or show no live altitude and speed yet?",
                    answer = "Live position, altitude, and ground speed come from community ADS-B receivers (adsb.lol, adsb.fi, OpenSky). Aircraft appear once their transponder is active in receiver range; before then or over remote oceans, SkyPulse smoothly estimates progress from the schedule."
                ),
                FaqItem(
                    id = "ocean_radar_gaps",
                    question = "Why do transoceanic flights sometimes stop updating mid-flight?",
                    answer = "Ground-based ADS-B antennas generally reach about 200–250 miles offshore. When your aircraft flies over the middle of an ocean out of receiver range, SkyPulse keeps the route arc smoothly progressing from your last fix and scheduled arrival time until coast coverage resumes."
                )
            )
        ),
        FaqCategory(
            id = "power_user_oag",
            title = "POWER-USER MODE, OAG & BACKUP KEY",
            items = listOf(
                FaqItem(
                    id = "what_is_power_user_mode",
                    question = "What is Power-User Mode and how do I unlock or hide it?",
                    answer = "Tap the Version row in Settings → About 5 times within 3 seconds to unlock the collapsible Power-User Tools section. It keeps advanced API keys, demo tools, and cache controls tucked away from everyday Settings. Hiding it keeps any saved keys intact until you clear them."
                ),
                FaqItem(
                    id = "what_is_oag",
                    question = "What is OAG Flight Info API, and why use it with AirLabs?",
                    answer = "AirLabs' free live /schedules endpoint only looks roughly 10 hours ahead, falling back to recurring route tables for later dates. OAG offers 1,000 free calls/month for exact future-date schedules — when added in Power-User Tools, SkyPulse queries OAG first for tomorrow and future dates, then falls back to AirLabs."
                ),
                FaqItem(
                    id = "secondary_airlabs_key",
                    question = "What is the Secondary AirLabs Key (Auto-Failover)?",
                    answer = "An optional second free AirLabs API key (+1,000 requests/month) stored in Power-User Tools. If your primary key hits its monthly quota or a rate limit, SkyPulse fails over to your backup key automatically."
                ),
                FaqItem(
                    id = "provider_fallback_order",
                    question = "How does SkyPulse choose between OAG, AirLabs, and keyless radar?",
                    answer = "For live airborne positions, SkyPulse always tries free keyless ADS-B first (adsb.lol → adsb.fi → OpenSky). For future-date schedule searches, it checks OAG first (if configured), then Primary AirLabs, auto-fails over to Secondary AirLabs on HTTP 429/quota exhaustion, and falls back to keyless Layer 2 route lookup."
                ),
                FaqItem(
                    id = "cache_ttl_policy",
                    question = "Why are route tables cached for 7 days and weather (METAR) for 25 minutes?",
                    answer = "Caching airline route schedules for 7 days and METAR observations for 25 minutes keeps searches snappy and protects your free monthly API quotas. You can clear both caches anytime inside Power-User Tools."
                ),
                FaqItem(
                    id = "demo_sim_cache_tools",
                    question = "What do Sample Flights, Sim Live, and Clear Cache do?",
                    answer = "Load Sample Flights adds upcoming plus 2024–2026 history trips so you can preview Passport stats and filters; Delete Samples removes only demo trips and leaves your real flights untouched. Sim Live simulates a live flight in the Now Bar, and Clear Route & Weather Cache forces fresh lookups without deleting flights."
                )
            )
        ),
        FaqCategory(
            id = "themes_icons_performance_builds",
            title = "THEMES, ICONS, PERFORMANCE & BUILDS",
            items = listOf(
                FaqItem(
                    id = "what_is_reddot_theme",
                    question = "What is the REDdOt theme?",
                    answer = "REDdOt is a high-contrast pure OLED black theme paired with crisp monochrome cards, hairlines, crimson (#D71921) route arcs, and red signal accents inspired by minimalist hardware design. Select it anytime in Settings → Appearance & Performance → Theme."
                ),
                FaqItem(
                    id = "reddot_widget_theme",
                    question = "Does the REDdOt theme also work on the 4 Home Screen widgets?",
                    answer = "Yes. When adding or reconfiguring any of the 4 Home Screen widgets (2×1, 2×2, 4×2, 4×3), pick REDdOt in the Widget Appearance screen for a pure #000000 OLED surface with a subtle crimson border and #D71921 accents."
                ),
                FaqItem(
                    id = "app_icon_chooser",
                    question = "How do I change the app icon, and can I mix any icon with any theme?",
                    answer = "Open Settings → Appearance & Performance → App Icon (it stays collapsed by default to keep Settings tidy). Choose between White (black plane on white), Black (white plane on black), or REDdOt (red plane on black). Your icon choice is completely independent of your in-app theme."
                ),
                FaqItem(
                    id = "icon_switch_launcher_refresh",
                    question = "Why does switching the app icon take a moment or briefly update my home screen?",
                    answer = "Android switches icons by toggling launcher activity aliases. Some launchers (such as One UI Home or Pixel Launcher) take a second or two to redraw the new icon or may move a pinned icon back to the app drawer. Your flights, widgets, and shortcuts stay completely untouched."
                ),
                FaqItem(
                    id = "haptic_feedback_toggle",
                    question = "How do I turn off vibration / haptic feedback?",
                    answer = "Open Settings → Appearance & Performance and switch off Haptic Feedback. That immediately mutes tactile ticks across the bottom glass bar, PNR/summary copy, and sheet actions without changing your system settings."
                ),
                FaqItem(
                    id = "per_app_language",
                    question = "How do I change SkyPulse's language without changing my phone's language?",
                    answer = "On Android 13+, open Settings → Appearance & Performance → Language and choose from System Default or 16 native languages (English, Español, Français, Deutsch, Português, Italiano, Türkçe, Русский, العربية, हिन्दी, മലയാളം, Bahasa Indonesia, 한국어, 日本語, 简体中文, 繁體中文). SkyPulse uses Android's native LocaleManager and refreshes widgets automatically. On Android 12, SkyPulse follows your system language."
                ),
                FaqItem(
                    id = "performance_toggles",
                    question = "What do Reduce Glass Blur, Simpler Animations, Battery Saver, and Extra Contrast do?",
                    answer = "Reduce Glass Blur swaps real-time Haze blur for clean translucent surfaces and caps the map at 60 fps. Simpler Animations disables decorative springs and the cold-start takeoff overlay. Battery Saver caps the map at 30 fps, slows the clock ticker to 60 s, and halves airborne radar polling. Extra Contrast boosts text and border legibility across Light, Dark, and REDdOt themes."
                ),
                FaqItem(
                    id = "passport_completed_only",
                    question = "Why do my Passport totals differ from my total saved flights?",
                    answer = "Passport hero stats (distance, hours, airports, airlines, countries, and breakdowns) count completed/landed flights only so upcoming bookings do not inflate your flown history. Tap any Year, Airline, Aircraft, or Airport chip — or any breakdown row — to filter."
                ),
                FaqItem(
                    id = "three_build_flavors",
                    question = "What is the difference between the GitHub, Play Store, and Beta builds?",
                    answer = "The GitHub build includes SkyPulse's built-in SHA-256 verified OTA updater. The Play Store build uses Google Play In-App Updates and omits the install-packages permission. SkyPulse Beta installs side-by-side under a separate package ID so you can test upcoming releases without affecting your main logbook."
                ),
                FaqItem(
                    id = "closed_testing_and_ota",
                    question = "How do I join Google Play Closed Testing or verify GitHub updates?",
                    answer = "In Settings → About, expand Google Play Closed Testing to join the tester Google Group and opt in on Play. On the GitHub build, Check for Updates downloads directly from GitHub Releases and verifies the APK's SHA-256 checksum before installing."
                ),
                FaqItem(
                    id = "report_bug_or_roadmap",
                    question = "Are Wear OS or iOS versions planned, and where can I report bugs?",
                    answer = "A Wear OS companion is listed under Future Releases & Projects in Settings → About. There is no iOS app planned at this time because SkyPulse is focused on deep Android 12–17+ / One UI integration. Open the GitHub Repository link in Settings → About to report bugs, wrong airport data, or feature ideas."
                )
            )
        )
    )

    val allItems: List<FaqItem> = categories.flatMap { it.items }

    /** Pure-Kotlin case-insensitive token search across category title, question, and answer. */
    fun filter(query: String): List<FaqCategory> {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return categories
        return categories.mapNotNull { category ->
            val catTitleLower = category.title.lowercase()
            val matched = category.items.filter { item ->
                val haystack = "$catTitleLower ${item.question.lowercase()} ${item.answer.lowercase()}"
                tokens.all { haystack.contains(it) }
            }
            if (matched.isEmpty()) null else category.copy(items = matched)
        }
    }
}
