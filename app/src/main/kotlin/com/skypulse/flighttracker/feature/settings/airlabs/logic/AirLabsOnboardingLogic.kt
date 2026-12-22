package com.skypulse.flighttracker.feature.settings.airlabs.logic

/**
 * Pure, JVM-testable state rules, form validators, and safely-escaped JavaScript bridge scripts
 * for the custom in-app AirLabs onboarding, registration, and sign-in flow.
 */
object AirLabsOnboardingLogic {

    const val AIRLABS_SIGNUP_URL = "https://airlabs.co/signup"
    const val AIRLABS_SIGNIN_URL = "https://airlabs.co/signin"
    const val AIRLABS_ACCOUNT_URL = "https://airlabs.co/account"

    const val DEFAULT_COMPANY_NAME = "Personal"
    const val DEFAULT_ACTIVITY_KIND = "personal"
    const val DEFAULT_DESCRIPTION = "Personal flight tracking"

    private val EMAIL_REGEX = Regex("""^[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}$""")
    private val UUID_KEY_REGEX = Regex("""\b[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\b""")

    private val ALLOWED_WEBVIEW_HOST_SUFFIXES = listOf(
        "airlabs.co",
        "google.com",
        "gstatic.com",
        "googleusercontent.com",
        "recaptcha.net",
        "challenges.cloudflare.com",
        "cloudflare.com",
        "hcaptcha.com"
    )

    fun shouldAutoShowOnboarding(apiKey: String, onboardingDismissed: Boolean): Boolean =
        apiKey.isBlank() && !onboardingDismissed

    fun defaultWebsiteUrl(githubRepo: String): String {
        val cleaned = githubRepo.trim().trim('/')
        return if (cleaned.isNotEmpty()) {
            "https://github.com/$cleaned"
        } else {
            "https://github.com/skypulse-app/SkyPulse"
        }
    }

    fun isAllowedInAppHost(host: String?): Boolean {
        val normalized = host?.lowercase()?.trim().orEmpty()
        if (normalized.isEmpty()) return false
        return ALLOWED_WEBVIEW_HOST_SUFFIXES.any { suffix ->
            normalized == suffix || normalized.endsWith(".$suffix")
        }
    }

    fun validateRegistration(fullName: String, email: String, password: String): String? {
        val name = fullName.trim()
        val mail = email.trim()
        return when {
            name.length < 8 -> "Enter your full name (at least 8 characters for AirLabs)."
            !EMAIL_REGEX.matches(mail) -> "Enter a valid email address."
            password.length < 8 -> "Password must be at least 8 characters."
            password.length > 32 -> "Password must be 32 characters or fewer."
            else -> null
        }
    }

    fun validateLogin(email: String, password: String): String? {
        val mail = email.trim()
        return when {
            !EMAIL_REGEX.matches(mail) -> "Enter a valid email address."
            password.isBlank() -> "Enter your password."
            else -> null
        }
    }

    /** Extracts a UUID-formatted AirLabs API key from arbitrary text/DOM content. */
    fun extractApiKeyFromText(text: String): String? =
        UUID_KEY_REGEX.find(text)?.value?.lowercase()

    /**
     * Returns true when AirLabs displays its automated post-signup waiting list message
     * (which typically auto-approves by email shortly).
     */
    fun isAirLabsWaitlistPage(pageText: String): Boolean {
        val lower = pageText.lowercase()
        return lower.contains("added to the waiting list") ||
            lower.contains("registration will resume") ||
            (lower.contains("waiting list") && lower.contains("cannot give an exact time"))
    }

    /**
     * Safely quotes a string as a JavaScript string literal, escaping quotes, backslashes,
     * control chars, HTML angle brackets, and JS line separators so arbitrary passwords
     * (including `'`, `"`, `\`, `!`, etc.) never break injected scripts.
     */
    fun jsQuote(value: String): String = buildString(value.length + 2) {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\'' -> append("\\'")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '<' -> append("\\u003c")
                '>' -> append("\\u003e")
                '/' -> append("\\/")
                '\u2028' -> append("\\u2028")
                '\u2029' -> append("\\u2029")
                else -> append(ch)
            }
        }
        append('"')
    }

    /**
     * Builds JS that fills AirLabs `/signup` AngularJS form fields with user inputs plus
     * personal boilerplate defaults, agrees to ToS, and either submits or notifies Android
     * when a human CAPTCHA check is required.
     */
    fun buildRegisterAutoFillJs(
        fullName: String,
        email: String,
        password: String,
        websiteUrl: String
    ): String {
        val jsName = jsQuote(fullName.trim())
        val jsEmail = jsQuote(email.trim())
        val jsPassword = jsQuote(password)
        val jsWebsite = jsQuote(websiteUrl.trim())
        val jsCompany = jsQuote(DEFAULT_COMPANY_NAME)
        val jsKind = jsQuote(DEFAULT_ACTIVITY_KIND)
        val jsDesc = jsQuote(DEFAULT_DESCRIPTION)

        return """
            (function() {
              function setField(selector, value) {
                var el = document.querySelector(selector);
                if (!el) return false;
                var proto = el.tagName === 'TEXTAREA'
                  ? window.HTMLTextAreaElement.prototype
                  : el.tagName === 'SELECT'
                    ? window.HTMLSelectElement.prototype
                    : window.HTMLInputElement.prototype;
                var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                if (setter && setter.set) { setter.set.call(el, value); } else { el.value = value; }
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
                el.dispatchEvent(new Event('blur', { bubbles: true }));
                return true;
              }
              var okName = setField('#full_name_lbl, input[ng-model="params.full_name"]', $jsName);
              setField('#website_lbl, input[ng-model="params.website"]', $jsWebsite);
              setField('#company_name_lbl, input[ng-model="params.company_name"]', $jsCompany);
              setField('#kind_lbl, select[ng-model="params.kind"]', $jsKind);
              setField('#Description_lbl, textarea[ng-model="params.message"]', $jsDesc);
              setField('#email_lbl, input[ng-model="params.email"]', $jsEmail);
              setField('#Password_lbl, input[ng-model="params.password"]', $jsPassword);

              var rules = document.querySelector('#flexCheckRules, input[ng-model="ok_rules"]');
              if (rules && !rules.checked) {
                rules.click();
                rules.checked = true;
                rules.dispatchEvent(new Event('change', { bubbles: true }));
              }

              try {
                if (window.angular) {
                  var form = document.querySelector('form');
                  var sc = form ? window.angular.element(form).scope() : null;
                  if (sc && sc.params) {
                    sc.params.full_name = $jsName;
                    sc.params.website = $jsWebsite;
                    sc.params.company_name = $jsCompany;
                    sc.params.kind = $jsKind;
                    sc.params.message = $jsDesc;
                    sc.params.email = $jsEmail;
                    sc.params.password = $jsPassword;
                    sc.ok_rules = true;
                    if (!sc.${'$'}${'$'}phase) sc.${'$'}apply();
                  }
                }
              } catch (e) {}

              if (!okName) {
                if (window.SkyPulseAuthBridge) window.SkyPulseAuthBridge.onUnexpectedDom('Signup form not detected.');
                return 'missing_form';
              }

              var captchaEl = document.querySelector('.g-recaptcha, iframe[src*="recaptcha"], .cf-turnstile, .h-captcha');
              var captchaToken = '';
              try {
                if (window.grecaptcha && typeof window.grecaptcha.getResponse === 'function') {
                  captchaToken = window.grecaptcha.getResponse() || '';
                }
              } catch (e) {}

              if (captchaEl && !captchaToken) {
                try { captchaEl.scrollIntoView({ behavior: 'smooth', block: 'center' }); } catch (e) {}
                if (window.SkyPulseAuthBridge) window.SkyPulseAuthBridge.onCaptchaRequired();
                return 'captcha_required';
              }

              var submitBtn = document.querySelector('button[type="submit"]');
              if (submitBtn && !submitBtn.disabled) {
                submitBtn.click();
                return 'submitted';
              }
              return 'filled';
            })();
        """.trimIndent()
    }

    /**
     * Builds JS that fills AirLabs `/signin` AngularJS form fields and either submits or notifies
     * Android when a human CAPTCHA check is required.
     */
    fun buildLoginAutoFillJs(email: String, password: String): String {
        val jsEmail = jsQuote(email.trim())
        val jsPassword = jsQuote(password)
        return """
            (function() {
              function setField(selector, value) {
                var el = document.querySelector(selector);
                if (!el) return false;
                var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                if (setter && setter.set) { setter.set.call(el, value); } else { el.value = value; }
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
                el.dispatchEvent(new Event('blur', { bubbles: true }));
                return true;
              }
              var okEmail = setField('#email, input[ng-model="params.email"], input[type="email"]', $jsEmail);
              var okPass = setField('#password, input[ng-model="params.password"], input[type="password"]', $jsPassword);

              try {
                if (window.angular) {
                  var form = document.querySelector('form');
                  var sc = form ? window.angular.element(form).scope() : null;
                  if (sc && sc.params) {
                    sc.params.email = $jsEmail;
                    sc.params.password = $jsPassword;
                    if (!sc.${'$'}${'$'}phase) sc.${'$'}apply();
                  }
                }
              } catch (e) {}

              if (!okEmail || !okPass) {
                if (window.SkyPulseAuthBridge) window.SkyPulseAuthBridge.onUnexpectedDom('Sign-in form not detected.');
                return 'missing_form';
              }

              var captchaEl = document.querySelector('.g-recaptcha, iframe[src*="recaptcha"], .cf-turnstile, .h-captcha');
              var captchaToken = '';
              try {
                if (window.grecaptcha && typeof window.grecaptcha.getResponse === 'function') {
                  captchaToken = window.grecaptcha.getResponse() || '';
                }
              } catch (e) {}

              if (captchaEl && !captchaToken) {
                try { captchaEl.scrollIntoView({ behavior: 'smooth', block: 'center' }); } catch (e) {}
                if (window.SkyPulseAuthBridge) window.SkyPulseAuthBridge.onCaptchaRequired();
                return 'captcha_required';
              }

              var submitBtn = document.querySelector('button[type="submit"]');
              if (submitBtn && !submitBtn.disabled) {
                submitBtn.click();
                return 'submitted';
              }
              return 'filled';
            })();
        """.trimIndent()
    }

    /** Builds JS to enter an email confirmation code on the active verification view. */
    fun buildConfirmationCodeJs(code: String): String {
        val jsCode = jsQuote(code.trim())
        return """
            (function() {
              var input = document.querySelector('input[name*="code" i], input[id*="code" i], input[placeholder*="code" i], input[ng-model*="code" i], input[autocomplete="one-time-code"], input[type="text"]');
              if (!input) {
                if (window.SkyPulseAuthBridge) window.SkyPulseAuthBridge.onUnexpectedDom('Code field not found on this page.');
                return 'missing_code_input';
              }
              var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
              if (setter && setter.set) { setter.set.call(input, $jsCode); } else { input.value = $jsCode; }
              input.dispatchEvent(new Event('input', { bubbles: true }));
              input.dispatchEvent(new Event('change', { bubbles: true }));
              var btn = document.querySelector('button[type="submit"], input[type="submit"]');
              if (btn) btn.click();
              return 'code_submitted';
            })();
        """.trimIndent()
    }

    /**
     * Scans AirLabs dashboard DOM & AngularJS scope for a UUID API key, confirmation prompts,
     * or visible error messages and notifies Android via `SkyPulseAuthBridge`.
     */
    fun buildExtractApiKeyJs(): String = """
        (function() {
          var uuidRe = /\b[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\b/i;
          var found = null;

          // 1. Check AngularJS scope properties
          try {
            if (window.angular) {
              var els = document.querySelectorAll('[ng-controller], body, main, .container');
              for (var i = 0; i < els.length && !found; i++) {
                var sc = window.angular.element(els[i]).scope();
                if (!sc) continue;
                var candidates = [
                  sc.api_key, sc.apiKey,
                  sc.account && sc.account.api_key,
                  sc.user && sc.user.api_key,
                  sc.data && sc.data.api_key
                ];
                for (var c = 0; c < candidates.length; c++) {
                  if (typeof candidates[c] === 'string' && uuidRe.test(candidates[c])) {
                    found = candidates[c].match(uuidRe)[0];
                    break;
                  }
                }
              }
            }
          } catch (e) {}

          // 2. Check inputs, code blocks, and API key labels
          if (!found) {
            var inputs = document.querySelectorAll('input, textarea, code, pre, span, td, p, div');
            for (var j = 0; j < inputs.length; j++) {
              var node = inputs[j];
              if (node.children && node.children.length > 2) continue;
              var val = (node.value || node.textContent || '').trim();
              if (!val || val.length > 160) continue;
              var m = val.match(uuidRe);
              if (m) {
                found = m[0];
                break;
              }
            }
          }

          if (found) {
            if (window.SkyPulseAuthBridge) window.SkyPulseAuthBridge.onApiKeyCaptured(found);
            return 'found';
          }

          var bodyText = (document.body ? (document.body.innerText || '') : '').toLowerCase();
          if (bodyText.indexOf('added to the waiting list') >= 0 || bodyText.indexOf('registration will resume') >= 0) {
            if (window.SkyPulseAuthBridge && window.SkyPulseAuthBridge.onWaitlistDetected) {
              window.SkyPulseAuthBridge.onWaitlistDetected();
            }
            return 'waitlist';
          }
          if (bodyText.indexOf('confirm') >= 0 && (bodyText.indexOf('email') >= 0 || bodyText.indexOf('code') >= 0)) {
            if (window.SkyPulseAuthBridge) window.SkyPulseAuthBridge.onConfirmationNeeded();
            return 'confirmation_needed';
          }

          var errEl = document.querySelector('.alert-danger, .text-danger');
          if (errEl && errEl.offsetParent !== null) {
            var msg = (errEl.innerText || '').trim();
            if (msg && msg.toLowerCase().indexOf('all fields are mandatory') < 0 && window.SkyPulseAuthBridge) {
              window.SkyPulseAuthBridge.onAuthError(msg.slice(0, 140));
            }
          }

          if (window.SkyPulseAuthBridge) window.SkyPulseAuthBridge.onKeyNotFound();
          return 'not_found';
        })();
    """.trimIndent()
}
