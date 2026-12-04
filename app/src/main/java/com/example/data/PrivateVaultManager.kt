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
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class PrivateVaultItem(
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
    val lockedAtMillis: Long,
    val vaultFileName: String,
    val vaultUriString: String
) {
    val isVideo: Boolean
        get() = mediaType == MediaType.VIDEO

    val vaultUri: Uri
        get() = Uri.parse(vaultUriString)

    fun toViewerPhotoItem(): PhotoItem = PhotoItem(
        id = vaultUriString,
        uri = vaultUri,
        displayName = displayName,
        folderPath = PrivateVaultManager.VAULT_FOLDER_LABEL,
        folderName = PrivateVaultManager.VAULT_FOLDER_LABEL,
        sizeBytes = sizeBytes,
        dateModifiedMillis = dateModifiedMillis,
        dateTakenMillis = dateTakenMillis,
        mimeType = mimeType,
        width = width,
        height = height,
        mediaType = mediaType,
        durationMillis = durationMillis,
        source = PhotoSource.MEDIA_STORE_CAMERA
    )
}

object PrivateVaultCodec {
    fun encode(items: List<PrivateVaultItem>): String {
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
                put("lockedAtMillis", item.lockedAtMillis)
                put("vaultFileName", item.vaultFileName)
                put("vaultUriString", item.vaultUriString)
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun decode(rawJson: String): List<PrivateVaultItem> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val vaultFileName = obj.optString("vaultFileName")
                    val vaultUriString = obj.optString("vaultUriString")
                    if (id.isBlank() || vaultFileName.isBlank() || vaultUriString.isBlank()) continue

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
                        PrivateVaultItem(
                            id = id,
                            displayName = obj.optString("displayName", "Private Media"),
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
                            lockedAtMillis = obj.optLong("lockedAtMillis", System.currentTimeMillis()),
                            vaultFileName = vaultFileName,
                            vaultUriString = vaultUriString
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

data class PendingVaultConsent(
    val originalPhoto: PhotoItem,
    val vaultItem: PrivateVaultItem
)

data class MoveToVaultOutcome(
    val movedItems: List<PrivateVaultItem>,
    val movedOriginalIds: Set<String>,
    val removedImportedUris: Set<String>,
    val removedGooglePhotosUris: Set<String>,
    val failedCount: Int,
    val pendingConsentItems: List<PendingVaultConsent>
) {
    val requiresMediaStoreConsentUris: List<Uri>
        get() = pendingConsentItems.map { it.originalPhoto.uri }
}

data class RestoreFromVaultOutcome(
    val restoredCount: Int,
    val restoredImportedUris: Set<String>,
    val restoredGooglePhotosUris: Set<String>,
    val remainingVaultItems: List<PrivateVaultItem>,
    val failedCount: Int
)

object VaultPinCrypto {
    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$saltHex:$pin".toByteArray(Charsets.UTF_8)
        val hashed = digest.digest(input)
        return hashed.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, saltHex: String, expectedHash: String): Boolean {
        if (pin.isBlank() || saltHex.isBlank() || expectedHash.isBlank()) return false
        val actual = hashPin(pin, saltHex)
        return MessageDigest.isEqual(actual.toByteArray(Charsets.UTF_8), expectedHash.toByteArray(Charsets.UTF_8))
    }
}

class PrivateVaultManager(private val context: Context) {

    private val indexLock = Any()

    companion object {
        const val VAULT_FOLDER_LABEL = "Locked Folder"
        private const val VAULT_DIR_NAME = "private_vault"
        private const val INDEX_FILE_NAME = "index.json"
        private const val NO_MEDIA_FILE_NAME = ".nomedia"
        private const val TAG = "PrivateVaultManager"
    }

    private fun vaultDir(): File {
        val dir = File(context.filesDir, VAULT_DIR_NAME).apply { mkdirs() }
        val noMedia = File(dir, NO_MEDIA_FILE_NAME)
        if (!noMedia.exists()) {
            runCatching { noMedia.createNewFile() }
        }
        return dir
    }

    private fun indexFile(): File = File(vaultDir(), INDEX_FILE_NAME)

    suspend fun loadVaultItems(): List<PrivateVaultItem> = withContext(Dispatchers.IO) {
        synchronized(indexLock) {
            val file = indexFile()
            if (!file.exists()) return@synchronized emptyList()
            val raw = runCatching { file.readText() }.getOrDefault("")
            val decoded = PrivateVaultCodec.decode(raw)
            val existingOnly = decoded.filter { File(vaultDir(), it.vaultFileName).exists() }
            if (existingOnly.size != decoded.size) {
                persistIndexLocked(existingOnly)
            }
            existingOnly.sortedByDescending { it.lockedAtMillis }
        }
    }

    suspend fun moveToVault(photos: List<PhotoItem>, deleteOriginal: Boolean = true): MoveToVaultOutcome =
        withContext(Dispatchers.IO) {
            if (photos.isEmpty()) {
                return@withContext MoveToVaultOutcome(
                    movedItems = emptyList(),
                    movedOriginalIds = emptySet(),
                    removedImportedUris = emptySet(),
                    removedGooglePhotosUris = emptySet(),
                    failedCount = 0,
                    pendingConsentItems = emptyList()
                )
            }

            val resolver = context.contentResolver
            val movedItems = mutableListOf<PrivateVaultItem>()
            val movedOriginalIds = mutableSetOf<String>()
            val removedImportedUris = mutableSetOf<String>()
            val removedGooglePhotosUris = mutableSetOf<String>()
            val pendingConsentItems = mutableListOf<PendingVaultConsent>()
            var failedCount = 0

            for (photo in photos) {
                val staged = stageCopyIntoVault(photo)
                if (staged == null) {
                    failedCount++
                    continue
                }

                if (!deleteOriginal) {
                    movedItems.add(staged)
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
                            deleteVaultFile(staged)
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
                            pendingConsentItems.add(PendingVaultConsent(photo, staged))
                        } else {
                            deleteVaultFile(staged)
                            failedCount++
                        }
                    }
                }
            }

            if (movedItems.isNotEmpty()) {
                synchronized(indexLock) {
                    val current = loadIndexLocked()
                    persistIndexLocked(movedItems + current)
                }
                AppLogger.i(AppLogCategory.MEDIA, TAG, "Moved ${movedItems.size} item(s) to Locked Folder")
            }

            MoveToVaultOutcome(
                movedItems = movedItems,
                movedOriginalIds = movedOriginalIds,
                removedImportedUris = removedImportedUris,
                removedGooglePhotosUris = removedGooglePhotosUris,
                failedCount = failedCount,
                pendingConsentItems = pendingConsentItems
            )
        }

    suspend fun importPickerUrisDirectly(uris: List<Uri>): List<PrivateVaultItem> =
        withContext(Dispatchers.IO) {
            if (uris.isEmpty()) return@withContext emptyList()
            val added = mutableListOf<PrivateVaultItem>()
            for (uri in uris) {
                val name = queryDisplayName(uri) ?: "private_${System.currentTimeMillis()}"
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                val isVideo = mime.startsWith("video/")
                val tempPhoto = PhotoItem(
                    id = uri.toString(),
                    uri = uri,
                    displayName = name,
                    folderPath = VAULT_FOLDER_LABEL,
                    folderName = VAULT_FOLDER_LABEL,
                    sizeBytes = 0L,
                    dateModifiedMillis = System.currentTimeMillis(),
                    dateTakenMillis = null,
                    mimeType = mime,
                    mediaType = if (isVideo) MediaType.VIDEO else MediaType.PHOTO,
                    source = PhotoSource.PHOTO_PICKER
                )
                stageCopyIntoVault(tempPhoto)?.let { added.add(it) }
            }
            if (added.isNotEmpty()) {
                synchronized(indexLock) {
                    val current = loadIndexLocked()
                    persistIndexLocked(added + current)
                }
                AppLogger.i(AppLogCategory.MEDIA, TAG, "Imported ${added.size} item(s) directly into Locked Folder")
            }
            added
        }

    suspend fun commitPendingConsentItems(pendingItems: List<PendingVaultConsent>): List<PrivateVaultItem> =
        withContext(Dispatchers.IO) {
            if (pendingItems.isEmpty()) return@withContext loadVaultItems()
            val items = pendingItems.map { it.vaultItem }
            synchronized(indexLock) {
                val current = loadIndexLocked()
                val updated = items + current
                persistIndexLocked(updated)
                AppLogger.i(AppLogCategory.MEDIA, TAG, "Committed ${items.size} MediaStore-consented item(s) to Locked Folder")
                updated.sortedByDescending { it.lockedAtMillis }
            }
        }

    suspend fun discardPendingConsentItems(pendingItems: List<PendingVaultConsent>) =
        withContext(Dispatchers.IO) {
            pendingItems.forEach { deleteVaultFile(it.vaultItem) }
        }

    suspend fun unlockAndRestoreItems(items: List<PrivateVaultItem>): RestoreFromVaultOutcome =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) {
                return@withContext RestoreFromVaultOutcome(
                    restoredCount = 0,
                    restoredImportedUris = emptySet(),
                    restoredGooglePhotosUris = emptySet(),
                    remainingVaultItems = loadVaultItems(),
                    failedCount = 0
                )
            }

            val dir = vaultDir()
            val restoredIds = mutableSetOf<String>()
            val restoredImportedUris = mutableSetOf<String>()
            val restoredGooglePhotosUris = mutableSetOf<String>()
            var failedCount = 0

            for (item in items) {
                val file = File(dir, item.vaultFileName)
                if (!file.exists() || file.length() <= 0L) {
                    failedCount++
                    continue
                }

                when (item.originalSource) {
                    PhotoSource.GOOGLE_PHOTOS -> {
                        val restoredUri = GooglePhotosBridge.materializeLocalFileToCache(
                            context = context,
                            sourceFile = file,
                            displayName = item.displayName
                        )
                        if (restoredUri != null) {
                            restoredGooglePhotosUris.add(restoredUri)
                            restoredIds.add(item.id)
                            runCatching { file.delete() }
                        } else {
                            failedCount++
                        }
                    }

                    PhotoSource.PHOTO_PICKER,
                    PhotoSource.CAMERA_FOLDER_SAF,
                    PhotoSource.MEDIA_STORE_CAMERA -> {
                        val restoredUri = restoreFileToMediaStore(file, item)
                        if (restoredUri != null) {
                            restoredIds.add(item.id)
                            runCatching { file.delete() }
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
                next.sortedByDescending { it.lockedAtMillis }
            }

            AppLogger.i(AppLogCategory.MEDIA, TAG, "Unlocked ${restoredIds.size} item(s) back to gallery (failed=$failedCount)")

            RestoreFromVaultOutcome(
                restoredCount = restoredIds.size,
                restoredImportedUris = restoredImportedUris,
                restoredGooglePhotosUris = restoredGooglePhotosUris,
                remainingVaultItems = remaining,
                failedCount = failedCount
            )
        }

    suspend fun deleteForever(items: List<PrivateVaultItem>): List<PrivateVaultItem> =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) return@withContext loadVaultItems()
            val idsToDelete = items.mapTo(HashSet()) { it.id }
            items.forEach { deleteVaultFile(it) }
            synchronized(indexLock) {
                val current = loadIndexLocked()
                val remaining = current.filterNot { it.id in idsToDelete }
                persistIndexLocked(remaining)
                AppLogger.i(AppLogCategory.MEDIA, TAG, "Permanently deleted ${items.size} item(s) from Locked Folder")
                remaining.sortedByDescending { it.lockedAtMillis }
            }
        }

    private fun stageCopyIntoVault(photo: PhotoItem): PrivateVaultItem? {
        return runCatching {
            val dir = vaultDir()
            val safeName = photo.displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { if (photo.isVideo) "video.mp4" else "photo.jpg" }
            val uniqueId = UUID.randomUUID().toString().replace("-", "").take(12)
            val vaultFileName = "${uniqueId}_$safeName"
            val destFile = File(dir, vaultFileName)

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
                if (width <= 0 || height <= 0 || duration <= 0L) {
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

            val vaultUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destFile
            )

            PrivateVaultItem(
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
                lockedAtMillis = System.currentTimeMillis(),
                vaultFileName = vaultFileName,
                vaultUriString = vaultUri.toString()
            )
        }.onFailure { err ->
            AppLogger.e(AppLogCategory.MEDIA, TAG, "Failed locking item into vault", err)
        }.getOrNull()
    }

    private fun restoreFileToMediaStore(file: File, item: PrivateVaultItem): Uri? {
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

        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, item.displayName)
                put(
                    MediaStore.MediaColumns.MIME_TYPE,
                    item.mimeType.ifBlank { if (isVideo) "video/mp4" else "image/jpeg" }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, targetRelativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val ts = item.dateTakenMillis ?: item.dateModifiedMillis
                if (ts > 0L) {
                    put(MediaStore.MediaColumns.DATE_TAKEN, ts)
                }
            }

            val insertedUri = resolver.insert(collection, values) ?: return null
            val wrote = runCatching {
                resolver.openOutputStream(insertedUri)?.use { out ->
                    file.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
                true
            }.getOrDefault(false)

            if (!wrote) {
                runCatching { resolver.delete(insertedUri, null, null) }
                return null
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val finalize = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                runCatching { resolver.update(insertedUri, finalize, null, null) }
            }
            insertedUri
        }.getOrNull()
    }

    private fun sanitizeRestoreRelativePath(originalFolderPath: String, isVideo: Boolean): String {
        val clean = originalFolderPath.trim().trim('/')
        val validTopLevel = clean.startsWith("DCIM", ignoreCase = true) ||
            clean.startsWith("Pictures", ignoreCase = true) ||
            clean.startsWith("Movies", ignoreCase = true)
        return when {
            validTopLevel -> clean
            isVideo -> "${Environment.DIRECTORY_MOVIES}/Aperture"
            else -> "${Environment.DIRECTORY_DCIM}/Camera"
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun readExifDateTakenMillis(file: File): Long? {
        return runCatching {
            val exif = ExifInterface(file.absolutePath)
            val raw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                ?: return null
            val parser = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }
            parser.parse(raw)?.time
        }.getOrNull()
    }

    private fun deleteVaultFile(item: PrivateVaultItem) {
        runCatching {
            val file = File(vaultDir(), item.vaultFileName)
            if (file.exists()) file.delete()
        }
    }

    private fun loadIndexLocked(): List<PrivateVaultItem> {
        val file = indexFile()
        if (!file.exists()) return emptyList()
        val raw = runCatching { file.readText() }.getOrDefault("")
        return PrivateVaultCodec.decode(raw)
    }

    private fun persistIndexLocked(items: List<PrivateVaultItem>) {
        val file = indexFile()
        runCatching { file.writeText(PrivateVaultCodec.encode(items)) }
    }
}
