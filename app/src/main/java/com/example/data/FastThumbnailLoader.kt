package com.example.data

import android.content.ContentResolver
import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.provider.MediaStore
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.Options
import coil.size.pxOrElse
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
            .allowHardware(true)
            .crossfade(false)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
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
 * photo and video grid thumbnails. Leverages Android's MediaProvider thumbnail cache and
 * embedded EXIF thumbnails instead of CPU-decoding full 12MP-50MP camera originals or running
 * MediaMetadataRetriever on every visible video tile.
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

        return try {
            val bitmap = context.contentResolver.loadThumbnail(
                uri,
                Size(reqWidth, reqHeight),
                signal
            )
            ctx.ensureActive()
            if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
                null
            } else {
                DrawableResult(
                    drawable = BitmapDrawable(context.resources, bitmap),
                    isSampled = true,
                    dataSource = DataSource.DISK
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Fall through cleanly to Coil's standard ContentUriFetcher / VideoFrameDecoder
            null
        } finally {
            completionHandle?.dispose()
        }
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
