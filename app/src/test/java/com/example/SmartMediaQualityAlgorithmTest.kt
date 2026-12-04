package com.example

import com.example.data.PhotoSource
import com.example.data.QualityCandidate
import com.example.data.QualityRejectionReason
import com.example.data.SmartMediaQualityAlgorithm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartMediaQualityAlgorithmTest {

    @Test
    fun `junk cache stickers and thumbnail folders are filtered out`() {
        assertTrue(SmartMediaQualityAlgorithm.isJunkOrThumbnailFolder("DCIM/.thumbnails"))
        assertTrue(SmartMediaQualityAlgorithm.isJunkOrThumbnailFolder("Android/data/com.whatsapp/cache"))
        assertTrue(SmartMediaQualityAlgorithm.isJunkOrThumbnailFolder("WhatsApp/Media/WhatsApp Stickers"))
        assertTrue(SmartMediaQualityAlgorithm.isJunkOrThumbnailFolder("WhatsApp/Media/.Statuses"))

        assertFalse(SmartMediaQualityAlgorithm.isJunkOrThumbnailFolder("DCIM/Camera"))
        assertFalse(SmartMediaQualityAlgorithm.isJunkOrThumbnailFolder("Pictures/Vacations"))
        assertFalse(SmartMediaQualityAlgorithm.isJunkOrThumbnailFolder("Movies/Trips"))
    }

    @Test
    fun `low resolution tiny and overcompressed photos and low bitrate videos are rejected`() {
        val highResPhoto = QualityCandidate(
            id = "good_photo",
            displayName = "IMG_2026_01.jpg",
            folderPath = "DCIM/Camera",
            mimeType = "image/jpeg",
            width = 4096,
            height = 3072,
            sizeBytes = 4_800_000L,
            isVideo = false,
            durationMillis = 0L,
            effectiveTimestampMillis = 1_765_000_000_000L,
            source = PhotoSource.CAMERA_FOLDER_SAF
        )
        assertNull(SmartMediaQualityAlgorithm.evaluateCandidate(highResPhoto))

        val lowResThumbPhoto = highResPhoto.copy(
            id = "thumb_photo",
            width = 320,
            height = 240,
            sizeBytes = 65_000L
        )
        assertEquals(
            QualityRejectionReason.LOW_RESOLUTION_PHOTO,
            SmartMediaQualityAlgorithm.evaluateCandidate(lowResThumbPhoto)
        )

        val tinyFilePhoto = highResPhoto.copy(
            id = "tiny_photo",
            width = 800,
            height = 600,
            sizeBytes = 12_000L
        )
        assertEquals(
            QualityRejectionReason.TINY_LOW_QUALITY_FILE,
            SmartMediaQualityAlgorithm.evaluateCandidate(tinyFilePhoto)
        )

        val overcompressedLargePhoto = highResPhoto.copy(
            id = "overcompressed_photo",
            width = 4000,
            height = 3000, // 12MP
            sizeBytes = 120_000L // 0.01 bytes/pixel < 0.035 threshold
        )
        assertEquals(
            QualityRejectionReason.OVERCOMPRESSED_PHOTO,
            SmartMediaQualityAlgorithm.evaluateCandidate(overcompressedLargePhoto)
        )

        val goodVideo = QualityCandidate(
            id = "good_video",
            displayName = "VID_2026_01.mp4",
            folderPath = "DCIM/Camera",
            mimeType = "video/mp4",
            width = 3840,
            height = 2160,
            sizeBytes = 42_000_000L,
            isVideo = true,
            durationMillis = 10_000L,
            effectiveTimestampMillis = 1_765_000_000_000L,
            source = PhotoSource.CAMERA_FOLDER_SAF
        )
        assertNull(SmartMediaQualityAlgorithm.evaluateCandidate(goodVideo))

        val lowResVideo = goodVideo.copy(id = "low_res_vid", width = 640, height = 360, sizeBytes = 1_500_000L)
        assertEquals(
            QualityRejectionReason.LOW_RESOLUTION_VIDEO,
            SmartMediaQualityAlgorithm.evaluateCandidate(lowResVideo)
        )

        val lowBitrateVideo = goodVideo.copy(
            id = "low_bitrate_vid",
            width = 1280,
            height = 720,
            sizeBytes = 300_000L, // 300KB over 20s => ~120kbps < 350kbps
            durationMillis = 20_000L
        )
        assertEquals(
            QualityRejectionReason.LOW_BITRATE_VIDEO,
            SmartMediaQualityAlgorithm.evaluateCandidate(lowBitrateVideo)
        )
    }

    @Test
    fun `cross folder smart filter keeps highest quality copy and preserves google photos copies`() {
        val ts = 1_765_000_000_000L
        val originalCamera = QualityCandidate(
            id = "cam_orig",
            displayName = "IMG_8899.jpg",
            folderPath = "DCIM/Camera",
            mimeType = "image/jpeg",
            width = 4096,
            height = 3072,
            sizeBytes = 6_400_000L,
            isVideo = false,
            durationMillis = 0L,
            effectiveTimestampMillis = ts,
            source = PhotoSource.CAMERA_FOLDER_SAF
        )
        val compressedDownloadCopy = originalCamera.copy(
            id = "dl_compressed",
            displayName = "IMG_8899(1).jpg",
            folderPath = "Download",
            width = 1600,
            height = 1200,
            sizeBytes = 380_000L
        )
        val googlePhotosCopy = originalCamera.copy(
            id = "gp_copy",
            displayName = "IMG_8899.jpg",
            folderPath = "Google Photos",
            width = 4096,
            height = 3072,
            sizeBytes = 3_100_000L,
            source = PhotoSource.GOOGLE_PHOTOS
        )
        val cacheThumb = originalCamera.copy(
            id = "cache_thumb",
            displayName = "thumb_8899.jpg",
            folderPath = "Pictures/.thumbnails",
            width = 256,
            height = 192,
            sizeBytes = 14_000L
        )

        val report = SmartMediaQualityAlgorithm.filterCandidates(
            listOf(originalCamera, compressedDownloadCopy, googlePhotosCopy, cacheThumb)
        )

        assertTrue("cam_orig" in report.keptIds)
        assertTrue("gp_copy" in report.keptIds)
        assertFalse("dl_compressed" in report.keptIds)
        assertFalse("cache_thumb" in report.keptIds)
        assertEquals(2, report.rejectedCount)
        assertEquals(1, report.rejectedByReason[QualityRejectionReason.JUNK_OR_THUMBNAIL_FOLDER])
        assertEquals(1, report.rejectedByReason[QualityRejectionReason.SUPERSEDED_BY_HIGHER_QUALITY_COPY])
    }
}
