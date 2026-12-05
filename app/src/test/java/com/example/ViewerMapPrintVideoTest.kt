package com.example

import com.example.ui.MapTileMath
import com.example.ui.PhotoPrintMath
import com.example.ui.VideoViewportMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerMapPrintVideoTest {

    @Test
    fun mapTileMath_roundTripsCoordinatesAccurately() {
        val lat = 37.4220936
        val lng = -122.083922
        val (tx, ty) = MapTileMath.latLngToTileCoords(lat, lng, zoom = 15)
        val (roundLat, roundLng) = MapTileMath.tileCoordsToLatLng(tx, ty, zoom = 15)
        assertEquals(lat, roundLat, 1e-5)
        assertEquals(lng, roundLng, 1e-5)
    }

    @Test
    fun mapTileMath_clampsZoomAndComputesZeroPinOffsetWhenCentered() {
        assertEquals(MapTileMath.MIN_ZOOM, MapTileMath.clampZoom(0))
        assertEquals(MapTileMath.MAX_ZOOM, MapTileMath.clampZoom(25))

        val offset = MapTileMath.computePinPixelOffset(
            pinLat = 48.8566,
            pinLng = 2.3522,
            centerLat = 48.8566,
            centerLng = 2.3522,
            zoom = 15,
            tileSizePx = 256f
        )
        assertEquals(0f, offset.x, 0.01f)
        assertEquals(0f, offset.y, 0.01f)
    }

    @Test
    fun mapTileMath_panningShiftsCenterAndUpdatesPinOffset() {
        val startLat = 40.7128
        val startLng = -74.0060
        val (newLat, newLng) = MapTileMath.panCenterByPixels(
            centerLat = startLat,
            centerLng = startLng,
            deltaPxX = 128f,
            deltaPxY = -64f,
            zoom = 15,
            tileSizePx = 256f
        )
        val pinOffset = MapTileMath.computePinPixelOffset(
            pinLat = startLat,
            pinLng = startLng,
            centerLat = newLat,
            centerLng = newLng,
            zoom = 15,
            tileSizePx = 256f
        )
        // Dragging the map right (+128) and up (-64) moves the pinned spot +128px right and -64px up
        assertEquals(128f, pinOffset.x, 0.5f)
        assertEquals(-64f, pinOffset.y, 0.5f)
    }

    @Test
    fun photoPrintMath_suggestsOrientationAndCentersAspectFit() {
        assertTrue(PhotoPrintMath.shouldPreferLandscape(4000, 3000))
        assertFalse(PhotoPrintMath.shouldPreferLandscape(3000, 4000))
        assertFalse(PhotoPrintMath.shouldPreferLandscape(2000, 2000))

        // 4:3 photo fitted into a 600x800 portrait printable area
        val layout = PhotoPrintMath.computeCenteredFitRect(
            imageWidth = 4000f,
            imageHeight = 3000f,
            contentLeft = 20f,
            contentTop = 30f,
            contentWidth = 600f,
            contentHeight = 800f
        )
        assertEquals(600f, layout.width, 0.01f)
        assertEquals(450f, layout.height, 0.01f)
        assertEquals(20f, layout.left, 0.01f)
        assertEquals(30f + 175f, layout.top, 0.01f)
    }

    @Test
    fun photoPrintMath_multiPhotoBatchHelpersResolvePagesOrientationAndNames() {
        assertEquals("Aperture Photos", PhotoPrintMath.buildPrintJobName(emptyList()))
        assertEquals(
            "Aperture - IMG_20250101",
            PhotoPrintMath.buildPrintJobName(listOf("IMG_20250101.jpg"))
        )
        assertEquals(
            "Aperture - 4 photos",
            PhotoPrintMath.buildPrintJobName(listOf("a.jpg", "b.jpg", "c.jpg", "d.jpg"))
        )

        // Majority landscape chooses landscape; tie or majority portrait stays portrait
        assertTrue(
            PhotoPrintMath.shouldPreferLandscapeForBatch(
                listOf(4000 to 3000, 1920 to 1080, 1080 to 1920)
            )
        )
        assertFalse(
            PhotoPrintMath.shouldPreferLandscapeForBatch(
                listOf(4000 to 3000, 1080 to 1920)
            )
        )

        // Page range expansion handles ALL_PAGES (0..Int.MAX_VALUE), subsets, overlaps, and clamping
        assertEquals(
            listOf(0, 1, 2, 3),
            PhotoPrintMath.resolveRequestedPageIndices(listOf(0..Int.MAX_VALUE), totalPages = 4)
        )
        assertEquals(
            listOf(0, 2, 3, 5),
            PhotoPrintMath.resolveRequestedPageIndices(listOf(2..3, 0..0, 3..3, 5..99), totalPages = 6)
        )
        assertEquals(
            emptyList<Int>(),
            PhotoPrintMath.resolveRequestedPageIndices(listOf(10..12), totalPages = 3)
        )

        // Compacts written indices back into contiguous Print PageRange spans
        assertEquals(
            listOf(0..2, 4..5, 8..8),
            PhotoPrintMath.compactPageRanges(listOf(8, 1, 0, 2, 5, 4, 2))
        )

        // Adaptive max edge scales down safely for larger multi-page print batches
        assertTrue(PhotoPrintMath.maxEdgePxForBatch(1) >= PhotoPrintMath.maxEdgePxForBatch(5))
        assertTrue(PhotoPrintMath.maxEdgePxForBatch(5) >= PhotoPrintMath.maxEdgePxForBatch(15))
        assertTrue(PhotoPrintMath.maxEdgePxForBatch(15) >= PhotoPrintMath.maxEdgePxForBatch(40))
    }

    @Test
    fun videoViewportMath_aspectFitsPortraitVideoInLandscapeWithoutClipping() {
        // 9:16 portrait video on a 2400x1080 landscape screen must fit by height (not clip top/bottom!)
        val portraitAspect = VideoViewportMath.computeEffectiveAspectRatio(1080, 1920)
        val (fitW, fitH) = VideoViewportMath.computeAspectFitSize(
            containerWidth = 2400f,
            containerHeight = 1080f,
            videoAspectRatio = portraitAspect
        )
        assertEquals(1080f, fitH, 0.5f)
        assertEquals(607.5f, fitW, 0.5f)
        assertTrue(fitW <= 2400f && fitH <= 1080f)
    }

    @Test
    fun videoViewportMath_swapsAspectRatioFor90DegreeUnappliedRotation() {
        val aspect = VideoViewportMath.computeEffectiveAspectRatio(
            width = 1920,
            height = 1080,
            pixelWidthHeightRatio = 1f,
            unappliedRotationDegrees = 90
        )
        assertEquals(1080f / 1920f, aspect, 0.001f)
    }

    @Test
    fun mapTileMath_buildsGoogleMapsTileUrlSafely() {
        val url = MapTileMath.buildGoogleMapsTileUrl(tileX = 5242, tileY = 12661, zoom = 15)
        assertTrue(url.startsWith("https://mt"))
        assertTrue(url.contains(".google.com/vt/lyrs=m&hl=en&x=5242&y=12661&z=15"))

        // Negative tileX wraps around world bounds cleanly
        val wrapped = MapTileMath.buildGoogleMapsTileUrl(tileX = -1, tileY = -5, zoom = 4)
        assertTrue(wrapped.contains("&x=15&y=0&z=4"))
    }

    @Test
    fun normalizeDestinationRelativePath_sanitizesAndPreservesAllowedMediaRoots() {
        assertEquals(
            "DCIM/Camera/",
            com.example.data.MediaFolderPathUtils.normalizeDestinationRelativePath("DCIM/Camera", isVideo = false)
        )
        assertEquals(
            "Pictures/Vacation/",
            com.example.data.MediaFolderPathUtils.normalizeDestinationRelativePath("Vacation", isVideo = false)
        )
        assertEquals(
            "Movies/Clips/",
            com.example.data.MediaFolderPathUtils.normalizeDestinationRelativePath("Clips", isVideo = true)
        )
        assertEquals(
            "Pictures/SafeFolder/",
            com.example.data.MediaFolderPathUtils.normalizeDestinationRelativePath("../SafeFolder//", isVideo = false)
        )
    }
}
