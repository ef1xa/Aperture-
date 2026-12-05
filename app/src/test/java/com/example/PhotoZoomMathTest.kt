package com.example

import androidx.compose.ui.geometry.Offset
import com.example.ui.PhotoZoomMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoZoomMathTest {

    @Test
    fun pinchWithUnspecifiedCentroidOrNanNeverProducesNanOffset() {
        val (scale, offset) = PhotoZoomMath.computePinchAndPan(
            currentScale = 2.2f,
            currentOffset = Offset(120f, -80f),
            zoomChange = 1.15f,
            panChange = Offset(10f, -5f),
            centroid = Offset.Unspecified,
            containerWidth = 1080f,
            containerHeight = 2400f,
            fittedWidth = 1080f,
            fittedHeight = 1440f
        )

        assertTrue(scale.isFinite())
        assertTrue(offset.x.isFinite())
        assertTrue(offset.y.isFinite())
    }

    @Test
    fun clampOffsetSanitizesNanAndInfiniteInputs() {
        val sanitized = PhotoZoomMath.clampOffset(
            rawOffset = Offset(Float.NaN, Float.POSITIVE_INFINITY),
            scale = 3f,
            containerWidth = 1080f,
            containerHeight = 2400f,
            fittedWidth = 1080f,
            fittedHeight = 1440f
        )
        assertEquals(Offset.Zero, sanitized)
    }

    @Test
    fun computeFittedImageSizeMatchesContentScaleFit() {
        // 4000x3000 landscape photo inside 1080x2400 portrait viewport -> 1080x810
        val (w, h) = PhotoZoomMath.computeFittedImageSize(
            containerWidth = 1080f,
            containerHeight = 2400f,
            imageWidth = 4000f,
            imageHeight = 3000f
        )
        assertEquals(1080f, w, 0.5f)
        assertEquals(810f, h, 0.5f)
    }

    @Test
    fun panBoundsPreventVerticalVoidDriftOnLandscapePhotoAtModerateZoom() {
        // Landscape photo fitted to 1080x810 in a 1080x2400 screen at 2x zoom -> height is 1620 < 2400 -> maxOffsetY = 0
        val (maxX, maxY) = PhotoZoomMath.computePanBounds(
            scale = 2f,
            containerWidth = 1080f,
            containerHeight = 2400f,
            fittedWidth = 1080f,
            fittedHeight = 810f
        )
        assertEquals(540f, maxX, 0.5f)
        assertEquals(0f, maxY, 0.01f)
    }

    @Test
    fun focalPointPinchKeepsCentroidAnchored() {
        val containerW = 1000f
        val containerH = 2000f
        val center = Offset(500f, 1000f)
        val centroid = Offset(700f, 1200f)
        val initialScale = 2f
        val initialOffset = Offset(100f, -50f)

        // Point in image space under `centroid` before zoom:
        val imagePointBefore = (centroid - center - initialOffset) / initialScale

        val (nextScale, nextOffset) = PhotoZoomMath.computePinchAndPan(
            currentScale = initialScale,
            currentOffset = initialOffset,
            zoomChange = 1.5f,
            panChange = Offset.Zero,
            centroid = centroid,
            containerWidth = containerW,
            containerHeight = containerH,
            fittedWidth = containerW,
            fittedHeight = containerH
        )

        // Same image point should map back to `centroid` after zoom:
        val screenPointAfter = center + nextOffset + imagePointBefore * nextScale
        assertEquals(centroid.x, screenPointAfter.x, 1f)
        assertEquals(centroid.y, screenPointAfter.y, 1f)
    }

    @Test
    fun doubleTapZoomsInFrom1xAndResetsTo1xWhenZoomed() {
        val (zoomInScale, zoomInOffset) = PhotoZoomMath.computeDoubleTapTarget(
            currentScale = 1f,
            tapOffset = Offset(800f, 1200f),
            containerWidth = 1000f,
            containerHeight = 2000f,
            fittedWidth = 1000f,
            fittedHeight = 2000f
        )
        assertEquals(PhotoZoomMath.DOUBLE_TAP_SCALE, zoomInScale, 0.01f)
        assertTrue(zoomInOffset.x < 0f)
        assertTrue(zoomInOffset.y < 0f)

        val (zoomOutScale, zoomOutOffset) = PhotoZoomMath.computeDoubleTapTarget(
            currentScale = zoomInScale,
            tapOffset = Offset(800f, 1200f),
            containerWidth = 1000f,
            containerHeight = 2000f,
            fittedWidth = 1000f,
            fittedHeight = 2000f
        )
        assertEquals(1f, zoomOutScale, 0.001f)
        assertEquals(Offset.Zero, zoomOutOffset)
    }
}
