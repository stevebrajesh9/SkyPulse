package com.skypulse.flighttracker.feature.settings.airlabs.logic

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPasteGo
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.skypulse.flighttracker.BuildConfig
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
