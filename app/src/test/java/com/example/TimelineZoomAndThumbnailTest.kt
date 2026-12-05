package com.example

import com.example.data.GridThumbnailRequests
import com.example.data.ThumbnailTier
import com.example.ui.PhotoGroupingMode
import com.example.ui.TimelineZoomMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineZoomAndThumbnailTest {

    @Test
    fun zoomSteps_spanFromDayToYearSmoothly() {
        val phoneSteps = TimelineZoomMath.zoomStepsForLayout(
            isWide = false,
            isExpanded = false,
            photoCount = 500
        )
        assertEquals(listOf(1, 2, 3, 4, 6, 8, 10), phoneSteps)

        // Chronological grouping spans smoothly from Day -> Month -> Year without dropping Year headers
        assertEquals(PhotoGroupingMode.DAY, TimelineZoomMath.groupingModeForColumns(1, isWide = false, isDateSorted = true))
        assertEquals(PhotoGroupingMode.DAY, TimelineZoomMath.groupingModeForColumns(3, isWide = false, isDateSorted = true))
        assertEquals(PhotoGroupingMode.MONTH, TimelineZoomMath.groupingModeForColumns(4, isWide = false, isDateSorted = true))
        assertEquals(PhotoGroupingMode.YEAR, TimelineZoomMath.groupingModeForColumns(6, isWide = false, isDateSorted = true))
        assertEquals(PhotoGroupingMode.YEAR, TimelineZoomMath.groupingModeForColumns(8, isWide = false, isDateSorted = true))
        assertEquals(PhotoGroupingMode.YEAR, TimelineZoomMath.groupingModeForColumns(10, isWide = false, isDateSorted = true))

        assertEquals("1 Day", TimelineZoomMath.timelineTierLabel(PhotoGroupingMode.DAY, 1))
        assertEquals("1 Year", TimelineZoomMath.timelineTierLabel(PhotoGroupingMode.YEAR, 8))
    }

    @Test
    fun tileDissolveEffect_fadesOuterSecondaryPhotosMoreThanFocalTile() {
        val atRest = TimelineZoomMath.computeTileDissolveEffect(
            photoIdHash = 5,
            tileIndex = 12,
            focalItemIndex = 4,
            dissolveProgress = 0f,
            isZoomingOut = true
        )
        assertEquals(1f, atRest.alpha, 0.001f)
        assertEquals(1f, atRest.scale, 0.001f)

        val focalTile = TimelineZoomMath.computeTileDissolveEffect(
            photoIdHash = 4, // representative
            tileIndex = 4,
            focalItemIndex = 4,
            dissolveProgress = 0.9f,
            isZoomingOut = true
        )
        val outerSecondaryTile = TimelineZoomMath.computeTileDissolveEffect(
            photoIdHash = 5, // non-representative
            tileIndex = 18,
            focalItemIndex = 4,
            dissolveProgress = 0.9f,
            isZoomingOut = true
        )

        // Outer secondary photos fade & shrink significantly more (disappearing effect) than focal tile
        assertTrue(outerSecondaryTile.alpha < focalTile.alpha - 0.35f)
        assertTrue(outerSecondaryTile.scale < focalTile.scale - 0.08f)
        assertTrue(outerSecondaryTile.alpha in 0.10f..0.45f)
    }

    @Test
    fun anchoredFirstVisibleIndex_keepsFocalPhotoAlignedAcrossColumnChanges() {
        val idx = TimelineZoomMath.computeAnchoredFirstVisibleIndex(
            anchorPhotoIndex = 42,
            anchorViewportOffsetY = 500f,
            topPaddingPx = 100f,
            gridWidthPx = 1080,
            targetColumns = 6 // 180px tile -> ~2 rows above anchor -> 12 items above
        )
        assertEquals(30, idx)
    }

    @Test
    fun thumbnailTiers_provideBidirectionalZeroFlashPlaceholders() {
        assertEquals(ThumbnailTier.LARGE, ThumbnailTier.forColumns(1))
        assertEquals(ThumbnailTier.GRID, ThumbnailTier.forColumns(3))
        assertEquals(ThumbnailTier.MICRO, ThumbnailTier.forColumns(6))
        assertEquals(ThumbnailTier.MICRO, ThumbnailTier.forColumns(8))

        // Zooming out to Year (MICRO) reuses cached GRID bitmap immediately
        assertEquals("p1_grid", GridThumbnailRequests.placeholderCacheKey("p1", ThumbnailTier.MICRO))
        // Zooming in to Day/Month (GRID) reuses cached MICRO bitmap immediately
        assertEquals("p1_micro", GridThumbnailRequests.placeholderCacheKey("p1", ThumbnailTier.GRID))
        // Zooming in to 1-Day hero (LARGE) reuses cached GRID bitmap immediately
        assertEquals("p1_grid", GridThumbnailRequests.placeholderCacheKey("p1", ThumbnailTier.LARGE))
    }
}
