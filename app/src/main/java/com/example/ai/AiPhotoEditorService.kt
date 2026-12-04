package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.appcheck.FirebaseAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

data class AiEditPreset(
    val id: String,
    val label: String,
    val instruction: String
)

data class AiEditResult(
    val editedBitmap: Bitmap,
    val summary: String?
)

class AiPhotoEditorService(private val context: Context) {

    companion object {
        private const val TAG = "AiPhotoEditorService"
        private const val IMAGE_MODEL_NAME = "gemini-nano-banana-2.1"
        private const val FALLBACK_IMAGE_MODEL_NAME = "gemini-3.1-flash-lite-image"
        private const val MAX_INPUT_EDGE_PX = 1536
        private const val EDIT_TIMEOUT_MS = 60_000L
        private const val FALLBACK_TIMEOUT_MS = 45_000L

        val PRESETS: List<AiEditPreset> = listOf(
            AiEditPreset(
                id = "auto_enhance",
                label = "Enhance",
                instruction = "Professionally enhance this photograph: balance exposure, recover subtle shadow and highlight detail, sharpen clarity naturally, and refine color balance while keeping subjects and composition faithful to the original."
            ),
            AiEditPreset(
                id = "golden_hour",
                label = "Golden Hour",
                instruction = "Relight this photograph with warm, natural golden hour sunset lighting, gentle amber rim highlights, and soft shadows while keeping the subject and scene realistic."
            ),
            AiEditPreset(
                id = "hdr_pop",
                label = "HDR Boost",
                instruction = "Enhance the dynamic range of this photograph with rich luminous highlights, clean lifted shadows, crisp local contrast, and natural vibrant colors without unnatural halos."
            ),
            AiEditPreset(
                id = "studio_portrait",
                label = "Studio Light",
                instruction = "Apply clean, flattering studio key lighting to the main subject and add a natural optical shallow depth-of-field background blur while preserving authentic skin tones and sharp details."
            ),
            AiEditPreset(
                id = "clean_up",
                label = "Clean Up",
                instruction = "Subtly clean up distracting background clutter, stray objects, dust, or blemishes while seamlessly reconstructing the natural background and keeping the main subject untouched."
            ),
            AiEditPreset(
                id = "cinematic",
                label = "Cinematic",
                instruction = "Apply a subtle, refined cinema film color grade with rich shadow depth, balanced highlight roll-off, and tasteful warm-cool tonal contrast while keeping the photograph realistic."
            ),
            AiEditPreset(
                id = "bw_film",
                label = "Monochrome",
                instruction = "Convert this photograph into a timeless, gallery-grade black and white film photograph with rich tonal range, crisp micro-contrast, and subtle fine silver-halide texture."
            ),
            AiEditPreset(
                id = "sky_boost",
                label = "Dramatic Sky",
                instruction = "Enhance the sky in this photograph to be more vivid, atmospheric, and well-defined with natural clouds and matching ambient lighting across the scene."
            )
        )
    }

    // Lazy initialization ensures configureAppCheck() in MainActivity.onCreate() always runs first.
    private val primaryModel: GenerativeModel by lazy {
        createImageModel(IMAGE_MODEL_NAME)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createImageModel(FALLBACK_IMAGE_MODEL_NAME)
    }

    private fun createImageModel(modelName: String): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE, ResponseModality.TEXT)
            }
        )
    }

    private fun isTransientAvailabilityError(e: Exception): Boolean {
        if (e is QuotaExceededException) {
            val raw = e.message.orEmpty()
            return !raw.contains("limit: 0", ignoreCase = true) &&
                !raw.contains("free_tier", ignoreCase = true)
        }
        if (e is RequestTimeoutException) {
            return true
        }
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) {
                return false
            }
            return msg.contains("429") ||
                msg.contains("503") ||
                msg.contains("504") ||
                msg.contains("unavailable") ||
                msg.contains("overloaded") ||
                msg.contains("quota") ||
                msg.contains("rate limit")
        }
        return false
    }

    private fun formatQuotaErrorMessage(e: QuotaExceededException): String {
        val raw = e.message.orEmpty()
        return if (raw.contains("free_tier", ignoreCase = true) || raw.contains("limit: 0", ignoreCase = true)) {
            "Gemini image editing has a Free Tier quota of 0. Upgrade your Firebase project's billing plan to Blaze (pay-as-you-go) in Firebase Console to enable AI Photo Editing."
        } else {
            "AI editing rate limit reached. Please wait a moment and try again."
        }
    }

    suspend fun editPhoto(
        sourceUri: Uri,
        baseBitmapOverride: Bitmap?,
        instruction: String
    ): AiEditResult = withContext(Dispatchers.IO) {
        val trimmedPrompt = instruction.trim()
        require(trimmedPrompt.isNotEmpty()) { "Please enter an edit instruction." }

        val inputBitmap = if (baseBitmapOverride != null) {
            downscaleIfNeeded(baseBitmapOverride, MAX_INPUT_EDGE_PX)
        } else {
            decodeScaledBitmap(sourceUri, MAX_INPUT_EDGE_PX)
                ?: throw IllegalStateException("Could not decode the selected photo for AI editing.")
        }

        val fullPrompt = buildString {
            append("Edit the provided photograph according to the user's instruction. ")
            append("Preserve the core composition, perspective, and identity of subjects unless asked to change them. ")
            append("Return the edited photograph.\n\nInstruction: ")
            append(trimmedPrompt)
        }

        val startTimeMs = SystemClock.elapsedRealtime()
        AppLogger.i(
            AppLogCategory.AI_EDITOR,
            TAG,
            "Starting AI edit ($IMAGE_MODEL_NAME, input=${inputBitmap.width}x${inputBitmap.height}): ${trimmedPrompt.take(80)}"
        )

        if (ensureDefaultFirebaseApp(context) == null) {
            val missingConfigMsg = "Firebase is not configured in this APK build (google-services.json was missing when compiled). Export from AI Studio or configure GOOGLE_SERVICES_JSON_BASE64 in your build."
            AppLogger.e(AppLogCategory.AI_EDITOR, TAG, missingConfigMsg)
            throw IllegalStateException(missingConfigMsg)
        }

        val promptContent = content {
            image(inputBitmap)
            text(fullPrompt)
        }

        try {
            val response = try {
                withTimeout(EDIT_TIMEOUT_MS) {
                    primaryModel.generateContent(promptContent)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                AppLogger.w(AppLogCategory.AI_EDITOR, TAG, "$IMAGE_MODEL_NAME timed out; trying $FALLBACK_IMAGE_MODEL_NAME")
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallbackModel.generateContent(promptContent)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAvailabilityError(e)) {
                    throw e
                }
                AppLogger.w(AppLogCategory.AI_EDITOR, TAG, "$IMAGE_MODEL_NAME unavailable (${e.javaClass.simpleName}); trying $FALLBACK_IMAGE_MODEL_NAME")
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    fallbackModel.generateContent(promptContent)
                }
            }

            val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
            val imagePart = parts.filterIsInstance<ImagePart>().firstOrNull()
            val outputBitmap = imagePart?.image
                ?: throw IllegalStateException("The AI model did not return an edited image. Try rephrasing your prompt.")

            val summaryText = response.text?.trim()?.takeIf { it.isNotBlank() }
            val elapsedMs = SystemClock.elapsedRealtime() - startTimeMs
            AppLogger.i(
                AppLogCategory.AI_EDITOR,
                TAG,
                "AI edit succeeded in ${elapsedMs}ms (output=${outputBitmap.width}x${outputBitmap.height})"
            )
            AiEditResult(editedBitmap = outputBitmap, summary = summaryText)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI photo editing timed out", e)
            AppLogger.e(AppLogCategory.AI_EDITOR, TAG, "AI photo editing timed out after ${EDIT_TIMEOUT_MS}ms", e)
            throw IllegalStateException("AI photo editing timed out after 60 seconds. Please try again.", e)
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "AI photo editing quota exceeded", e)
            AppLogger.e(AppLogCategory.AI_EDITOR, TAG, "AI photo editing quota exceeded", e)
            throw IllegalStateException(formatQuotaErrorMessage(e), e)
        } catch (e: CancellationException) {
            AppLogger.d(AppLogCategory.AI_EDITOR, TAG, "AI photo editing cancelled by caller")
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI photo editing failed", e)
            AppLogger.e(AppLogCategory.AI_EDITOR, TAG, "AI photo editing failed: ${e.localizedMessage}", e)
            if (e.message.orEmpty().contains("app check", ignoreCase = true)) {
                logAppCheckDiagnostic()
            }
            throw IllegalStateException(
                e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "AI photo edit failed. Check your connection and try again.",
                e
            )
        }
    }

    private suspend fun logAppCheckDiagnostic() {
        val diagnostic = withTimeoutOrNull(2_500L) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    FirebaseAppCheck.getInstance().getAppCheckToken(false)
                        .addOnSuccessListener { token ->
                            if (cont.isActive) {
                                cont.resume("App Check token minted locally (len=${token.token.length}), but rejected by Firebase backend")
                            }
                        }
                        .addOnFailureListener { err ->
                            if (cont.isActive) {
                                cont.resume("App Check failed to mint local token: ${err.javaClass.simpleName}: ${err.localizedMessage}")
                            }
                        }
                }.onFailure { err ->
                    if (cont.isActive) {
                        cont.resume("App Check invocation error: ${err.javaClass.simpleName}: ${err.localizedMessage}")
                    }
                }
            }
        } ?: "App Check diagnostic timed out after 2500ms"
        AppLogger.w(AppLogCategory.AI_EDITOR, TAG, diagnostic)
    }

    private fun decodeScaledBitmap(uri: Uri, maxEdge: Int): Bitmap? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > maxEdge && longest > 0) {
                        val ratio = maxEdge.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * ratio).roundToInt().coerceAtLeast(1),
                            (h * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                var sampleSize = 1
                val longest = max(bounds.outWidth, bounds.outHeight)
                while (longest / (sampleSize * 2) >= maxEdge) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@runCatching null

                val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL

                val rotated = applyExifOrientation(decoded, orientation)
                downscaleIfNeeded(rotated, maxEdge)
            }
        }.getOrNull()
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxEdge || longest <= 0) {
            return if (bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                bitmap
            }
        }
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        val source = if (bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
