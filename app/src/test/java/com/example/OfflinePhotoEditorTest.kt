package com.example

import androidx.compose.ui.geometry.Offset
import com.example.editor.AdjustTool
import com.example.editor.CropAspectRatio
import com.example.editor.DrawStroke
import com.example.editor.NormalizedCropRect
import com.example.editor.NormalizedPoint
import com.example.editor.OfflinePhotoEditorEngine
import com.example.editor.PhotoEditRecipe
import com.example.editor.PhotoFilterPreset
import com.example.ui.PhotoZoomMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflinePhotoEditorTest {

    @Test
    fun `recipe tracks tone geometry and stroke edits accurately`() {
        val clean = PhotoEditRecipe()
        assertFalse(clean.hasEdits())
        assertFalse(clean.hasToneOrColorEdits())
        assertFalse(clean.hasGeometryEdits())

        val toned = clean.withValue(AdjustTool.EXPOSURE, 0.45f)
            .withValue(AdjustTool.VIBRANCE, 0.30f)
        assertTrue(toned.hasToneOrColorEdits())
        assertTrue(toned.hasEdits())
        assertEquals(0.45f, toned.getValue(AdjustTool.EXPOSURE), 0.001f)

        val cropped = clean.copy(cropRect = NormalizedCropRect(0.1f, 0.2f, 0.8f, 0.9f))
        assertTrue(cropped.hasGeometryEdits())
        assertTrue(cropped.hasEdits())

        val drawn = clean.copy(
            strokes = listOf(
                DrawStroke(
                    points = listOf(NormalizedPoint(0.2f, 0.2f), NormalizedPoint(0.6f, 0.6f)),
                    colorArgb = 0xFFFF0000.toInt(),
                    widthFraction = 0.02f
                )
            )
        )
        assertTrue(drawn.hasEdits())
    }

    @Test
    fun `crop rect normalization clamps bounds and aspect presets compute expected ratios`() {
        val clamped = NormalizedCropRect(-0.2f, -0.1f, 0.01f, 0.02f).normalized()
        assertTrue(clamped.left >= 0f)
        assertTrue(clamped.top >= 0f)
        assertTrue(clamped.width >= NormalizedCropRect.MIN_EXTENT - 0.001f)
        assertTrue(clamped.height >= NormalizedCropRect.MIN_EXTENT - 0.001f)

        assertNull(CropAspectRatio.FREE.targetRatio(1.5f))
        assertEquals(1f, CropAspectRatio.SQUARE_1_1.targetRatio(1.5f)!!, 0.001f)
        assertEquals(16f / 9f, CropAspectRatio.RATIO_16_9.targetRatio(1.5f)!!, 0.001f)
        assertEquals(10, PhotoFilterPreset.entries.size)
    }

    @Test
    fun `auto enhance produces noticeable balanced adjustments and preserves geometry`() {
        val base = PhotoEditRecipe(
            rotationQuarterTurns = 1,
            cropRect = NormalizedCropRect(0.1f, 0.1f, 0.9f, 0.9f)
        )
        // Normal photo similar to user's log
        val normalEnhanced = OfflinePhotoEditorEngine.computeAutoEnhanceFromStats(
            p2 = 12,
            p98 = 230,
            meanLum = 0.45,
            meanSat = 0.22,
            rbDiff = 0.02,
            currentRecipe = base
        )
        assertTrue(normalEnhanced.contrast >= 0.12f)
        assertTrue(normalEnhanced.vibrance >= 0.14f)
        assertTrue(normalEnhanced.sharpen >= 0.15f)
        assertEquals(1, normalEnhanced.rotationQuarterTurns)
        assertEquals(base.cropRect, normalEnhanced.cropRect)

        // Dark, low-contrast photo gets stronger exposure, shadow lift, and contrast boost
        val darkEnhanced = OfflinePhotoEditorEngine.computeAutoEnhanceFromStats(
            p2 = 10,
            p98 = 120,
            meanLum = 0.22,
            meanSat = 0.15,
            rbDiff = 0.0,
            currentRecipe = PhotoEditRecipe()
        )
        assertTrue(darkEnhanced.exposure > 0.15f)
        assertTrue(darkEnhanced.shadows >= 0.20f)
        assertTrue(darkEnhanced.contrast >= 0.25f)

        // Bright overexposed highlights get highlight recovery
        val brightEnhanced = OfflinePhotoEditorEngine.computeAutoEnhanceFromStats(
            p2 = 40,
            p98 = 250,
            meanLum = 0.78,
            meanSat = 0.35,
            rbDiff = 0.0,
            currentRecipe = PhotoEditRecipe()
        )
        assertTrue(brightEnhanced.exposure < -0.10f)
        assertTrue(brightEnhanced.highlights <= -0.08f)
    }

    @Test
    fun `editor screenPointToNormalizedImagePoint maps accurately at 1x and zoomed panned states`() {
        // Container 1000x1000 with fitted 800x600 image centered inside (imgLeft=100, imgTop=200)
        val centerAt1x = PhotoZoomMath.screenPointToNormalizedImagePoint(
            screenPoint = Offset(500f, 500f),
            scale = 1f,
            offset = Offset.Zero,
            containerWidth = 1000f,
            containerHeight = 1000f,
            fittedWidth = 800f,
            fittedHeight = 600f
        )
        assertNotNull(centerAt1x)
        assertEquals(0.5f, centerAt1x!!.first, 0.001f)
        assertEquals(0.5f, centerAt1x.second, 0.001f)

        // Top-left of fitted image at 1x -> (100, 200) maps to (0f, 0f)
        val topLeftAt1x = PhotoZoomMath.screenPointToNormalizedImagePoint(
            screenPoint = Offset(100f, 200f),
            scale = 1f,
            offset = Offset.Zero,
            containerWidth = 1000f,
            containerHeight = 1000f,
            fittedWidth = 800f,
            fittedHeight = 600f
        )
        assertNotNull(topLeftAt1x)
        assertEquals(0f, topLeftAt1x!!.first, 0.001f)
        assertEquals(0f, topLeftAt1x.second, 0.001f)

        // At 2x zoom with translation offset (100, -50):
        // Unzoomed point (300, 350) -> norm (200/800=0.25, 150/600=0.25)
        // Forward graphicsLayer maps (300, 350) around center (500, 500) to:
        // screenX = 500 + (300 - 500)*2 + 100 = 200
        // screenY = 500 + (350 - 500)*2 - 50 = 150
        val mappedZoomed = PhotoZoomMath.screenPointToNormalizedImagePoint(
            screenPoint = Offset(200f, 150f),
            scale = 2f,
            offset = Offset(100f, -50f),
            containerWidth = 1000f,
            containerHeight = 1000f,
            fittedWidth = 800f,
            fittedHeight = 600f
        )
        assertNotNull(mappedZoomed)
        assertEquals(0.25f, mappedZoomed!!.first, 0.001f)
        assertEquals(0.25f, mappedZoomed.second, 0.001f)

        // NaN touch returns null safely without crashing
        val nanMapped = PhotoZoomMath.screenPointToNormalizedImagePoint(
            screenPoint = Offset(Float.NaN, 100f),
            scale = 2f,
            offset = Offset.Zero,
            containerWidth = 1000f,
            containerHeight = 1000f,
            fittedWidth = 800f,
            fittedHeight = 600f
        )
        assertNull(nanMapped)
    }
}
