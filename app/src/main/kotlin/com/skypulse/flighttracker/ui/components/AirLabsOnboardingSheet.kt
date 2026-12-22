package com.skypulse.flighttracker.ui.components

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
import com.skypulse.flighttracker.data.AirLabsOnboardingLogic
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.theme.bouncyPress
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

private enum class AuthTab(val label: String) {
    REGISTER("New Account"),
    EXISTING("Existing User")
}

private enum class AuthStep {
    FORM,
    CONFIRMATION,
    SUCCESS
}

/**
 * Custom in-app AirLabs onboarding, registration, and login sheet hosted in [AppleSheetOverlay].
 * Drives an embedded `WebView` via a safe JS bridge so users never leave SkyPulse or get
 * redirected to an external browser. If AirLabs presents a CAPTCHA / Cloudflare challenge or
 * unexpected DOM structure, the embedded WebView reveals smoothly inline with a persistent
 * "Capture Key" + "Paste API Key Manually" helper bar.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AirLabsOnboardingSheet(
    visible: Boolean,
    onVerifyAndSaveKey: suspend (String) -> Result<Unit>,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    onOpenFractionChanged: (Float) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTabName by rememberSaveable { mutableStateOf(AuthTab.REGISTER.name) }
    val activeTab = AuthTab.valueOf(activeTabName)
    var stepName by rememberSaveable { mutableStateOf(AuthStep.FORM.name) }
    val step = AuthStep.valueOf(stepName)

    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var confirmationCode by rememberSaveable { mutableStateOf("") }
    var manualApiKey by remember { mutableStateOf("") }
    var showManualKey by remember { mutableStateOf(false) }
    var showManualSection by remember { mutableStateOf(false) }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isWorking by remember { mutableStateOf(false) }
    var showInlineWebView by remember { mutableStateOf(false) }
    var webSessionStarted by remember { mutableStateOf(false) }
    var pendingLoadUrl by remember { mutableStateOf<String?>(null) }
    var webProgress by remember { mutableIntStateOf(0) }
    var currentWebUrl by remember { mutableStateOf("") }
    var pendingAutoFillJs by remember { mutableStateOf<String?>(null) }
    var isWaitlistDetected by remember { mutableStateOf(false) }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var detectedClipboardKey by remember { mutableStateOf<String?>(null) }
    val windowInfo = LocalWindowInfo.current
    val view = LocalView.current

    fun scanClipboardForKey() {
        if (!windowInfo.isWindowFocused || !view.hasWindowFocus()) return
        val clipText = runCatching {
            val cm = context.getSystemService(ClipboardManager::class.java)
            cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
        }.getOrNull().orEmpty()
        detectedClipboardKey = AirLabsOnboardingLogic.extractApiKeyFromText(clipText)
    }

    fun openExternalBrowser(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isFailure) {
            errorMessage = "Could not open your browser. Try the in-app view below."
        } else {
            statusMessage = "Sign in in your browser, copy your API key, then come back — SkyPulse will offer to connect it."
            errorMessage = null
        }
    }

    fun openEmailApp() {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_EMAIL)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isFailure) {
            errorMessage = "No default email app found. Check your inbox directly."
        }
    }

    // Clear sensitive ephemeral state when sheet opens fresh
    LaunchedEffect(visible) {
        if (visible) {
            stepName = AuthStep.FORM.name
            errorMessage = null
            statusMessage = null
            isWorking = false
            showInlineWebView = false
            webSessionStarted = false
            pendingLoadUrl = null
            showManualSection = false
            pendingAutoFillJs = null
            isWaitlistDetected = false
        } else {
            detectedClipboardKey = null
            isWaitlistDetected = false
        }
    }

    // Read clipboard strictly once the window actually holds focus (prevents ClipboardService denials on resume)
    LaunchedEffect(visible, windowInfo.isWindowFocused, stepName) {
        if (visible && windowInfo.isWindowFocused && stepName != AuthStep.SUCCESS.name) {
            scanClipboardForKey()
        }
    }

    fun handleCapturedKey(rawKey: String) {
        val cleaned = AirLabsOnboardingLogic.extractApiKeyFromText(rawKey) ?: rawKey.trim()
        if (cleaned.isBlank() || isWorking) return
        scope.launch {
            isWorking = true
            errorMessage = null
            statusMessage = "Verifying your AirLabs API key…"
            val res = onVerifyAndSaveKey(cleaned)
            isWorking = false
            res.onSuccess {
                showInlineWebView = false
                statusMessage = null
                password = ""
                purgeAirLabsWebViewSession(webViewRef)
                stepName = AuthStep.SUCCESS.name
            }.onFailure { err ->
                errorMessage = err.message ?: "Could not verify that AirLabs key."
                statusMessage = null
            }
        }
    }

    fun triggerKeyCapture() {
        val wv = webViewRef ?: return
        statusMessage = "Checking AirLabs dashboard for your API key…"
        errorMessage = null
        wv.evaluateJavascript(AirLabsOnboardingLogic.buildExtractApiKeyJs(), null)
    }

    // Properly typed bridge class so Lint & R8 see @JavascriptInterface methods directly
    val bridge: SkyPulseAuthJsBridge = remember(visible) {
        SkyPulseAuthJsBridge(
            onCaptcha = {
                scope.launch {
                    isWorking = false
                    showInlineWebView = true
                    statusMessage = "Complete the verification check below, then submit. SkyPulse will capture your key automatically."
                    errorMessage = null
                }
            },
            onConfirmation = {
                scope.launch {
                    isWorking = false
                    showInlineWebView = false
                    stepName = AuthStep.CONFIRMATION.name
                    statusMessage = "AirLabs sent a confirmation code to your email."
                    errorMessage = null
                }
            },
            onKeyCaptured = { key ->
                scope.launch { handleCapturedKey(key) }
            },
            onMissingKey = {
                scope.launch {
                    if (showInlineWebView && currentWebUrl.contains("/account")) {
                        statusMessage = "Sign in or scroll to your API key, then tap Capture Key."
                    }
                }
            },
            onError = { msg ->
                scope.launch {
                    isWorking = false
                    errorMessage = msg
                    statusMessage = null
                }
            },
            onUnexpected = { msg ->
                scope.launch {
                    isWorking = false
                    showInlineWebView = true
                    statusMessage = "Continue in the embedded AirLabs view below, then tap Capture Key."
                    errorMessage = msg
                }
            },
            onWaitlist = {
                scope.launch {
                    isWorking = false
                    isWaitlistDetected = true
                    errorMessage = null
                }
            }
        )
    }

    // Purge ephemeral WebView session & destroy cleanly when sheet leaves composition
    DisposableEffect(visible) {
        onDispose {
            val wv = webViewRef
            if (wv != null) {
                wv.stopLoading()
                purgeAirLabsWebViewSession(wv)
                wv.removeJavascriptInterface("SkyPulseAuthBridge")
                wv.destroy()
            } else if (webSessionStarted) {
                purgeAirLabsWebViewSession(null as WebView?)
            }
            webViewRef = null
        }
    }

    AppleSheetOverlay(
        visible = visible,
        onDismiss = {
            if (webViewRef != null || webSessionStarted) {
                purgeAirLabsWebViewSession(webViewRef)
            }
            password = ""
            onDismiss()
        },
        onOpenFractionChanged = onOpenFractionChanged,
        heightFraction = 0.94f
    ) { requestClose ->
        val colors = SkyPulseTheme.colors

        fun startEmbeddedFlow(targetUrl: String, autoFillJs: String) {
            errorMessage = null
            statusMessage = "Loading AirLabs securely in-app…"
            isWorking = true
            pendingAutoFillJs = autoFillJs
            webSessionStarted = true
            val wv = webViewRef
            if (wv != null) {
                if (wv.url?.startsWith(targetUrl) == true) {
                    wv.evaluateJavascript(autoFillJs, null)
                } else {
                    wv.loadUrl(targetUrl)
                }
            } else {
                pendingLoadUrl = targetUrl
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.sheetBackground)
                .navigationBarsPadding()
        ) {
            // Shared SheetHeader
            SheetHeader(
                title = when (step) {
                    AuthStep.FORM -> "Connect AirLabs"
                    AuthStep.CONFIRMATION -> "Verify Email"
                    AuthStep.SUCCESS -> "Connected"
                },
                subtitle = "Free personal tier • 1,000 requests / month • \$0",
                onClose = {
                    onSkip()
                    requestClose()
                }
            )

            if (isWorking || webProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { if (webProgress in 1..99) webProgress / 100f else 0.35f },
                    color = colors.cyan,
                    trackColor = colors.cardElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }

            // Shared Segmented tab selector (New Account | Existing User)
            if (step == AuthStep.FORM && !showInlineWebView) {
                SegmentedPillSelector(
                    items = AuthTab.entries,
                    selected = activeTab,
                    labelFor = { it.label },
                    onSelect = { tab ->
                        activeTabName = tab.name
                        errorMessage = null
                        statusMessage = null
                    },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }

            // Main content area: native form / confirmation / success + lazy embedded WebView
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
            ) {
                // Lazy-mounted embedded WebView (only allocated once user initiates auth or opens Web View)
                if (webSessionStarted || showInlineWebView) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                setBackgroundColor(AndroidColor.TRANSPARENT)
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.loadsImagesAutomatically = true
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                attachAuthBridge(this, bridge)
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        webProgress = newProgress
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val uri: Uri = request?.url ?: return false
                                        return if (AirLabsOnboardingLogic.isAllowedInAppHost(uri.host)) {
                                            false
                                        } else {
                                            statusMessage = "External link blocked to keep you inside SkyPulse."
                                            true
                                        }
                                    }

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        currentWebUrl = url.orEmpty()
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        val loadedUrl = url.orEmpty()
                                        currentWebUrl = loadedUrl
                                        if (loadedUrl.contains("/account")) {
                                            isWaitlistDetected = false
                                            scope.launch {
                                                delay(650L)
                                                view?.evaluateJavascript(AirLabsOnboardingLogic.buildExtractApiKeyJs(), null)
                                            }
                                            return
                                        }
                                        val js = pendingAutoFillJs
                                        if (js != null && (loadedUrl.contains("/signup") || loadedUrl.contains("/signin"))) {
                                            pendingAutoFillJs = null
                                            scope.launch {
                                                delay(450L)
                                                view?.evaluateJavascript(js, null)
                                            }
                                        }
                                        // Inspect visible page text for AirLabs' automated waiting-list notice
                                        scope.launch {
                                            delay(550L)
                                            view?.evaluateJavascript(
                                                "(function(){ return document.body ? (document.body.innerText || '').slice(0, 2000) : ''; })();"
                                            ) { rawResult ->
                                                val cleaned = rawResult
                                                    ?.trim()
                                                    ?.removeSurrounding("\"")
                                                    ?.replace("\\n", "\n")
                                                    .orEmpty()
                                                if (AirLabsOnboardingLogic.isAirLabsWaitlistPage(cleaned)) {
                                                    isWaitlistDetected = true
                                                    isWorking = false
                                                    errorMessage = null
                                                }
                                            }
                                        }
                                    }
                                }
                                webViewRef = this
                                val initialUrl = pendingLoadUrl
                                pendingLoadUrl = null
                                if (initialUrl != null) {
                                    loadUrl(initialUrl)
                                } else if (showInlineWebView) {
                                    loadUrl(
                                        if (activeTab == AuthTab.REGISTER) AirLabsOnboardingLogic.AIRLABS_SIGNUP_URL
                                        else AirLabsOnboardingLogic.AIRLABS_SIGNIN_URL
                                    )
                                }
                            }
                        },
                        update = { wv ->
                            wv.visibility = if (showInlineWebView) View.VISIBLE else View.INVISIBLE
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Native Compose UI overlay when WebView is hidden
                androidx.compose.animation.AnimatedVisibility(
                    visible = !showInlineWebView,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.sheetBackground)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val fieldColors = skyPulseTextFieldColors(focusedAccent = colors.cyan)

                        when (step) {
                            AuthStep.FORM -> {
                                val clipboardCandidate = detectedClipboardKey
                                if (clipboardCandidate != null) {
                                    AirLabsClipboardDetectedBanner(
                                        candidateKey = clipboardCandidate,
                                        enabled = !isWorking,
                                        onConnect = { handleCapturedKey(clipboardCandidate) }
                                    )
                                }

                                Surface(
                                    color = colors.cardSurface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, colors.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(colors.cyanDim)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Security,
                                                contentDescription = null,
                                                tint = colors.cyan,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            text = if (activeTab == AuthTab.REGISTER) {
                                                "Creates a free personal AirLabs account directly inside SkyPulse and encrypts your key in Android Keystore."
                                            } else {
                                                "Sign into your AirLabs account to auto-fetch your key, or paste it manually below."
                                            },
                                            fontSize = 12.sp,
                                            color = colors.textSecondary,
                                            lineHeight = 16.sp
                                        )
                                    }
                                }

                                if (activeTab == AuthTab.REGISTER) {
                                    OutlinedTextField(
                                        value = fullName,
                                        onValueChange = { fullName = it; errorMessage = null },
                                        label = { Text("Full Name") },
                                        placeholder = { Text("Alex Morgan") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .semantics { contentType = ContentType.PersonFullName }
                                    )
                                }

                                OutlinedTextField(
                                    value = email,
                                    onValueChange = { email = it; errorMessage = null },
                                    label = { Text("Email") },
                                    placeholder = { Text("you@example.com") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        autoCorrectEnabled = false
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics {
                                            contentType = ContentType.EmailAddress + ContentType.Username
                                        }
                                )

                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it; errorMessage = null },
                                    label = { Text("Password") },
                                    placeholder = { Text(if (activeTab == AuthTab.REGISTER) "8+ characters" else "Your AirLabs password") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        autoCorrectEnabled = false
                                    ),
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                                tint = colors.textSecondary
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics {
                                            contentType = if (activeTab == AuthTab.REGISTER) {
                                                ContentType.NewPassword
                                            } else {
                                                ContentType.Password
                                            }
                                        }
                                )

                                if (activeTab == AuthTab.REGISTER) {
                                    Text(
                                        text = "By continuing, you agree to AirLabs' Terms of Service. SkyPulse automatically fills boilerplate personal-use details.",
                                        fontSize = 11.sp,
                                        color = colors.textMuted,
                                        lineHeight = 15.sp
                                    )
                                    Text(
                                        text = "Tip: If AirLabs says you're on a 'waiting list', don't worry — it's automated and usually auto-approves by email shortly.",
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        lineHeight = 15.sp
                                    )
                                }

                                Button(
                                    onClick = {
                                        if (activeTab == AuthTab.REGISTER) {
                                            val err = AirLabsOnboardingLogic.validateRegistration(fullName, email, password)
                                            if (err != null) {
                                                errorMessage = err
                                                return@Button
                                            }
                                            val js = AirLabsOnboardingLogic.buildRegisterAutoFillJs(
                                                fullName = fullName,
                                                email = email,
                                                password = password,
                                                websiteUrl = AirLabsOnboardingLogic.defaultWebsiteUrl(BuildConfig.GITHUB_REPO)
                                            )
                                            startEmbeddedFlow(AirLabsOnboardingLogic.AIRLABS_SIGNUP_URL, js)
                                        } else {
                                            val err = AirLabsOnboardingLogic.validateLogin(email, password)
                                            if (err != null) {
                                                errorMessage = err
                                                return@Button
                                            }
                                            val js = AirLabsOnboardingLogic.buildLoginAutoFillJs(email, password)
                                            startEmbeddedFlow(AirLabsOnboardingLogic.AIRLABS_SIGNIN_URL, js)
                                        }
                                    },
                                    enabled = !isWorking,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.inverseSurface,
                                        contentColor = colors.inverseOnSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                ) {
                                    if (isWorking) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.inverseOnSurface
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Connecting…", fontWeight = FontWeight.Bold)
                                    } else {
                                        Text(
                                            text = if (activeTab == AuthTab.REGISTER) "Create Free Account" else "Sign In & Fetch Key",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // Direct Paste API Key section (always visible on Existing User, toggleable elsewhere)
                                if (activeTab == AuthTab.EXISTING || showManualSection) {
                                    HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 4.dp))
                                    Text(
                                        text = "OR PASTE API KEY DIRECTLY",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        color = colors.textMuted
                                    )
                                    OutlinedTextField(
                                        value = manualApiKey,
                                        onValueChange = { manualApiKey = it; errorMessage = null },
                                        placeholder = { Text("Paste AirLabs API key", color = colors.textMuted) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Key, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { showManualKey = !showManualKey }) {
                                                Icon(
                                                    imageVector = if (showManualKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                    contentDescription = "Toggle key visibility",
                                                    tint = colors.textSecondary
                                                )
                                            }
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Ascii,
                                            autoCorrectEnabled = false
                                        ),
                                        visualTransformation = if (showManualKey) VisualTransformation.None else PasswordVisualTransformation(),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedButton(
                                        onClick = { handleCapturedKey(manualApiKey) },
                                        enabled = manualApiKey.isNotBlank() && !isWorking,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                    ) {
                                        Text(
                                            text = "Verify & Connect",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.emerald
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = {
                                        val target = if (activeTab == AuthTab.REGISTER) {
                                            AirLabsOnboardingLogic.AIRLABS_SIGNUP_URL
                                        } else {
                                            AirLabsOnboardingLogic.AIRLABS_SIGNIN_URL
                                        }
                                        openExternalBrowser(target)
                                    }) {
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Open in Browser", fontSize = 12.sp, color = colors.cyan)
                                    }
                                    Text("•", fontSize = 12.sp, color = colors.textMuted)
                                    TextButton(onClick = {
                                        webSessionStarted = true
                                        showInlineWebView = true
                                    }) {
                                        Icon(Icons.Rounded.Public, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("In-App Web View", fontSize = 12.sp, color = colors.textSecondary)
                                    }
                                }
                            }

                            AuthStep.CONFIRMATION -> {
                                Surface(
                                    color = colors.cardSurface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, colors.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MarkEmailRead,
                                            contentDescription = null,
                                            tint = colors.cyan,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Text(
                                            text = "Enter Confirmation Code",
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "Check ${email.ifBlank { "your inbox" }} for the AirLabs verification code or link, then enter the code below.",
                                            fontSize = 12.sp,
                                            color = colors.textSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Tip: If AirLabs says you're on a 'waiting list', don't worry — it's automated and usually auto-approves by email shortly.",
                                            fontSize = 11.sp,
                                            color = colors.cyan,
                                            textAlign = TextAlign.Center,
                                            lineHeight = 15.sp
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = confirmationCode,
                                    onValueChange = { confirmationCode = it; errorMessage = null },
                                    label = { Text("Confirmation Code") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Button(
                                    onClick = {
                                        if (confirmationCode.isBlank()) {
                                            errorMessage = "Paste the confirmation code from your email."
                                            return@Button
                                        }
                                        isWorking = true
                                        errorMessage = null
                                        statusMessage = "Submitting verification code…"
                                        webViewRef?.evaluateJavascript(
                                            AirLabsOnboardingLogic.buildConfirmationCodeJs(confirmationCode),
                                            null
                                        )
                                        scope.launch {
                                            delay(1500L)
                                            triggerKeyCapture()
                                        }
                                    },
                                    enabled = !isWorking,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.emerald,
                                        contentColor = colors.inverseOnSurface
                                    ),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Verify Code", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = { openEmailApp() },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth().height(42.dp)
                                ) {
                                    Icon(Icons.Rounded.MarkEmailRead, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open Email App", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.cyan)
                                }

                                OutlinedButton(
                                    onClick = { triggerKeyCapture() },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, colors.cardBorder),
                                    modifier = Modifier.fillMaxWidth().height(42.dp)
                                ) {
                                    Text("I Verified via Link — Capture Key", fontSize = 12.sp, color = colors.textPrimary)
                                }

                                TextButton(
                                    onClick = { showInlineWebView = true },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text("Show AirLabs Web View", fontSize = 12.sp, color = colors.cyan)
                                }
                            }

                            AuthStep.SUCCESS -> {
                                Spacer(Modifier.height(24.dp))
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(colors.emeraldDim)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = colors.emerald,
                                            modifier = Modifier.size(38.dp)
                                        )
                                    }
                                    Text(
                                        text = "AirLabs Connected",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "Your free API key passed live verification and is encrypted inside Android Keystore.",
                                        fontSize = 13.sp,
                                        color = colors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Button(
                                        onClick = requestClose,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.emerald,
                                            contentColor = colors.inverseOnSurface
                                        ),
                                        modifier = Modifier.fillMaxWidth().height(48.dp)
                                    ) {
                                        Text("Enter SkyPulse", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (statusMessage != null) {
                            Text(statusMessage.orEmpty(), fontSize = 12.sp, color = colors.cyan, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }
                        if (errorMessage != null) {
                            Text(errorMessage.orEmpty(), fontSize = 12.sp, color = colors.rose, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        }

                        if (step != AuthStep.SUCCESS) {
                            Spacer(Modifier.height(4.dp))
                            TextButton(
                                onClick = {
                                    onSkip()
                                    requestClose()
                                },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    text = "Skip for now",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Persistent helper bar whenever the embedded WebView fallback is visible
            if (showInlineWebView) {
                Surface(
                    color = colors.cardSurface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isWaitlistDetected) {
                            Surface(
                                color = colors.cyanDim,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "AirLabs' waiting list auto-approves by email shortly — check your inbox, then log in or tap Paste Key.",
                                        fontSize = 11.sp,
                                        color = colors.textPrimary,
                                        lineHeight = 15.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { openEmailApp() },
                                        shape = RoundedCornerShape(9.dp),
                                        border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.55f)),
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("Open Email", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.cyan, maxLines = 1)
                                    }
                                }
                            }
                        } else if (statusMessage != null) {
                            Text(statusMessage.orEmpty(), fontSize = 11.sp, color = colors.textSecondary)
                        }
                        if (errorMessage != null) {
                            Text(errorMessage.orEmpty(), fontSize = 11.sp, color = colors.rose)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { triggerKeyCapture() },
                                enabled = !isWorking,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.emerald, contentColor = colors.inverseOnSurface),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f).height(36.dp)
                            ) {
                                Text("Capture Key", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    val target = currentWebUrl.takeIf { it.startsWith("https://airlabs.co") }
                                        ?: if (activeTab == AuthTab.REGISTER) {
                                            AirLabsOnboardingLogic.AIRLABS_SIGNUP_URL
                                        } else {
                                            AirLabsOnboardingLogic.AIRLABS_SIGNIN_URL
                                        }
                                    openExternalBrowser(target)
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.4f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1.05f).height(36.dp)
                            ) {
                                Text("Browser", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.cyan, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    showInlineWebView = false
                                    activeTabName = AuthTab.EXISTING.name
                                    showManualSection = true
                                    stepName = AuthStep.FORM.name
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.cardBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1.1f).height(36.dp)
                            ) {
                                Text("Paste Key", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AirLabsClipboardDetectedBanner(
    candidateKey: String,
    enabled: Boolean = true,
    onConnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Surface(
        color = colors.emeraldDim,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentPasteGo,
                contentDescription = null,
                tint = colors.emerald,
                modifier = Modifier.size(19.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AirLabs key detected in clipboard",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Text(
                    text = "${candidateKey.take(8)}…${candidateKey.takeLast(4)}",
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
            }
            Button(
                onClick = onConnect,
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.emerald,
                    contentColor = colors.inverseOnSurface
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text("Connect", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun attachAuthBridge(webView: WebView, bridge: SkyPulseAuthJsBridge) {
    webView.addJavascriptInterface(bridge, "SkyPulseAuthBridge")
}

private class SkyPulseAuthJsBridge(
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
