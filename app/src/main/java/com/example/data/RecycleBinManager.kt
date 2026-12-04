package com.example.data

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.ceil

data class TrashedMediaItem(
    val id: String,
    val displayName: String,
    val originalFolderPath: String,
    val originalUriString: String,
    val originalSource: PhotoSource,
    val mimeType: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMillis: Long,
    val dateTakenMillis: Long?,
    val dateModifiedMillis: Long,
    val trashedAtMillis: Long,
    val stagedFileName: String,
    val stagedUriString: String
) {
    val isVideo: Boolean
        get() = mediaType == MediaType.VIDEO

    val stagedUri: Uri
        get() = Uri.parse(stagedUriString)

    fun remainingRetentionDays(
        nowMillis: Long = System.currentTimeMillis(),
        retentionDays: Int = RecycleBinCodec.DEFAULT_RETENTION_DAYS
    ): Int {
        val elapsedMillis = (nowMillis - trashedAtMillis).coerceAtLeast(0L)
        val totalRetentionMillis = retentionDays.toLong() * RecycleBinCodec.MILLIS_PER_DAY
        val remainingMillis = (totalRetentionMillis - elapsedMillis).coerceAtLeast(0L)
        return ceil(remainingMillis.toDouble() / RecycleBinCodec.MILLIS_PER_DAY.toDouble()).toInt()
    }
}

object RecycleBinCodec {
    const val DEFAULT_RETENTION_DAYS = 30
    const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

    fun encode(items: List<TrashedMediaItem>): String {
        val array = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("displayName", item.displayName)
                put("originalFolderPath", item.originalFolderPath)
                put("originalUriString", item.originalUriString)
                put("originalSource", item.originalSource.name)
                put("mimeType", item.mimeType)
                put("mediaType", item.mediaType.name)
                put("sizeBytes", item.sizeBytes)
                put("width", item.width)
                put("height", item.height)
                put("durationMillis", item.durationMillis)
                if (item.dateTakenMillis != null) {
                    put("dateTakenMillis", item.dateTakenMillis)
                }
                put("dateModifiedMillis", item.dateModifiedMillis)
                put("trashedAtMillis", item.trashedAtMillis)
                put("stagedFileName", item.stagedFileName)
                put("stagedUriString", item.stagedUriString)
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun decode(rawJson: String): List<TrashedMediaItem> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val stagedFileName = obj.optString("stagedFileName")
                    val stagedUriString = obj.optString("stagedUriString")
                    if (id.isBlank() || stagedFileName.isBlank() || stagedUriString.isBlank()) continue

                    val source = runCatching {
                        PhotoSource.valueOf(obj.optString("originalSource"))
                    }.getOrDefault(PhotoSource.MEDIA_STORE_CAMERA)

                    val mediaType = runCatching {
                        MediaType.valueOf(obj.optString("mediaType"))
                    }.getOrDefault(MediaType.PHOTO)

                    val taken = if (obj.has("dateTakenMillis") && !obj.isNull("dateTakenMillis")) {
                        obj.optLong("dateTakenMillis").takeIf { it > 0L }
                    } else {
                        null
                    }

                    add(
                        TrashedMediaItem(
                            id = id,
                            displayName = obj.optString("displayName", "Media"),
                            originalFolderPath = obj.optString("originalFolderPath", CameraFolderScanner.DEFAULT_CAMERA_RELATIVE_PATH),
                            originalUriString = obj.optString("originalUriString"),
                            originalSource = source,
                            mimeType = obj.optString("mimeType", "image/jpeg"),
                            mediaType = mediaType,
                            sizeBytes = obj.optLong("sizeBytes", 0L),
                            width = obj.optInt("width", 0),
                            height = obj.optInt("height", 0),
                            durationMillis = obj.optLong("durationMillis", 0L),
                            dateTakenMillis = taken,
                            dateModifiedMillis = obj.optLong("dateModifiedMillis", 0L),
                            trashedAtMillis = obj.optLong("trashedAtMillis", System.currentTimeMillis()),
                            stagedFileName = stagedFileName,
                            stagedUriString = stagedUriString
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun filterExpired(
        items: List<TrashedMediaItem>,
        nowMillis: Long = System.currentTimeMillis(),
        retentionDays: Int = DEFAULT_RETENTION_DAYS
    ): Pair<List<TrashedMediaItem>, List<TrashedMediaItem>> {
        val cutoffMillis = nowMillis - retentionDays.toLong() * MILLIS_PER_DAY
        val active = mutableListOf<TrashedMediaItem>()
        val expired = mutableListOf<TrashedMediaItem>()
        for (item in items) {
            if (item.trashedAtMillis <= cutoffMillis) {
                expired.add(item)
            } else {
                active.add(item)
            }
        }
        return active to expired
    }
}

data class PendingTrashConsent(
    val originalPhoto: PhotoItem,
    val stagedItem: TrashedMediaItem
)

data class MoveToTrashOutcome(
    val movedItems: List<TrashedMediaItem>,
    val movedOriginalIds: Set<String>,
    val removedImportedUris: Set<String>,
    val removedGooglePhotosUris: Set<String>,
    val failedCount: Int,
    val pendingConsentItems: List<PendingTrashConsent>
) {
    val requiresMediaStoreConsentUris: List<Uri>
        get() = pendingConsentItems.map { it.originalPhoto.uri }
}

data class RestoreFromTrashOutcome(
    val restoredCount: Int,
    val restoredImportedUris: Set<String>,
    val restoredGooglePhotosUris: Set<String>,
    val remainingTrashedItems: List<TrashedMediaItem>,
    val failedCount: Int
)

class RecycleBinManager(private val context: Context) {

    private val indexLock = Any()

    companion object {
        private const val BIN_DIR_NAME = "recycle_bin"
        private const val INDEX_FILE_NAME = "index.json"
        private const val TAG = "RecycleBinManager"
    }

    private fun binDir(): File = File(context.filesDir, BIN_DIR_NAME).apply { mkdirs() }

    private fun indexFile(): File = File(binDir(), INDEX_FILE_NAME)

    suspend fun loadTrashedItems(purgeExpired: Boolean = true): List<TrashedMediaItem> =
        withContext(Dispatchers.IO) {
            synchronized(indexLock) {
                val file = indexFile()
                if (!file.exists()) return@synchronized emptyList()
                val raw = runCatching { file.readText() }.getOrDefault("")
                val decoded = RecycleBinCodec.decode(raw)
                val existingOnly = decoded.filter { File(binDir(), it.stagedFileName).exists() }

                if (purgeExpired) {
                    val (active, expired) = RecycleBinCodec.filterExpired(existingOnly)
                    if (expired.isNotEmpty()) {
                        expired.forEach { runCatching { File(binDir(), it.stagedFileName).delete() } }
                        AppLogger.i(
                            AppLogCategory.MEDIA,
                            TAG,
                            "Auto-purged ${expired.size} expired item(s) older than ${RecycleBinCodec.DEFAULT_RETENTION_DAYS} days"
                        )
                    }
                    if (active.size != decoded.size) {
                        persistIndexLocked(active)
                    }
                    active.sortedByDescending { it.trashedAtMillis }
                } else {
                    if (existingOnly.size != decoded.size) {
                        persistIndexLocked(existingOnly)
                    }
                    existingOnly.sortedByDescending { it.trashedAtMillis }
                }
            }
        }

    suspend fun moveToRecycleBin(photos: List<PhotoItem>): MoveToTrashOutcome =
        withContext(Dispatchers.IO) {
            if (photos.isEmpty()) {
                return@withContext MoveToTrashOutcome(
                    movedItems = emptyList(),
                    movedOriginalIds = emptySet(),
                    removedImportedUris = emptySet(),
                    removedGooglePhotosUris = emptySet(),
                    failedCount = 0,
                    pendingConsentItems = emptyList()
                )
            }

            val resolver = context.contentResolver
            val movedItems = mutableListOf<TrashedMediaItem>()
            val movedOriginalIds = mutableSetOf<String>()
            val removedImportedUris = mutableSetOf<String>()
            val removedGooglePhotosUris = mutableSetOf<String>()
            val pendingConsentItems = mutableListOf<PendingTrashConsent>()
            var failedCount = 0

            for (photo in photos) {
                val staged = stagePhotoCopy(photo)
                if (staged == null) {
                    failedCount++
                    AppLogger.w(AppLogCategory.MEDIA, TAG, "Could not stage copy for Recycle Bin: ${photo.displayName}")
                    continue
                }

                when (photo.source) {
                    PhotoSource.PHOTO_PICKER -> {
                        removedImportedUris.add(photo.id)
                        movedOriginalIds.add(photo.id)
                        movedItems.add(staged)
                        GooglePhotosBridge.deleteMaterializedFileIfOwned(context, photo.id)
                    }

                    PhotoSource.GOOGLE_PHOTOS -> {
                        removedGooglePhotosUris.add(photo.id)
                        movedOriginalIds.add(photo.id)
                        movedItems.add(staged)
                        GooglePhotosBridge.deleteMaterializedFileIfOwned(context, photo.id)
                    }

                    PhotoSource.CAMERA_FOLDER_SAF -> {
                        val deleted = runCatching {
                            DocumentsContract.deleteDocument(resolver, photo.uri)
                        }.getOrDefault(false)
                        if (deleted) {
                            movedOriginalIds.add(photo.id)
                            movedItems.add(staged)
                        } else {
                            deleteStagedFile(staged)
                            failedCount++
                        }
                    }

                    PhotoSource.MEDIA_STORE_CAMERA -> {
                        val directDeleted = try {
                            resolver.delete(photo.uri, null, null) > 0
                        } catch (_: SecurityException) {
                            false
                        }
                        if (directDeleted) {
                            movedOriginalIds.add(photo.id)
                            movedItems.add(staged)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            pendingConsentItems.add(PendingTrashConsent(photo, staged))
                        } else {
                            deleteStagedFile(staged)
                            failedCount++
                        }
                    }
                }
            }

            if (movedItems.isNotEmpty()) {
                synchronized(indexLock) {
                    val current = loadIndexLocked()
                    persistIndexLocked((movedItems + current).distinctBy { it.id })
                }
                AppLogger.i(AppLogCategory.MEDIA, TAG, "Moved ${movedItems.size} item(s) to Recycle Bin")
            }

            MoveToTrashOutcome(
                movedItems = movedItems,
                movedOriginalIds = movedOriginalIds,
                removedImportedUris = removedImportedUris,
                removedGooglePhotosUris = removedGooglePhotosUris,
                failedCount = failedCount,
                pendingConsentItems = pendingConsentItems
            )
        }

    suspend fun commitPendingConsentItems(pendingItems: List<PendingTrashConsent>): List<TrashedMediaItem> =
        withContext(Dispatchers.IO) {
            if (pendingItems.isEmpty()) return@withContext loadTrashedItems(purgeExpired = false)
            val stagedItems = pendingItems.map { it.stagedItem }
            synchronized(indexLock) {
                val current = loadIndexLocked()
                val updated = (stagedItems + current).distinctBy { it.id }
                persistIndexLocked(updated)
                AppLogger.i(
                    AppLogCategory.MEDIA,
                    TAG,
                    "Committed ${stagedItems.size} MediaStore-consented item(s) to Recycle Bin"
                )
                updated.sortedByDescending { it.trashedAtMillis }
            }
        }

    suspend fun discardPendingConsentItems(pendingItems: List<PendingTrashConsent>) =
        withContext(Dispatchers.IO) {
            for (pending in pendingItems) {
                deleteStagedFile(pending.stagedItem)
            }
        }

    suspend fun restoreItems(items: List<TrashedMediaItem>): RestoreFromTrashOutcome =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) {
                return@withContext RestoreFromTrashOutcome(
                    restoredCount = 0,
                    restoredImportedUris = emptySet(),
                    restoredGooglePhotosUris = emptySet(),
                    remainingTrashedItems = loadTrashedItems(purgeExpired = false),
                    failedCount = 0
                )
            }

            val dir = binDir()
            val restoredIds = mutableSetOf<String>()
            val restoredImportedUris = mutableSetOf<String>()
            val restoredGooglePhotosUris = mutableSetOf<String>()
            var failedCount = 0

            for (item in items) {
                val stagedFile = File(dir, item.stagedFileName)
                if (!stagedFile.exists() || stagedFile.length() <= 0L) {
                    failedCount++
                    continue
                }

                when (item.originalSource) {
                    PhotoSource.GOOGLE_PHOTOS -> {
                        val restoredUri = GooglePhotosBridge.materializeLocalFileToCache(
                            context = context,
                            sourceFile = stagedFile,
                            displayName = item.displayName
                        )
                        if (restoredUri != null) {
                            restoredGooglePhotosUris.add(restoredUri)
                            restoredIds.add(item.id)
                            runCatching { stagedFile.delete() }
                        } else {
                            failedCount++
                        }
                    }

                    PhotoSource.PHOTO_PICKER -> {
                        val originalUri = runCatching { Uri.parse(item.originalUriString) }.getOrNull()
                        val stillReadable = originalUri != null &&
                            !originalUri.authority.orEmpty().contains("fileprovider") &&
                            runCatching {
                                context.contentResolver.openInputStream(originalUri)?.use { true } ?: false
                            }.getOrDefault(false)

                        if (stillReadable) {
                            restoredImportedUris.add(originalUri.toString())
                            restoredIds.add(item.id)
                            runCatching { stagedFile.delete() }
                        } else {
                            val restoredUri = GooglePhotosBridge.materializeLocalFileToCache(
                                context = context,
                                sourceFile = stagedFile,
                                displayName = item.displayName
                            )
                            if (restoredUri != null) {
                                restoredImportedUris.add(restoredUri)
                                restoredIds.add(item.id)
                                runCatching { stagedFile.delete() }
                            } else {
                                failedCount++
                            }
                        }
                    }

                    PhotoSource.CAMERA_FOLDER_SAF,
                    PhotoSource.MEDIA_STORE_CAMERA -> {
                        val restoredUri = restoreFileToMediaStore(stagedFile, item)
                        if (restoredUri != null) {
                            restoredIds.add(item.id)
                            runCatching { stagedFile.delete() }
                        } else {
                            failedCount++
                        }
                    }
                }
            }

            val remaining = synchronized(indexLock) {
                val current = loadIndexLocked()
                val next = current.filterNot { it.id in restoredIds }
                persistIndexLocked(next)
                next.sortedByDescending { it.trashedAtMillis }
            }

            AppLogger.i(
                AppLogCategory.MEDIA,
                TAG,
                "Restored ${restoredIds.size} item(s) from Recycle Bin (failed=$failedCount)"
            )

            RestoreFromTrashOutcome(
                restoredCount = restoredIds.size,
                restoredImportedUris = restoredImportedUris,
                restoredGooglePhotosUris = restoredGooglePhotosUris,
                remainingTrashedItems = remaining,
                failedCount = failedCount
            )
        }

    suspend fun deletePermanently(items: List<TrashedMediaItem>): List<TrashedMediaItem> =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) return@withContext loadTrashedItems(purgeExpired = false)
            val idsToDelete = items.mapTo(HashSet()) { it.id }
            for (item in items) {
                deleteStagedFile(item)
            }
            synchronized(indexLock) {
                val current = loadIndexLocked()
                val remaining = current.filterNot { it.id in idsToDelete }
                persistIndexLocked(remaining)
                AppLogger.i(AppLogCategory.MEDIA, TAG, "Permanently deleted ${items.size} item(s) from Recycle Bin")
                remaining.sortedByDescending { it.trashedAtMillis }
            }
        }

    suspend fun emptyRecycleBin(): List<TrashedMediaItem> = withContext(Dispatchers.IO) {
        synchronized(indexLock) {
            val current = loadIndexLocked()
            current.forEach { deleteStagedFile(it) }
            binDir().listFiles()?.forEach { file ->
                if (file.name != INDEX_FILE_NAME) {
                    runCatching { file.delete() }
                }
            }
            persistIndexLocked(emptyList())
            AppLogger.i(AppLogCategory.MEDIA, TAG, "Emptied Recycle Bin (${current.size} item(s))")
            emptyList()
        }
    }

    private fun stagePhotoCopy(photo: PhotoItem): TrashedMediaItem? {
        return runCatching {
            val dir = binDir()
            val safeName = photo.displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { if (photo.isVideo) "video.mp4" else "photo.jpg" }
            val uniqueId = UUID.randomUUID().toString().replace("-", "").take(12)
            val stagedFileName = "${uniqueId}_$safeName"
            val destFile = File(dir, stagedFileName)

            context.contentResolver.openInputStream(photo.uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: return null

            if (!destFile.exists() || destFile.length() <= 0L) {
                runCatching { destFile.delete() }
                return null
            }

            var width = photo.width
            var height = photo.height
            var dateTaken = photo.dateTakenMillis
            var duration = photo.durationMillis

            if (photo.isVideo) {
                if (width <= 0 || height <= 0 || duration <= 0L || dateTaken == null) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(destFile.absolutePath)
                        if (duration <= 0L) {
                            duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                ?.toLongOrNull() ?: 0L
                        }
                        if (width <= 0 || height <= 0) {
                            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                            val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                            if (rawW > 0 && rawH > 0) {
                                width = if (rot == 90 || rot == 270) rawH else rawW
                                height = if (rot == 90 || rot == 270) rawW else rawH
                            }
                        }
                    } catch (_: Throwable) {
                    } finally {
                        runCatching { retriever.release() }
                    }
                }
            } else {
                if (width <= 0 || height <= 0) {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(destFile.absolutePath, opts)
                    if (opts.outWidth > 0 && opts.outHeight > 0) {
                        width = opts.outWidth
                        height = opts.outHeight
                    }
                }
                if (dateTaken == null || dateTaken <= 0L) {
                    dateTaken = readExifDateTakenMillis(destFile)
                }
            }

            val stagedUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destFile
            )

            TrashedMediaItem(
                id = uniqueId,
                displayName = photo.displayName,
                originalFolderPath = photo.folderPath,
                originalUriString = photo.uri.toString(),
                originalSource = photo.source,
                mimeType = photo.mimeType,
                mediaType = photo.mediaType,
                sizeBytes = destFile.length(),
                width = width,
                height = height,
                durationMillis = duration,
                dateTakenMillis = dateTaken,
                dateModifiedMillis = photo.dateModifiedMillis,
                trashedAtMillis = System.currentTimeMillis(),
                stagedFileName = stagedFileName,
                stagedUriString = stagedUri.toString()
            )
        }.onFailure { err ->
            AppLogger.e(AppLogCategory.MEDIA, TAG, "Failed staging file for Recycle Bin", err)
        }.getOrNull()
    }

    private fun restoreFileToMediaStore(stagedFile: File, item: TrashedMediaItem): Uri? {
        val resolver: ContentResolver = context.contentResolver
        val isVideo = item.isVideo
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
        } else {
            if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val targetRelativePath = sanitizeRestoreRelativePath(item.originalFolderPath, isVideo)

        val effectiveName = item.displayName.ifBlank {
            if (isVideo) "restored_video.mp4" else "restored_photo.jpg"
        }
        val expectedMimePrefix = if (isVideo) "video/" else "image/"
        val effectiveMime = item.mimeType.takeIf {
            it.startsWith(expectedMimePrefix, ignoreCase = true)
        } ?: if (isVideo) "video/mp4" else "image/jpeg"

        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, effectiveName)
                put(MediaStore.MediaColumns.MIME_TYPE, effectiveMime)
                val effectiveTaken = item.dateTakenMillis?.takeIf { it > 0L } ?: item.dateModifiedMillis.takeIf { it > 0L }
                if (effectiveTaken != null) {
                    if (isVideo) {
                        put(MediaStore.Video.Media.DATE_TAKEN, effectiveTaken)
                    } else {
                        put(MediaStore.Images.Media.DATE_TAKEN, effectiveTaken)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, targetRelativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val inserted = resolver.insert(collection, values) ?: return@runCatching null
            val wrote = runCatching {
                resolver.openOutputStream(inserted)?.use { out ->
                    stagedFile.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } != null
            }.getOrDefault(false)

            if (wrote) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val finalize = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    runCatching { resolver.update(inserted, finalize, null, null) }
                }
                inserted
            } else {
                runCatching { resolver.delete(inserted, null, null) }
                null
            }
        }.onFailure { err ->
            AppLogger.e(AppLogCategory.MEDIA, TAG, "Failed restoring ${item.displayName} to MediaStore", err)
        }.getOrNull()
    }

    private fun sanitizeRestoreRelativePath(folderPath: String, isVideo: Boolean): String {
        val cleaned = folderPath.trim('/')
        val lower = cleaned.lowercase(Locale.US)
        return when {
            lower == "dcim" || lower.startsWith("dcim/") -> cleaned
            lower == "pictures" || lower.startsWith("pictures/") -> if (isVideo) "${Environment.DIRECTORY_DCIM}/Camera" else cleaned
            lower == "movies" || lower.startsWith("movies/") -> if (isVideo) cleaned else "${Environment.DIRECTORY_DCIM}/Camera"
            else -> "${Environment.DIRECTORY_DCIM}/Camera"
        }
    }

    private fun readExifDateTakenMillis(file: File): Long? {
        return runCatching {
            val exif = ExifInterface(file.absolutePath)
            val raw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?.takeIf { it.isNotBlank() }
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)?.takeIf { it.isNotBlank() }
                ?: return@runCatching null
            SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }.parse(raw.trim())?.time
        }.getOrNull()
    }

    private fun deleteStagedFile(item: TrashedMediaItem) {
        runCatching {
            val f = File(binDir(), item.stagedFileName)
            if (f.exists()) f.delete()
        }
    }

    private fun loadIndexLocked(): List<TrashedMediaItem> {
        val file = indexFile()
        if (!file.exists()) return emptyList()
        val raw = runCatching { file.readText() }.getOrDefault("")
        return RecycleBinCodec.decode(raw)
    }

    private fun persistIndexLocked(items: List<TrashedMediaItem>) {
        runCatching {
            indexFile().writeText(RecycleBinCodec.encode(items))
        }
    }
}
