package com.example

import com.example.data.SmartSearchPreset
import com.example.data.VaultPinCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartSearchAndVaultTest {

    @Test
    fun `vault pin crypto hashes with random salt and verifies exact pin only`() {
        val saltA = VaultPinCrypto.generateSaltHex()
        val saltB = VaultPinCrypto.generateSaltHex()
        assertEquals(32, saltA.length)
        assertNotEquals(saltA, saltB)

        val hash = VaultPinCrypto.hashPin("4829", saltA)
        assertEquals(64, hash.length)
        assertTrue(VaultPinCrypto.verifyPin("4829", saltA, hash))
        assertFalse(VaultPinCrypto.verifyPin("4828", saltA, hash))
        assertFalse(VaultPinCrypto.verifyPin("4829", saltB, hash))
        assertFalse(VaultPinCrypto.verifyPin("", saltA, hash))
        assertFalse(VaultPinCrypto.verifyPin("4829", "", hash))
    }

    @Test
    fun `smart search presets expose expected discovery filters`() {
        val presets = SmartSearchPreset.entries
        assertTrue(SmartSearchPreset.ALL in presets)
        assertTrue(SmartSearchPreset.ULTRA_HDR in presets)
        assertTrue(SmartSearchPreset.WITH_LOCATION in presets)
        assertTrue(SmartSearchPreset.SCREENSHOTS in presets)
        assertTrue(SmartSearchPreset.SELFIES in presets)
        assertTrue(SmartSearchPreset.HIGH_RES in presets)
        assertTrue(SmartSearchPreset.LARGE_FILES in presets)
        assertTrue(SmartSearchPreset.RECENT_30_DAYS in presets)
    }
}
