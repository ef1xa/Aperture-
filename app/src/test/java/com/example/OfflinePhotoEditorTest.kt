package com.example

import com.example.editor.AdjustTool
import com.example.editor.CropAspectRatio
import com.example.editor.DrawStroke
import com.example.editor.NormalizedCropRect
import com.example.editor.NormalizedPoint
import com.example.editor.PhotoEditRecipe
import com.example.editor.PhotoFilterPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
