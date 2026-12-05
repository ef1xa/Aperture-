package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

// App-private metadata to distinguish an explicitly injected harness debug token from
// a random unregistered UUID generated locally by DebugAppCheckProviderFactory.
private const val APPCHECK_META_PREFS = "aperture_appcheck_meta"
private const val HAS_HARNESS_DEBUG_TOKEN_KEY = "has_harness_debug_token"

enum class AppCheckProviderChoice {
    DEBUG_HARNESS_TOKEN,
    DEBUG_STORED_HARNESS_TOKEN,
    RECAPTCHA,
    DEBUG_FALLBACK_NO_SITE_KEY,
    NONE
}

data class AppCheckInitStatus(
    val isDebugBuild: Boolean,
    val hasIntentDebugToken: Boolean,
    val hasStoredHarnessToken: Boolean,
    val hasRecaptchaSiteKey: Boolean,
    val providerChoice: AppCheckProviderChoice,
    val installed: Boolean,
    val detail: String
) {
    fun toDiagnosticMessage(): String {
        return "provider=$providerChoice, installed=$installed, isDebug=$isDebugBuild, " +
            "intentDebugToken=$hasIntentDebugToken, storedHarnessToken=$hasStoredHarnessToken, " +
            "recaptchaSiteKeyPresent=$hasRecaptchaSiteKey ($detail)"
    }
}

@Volatile
private var cachedAppCheckStatus: AppCheckInitStatus? = null

fun getLastAppCheckInitStatus(): AppCheckInitStatus? = cachedAppCheckStatus

internal fun chooseAppCheckProvider(
    isDebugBuild: Boolean,
    hasIntentDebugToken: Boolean,
    hasStoredHarnessToken: Boolean,
    hasRecaptchaSiteKey: Boolean
): AppCheckProviderChoice {
    return if (isDebugBuild) {
        when {
            hasIntentDebugToken -> AppCheckProviderChoice.DEBUG_HARNESS_TOKEN
            hasStoredHarnessToken -> AppCheckProviderChoice.DEBUG_STORED_HARNESS_TOKEN
            hasRecaptchaSiteKey -> AppCheckProviderChoice.RECAPTCHA
            else -> AppCheckProviderChoice.DEBUG_FALLBACK_NO_SITE_KEY
        }
    } else {
        if (hasRecaptchaSiteKey) {
            AppCheckProviderChoice.RECAPTCHA
        } else {
            AppCheckProviderChoice.NONE
        }
    }
}

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) return null
    return context.getString(resId).trim().takeIf { it.isNotEmpty() }
}

fun hasAppCheckDebugTokenExtra(intent: Intent?): Boolean {
    return !intent?.getStringExtra(DEBUG_TOKEN_EXTRA).isNullOrEmpty()
}

fun configureAppCheck(context: Context, intent: Intent?): AppCheckInitStatus {
    val isDebug = BuildConfig.DEBUG
    val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.takeIf { it.isNotEmpty() }
    val existingStatus = cachedAppCheckStatus
    if (existingStatus != null && existingStatus.installed && debugToken == null) {
        return existingStatus
    }

    val siteKey = resolveRecaptchaSiteKey(context)
    val metaPrefs = context.getSharedPreferences(APPCHECK_META_PREFS, Context.MODE_PRIVATE)
    val hasStoredHarnessToken = metaPrefs.getBoolean(HAS_HARNESS_DEBUG_TOKEN_KEY, false)

    val choice = chooseAppCheckProvider(
        isDebugBuild = isDebug,
        hasIntentDebugToken = debugToken != null,
        hasStoredHarnessToken = hasStoredHarnessToken,
        hasRecaptchaSiteKey = siteKey != null
    )

    return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val status = when (choice) {
            AppCheckProviderChoice.DEBUG_HARNESS_TOKEN -> {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val debugStorePrefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // CRITICAL: Synchronous commit() ensures the secret is written before
                // DebugAppCheckProviderFactory reads it.
                debugStorePrefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                metaPrefs.edit()
                    .putBoolean(HAS_HARNESS_DEBUG_TOKEN_KEY, true)
                    .commit()

                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed with harness debug token.")
                AppCheckInitStatus(
                    isDebugBuild = isDebug,
                    hasIntentDebugToken = true,
                    hasStoredHarnessToken = true,
                    hasRecaptchaSiteKey = siteKey != null,
                    providerChoice = choice,
                    installed = true,
                    detail = "Debug provider configured with harness Intent token"
                )
            }

            AppCheckProviderChoice.DEBUG_STORED_HARNESS_TOKEN -> {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed with persisted harness token.")
                AppCheckInitStatus(
                    isDebugBuild = isDebug,
                    hasIntentDebugToken = false,
                    hasStoredHarnessToken = true,
                    hasRecaptchaSiteKey = siteKey != null,
                    providerChoice = choice,
                    installed = true,
                    detail = "Debug provider reusing persisted harness token"
                )
            }

            AppCheckProviderChoice.RECAPTCHA -> {
                val resolvedKey = requireNotNull(siteKey)
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(resolvedKey)
                )
                val note = if (isDebug) {
                    "reCAPTCHA provider installed for debug APK launched without harness token"
                } else {
                    "reCAPTCHA provider installed for release build"
                }
                Log.d(TAG, note)
                AppCheckInitStatus(
                    isDebugBuild = isDebug,
                    hasIntentDebugToken = false,
                    hasStoredHarnessToken = hasStoredHarnessToken,
                    hasRecaptchaSiteKey = true,
                    providerChoice = choice,
                    installed = true,
                    detail = note
                )
            }

            AppCheckProviderChoice.DEBUG_FALLBACK_NO_SITE_KEY -> {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.w(TAG, "No harness debug token or recaptcha_site_key found; fell back to DebugAppCheckProviderFactory.")
                AppCheckInitStatus(
                    isDebugBuild = isDebug,
                    hasIntentDebugToken = false,
                    hasStoredHarnessToken = false,
                    hasRecaptchaSiteKey = false,
                    providerChoice = choice,
                    installed = true,
                    detail = "Fallback debug provider (no harness token and no recaptcha_site_key)"
                )
            }

            AppCheckProviderChoice.NONE -> {
                Log.e(TAG, "recaptcha_site_key missing or blank in release build; App Check provider not installed.")
                AppCheckInitStatus(
                    isDebugBuild = isDebug,
                    hasIntentDebugToken = false,
                    hasStoredHarnessToken = false,
                    hasRecaptchaSiteKey = false,
                    providerChoice = choice,
                    installed = false,
                    detail = "recaptcha_site_key resource missing or blank"
                )
            }
        }

        cachedAppCheckStatus = status
        status
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        val failureStatus = AppCheckInitStatus(
            isDebugBuild = isDebug,
            hasIntentDebugToken = debugToken != null,
            hasStoredHarnessToken = hasStoredHarnessToken,
            hasRecaptchaSiteKey = siteKey != null,
            providerChoice = choice,
            installed = false,
            detail = "Initialization exception: ${e.javaClass.simpleName}: ${e.localizedMessage.orEmpty()}"
        )
        cachedAppCheckStatus = failureStatus
        failureStatus
    }
}

