package com.example.ai

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"

private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val HAS_INTENT_DEBUG_TOKEN_KEY = "com.example.ai.HAS_INTENT_DEBUG_TOKEN"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private fun isProbablyEmulator(): Boolean {
    return (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic")) ||
        Build.FINGERPRINT.startsWith("generic") ||
        Build.FINGERPRINT.startsWith("unknown") ||
        Build.HARDWARE.contains("goldfish") ||
        Build.HARDWARE.contains("ranchu") ||
        Build.MODEL.contains("google_sdk") ||
        Build.MODEL.contains("Emulator") ||
        Build.MODEL.contains("Android SDK built for x86") ||
        Build.MANUFACTURER.contains("Genymotion") ||
        Build.PRODUCT.contains("sdk_gphone") ||
        Build.PRODUCT.contains("google_sdk") ||
        Build.PRODUCT.contains("sdk") ||
        Build.PRODUCT.contains("sdk_x86") ||
        Build.PRODUCT.contains("vbox86p") ||
        Build.PRODUCT.contains("emulator") ||
        Build.PRODUCT.contains("simulator")
}

fun ensureDefaultFirebaseApp(context: Context): FirebaseApp? {
    val appCtx = context.applicationContext ?: context
    FirebaseApp.getApps(appCtx).firstOrNull()?.let { return it }

    FirebaseApp.initializeApp(appCtx)?.let { return it }

    // Fallback: explicitly resolve generated google-services string resources from this package
    val appId = readPackageStringResource(appCtx, "google_app_id")
    val apiKey = readPackageStringResource(appCtx, "google_api_key")
    val projectId = readPackageStringResource(appCtx, "project_id")

    if (!appId.isNullOrBlank() && !apiKey.isNullOrBlank()) {
        val builder = FirebaseOptions.Builder()
            .setApplicationId(appId)
            .setApiKey(apiKey)
        if (!projectId.isNullOrBlank()) {
            builder.setProjectId(projectId)
        }
        readPackageStringResource(appCtx, "gcm_defaultSenderId")?.let {
            builder.setGcmSenderId(it)
        }
        readPackageStringResource(appCtx, "google_storage_bucket")?.let {
            builder.setStorageBucket(it)
        }
        return runCatching {
            FirebaseApp.initializeApp(appCtx, builder.build())
        }.onSuccess {
            AppLogger.i(AppLogCategory.APP, TAG, "FirebaseApp initialized via explicit resource fallback (project=$projectId)")
        }.onFailure { err ->
            AppLogger.e(AppLogCategory.APP, TAG, "Explicit FirebaseApp fallback failed", err)
        }.getOrNull()
    }

    return null
}

private fun readPackageStringResource(context: Context, name: String): String? {
    val resId = context.resources.getIdentifier(name, "string", context.packageName)
    if (resId == 0) return null
    return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val firebaseApp = ensureDefaultFirebaseApp(context)
        if (firebaseApp == null) {
            val hasGoogleAppId = readPackageStringResource(context, "google_app_id") != null
            val msg = if (!hasGoogleAppId) {
                "Firebase is not configured in this APK build: google_app_id resource is missing (ensure app/google-services.json is included when building)."
            } else {
                "FirebaseApp failed to initialize even though google_app_id is present."
            }
            Log.e(TAG, msg)
            AppLogger.e(AppLogCategory.APP, TAG, msg)
            return
        }

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            val persistenceKey = firebaseApp.persistenceKey
            val prefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )

            val hasIntentToken = if (!debugToken.isNullOrEmpty()) {
                // Synchronous commit() is required before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .putBoolean(HAS_INTENT_DEBUG_TOKEN_KEY, true)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
                AppLogger.d(AppLogCategory.APP, TAG, "App Check debug secret configured from launch intent")
                true
            } else {
                prefs.getBoolean(HAS_INTENT_DEBUG_TOKEN_KEY, false)
            }

            val siteKey = readPackageStringResource(context, RECAPTCHA_SITE_KEY_RES)
            if (!hasIntentToken && !isProbablyEmulator() && !siteKey.isNullOrBlank()) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for physical device debug build.")
                AppLogger.i(
                    AppLogCategory.APP,
                    TAG,
                    "Physical device without launch debug token; installed RecaptchaAppCheckProviderFactory"
                )
            } else {
                if (!hasIntentToken) {
                    Log.w(TAG, "No debug token found in Intent extra.")
                    AppLogger.w(AppLogCategory.APP, TAG, "No App Check debug token found in launch intent")
                }
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d(TAG, "DebugAppCheckProviderFactory installed.")
                AppLogger.i(AppLogCategory.APP, TAG, "DebugAppCheckProviderFactory installed")
            }
        } else {
            val siteKey = readPackageStringResource(context, RECAPTCHA_SITE_KEY_RES)
            if (!siteKey.isNullOrBlank()) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                AppLogger.i(AppLogCategory.APP, TAG, "RecaptchaAppCheckProviderFactory installed")
            } else {
                Log.e(TAG, "recaptcha_site_key string resource is missing or blank.")
                AppLogger.e(AppLogCategory.APP, TAG, "recaptcha_site_key string resource is missing or blank")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        AppLogger.e(AppLogCategory.APP, TAG, "Failed to initialize Firebase App Check", e)
    }
}
