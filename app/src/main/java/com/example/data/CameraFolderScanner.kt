package com.example.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class CameraFolderScanner(private val context: Context) {

    companion object {
        const val DEFAULT_CAMERA_RELATIVE_PATH = "DCIM/Camera"
        private const val MAX_SCAN_DEPTH = 8

        val DEFAULT_CAMERA_INITIAL_URI: Uri = Uri.parse(
            "content://com.android.externalstorage.documents/document/primary%3ADCIM%2FCamera"
        )

        private val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp", "dng", "avif"
        )

        fun decodeTreePath(treeUri: Uri): String {
            val rawId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
                .getOrNull()
                ?: treeUri.lastPathSegment
                ?: DEFAULT_CAMERA_RELATIVE_PATH

            val afterColon = rawId.substringAfter(':', rawId).trim('/')
            return afterColon.ifBlank { DEFAULT_CAMERA_RELATIVE_PATH }
        }

        fun isDefaultCameraPath(path: String): Boolean {
            val normalized = path.trim('/').lowercase(Locale.US)
            return normalized == "dcim/camera" || normalized.startsWith("dcim/camera/")
        }
    }

    suspend fun scanAll(
        connectedTreeUris: Set<String>,
        importedPhotoUris: Set<String>,
        includeSubfolders: Boolean,
        onProgress: (currentFolder: String, foldersScanned: Int, photosFound: Int) -> Unit
    ): ScanResult = withContext(Dispatchers.IO) {
        val startTime = SystemClock.elapsedRealtime()
        val resolver = context.contentResolver
        val persistedSet = resolver.persistedUriPermissions
            .filter { it.isReadPermission }
            .map { it.uri.toString() }
            .toSet()

        val collectedPhotos = mutableListOf<PhotoItem>()
        val dedupeKeys = HashSet<String>()
        val discoveredFolderPaths = LinkedHashSet<String>()
        var foldersScannedCount = 0

        val roots = connectedTreeUris.map { uriStr ->
            val uri = Uri.parse(uriStr)
            val displayPath = decodeTreePath(uri)
            ConnectedTreeRoot(
                uriString = uriStr,
                displayPath = displayPath,
                isDefaultCamera = isDefaultCameraPath(displayPath),
                isPermissionValid = persistedSet.contains(uriStr)
            )
        }.sortedWith(
            compareByDescending<ConnectedTreeRoot> { it.isDefaultCamera }
                .thenBy { it.displayPath.lowercase(Locale.US) }
        )

        // 1. Recursively scan connected SAF folder trees (default DCIM/Camera and any added roots)
        for (root in roots) {
            if (!root.isPermissionValid) continue
            val treeUri = Uri.parse(root.uriString)
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
                ?: continue

            val queue = ArrayDeque<Triple<String, String, Int>>()
            queue.add(Triple(rootDocId, root.displayPath, 0))
            discoveredFolderPaths.add(root.displayPath)

            while (queue.isNotEmpty()) {
                val (currentDocId, currentPath, depth) = queue.removeFirst()
                foldersScannedCount++
                onProgress(currentPath, foldersScannedCount, collectedPhotos.size)

                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDocId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                )

                runCatching {
                    resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                        val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                        val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                        while (cursor.moveToNext()) {
                            val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                            val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                            if (name.isBlank() || name.startsWith(".")) continue

                            val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                            val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                            val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L

                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                val childPath = "$currentPath/$name"
                                discoveredFolderPaths.add(childPath)
                                if (includeSubfolders && depth < MAX_SCAN_DEPTH) {
                                    queue.add(Triple(docId, childPath, depth + 1))
                                }
                            } else if (isImageFile(mime, name)) {
                                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                                val dedupeKey = buildDedupeKey(currentPath, name, size)
                                if (dedupeKeys.add(dedupeKey)) {
                                    collectedPhotos.add(
                                        PhotoItem(
                                            id = docUri.toString(),
                                            uri = docUri,
                                            displayName = name,
                                            folderPath = currentPath,
                                            folderName = currentPath.substringAfterLast('/'),
                                            sizeBytes = size,
                                            dateModifiedMillis = lastMod,
                                            mimeType = mime.ifBlank { inferMimeType(name) },
                                            source = PhotoSource.CAMERA_FOLDER_SAF
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Scan MediaStore scoped strictly to DCIM/Camera (zero-permission for app-captured camera media)
        foldersScannedCount++
        onProgress(DEFAULT_CAMERA_RELATIVE_PATH, foldersScannedCount, collectedPhotos.size)
        scanMediaStoreCameraFolder(
            resolver = resolver,
            includeSubfolders = includeSubfolders,
            collectedPhotos = collectedPhotos,
            dedupeKeys = dedupeKeys,
            discoveredFolderPaths = discoveredFolderPaths
        )

        // 3. Resolve any individually imported photos via zero-permission Android Photo Picker
        if (importedPhotoUris.isNotEmpty()) {
            onProgress("Imported", foldersScannedCount, collectedPhotos.size)
            scanImportedPhotos(
                resolver = resolver,
                importedUris = importedPhotoUris,
                collectedPhotos = collectedPhotos,
                dedupeKeys = dedupeKeys,
                discoveredFolderPaths = discoveredFolderPaths
            )
        }

        // 4. Aggregate folder summaries
        val photosByFolder = collectedPhotos.groupBy { it.folderPath }
        val allFolderPaths = (discoveredFolderPaths + photosByFolder.keys).toSet()

        val scannedFolders = allFolderPaths.map { path ->
            val items = photosByFolder[path].orEmpty()
            val newest = items.maxByOrNull { it.dateModifiedMillis }
            val normalized = path.trim('/').lowercase(Locale.US)
            ScannedFolder(
                path = path,
                name = path.substringAfterLast('/'),
                photoCount = items.size,
                totalSizeBytes = items.sumOf { it.sizeBytes },
                coverUri = newest?.uri,
                lastModifiedMillis = newest?.dateModifiedMillis ?: 0L,
                isDefaultCameraRoot = normalized == "dcim/camera",
                isSubfolderOfCamera = normalized.startsWith("dcim/camera/")
            )
        }.sortedWith(
            compareByDescending<ScannedFolder> { it.isDefaultCameraRoot }
                .thenByDescending { it.isSubfolderOfCamera }
                .thenByDescending { it.photoCount }
                .thenBy { it.path.lowercase(Locale.US) }
        )

        val elapsedMs = SystemClock.elapsedRealtime() - startTime
        ScanResult(
            photos = collectedPhotos,
            folders = scannedFolders,
            roots = roots,
            foldersScannedCount = foldersScannedCount,
            durationMs = elapsedMs
        )
    }

    private fun scanMediaStoreCameraFolder(
        resolver: ContentResolver,
        includeSubfolders: Boolean,
        collectedPhotos: MutableList<PhotoItem>,
        dedupeKeys: MutableSet<String>,
        discoveredFolderPaths: MutableSet<String>
    ) {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Images.Media._ID)
            add(MediaStore.Images.Media.DISPLAY_NAME)
            add(MediaStore.Images.Media.SIZE)
            add(MediaStore.Images.Media.DATE_MODIFIED)
            add(MediaStore.Images.Media.DATE_TAKEN)
            add(MediaStore.Images.Media.MIME_TYPE)
            add(MediaStore.Images.Media.WIDTH)
            add(MediaStore.Images.Media.HEIGHT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Images.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (includeSubfolders) {
                "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
            } else {
                "${MediaStore.Images.Media.RELATIVE_PATH} = ? OR ${MediaStore.Images.Media.RELATIVE_PATH} = ?"
            }
        } else {
            null
        }

        val selectionArgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (includeSubfolders) {
                arrayOf("DCIM/Camera%")
            } else {
                arrayOf("DCIM/Camera/", "DCIM/Camera")
            }
        } else {
            null
        }

        runCatching {
            resolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.Images.Media._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Images.Media.SIZE)
                val modIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_MODIFIED)
                val takenIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Images.Media.MIME_TYPE)
                val widthIdx = cursor.getColumnIndex(MediaStore.Images.Media.WIDTH)
                val heightIdx = cursor.getColumnIndex(MediaStore.Images.Media.HEIGHT)
                val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else continue
                    if (name.isBlank()) continue

                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    if (size <= 0L) continue

                    val relPathRaw = if (relPathIdx >= 0) cursor.getString(relPathIdx).orEmpty() else DEFAULT_CAMERA_RELATIVE_PATH
                    val folderPath = relPathRaw.trim('/').ifBlank { DEFAULT_CAMERA_RELATIVE_PATH }
                    if (!isDefaultCameraPath(folderPath)) continue

                    discoveredFolderPaths.add(folderPath)
                    val dedupeKey = buildDedupeKey(folderPath, name, size)
                    if (!dedupeKeys.add(dedupeKey)) continue

                    val modMillis = if (modIdx >= 0) cursor.getLong(modIdx) * 1000L else 0L
                    val takenMillis = if (takenIdx >= 0 && !cursor.isNull(takenIdx)) cursor.getLong(takenIdx) else 0L
                    val effectiveDate = if (takenMillis > 0L) takenMillis else modMillis
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else inferMimeType(name)
                    val width = if (widthIdx >= 0 && !cursor.isNull(widthIdx)) cursor.getInt(widthIdx) else 0
                    val height = if (heightIdx >= 0 && !cursor.isNull(heightIdx)) cursor.getInt(heightIdx) else 0
                    val contentUri = ContentUris.withAppendedId(collection, id)

                    collectedPhotos.add(
                        PhotoItem(
                            id = contentUri.toString(),
                            uri = contentUri,
                            displayName = name,
                            folderPath = folderPath,
                            folderName = folderPath.substringAfterLast('/'),
                            sizeBytes = size,
                            dateModifiedMillis = effectiveDate,
                            mimeType = mime.ifBlank { inferMimeType(name) },
                            width = width,
                            height = height,
                            source = PhotoSource.MEDIA_STORE_CAMERA
                        )
                    )
                }
            }
        }
    }

    private fun scanImportedPhotos(
        resolver: ContentResolver,
        importedUris: Set<String>,
        collectedPhotos: MutableList<PhotoItem>,
        dedupeKeys: MutableSet<String>,
        discoveredFolderPaths: MutableSet<String>
    ) {
        val folderPath = "Imported"
        var addedAny = false
        for (uriStr in importedUris) {
            val uri = Uri.parse(uriStr)
            val meta = runCatching {
                var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Photo.jpg"
                var size = 0L
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (nIdx >= 0 && !c.isNull(nIdx)) name = c.getString(nIdx)
                        if (sIdx >= 0 && !c.isNull(sIdx)) size = c.getLong(sIdx)
                    }
                }
                val mime = resolver.getType(uri) ?: inferMimeType(name)
                Triple(name, size, mime)
            }.getOrNull() ?: continue

            val (name, size, mime) = meta
            val key = "imported|$uriStr"
            if (dedupeKeys.add(key)) {
                addedAny = true
                collectedPhotos.add(
                    PhotoItem(
                        id = uriStr,
                        uri = uri,
                        displayName = name,
                        folderPath = folderPath,
                        folderName = folderPath,
                        sizeBytes = size,
                        dateModifiedMillis = System.currentTimeMillis(),
                        mimeType = mime,
                        source = PhotoSource.PHOTO_PICKER
                    )
                )
            }
        }
        if (addedAny) {
            discoveredFolderPaths.add(folderPath)
        }
    }

    fun createCameraCaptureUri(): Uri? {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "IMG_${timestamp}.jpg"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/Camera")
            }
            runCatching {
                context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            }.getOrNull()
        } else {
            runCatching {
                val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                val file = File(dir, fileName)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }.getOrNull()
        }
    }

    fun deletePendingUriIfEmpty(uri: Uri) {
        runCatching {
            if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
                context.contentResolver.delete(uri, null, null)
            }
        }
    }

    data class DeleteOutcome(
        val deletedIds: Set<String>,
        val removedImportedUris: Set<String>,
        val failedCount: Int,
        val requiresMediaStoreConsentUris: List<Uri>
    )

    suspend fun deletePhotos(photos: List<PhotoItem>): DeleteOutcome = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val deletedIds = mutableSetOf<String>()
        val removedImportedUris = mutableSetOf<String>()
        val pendingConsentUris = mutableListOf<Uri>()
        var failedCount = 0

        for (photo in photos) {
            when (photo.source) {
                PhotoSource.PHOTO_PICKER -> {
                    removedImportedUris.add(photo.id)
                    deletedIds.add(photo.id)
                }

                PhotoSource.CAMERA_FOLDER_SAF -> {
                    val deleted = runCatching {
                        DocumentsContract.deleteDocument(resolver, photo.uri)
                    }.getOrDefault(false)
                    if (deleted) {
                        deletedIds.add(photo.id)
                    } else {
                        failedCount++
                    }
                }

                PhotoSource.MEDIA_STORE_CAMERA -> {
                    try {
                        val rows = resolver.delete(photo.uri, null, null)
                        if (rows > 0) {
                            deletedIds.add(photo.id)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            pendingConsentUris.add(photo.uri)
                        } else {
                            failedCount++
                        }
                    } catch (_: SecurityException) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            pendingConsentUris.add(photo.uri)
                        } else {
                            failedCount++
                        }
                    }
                }
            }
        }

        DeleteOutcome(
            deletedIds = deletedIds,
            removedImportedUris = removedImportedUris,
            failedCount = failedCount,
            requiresMediaStoreConsentUris = pendingConsentUris
        )
    }

    @Suppress("DEPRECATION")
    suspend fun readExifDetails(photo: PhotoItem): PhotoExifDetails = withContext(Dispatchers.IO) {
        var width = photo.width
        var height = photo.height
        var make: String? = null
        var model: String? = null
        var fNumber: String? = null
        var exposure: String? = null
        var iso: String? = null
        var focalLength: String? = null
        var dateTaken: String? = null
        var latitude: Double? = null
        var longitude: Double? = null

        runCatching {
            context.contentResolver.openInputStream(photo.uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val exifW = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                val exifH = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
                if (exifW > 0 && exifH > 0) {
                    width = exifW
                    height = exifH
                }
                make = exif.getAttribute(ExifInterface.TAG_MAKE)
                model = exif.getAttribute(ExifInterface.TAG_MODEL)
                fNumber = exif.getAttribute(ExifInterface.TAG_F_NUMBER)
                    ?.toDoubleOrNull()
                    ?.let { String.format(Locale.US, "f/%.1f", it) }
                exposure = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)
                    ?.toDoubleOrNull()
                    ?.let { formatExposureTime(it) }
                iso = exif.getAttribute("PhotographicSensitivity")
                    ?: exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)
                focalLength = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)
                    ?.let { formatFocalLength(it) }
                dateTaken = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)

                val latLong = FloatArray(2)
                if (exif.getLatLong(latLong)) {
                    val lat = latLong[0].toDouble()
                    val lng = latLong[1].toDouble()
                    if (!lat.isNaN() && !lng.isNaN() && (lat != 0.0 || lng != 0.0)) {
                        latitude = lat
                        longitude = lng
                    }
                }
            }
        }

        if (width <= 0 || height <= 0) {
            runCatching {
                context.contentResolver.openInputStream(photo.uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(stream, null, opts)
                    if (opts.outWidth > 0 && opts.outHeight > 0) {
                        width = opts.outWidth
                        height = opts.outHeight
                    }
                }
            }
        }

        PhotoExifDetails(
            photoId = photo.id,
            width = width,
            height = height,
            cameraMake = make,
            cameraModel = model,
            fNumber = fNumber,
            exposureTime = exposure,
            iso = iso,
            focalLength = focalLength,
            dateTaken = dateTaken,
            latitude = latitude,
            longitude = longitude
        )
    }

    private fun isImageFile(mimeType: String, displayName: String): Boolean {
        if (mimeType.startsWith("image/", ignoreCase = true)) return true
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        return ext in IMAGE_EXTENSIONS
    }

    private fun inferMimeType(displayName: String): String {
        return when (displayName.substringAfterLast('.', "").lowercase(Locale.US)) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            "heic", "heif" -> "image/heic"
            "gif" -> "image/gif"
            "dng" -> "image/x-adobe-dng"
            else -> "image/jpeg"
        }
    }

    private fun buildDedupeKey(folderPath: String, displayName: String, sizeBytes: Long): String {
        return "${folderPath.trim('/').lowercase(Locale.US)}|${displayName.lowercase(Locale.US)}|$sizeBytes"
    }

    private fun formatExposureTime(seconds: Double): String {
        return if (seconds <= 0.0) {
            ""
        } else if (seconds < 1.0) {
            val denom = (1.0 / seconds).roundToInt().coerceAtLeast(1)
            "1/${denom}s"
        } else {
            String.format(Locale.US, "%.1fs", seconds)
        }
    }

    private fun formatFocalLength(raw: String): String? {
        val value = if (raw.contains('/')) {
            val parts = raw.split('/')
            val num = parts.getOrNull(0)?.toDoubleOrNull() ?: return null
            val den = parts.getOrNull(1)?.toDoubleOrNull()?.takeIf { it != 0.0 } ?: return null
            num / den
        } else {
            raw.toDoubleOrNull() ?: return null
        }
        return "${value.roundToInt()}mm"
    }
}
