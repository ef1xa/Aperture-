package com.example.ui

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure-Kotlin timeline zoom geometry and per-tile dissolve math for smooth
 * 1-Day <-> Month <-> 1-Year pinch transitions.
 */
data class TileDissolveTransform(
    val alpha: Float,
    val scale: Float
)

object TimelineZoomMath {

    /**
     * Clean column steps spanning from 1-Day showcase up to full 1-Year overview.
     */
    fun zoomStepsForLayout(
        isWide: Boolean,
        isExpanded: Boolean,
        photoCount: Int
    ): List<Int> {
        val baseSteps = when {
            isExpanded -> listOf(2, 4, 6, 8, 10, 12)
            isWide -> listOf(2, 3, 4, 6, 8, 10)
            else -> listOf(1, 2, 3, 4, 6, 8, 10)
        }
        val maxStep = baseSteps.last()
        val desiredMax = photoCount.coerceIn(6, maxStep)
        val filtered = baseSteps.filter { it <= desiredMax }
        return if (filtered.isEmpty()) listOf(baseSteps.first()) else filtered
    }

    /**
     * Maps active grid columns smoothly across Day -> Month -> Year when chronologically sorted.
     * Keeps YEAR grouping at the highest densities so zooming spans 1 Day to 1 Year cleanly.
     */
    fun groupingModeForColumns(
        columns: Int,
        isWide: Boolean,
        isDateSorted: Boolean
    ): PhotoGroupingMode {
        if (!isDateSorted) return PhotoGroupingMode.ALL_PHOTOS
        return if (isWide) {
            when {
                columns <= 4 -> PhotoGroupingMode.DAY
                columns <= 6 -> PhotoGroupingMode.MONTH
                else -> PhotoGroupingMode.YEAR
            }
        } else {
            when {
                columns <= 3 -> PhotoGroupingMode.DAY
                columns <= 5 -> PhotoGroupingMode.MONTH
                else -> PhotoGroupingMode.YEAR
            }
        }
    }

    fun targetColumnsForTier(
        tier: PhotoGroupingMode,
        isWide: Boolean,
        isExpanded: Boolean,
        zoomSteps: List<Int>
    ): Int {
        val desired = when (tier) {
            PhotoGroupingMode.DAY -> if (isWide) 3 else 1
            PhotoGroupingMode.MONTH -> if (isWide) 6 else 4
            PhotoGroupingMode.YEAR -> when {
                isExpanded -> 10
                isWide -> 8
                else -> 8
            }
            PhotoGroupingMode.ALL_PHOTOS -> zoomSteps.lastOrNull() ?: 8
        }
        return zoomSteps.minByOrNull { abs(it - desired) } ?: desired
    }

    fun timelineTierLabel(groupingMode: PhotoGroupingMode, columns: Int): String = when (groupingMode) {
        PhotoGroupingMode.DAY -> if (columns <= 1) "1 Day" else "Day"
        PhotoGroupingMode.MONTH -> "Month"
        PhotoGroupingMode.YEAR -> if (columns >= 8) "1 Year" else "Year"
        PhotoGroupingMode.ALL_PHOTOS -> "All Photos"
    }

    /**
     * Computes staggered per-tile disappearing alpha & scale during pinch zoom.
     * Anchor/focal tiles remain prominent while surrounding photos smoothly shrink and
     * dissolve out as the user crosses between Day, Month, and Year levels.
     */
    fun computeTileDissolveEffect(
        photoIdHash: Int,
        tileIndex: Int,
        focalItemIndex: Int,
        dissolveProgress: Float,
        isZoomingOut: Boolean
    ): TileDissolveTransform {
        val clamped = dissolveProgress.coerceIn(0f, 1f)
        if (clamped <= 0.005f) return TileDissolveTransform(alpha = 1f, scale = 1f)

        val distance = abs(tileIndex - focalItemIndex).coerceAtMost(24)
        // Focal tile stays clearest; outer tiles dissolve progressively earlier
        val distanceFactor = (distance / 10f).coerceIn(0f, 1f)
        val bucket = (photoIdHash and 0x7) / 7f // 0.0..1.0 deterministic per-photo stagger

        // Secondary tiles fade more strongly when zooming out (disappearing into the Year grid)
        val isRepresentative = (photoIdHash and 0x3) == 0 || distance <= 1
        val staggerDelay = if (isRepresentative) {
            0.35f + (1f - distanceFactor) * 0.25f
        } else {
            (1f - distanceFactor) * 0.22f + bucket * 0.16f
        }

        val localProgress = ((clamped - staggerDelay) / (1f - staggerDelay).coerceAtLeast(0.15f))
            .coerceIn(0f, 1f)

        val maxFade = when {
            isRepresentative -> 0.22f
            isZoomingOut -> 0.88f
            else -> 0.72f
        }
        val alpha = (1f - localProgress * maxFade).coerceIn(0.10f, 1f)
        val scale = if (isZoomingOut) {
            (1f - localProgress * (if (isRepresentative) 0.05f else 0.22f)).coerceIn(0.74f, 1f)
        } else {
            (1f + localProgress * (if (isRepresentative) 0.04f else 0.14f)).coerceIn(1f, 1.18f)
        }
        return TileDissolveTransform(alpha = alpha, scale = scale)
    }

    /**
     * Computes the exact initial firstVisibleItemIndex for a target grid column count
     * so the focal photo stays anchored under the user's pinch centroid with zero scroll jump.
     */
    fun computeAnchoredFirstVisibleIndex(
        anchorPhotoIndex: Int,
        anchorViewportOffsetY: Float,
        topPaddingPx: Float,
        gridWidthPx: Int,
        targetColumns: Int
    ): Int {
        val safeCols = targetColumns.coerceAtLeast(1)
        val estTileSizePx = (gridWidthPx.toFloat() / safeCols).coerceAtLeast(48f)
        val rowsAboveAnchor = ((anchorViewportOffsetY - topPaddingPx) / estTileSizePx)
            .roundToInt()
            .coerceAtLeast(0)
        return (anchorPhotoIndex - rowsAboveAnchor * safeCols).coerceAtLeast(0)
    }
}
