package com.skypulse.flighttracker.app

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.AppLanguageManager
import com.skypulse.flighttracker.core.model.flight.Flight

/** Pure-Kotlin destination enum for launcher long-press shortcuts. */
enum class ShortcutDestination { SEARCH, SCAN, MAP }

/** Declarative descriptor for a dynamic launcher shortcut (unit-testable without Robolectric). */
data class ShortcutSpec(
    val id: String,
    val destination: ShortcutDestination,
    val shortLabel: String,
    val longLabel: String,
    val iconRes: Int,
    val rank: Int
)

/**
 * Dynamic app-icon long-press shortcuts registered via [ShortcutManagerCompat] with zero hardcoded
 * package names so they work identically on `com.skypulse.flighttracker` and `.beta`.
 *
 * Uses self-contained 48dp circular dark-slate + crisp white vector badges so icons remain
 * high-contrast on Samsung One UI Home (Light & Dark) and Pixel Launcher.
 */
object LauncherShortcuts {
    const val ID_SEARCH = "shortcut_search"
    const val ID_SCAN = "shortcut_scan"
    const val ID_MAP = "shortcut_map"

    const val ACTION_SHORTCUT = "com.skypulse.flighttracker.ACTION_SHORTCUT"
    const val EXTRA_SHORTCUT_ID = "skypulse_shortcut_id"

    /** Pure-Kotlin shortcut specification list. */
    fun shortcutSpecs(): List<ShortcutSpec> = listOf(
        ShortcutSpec(
            id = ID_SEARCH,
            destination = ShortcutDestination.SEARCH,
            shortLabel = "Search Flight",
            longLabel = "Search Flight",
            iconRes = R.drawable.ic_shortcut_search,
            rank = 0
        ),
        ShortcutSpec(
            id = ID_SCAN,
            destination = ShortcutDestination.SCAN,
            shortLabel = "Scan Ticket",
            longLabel = "Scan Boarding Pass or PDF",
            iconRes = R.drawable.ic_shortcut_scan,
            rank = 1
        ),
        ShortcutSpec(
            id = ID_MAP,
            destination = ShortcutDestination.MAP,
            shortLabel = "Live Map",
            longLabel = "Open Live Radar Map",
            iconRes = R.drawable.ic_shortcut_map,
            rank = 2
        )
    )

    /** Pure-Kotlin intent router helper for deterministic JVM unit testing. */
    fun resolveDestination(shortcutId: String?): ShortcutDestination? = when (shortcutId?.trim()) {
        ID_SEARCH -> ShortcutDestination.SEARCH
        ID_SCAN -> ShortcutDestination.SCAN
        ID_MAP -> ShortcutDestination.MAP
        else -> null
    }

    /** Convenience overload reading [EXTRA_SHORTCUT_ID] from an incoming [Intent]. */
    fun resolveDestination(intent: Intent?): ShortcutDestination? {
        if (intent == null) return null
        return resolveDestination(intent.getStringExtra(EXTRA_SHORTCUT_ID))
    }

    /** Registers and refreshes the 3 dynamic shortcuts cleanly on the owning package. */
    fun register(context: Context) {
        val locCtx = AppLanguageManager.localizedContext(context)
        val shortcuts = shortcutSpecs().map { spec ->
            val (shortRes, longRes) = when (spec.destination) {
                ShortcutDestination.SEARCH -> R.string.shortcut_search_short to R.string.shortcut_search_long
                ShortcutDestination.SCAN -> R.string.shortcut_scan_short to R.string.shortcut_scan_long
                ShortcutDestination.MAP -> R.string.shortcut_map_short to R.string.shortcut_map_long
            }
            buildShortcut(
                context = context,
                spec = spec.copy(
                    shortLabel = locCtx.getString(shortRes),
                    longLabel = locCtx.getString(longRes)
                )
            )
        }
        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
            // Ensure launchers with cached shortcut icons (e.g. One UI Home) refresh immediately on launch.
            ShortcutManagerCompat.updateShortcuts(context, shortcuts)
        }
    }

    private fun buildShortcut(context: Context, spec: ShortcutSpec): ShortcutInfoCompat {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_SHORTCUT
            putExtra(EXTRA_SHORTCUT_ID, spec.id)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return ShortcutInfoCompat.Builder(context, spec.id)
            .setShortLabel(spec.shortLabel)
            .setLongLabel(spec.longLabel)
            .setIcon(IconCompat.createWithResource(context, spec.iconRes))
            .setRank(spec.rank)
            .setIntent(intent)
            .build()
    }
}
