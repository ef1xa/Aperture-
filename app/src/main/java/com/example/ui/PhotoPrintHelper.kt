package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.example.data.HdrImageUtils
import com.example.data.PhotoItem
import com.example.editor.OfflinePhotoEditorEngine
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.FileOutputStream
import kotlin.math.min

data class PrintImageLayout(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
)

object PhotoPrintMath {
    /**
     * Suggests landscape paper when the photo is wider than tall, portrait otherwise.
     */
    fun shouldPreferLandscape(imageWidth: Int, imageHeight: Int): Boolean {
        if (imageWidth <= 0 || imageHeight <= 0) return false
        return imageWidth > imageHeight
    }

    /**
     * Computes a centered aspect-fit rectangle inside the printable content bounds.
     */
    fun computeCenteredFitRect(
        imageWidth: Float,
        imageHeight: Float,
        contentLeft: Float,
        contentTop: Float,
        contentWidth: Float,
        contentHeight: Float
    ): PrintImageLayout {
        if (imageWidth <= 0f || imageHeight <= 0f || contentWidth <= 0f || contentHeight <= 0f) {
            return PrintImageLayout(contentLeft, contentTop, 0f, 0f)
        }
        val scale = min(contentWidth / imageWidth, contentHeight / imageHeight)
        val drawW = imageWidth * scale
        val drawH = imageHeight * scale
        val left = contentLeft + (contentWidth - drawW) * 0.5f
        val top = contentTop + (contentHeight - drawH) * 0.5f
        return PrintImageLayout(left = left, top = top, width = drawW, height = drawH)
    }
}

/**
 * Native Android photo printing via [PrintManager] and [PrintedPdfDocument].
 * Automatically respects EXIF orientation and suggests portrait/landscape media size
 * matching the photo's natural aspect ratio.
 */
object PhotoPrintHelper {

    private const val PRINT_MAX_EDGE_PX = 2480

    fun printPhoto(context: Context, photo: PhotoItem): Boolean {
        if (photo.isVideo) return false
        val hostContext = HdrImageUtils.findActivity(context) ?: context
        val printManager = hostContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return false

        val jobName = photo.displayName.substringBeforeLast('.').ifBlank { "Aperture Photo" }
        val preferLandscape = PhotoPrintMath.shouldPreferLandscape(photo.width, photo.height)
        val mediaSize = if (preferLandscape) {
            PrintAttributes.MediaSize.UNKNOWN_LANDSCAPE
        } else {
            PrintAttributes.MediaSize.UNKNOWN_PORTRAIT
        }

        val attributes = PrintAttributes.Builder()
            .setMediaSize(mediaSize)
            .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()

        return runCatching {
            val adapter = PhotoPrintDocumentAdapter(
                context = hostContext.applicationContext,
                photoUri = photo.uri,
                jobName = jobName
            )
            printManager.print("Aperture - $jobName", adapter, attributes)
            AppLogger.i(AppLogCategory.MEDIA, "PhotoPrintHelper", "Launched print job for ${photo.displayName}")
            true
        }.onFailure { err ->
            AppLogger.e(AppLogCategory.MEDIA, "PhotoPrintHelper", "Failed to start print job", err)
        }.getOrDefault(false)
    }

    private class PhotoPrintDocumentAdapter(
        private val context: Context,
        private val photoUri: Uri,
        private val jobName: String
    ) : PrintDocumentAdapter() {

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var currentAttributes: PrintAttributes? = null
        private var cachedBitmap: Bitmap? = null
        private var activeJob: Job? = null

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            activeJob?.cancel()
            currentAttributes = newAttributes

            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }

            cancellationSignal?.setOnCancelListener {
                activeJob?.cancel()
            }

            val existing = cachedBitmap
            if (existing != null && !existing.isRecycled) {
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                    .setPageCount(1)
                    .build()
                val changed = oldAttributes != newAttributes
                callback.onLayoutFinished(info, changed)
                return
            }

            activeJob = scope.launch {
                val decoded = OfflinePhotoEditorEngine.decodeBaseBitmap(
                    context = context,
                    uri = photoUri,
                    maxEdgePx = PRINT_MAX_EDGE_PX
                )
                if (cancellationSignal?.isCanceled == true) {
                    if (decoded != null && !decoded.isRecycled) decoded.recycle()
                    callback.onLayoutCancelled()
                    return@launch
                }
                if (decoded == null) {
                    callback.onLayoutFailed("Unable to load photo for printing.")
                    return@launch
                }
                cachedBitmap = decoded
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            activeJob?.cancel()
            val attrs = currentAttributes
            val bitmap = cachedBitmap
            if (attrs == null || bitmap == null || bitmap.isRecycled) {
                callback.onWriteFailed("Photo is no longer available for printing.")
                return
            }

            if (cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
            }

            cancellationSignal?.setOnCancelListener {
                activeJob?.cancel()
            }

            activeJob = scope.launch {
                val pdfDocument = PrintedPdfDocument(context, attrs)
                try {
                    val page: PdfDocument.Page = pdfDocument.startPage(0)
                    val canvas: Canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    val contentRect = page.info.contentRect
                    val layout = PhotoPrintMath.computeCenteredFitRect(
                        imageWidth = bitmap.width.toFloat(),
                        imageHeight = bitmap.height.toFloat(),
                        contentLeft = contentRect.left.toFloat(),
                        contentTop = contentRect.top.toFloat(),
                        contentWidth = contentRect.width().toFloat(),
                        contentHeight = contentRect.height().toFloat()
                    )

                    val srcRect = RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())
                    val dstRect = RectF(
                        layout.left,
                        layout.top,
                        layout.left + layout.width,
                        layout.top + layout.height
                    )
                    val matrix = Matrix().apply {
                        setRectToRect(srcRect, dstRect, Matrix.ScaleToFit.CENTER)
                    }
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
                    canvas.drawBitmap(bitmap, matrix, paint)
                    pdfDocument.finishPage(page)

                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return@launch
                    }

                    FileOutputStream(destination.fileDescriptor).use { out ->
                        pdfDocument.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (t: Throwable) {
                    AppLogger.e(AppLogCategory.MEDIA, "PhotoPrintHelper", "Error writing print PDF", t)
                    callback.onWriteFailed(t.message ?: "Failed to render printable photo.")
                } finally {
                    pdfDocument.close()
                }
            }
        }

        override fun onFinish() {
            activeJob?.cancel()
            cachedBitmap?.let { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
            cachedBitmap = null
        }
    }
}
