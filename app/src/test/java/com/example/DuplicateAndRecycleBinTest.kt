package com.example

import com.example.data.DriveBackedUpFile
import com.example.data.DuplicateMatchType
import com.example.data.DuplicateQualityLogic
import com.example.data.GoogleDriveBackupManager
import com.example.data.GoogleDriveUploadProgress
import com.example.data.GooglePhotosSyncSummary
import com.example.data.MediaFingerprint
import com.example.data.MediaType
import com.example.data.PhotoSource
import com.example.data.RecycleBinCodec
import com.example.data.SyncStorageRetention
import com.example.data.TrashedMediaItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateAndRecycleBinTest {

    @Test
    fun `recycle bin retention countdown and expiration filtering work accurately`() {
        val now = 1_765_000_000_000L
        val dayMs = RecycleBinCodec.MILLIS_PER_DAY

        val freshItem = TrashedMediaItem(
            id = "fresh_1",
            displayName = "IMG_FRESH.jpg",
            originalFolderPath = "DCIM/Camera",
            originalUriString = "content://media/external/images/media/1",
            originalSource = PhotoSource.MEDIA_STORE_CAMERA,
            mimeType = "image/jpeg",
            mediaType = MediaType.PHOTO,
            sizeBytes = 4_200_000L,
            width = 4096,
            height = 3072,
            durationMillis = 0L,
            dateTakenMillis = now - 5 * dayMs,
            dateModifiedMillis = now - 5 * dayMs,
            trashedAtMillis = now - 2 * dayMs,
            stagedFileName = "staged_fresh.jpg",
            stagedUriString = "content://com.example.fileprovider/recycle_bin/staged_fresh.jpg"
        )

        val expiredItem = freshItem.copy(
            id = "expired_1",
            displayName = "IMG_EXPIRED.jpg",
            trashedAtMillis = now - 31 * dayMs,
            stagedFileName = "staged_expired.jpg"
        )

        assertEquals(28, freshItem.remainingRetentionDays(nowMillis = now))
        assertEquals(0, expiredItem.remainingRetentionDays(nowMillis = now))

        val (active, expired) = RecycleBinCodec.filterExpired(
            items = listOf(freshItem, expiredItem),
            nowMillis = now
        )
        assertEquals(listOf("fresh_1"), active.map { it.id })
        assertEquals(listOf("expired_1"), expired.map { it.id })
    }

    @Test
    fun `quality comparison prefers higher resolution and larger un-compressed files`() {
        // 50MP Find X9 Ultra capture vs 12MP downscaled Google Photos / WhatsApp copy
        assertTrue(
            DuplicateQualityLogic.compareQuality(
                aWidth = 8192,
                aHeight = 6144,
                aSizeBytes = 14_000_000L,
                bWidth = 4096,
                bHeight = 3072,
                bSizeBytes = 3_200_000L
            ) > 0
        )

        // Same resolution, significantly larger file size wins (higher bitrate/less JPEG compression)
        assertTrue(
            DuplicateQualityLogic.compareQuality(
                aWidth = 4000,
                aHeight = 3000,
                aSizeBytes = 6_500_000L,
                bWidth = 4000,
                bHeight = 3000,
                bSizeBytes = 1_800_000L
            ) > 0
        )

        // Negligible <3% pixel difference & <5% size difference treated as equal quality
        assertEquals(
            0,
            DuplicateQualityLogic.compareQuality(
                aWidth = 4000,
                aHeight = 3000,
                aSizeBytes = 4_000_000L,
                bWidth = 4000,
                bHeight = 3000,
                bSizeBytes = 4_050_000L
            )
        )

        val rawLocalScore = DuplicateQualityLogic.computeQualityScore(
            width = 8192,
            height = 6144,
            sizeBytes = 18_000_000L,
            source = PhotoSource.CAMERA_FOLDER_SAF,
            hasRichExif = true
        )
        val compressedCloudScore = DuplicateQualityLogic.computeQualityScore(
            width = 4096,
            height = 3072,
            sizeBytes = 2_500_000L,
            source = PhotoSource.GOOGLE_PHOTOS,
            hasRichExif = false
        )
        assertTrue(rawLocalScore > compressedCloudScore)
    }

    @Test
    fun `duplicate match detects exact sha256 and perceptual dHash quality variants`() {
        val baseHash = 0b10101010_11001100_11110000_00001111L
        val variantHash = baseHash xor 0b11L
        val original = MediaFingerprint(
            id = "a",
            displayName = "IMG_001.jpg",
            sha256 = "abc123deadbeef",
            dHash = baseHash,
            width = 4096,
            height = 3072,
            sizeBytes = 5_000_000L,
            dateTakenMillis = 1_760_000_000_000L,
            mediaType = MediaType.PHOTO,
            source = PhotoSource.MEDIA_STORE_CAMERA,
            hasRichExif = true
        )

        val exactClone = original.copy(
            id = "b",
            displayName = "IMG_001_copy.jpg",
            source = PhotoSource.GOOGLE_PHOTOS
        )
        assertEquals(
            DuplicateMatchType.EXACT_FILE,
            DuplicateQualityLogic.isDuplicateMatch(original, exactClone)
        )

        // 2-bit dHash distance + same 4:3 aspect ratio at lower resolution -> QUALITY_VARIANT
        val compressedVariant = original.copy(
            id = "c",
            sha256 = "different_hash_after_reencode",
            dHash = variantHash,
            width = 2048,
            height = 1536,
            sizeBytes = 750_000L,
            source = PhotoSource.GOOGLE_PHOTOS
        )
        assertEquals(2, DuplicateQualityLogic.hammingDistance(baseHash, variantHash))
        assertEquals(
            DuplicateMatchType.QUALITY_VARIANT,
            DuplicateQualityLogic.isDuplicateMatch(original, compressedVariant)
        )

        // Different aspect ratio (16:9 crop vs 4:3) should not be treated as a duplicate
        val croppedVariant = compressedVariant.copy(width = 3840, height = 2160)
        assertFalse(DuplicateQualityLogic.aspectRatioMatches(original.width, original.height, croppedVariant.width, croppedVariant.height))
        assertNull(DuplicateQualityLogic.isDuplicateMatch(original, croppedVariant))

        // Different media type should never match
        val videoVariant = exactClone.copy(mediaType = MediaType.VIDEO)
        assertNull(DuplicateQualityLogic.isDuplicateMatch(original, videoVariant))
    }

    @Test
    fun `cross-library quality check keeps highest quality whether on phone storage or google photos`() {
        val baseHash = 0b01010101_11110000_00110011_10011001L

        // Case 1: Google Photos copy is higher resolution than compressed Phone Storage copy
        val lowResPhone = MediaFingerprint(
            id = "phone_low",
            displayName = "IMG_SHARED.jpg",
            sha256 = "phone_low_sha",
            dHash = baseHash,
            width = 1600,
            height = 1200,
            sizeBytes = 420_000L,
            dateTakenMillis = 1_760_000_000_000L,
            mediaType = MediaType.PHOTO,
            source = PhotoSource.CAMERA_FOLDER_SAF,
            hasRichExif = false
        )
        val highResCloud = lowResPhone.copy(
            id = "gp_high",
            sha256 = "gp_high_sha",
            dHash = baseHash xor 0b1L,
            width = 4096,
            height = 3072,
            sizeBytes = 6_200_000L,
            source = PhotoSource.GOOGLE_PHOTOS,
            hasRichExif = true
        )

        assertEquals(DuplicateMatchType.QUALITY_VARIANT, DuplicateQualityLogic.isDuplicateMatch(lowResPhone, highResCloud))
        assertTrue(
            DuplicateQualityLogic.computeQualityScore(
                highResCloud.width,
                highResCloud.height,
                highResCloud.sizeBytes,
                highResCloud.source,
                highResCloud.hasRichExif
            ) > DuplicateQualityLogic.computeQualityScore(
                lowResPhone.width,
                lowResPhone.height,
                lowResPhone.sizeBytes,
                lowResPhone.source,
                lowResPhone.hasRichExif
            )
        )

        // Case 2: Phone Storage copy is higher resolution than compressed Google Photos copy
        val highResPhone = highResCloud.copy(id = "phone_high", source = PhotoSource.CAMERA_FOLDER_SAF)
        val lowResCloud = lowResPhone.copy(id = "gp_low", source = PhotoSource.GOOGLE_PHOTOS)
        assertTrue(
            DuplicateQualityLogic.computeQualityScore(
                highResPhone.width,
                highResPhone.height,
                highResPhone.sizeBytes,
                highResPhone.source,
                highResPhone.hasRichExif
            ) > DuplicateQualityLogic.computeQualityScore(
                lowResCloud.width,
                lowResCloud.height,
                lowResCloud.sizeBytes,
                lowResCloud.source,
                lowResCloud.hasRichExif
            )
        )
    }

    @Test
    fun `sync storage retention and drive backup metadata defaults are well-formed`() {
        val options = SyncStorageRetention.entries
        assertEquals(3, options.size)
        assertEquals(
            setOf(
                SyncStorageRetention.KEEP_BOTH,
                SyncStorageRetention.KEEP_ON_PHONE_ONLY,
                SyncStorageRetention.KEEP_ON_GOOGLE_PHOTOS_ONLY
            ),
            options.toSet()
        )
        options.forEach { option ->
            assertTrue(option.label.isNotBlank())
            assertTrue(option.shortLabel.isNotBlank())
            assertTrue(option.subtitle.isNotBlank())
        }

        val summary = GooglePhotosSyncSummary(
            backedUpLocalPhotoIds = listOf("local_1", "local_2"),
            backedUpLocalReclaimableBytes = 9_000_000L,
            matchedGooglePhotoIds = listOf("gp_1"),
            matchedGooglePhotosReclaimableBytes = 2_400_000L
        )
        assertEquals(2, summary.backedUpLocalPhotoIds.size)
        assertEquals(1, summary.matchedGooglePhotoIds.size)

        assertEquals("https://www.googleapis.com/auth/drive.file", GoogleDriveBackupManager.DRIVE_FILE_SCOPE)
        assertEquals("Aperture Backup", GoogleDriveBackupManager.APERTURE_FOLDER_NAME)

        val progress = GoogleDriveUploadProgress(
            isRunning = true,
            processedCount = 3,
            totalCount = 10,
            uploadedCount = 2,
            skippedDuplicateCount = 1,
            failedCount = 0,
            currentFileName = "IMG_2026.jpg"
        )
        assertTrue(progress.isRunning)
        assertEquals("IMG_2026.jpg", progress.currentFileName)

        val driveFile = DriveBackedUpFile(
            id = "drive_abc",
            name = "IMG_2026.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 4_500_000L,
            modifiedTimeMillis = 1_765_000_000_000L,
            sha256 = "deadbeef",
            originalFolder = "DCIM/Camera",
            webViewLink = ""
        )
        assertEquals("DCIM/Camera", driveFile.originalFolder)
    }

    @Test
    fun `recycle bin boundary cases handle exact 30 day cutoff, video metadata, and cloud items`() {
        val now = 1_765_000_000_000L
        val dayMs = RecycleBinCodec.MILLIS_PER_DAY
        val exactCutoff = now - RecycleBinCodec.DEFAULT_RETENTION_DAYS * dayMs

        val cutoffItem = TrashedMediaItem(
            id = "cutoff_video",
            displayName = "VID_CUTOFF.mp4",
            originalFolderPath = "Movies/Clips",
            originalUriString = "content://media/external/video/media/99",
            originalSource = PhotoSource.MEDIA_STORE_CAMERA,
            mimeType = "video/mp4",
            mediaType = MediaType.VIDEO,
            sizeBytes = 24_000_000L,
            width = 1920,
            height = 1080,
            durationMillis = 42_500L,
            dateTakenMillis = now - 40 * dayMs,
            dateModifiedMillis = now - 40 * dayMs,
            trashedAtMillis = exactCutoff,
            stagedFileName = "staged_cutoff.mp4",
            stagedUriString = "content://com.example.fileprovider/recycle_bin/staged_cutoff.mp4"
        )

        val almostExpiredVideo = cutoffItem.copy(
            id = "video_1d_left",
            trashedAtMillis = exactCutoff + 1_000L,
            stagedFileName = "staged_1d.mp4"
        )

        val futureSkewPhoto = cutoffItem.copy(
            id = "future_gp",
            displayName = "GP_PHOTO.jpg",
            originalSource = PhotoSource.GOOGLE_PHOTOS,
            mimeType = "image/jpeg",
            mediaType = MediaType.PHOTO,
            durationMillis = 0L,
            trashedAtMillis = now + 5_000L,
            stagedFileName = "staged_gp.jpg"
        )

        assertTrue(cutoffItem.isVideo)
        assertFalse(futureSkewPhoto.isVideo)
        assertEquals(0, cutoffItem.remainingRetentionDays(nowMillis = now))
        assertEquals(1, almostExpiredVideo.remainingRetentionDays(nowMillis = now))
        assertEquals(30, futureSkewPhoto.remainingRetentionDays(nowMillis = now))

        val (active, expired) = RecycleBinCodec.filterExpired(
            items = listOf(cutoffItem, almostExpiredVideo, futureSkewPhoto),
            nowMillis = now
        )
        assertEquals(listOf("video_1d_left", "future_gp"), active.map { it.id })
        assertEquals(listOf("cutoff_video"), expired.map { it.id })
    }
}
