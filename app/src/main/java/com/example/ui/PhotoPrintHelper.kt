package com.example.ui

import android.content.Context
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
import android.widget.Toast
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
     * Suggests landscape paper for a batch when strictly more than half of valid photos are landscape.
     */
    fun shouldPreferLandscapeForBatch(dimensions: List<Pair<Int, Int>>): Boolean {
        var validCount = 0
        var landscapeCount = 0
        for ((w, h) in dimensions) {
            if (w > 0 && h > 0) {
                validCount++
                if (w > h) landscapeCount++
            }
        }
        if (validCount == 0) return false
        return landscapeCount > validCount / 2
    }

    /**
     * Builds a clean Android print job title for single or multi-photo jobs.
     */
    fun buildPrintJobName(displayNames: List<String>): String {
        if (displayNames.isEmpty()) return "Aperture Photos"
        if (displayNames.size == 1) {
            val base = displayNames.first().substringBeforeLast('.').ifBlank { "Photo" }
            return "Aperture - $base"
        }
        return "Aperture - ${displayNames.size} photos"
    }

    /**
     * Picks an adaptive decode edge cap based on batch size so multi-page PDF generation
     * remains crisp while staying fast and memory-safe on mobile devices.
     */
    fun maxEdgePxForBatch(photoCount: Int): Int = when {
        photoCount <= 1 -> 2480
        photoCount <= 8 -> 2048
        photoCount <= 20 -> 1600
        else -> 1280
    }

    /**
     * Expands, clamps, deduplicates, and sorts 0-based page ranges into concrete page indices.
     */
    fun resolveRequestedPageIndices(ranges: List<IntRange>, totalPages: Int): List<Int> {
        if (totalPages <= 0 || ranges.isEmpty()) return emptyList()
        val lastValid = totalPages - 1
        val indices = LinkedHashSet<Int>()
        for (range in ranges) {
            if (range.isEmpty()) continue
            val start = range.first.coerceAtLeast(0)
            val end = range.last.coerceAtMost(lastValid)
            if (start <= end) {
                for (i in start..end) {
                    indices.add(i)
                }
            }
        }
        return indices.sorted()
    }

    /**
     * Compacts a sorted list of 0-based page indices into minimal contiguous [IntRange] spans.
     */
    fun compactPageRanges(pageIndices: List<Int>): List<IntRange> {
        if (pageIndices.isEmpty()) return emptyList()
        val sorted = pageIndices.distinct().sorted()
        val result = ArrayList<IntRange>()
        var rangeStart = sorted.first()
        var rangeEnd = rangeStart
        for (i in 1 until sorted.size) {
            val current = sorted[i]
            if (current == rangeEnd + 1) {
                rangeEnd = current
            } else {
                result.add(rangeStart..rangeEnd)
                rangeStart = current
                rangeEnd = current
            }
        }
        result.add(rangeStart..rangeEnd)
        return result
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
 * Supports both single-photo and multi-photo print jobs (1 photo per PDF page),
 * respects EXIF orientation, honors Print Preview page-range selection, and recycles
 * each decoded bitmap immediately after rendering its page to keep memory usage flat.
 */
object PhotoPrintHelper {

    fun printPhoto(context: Context, photo: PhotoItem): Boolean {
        return printPhotos(context, listOf(photo))
    }

    fun printPhotos(context: Context, photos: List<PhotoItem>): Boolean {
        val printablePhotos = photos.filter { !it.isVideo }
        if (printablePhotos.isEmpty()) {
            Toast.makeText(context, "No printable photos selected", Toast.LENGTH_SHORT).show()
            return false
        }
        val skippedVideos = photos.size - printablePhotos.size
        if (skippedVideos > 0) {
            val photoWord = if (printablePhotos.size == 1) "photo" else "photos"
            val videoWord = if (skippedVideos == 1) "video" else "videos"
            Toast.makeText(
                context,
                "Printing ${printablePhotos.size} $photoWord ($skippedVideos $videoWord skipped)",
                Toast.LENGTH_SHORT
            ).show()
        }

        val hostContext = HdrImageUtils.findActivity(context) ?: context
        val printManager = hostContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return false

        val jobTitle = PhotoPrintMath.buildPrintJobName(printablePhotos.map { it.displayName })
        val pdfFileName = if (printablePhotos.size == 1) {
            printablePhotos.first().displayName.substringBeforeLast('.').ifBlank { "Aperture_Photo" }
        } else {
            "Aperture_${printablePhotos.size}_Photos"
        }

        val preferLandscape = PhotoPrintMath.shouldPreferLandscapeForBatch(
            printablePhotos.map { it.width to it.height }
        )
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
            val adapter = MultiPhotoPrintDocumentAdapter(
                context = hostContext.applicationContext,
                photoUris = printablePhotos.map { it.uri },
                documentName = pdfFileName
            )
            printManager.print(jobTitle, adapter, attributes)
            AppLogger.i(
                AppLogCategory.MEDIA,
                "PhotoPrintHelper",
                "Launched print job '$jobTitle' (${printablePhotos.size} page(s))"
            )
            true
        }.onFailure { err ->
            AppLogger.e(AppLogCategory.MEDIA, "PhotoPrintHelper", "Failed to start print job", err)
        }.getOrDefault(false)
    }

    private class MultiPhotoPrintDocumentAdapter(
        private val context: Context,
        private val photoUris: List<Uri>,
        private val documentName: String
    ) : PrintDocumentAdapter() {

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private var currentAttributes: PrintAttributes? = null
        private var hasLaidOut: Boolean = false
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

            if (photoUris.isEmpty()) {
                callback.onLayoutFailed("No photos available for printing.")
                return
            }

            val info = PrintDocumentInfo.Builder("$documentName.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                .setPageCount(photoUris.size)
                .build()
            val changed = !hasLaidOut || oldAttributes != newAttributes
            hasLaidOut = true
            callback.onLayoutFinished(info, changed)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            activeJob?.cancel()
            val attrs = currentAttributes
            if (attrs == null || photoUris.isEmpty()) {
                callback.onWriteFailed("Photos are no longer available for printing.")
                return
            }

            if (cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
            }

            cancellationSignal?.setOnCancelListener {
                activeJob?.cancel()
            }

            val requestedIndices = PhotoPrintMath.resolveRequestedPageIndices(
                ranges = pages.map { it.start..it.end },
                totalPages = photoUris.size
            )
            if (requestedIndices.isEmpty()) {
                callback.onWriteFinished(emptyArray())
                return
            }

            val maxEdgePx = PhotoPrintMath.maxEdgePxForBatch(requestedIndices.size)

            activeJob = scope.launch {
                val pdfDocument = PrintedPdfDocument(context, attrs)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
                val writtenIndices = ArrayList<Int>(requestedIndices.size)

                try {
                    for (pageIndex in requestedIndices) {
                        if (cancellationSignal?.isCanceled == true) {
                            callback.onWriteCancelled()
                            return@launch
                        }

                        val uri = photoUris[pageIndex]
                        val bitmap = OfflinePhotoEditorEngine.decodeBaseBitmap(
                            context = context,
                            uri = uri,
                            maxEdgePx = maxEdgePx
                        )

                        if (cancellationSignal?.isCanceled == true) {
                            if (bitmap != null && !bitmap.isRecycled) bitmap.recycle()
                            callback.onWriteCancelled()
                            return@launch
                        }

                        if (bitmap == null) {
                            AppLogger.w(
                                AppLogCategory.MEDIA,
                                "PhotoPrintHelper",
                                "Skipped unreadable photo at print page $pageIndex ($uri)"
                            )
                            continue
                        }

                        try {
                            val page: PdfDocument.Page = pdfDocument.startPage(pageIndex)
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
                            canvas.drawBitmap(bitmap, matrix, paint)
                            pdfDocument.finishPage(page)
                            writtenIndices.add(pageIndex)
                        } finally {
                            if (!bitmap.isRecycled) {
                                bitmap.recycle()
                            }
                        }
                    }

                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return@launch
                    }

                    if (writtenIndices.isEmpty()) {
                        callback.onWriteFailed("Unable to load selected photos for printing.")
                        return@launch
                    }

                    FileOutputStream(destination.fileDescriptor).use { out ->
                        pdfDocument.writeTo(out)
                    }

                    val finishedRanges = if (writtenIndices.size == photoUris.size) {
                        arrayOf(PageRange.ALL_PAGES)
                    } else {
                        PhotoPrintMath.compactPageRanges(writtenIndices)
                            .map { PageRange(it.first, it.last) }
                            .toTypedArray()
                    }
                    callback.onWriteFinished(finishedRanges)
                } catch (t: Throwable) {
                    AppLogger.e(AppLogCategory.MEDIA, "PhotoPrintHelper", "Error writing print PDF", t)
                    callback.onWriteFailed(t.message ?: "Failed to render printable photos.")
                } finally {
                    pdfDocument.close()
                }
            }
        }

        override fun onFinish() {
            activeJob?.cancel()
            activeJob = null
        }
    }
}
