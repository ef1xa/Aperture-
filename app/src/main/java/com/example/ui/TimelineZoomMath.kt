package com.example.ui

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Pure-Kotlin timeline zoom geometry, logarithmic optical dual-layer cross-zoom math,
 * and staggered per-tile disappearing dissolve transforms for extra-smooth
 * 1 Day <-> Day <-> Month <-> 1 Year pinch transitions.
 */
data class TileDissolveTransform(
    val alpha: Float,
    val scale: Float
)

data class CrossZoomLayerBlend(
    val lowerIndex: Int,
    val upperIndex: Int,
    val fraction: Float,
    val lowerScale: Float,
    val lowerAlpha: Float,
    val upperScale: Float,
    val upperAlpha: Float
) {
    val isTransitioning: Boolean
        get() = lowerIndex != upperIndex && fraction > 0.002f && fraction < 0.998f
}

object TimelineZoomMath {

    /**
     * Canonical 5-level timeline progression spanning cleanly from
     * 1 Day -> Day -> Week -> Month -> 1 Year.
     */
    fun zoomStepsForLayout(
        isWide: Boolean,
        isExpanded: Boolean,
        photoCount: Int
    ): List<Int> {
        return when {
            isExpanded -> listOf(2, 4, 5, 7, if (photoCount >= 80) 12 else 10)
            isWide -> listOf(2, 4, 5, 7, 10)
            else -> listOf(1, 3, 4, 6, 8)
        }
    }

    /**
     * Maps active grid columns cleanly across Day -> Week -> Month -> Year when chronologically sorted.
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
                columns <= 5 -> PhotoGroupingMode.WEEK
                columns <= 7 -> PhotoGroupingMode.MONTH
                else -> PhotoGroupingMode.YEAR
            }
        } else {
            when {
                columns <= 3 -> PhotoGroupingMode.DAY
                columns <= 4 -> PhotoGroupingMode.WEEK
                columns <= 6 -> PhotoGroupingMode.MONTH
                else -> PhotoGroupingMode.YEAR
            }
        }
    }

    fun levelIndexForColumns(columns: Int, zoomSteps: List<Int>): Int {
        if (zoomSteps.isEmpty()) return 0
        var bestIdx = 0
        var bestDist = Int.MAX_VALUE
        for (i in zoomSteps.indices) {
            val d = abs(zoomSteps[i] - columns)
            if (d < bestDist) {
                bestDist = d
                bestIdx = i
            }
        }
        return bestIdx
    }

    fun targetLevelForTier(
        tier: PhotoGroupingMode,
        zoomSteps: List<Int>
    ): Int {
        if (zoomSteps.size < 5) return 0
        return when (tier) {
            PhotoGroupingMode.DAY -> 1
            PhotoGroupingMode.WEEK -> 2
            PhotoGroupingMode.MONTH -> 3
            PhotoGroupingMode.YEAR -> zoomSteps.lastIndex
            PhotoGroupingMode.ALL_PHOTOS -> zoomSteps.lastIndex
        }
    }

    fun timelineTierLabel(groupingMode: PhotoGroupingMode, columns: Int): String = when (groupingMode) {
        PhotoGroupingMode.DAY -> if (columns <= 1) "1 Day" else "Day"
        PhotoGroupingMode.WEEK -> "Week"
        PhotoGroupingMode.MONTH -> "Month"
        PhotoGroupingMode.YEAR -> if (columns >= 8) "1 Year" else "Year"
        PhotoGroupingMode.ALL_PHOTOS -> "All Photos"
    }

    fun smoothstep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    /**
     * Computes optically-matched logarithmic scales and Porter-Duff zero-bleed alphas
     * for two adjacent timeline layers scrubbed continuously by [continuousLevel].
     *
     * The lower (larger-tile) layer sits on top and fades smoothly from 1 -> 0 while shrinking
     * at the exact same logarithmic velocity as the upper (denser) layer settling beneath it.
     */
    fun computeCrossZoomBlend(
        continuousLevel: Float,
        zoomSteps: List<Int>
    ): CrossZoomLayerBlend {
        if (zoomSteps.isEmpty()) {
            return CrossZoomLayerBlend(0, 0, 0f, 1f, 1f, 1f, 0f)
        }
        val maxIdx = zoomSteps.lastIndex
        val clamped = continuousLevel.coerceIn(0f, maxIdx.toFloat())
        val lowerIdx = floor(clamped).toInt().coerceIn(0, maxIdx)
        val upperIdx = ceil(clamped).toInt().coerceIn(0, maxIdx)
        if (lowerIdx == upperIdx) {
            return CrossZoomLayerBlend(
                lowerIndex = lowerIdx,
                upperIndex = lowerIdx,
                fraction = 0f,
                lowerScale = 1f,
                lowerAlpha = 1f,
                upperScale = 1f,
                upperAlpha = 0f
            )
        }

        val fraction = (clamped - lowerIdx.toFloat()).coerceIn(0f, 1f)
        val lowerCols = zoomSteps[lowerIdx].coerceAtLeast(1)
        val upperCols = zoomSteps[upperIdx].coerceAtLeast(1)
        // Clamp visual optical magnification ratio so 1->3 transition stays razor-sharp while matching velocity
        val opticalRatio = (upperCols.toFloat() / lowerCols.toFloat()).coerceIn(1.25f, 1.85f)

        val lowerScale = opticalRatio.pow(-fraction)
        val upperScale = opticalRatio.pow(1f - fraction)

        val eased = smoothstep(fraction)
        val lowerAlpha = (1f - eased).coerceIn(0f, 1f)
        // Underlying denser layer ramps quickly to full opacity so the midpoint blend has zero background dimness
        val upperAlpha = smoothstep((fraction / 0.30f).coerceIn(0f, 1f))

        return CrossZoomLayerBlend(
            lowerIndex = lowerIdx,
            upperIndex = upperIdx,
            fraction = fraction,
            lowerScale = lowerScale,
            lowerAlpha = lowerAlpha,
            upperScale = upperScale,
            upperAlpha = upperAlpha
        )
    }

    /**
     * Computes directional snap target when the user releases a pinch gesture so
     * intentional flick-pinches finish cleanly into the next timeline level.
     */
    fun snapTargetLevel(
        continuousLevel: Float,
        lastStepDeltaSign: Float,
        maxIndex: Int
    ): Int {
        val bias = when {
            lastStepDeltaSign > 0.015f -> 0.22f
            lastStepDeltaSign < -0.015f -> -0.22f
            else -> 0f
        }
        return (continuousLevel + bias).roundToInt().coerceIn(0, maxIndex)
    }

    /**
     * Computes staggered per-tile disappearing alpha & scale on the top (larger) layer
     * as it dissolves into the denser timeline layer underneath.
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
        val distanceFactor = (distance / 10f).coerceIn(0f, 1f)
        val bucket = (photoIdHash and 0x7) / 7f

        val isRepresentative = (photoIdHash and 0x3) == 0 || distance <= 1
        val staggerDelay = if (isRepresentative) {
            0.28f + (1f - distanceFactor) * 0.20f
        } else {
            (1f - distanceFactor) * 0.16f + bucket * 0.14f
        }

        val localProgress = smoothstep(
            ((clamped - staggerDelay) / (1f - staggerDelay).coerceAtLeast(0.18f)).coerceIn(0f, 1f)
        )

        val maxFade = when {
            isRepresentative -> 0.18f
            isZoomingOut -> 0.85f
            else -> 0.65f
        }
        val alpha = (1f - localProgress * maxFade).coerceIn(0.12f, 1f)
        val scale = if (isZoomingOut) {
            (1f - localProgress * (if (isRepresentative) 0.03f else 0.16f)).coerceIn(0.80f, 1f)
        } else {
            (1f + localProgress * (if (isRepresentative) 0.03f else 0.10f)).coerceIn(1f, 1.12f)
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
