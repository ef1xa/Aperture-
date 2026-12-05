package com.example.editor

import android.graphics.Bitmap
import android.util.Log
import com.example.BuildConfig
import com.example.ai.getLastAppCheckInitStatus
import com.example.ai.probeAppCheckTokenStatus
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

enum class GeminiEditMode {
    MAGIC_EDIT,
    SMART_TONE
}

enum class GeminiEditPreset(
    val label: String,
    val instruction: String,
    val badgeColorHex: Long
) {
    RELIGHT_CLARITY(
        label = "Relight",
        instruction = "Professionally rebalance lighting, dynamic range, and crisp natural detail while keeping faces, textures, and composition faithful.",
        badgeColorHex = 0xFFF59E0B
    ),
    GOLDEN_HOUR(
        label = "Golden Hour",
        instruction = "Transform the lighting into warm golden-hour sunlight with soft atmospheric glow and rich sunset tones while preserving the subject.",
        badgeColorHex = 0xFFEA580C
    ),
    STUDIO_PORTRAIT(
        label = "Studio Light",
        instruction = "Apply balanced studio key and rim lighting to the main subject with natural skin tones and refined depth.",
        badgeColorHex = 0xFFEC4899
    ),
    CLEAN_SCENE(
        label = "Clean Scene",
        instruction = "Remove distracting background clutter, bystanders, and stray objects while naturally reconstructing the environment.",
        badgeColorHex = 0xFF06B6D4
    ),
    CINEMA_FILM(
        label = "Cinema Film",
        instruction = "Restyle with an authentic 35mm cinema film look featuring teal-tinted shadows, warm highlights, and subtle organic halation.",
        badgeColorHex = 0xFF0D9488
    ),
    NIGHT_BOOST(
        label = "Night Boost",
        instruction = "Cleanly brighten dark low-light shadows, reduce noise, and preserve glowing highlights without washing out colors.",
        badgeColorHex = 0xFF6366F1
    )
}

data class SmartGradeResult(
    val recipe: PhotoEditRecipe,
    val rationale: String
)

sealed interface GeminiAiEditState {
    data object Idle : GeminiAiEditState
    data class Generating(
        val mode: GeminiEditMode,
        val promptLabel: String
    ) : GeminiAiEditState

    data class Success(
        val mode: GeminiEditMode,
        val summary: String,
        val appliedAtMillis: Long = System.currentTimeMillis()
    ) : GeminiAiEditState

    data class Error(
        val mode: GeminiEditMode,
        val message: String
    ) : GeminiAiEditState
}

object GeminiPhotoEditorEngine {

    private const val TAG = "GeminiPhotoEditor"
    const val MAGIC_EDIT_TIMEOUT_MS = 60_000L
    private const val SMART_GRADE_PRIMARY_TIMEOUT_MS = 25_000L
    private const val SMART_GRADE_FALLBACK_TIMEOUT_MS = 35_000L
    private const val MAX_UPLOAD_EDGE_MAGIC_EDIT = 1536
    private const val MAX_UPLOAD_EDGE_SMART_TONE = 768

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private val magicEditModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private val smartGradeSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "exposure" to Schema.double(description = "Exposure slider between -1.0 and 1.0"),
                "contrast" to Schema.double(description = "Contrast slider between -1.0 and 1.0"),
                "highlights" to Schema.double(description = "Highlights recovery between -1.0 and 1.0"),
                "shadows" to Schema.double(description = "Shadows lift between -1.0 and 1.0"),
                "brightness" to Schema.double(description = "Brightness offset between -1.0 and 1.0"),
                "blackPoint" to Schema.double(description = "Black point between 0.0 and 1.0"),
                "saturation" to Schema.double(description = "Saturation slider between -1.0 and 1.0"),
                "vibrance" to Schema.double(description = "Vibrance slider between -1.0 and 1.0"),
                "warmth" to Schema.double(description = "Warmth temperature between -1.0 and 1.0"),
                "tint" to Schema.double(description = "Green-magenta tint between -1.0 and 1.0"),
                "sharpen" to Schema.double(description = "Sharpening intensity between 0.0 and 1.0"),
                "vignette" to Schema.double(description = "Radial vignette intensity between 0.0 and 1.0"),
                "filter" to Schema.enumeration(
                    values = PhotoFilterPreset.entries.map { it.name },
                    description = "Best matching color filter preset"
                ),
                "filterStrength" to Schema.double(description = "Filter mix strength between 0.0 and 1.0"),
                "rationale" to Schema.string(description = "Short one-sentence description of the color grade")
            ),
            optionalProperties = listOf("brightness", "blackPoint", "tint", "vignette", "filterStrength")
        )
    }

    private fun smartGradeConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = smartGradeSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val smartGradePrimaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = smartGradeConfig(ThinkingLevel.LOW)
        )
    }

    private val smartGradeFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = smartGradeConfig(ThinkingLevel.MINIMAL)
        )
    }

    /**
     * Performs generative image-to-image editing using Gemini (`gemini-nano-banana-2.1`).
     */
    suspend fun applyMagicEdit(
        inputBitmap: Bitmap,
        instruction: String
    ): Bitmap = withContext(Dispatchers.IO) {
        val cleanInstruction = instruction.trim()
        require(cleanInstruction.isNotEmpty()) { "Enter an edit prompt or choose an AI preset." }

        val uploadBitmap = prepareUploadBitmap(inputBitmap, MAX_UPLOAD_EDGE_MAGIC_EDIT)
        val fullPrompt = buildString {
            append("Edit the provided photograph faithfully: ")
            append(cleanInstruction)
            append(". Preserve natural photographic realism and unedited details.")
        }

        try {
            AppLogger.i(AppLogCategory.PHOTO_EDITOR, TAG, "Starting Gemini Magic Edit (${uploadBitmap.width}x${uploadBitmap.height})")
            val response = withTimeout(MAGIC_EDIT_TIMEOUT_MS) {
                magicEditModel.generateContent(
                    content {
                        image(uploadBitmap)
                        text(fullPrompt)
                    }
                )
            }

            val outputBitmap = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
                ?: throw IllegalStateException("Gemini did not return an edited image. Try refining your prompt.")

            val normalized = if (outputBitmap.config != Bitmap.Config.ARGB_8888) {
                val copy = outputBitmap.copy(Bitmap.Config.ARGB_8888, false)
                if (copy !== outputBitmap) outputBitmap.recycle()
                copy
            } else {
                outputBitmap
            }

            AppLogger.i(
                AppLogCategory.PHOTO_EDITOR,
                TAG,
                "Gemini Magic Edit succeeded (${normalized.width}x${normalized.height})"
            )
            normalized
        } finally {
            if (uploadBitmap !== inputBitmap && !uploadBitmap.isRecycled) {
                uploadBitmap.recycle()
            }
        }
    }

    /**
     * Analyzes the image with Gemini (`gemini-4-hydrogen` + `gemini-3.5-flash-lite` failover)
     * and returns calibrated non-destructive color-grading parameters.
     */
    suspend fun computeSmartGrade(
        inputBitmap: Bitmap,
        userGoal: String,
        currentRecipe: PhotoEditRecipe
    ): SmartGradeResult = withContext(Dispatchers.IO) {
        val uploadBitmap = prepareUploadBitmap(inputBitmap, MAX_UPLOAD_EDGE_SMART_TONE)
        val goalText = userGoal.trim().ifEmpty {
            "Create a balanced, natural professional color grade and exposure correction tailored to this photo."
        }
        val promptText = buildString {
            append("Analyze this photo's exposure, highlights, shadows, white balance, and color mood. ")
            append("Produce calibrated non-destructive adjustment values for: ")
            append(goalText)
            append(". Keep adjustments tasteful and realistic within the schema bounds.")
        }

        try {
            AppLogger.i(AppLogCategory.PHOTO_EDITOR, TAG, "Starting Gemini AI Smart Tone (${uploadBitmap.width}x${uploadBitmap.height})")
            val jsonString = runWithFallback(
                primary = smartGradePrimaryModel,
                fallback = smartGradeFallbackModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(
                    content {
                        image(uploadBitmap)
                        text(promptText)
                    }
                ).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                throw IllegalStateException("Gemini returned an empty color grade response.")
            }

            val parsed = parseSmartGradeJson(jsonString, currentRecipe)
            AppLogger.i(
                AppLogCategory.PHOTO_EDITOR,
                TAG,
                "Gemini AI Smart Tone applied filter=${parsed.recipe.filter.name}, exp=${parsed.recipe.exposure}"
            )
            parsed
        } finally {
            if (uploadBitmap !== inputBitmap && !uploadBitmap.isRecycled) {
                uploadBitmap.recycle()
            }
        }
    }

    /**
     * Parses raw JSON returned via `responseSchema` and maps clamped values onto [currentRecipe],
     * preserving existing geometry (crop/rotation/flip) and markup strokes.
     */
    fun parseSmartGradeJson(
        jsonString: String,
        currentRecipe: PhotoEditRecipe
    ): SmartGradeResult {
        val json = JSONObject(jsonString)
        val numericKeys = listOf(
            "exposure", "contrast", "highlights", "shadows", "brightness",
            "blackPoint", "saturation", "vibrance", "warmth", "tint",
            "sharpen", "vignette", "filterStrength"
        )
        val values = buildMap<String, Double> {
            numericKeys.forEach { key ->
                if (json.has(key) && !json.isNull(key)) {
                    val v = json.optDouble(key, Double.NaN)
                    if (!v.isNaN() && !v.isInfinite()) {
                        put(key, v)
                    }
                }
            }
        }
        return applySmartGradeValues(
            values = values,
            filterName = json.optString("filter", PhotoFilterPreset.NONE.name),
            rationale = json.optString("rationale", ""),
            currentRecipe = currentRecipe
        )
    }

    fun applySmartGradeValues(
        values: Map<String, Double>,
        filterName: String,
        rationale: String,
        currentRecipe: PhotoEditRecipe
    ): SmartGradeResult {
        fun clamped(key: String, minVal: Float, maxVal: Float, defaultVal: Float = 0f): Float {
            val raw = values[key] ?: return defaultVal
            if (raw.isNaN() || raw.isInfinite()) return defaultVal
            return raw.toFloat().coerceIn(minVal, maxVal)
        }

        val matchedFilter = PhotoFilterPreset.entries.firstOrNull {
            it.name.equals(filterName.trim(), ignoreCase = true)
        } ?: PhotoFilterPreset.NONE

        val filterStrength = if (matchedFilter == PhotoFilterPreset.NONE) {
            1f
        } else {
            clamped("filterStrength", 0f, 1f, 0.75f)
        }

        val updatedRecipe = currentRecipe.copy(
            exposure = clamped("exposure", AdjustTool.EXPOSURE.minValue, AdjustTool.EXPOSURE.maxValue),
            contrast = clamped("contrast", AdjustTool.CONTRAST.minValue, AdjustTool.CONTRAST.maxValue),
            highlights = clamped("highlights", AdjustTool.HIGHLIGHTS.minValue, AdjustTool.HIGHLIGHTS.maxValue),
            shadows = clamped("shadows", AdjustTool.SHADOWS.minValue, AdjustTool.SHADOWS.maxValue),
            brightness = clamped("brightness", AdjustTool.BRIGHTNESS.minValue, AdjustTool.BRIGHTNESS.maxValue),
            blackPoint = clamped("blackPoint", AdjustTool.BLACK_POINT.minValue, AdjustTool.BLACK_POINT.maxValue),
            saturation = clamped("saturation", AdjustTool.SATURATION.minValue, AdjustTool.SATURATION.maxValue),
            vibrance = clamped("vibrance", AdjustTool.VIBRANCE.minValue, AdjustTool.VIBRANCE.maxValue),
            warmth = clamped("warmth", AdjustTool.WARMTH.minValue, AdjustTool.WARMTH.maxValue),
            tint = clamped("tint", AdjustTool.TINT.minValue, AdjustTool.TINT.maxValue),
            sharpen = clamped("sharpen", AdjustTool.SHARPEN.minValue, AdjustTool.SHARPEN.maxValue),
            vignette = clamped("vignette", AdjustTool.VIGNETTE.minValue, AdjustTool.VIGNETTE.maxValue),
            filter = matchedFilter,
            filterStrength = filterStrength
        )

        val cleanRationale = rationale.trim().ifEmpty { "Balanced AI tone & color grade applied." }

        return SmartGradeResult(
            recipe = updatedRecipe,
            rationale = cleanRationale
        )
    }

    fun formatUserErrorMessage(error: Exception, timeoutSeconds: Int): String {
        val rawMessage = error.localizedMessage?.trim().orEmpty()
        if ("app check" in rawMessage.lowercase()) {
            val appCheckDiag = getLastAppCheckInitStatus()?.toDiagnosticMessage() ?: "status=uninitialized"
            AppLogger.w(AppLogCategory.PHOTO_EDITOR, TAG, "App Check failure context: $appCheckDiag")
            return "$rawMessage Ensure internet access and Google Play Services/reCAPTCHA are reachable, then try again."
        }
        return when (error) {
            is TimeoutCancellationException ->
                "Gemini request timed out after ${timeoutSeconds}s. Please try again."
            is QuotaExceededException ->
                "Gemini quota or rate limit exceeded. Please try again later."
            else ->
                rawMessage.takeIf { it.isNotBlank() }
                    ?: "Gemini AI edit failed. Check network connection and Firebase App Check."
        }
    }

    suspend fun formatUserErrorMessageWithDiagnostics(
        error: Exception,
        timeoutSeconds: Int
    ): String {
        val rawMessage = error.localizedMessage?.trim().orEmpty()
        if ("app check" in rawMessage.lowercase()) {
            val appCheckDiag = getLastAppCheckInitStatus()?.toDiagnosticMessage() ?: "status=uninitialized"
            val probe = probeAppCheckTokenStatus(forceRefresh = false)
            AppLogger.w(
                AppLogCategory.PHOTO_EDITOR,
                TAG,
                "App Check failure context: $appCheckDiag | probe: ${probe.summary}"
            )
            val probeDetail = probe.errorDetail.orEmpty()
            val detailLower = probeDetail.lowercase()
            return when {
                "too many attempts" in detailLower && BuildConfig.DEBUG ->
                    "App Check is in retry cooldown after a rejected token. Register your debug UUID in Firebase Console → App Check → Apps → Manage debug tokens, then tap \"Use Debug Token\" in Settings → Diagnostics → Gemini AI & App Check."
                ("403" in detailLower || "attestation failed" in detailLower) && BuildConfig.DEBUG ->
                    "App Check attestation was rejected (403). On this device/debug APK, register the UUID from Settings → Diagnostics → Gemini AI & App Check in Firebase Console → App Check → Apps → Manage debug tokens, then tap \"Use Debug Token\"."
                else -> {
                    val detailSuffix = probeDetail.take(160).takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    val debugHint = if (BuildConfig.DEBUG) {
                        " Open Settings → Diagnostics → Gemini AI & App Check to verify or register a debug token."
                    } else {
                        ""
                    }
                    "$rawMessage$detailSuffix$debugHint"
                }
            }
        }
        return formatUserErrorMessage(error, timeoutSeconds)
    }

    private fun prepareUploadBitmap(source: Bitmap, maxEdgePx: Int): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val longest = max(w, h)
        if (longest <= maxEdgePx && source.config == Bitmap.Config.ARGB_8888) {
            return source
        }
        val scale = if (longest > maxEdgePx) maxEdgePx.toFloat() / longest.toFloat() else 1f
        val targetW = (w * scale).roundToInt().coerceAtLeast(1)
        val targetH = (h * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        return if (scaled.config != Bitmap.Config.ARGB_8888) {
            val copy = scaled.copy(Bitmap.Config.ARGB_8888, false)
            if (copy !== scaled && scaled !== source) scaled.recycle()
            copy
        } else {
            scaled
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(SMART_GRADE_PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Smart Tone model timed out after ${SMART_GRADE_PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Smart Tone model hit transient error; falling back", e)
        }
        return withTimeout(SMART_GRADE_FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}
