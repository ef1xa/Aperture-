package com.example.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.provider.MediaStore
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.decode.VideoFrameDecoder
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.Options
import coil.request.videoFrameMillis
import coil.request.videoFrameOption
import coil.request.videoFramePercent
import coil.size.pxOrElse
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okio.buffer
import okio.source
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

/**
 * Thumbnail sizing tiers tuned so high-density (Year) grids decode tiny, fast bitmaps
 * while keeping bidirectional cross-tier memory cache placeholders to avoid blank flashes
 * when zooming between 1 Day and 1 Year.
 */
enum class ThumbnailTier(
    val targetPx: Int,
    val keySuffix: String
) {
    MICRO(targetPx = 160, keySuffix = "_micro"),
    GRID(targetPx = 320, keySuffix = "_grid"),
    LARGE(targetPx = 960, keySuffix = "_lg");

    companion object {
        fun forColumns(columns: Int): ThumbnailTier = when {
            columns <= 1 -> LARGE
            columns <= 5 -> GRID
            else -> MICRO
        }
    }
}

/**
 * Applies safe Coil video frame decoding options whenever a thumbnail request targets a video,
 * ensuring restored Google Photos / FileProvider / SAF videos decode cleanly even when MIME
 * sniffing is ambiguous or MediaProvider has no cached thumbnail yet.
 */
fun ImageRequest.Builder.applyVideoThumbnailOptions(
    isVideo: Boolean,
    durationMillis: Long = 0L
): ImageRequest.Builder {
    if (!isVideo) return this
    decoderFactory(VideoFrameDecoder.Factory())
    allowHardware(false)
    videoFrameOption(MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
    if (durationMillis > 0L) {
        videoFrameMillis(VideoThumbnailUtils.chooseFrameTimeUs(durationMillis) / 1000L)
    } else {
        videoFramePercent(0.1)
    }
    return this
}

object VideoThumbnailUtils {
    private val VIDEO_EXTENSIONS = listOf(
        ".mp4", ".mov", ".mkv", ".webm", ".3gp", ".m4v", ".avi", ".ts", ".mts", ".wmv", ".flv"
    )

    /**
     * Picks a representative frame timestamp in microseconds that avoids fade-in-from-black
     * opening frames while staying near the start of the clip for fast keyframe seeking.
     */
    fun chooseFrameTimeUs(durationMillis: Long): Long {
        if (durationMillis <= 0L) return 0L
        return if (durationMillis <= 4_000L) {
            (durationMillis * 250L).coerceAtLeast(0L)
        } else {
            1_000_000L
        }
    }

    /**
     * Ordered list of fallback timestamps (microseconds) to try if a video frame cannot be
     * decoded or appears completely black at the primary timestamp.
     */
    fun chooseFallbackFrameTimesUs(durationMillis: Long): List<Long> {
        if (durationMillis <= 0L) {
            return listOf(1_000_000L, 0L)
        }
        val primary = chooseFrameTimeUs(durationMillis)
        val midpoint = (durationMillis * 500L)
            .coerceAtMost((durationMillis * 1_000L - 100_000L).coerceAtLeast(0L))
            .coerceAtLeast(0L)
        return listOf(primary, midpoint, 0L).distinct()
    }

    fun isVideoUriString(uriString: String): Boolean {
        val clean = uriString.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        if (clean.contains("/video/")) return true
        return VIDEO_EXTENSIONS.any { ext -> clean.endsWith(ext) }
    }

    fun isVideoUri(resolver: ContentResolver, uri: Uri): Boolean {
        if (isVideoUriString(uri.toString())) return true
        val mime = runCatching { resolver.getType(uri) }.getOrNull()
        return mime?.startsWith("video/", ignoreCase = true) == true
    }

    /**
     * Cheap 4x4 grid brightness check to detect solid-black placeholder frames (for example
     * fade-in frames cached at 0ms by MediaProvider). Skips hardware bitmaps safely.
     */
    fun isLikelySolidBlack(bitmap: Bitmap): Boolean {
        if (bitmap.isRecycled || bitmap.width < 4 || bitmap.height < 4) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            return false
        }
        return runCatching {
            val w = bitmap.width
            val h = bitmap.height
            for (yi in 0 until 4) {
                val y = ((h - 1) * (yi * 2 + 1)) / 8
                for (xi in 0 until 4) {
                    val x = ((w - 1) * (xi * 2 + 1)) / 8
                    val pixel = bitmap.getPixel(x, y)
                    val a = Color.alpha(pixel)
                    val r = Color.red(pixel)
                    val g = Color.green(pixel)
                    val b = Color.blue(pixel)
                    if (a < 200 || r > 10 || g > 10 || b > 10) {
                        return@runCatching false
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Extracts a scaled video thumbnail frame via [MediaMetadataRetriever]. Tries both
     * [MediaMetadataRetriever.setDataSource] with the [Uri] and a read-only [FileDescriptor]
     * fallback (which succeeds on many scoped-storage / restored Google Photos URIs).
     */
    fun extractVideoFrame(
        context: Context,
        uri: Uri,
        reqWidth: Int,
        reqHeight: Int,
        durationHintMs: Long = 0L
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val dataSourceReady = try {
                retriever.setDataSource(context, uri)
                true
            } catch (_: Throwable) {
                try {
                    val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    if (pfd != null) {
                        pfd.use {
                            retriever.setDataSource(it.fileDescriptor)
                        }
                        true
                    } else {
                        false
                    }
                } catch (_: Throwable) {
                    false
                }
            }
            if (!dataSourceReady) return null

            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
                ?: durationHintMs

            val candidateTimesUs = chooseFallbackFrameTimesUs(durationMs)
            var fallbackDarkFrame: Bitmap? = null

            // Fast pass: nearest sync keyframes
            for (timeUs in candidateTimesUs) {
                val frame = retrieveScaledFrame(
                    retriever = retriever,
                    timeUs = timeUs,
                    option = MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    reqWidth = reqWidth,
                    reqHeight = reqHeight
                ) ?: continue
                if (!isLikelySolidBlack(frame)) {
                    if (fallbackDarkFrame != null && fallbackDarkFrame !== frame && !fallbackDarkFrame.isRecycled) {
                        fallbackDarkFrame.recycle()
                    }
                    return frame
                }
                if (fallbackDarkFrame == null) {
                    fallbackDarkFrame = frame
                } else if (fallbackDarkFrame !== frame && !frame.isRecycled) {
                    frame.recycle()
                }
            }

            // Fallback pass: exact decode if sync keyframes were unavailable or all black
            for (timeUs in listOf(chooseFrameTimeUs(durationMs), 0L).distinct()) {
                val frame = retrieveScaledFrame(
                    retriever = retriever,
                    timeUs = timeUs,
                    option = MediaMetadataRetriever.OPTION_CLOSEST,
                    reqWidth = reqWidth,
                    reqHeight = reqHeight
                ) ?: continue
                if (!isLikelySolidBlack(frame)) {
                    if (fallbackDarkFrame != null && fallbackDarkFrame !== frame && !fallbackDarkFrame.isRecycled) {
                        fallbackDarkFrame.recycle()
                    }
                    return frame
                }
                if (fallbackDarkFrame == null) {
                    fallbackDarkFrame = frame
                } else if (fallbackDarkFrame !== frame && !frame.isRecycled) {
                    frame.recycle()
                }
            }

            fallbackDarkFrame
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun retrieveScaledFrame(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        option: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Bitmap? {
        val safeW = reqWidth.coerceAtLeast(1)
        val safeH = reqHeight.coerceAtLeast(1)
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching { retriever.getScaledFrameAtTime(timeUs, option, safeW, safeH) }.getOrNull()
        } else {
            null
        } ?: runCatching {
            val raw = retriever.getFrameAtTime(timeUs, option) ?: return@runCatching null
            scaleDownIfNeeded(raw, maxOf(safeW, safeH))
        }.getOrNull()
        return if (bitmap != null && !bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
            bitmap
        } else {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxDim || maxDim <= 0) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap && !bitmap.isRecycled) {
            bitmap.recycle()
        }
        return scaled
    }
}

object GridThumbnailRequests {
    fun cacheKey(photoId: String, tier: ThumbnailTier): String = "$photoId${tier.keySuffix}"

    fun placeholderCacheKey(photoId: String, tier: ThumbnailTier): String = when (tier) {
        // When zooming out from Day/Month to Year, immediately show the already-cached grid tile.
        ThumbnailTier.MICRO -> cacheKey(photoId, ThumbnailTier.GRID)
        // When zooming in from Year to Day/Month, immediately show the already-cached micro tile.
        ThumbnailTier.GRID -> cacheKey(photoId, ThumbnailTier.MICRO)
        // When zooming in to 1-column Day hero, immediately show the already-cached grid tile.
        ThumbnailTier.LARGE -> cacheKey(photoId, ThumbnailTier.GRID)
    }

    fun buildTileRequest(
        context: Context,
        photo: PhotoItem,
        columns: Int
    ): ImageRequest {
        val tier = ThumbnailTier.forColumns(columns)
        return buildTierRequest(context = context, photo = photo, tier = tier)
    }

    fun buildTierRequest(
        context: Context,
        photo: PhotoItem,
        tier: ThumbnailTier
    ): ImageRequest {
        return ImageRequest.Builder(context)
            .data(photo.uri)
            .memoryCacheKey(cacheKey(photo.id, tier))
            .placeholderMemoryCacheKey(placeholderCacheKey(photo.id, tier))
            .diskCacheKey(cacheKey(photo.id, tier))
            .size(tier.targetPx)
            .allowRgb565(true)
            .allowHardware(!photo.isVideo)
            .crossfade(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .applyVideoThumbnailOptions(
                isVideo = photo.isVideo,
                durationMillis = photo.durationMillis
            )
            .build()
    }

    /**
     * Enqueues lightweight thumbnail pre-decoding into Coil's memory cache for photos
     * immediately surrounding the visible viewport so scrolling and zooming out to Year
     * view render without decode lag.
     */
    fun prefetchWindow(
        context: Context,
        photos: List<PhotoItem>,
        startIndex: Int,
        endIndexInclusive: Int,
        tier: ThumbnailTier
    ) {
        if (photos.isEmpty()) return
        val loader = context.imageLoader
        val memoryCache = loader.memoryCache
        val safeStart = startIndex.coerceIn(0, photos.lastIndex)
        val safeEnd = endIndexInclusive.coerceIn(safeStart, photos.lastIndex)

        for (i in safeStart..safeEnd) {
            val photo = photos[i]
            val key = cacheKey(photo.id, tier)
            if (memoryCache?.get(coil.memory.MemoryCache.Key(key)) != null) continue
            loader.enqueue(buildTierRequest(context, photo, tier))
        }
    }
}

/**
 * High-speed Coil Fetcher using Android 10+ [ContentResolver.loadThumbnail] for MediaStore
 * photo and video grid thumbnails. When MediaProvider lacks a cached thumbnail (common for
 * videos restored from Google Photos, Recycle Bin, or Locked Folder) or returns a solid-black
 * opening frame, it falls back directly inside this fetcher to [MediaMetadataRetriever] for
 * videos or [SourceResult] for images instead of returning `null` (which aborts Coil).
 */
class MediaStoreThumbnailFetcher(
    private val context: Context,
    private val uri: Uri,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val ctx = currentCoroutineContext()
        ctx.ensureActive()

        val reqWidth = options.size.width.pxOrElse { DEFAULT_THUMB_PX }.coerceIn(MIN_THUMB_PX, MAX_FAST_THUMBNAIL_PX)
        val reqHeight = options.size.height.pxOrElse { DEFAULT_THUMB_PX }.coerceIn(MIN_THUMB_PX, MAX_FAST_THUMBNAIL_PX)
        val signal = CancellationSignal()
        val completionHandle = ctx[Job]?.invokeOnCompletion { cause ->
            if (cause != null) {
                signal.cancel()
            }
        }

        val isVideo = VideoThumbnailUtils.isVideoUri(context.contentResolver, uri)

        val fastBitmap = try {
            val bitmap = context.contentResolver.loadThumbnail(
                uri,
                Size(reqWidth, reqHeight),
                signal
            )
            ctx.ensureActive()
            if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
                null
            } else {
                bitmap
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            completionHandle?.dispose()
        }

        ctx.ensureActive()

        if (fastBitmap != null && (!isVideo || !VideoThumbnailUtils.isLikelySolidBlack(fastBitmap))) {
            return DrawableResult(
                drawable = BitmapDrawable(context.resources, fastBitmap),
                isSampled = true,
                dataSource = DataSource.DISK
            )
        }

        if (isVideo) {
            val extracted = VideoThumbnailUtils.extractVideoFrame(
                context = context,
                uri = uri,
                reqWidth = reqWidth,
                reqHeight = reqHeight
            )
            ctx.ensureActive()
            val resolved = extracted ?: fastBitmap
            if (extracted != null && fastBitmap != null && fastBitmap !== extracted && !fastBitmap.isRecycled) {
                fastBitmap.recycle()
            }
            if (resolved != null && !resolved.isRecycled && resolved.width > 0 && resolved.height > 0) {
                return DrawableResult(
                    drawable = BitmapDrawable(context.resources, resolved),
                    isSampled = true,
                    dataSource = DataSource.DISK
                )
            }
            AppLogger.w(
                AppLogCategory.APP,
                "MediaStoreThumbnailFetcher",
                "Video thumbnail extraction failed after fallback"
            )
            throw IOException("Unable to load video thumbnail")
        }

        if (fastBitmap != null) {
            return DrawableResult(
                drawable = BitmapDrawable(context.resources, fastBitmap),
                isSampled = true,
                dataSource = DataSource.DISK
            )
        }

        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open MediaStore image stream")
        val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        return SourceResult(
            source = ImageSource(
                source = stream.source().buffer(),
                context = context
            ),
            mimeType = mimeType,
            dataSource = DataSource.DISK
        )
    }

    class Factory(private val appContext: Context) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
            if (data.scheme != ContentResolver.SCHEME_CONTENT) return null
            if (data.authority != MediaStore.AUTHORITY) return null

            val widthPx = options.size.width.pxOrElse { Int.MAX_VALUE }
            val heightPx = options.size.height.pxOrElse { Int.MAX_VALUE }
            val maxDim = maxOf(widthPx, heightPx)
            if (maxDim > MAX_FAST_THUMBNAIL_PX) return null

            return MediaStoreThumbnailFetcher(
                context = appContext,
                uri = data,
                options = options
            )
        }
    }

    companion object {
        const val MIN_THUMB_PX = 96
        const val DEFAULT_THUMB_PX = 256
        const val MAX_FAST_THUMBNAIL_PX = 512
    }
}

