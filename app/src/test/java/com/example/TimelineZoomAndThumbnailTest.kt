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
    fun zoomSteps_spanFromDayThroughWeekToYearSmoothly() {
        val phoneSteps = TimelineZoomMath.zoomStepsForLayout(
            isWide = false,
            isExpanded = false,
            photoCount = 500
        )
        assertEquals(listOf(1, 3, 4, 6, 8), phoneSteps)

        // Chronological grouping spans cleanly across 1 Day -> Day -> Week -> Month -> 1 Year
        assertEquals(PhotoGroupingMode.DAY, TimelineZoomMath.groupingModeForColumns(1, isWide = false, isDateSorted = true))
        assertEquals(PhotoGroupingMode.DAY, TimelineZoomMath.groupingModeForColumns(3, isWide = false, isDateSorted = true))
        assertEquals(PhotoGroupingMode.WEEK, TimelineZoomMath.groupingModeForColumns(4, isWide = false, isDateSorted = true))
        assertEquals(PhotoGroupingMode.MONTH, TimelineZoomMath.groupingModeForColumns(6, isWide = false, isDateSorted = true))
        assertEquals(PhotoGroupingMode.YEAR, TimelineZoomMath.groupingModeForColumns(8, isWide = false, isDateSorted = true))

        assertEquals("1 Day", TimelineZoomMath.timelineTierLabel(PhotoGroupingMode.DAY, 1))
        assertEquals("Day", TimelineZoomMath.timelineTierLabel(PhotoGroupingMode.DAY, 3))
        assertEquals("Week", TimelineZoomMath.timelineTierLabel(PhotoGroupingMode.WEEK, 4))
        assertEquals("Month", TimelineZoomMath.timelineTierLabel(PhotoGroupingMode.MONTH, 6))
        assertEquals("1 Year", TimelineZoomMath.timelineTierLabel(PhotoGroupingMode.YEAR, 8))

        assertEquals(2, TimelineZoomMath.targetLevelForTier(PhotoGroupingMode.WEEK, phoneSteps))
        assertEquals(3, TimelineZoomMath.targetLevelForTier(PhotoGroupingMode.MONTH, phoneSteps))
        assertEquals(4, TimelineZoomMath.targetLevelForTier(PhotoGroupingMode.YEAR, phoneSteps))
    }

    @Test
    fun crossZoomBlend_maintainsConstantOpticalVelocityAndZeroBackgroundBleed() {
        val steps = listOf(1, 3, 4, 6, 8)
        val atRest = TimelineZoomMath.computeCrossZoomBlend(2f, steps)
        assertEquals(2, atRest.lowerIndex)
        assertEquals(2, atRest.upperIndex)
        assertEquals(1f, atRest.lowerAlpha, 0.001f)
        assertEquals(0f, atRest.upperAlpha, 0.001f)
        assertTrue(!atRest.isTransitioning)

        val midBlend = TimelineZoomMath.computeCrossZoomBlend(2.5f, steps)
        assertEquals(2, midBlend.lowerIndex)
        assertEquals(3, midBlend.upperIndex)
        assertTrue(midBlend.isTransitioning)
        // Upper layer beneath is already fully opaque at midpoint so background never dims through
        assertEquals(1f, midBlend.upperAlpha, 0.001f)
        assertEquals(0.5f, midBlend.lowerAlpha, 0.001f)
        // Optical scale ratio between upper and lower layers stays constant across any fraction
        val earlyBlend = TimelineZoomMath.computeCrossZoomBlend(2.2f, steps)
        val lateBlend = TimelineZoomMath.computeCrossZoomBlend(2.8f, steps)
        val earlyRatio = earlyBlend.upperScale / earlyBlend.lowerScale
        val lateRatio = lateBlend.upperScale / lateBlend.lowerScale
        assertEquals(earlyRatio, lateRatio, 0.001f)
    }

    @Test
    fun snapTargetLevel_appliesDirectionalBiasOnPinchRelease() {
        assertEquals(2, TimelineZoomMath.snapTargetLevel(1.35f, lastStepDeltaSign = 0.05f, maxIndex = 4))
        assertEquals(1, TimelineZoomMath.snapTargetLevel(1.65f, lastStepDeltaSign = -0.05f, maxIndex = 4))
        assertEquals(1, TimelineZoomMath.snapTargetLevel(1.35f, lastStepDeltaSign = 0f, maxIndex = 4))
        assertEquals(4, TimelineZoomMath.snapTargetLevel(4.4f, lastStepDeltaSign = 0.1f, maxIndex = 4))
        assertEquals(0, TimelineZoomMath.snapTargetLevel(-0.4f, lastStepDeltaSign = -0.1f, maxIndex = 4))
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
