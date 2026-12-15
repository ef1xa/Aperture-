package com.example.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.media.ExifInterface
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class PhotoFilterPreset(
    val label: String,
    val previewColorHex: Long
) {
    NONE("Original", 0xFF64748B),
    VIVID("Vivid", 0xFF2563EB),
    WARM("Golden", 0xFFF59E0B),
    COOL("Nordic", 0xFF06B6D4),
    CINEMA("Cinema", 0xFF0D9488),
    MATTE("Matte", 0xFF8B5CF6),
    BW("Mono", 0xFF52525B),
    NOIR("Noir", 0xFF18181B),
    SEPIA("Sepia", 0xFF92400E),
    VINTAGE("Fade", 0xFFD97706)
}

enum class CropAspectRatio(val label: String) {
    FREE("Free"),
    ORIGINAL("Original"),
    SQUARE_1_1("1:1"),
    RATIO_4_3("4:3"),
    RATIO_3_2("3:2"),
    RATIO_16_9("16:9"),
    RATIO_9_16("9:16");

    fun targetRatio(originalAspect: Float): Float? = when (this) {
        FREE -> null
        ORIGINAL -> originalAspect.coerceIn(0.2f, 5f)
        SQUARE_1_1 -> 1f
        RATIO_4_3 -> 4f / 3f
        RATIO_3_2 -> 3f / 2f
        RATIO_16_9 -> 16f / 9f
        RATIO_9_16 -> 9f / 16f
    }
}

enum class AdjustTool(
    val label: String,
    val minValue: Float,
    val maxValue: Float,
    val defaultValue: Float = 0f,
    val isBipolar: Boolean = true
) {
    EXPOSURE("Exposure", -1f, 1f, 0f, true),
    CONTRAST("Contrast", -1f, 1f, 0f, true),
    HIGHLIGHTS("Highlights", -1f, 1f, 0f, true),
    SHADOWS("Shadows", -1f, 1f, 0f, true),
    BRIGHTNESS("Brightness", -1f, 1f, 0f, true),
    BLACK_POINT("Blacks", 0f, 1f, 0f, false),
    SATURATION("Saturation", -1f, 1f, 0f, true),
    VIBRANCE("Vibrance", -1f, 1f, 0f, true),
    WARMTH("Warmth", -1f, 1f, 0f, true),
    TINT("Tint", -1f, 1f, 0f, true),
    SHARPEN("Sharpen", 0f, 1f, 0f, false),
    VIGNETTE("Vignette", 0f, 1f, 0f, false)
}

data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val width: Float get() = (right - left).coerceAtLeast(MIN_EXTENT)
    val height: Float get() = (bottom - top).coerceAtLeast(MIN_EXTENT)

    val isFull: Boolean
        get() = left <= 0.002f && top <= 0.002f && right >= 0.998f && bottom >= 0.998f

    fun normalized(): NormalizedCropRect {
        val l = left.coerceIn(0f, 1f - MIN_EXTENT)
        val t = top.coerceIn(0f, 1f - MIN_EXTENT)
        val r = right.coerceIn(l + MIN_EXTENT, 1f)
        val b = bottom.coerceIn(t + MIN_EXTENT, 1f)
        return NormalizedCropRect(l, t, r, b)
    }

    companion object {
        const val MIN_EXTENT = 0.12f
        val FULL = NormalizedCropRect(0f, 0f, 1f, 1f)
    }
}

data class NormalizedPoint(val x: Float, val y: Float)

data class DrawStroke(
    val points: List<NormalizedPoint>,
    val colorArgb: Int,
    val widthFraction: Float,
    val isHighlighter: Boolean = false
)

data class PhotoEditRecipe(
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val brightness: Float = 0f,
    val blackPoint: Float = 0f,
    val saturation: Float = 0f,
    val vibrance: Float = 0f,
    val warmth: Float = 0f,
    val tint: Float = 0f,
    val sharpen: Float = 0f,
    val vignette: Float = 0f,
    val filter: PhotoFilterPreset = PhotoFilterPreset.NONE,
    val filterStrength: Float = 1f,
    val rotationQuarterTurns: Int = 0,
    val straightenDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val cropRect: NormalizedCropRect = NormalizedCropRect.FULL,
    val aspectRatio: CropAspectRatio = CropAspectRatio.FREE,
    val strokes: List<DrawStroke> = emptyList()
) {
    fun getValue(tool: AdjustTool): Float = when (tool) {
        AdjustTool.EXPOSURE -> exposure
        AdjustTool.CONTRAST -> contrast
        AdjustTool.HIGHLIGHTS -> highlights
        AdjustTool.SHADOWS -> shadows
        AdjustTool.BRIGHTNESS -> brightness
        AdjustTool.BLACK_POINT -> blackPoint
        AdjustTool.SATURATION -> saturation
        AdjustTool.VIBRANCE -> vibrance
        AdjustTool.WARMTH -> warmth
        AdjustTool.TINT -> tint
        AdjustTool.SHARPEN -> sharpen
        AdjustTool.VIGNETTE -> vignette
    }

    fun withValue(tool: AdjustTool, value: Float): PhotoEditRecipe {
        val clamped = value.coerceIn(tool.minValue, tool.maxValue)
        return when (tool) {
            AdjustTool.EXPOSURE -> copy(exposure = clamped)
            AdjustTool.CONTRAST -> copy(contrast = clamped)
            AdjustTool.HIGHLIGHTS -> copy(highlights = clamped)
            AdjustTool.SHADOWS -> copy(shadows = clamped)
            AdjustTool.BRIGHTNESS -> copy(brightness = clamped)
            AdjustTool.BLACK_POINT -> copy(blackPoint = clamped)
            AdjustTool.SATURATION -> copy(saturation = clamped)
            AdjustTool.VIBRANCE -> copy(vibrance = clamped)
            AdjustTool.WARMTH -> copy(warmth = clamped)
            AdjustTool.TINT -> copy(tint = clamped)
            AdjustTool.SHARPEN -> copy(sharpen = clamped)
            AdjustTool.VIGNETTE -> copy(vignette = clamped)
        }
    }

    fun hasGeometryEdits(): Boolean =
        (rotationQuarterTurns % 4) != 0 ||
            abs(straightenDegrees) > 0.05f ||
            flipHorizontal ||
            flipVertical ||
            !cropRect.isFull

    fun hasToneOrColorEdits(): Boolean =
        abs(exposure) > 0.005f ||
            abs(contrast) > 0.005f ||
            abs(highlights) > 0.005f ||
            abs(shadows) > 0.005f ||
            abs(brightness) > 0.005f ||
            blackPoint > 0.005f ||
            abs(saturation) > 0.005f ||
            abs(vibrance) > 0.005f ||
            abs(warmth) > 0.005f ||
            abs(tint) > 0.005f ||
            sharpen > 0.005f ||
            vignette > 0.005f ||
            (filter != PhotoFilterPreset.NONE && filterStrength > 0.01f)

    fun hasEdits(): Boolean = hasGeometryEdits() || hasToneOrColorEdits() || strokes.isNotEmpty()
}

object OfflinePhotoEditorEngine {

    private const val TAG = "OfflinePhotoEditor"
    const val PREVIEW_MAX_EDGE_PX = 1440
    const val EXPORT_MAX_EDGE_PX = 4096

    suspend fun decodeBaseBitmap(
        context: Context,
        uri: Uri,
        maxEdgePx: Int = PREVIEW_MAX_EDGE_PX
    ): Bitmap? = withContext(Dispatchers.IO) {
        val decoded = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val w = info.size.width.coerceAtLeast(1)
                    val h = info.size.height.coerceAtLeast(1)
                    val longest = max(w, h)
                    if (longest > maxEdgePx) {
                        val scale = maxEdgePx.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                decodeLegacyBitmapWithOrientation(context, uri, maxEdgePx)
            }
        }.onFailure { err ->
            AppLogger.e(AppLogCategory.PHOTO_EDITOR, TAG, "Failed to decode photo for editing", err)
        }.getOrNull() ?: return@withContext null

        if (decoded.config != Bitmap.Config.ARGB_8888) {
            val converted = decoded.copy(Bitmap.Config.ARGB_8888, false)
            if (converted !== decoded) decoded.recycle()
            converted
        } else {
            decoded
        }
    }

    private fun decodeLegacyBitmapWithOrientation(
        context: Context,
        uri: Uri,
        maxEdgePx: Int
    ): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth.coerceAtLeast(1)
        val rawH = boundsOpts.outHeight.coerceAtLeast(1)
        var sampleSize = 1
        while (max(rawW, rawH) / sampleSize > maxEdgePx * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = resolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }

        val longest = max(rawBitmap.width, rawBitmap.height)
        if (longest > maxEdgePx && longest > 0) {
            val scale = maxEdgePx.toFloat() / longest.toFloat()
            matrix.postScale(scale, scale)
        }

        return if (matrix.isIdentity) {
            rawBitmap
        } else {
            val transformed = Bitmap.createBitmap(
                rawBitmap,
                0,
                0,
                rawBitmap.width,
                rawBitmap.height,
                matrix,
                true
            )
            if (transformed !== rawBitmap) rawBitmap.recycle()
            transformed
        }
    }

    /**
     * Pure tonal-statistics Auto-Enhance calculation (unit-testable without Android Bitmap).
     */
    internal fun computeAutoEnhanceFromStats(
        p2: Int,
        p98: Int,
        meanLum: Double,
        meanSat: Double,
        rbDiff: Double,
        currentRecipe: PhotoEditRecipe
    ): PhotoEditRecipe {
        val dynamicRange = ((p98 - p2) / 255.0).coerceIn(0.15, 1.0)

        // Balanced exposure correction toward crisp natural midtones (0.50)
        val exposureAdj = ((0.50 - meanLum) * 0.62).toFloat().coerceIn(-0.34f, 0.38f)
        // Adaptive contrast lift (noticeable punch even on average frames, stronger on hazy/flat frames)
        val contrastAdj = ((0.90 - dynamicRange) * 0.72).toFloat().coerceIn(0.12f, 0.36f)
        // Shadow recovery when darker, gentle micro-lift otherwise
        val shadowsAdj = if (p2 < 28 && meanLum < 0.50) {
            ((0.50 - meanLum) * 0.78).toFloat().coerceIn(0.14f, 0.38f)
        } else {
            0.10f
        }
        // Highlight roll-off to protect bright skies/speculars
        val highlightsAdj = when {
            p98 > 236 -> (-((p98 - 224) / 255f) * 1.85f).coerceIn(-0.36f, -0.08f)
            p98 > 215 -> -0.05f
            else -> 0f
        }
        // Rich, skin-tone-safe vibrance boost
        val vibranceAdj = if (meanSat < 0.42) {
            ((0.44 - meanSat) * 1.25).toFloat().coerceIn(0.14f, 0.38f)
        } else {
            0.12f
        }
        val blackPt = if (p2 > 14) ((p2 - 10) / 255f * 0.95f).coerceIn(0f, 0.24f) else 0f
        // Mild color cast neutralization
        val warmthAdj = (rbDiff * 0.38).toFloat().coerceIn(-0.14f, 0.14f)

        return currentRecipe.copy(
            exposure = exposureAdj,
            contrast = contrastAdj,
            highlights = highlightsAdj,
            shadows = shadowsAdj,
            blackPoint = blackPt,
            vibrance = vibranceAdj,
            saturation = 0.06f,
            warmth = warmthAdj,
            sharpen = 0.18f
        )
    }

    /**
     * Analyzes tonal distribution and color saturation to compute balanced Auto-Enhance parameters.
     */
    suspend fun computeAutoEnhance(
        baseBitmap: Bitmap,
        currentRecipe: PhotoEditRecipe
    ): PhotoEditRecipe = withContext(Dispatchers.Default) {
        if (baseBitmap.isRecycled || baseBitmap.width <= 0 || baseBitmap.height <= 0) {
            return@withContext currentRecipe
        }
        val sampleEdge = 160
        val scale = sampleEdge.toFloat() / max(baseBitmap.width, baseBitmap.height).coerceAtLeast(1)
        val sw = (baseBitmap.width * scale).roundToInt().coerceAtLeast(8)
        val sh = (baseBitmap.height * scale).roundToInt().coerceAtLeast(8)
        val small = Bitmap.createScaledBitmap(baseBitmap, sw, sh, true)

        val pixels = IntArray(sw * sh)
        small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
        if (small !== baseBitmap && !small.isRecycled) small.recycle()

        val hist = IntArray(256)
        var sumLum = 0.0
        var sumSat = 0.0
        var sumR = 0.0
        var sumB = 0.0
        var count = 0

        for (px in pixels) {
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val lum = ((0.299 * r + 0.587 * g + 0.114 * b)).roundToInt().coerceIn(0, 255)
            hist[lum]++
            sumLum += lum
            sumR += r
            sumB += b
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val sat = if (maxC > 0) (maxC - minC).toDouble() / maxC.toDouble() else 0.0
            sumSat += sat
            count++
        }

        if (count == 0) return@withContext currentRecipe

        val lowTarget = (count * 0.02).toInt()
        val highTarget = (count * 0.98).toInt()
        var acc = 0
        var p2 = 0
        var p98 = 255
        var foundLow = false
        for (i in 0..255) {
            acc += hist[i]
            if (!foundLow && acc >= lowTarget) {
                p2 = i
                foundLow = true
            }
            if (acc >= highTarget) {
                p98 = i
                break
            }
        }

        val meanLum = (sumLum / count) / 255.0
        val meanSat = sumSat / count
        val rbDiff = ((sumB - sumR) / count) / 255.0

        val enhanced = computeAutoEnhanceFromStats(
            p2 = p2,
            p98 = p98,
            meanLum = meanLum,
            meanSat = meanSat,
            rbDiff = rbDiff,
            currentRecipe = currentRecipe
        )

        AppLogger.i(
            AppLogCategory.PHOTO_EDITOR,
            TAG,
            "Auto-Enhance computed: exp=${"%.2f".format(enhanced.exposure)}, con=${"%.2f".format(enhanced.contrast)}, shd=${"%.2f".format(enhanced.shadows)}, hi=${"%.2f".format(enhanced.highlights)}, vib=${"%.2f".format(enhanced.vibrance)}"
        )

        enhanced
    }

    /**
     * Generates live thumbnail previews of each filter preset for the bottom filter carousel.
     */
    suspend fun generateFilterThumbnails(
        baseBitmap: Bitmap,
        thumbEdgePx: Int = 136
    ): Map<PhotoFilterPreset, Bitmap> = withContext(Dispatchers.Default) {
        if (baseBitmap.isRecycled || baseBitmap.width <= 0 || baseBitmap.height <= 0) {
            return@withContext emptyMap()
        }
        val w = baseBitmap.width.coerceAtLeast(1)
        val h = baseBitmap.height.coerceAtLeast(1)
        val side = min(w, h)
        val cropX = (w - side) / 2
        val cropY = (h - side) / 2
        val square = Bitmap.createBitmap(baseBitmap, cropX, cropY, side, side)
        val scaled = Bitmap.createScaledBitmap(square, thumbEdgePx, thumbEdgePx, true)
        if (square !== baseBitmap && square !== scaled && !square.isRecycled) square.recycle()

        val result = linkedMapOf<PhotoFilterPreset, Bitmap>()
        for (preset in PhotoFilterPreset.entries) {
            coroutineContext.ensureActive()
            if (preset == PhotoFilterPreset.NONE) {
                result[preset] = scaled.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                val recipe = PhotoEditRecipe(filter = preset, filterStrength = 1f)
                result[preset] = applyToneColorAndEffects(scaled, recipe, includeSharpen = false)
            }
        }
        if (scaled !== baseBitmap && !scaled.isRecycled) scaled.recycle()
        result
    }

    /**
     * Renders the edited image.
     * When [applyCropRect] is false (used inside Crop tab), returns the rotated+straightened+toned full canvas
     * so the interactive crop overlay can sit directly over it.
     */
    suspend fun renderBitmap(
        baseBitmap: Bitmap,
        recipe: PhotoEditRecipe,
        applyCropRect: Boolean = true,
        includeStrokes: Boolean = true
    ): Bitmap = withContext(Dispatchers.Default) {
        coroutineContext.ensureActive()
        if (baseBitmap.isRecycled || baseBitmap.width <= 0 || baseBitmap.height <= 0) {
            return@withContext Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        }

        val oriented = applyOrientationAndStraighten(baseBitmap, recipe)
        coroutineContext.ensureActive()

        val cropped = if (applyCropRect && !recipe.cropRect.isFull) {
            val norm = recipe.cropRect.normalized()
            val x = (norm.left * oriented.width).roundToInt().coerceIn(0, oriented.width - 1)
            val y = (norm.top * oriented.height).roundToInt().coerceIn(0, oriented.height - 1)
            val cw = (norm.width * oriented.width).roundToInt().coerceIn(1, oriented.width - x)
            val ch = (norm.height * oriented.height).roundToInt().coerceIn(1, oriented.height - y)
            val sub = Bitmap.createBitmap(oriented, x, y, cw, ch)
            if (oriented !== baseBitmap && !oriented.isRecycled) oriented.recycle()
            sub
        } else {
            oriented
        }
        coroutineContext.ensureActive()

        val toned = if (recipe.hasToneOrColorEdits()) {
            val out = applyToneColorAndEffects(cropped, recipe, includeSharpen = true)
            if (cropped !== baseBitmap && !cropped.isRecycled) cropped.recycle()
            out
        } else {
            cropped
        }
        coroutineContext.ensureActive()

        if (includeStrokes && recipe.strokes.isNotEmpty()) {
            val mutable = if (toned.isMutable && toned !== baseBitmap) {
                toned
            } else {
                val copy = toned.copy(Bitmap.Config.ARGB_8888, true)
                if (toned !== baseBitmap && !toned.isRecycled) toned.recycle()
                copy
            }
            val activeCrop = if (applyCropRect) recipe.cropRect.normalized() else NormalizedCropRect.FULL
            drawStrokesOnBitmap(mutable, recipe.strokes, activeCrop)
            mutable
        } else {
            if (toned === baseBitmap) {
                baseBitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                toned
            }
        }
    }

    /**
     * Applies 90° quarter-turn rotation, H/V flips, and fine straighten rotation with automatic
     * zoom-to-fill so corners never expose empty bars.
     */
    private fun applyOrientationAndStraighten(
        source: Bitmap,
        recipe: PhotoEditRecipe
    ): Bitmap {
        val quarterTurns = ((recipe.rotationQuarterTurns % 4) + 4) % 4
        val hasStraighten = abs(recipe.straightenDegrees) > 0.05f
        if (quarterTurns == 0 && !recipe.flipHorizontal && !recipe.flipVertical && !hasStraighten) {
            return source
        }

        // First apply exact 90-degree turns + flips cleanly
        val ortMatrix = Matrix().apply {
            if (recipe.flipHorizontal) postScale(-1f, 1f)
            if (recipe.flipVertical) postScale(1f, -1f)
            if (quarterTurns != 0) postRotate(quarterTurns * 90f)
        }
        val turned = if (!ortMatrix.isIdentity) {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, ortMatrix, true)
        } else {
            source
        }

        if (!hasStraighten) {
            return turned
        }

        val w = turned.width
        val h = turned.height
        val rad = abs(recipe.straightenDegrees.toDouble()) * PI / 180.0
        val sinA = sin(rad)
        val cosA = cos(rad)
        val aspect = w.toDouble() / h.coerceAtLeast(1).toDouble()
        // Exact zoom factor that keeps the rotated rectangle completely inscribed within the original frame
        val zoom = max(
            cosA + sinA * aspect,
            cosA + sinA / aspect
        ).toFloat()

        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val matrix = Matrix().apply {
            postTranslate(-w / 2f, -h / 2f)
            postRotate(recipe.straightenDegrees)
            postScale(zoom, zoom)
            postTranslate(w / 2f, h / 2f)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(turned, matrix, paint)
        if (turned !== source) turned.recycle()
        return result
    }

    private fun applyToneColorAndEffects(
        source: Bitmap,
        recipe: PhotoEditRecipe,
        includeSharpen: Boolean
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val expMult = 2.0.pow((recipe.exposure * 1.35).toDouble()).toFloat()
        val brightOffset = recipe.brightness * 0.22f
        val contrastSlope = if (recipe.contrast >= 0f) {
            1f + recipe.contrast * 1.15f
        } else {
            (1f + recipe.contrast * 0.72f).coerceAtLeast(0.22f)
        }
        val blackCrush = recipe.blackPoint * 0.28f

        // Precompute 1D luminance tonal curve LUT (0..255 -> 0f..1f)
        val toneLut = FloatArray(256) { i ->
            var v = (i / 255f) * expMult + brightOffset
            if (blackCrush > 0.001f) {
                v = (v - blackCrush) / (1f - blackCrush)
            }
            v = v.coerceIn(0f, 1f)
            // Smooth photographic Highlights / Shadows curve
            if (abs(recipe.shadows) > 0.004f) {
                val shadowWeight = (1f - v) * (1f - v)
                v += recipe.shadows * 0.38f * shadowWeight
            }
            if (abs(recipe.highlights) > 0.004f) {
                val highlightWeight = v * v
                v += recipe.highlights * 0.36f * highlightWeight
            }
            v = (v - 0.5f) * contrastSlope + 0.5f
            v.coerceIn(0f, 1f)
        }

        // Precompute white balance multipliers (Warmth + Tint)
        val rBalance = (1f + recipe.warmth * 0.20f + recipe.tint * 0.05f).coerceIn(0.65f, 1.35f)
        val gBalance = (1f - recipe.tint * 0.14f).coerceIn(0.75f, 1.25f)
        val bBalance = (1f - recipe.warmth * 0.22f + recipe.tint * 0.06f).coerceIn(0.65f, 1.35f)

        val satAdj = recipe.saturation
        val vibAdj = recipe.vibrance
        val filter = recipe.filter
        val filterMix = if (filter == PhotoFilterPreset.NONE) 0f else recipe.filterStrength.coerceIn(0f, 1f)

        val totalCount = pixels.size
        for (idx in 0 until totalCount) {
            val px = pixels[idx]
            val a = px and 0xFF000000.toInt()
            var r = toneLut[(px shr 16) and 0xFF] * rBalance
            var g = toneLut[(px shr 8) and 0xFF] * gBalance
            var b = toneLut[px and 0xFF] * bBalance

            r = r.coerceIn(0f, 1f)
            g = g.coerceIn(0f, 1f)
            b = b.coerceIn(0f, 1f)

            // Vibrance (adaptive saturation favoring less-saturated pixels) + Saturation
            if (abs(satAdj) > 0.004f || abs(vibAdj) > 0.004f) {
                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val currentSat = if (maxC > 0f) (maxC - minC) / maxC else 0f
                val effectiveSatScale = (1f + satAdj + vibAdj * (1f - currentSat)).coerceIn(0f, 2.5f)
                val lum = 0.299f * r + 0.587f * g + 0.114f * b
                r = (lum + (r - lum) * effectiveSatScale).coerceIn(0f, 1f)
                g = (lum + (g - lum) * effectiveSatScale).coerceIn(0f, 1f)
                b = (lum + (b - lum) * effectiveSatScale).coerceIn(0f, 1f)
            }

            // Filter Preset Grading blended with [filterMix]
            if (filterMix > 0.004f) {
                var fr = r
                var fg = g
                var fb = b
                val lum = 0.299f * r + 0.587f * g + 0.114f * b

                when (filter) {
                    PhotoFilterPreset.NONE -> Unit
                    PhotoFilterPreset.VIVID -> {
                        fr = lum + (r - lum) * 1.38f
                        fg = lum + (g - lum) * 1.38f
                        fb = lum + (b - lum) * 1.38f
                        fr = (fr - 0.5f) * 1.12f + 0.5f
                        fg = (fg - 0.5f) * 1.12f + 0.5f
                        fb = (fb - 0.5f) * 1.12f + 0.5f
                    }
                    PhotoFilterPreset.WARM -> {
                        fr = r * 1.10f + 0.03f
                        fg = g * 1.03f + 0.01f
                        fb = b * 0.86f
                    }
                    PhotoFilterPreset.COOL -> {
                        fr = r * 0.88f
                        fg = g * 1.01f
                        fb = b * 1.14f + 0.03f
                    }
                    PhotoFilterPreset.CINEMA -> {
                        // Classic teal shadows + golden warm highlights
                        val shadowMix = (1f - lum) * 0.16f
                        val hiMix = lum * 0.16f
                        fr = (r * 0.96f - shadowMix * 0.45f + hiMix * 0.95f)
                        fg = (g * 1.00f + shadowMix * 0.35f + hiMix * 0.35f)
                        fb = (b * 0.98f + shadowMix * 0.80f - hiMix * 0.55f)
                        fr = (fr - 0.5f) * 1.14f + 0.5f
                        fg = (fg - 0.5f) * 1.14f + 0.5f
                        fb = (fb - 0.5f) * 1.14f + 0.5f
                    }
                    PhotoFilterPreset.MATTE -> {
                        // Lifted blacks + soft contrast + muted palette
                        val muted = 0.84f
                        fr = (lum + (r - lum) * muted) * 0.88f + 0.09f
                        fg = (lum + (g - lum) * muted) * 0.88f + 0.085f
                        fb = (lum + (b - lum) * muted) * 0.90f + 0.095f
                    }
                    PhotoFilterPreset.BW -> {
                        val bw = (0.299f * r + 0.587f * g + 0.114f * b)
                        val c = (bw - 0.5f) * 1.10f + 0.5f
                        fr = c
                        fg = c
                        fb = c
                    }
                    PhotoFilterPreset.NOIR -> {
                        val bw = 0.25f * r + 0.62f * g + 0.13f * b
                        val c = ((bw - 0.46f) * 1.48f + 0.46f)
                        fr = c
                        fg = c
                        fb = c
                    }
                    PhotoFilterPreset.SEPIA -> {
                        fr = (r * 0.393f + g * 0.769f + b * 0.189f)
                        fg = (r * 0.349f + g * 0.686f + b * 0.168f)
                        fb = (r * 0.272f + g * 0.534f + b * 0.131f)
                    }
                    PhotoFilterPreset.VINTAGE -> {
                        fr = (r * 0.92f + 0.07f)
                        fg = (g * 0.89f + 0.055f)
                        fb = (b * 0.76f + 0.08f)
                        val sat = 0.78f
                        val l2 = 0.299f * fr + 0.587f * fg + 0.114f * fb
                        fr = l2 + (fr - l2) * sat
                        fg = l2 + (fg - l2) * sat
                        fb = l2 + (fb - l2) * sat
                    }
                }

                r = (r + (fr.coerceIn(0f, 1f) - r) * filterMix).coerceIn(0f, 1f)
                g = (g + (fg.coerceIn(0f, 1f) - g) * filterMix).coerceIn(0f, 1f)
                b = (b + (fb.coerceIn(0f, 1f) - b) * filterMix).coerceIn(0f, 1f)
            }

            val ri = (r * 255f + 0.5f).toInt().coerceIn(0, 255)
            val gi = (g * 255f + 0.5f).toInt().coerceIn(0, 255)
            val bi = (b * 255f + 0.5f).toInt().coerceIn(0, 255)
            pixels[idx] = a or (ri shl 16) or (gi shl 8) or bi
        }

        // Fast 3x3 unsharp mask convolution when Sharpen > 0
        val finalPixels = if (includeSharpen && recipe.sharpen > 0.01f && w > 2 && h > 2) {
            applyUnsharpMask(pixels, w, h, recipe.sharpen)
        } else {
            pixels
        }

        val outBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(finalPixels, 0, w, 0, 0, w, h)

        // Radial vignette overlay
        if (recipe.vignette > 0.01f) {
            val canvas = Canvas(outBitmap)
            val cx = w / 2f
            val cy = h / 2f
            val radius = sqrt(cx * cx + cy * cy) * 1.05f
            val edgeAlpha = (recipe.vignette * 205f).roundToInt().coerceIn(0, 220)
            val shader = RadialGradient(
                cx,
                cy,
                radius.coerceAtLeast(1f),
                intArrayOf(0x00000000, 0x00000000, (edgeAlpha shl 24)),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = shader
            }
            canvas.drawRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), paint)
        }

        return outBitmap
    }

    private fun applyUnsharpMask(
        src: IntArray,
        w: Int,
        h: Int,
        amount: Float
    ): IntArray {
        val dst = src.copyOf()
        val strength = amount * 1.45f
        for (y in 1 until h - 1) {
            val rowOffset = y * w
            for (x in 1 until w - 1) {
                val idx = rowOffset + x
                val c = src[idx]
                val up = src[idx - w]
                val down = src[idx + w]
                val left = src[idx - 1]
                val right = src[idx + 1]

                val a = c and 0xFF000000.toInt()
                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val avgR = (((up shr 16) and 0xFF) + ((down shr 16) and 0xFF) +
                    ((left shr 16) and 0xFF) + ((right shr 16) and 0xFF)) * 0.25f
                val avgG = (((up shr 8) and 0xFF) + ((down shr 8) and 0xFF) +
                    ((left shr 8) and 0xFF) + ((right shr 8) and 0xFF)) * 0.25f
                val avgB = ((up and 0xFF) + (down and 0xFF) +
                    (left and 0xFF) + (right and 0xFF)) * 0.25f

                val nr = (cr + (cr - avgR) * strength).roundToInt().coerceIn(0, 255)
                val ng = (cg + (cg - avgG) * strength).roundToInt().coerceIn(0, 255)
                val nb = (cb + (cb - avgB) * strength).roundToInt().coerceIn(0, 255)
                dst[idx] = a or (nr shl 16) or (ng shl 8) or nb
            }
        }
        return dst
    }

    private fun drawStrokesOnBitmap(
        bitmap: Bitmap,
        strokes: List<DrawStroke>,
        activeCrop: NormalizedCropRect
    ) {
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val minDim = min(w, h).coerceAtLeast(1f)
        val cropW = activeCrop.width.coerceAtLeast(0.01f)
        val cropH = activeCrop.height.coerceAtLeast(0.01f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            paint.color = stroke.colorArgb
            paint.alpha = if (stroke.isHighlighter) 115 else 255
            paint.strokeWidth = (stroke.widthFraction * minDim).coerceAtLeast(2f)

            if (stroke.points.size == 1) {
                val p = stroke.points.first()
                val sx = ((p.x - activeCrop.left) / cropW) * w
                val sy = ((p.y - activeCrop.top) / cropH) * h
                canvas.drawPoint(sx, sy, paint)
            } else {
                val path = Path()
                var prevX = 0f
                var prevY = 0f
                stroke.points.forEachIndexed { index, pt ->
                    val sx = ((pt.x - activeCrop.left) / cropW) * w
                    val sy = ((pt.y - activeCrop.top) / cropH) * h
                    if (index == 0) {
                        path.moveTo(sx, sy)
                    } else {
                        val midX = (prevX + sx) * 0.5f
                        val midY = (prevY + sy) * 0.5f
                        path.quadTo(prevX, prevY, midX, midY)
                    }
                    prevX = sx
                    prevY = sy
                }
                path.lineTo(prevX, prevY)
                canvas.drawPath(path, paint)
            }
        }
    }
}
