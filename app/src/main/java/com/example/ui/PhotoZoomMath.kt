package com.example.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import kotlin.math.min

/**
 * Pure, NaN-safe math utilities for focal-point pinch zooming, aspect-aware panning bounds,
 * and double-tap zoom transitions in the fullscreen photo viewer.
 */
object PhotoZoomMath {

    const val MIN_SETTLED_SCALE = 1f
    const val MAX_SETTLED_SCALE = 5f
    const val MIN_ELASTIC_SCALE = 0.85f
    const val MAX_ELASTIC_SCALE = 5.8f
    const val DOUBLE_TAP_SCALE = 2.6f

    /**
     * Computes the actual rendered width and height of an image placed inside
     * [containerWidth] x [containerHeight] using [androidx.compose.ui.layout.ContentScale.Fit].
     */
    fun computeFittedImageSize(
        containerWidth: Float,
        containerHeight: Float,
        imageWidth: Float,
        imageHeight: Float
    ): Pair<Float, Float> {
        val safeW = containerWidth.takeIf { it.isFinite() && it > 0f } ?: 1f
        val safeH = containerHeight.takeIf { it.isFinite() && it > 0f } ?: 1f
        if (!imageWidth.isFinite() || !imageHeight.isFinite() || imageWidth <= 0f || imageHeight <= 0f) {
            return safeW to safeH
        }
        val fitScale = min(safeW / imageWidth, safeH / imageHeight)
        return (imageWidth * fitScale).coerceAtLeast(1f) to (imageHeight * fitScale).coerceAtLeast(1f)
    }

    /**
     * Computes half-range pan bounds (maxOffsetX, maxOffsetY) for the zoomed image so
     * users never pan into empty black voids beyond the fitted image edges.
     */
    fun computePanBounds(
        scale: Float,
        containerWidth: Float,
        containerHeight: Float,
        fittedWidth: Float,
        fittedHeight: Float
    ): Pair<Float, Float> {
        if (!scale.isFinite() || scale <= 1.001f) return 0f to 0f
        val safeContainerW = containerWidth.takeIf { it.isFinite() && it > 0f } ?: 1f
        val safeContainerH = containerHeight.takeIf { it.isFinite() && it > 0f } ?: 1f
        val safeFittedW = fittedWidth.takeIf { it.isFinite() && it > 0f } ?: safeContainerW
        val safeFittedH = fittedHeight.takeIf { it.isFinite() && it > 0f } ?: safeContainerH

        val maxOffsetX = ((safeFittedW * scale - safeContainerW) * 0.5f).coerceAtLeast(0f)
        val maxOffsetY = ((safeFittedH * scale - safeContainerH) * 0.5f).coerceAtLeast(0f)
        return maxOffsetX to maxOffsetY
    }

    /**
     * Clamps [rawOffset] safely into valid finite pan bounds, sanitizing any NaN/Infinite inputs.
     */
    fun clampOffset(
        rawOffset: Offset,
        scale: Float,
        containerWidth: Float,
        containerHeight: Float,
        fittedWidth: Float,
        fittedHeight: Float
    ): Offset {
        if (!rawOffset.isSpecified || !rawOffset.x.isFinite() || !rawOffset.y.isFinite()) {
            return Offset.Zero
        }
        if (!scale.isFinite() || scale <= 1.001f) {
            return Offset.Zero
        }
        val (maxOffsetX, maxOffsetY) = computePanBounds(
            scale = scale,
            containerWidth = containerWidth,
            containerHeight = containerHeight,
            fittedWidth = fittedWidth,
            fittedHeight = fittedHeight
        )
        return Offset(
            x = rawOffset.x.coerceIn(-maxOffsetX, maxOffsetX),
            y = rawOffset.y.coerceIn(-maxOffsetY, maxOffsetY)
        )
    }

    /**
     * Computes the next (scale, offset) during a pinch/pan gesture using true focal-point
     * math so the pixel beneath the user's fingers stays anchored without drift or NaN blackouts.
     */
    fun computePinchAndPan(
        currentScale: Float,
        currentOffset: Offset,
        zoomChange: Float,
        panChange: Offset,
        centroid: Offset,
        containerWidth: Float,
        containerHeight: Float,
        fittedWidth: Float,
        fittedHeight: Float,
        minScale: Float = MIN_ELASTIC_SCALE,
        maxScale: Float = MAX_ELASTIC_SCALE
    ): Pair<Float, Offset> {
        val safeCurrentScale = currentScale.takeIf { it.isFinite() && it > 0f } ?: MIN_SETTLED_SCALE
        val safeCurrentOffset = if (currentOffset.isSpecified && currentOffset.x.isFinite() && currentOffset.y.isFinite()) {
            currentOffset
        } else {
            Offset.Zero
        }
        val safeZoom = zoomChange.takeIf { it.isFinite() && it > 0.01f } ?: 1f
        val safePan = if (panChange.isSpecified && panChange.x.isFinite() && panChange.y.isFinite()) {
            panChange
        } else {
            Offset.Zero
        }
        val center = Offset(
            x = (containerWidth.takeIf { it.isFinite() && it > 0f } ?: 1f) * 0.5f,
            y = (containerHeight.takeIf { it.isFinite() && it > 0f } ?: 1f) * 0.5f
        )
        val safeCentroid = if (centroid.isSpecified && centroid.x.isFinite() && centroid.y.isFinite()) {
            centroid
        } else {
            center
        }

        val nextScale = (safeCurrentScale * safeZoom).coerceIn(minScale, maxScale)
        val zoomDelta = nextScale / safeCurrentScale

        // True focal-point transform: keeps the image point at `safeCentroid` pinned under the fingers.
        val focalOffset = Offset(
            x = safeCurrentOffset.x * zoomDelta + (safeCentroid.x - center.x) * (1f - zoomDelta) + safePan.x,
            y = safeCurrentOffset.y * zoomDelta + (safeCentroid.y - center.y) * (1f - zoomDelta) + safePan.y
        )

        val nextOffset = if (nextScale <= MIN_SETTLED_SCALE) {
            // Soft elastic damping while pinching below 1x; springs cleanly back to Offset.Zero on release.
            Offset(focalOffset.x * 0.25f, focalOffset.y * 0.25f)
        } else {
            clampOffset(
                rawOffset = focalOffset,
                scale = nextScale,
                containerWidth = containerWidth,
                containerHeight = containerHeight,
                fittedWidth = fittedWidth,
                fittedHeight = fittedHeight
            )
        }

        val sanitizedOffset = if (nextOffset.isSpecified && nextOffset.x.isFinite() && nextOffset.y.isFinite()) {
            nextOffset
        } else {
            Offset.Zero
        }
        return nextScale to sanitizedOffset
    }

    /**
     * Computes target (scale, offset) for double-tap zooming centered around [tapOffset].
     */
    fun computeDoubleTapTarget(
        currentScale: Float,
        tapOffset: Offset,
        containerWidth: Float,
        containerHeight: Float,
        fittedWidth: Float,
        fittedHeight: Float,
        targetZoomScale: Float = DOUBLE_TAP_SCALE
    ): Pair<Float, Offset> {
        val safeScale = currentScale.takeIf { it.isFinite() } ?: MIN_SETTLED_SCALE
        if (safeScale > 1.25f) {
            return MIN_SETTLED_SCALE to Offset.Zero
        }
        val center = Offset(
            x = (containerWidth.takeIf { it.isFinite() && it > 0f } ?: 1f) * 0.5f,
            y = (containerHeight.takeIf { it.isFinite() && it > 0f } ?: 1f) * 0.5f
        )
        val safeTap = if (tapOffset.isSpecified && tapOffset.x.isFinite() && tapOffset.y.isFinite()) {
            tapOffset
        } else {
            center
        }
        val rawTargetOffset = (center - safeTap) * (targetZoomScale - 1f)
        val clamped = clampOffset(
            rawOffset = rawTargetOffset,
            scale = targetZoomScale,
            containerWidth = containerWidth,
            containerHeight = containerHeight,
            fittedWidth = fittedWidth,
            fittedHeight = fittedHeight
        )
        return targetZoomScale to clamped
    }

    /**
     * Maps a touch position in the zoomable container ([screenPoint]) back into normalized
     * image coordinates `[0f..1f]` on the centered fitted image box (`fittedWidth` x `fittedHeight`),
     * accounting for active GPU `graphicsLayer` [scale] and [offset] (TransformOrigin.Center).
     * Returns `null` if the touch falls outside the image bounds (when [clampToImage] is false).
     */
    fun screenPointToNormalizedImagePoint(
        screenPoint: Offset,
        scale: Float,
        offset: Offset,
        containerWidth: Float,
        containerHeight: Float,
        fittedWidth: Float,
        fittedHeight: Float,
        clampToImage: Boolean = true
    ): Pair<Float, Float>? {
        if (!screenPoint.isSpecified || !screenPoint.x.isFinite() || !screenPoint.y.isFinite()) {
            return null
        }
        val safeScale = scale.takeIf { it.isFinite() && it > 0.05f } ?: MIN_SETTLED_SCALE
        val safeOffset = if (offset.isSpecified && offset.x.isFinite() && offset.y.isFinite()) {
            offset
        } else {
            Offset.Zero
        }
        val safeContainerW = containerWidth.takeIf { it.isFinite() && it > 0f } ?: 1f
        val safeContainerH = containerHeight.takeIf { it.isFinite() && it > 0f } ?: 1f
        val safeFittedW = fittedWidth.takeIf { it.isFinite() && it > 0f } ?: safeContainerW
        val safeFittedH = fittedHeight.takeIf { it.isFinite() && it > 0f } ?: safeContainerH

        val cx = safeContainerW * 0.5f
        val cy = safeContainerH * 0.5f

        val unzoomedX = cx + (screenPoint.x - cx - safeOffset.x) / safeScale
        val unzoomedY = cy + (screenPoint.y - cy - safeOffset.y) / safeScale

        val imgLeft = (safeContainerW - safeFittedW) * 0.5f
        val imgTop = (safeContainerH - safeFittedH) * 0.5f

        val rawNormX = (unzoomedX - imgLeft) / safeFittedW
        val rawNormY = (unzoomedY - imgTop) / safeFittedH

        if (!clampToImage && (rawNormX < 0f || rawNormX > 1f || rawNormY < 0f || rawNormY > 1f)) {
            return null
        }
        return rawNormX.coerceIn(0f, 1f) to rawNormY.coerceIn(0f, 1f)
    }
}
