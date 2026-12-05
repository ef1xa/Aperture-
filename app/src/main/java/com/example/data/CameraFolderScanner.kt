package com.example.data

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Geocoder
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

object MediaFolderPathUtils {
    fun normalizeDestinationRelativePath(rawFolderPath: String, isVideo: Boolean): String {
        val cleaned = rawFolderPath
            .trim()
            .replace('\\', '/')
            .split('/')
            .map { segment ->
                segment.replace(Regex("[^A-Za-z0-9._ -]"), "").trim()
            }
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .joinToString("/")

        val defaultRoot = if (isVideo) "Movies" else "Pictures"
        if (cleaned.isEmpty()) return "$defaultRoot/"

        val allowedRoots = if (isVideo) {
            listOf("DCIM", "Movies", "Pictures")
        } else {
            listOf("DCIM", "Pictures")
        }
        val firstSegment = cleaned.substringBefore('/')
        val normalized = if (allowedRoots.any { it.equals(firstSegment, ignoreCase = true) }) {
            val matchedRoot = allowedRoots.first { it.equals(firstSegment, ignoreCase = true) }
            val remainder = cleaned.substringAfter('/', "")
            if (remainder.isEmpty()) matchedRoot else "$matchedRoot/$remainder"
        } else {
            "$defaultRoot/$cleaned"
        }
        return if (normalized.endsWith("/")) normalized else "$normalized/"
    }
}

class CameraFolderScanner(private val context: Context) {

    private val originalTimestampCache = ConcurrentHashMap<String, Long>()
    private val videoMetaCache = ConcurrentHashMap<String, ResolvedMediaMeta>()
    private val imageBoundsCache = ConcurrentHashMap<String, Pair<Int, Int>>()

    data class ResolvedMediaMeta(
        val dateTakenMillis: Long? = null,
        val durationMillis: Long? = null,
        val width: Int = 0,
        val height: Int = 0
    )

    companion object {
        const val DEFAULT_CAMERA_RELATIVE_PATH = "DCIM/Camera"
        const val PHONE_STORAGE_DISPLAY_NAME = "Phone Storage"
        private const val MAX_SCAN_DEPTH = 8

        val DEFAULT_CAMERA_INITIAL_URI: Uri = Uri.parse(
            "content://com.android.externalstorage.documents/document/primary%3ADCIM%2FCamera"
        )

        val PHONE_STORAGE_INITIAL_URI: Uri = Uri.parse(
            "content://com.android.externalstorage.documents/document/primary%3A"
        )

        private val IMAGE_EXTENSIONS = setOf(
            "jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp", "dng", "avif"
        )

        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mov", "mkv", "webm", "3gp", "m4v", "avi", "ts", "mts"
        )

        fun normalizeDestinationRelativePath(rawFolderPath: String, isVideo: Boolean): String =
            MediaFolderPathUtils.normalizeDestinationRelativePath(rawFolderPath, isVideo)

        fun decodeTreePath(treeUri: Uri): String {
            val rawId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
                .getOrNull()
                ?: treeUri.lastPathSegment
                ?: DEFAULT_CAMERA_RELATIVE_PATH

            if (rawId.equals("primary:", ignoreCase = true)) {
                return PHONE_STORAGE_DISPLAY_NAME
            }
            val afterColon = rawId.substringAfter(':', rawId).trim('/')
            return afterColon.ifBlank { PHONE_STORAGE_DISPLAY_NAME }
        }

        fun isDefaultCameraPath(path: String): Boolean {
            val normalized = path.trim('/').lowercase(Locale.US)
            return normalized == "dcim/camera" || normalized.startsWith("dcim/camera/")
        }

        fun hasMediaLocationPermission(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_MEDIA_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        }

        /**
         * On Android 10+, MediaStore redacts GPS EXIF tags unless ACCESS_MEDIA_LOCATION is granted
         * and MediaStore.setRequireOriginal(uri) is requested.
         */
        fun resolveOriginalLocationUri(context: Context, uri: Uri): Uri {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return uri
            if (uri.scheme != ContentResolver.SCHEME_CONTENT) return uri
            if (uri.authority != MediaStore.AUTHORITY) return uri
            if (!hasMediaLocationPermission(context)) return uri
            return runCatching { MediaStore.setRequireOriginal(uri) }.getOrDefault(uri)
        }

        fun requiredStorageScanPermissions(): Array<String> {
            return when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                    Manifest.permission.ACCESS_MEDIA_LOCATION
                )
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.ACCESS_MEDIA_LOCATION
                )
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.ACCESS_MEDIA_LOCATION
                )
                else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }

        fun getMediaStorageAccess(context: Context): MediaStorageAccess {
            return when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                    val images = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_MEDIA_IMAGES
                    ) == PackageManager.PERMISSION_GRANTED
                    val videos = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_MEDIA_VIDEO
                    ) == PackageManager.PERMISSION_GRANTED
                    val selected = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                    ) == PackageManager.PERMISSION_GRANTED
                    when {
                        images && videos -> MediaStorageAccess.FULL
                        selected || images || videos -> MediaStorageAccess.PARTIAL
                        else -> MediaStorageAccess.NONE
                    }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    val images = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_MEDIA_IMAGES
                    ) == PackageManager.PERMISSION_GRANTED
                    val videos = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_MEDIA_VIDEO
                    ) == PackageManager.PERMISSION_GRANTED
                    when {
                        images && videos -> MediaStorageAccess.FULL
                        images || videos -> MediaStorageAccess.PARTIAL
                        else -> MediaStorageAccess.NONE
                    }
                }
                else -> {
                    val legacy = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    ) == PackageManager.PERMISSION_GRANTED
                    if (legacy) MediaStorageAccess.FULL else MediaStorageAccess.NONE
                }
            }
        }
    }

    suspend fun scanAll(
        connectedTreeUris: Set<String>,
        importedPhotoUris: Set<String>,
        googlePhotosUris: Set<String> = emptySet(),
        includeSubfolders: Boolean,
        smartQualityFilter: Boolean = true,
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
                            val docLeaf = docId.substringAfterLast('/').substringAfterLast(':')
                            if (name.isBlank() || name.startsWith(".") || docLeaf.startsWith(".")) continue

                            val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                            val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                            val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L

                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                                val childPath = if (currentPath == PHONE_STORAGE_DISPLAY_NAME) {
                                    name
                                } else {
                                    "$currentPath/$name"
                                }
                                val skipDir = smartQualityFilter &&
                                    SmartMediaQualityAlgorithm.isJunkOrThumbnailFolder(childPath)
                                if (!skipDir) {
                                    discoveredFolderPaths.add(childPath)
                                    if (includeSubfolders && depth < MAX_SCAN_DEPTH) {
                                        queue.add(Triple(docId, childPath, depth + 1))
                                    }
                                }
                            } else if (isImageFile(mime, name) || isVideoFile(mime, name)) {
                                val isVideo = isVideoFile(mime, name)
                                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                                val dedupeKey = buildDedupeKey(currentPath, name, size)
                                if (dedupeKeys.add(dedupeKey)) {
                                    val cacheKey = buildTimestampCacheKey(docUri.toString(), size, lastMod)
                                    val cachedTaken = originalTimestampCache[cacheKey]?.takeIf { it > 0L }
                                    val cachedVideoMeta = if (isVideo) videoMetaCache[cacheKey] else null
                                    val cachedImageBounds = if (!isVideo) imageBoundsCache[cacheKey] else null
                                    collectedPhotos.add(
                                        PhotoItem(
                                            id = docUri.toString(),
                                            uri = docUri,
                                            displayName = name,
                                            folderPath = currentPath,
                                            folderName = currentPath.substringAfterLast('/'),
                                            sizeBytes = size,
                                            dateModifiedMillis = lastMod,
                                            dateTakenMillis = cachedVideoMeta?.dateTakenMillis ?: cachedTaken,
                                            mimeType = mime.ifBlank { inferMimeType(name) },
                                            width = cachedVideoMeta?.width ?: cachedImageBounds?.first ?: 0,
                                            height = cachedVideoMeta?.height ?: cachedImageBounds?.second ?: 0,
                                            mediaType = if (isVideo) MediaType.VIDEO else MediaType.PHOTO,
                                            durationMillis = cachedVideoMeta?.durationMillis ?: 0L,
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

        // 2. Scan MediaStore: full phone storage when media storage permission is granted, or DCIM/Camera scope otherwise
        val mediaAccess = getMediaStorageAccess(context)
        foldersScannedCount++
        onProgress(
            if (mediaAccess != MediaStorageAccess.NONE) PHONE_STORAGE_DISPLAY_NAME else DEFAULT_CAMERA_RELATIVE_PATH,
            foldersScannedCount,
            collectedPhotos.size
        )
        scanMediaStoreCameraFolder(
            resolver = resolver,
            includeSubfolders = includeSubfolders,
            mediaAccess = mediaAccess,
            smartQualityFilter = smartQualityFilter,
            collectedPhotos = collectedPhotos,
            dedupeKeys = dedupeKeys,
            discoveredFolderPaths = discoveredFolderPaths
        )
        scanMediaStoreCameraVideos(
            resolver = resolver,
            includeSubfolders = includeSubfolders,
            mediaAccess = mediaAccess,
            smartQualityFilter = smartQualityFilter,
            collectedPhotos = collectedPhotos,
            dedupeKeys = dedupeKeys,
            discoveredFolderPaths = discoveredFolderPaths
        )

        // 3. Resolve any individually imported photos/videos via zero-permission Android Photo Picker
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

        // 4. Resolve Google Photos cloud imports and shared/materialized items
        if (googlePhotosUris.isNotEmpty()) {
            onProgress(GooglePhotosBridge.GOOGLE_PHOTOS_FOLDER, foldersScannedCount, collectedPhotos.size)
            scanGooglePhotosMedia(
                resolver = resolver,
                googlePhotosUris = googlePhotosUris,
                collectedPhotos = collectedPhotos,
                dedupeKeys = dedupeKeys,
                discoveredFolderPaths = discoveredFolderPaths
            )
        }

        // 5. Apply smart media quality filter if enabled (removes thumbnails, junk dirs, low-res, and lower-quality copies)
        val finalPhotos: List<PhotoItem>
        val filteredLowQualityCount: Int
        if (smartQualityFilter) {
            onProgress("Smart Quality Check", foldersScannedCount, collectedPhotos.size)
            val enriched = enrichDimensionsForSmartFilter(resolver, collectedPhotos)
            val report = SmartMediaQualityAlgorithm.filterSmartQuality(enriched)
            finalPhotos = report.kept
            filteredLowQualityCount = report.rejectedCount
        } else {
            finalPhotos = collectedPhotos
            filteredLowQualityCount = 0
        }

        // 6. Aggregate folder summaries
        val photosByFolder = finalPhotos.groupBy { it.folderPath }
        val activeFolderPaths = if (smartQualityFilter) {
            photosByFolder.keys
        } else {
            (discoveredFolderPaths + photosByFolder.keys).toSet()
        }

        val scannedFolders = activeFolderPaths.map { path ->
            val items = photosByFolder[path].orEmpty()
            val newest = items.maxByOrNull { it.dateModifiedMillis }
            val normalized = path.trim('/').lowercase(Locale.US)
            ScannedFolder(
                path = path,
                name = path.substringAfterLast('/'),
                photoCount = items.size,
                videoCount = items.count { it.isVideo },
                totalSizeBytes = items.sumOf { it.sizeBytes },
                coverUri = newest?.uri,
                coverIsVideo = newest?.isVideo == true,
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
            photos = finalPhotos,
            folders = scannedFolders,
            roots = roots,
            foldersScannedCount = foldersScannedCount,
            durationMs = elapsedMs,
            filteredLowQualityCount = filteredLowQualityCount
        )
    }

    private fun enrichDimensionsForSmartFilter(
        resolver: ContentResolver,
        items: List<PhotoItem>
    ): List<PhotoItem> {
        var probedVideos = 0
        return items.map { item ->
            if (item.source == PhotoSource.GOOGLE_PHOTOS || (item.width > 0 && item.height > 0)) {
                return@map item
            }
            if (SmartMediaQualityAlgorithm.isJunkOrThumbnailFolder(item.folderPath)) {
                return@map item
            }
            val cacheKey = buildTimestampCacheKey(item.id, item.sizeBytes, item.dateModifiedMillis)
            if (!item.isVideo) {
                if (item.sizeBytes in 1 until SmartMediaQualityAlgorithm.MIN_PHOTO_FILE_BYTES) {
                    return@map item
                }
                val cached = imageBoundsCache[cacheKey]
                if (cached != null) {
                    return@map item.copy(width = cached.first, height = cached.second)
                }
                val bounds = runCatching {
                    resolver.openInputStream(item.uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeStream(stream, null, opts)
                        if (opts.outWidth > 0 && opts.outHeight > 0) {
                            opts.outWidth to opts.outHeight
                        } else {
                            null
                        }
                    }
                }.getOrNull()
                if (bounds != null) {
                    imageBoundsCache[cacheKey] = bounds
                    item.copy(width = bounds.first, height = bounds.second)
                } else {
                    item
                }
            } else {
                if (item.sizeBytes in 1 until SmartMediaQualityAlgorithm.MIN_VIDEO_FILE_BYTES) {
                    return@map item
                }
                val cachedVideo = videoMetaCache[cacheKey]
                if (cachedVideo != null && cachedVideo.width > 0 && cachedVideo.height > 0) {
                    return@map item.copy(
                        width = cachedVideo.width,
                        height = cachedVideo.height,
                        durationMillis = cachedVideo.durationMillis ?: item.durationMillis
                    )
                }
                if (probedVideos >= 60) {
                    return@map item
                }
                probedVideos++
                val meta = readQuickVideoMeta(item.uri)
                if (meta.width > 0 && meta.height > 0) {
                    videoMetaCache[cacheKey] = meta
                    item.copy(
                        width = meta.width,
                        height = meta.height,
                        durationMillis = meta.durationMillis ?: item.durationMillis,
                        dateTakenMillis = meta.dateTakenMillis ?: item.dateTakenMillis
                    )
                } else {
                    item
                }
            }
        }
    }

    private fun scanMediaStoreCameraFolder(
        resolver: ContentResolver,
        includeSubfolders: Boolean,
        mediaAccess: MediaStorageAccess,
        smartQualityFilter: Boolean,
        collectedPhotos: MutableList<PhotoItem>,
        dedupeKeys: MutableSet<String>,
        discoveredFolderPaths: MutableSet<String>
    ) {
        val scanFullStorage = mediaAccess != MediaStorageAccess.NONE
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
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Images.Media.DATA)
            }
        }.toTypedArray()

        val selectionParts = mutableListOf<String>()
        val argsList = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selectionParts.add("${MediaStore.MediaColumns.IS_PENDING} = 0")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                selectionParts.add("${MediaStore.MediaColumns.IS_TRASHED} = 0")
            }
            if (!scanFullStorage) {
                if (includeSubfolders) {
                    selectionParts.add("${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?")
                    argsList.add("DCIM/Camera%")
                } else {
                    selectionParts.add("(${MediaStore.Images.Media.RELATIVE_PATH} = ? OR ${MediaStore.Images.Media.RELATIVE_PATH} = ?)")
                    argsList.add("DCIM/Camera/")
                    argsList.add("DCIM/Camera")
                }
            }
        }

        val selection = selectionParts.takeIf { it.isNotEmpty() }?.joinToString(" AND ")
        val selectionArgs = argsList.takeIf { it.isNotEmpty() }?.toTypedArray()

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
                @Suppress("DEPRECATION")
                val dataIdx = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Images.Media.DATA)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else continue
                    if (name.isBlank() || name.startsWith(".")) continue

                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    if (size <= 0L) continue

                    val folderPath = resolveMediaStoreFolderPath(
                        cursor = cursor,
                        relPathIdx = relPathIdx,
                        dataIdx = dataIdx,
                        fallback = if (scanFullStorage) PHONE_STORAGE_DISPLAY_NAME else DEFAULT_CAMERA_RELATIVE_PATH
                    )
                    if (!scanFullStorage && !isDefaultCameraPath(folderPath)) continue
                    if (scanFullStorage && !includeSubfolders && folderPath.count { it == '/' } >= 2) continue
                    if (smartQualityFilter && SmartMediaQualityAlgorithm.isJunkOrThumbnailFolder(folderPath)) continue

                    discoveredFolderPaths.add(folderPath)
                    val dedupeKey = buildDedupeKey(folderPath, name, size)
                    if (!dedupeKeys.add(dedupeKey)) continue

                    val modMillis = if (modIdx >= 0) cursor.getLong(modIdx) * 1000L else 0L
                    val takenMillis = if (takenIdx >= 0 && !cursor.isNull(takenIdx)) cursor.getLong(takenIdx) else 0L
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else inferMimeType(name)
                    val width = if (widthIdx >= 0 && !cursor.isNull(widthIdx)) cursor.getInt(widthIdx) else 0
                    val height = if (heightIdx >= 0 && !cursor.isNull(heightIdx)) cursor.getInt(heightIdx) else 0
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val effectiveMod = if (modMillis > 0L) modMillis else takenMillis

                    collectedPhotos.add(
                        PhotoItem(
                            id = contentUri.toString(),
                            uri = contentUri,
                            displayName = name,
                            folderPath = folderPath,
                            folderName = folderPath.substringAfterLast('/'),
                            sizeBytes = size,
                            dateModifiedMillis = effectiveMod,
                            dateTakenMillis = takenMillis.takeIf { it > 0L },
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

    private fun scanMediaStoreCameraVideos(
        resolver: ContentResolver,
        includeSubfolders: Boolean,
        mediaAccess: MediaStorageAccess,
        smartQualityFilter: Boolean,
        collectedPhotos: MutableList<PhotoItem>,
        dedupeKeys: MutableSet<String>,
        discoveredFolderPaths: MutableSet<String>
    ) {
        val scanFullStorage = mediaAccess != MediaStorageAccess.NONE
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.DATE_TAKEN)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.DURATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()

        val selectionParts = mutableListOf<String>()
        val argsList = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selectionParts.add("${MediaStore.MediaColumns.IS_PENDING} = 0")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                selectionParts.add("${MediaStore.MediaColumns.IS_TRASHED} = 0")
            }
            if (!scanFullStorage) {
                if (includeSubfolders) {
                    selectionParts.add("${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?")
                    argsList.add("DCIM/Camera%")
                } else {
                    selectionParts.add("(${MediaStore.Video.Media.RELATIVE_PATH} = ? OR ${MediaStore.Video.Media.RELATIVE_PATH} = ?)")
                    argsList.add("DCIM/Camera/")
                    argsList.add("DCIM/Camera")
                }
            }
        }

        val selection = selectionParts.takeIf { it.isNotEmpty() }?.joinToString(" AND ")
        val selectionArgs = argsList.takeIf { it.isNotEmpty() }?.toTypedArray()

        runCatching {
            resolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Video.Media.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(MediaStore.Video.Media._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val modIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val takenIdx = cursor.getColumnIndex(MediaStore.Video.Media.DATE_TAKEN)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val widthIdx = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightIdx = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val durationIdx = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    -1
                }
                @Suppress("DEPRECATION")
                val dataIdx = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else continue
                    if (name.isBlank() || name.startsWith(".")) continue

                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    if (size <= 0L) continue

                    val folderPath = resolveMediaStoreFolderPath(
                        cursor = cursor,
                        relPathIdx = relPathIdx,
                        dataIdx = dataIdx,
                        fallback = if (scanFullStorage) PHONE_STORAGE_DISPLAY_NAME else DEFAULT_CAMERA_RELATIVE_PATH
                    )
                    if (!scanFullStorage && !isDefaultCameraPath(folderPath)) continue
                    if (scanFullStorage && !includeSubfolders && folderPath.count { it == '/' } >= 2) continue
                    if (smartQualityFilter && SmartMediaQualityAlgorithm.isJunkOrThumbnailFolder(folderPath)) continue

                    discoveredFolderPaths.add(folderPath)
                    val dedupeKey = buildDedupeKey(folderPath, name, size)
                    if (!dedupeKeys.add(dedupeKey)) continue

                    val modMillis = if (modIdx >= 0) cursor.getLong(modIdx) * 1000L else 0L
                    val takenMillis = if (takenIdx >= 0 && !cursor.isNull(takenIdx)) cursor.getLong(takenIdx) else 0L
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else inferMimeType(name)
                    val width = if (widthIdx >= 0 && !cursor.isNull(widthIdx)) cursor.getInt(widthIdx) else 0
                    val height = if (heightIdx >= 0 && !cursor.isNull(heightIdx)) cursor.getInt(heightIdx) else 0
                    val duration = if (durationIdx >= 0 && !cursor.isNull(durationIdx)) cursor.getLong(durationIdx) else 0L
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val effectiveMod = if (modMillis > 0L) modMillis else takenMillis

                    collectedPhotos.add(
                        PhotoItem(
                            id = contentUri.toString(),
                            uri = contentUri,
                            displayName = name,
                            folderPath = folderPath,
                            folderName = folderPath.substringAfterLast('/'),
                            sizeBytes = size,
                            dateModifiedMillis = effectiveMod,
                            dateTakenMillis = takenMillis.takeIf { it > 0L },
                            mimeType = mime.ifBlank { inferMimeType(name) },
                            width = width,
                            height = height,
                            mediaType = MediaType.VIDEO,
                            durationMillis = duration,
                            source = PhotoSource.MEDIA_STORE_CAMERA
                        )
                    )
                }
            }
        }
    }

    private fun resolveMediaStoreFolderPath(
        cursor: android.database.Cursor,
        relPathIdx: Int,
        dataIdx: Int,
        fallback: String
    ): String {
        if (relPathIdx >= 0) {
            val raw = cursor.getString(relPathIdx).orEmpty().trim('/')
            if (raw.isNotBlank()) return raw
        }
        if (dataIdx >= 0) {
            val filePath = cursor.getString(dataIdx).orEmpty()
            val parent = File(filePath).parentFile?.absolutePath.orEmpty()
            @Suppress("DEPRECATION")
            val rootPath = Environment.getExternalStorageDirectory()?.absolutePath.orEmpty()
            val rel = if (rootPath.isNotBlank() && parent.startsWith(rootPath)) {
                parent.removePrefix(rootPath).trim('/')
            } else {
                File(filePath).parentFile?.name.orEmpty()
            }
            if (rel.isNotBlank()) return rel
        }
        return fallback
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
                var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Media"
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

            val (rawName, size, mime) = meta
            val name = GooglePhotosBridge.stripCacheHashPrefix(rawName)
            val isVideo = isVideoFile(mime, name)
            val key = "imported|$uriStr"
            if (dedupeKeys.add(key)) {
                addedAny = true
                val cacheKey = buildTimestampCacheKey(uriStr, size, 0L)
                val cachedTaken = originalTimestampCache[cacheKey]?.takeIf { it > 0L }
                val cachedVideoMeta = if (isVideo) videoMetaCache[cacheKey] else null
                collectedPhotos.add(
                    PhotoItem(
                        id = uriStr,
                        uri = uri,
                        displayName = name,
                        folderPath = folderPath,
                        folderName = folderPath,
                        sizeBytes = size,
                        dateModifiedMillis = cachedVideoMeta?.dateTakenMillis ?: cachedTaken ?: System.currentTimeMillis(),
                        dateTakenMillis = cachedVideoMeta?.dateTakenMillis ?: cachedTaken,
                        mimeType = mime,
                        width = cachedVideoMeta?.width ?: 0,
                        height = cachedVideoMeta?.height ?: 0,
                        mediaType = if (isVideo) MediaType.VIDEO else MediaType.PHOTO,
                        durationMillis = cachedVideoMeta?.durationMillis ?: 0L,
                        source = PhotoSource.PHOTO_PICKER
                    )
                )
            }
        }
        if (addedAny) {
            discoveredFolderPaths.add(folderPath)
        }
    }

    private fun scanGooglePhotosMedia(
        resolver: ContentResolver,
        googlePhotosUris: Set<String>,
        collectedPhotos: MutableList<PhotoItem>,
        dedupeKeys: MutableSet<String>,
        discoveredFolderPaths: MutableSet<String>
    ) {
        val folderPath = GooglePhotosBridge.GOOGLE_PHOTOS_FOLDER
        var addedAny = false
        for (uriStr in googlePhotosUris) {
            val uri = Uri.parse(uriStr)
            val meta = runCatching {
                var name = uri.lastPathSegment?.substringAfterLast('/') ?: "GPhoto"
                var size = 0L
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (nIdx >= 0 && !c.isNull(nIdx)) name = c.getString(nIdx)
                        if (sIdx >= 0 && !c.isNull(sIdx)) size = c.getLong(sIdx)
                    }
                }
                if (size <= 0L) {
                    resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length > 0L) size = afd.length
                    }
                }
                val mime = resolver.getType(uri) ?: inferMimeType(name)
                Triple(name, size, mime)
            }.getOrNull() ?: continue

            val (rawName, size, mime) = meta
            val name = GooglePhotosBridge.stripCacheHashPrefix(rawName)
            val isVideo = isVideoFile(mime, name)
            val key = "google_photos|$uriStr"
            if (dedupeKeys.add(key)) {
                addedAny = true
                val cacheKey = buildTimestampCacheKey(uriStr, size, 0L)
                val cachedTaken = originalTimestampCache[cacheKey]?.takeIf { it > 0L }
                val cachedVideoMeta = if (isVideo) videoMetaCache[cacheKey] else null
                collectedPhotos.add(
                    PhotoItem(
                        id = uriStr,
                        uri = uri,
                        displayName = name,
                        folderPath = folderPath,
                        folderName = folderPath,
                        sizeBytes = size,
                        dateModifiedMillis = cachedVideoMeta?.dateTakenMillis ?: cachedTaken ?: System.currentTimeMillis(),
                        dateTakenMillis = cachedVideoMeta?.dateTakenMillis ?: cachedTaken,
                        mimeType = mime,
                        width = cachedVideoMeta?.width ?: 0,
                        height = cachedVideoMeta?.height ?: 0,
                        mediaType = if (isVideo) MediaType.VIDEO else MediaType.PHOTO,
                        durationMillis = cachedVideoMeta?.durationMillis ?: 0L,
                        source = PhotoSource.GOOGLE_PHOTOS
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

    fun createVideoCaptureUri(): Uri? {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "VID_${timestamp}.mp4"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/Camera")
            }
            runCatching {
                context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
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

    suspend fun saveEditedPhoto(
        bitmap: Bitmap,
        sourceDisplayName: String,
        suffix: String = "EDIT"
    ): Uri? =
        withContext(Dispatchers.IO) {
            val cleanBase = sourceDisplayName
                .substringBeforeLast('.')
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .take(36)
                .ifBlank { "IMG" }
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "${cleanBase}_${suffix}_${timestamp}.jpg"

            val safeBitmap = if (bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                bitmap
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/Camera")
                    put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val insertedUri = runCatching {
                    resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                }.getOrNull() ?: return@withContext null

                val saved = runCatching {
                    resolver.openOutputStream(insertedUri)?.use { out ->
                        safeBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                    } == true
                }.getOrDefault(false)

                if (saved) {
                    val finalizeValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    runCatching { resolver.update(insertedUri, finalizeValues, null, null) }
                    insertedUri
                } else {
                    deletePendingUriIfEmpty(insertedUri)
                    null
                }
            } else {
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
                    }
                    val resolver = context.contentResolver
                    val insertedUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@runCatching null
                    val wrote = resolver.openOutputStream(insertedUri)?.use { out ->
                        safeBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                    } == true
                    if (wrote) insertedUri else {
                        deletePendingUriIfEmpty(insertedUri)
                        null
                    }
                }.getOrNull()
            }
        }

    /**
     * Losslessly copies a photo or video into a destination relative folder (e.g. `Pictures/Favorites`, `DCIM/Camera`),
     * preserving original EXIF / GPS / Ultra HDR gainmap bytes.
     */
    suspend fun copyPhotoToFolder(
        photo: PhotoItem,
        destinationFolderPath: String
    ): Uri? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val isVideo = photo.isVideo
        val relativePath = normalizeDestinationRelativePath(destinationFolderPath, isVideo)
        val mime = photo.mimeType.ifBlank {
            if (isVideo) "video/mp4" else inferMimeType(photo.displayName)
        }
        val cleanName = photo.displayName
            .substringAfterLast('/')
            .ifBlank { if (isVideo) "VID_${System.currentTimeMillis()}.mp4" else "IMG_${System.currentTimeMillis()}.jpg" }

        val sourceUri = resolveOriginalLocationUri(context, photo.uri)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, cleanName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                if (photo.effectiveOriginalTimestampMillis > 0L) {
                    put(MediaStore.MediaColumns.DATE_TAKEN, photo.effectiveOriginalTimestampMillis)
                }
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val insertedUri = runCatching {
                resolver.insert(collection, values)
            }.onFailure { err ->
                AppLogger.e(AppLogCategory.MEDIA, "CameraScanner", "Failed to create destination entry in $relativePath", err)
            }.getOrNull() ?: return@withContext null

            val copied = runCatching {
                val inputStream = resolver.openInputStream(sourceUri)
                    ?: resolver.openInputStream(photo.uri)
                    ?: return@runCatching false
                inputStream.use { input ->
                    resolver.openOutputStream(insertedUri)?.use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                        output.flush()
                        true
                    } ?: false
                }
            }.onFailure { err ->
                AppLogger.e(AppLogCategory.MEDIA, "CameraScanner", "Failed streaming bytes for $cleanName to $relativePath", err)
            }.getOrDefault(false)

            if (copied) {
                val finalizeValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                runCatching { resolver.update(insertedUri, finalizeValues, null, null) }
                insertedUri
            } else {
                deletePendingUriIfEmpty(insertedUri)
                null
            }
        } else {
            runCatching {
                val collection = if (isVideo) {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, cleanName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    if (photo.effectiveOriginalTimestampMillis > 0L) {
                        put(MediaStore.MediaColumns.DATE_TAKEN, photo.effectiveOriginalTimestampMillis)
                    }
                }
                val insertedUri = resolver.insert(collection, values) ?: return@runCatching null
                val wrote = resolver.openInputStream(photo.uri)?.use { input ->
                    resolver.openOutputStream(insertedUri)?.use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                        output.flush()
                        true
                    } ?: false
                } ?: false
                if (wrote) insertedUri else {
                    deletePendingUriIfEmpty(insertedUri)
                    null
                }
            }.getOrNull()
        }
    }

    data class DeleteOutcome(
        val deletedIds: Set<String>,
        val removedImportedUris: Set<String>,
        val removedGooglePhotosUris: Set<String> = emptySet(),
        val failedCount: Int,
        val requiresMediaStoreConsentUris: List<Uri>
    )

    suspend fun deletePhotos(photos: List<PhotoItem>): DeleteOutcome = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val deletedIds = mutableSetOf<String>()
        val removedImportedUris = mutableSetOf<String>()
        val removedGooglePhotosUris = mutableSetOf<String>()
        val pendingConsentUris = mutableListOf<Uri>()
        var failedCount = 0

        for (photo in photos) {
            when (photo.source) {
                PhotoSource.PHOTO_PICKER -> {
                    removedImportedUris.add(photo.id)
                    deletedIds.add(photo.id)
                    GooglePhotosBridge.deleteMaterializedFileIfOwned(context, photo.id)
                }

                PhotoSource.GOOGLE_PHOTOS -> {
                    removedGooglePhotosUris.add(photo.id)
                    deletedIds.add(photo.id)
                    GooglePhotosBridge.deleteMaterializedFileIfOwned(context, photo.id)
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
            removedGooglePhotosUris = removedGooglePhotosUris,
            failedCount = failedCount,
            requiresMediaStoreConsentUris = pendingConsentUris
        )
    }

    suspend fun resolveMediaMetadata(photos: List<PhotoItem>): Map<String, ResolvedMediaMeta> =
        withContext(Dispatchers.IO) {
            val resolved = HashMap<String, ResolvedMediaMeta>()
            for (item in photos) {
                val useZeroModKey = item.source == PhotoSource.PHOTO_PICKER ||
                    item.source == PhotoSource.GOOGLE_PHOTOS
                if (item.isVideo) {
                    val needsVideoMeta = item.durationMillis <= 0L ||
                        item.dateTakenMillis == null ||
                        item.dateTakenMillis <= 0L ||
                        item.width <= 0 ||
                        item.height <= 0
                    if (!needsVideoMeta) continue

                    val cacheKey = buildTimestampCacheKey(
                        item.id,
                        item.sizeBytes,
                        if (useZeroModKey) 0L else item.dateModifiedMillis
                    )
                    val cached = videoMetaCache[cacheKey]
                    if (cached != null) {
                        resolved[item.id] = cached
                        continue
                    }

                    val extracted = readQuickVideoMeta(item.uri)
                    videoMetaCache[cacheKey] = extracted
                    if (extracted.durationMillis != null || extracted.dateTakenMillis != null || extracted.width > 0) {
                        resolved[item.id] = extracted
                    }
                } else {
                    if (item.dateTakenMillis != null && item.dateTakenMillis > 0L) continue
                    val cacheKey = buildTimestampCacheKey(
                        item.id,
                        item.sizeBytes,
                        if (useZeroModKey) 0L else item.dateModifiedMillis
                    )
                    val cached = originalTimestampCache[cacheKey]
                    if (cached != null) {
                        if (cached > 0L) resolved[item.id] = ResolvedMediaMeta(dateTakenMillis = cached)
                        continue
                    }
                    val parsed = readOriginalTimestampMillis(item.uri) ?: -1L
                    originalTimestampCache[cacheKey] = parsed
                    if (parsed > 0L) {
                        resolved[item.id] = ResolvedMediaMeta(dateTakenMillis = parsed)
                    }
                }
            }
            resolved
        }

    private fun readQuickVideoMeta(uri: Uri): ResolvedMediaMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            val (w, h) = if (rotation == 90 || rotation == 270) rawH to rawW else rawW to rawH
            val rawDate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
            val takenMillis = rawDate?.let { parseVideoDateMillis(it) }
            ResolvedMediaMeta(
                dateTakenMillis = takenMillis,
                durationMillis = duration,
                width = w,
                height = h
            )
        } catch (_: Throwable) {
            ResolvedMediaMeta()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun readOriginalTimestampMillis(uri: Uri): Long? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val rawDate = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?.takeIf { it.isNotBlank() }
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED)?.takeIf { it.isNotBlank() }
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)?.takeIf { it.isNotBlank() }
                    ?: return@use null

                val offset = exif.getAttribute("OffsetTimeOriginal")
                    ?.takeIf { it.isNotBlank() }
                    ?: exif.getAttribute("OffsetTimeDigitized")?.takeIf { it.isNotBlank() }
                    ?: exif.getAttribute("OffsetTime")?.takeIf { it.isNotBlank() }

                val subSec = exif.getAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL)
                    ?.takeIf { it.isNotBlank() }
                    ?: exif.getAttribute(ExifInterface.TAG_SUBSEC_TIME_DIGITIZED)?.takeIf { it.isNotBlank() }

                parseExifDateTimeMillis(rawDate, offset, subSec)
            }
        }.getOrNull()
    }

    private fun parseExifDateTimeMillis(
        rawDate: String,
        offset: String?,
        subSec: String?
    ): Long? {
        val cleaned = rawDate.trim()
        if (cleaned.startsWith("0000:00:00")) return null

        val baseMillis = if (!offset.isNullOrBlank()) {
            runCatching {
                val fmt = SimpleDateFormat("yyyy:MM:dd HH:mm:ssXXX", Locale.US)
                fmt.parse("$cleaned${offset.trim()}")?.time
            }.getOrNull()
        } else {
            null
        } ?: runCatching {
            val fmt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }
            fmt.parse(cleaned)?.time
        }.getOrNull() ?: return null

        val subMillis = subSec?.filter { it.isDigit() }
            ?.take(3)
            ?.padEnd(3, '0')
            ?.toLongOrNull()
            ?: 0L

        return baseMillis + subMillis
    }

    private fun buildTimestampCacheKey(id: String, sizeBytes: Long, modifiedMillis: Long): String {
        return "$id|$sizeBytes|$modifiedMillis"
    }

    @Suppress("DEPRECATION")
    suspend fun readExifDetails(photo: PhotoItem): PhotoExifDetails = withContext(Dispatchers.IO) {
        if (photo.isVideo) {
            return@withContext readVideoDetails(photo)
        }

        var width = photo.width
        var height = photo.height
        var make: String? = null
        var model: String? = null
        var lensModel: String? = null
        var fNumber: String? = null
        var exposure: String? = null
        var iso: String? = null
        var focalLength: String? = null
        var dateTaken: String? = null
        var dateTakenMillis: Long? = photo.dateTakenMillis
        var latitude: Double? = null
        var longitude: Double? = null

        val exifUri = resolveOriginalLocationUri(context, photo.uri)
        runCatching {
            val stream = runCatching { context.contentResolver.openInputStream(exifUri) }.getOrNull()
                ?: context.contentResolver.openInputStream(photo.uri)
            stream?.use { input ->
                val exif = ExifInterface(input)
                val exifW = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                val exifH = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
                if (exifW > 0 && exifH > 0) {
                    width = exifW
                    height = exifH
                }
                make = exif.getAttribute(ExifInterface.TAG_MAKE)
                model = exif.getAttribute(ExifInterface.TAG_MODEL)
                lensModel = exif.getAttribute("LensModel")?.takeIf { it.isNotBlank() }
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
                    ?.takeIf { it.isNotBlank() }
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED)?.takeIf { it.isNotBlank() }
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)?.takeIf { it.isNotBlank() }

                if (dateTaken != null) {
                    val offset = exif.getAttribute("OffsetTimeOriginal")
                        ?.takeIf { it.isNotBlank() }
                        ?: exif.getAttribute("OffsetTimeDigitized")?.takeIf { it.isNotBlank() }
                        ?: exif.getAttribute("OffsetTime")?.takeIf { it.isNotBlank() }
                    val subSec = exif.getAttribute(ExifInterface.TAG_SUBSEC_TIME_ORIGINAL)
                        ?.takeIf { it.isNotBlank() }
                    parseExifDateTimeMillis(dateTaken!!, offset, subSec)?.let {
                        dateTakenMillis = it
                    }
                }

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

        val locationLabel = if (latitude != null && longitude != null) {
            reverseGeocodeLabel(latitude!!, longitude!!)
        } else {
            null
        }

        val (isUltraHdr, hdrBoostLabel) = HdrImageUtils.probeUltraHdrInfo(context, photo.uri)

        PhotoExifDetails(
            photoId = photo.id,
            isVideo = false,
            width = width,
            height = height,
            cameraMake = make,
            cameraModel = model,
            lensModel = lensModel,
            fNumber = fNumber,
            exposureTime = exposure,
            iso = iso,
            focalLength = focalLength,
            dateTaken = dateTaken,
            dateTakenMillis = dateTakenMillis,
            latitude = latitude,
            longitude = longitude,
            locationLabel = locationLabel,
            isUltraHdr = isUltraHdr,
            hdrBoostLabel = hdrBoostLabel
        )
    }

    private fun readVideoDetails(video: PhotoItem): PhotoExifDetails {
        var width = video.width
        var height = video.height
        var durationMillis = video.durationMillis
        var dateTaken: String? = null
        var dateTakenMillis: Long? = video.dateTakenMillis
        var latitude: Double? = null
        var longitude: Double? = null
        var frameRate: String? = null
        var bitrateKbps: Int? = null
        var deviceLabel: String? = null

        val retriever = MediaMetadataRetriever()
        try {
            val videoUri = resolveOriginalLocationUri(context, video.uri)
            try {
                retriever.setDataSource(context, videoUri)
            } catch (_: Throwable) {
                retriever.setDataSource(context, video.uri)
            }

            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
                ?.let { durationMillis = it }

            val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rawW > 0 && rawH > 0) {
                if (rotation == 90 || rotation == 270) {
                    width = rawH
                    height = rawW
                } else {
                    width = rawW
                    height = rawH
                }
            }

            dateTaken = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
                ?.takeIf { it.isNotBlank() }
            dateTaken?.let { raw ->
                parseVideoDateMillis(raw)?.let { dateTakenMillis = it }
            }

            val captureFps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                ?.toDoubleOrNull()
                ?.takeIf { it > 0.0 }
            if (captureFps != null) {
                frameRate = "${captureFps.roundToInt()} fps"
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && durationMillis > 0L) {
                val frameCount = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                    ?.toLongOrNull()
                if (frameCount != null && frameCount > 0L) {
                    val fps = (frameCount * 1000.0 / durationMillis).roundToInt()
                    if (fps in 1..480) {
                        frameRate = "$fps fps"
                    }
                }
            }

            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
                ?.let { bitrateKbps = (it / 1000L).toInt() }

            deviceLabel = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_WRITER)
                ?.takeIf { it.isNotBlank() }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_AUTHOR)
                    ?.takeIf { it.isNotBlank() }

            val rawLocation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
            if (!rawLocation.isNullOrBlank()) {
                parseIso6709Location(rawLocation)?.let { (lat, lng) ->
                    latitude = lat
                    longitude = lng
                }
            }
        } catch (_: Throwable) {
            // Gracefully return partial metadata if retriever fails on an exotic container
        } finally {
            runCatching { retriever.release() }
        }

        val locationLabel = if (latitude != null && longitude != null) {
            reverseGeocodeLabel(latitude!!, longitude!!)
        } else {
            null
        }

        return PhotoExifDetails(
            photoId = video.id,
            isVideo = true,
            width = width,
            height = height,
            durationMillis = durationMillis,
            frameRate = frameRate,
            bitrateKbps = bitrateKbps,
            cameraModel = deviceLabel,
            dateTaken = dateTaken,
            dateTakenMillis = dateTakenMillis,
            latitude = latitude,
            longitude = longitude,
            locationLabel = locationLabel
        )
    }

    private fun parseIso6709Location(raw: String): Pair<Double, Double>? {
        val regex = Regex("""([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""")
        val match = regex.find(raw.trim()) ?: return null
        val lat = match.groupValues.getOrNull(1)?.toDoubleOrNull() ?: return null
        val lng = match.groupValues.getOrNull(2)?.toDoubleOrNull() ?: return null
        if (lat.isNaN() || lng.isNaN() || (lat == 0.0 && lng == 0.0)) return null
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
        return lat to lng
    }

    private fun parseVideoDateMillis(raw: String): Long? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty() || cleaned.startsWith("1904")) return null
        val patterns = listOf(
            "yyyyMMdd'T'HHmmss.SSS'Z'" to true,
            "yyyyMMdd'T'HHmmss'Z'" to true,
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'" to true,
            "yyyy-MM-dd'T'HH:mm:ss'Z'" to true,
            "yyyy-MM-dd'T'HH:mm:ssXXX" to false,
            "yyyyMMdd HHmmss" to false,
            "yyyy-MM-dd HH:mm:ss" to false
        )
        for ((pattern, isUtc) in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    if (isUtc) timeZone = TimeZone.getTimeZone("UTC")
                }.parse(cleaned)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return null
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocodeLabel(latitude: Double, longitude: Double): String? {
        if (!Geocoder.isPresent()) return null
        return runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            val addr = addresses?.firstOrNull() ?: return@runCatching null
            val parts = listOfNotNull(
                addr.subLocality?.takeIf { it.isNotBlank() } ?: addr.thoroughfare?.takeIf { it.isNotBlank() },
                addr.locality?.takeIf { it.isNotBlank() } ?: addr.subAdminArea?.takeIf { it.isNotBlank() },
                addr.adminArea?.takeIf { it.isNotBlank() },
                addr.countryName?.takeIf { it.isNotBlank() }
            ).distinct()
            parts.take(3).joinToString(", ").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun isImageFile(mimeType: String, displayName: String): Boolean {
        if (mimeType.startsWith("image/", ignoreCase = true)) return true
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        return ext in IMAGE_EXTENSIONS
    }

    private fun isVideoFile(mimeType: String, displayName: String): Boolean {
        if (mimeType.startsWith("video/", ignoreCase = true)) return true
        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        return ext in VIDEO_EXTENSIONS
    }

    private fun inferMimeType(displayName: String): String {
        return when (displayName.substringAfterLast('.', "").lowercase(Locale.US)) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            "heic", "heif" -> "image/heic"
            "gif" -> "image/gif"
            "dng" -> "image/x-adobe-dng"
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            "avi" -> "video/x-msvideo"
            "ts", "mts" -> "video/mp2t"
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
