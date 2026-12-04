package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.view.Display
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.roundToInt

data class DecodedViewerPhoto(
    val bitmap: Bitmap,
    val hasGainmap: Boolean,
    val gainmapBoostLabel: String?
)

data class DisplayHdrCapabilities(
    val isAndroid14OrHigher: Boolean,
    val displaySupportsHdr: Boolean,
    val currentHdrSdrRatio: Float
)

object HdrImageUtils {

    private const val MAX_VIEWER_EDGE_PX = 2560

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    fun queryDisplayHdrCapabilities(context: Context): DisplayHdrCapabilities {
        val isApi34 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        val activity = findActivity(context)
        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity?.display ?: runCatching { context.display }.getOrNull()
        } else {
            @Suppress("DEPRECATION")
            activity?.windowManager?.defaultDisplay
        }

        if (!isApi34 || display == null) {
            val legacyHdr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && display != null) {
                runCatching { display.isHdr }.getOrDefault(false)
            } else {
                false
            }
            return DisplayHdrCapabilities(
                isAndroid14OrHigher = false,
                displaySupportsHdr = legacyHdr,
                currentHdrSdrRatio = 1f
            )
        }

        val ratioAvailable = runCatching { display.isHdrSdrRatioAvailable }.getOrDefault(false)
        val ratio = if (ratioAvailable) {
            runCatching { display.hdrSdrRatio }.getOrDefault(1f)
        } else {
            1f
        }
        val supportsHdr = ratioAvailable || runCatching { display.isHdr }.getOrDefault(false)

        return DisplayHdrCapabilities(
            isAndroid14OrHigher = true,
            displaySupportsHdr = supportsHdr,
            currentHdrSdrRatio = ratio
        )
    }

    /**
     * Dynamically switches the Activity window between COLOR_MODE_HDR and COLOR_MODE_DEFAULT
     * as recommended by Android's Ultra HDR display guide.
     */
    fun applyWindowHdrMode(activity: Activity?, enableHdr: Boolean) {
        if (activity == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val targetMode = if (enableHdr) {
                ActivityInfo.COLOR_MODE_HDR
            } else {
                ActivityInfo.COLOR_MODE_DEFAULT
            }
            if (activity.window.colorMode != targetMode) {
                activity.window.colorMode = targetMode
                AppLogger.i(
                    AppLogCategory.MEDIA,
                    "HdrImageUtils",
                    "Window colorMode changed to ${if (enableHdr) "COLOR_MODE_HDR" else "COLOR_MODE_DEFAULT"}"
                )
            }
        }
    }

    /**
     * Decodes a photo on Android 14+ using ImageDecoder so Ultra HDR gain maps are preserved
     * and can be inspected via Bitmap.hasGainmap() and rendered natively in HDR color mode.
     */
    suspend fun decodeUltraHdrAwareBitmap(
        context: Context,
        uri: Uri,
        maxEdgePx: Int = MAX_VIEWER_EDGE_PX
    ): DecodedViewerPhoto? = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return@withContext null
        }

        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                // Hardware allocator preserves Ultra HDR gainmaps cleanly for GPU rendering
                decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
                val w = info.size.width
                val h = info.size.height
                val longest = max(w, h)
                if (longest > maxEdgePx && longest > 0) {
                    val scale = maxEdgePx.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (w * scale).roundToInt().coerceAtLeast(1),
                        (h * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
            val hasGainmap = bitmap.hasGainmap()
            val boostLabel = if (hasGainmap) {
                val maxRatio = bitmap.gainmap?.ratioMax?.maxOrNull()?.takeIf { it > 1.01f }
                if (maxRatio != null) {
                    val stops = ln(maxRatio.toDouble()) / ln(2.0)
                    String.format(java.util.Locale.US, "+%.1f EV", stops)
                } else {
                    null
                }
            } else {
                null
            }
            if (hasGainmap) {
                AppLogger.i(
                    AppLogCategory.MEDIA,
                    "HdrImageUtils",
                    "Decoded Ultra HDR gainmap (${bitmap.width}x${bitmap.height}, boost=${boostLabel ?: "n/a"})"
                )
            }
            DecodedViewerPhoto(
                bitmap = bitmap,
                hasGainmap = hasGainmap,
                gainmapBoostLabel = boostLabel
            )
        }.getOrNull()
    }

    /**
     * Lightweight Ultra HDR probe for the photo details sheet on Android 14+.
     */
    fun probeUltraHdrInfo(context: Context, uri: Uri): Pair<Boolean, String?> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return false to null
        }
        return runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width.coerceAtLeast(1)
                val h = info.size.height.coerceAtLeast(1)
                val longest = max(w, h)
                if (longest > 256) {
                    val scale = 256f / longest.toFloat()
                    decoder.setTargetSize(
                        (w * scale).roundToInt().coerceAtLeast(1),
                        (h * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
            val hasGainmap = bitmap.hasGainmap()
            val boostLabel = if (hasGainmap) {
                val maxRatio = bitmap.gainmap?.ratioMax?.maxOrNull()?.takeIf { it > 1.01f }
                if (maxRatio != null) {
                    val stops = ln(maxRatio.toDouble()) / ln(2.0)
                    String.format(java.util.Locale.US, "+%.1f EV", stops)
                } else {
                    null
                }
            } else {
                null
            }
            bitmap.recycle()
            hasGainmap to boostLabel
        }.getOrDefault(false to null)
    }
}
