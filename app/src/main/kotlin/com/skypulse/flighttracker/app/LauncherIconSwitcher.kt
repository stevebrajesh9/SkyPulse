package com.skypulse.flighttracker.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.AppIconStyle

/**
 * Switches SkyPulse's home-screen launcher icon between White (default), Black, and REDdOt
 * via Android `<activity-alias>` entries while keeping [MainActivity] always enabled so widgets,
 * shortcuts, deep links, and live notifications continue working uninterrupted.
 */
object LauncherIconSwitcher {
    internal const val MANIFEST_NAMESPACE = "com.skypulse.flighttracker"
    internal const val ALIAS_WHITE = "IconWhite"
    internal const val ALIAS_BLACK = "IconBlack"
    internal const val ALIAS_RED_DOT = "IconRedDot"

    val allAliases: List<String> = listOf(ALIAS_WHITE, ALIAS_BLACK, ALIAS_RED_DOT)

    /** Pure-Kotlin alias lookup for deterministic JVM unit testing. */
    fun aliasFor(style: AppIconStyle): String = when (style) {
        AppIconStyle.WHITE -> ALIAS_WHITE
        AppIconStyle.BLACK -> ALIAS_BLACK
        AppIconStyle.RED_DOT -> ALIAS_RED_DOT
    }

    /** Returns the vector preview drawable matching the exact launcher icon art. */
    fun previewDrawableRes(style: AppIconStyle): Int = when (style) {
        AppIconStyle.WHITE -> R.drawable.ic_icon_preview_white
        AppIconStyle.BLACK -> R.drawable.ic_icon_preview_black
        AppIconStyle.RED_DOT -> R.drawable.ic_icon_preview_reddot
    }

    /** Returns the localized label string resource for [style]. */
    fun labelRes(style: AppIconStyle): Int = when (style) {
        AppIconStyle.WHITE -> R.string.icon_white
        AppIconStyle.BLACK -> R.string.icon_black
        AppIconStyle.RED_DOT -> R.string.icon_red_dot
    }

    /** Returns the short subtitle string resource describing [style]. */
    fun subtitleRes(style: AppIconStyle): Int = when (style) {
        AppIconStyle.WHITE -> R.string.icon_white_sub
        AppIconStyle.BLACK -> R.string.icon_black_sub
        AppIconStyle.RED_DOT -> R.string.icon_red_dot_sub
    }

    /**
     * Enables the `<activity-alias>` matching [style] and disables the others.
     * Safe on `github`, `play`, and `beta` (`applicationIdSuffix = ".beta"`) because the
     * component package uses `context.packageName` while the class name uses [MANIFEST_NAMESPACE].
     */
    fun apply(context: Context, style: AppIconStyle) {
        val targetAlias = aliasFor(style)
        val pm = context.packageManager
        val pkg = context.packageName
        // Enable target first so launchers never observe zero active LAUNCHER icons mid-switch.
        val ordered = listOf(targetAlias) + allAliases.filterNot { it == targetAlias }
        ordered.forEach { alias ->
            val component = ComponentName(pkg, "$MANIFEST_NAMESPACE.$alias")
            val desiredState = if (alias == targetAlias) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            val currentState = runCatching { pm.getComponentEnabledSetting(component) }.getOrNull()
            val alreadyEffective = when (currentState) {
                desiredState -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> {
                    val defaultEnabled = alias == ALIAS_WHITE
                    defaultEnabled == (alias == targetAlias)
                }
                else -> false
            }
            if (!alreadyEffective) {
                runCatching {
                    pm.setComponentEnabledSetting(component, desiredState, PackageManager.DONT_KILL_APP)
                }
            }
        }
    }
}
