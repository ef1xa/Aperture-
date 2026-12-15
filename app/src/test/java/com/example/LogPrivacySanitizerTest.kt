package com.example

import com.example.logging.LogPrivacySanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogPrivacySanitizerTest {

    @Test
    fun redactsContentAndFileUris() {
        val raw = "Saved copy at content://media/external/images/media/12729 and file:///storage/emulated/0/DCIM/Camera/IMG_001.jpg"
        val clean = LogPrivacySanitizer.sanitize(raw)

        assertFalse(clean.contains("12729"))
        assertFalse(clean.contains("IMG_001.jpg"))
        assertFalse(clean.contains("content://"))
        assertFalse(clean.contains("file:///"))
        assertTrue(clean.contains("<redacted-uri>"))
    }

    @Test
    fun redactsStoragePathsAndMediaFilenames() {
        val raw = "Moved /storage/emulated/0/DCIM/Family/passport_scan.jpg to Pictures/Private/doc.pdf"
        val clean = LogPrivacySanitizer.sanitize(raw)

        assertFalse(clean.contains("Family"))
        assertFalse(clean.contains("passport_scan.jpg"))
        assertFalse(clean.contains("Private"))
        assertFalse(clean.contains("doc.pdf"))
        assertTrue(clean.contains("<redacted-path>"))
    }

    @Test
    fun redactsStandaloneMediaFilenames() {
        val raw = "Ultra HDR active for IMG20261204075510.jpg and clip_vacation.mp4"
        val clean = LogPrivacySanitizer.sanitize(raw)

        assertFalse(clean.contains("IMG20261204075510.jpg"))
        assertFalse(clean.contains("clip_vacation.mp4"))
        assertEquals("Ultra HDR active for <redacted-file> and <redacted-file>", clean)
    }

    @Test
    fun redactsEmailPhoneGpsAndSecrets() {
        val raw = "User alice.smith@example.com phone +1-555-234-5678 at 37.7749, -122.4194 with pin=4829 token:abc123xyz ip 192.168.1.42"
        val clean = LogPrivacySanitizer.sanitize(raw)

        assertFalse(clean.contains("alice.smith@example.com"))
        assertFalse(clean.contains("555-234-5678"))
        assertFalse(clean.contains("37.7749"))
        assertFalse(clean.contains("-122.4194"))
        assertFalse(clean.contains("4829"))
        assertFalse(clean.contains("abc123xyz"))
        assertFalse(clean.contains("192.168.1.42"))
        assertTrue(clean.contains("<redacted-email>"))
        assertTrue(clean.contains("<redacted-phone>"))
        assertTrue(clean.contains("<redacted-coords>"))
        assertTrue(clean.contains("pin=<redacted>"))
        assertTrue(clean.contains("token:<redacted>"))
        assertTrue(clean.contains("<redacted-ip>"))
    }

    @Test
    fun preservesSafeTechnicalDiagnosticMetrics() {
        val raw = "Scan completed in 89ms: found 729 items across 23 folders (filteredLowQuality=41)"
        assertEquals(raw, LogPrivacySanitizer.sanitize(raw))
    }

    @Test
    fun sanitizesStackTraceExceptionMessageWhileKeepingFrames() {
        val trace = """
            java.io.FileNotFoundException: /storage/emulated/0/DCIM/Secret/photo.jpg: open failed
            	at java.io.FileInputStream.open0(Native Method)
            	at com.example.data.CameraFolderScanner.copy(CameraFolderScanner.kt:1100)
        """.trimIndent()
        val clean = LogPrivacySanitizer.sanitizeStackTrace(trace).orEmpty()

        assertFalse(clean.contains("Secret"))
        assertFalse(clean.contains("photo.jpg"))
        assertTrue(clean.contains("<redacted-path>"))
        assertTrue(clean.contains("at com.example.data.CameraFolderScanner.copy(CameraFolderScanner.kt:1100)"))
    }
}
