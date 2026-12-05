package com.example

import com.example.data.CollectionFolderSorter
import com.example.data.ScannedFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class CollectionFolderSorterTest {

    private fun utcMillis(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
        }.timeInMillis

    private fun folder(
        path: String,
        photoCount: Int = 10,
        lastModifiedMillis: Long = 0L,
        isDefaultCameraRoot: Boolean = path.equals("DCIM/Camera", ignoreCase = true),
        isSubfolderOfCamera: Boolean = path.lowercase(Locale.US).startsWith("dcim/camera/")
    ) = ScannedFolder(
        path = path,
        name = path.substringAfterLast('/'),
        photoCount = photoCount,
        videoCount = 0,
        totalSizeBytes = photoCount * 1_000_000L,
        coverUri = null,
        coverIsVideo = false,
        lastModifiedMillis = lastModifiedMillis,
        isDefaultCameraRoot = isDefaultCameraRoot,
        isSubfolderOfCamera = isSubfolderOfCamera
    )

    @Test
    fun sortCollections_cameraFirst_thenTimestampedNewestToOldest_thenUntimestampedAlpha() {
        val recentUnzipMtime = utcMillis(2026, 12, 5)
        val input = listOf(
            folder("Pictures/Google Photos/Photos from 2023", photoCount = 400, lastModifiedMillis = recentUnzipMtime),
            folder("Pictures/Zebra Empty", photoCount = 0, lastModifiedMillis = 0L),
            folder("Pictures/Screenshots", photoCount = 5, lastModifiedMillis = utcMillis(2026, 11, 20)),
            folder("Pictures/Google Photos/Photos from 2026", photoCount = 30, lastModifiedMillis = utcMillis(2026, 6, 14)),
            folder("DCIM/Camera", photoCount = 12, lastModifiedMillis = utcMillis(2025, 1, 1)),
            folder("Pictures/2025-08-14 Vacation", photoCount = 45, lastModifiedMillis = recentUnzipMtime),
            folder("Pictures/Google Photos/Photos from 2024", photoCount = 220, lastModifiedMillis = recentUnzipMtime),
            folder("Pictures/Archive Empty", photoCount = 0, lastModifiedMillis = 0L)
        )

        val sorted = CollectionFolderSorter.sortCollections(input)
        assertEquals(
            listOf(
                "DCIM/Camera",
                "Pictures/Screenshots",
                "Pictures/Google Photos/Photos from 2026",
                "Pictures/2025-08-14 Vacation",
                "Pictures/Google Photos/Photos from 2024",
                "Pictures/Google Photos/Photos from 2023",
                "Pictures/Archive Empty",
                "Pictures/Zebra Empty"
            ),
            sorted.map { it.path }
        )
    }

    @Test
    fun parseNameTimestamp_handlesCommonDateFormats() {
        assertNotNull(CollectionFolderSorter.parseNameTimestamp("Photos from 2026"))
        assertNotNull(CollectionFolderSorter.parseNameTimestamp("2025-08-14 Beach"))
        assertNotNull(CollectionFolderSorter.parseNameTimestamp("20240518_Event"))
        assertNotNull(CollectionFolderSorter.parseNameTimestamp("May 2025"))
        assertNotNull(CollectionFolderSorter.parseNameTimestamp("2023_09"))
        assertNull(CollectionFolderSorter.parseNameTimestamp("Screenshots"))
        assertNull(CollectionFolderSorter.parseNameTimestamp("Downloads"))
    }

    @Test
    fun buildSiblingRenamedPath_preservesParentAndSanitizes() {
        assertEquals(
            "Pictures/Google Photos/2024 Memories",
            CollectionFolderSorter.buildSiblingRenamedPath(
                currentFolderPath = "Pictures/Google Photos/Photos from 2024",
                newFolderName = "2024 Memories",
                hasAnyVideo = false
            )
        )
        assertEquals(
            "DCIM/Summer Trip",
            CollectionFolderSorter.buildSiblingRenamedPath(
                currentFolderPath = "DCIM/Old Trip",
                newFolderName = "Summer/Trip?!",
                hasAnyVideo = false
            )
        )
        assertNull(
            CollectionFolderSorter.buildSiblingRenamedPath(
                currentFolderPath = "Pictures/Vacation",
                newFolderName = "Vacation",
                hasAnyVideo = false
            )
        )
        assertNull(
            CollectionFolderSorter.buildSiblingRenamedPath(
                currentFolderPath = "Pictures/Vacation",
                newFolderName = "   ",
                hasAnyVideo = false
            )
        )
    }
}
