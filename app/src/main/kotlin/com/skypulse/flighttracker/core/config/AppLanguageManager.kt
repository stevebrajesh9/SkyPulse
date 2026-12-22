package com.skypulse.flighttracker.core.config

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.compose.runtime.Immutable
import com.skypulse.flighttracker.feature.widget.receivers.SkyPulseFlightWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Represents a selectable display language shown in Settings -> Appearance & Performance -> Language.
 * A `null` [tag] represents Android's System Default language.
 */
@Immutable
data class AppLanguageOption(
    val tag: String?,
    val nativeName: String
)

/**
 * Zero-bloat native Android 14+ (API 34+) per-app language manager backed directly by
 * [LocaleManager]. No AppCompatActivity, no ML Kit, no network API, and no manual
 * `activity.recreate()` (Android recreates automatically when `applicationLocales` changes).
 */
object AppLanguageManager {
    private val widgetRefreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Supported BCP-47 tags matching `app/build.gradle.kts` `androidResources.localeFilters`. */
    const val TAG_ENGLISH = "en"
    const val TAG_SPANISH = "es"
    const val TAG_FRENCH = "fr"
    const val TAG_GERMAN = "de"
    const val TAG_PORTUGUESE_BR = "pt-BR"
    const val TAG_HINDI = "hi"
    const val TAG_MALAYALAM = "ml"
    const val TAG_JAPANESE = "ja"
    const val TAG_SIMPLIFIED_CHINESE = "zh-Hans"

    /** Ordered list of the 9 supported languages displayed in their native autonyms. */
    val supportedLanguages: List<AppLanguageOption> = listOf(
        AppLanguageOption(TAG_ENGLISH, "English"),
        AppLanguageOption(TAG_SPANISH, "Español"),
        AppLanguageOption(TAG_FRENCH, "Français"),
        AppLanguageOption(TAG_GERMAN, "Deutsch"),
        AppLanguageOption(TAG_PORTUGUESE_BR, "Português"),
        AppLanguageOption(TAG_HINDI, "हिन्दी"),
        AppLanguageOption(TAG_MALAYALAM, "മലയാളം"),
        AppLanguageOption(TAG_JAPANESE, "日本語"),
        AppLanguageOption(TAG_SIMPLIFIED_CHINESE, "简体中文")
    )

    private val supportedTags: Set<String> = supportedLanguages.mapNotNullTo(LinkedHashSet()) { it.tag }

    /**
     * Pure-Kotlin BCP-47 language/script matcher (safe for JVM unit tests without Android types).
     * Never uses exact `Locale.SIMPLIFIED_CHINESE ==` checks: matches `zh-Hans-CN`, `zh-CN`,
     * `zh-SG` -> `"zh-Hans"` while leaving Traditional Chinese (`zh-Hant`, `zh-TW`, `zh-HK`)
     * unmatched (`null`). Matches `pt-BR`, `pt_BR`, `pt` -> `"pt-BR"`.
     */
    fun resolveSupportedTag(rawLanguageTag: String?): String? {
        val cleaned = rawLanguageTag?.trim()?.replace('_', '-')?.takeIf { it.isNotEmpty() } ?: return null
        if (cleaned in supportedTags) return cleaned

        val parts = cleaned.split('-').filter { it.isNotEmpty() }
        val lang = parts.getOrNull(0)?.lowercase(Locale.US) ?: return null
        val script = parts.getOrNull(1)?.takeIf { it.length == 4 }?.lowercase(Locale.US)
        val region = parts.drop(1).firstOrNull { it.length == 2 }?.uppercase(Locale.US)

        return when (lang) {
            "zh" -> when {
                script == "hans" -> TAG_SIMPLIFIED_CHINESE
                script == "hant" -> null
                region == "CN" || region == "SG" -> TAG_SIMPLIFIED_CHINESE
                region == "TW" || region == "HK" || region == "MO" -> null
                else -> null
            }
            "pt" -> TAG_PORTUGUESE_BR
            "en" -> TAG_ENGLISH
            "es" -> TAG_SPANISH
            "fr" -> TAG_FRENCH
            "de" -> TAG_GERMAN
            "hi" -> TAG_HINDI
            "ml" -> TAG_MALAYALAM
            "ja" -> TAG_JAPANESE
            else -> null
        }
    }

    /** Returns the active supported BCP-47 tag from [LocaleManager], or `null` for System Default. */
    fun getSelectedLanguageTag(context: Context): String? {
        val localeManager = context.getSystemService(LocaleManager::class.java) ?: return null
        val locales = localeManager.applicationLocales
        if (locales.isEmpty) return null
        return resolveSupportedTag(locales[0]?.toLanguageTag())
    }

    /** Returns the matching [AppLanguageOption] for the active locale, or `null` for System Default. */
    fun getSelectedOption(context: Context): AppLanguageOption? {
        val tag = getSelectedLanguageTag(context) ?: return null
        return supportedLanguages.firstOrNull { it.tag == tag }
    }

    /**
     * Applies the chosen language tag (or `null` for System Default) via Android 14+ [LocaleManager]
     * and refreshes all Glance home-screen widgets asynchronously.
     */
    fun setAppLanguage(context: Context, languageTag: String?) {
        val localeManager = context.getSystemService(LocaleManager::class.java) ?: return
        val normalized = resolveSupportedTag(languageTag)
        val targetList = if (normalized == null) {
            LocaleList.getEmptyLocaleList()
        } else {
            LocaleList.forLanguageTags(normalized)
        }
        localeManager.applicationLocales = targetList

        val appCtx = context.applicationContext
        widgetRefreshScope.launch {
            runCatching { SkyPulseFlightWidget.updateAllWidgets(appCtx) }
        }
    }

    /**
     * Returns a [Context] configured with the app's active per-app locale (if explicitly set).
     * Useful in Glance widgets and background notification builders right after locale changes.
     */
    fun localizedContext(context: Context): Context {
        val tag = getSelectedLanguageTag(context) ?: return context
        val targetLocale = Locale.forLanguageTag(tag)
        val config = Configuration(context.resources.configuration).apply {
            setLocales(LocaleList(targetLocale))
        }
        return context.createConfigurationContext(config)
    }
}
