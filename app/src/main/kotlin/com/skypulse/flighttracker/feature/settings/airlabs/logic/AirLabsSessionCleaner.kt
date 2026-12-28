package com.skypulse.flighttracker.feature.settings.airlabs.logic

import android.graphics.Color as AndroidColor
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Abstraction over Android WebView/Cookie/WebStorage cleanup operations so
 * [purgeAirLabsWebViewSession] is deterministically unit-testable on the JVM.
 */
interface AirLabsWebViewCleaner {
    fun removeAllCookies()
    fun flushCookies()
    fun deleteWebStorage()
    fun clearCache()
    fun clearHistory()
    fun clearFormData()
}

/**
 * Purges all ephemeral AirLabs WebView cookies, DOM storage, cache, history, and form data.
 * Isolates each step so a single platform failure never skips subsequent cleanup steps.
 */
fun purgeAirLabsWebViewSession(cleaner: AirLabsWebViewCleaner): Boolean {
    var allSucceeded = true
    val steps: List<() -> Unit> = listOf(
        cleaner::removeAllCookies,
        cleaner::flushCookies,
        cleaner::deleteWebStorage,
        cleaner::clearCache,
        cleaner::clearHistory,
        cleaner::clearFormData
    )
    for (step in steps) {
        if (runCatching { step() }.isFailure) {
            allSucceeded = false
        }
    }
    return allSucceeded
}

/** Live Android [WebView] session purge invoked on [AuthStep.SUCCESS] and sheet dismiss/dispose. */
fun purgeAirLabsWebViewSession(webView: WebView?): Boolean =
    purgeAirLabsWebViewSession(
        object : AirLabsWebViewCleaner {
            override fun removeAllCookies() {
                CookieManager.getInstance().removeAllCookies(null)
            }

            override fun flushCookies() {
                CookieManager.getInstance().flush()
            }

            override fun deleteWebStorage() {
                WebStorage.getInstance().deleteAllData()
            }

            override fun clearCache() {
                webView?.clearCache(true)
            }

            override fun clearHistory() {
                webView?.clearHistory()
            }

            override fun clearFormData() {
                webView?.clearFormData()
            }
        }
    )

internal fun attachAuthBridge(webView: WebView, bridge: SkyPulseAuthJsBridge) {
    webView.addJavascriptInterface(bridge, "SkyPulseAuthBridge")
}

internal class SkyPulseAuthJsBridge(
    private val onCaptcha: () -> Unit,
    private val onConfirmation: () -> Unit,
    private val onKeyCaptured: (String) -> Unit,
    private val onMissingKey: () -> Unit,
    private val onError: (String) -> Unit,
    private val onUnexpected: (String) -> Unit,
    private val onWaitlist: () -> Unit = {}
) {
    @JavascriptInterface
    fun onCaptchaRequired() = onCaptcha()

    @JavascriptInterface
    fun onConfirmationNeeded() = onConfirmation()

    @JavascriptInterface
    fun onApiKeyCaptured(key: String) = onKeyCaptured(key)

    @JavascriptInterface
    fun onKeyNotFound() = onMissingKey()

    @JavascriptInterface
    fun onAuthError(msg: String) = onError(msg)

    @JavascriptInterface
    fun onUnexpectedDom(msg: String) = onUnexpected(msg)

    @JavascriptInterface
    fun onWaitlistDetected() = onWaitlist()
}
