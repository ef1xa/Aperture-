package com.example

import com.example.ai.AppCheckProviderChoice
import com.example.ai.chooseAppCheckProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class AppCheckInitializerTest {

    @Test
    fun debugBuildWithHarnessIntentTokenSelectsDebugHarnessToken() {
        val choice = chooseAppCheckProvider(
            isDebugBuild = true,
            hasIntentDebugToken = true,
            hasStoredHarnessToken = false,
            hasRecaptchaSiteKey = true
        )
        assertEquals(AppCheckProviderChoice.DEBUG_HARNESS_TOKEN, choice)
    }

    @Test
    fun debugBuildRelaunchWithStoredHarnessTokenReusesDebugProvider() {
        val choice = chooseAppCheckProvider(
            isDebugBuild = true,
            hasIntentDebugToken = false,
            hasStoredHarnessToken = true,
            hasRecaptchaSiteKey = true
        )
        assertEquals(AppCheckProviderChoice.DEBUG_STORED_HARNESS_TOKEN, choice)
    }

    @Test
    fun debugApkLaunchedOnPhysicalDeviceWithoutHarnessTokenUsesRecaptcha() {
        val choice = chooseAppCheckProvider(
            isDebugBuild = true,
            hasIntentDebugToken = false,
            hasStoredHarnessToken = false,
            hasRecaptchaSiteKey = true
        )
        assertEquals(AppCheckProviderChoice.RECAPTCHA, choice)
    }

    @Test
    fun debugApkWithoutTokenOrRecaptchaKeyFallsBackToDebug() {
        val choice = chooseAppCheckProvider(
            isDebugBuild = true,
            hasIntentDebugToken = false,
            hasStoredHarnessToken = false,
            hasRecaptchaSiteKey = false
        )
        assertEquals(AppCheckProviderChoice.DEBUG_FALLBACK_NO_SITE_KEY, choice)
    }

    @Test
    fun releaseBuildAlwaysUsesRecaptchaWhenSiteKeyPresent() {
        val choice = chooseAppCheckProvider(
            isDebugBuild = false,
            hasIntentDebugToken = true,
            hasStoredHarnessToken = true,
            hasRecaptchaSiteKey = true
        )
        assertEquals(AppCheckProviderChoice.RECAPTCHA, choice)
    }

    @Test
    fun debugApkWithCustomUserDebugTokenUsesUserTokenOverRecaptcha() {
        val choice = chooseAppCheckProvider(
            isDebugBuild = true,
            hasIntentDebugToken = false,
            hasStoredHarnessToken = false,
            hasCustomDebugToken = true,
            hasRecaptchaSiteKey = true
        )
        assertEquals(AppCheckProviderChoice.DEBUG_USER_TOKEN, choice)
    }

    @Test
    fun harnessIntentTokenAlwaysOverridesCustomUserDebugToken() {
        val choice = chooseAppCheckProvider(
            isDebugBuild = true,
            hasIntentDebugToken = true,
            hasStoredHarnessToken = false,
            hasCustomDebugToken = true,
            hasRecaptchaSiteKey = true
        )
        assertEquals(AppCheckProviderChoice.DEBUG_HARNESS_TOKEN, choice)
    }

    @Test
    fun releaseBuildWithoutSiteKeySelectsNone() {
        val choice = chooseAppCheckProvider(
            isDebugBuild = false,
            hasIntentDebugToken = false,
            hasStoredHarnessToken = false,
            hasRecaptchaSiteKey = false
        )
        assertEquals(AppCheckProviderChoice.NONE, choice)
    }
}
