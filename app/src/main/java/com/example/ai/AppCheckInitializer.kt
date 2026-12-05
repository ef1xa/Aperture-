package com.example.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

// App-private metadata to distinguish an explicitly injected harness debug token or
// user-entered Firebase Console debug token from a random unregistered UUID.
private const val APPCHECK_META_PREFS = "aperture_appcheck_meta"
private const val HAS_HARNESS_DEBUG_TOKEN_KEY = "has_harness_debug_token"
private const val CUSTOM_DEBUG_TOKEN_KEY = "custom_debug_token"
private const val CANDIDATE_DEBUG_UUID_KEY = "candidate_debug_uuid"

enum class AppCheckProviderChoice {
    DEBUG_HARNESS_TOKEN,
    DEBUG_STORED_HARNESS_TOKEN,
    DEBUG_USER_TOKEN,
    RECAPTCHA,
    DEBUG_FALLBACK_NO_SITE_KEY,
    NONE
}

data class AppCheckInitStatus(
    val isDebugBuild: Boolean,
    val hasIntentDebugToken: Boolean,
    val hasStoredHarnessToken: Boolean,
    val hasCustomDebugToken: Boolean,
    val hasRecaptchaSiteKey: Boolean,
    val providerChoice: AppCheckProviderChoice,
    val installed: Boolean,
    val detail: String
) {
    fun toDiagnosticMessage(): String {
        return "provider=$providerChoice, installed=$installed, isDebug=$isDebugBuild, " +
            "intentDebugToken=$hasIntentDebugToken, storedHarnessToken=$hasStoredHarnessToken, " +
            "customDebugToken=$hasCustomDebugToken, recaptchaSiteKeyPresent=$hasRecaptchaSiteKey ($detail)"
    }
}

data class AppCheckTokenProbeResult(
    val success: Boolean,
    val summary: String,
    val errorDetail: String? = null
)

@Volatile
private var cachedAppCheckStatus: AppCheckInitStatus? = null

fun getLastAppCheckInitStatus(): AppCheckInitStatus? = cachedAppCheckStatus

internal fun chooseAppCheckProvider(
    isDebugBuild: Boolean,
    hasIntentDebugToken: Boolean,
    hasStoredHarnessToken: Boolean,
    hasCustomDebugToken: Boolean = false,
    hasRecaptchaSiteKey: Boolean
): AppCheckProviderChoice {
    return if (isDebugBuild) {
        when {
            hasIntentDebugToken -> AppCheckProviderChoice.DEBUG_HARNESS_TOKEN
            hasStoredHarnessToken -> AppCheckProviderChoice.DEBUG_STORED_HARNESS_TOKEN
            hasCustomDebugToken -> AppCheckProviderChoice.DEBUG_USER_TOKEN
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

fun getSavedCustomDebugToken(context: Context): String {
    val metaPrefs = context.getSharedPreferences(APPCHECK_META_PREFS, Context.MODE_PRIVATE)
    return metaPrefs.getString(CUSTOM_DEBUG_TOKEN_KEY, "").orEmpty().trim()
}

fun getOrCreateDebugTokenCandidate(context: Context): String {
    val metaPrefs = context.getSharedPreferences(APPCHECK_META_PREFS, Context.MODE_PRIVATE)
    val existingCustom = metaPrefs.getString(CUSTOM_DEBUG_TOKEN_KEY, "").orEmpty().trim()
    if (existingCustom.isNotEmpty()) return existingCustom
    val existingCandidate = metaPrefs.getString(CANDIDATE_DEBUG_UUID_KEY, "").orEmpty().trim()
    if (existingCandidate.isNotEmpty()) return existingCandidate
    val generated = UUID.randomUUID().toString()
    metaPrefs.edit().putString(CANDIDATE_DEBUG_UUID_KEY, generated).commit()
    return generated
}

/**
 * Persists a Firebase Console registered App Check debug token (debug builds only)
 * and immediately switches FirebaseAppCheck to DebugAppCheckProviderFactory.
 */
fun applyCustomDebugAppCheckToken(context: Context, rawToken: String): AppCheckInitStatus {
    val cleanToken = rawToken.trim()
    val metaPrefs = context.getSharedPreferences(APPCHECK_META_PREFS, Context.MODE_PRIVATE)
    metaPrefs.edit()
        .putString(CUSTOM_DEBUG_TOKEN_KEY, cleanToken)
        .putString(CANDIDATE_DEBUG_UUID_KEY, cleanToken)
        .commit()
    cachedAppCheckStatus = null
    return configureAppCheck(context.applicationContext, intent = null, forceReinstall = true)
}

/**
 * Clears any user-entered debug token override and restores default App Check provider selection.
 */
fun clearCustomDebugAppCheckToken(context: Context): AppCheckInitStatus {
    val metaPrefs = context.getSharedPreferences(APPCHECK_META_PREFS, Context.MODE_PRIVATE)
    metaPrefs.edit()
        .remove(CUSTOM_DEBUG_TOKEN_KEY)
        .commit()
    cachedAppCheckStatus = null
    return configureAppCheck(context.applicationContext, intent = null, forceReinstall = true)
}

/**
 * Returns the direct Firebase Console App Check Apps URL for the active Firebase project.
 */
fun getFirebaseAppCheckConsoleUrl(): String? {
    val projectId = runCatching { FirebaseApp.getInstance().options.projectId }
        .getOrNull()
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: return null
    return "https://console.firebase.google.com/project/$projectId/appcheck/apps"
}

/**
 * Re-installs the currently active App Check provider factory so Firebase's local
 * RetryManager backoff ("Too many attempts") is cleared before a fresh user-triggered test.
 */
fun resetAppCheckProviderBackoff(context: Context): AppCheckInitStatus {
    return configureAppCheck(context.applicationContext, intent = null, forceReinstall = true)
}

/**
 * Directly queries FirebaseAppCheck for a token so any underlying reCAPTCHA / Play Services /
 * backend attestation exception is captured instead of hidden behind a generic Gemini 403.
 */
suspend fun probeAppCheckTokenStatus(forceRefresh: Boolean = false): AppCheckTokenProbeResult {
    return withTimeoutOrNull(8_000L) {
        suspendCancellableCoroutine { cont ->
            try {
                FirebaseAppCheck.getInstance()
                    .getAppCheckToken(forceRefresh)
                    .addOnSuccessListener { tokenResult ->
                        if (cont.isActive) {
                            val tokenLen = tokenResult.token.length
                            val ttlSec = ((tokenResult.expireTimeMillis - System.currentTimeMillis()) / 1000L)
                                .coerceAtLeast(0L)
                            cont.resume(
                                AppCheckTokenProbeResult(
                                    success = true,
                                    summary = "App Check token verified (length=$tokenLen, expires in ${ttlSec}s)"
                                )
                            )
                        }
                    }
                    .addOnFailureListener { ex ->
                        if (cont.isActive) {
                            val causePart = ex.cause?.let { c ->
                                " | cause=${c.javaClass.simpleName}: ${c.message.orEmpty()}"
                            }.orEmpty()
                            val detail = "${ex.javaClass.simpleName}: ${ex.message.orEmpty()}$causePart".trim()
                            cont.resume(
                                AppCheckTokenProbeResult(
                                    success = false,
                                    summary = "App Check token fetch failed: $detail",
                                    errorDetail = detail
                                )
                            )
                        }
                    }
            } catch (e: Exception) {
                if (cont.isActive) {
                    val detail = "${e.javaClass.simpleName}: ${e.message.orEmpty()}".trim()
                    cont.resume(
                        AppCheckTokenProbeResult(
                            success = false,
                            summary = "App Check probe exception: $detail",
                            errorDetail = detail
                        )
                    )
                }
            }
        }
    } ?: AppCheckTokenProbeResult(
        success = false,
        summary = "App Check token probe timed out after 8s",
        errorDetail = "Timed out waiting for App Check token provider"
    )
}

fun configureAppCheck(
    context: Context,
    intent: Intent?,
    forceReinstall: Boolean = false
): AppCheckInitStatus {
    val isDebug = BuildConfig.DEBUG
    val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.takeIf { it.isNotEmpty() }
    val existingStatus = cachedAppCheckStatus
    if (!forceReinstall && existingStatus != null && existingStatus.installed && debugToken == null) {
        return existingStatus
    }

    val siteKey = resolveRecaptchaSiteKey(context)
    val metaPrefs = context.getSharedPreferences(APPCHECK_META_PREFS, Context.MODE_PRIVATE)
    val hasStoredHarnessToken = metaPrefs.getBoolean(HAS_HARNESS_DEBUG_TOKEN_KEY, false)
    val customDebugToken = metaPrefs.getString(CUSTOM_DEBUG_TOKEN_KEY, "").orEmpty().trim()
    val hasCustomDebugToken = customDebugToken.isNotEmpty()

    val choice = chooseAppCheckProvider(
        isDebugBuild = isDebug,
        hasIntentDebugToken = debugToken != null,
        hasStoredHarnessToken = hasStoredHarnessToken,
        hasCustomDebugToken = hasCustomDebugToken,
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
                    hasCustomDebugToken = hasCustomDebugToken,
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
                    hasCustomDebugToken = hasCustomDebugToken,
                    hasRecaptchaSiteKey = siteKey != null,
                    providerChoice = choice,
                    installed = true,
                    detail = "Debug provider reusing persisted harness token"
                )
            }

            AppCheckProviderChoice.DEBUG_USER_TOKEN -> {
                val persistenceKey = FirebaseApp.getInstance().persistenceKey
                val debugStorePrefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                debugStorePrefs.edit()
                    .putString(DEBUG_SECRET_KEY, customDebugToken)
                    .commit()

                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed with user-configured debug token.")
                AppCheckInitStatus(
                    isDebugBuild = isDebug,
                    hasIntentDebugToken = false,
                    hasStoredHarnessToken = false,
                    hasCustomDebugToken = true,
                    hasRecaptchaSiteKey = siteKey != null,
                    providerChoice = choice,
                    installed = true,
                    detail = "Debug provider configured with custom Firebase Console debug token"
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
                    hasCustomDebugToken = false,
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
                    hasCustomDebugToken = false,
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
                    hasCustomDebugToken = false,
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
            hasCustomDebugToken = hasCustomDebugToken,
            hasRecaptchaSiteKey = siteKey != null,
            providerChoice = choice,
            installed = false,
            detail = "Initialization exception: ${e.javaClass.simpleName}: ${e.localizedMessage.orEmpty()}"
        )
        cachedAppCheckStatus = failureStatus
        failureStatus
    }
}


