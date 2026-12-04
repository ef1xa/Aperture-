package com.example.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import java.io.File
import java.security.MessageDigest
import java.util.Locale

object GooglePhotosBridge {

    const val GOOGLE_PHOTOS_PACKAGE = "com.google.android.apps.photos"
    const val GOOGLE_PHOTOS_FOLDER = "Google Photos"
    private const val CACHE_DIR_NAME = "google_photos"
    private const val TAG = "GooglePhotosBridge"

    fun isGooglePhotosInstalled(context: Context): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    GOOGLE_PHOTOS_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(GOOGLE_PHOTOS_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun isGooglePhotosCloudUri(uri: Uri): Boolean {
        val authority = uri.authority.orEmpty().lowercase(Locale.US)
        val raw = uri.toString().lowercase(Locale.US)
        return authority.contains("com.google.android.apps.photos") ||
            raw.contains("/media/picker") ||
            raw.contains("google_photos_cache") ||
            raw.contains("/google_photos/")
    }

    fun buildGooglePhotosPickerIntent(context: Context): Intent? {
        if (!isGooglePhotosInstalled(context)) return null
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addCategory(Intent.CATEGORY_OPENABLE)
            setPackage(GOOGLE_PHOTOS_PACKAGE)
        }
        return if (intent.resolveActivity(context.packageManager) != null) {
            intent
        } else {
            null
        }
    }

    fun buildCloudMediaSettingsIntent(context: Context): Intent? {
        val settingsAction = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            MediaStore.ACTION_PICK_IMAGES_SETTINGS
        } else {
            "android.provider.MediaStore.ACTION_PICK_IMAGES_SETTINGS"
        }
        val settingsIntent = Intent(settingsAction)
        return if (settingsIntent.resolveActivity(context.packageManager) != null) {
            settingsIntent
        } else {
            null
        }
    }

    fun extractUrisFromIntent(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val result = LinkedHashSet<Uri>()

        intent.data?.let { result.add(it) }

        val clipData = intent.clipData
        if (clipData != null) {
            for (i in 0 until clipData.itemCount) {
                clipData.getItemAt(i)?.uri?.let { result.add(it) }
            }
        }

        when (intent.action) {
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                streamUri?.let { result.add(it) }
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                @Suppress("DEPRECATION")
                val streamUris: ArrayList<Uri>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                streamUris?.forEach { result.add(it) }
            }
        }

        return result.toList()
    }

    fun persistOrMaterializeUri(context: Context, uri: Uri): String? {
        val resolver = context.contentResolver

        // Try persistable read grant first when it is a durable system/SAF/MediaPicker URI
        val isPhotosProvider = uri.authority.orEmpty()
            .lowercase(Locale.US)
            .contains("com.google.android.apps.photos")

        if (uri.scheme == ContentResolver.SCHEME_CONTENT && !isPhotosProvider) {
            val persisted = runCatching {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                true
            }.getOrDefault(false)
            if (persisted) {
                AppLogger.d(AppLogCategory.GOOGLE_PHOTOS, TAG, "Persisted URI permission directly: $uri")
                return uri.toString()
            }
        }

        // Materialize a durable local copy in filesDir/google_photos/ for transient Google Photos grants
        return runCatching {
            var displayName: String? = null
            var reportedSize = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !c.isNull(nameIdx)) displayName = c.getString(nameIdx)
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) reportedSize = c.getLong(sizeIdx)
                }
            }

            val mime = resolver.getType(uri).orEmpty()
            val extFromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
                ?.takeIf { it.isNotBlank() }
            val fallbackName = uri.lastPathSegment?.substringAfterLast('/')
                ?.takeIf { it.isNotBlank() && !it.contains(':') }
                ?: "GPhoto"
            val rawName = (displayName?.takeIf { it.isNotBlank() } ?: fallbackName)
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
            val finalBaseName = if (rawName.contains('.')) {
                rawName
            } else if (extFromMime != null) {
                "$rawName.$extFromMime"
            } else {
                "$rawName.jpg"
            }

            val hashPrefix = sha256Short("${uri}|$reportedSize|$finalBaseName")
            val dir = File(context.filesDir, CACHE_DIR_NAME).apply { mkdirs() }
            val destFile = File(dir, "${hashPrefix}_$finalBaseName")

            if (!destFile.exists() || destFile.length() == 0L) {
                resolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                } ?: return@runCatching null
            }

            if (destFile.length() <= 0L) {
                runCatching { destFile.delete() }
                return@runCatching null
            }

            val providerUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destFile
            )
            AppLogger.i(
                AppLogCategory.GOOGLE_PHOTOS,
                TAG,
                "Materialized Google Photos item locally: ${destFile.name} (${destFile.length()} bytes)"
            )
            providerUri.toString()
        }.onFailure { err ->
            AppLogger.e(AppLogCategory.GOOGLE_PHOTOS, TAG, "Failed to import Google Photos URI: $uri", err)
        }.getOrNull()
    }

    fun materializeLocalFileToCache(
        context: Context,
        sourceFile: File,
        displayName: String
    ): String? {
        if (!sourceFile.exists() || sourceFile.length() <= 0L) return null
        return runCatching {
            val safeBase = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "GPhoto.jpg" }
            val hashPrefix = sha256Short("${sourceFile.absolutePath}|${sourceFile.length()}|${System.currentTimeMillis()}")
            val dir = File(context.filesDir, CACHE_DIR_NAME).apply { mkdirs() }
            val destFile = File(dir, "${hashPrefix}_$safeBase")
            sourceFile.inputStream().use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                destFile
            ).toString()
        }.onFailure { err ->
            AppLogger.e(AppLogCategory.GOOGLE_PHOTOS, TAG, "Failed restoring materialized Google Photos file", err)
        }.getOrNull()
    }

    fun exportPhotosToGooglePhotos(context: Context, photos: List<PhotoItem>): Boolean {
        if (photos.isEmpty()) return false
        val shareUris = photos.mapNotNull { photo ->
            if (photo.uri.scheme == ContentResolver.SCHEME_FILE) {
                val path = photo.uri.path ?: return@mapNotNull null
                runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
                }.getOrNull()
            } else {
                photo.uri
            }
        }
        if (shareUris.isEmpty()) return false

        val hasPhotos = photos.any { !it.isVideo }
        val hasVideos = photos.any { it.isVideo }
        val mime = when {
            hasPhotos && hasVideos -> "*/*"
            photos.size == 1 -> photos.first().mimeType.ifBlank {
                if (photos.first().isVideo) "video/*" else "image/*"
            }
            hasVideos -> "video/*"
            else -> "image/*"
        }

        val intent = if (shareUris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, shareUris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mime
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(shareUris))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        if (isGooglePhotosInstalled(context)) {
            val directIntent = Intent(intent).apply {
                setPackage(GOOGLE_PHOTOS_PACKAGE)
            }
            if (runCatching { context.startActivity(directIntent); true }.getOrDefault(false)) {
                AppLogger.i(
                    AppLogCategory.GOOGLE_PHOTOS,
                    TAG,
                    "Exported ${shareUris.size} item(s) to Google Photos (${intent.action})"
                )
                return true
            }
        }

        return runCatching {
            context.startActivity(Intent.createChooser(intent, "Export to Google Photos"))
            AppLogger.i(
                AppLogCategory.GOOGLE_PHOTOS,
                TAG,
                "Opened chooser to export ${shareUris.size} item(s) to Google Photos"
            )
            true
        }.onFailure { err ->
            AppLogger.e(AppLogCategory.GOOGLE_PHOTOS, TAG, "Failed to export media to Google Photos", err)
        }.getOrDefault(false)
    }

    fun openGooglePhotosApp(context: Context): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(GOOGLE_PHOTOS_PACKAGE)
            ?: return false
        return runCatching {
            context.startActivity(launchIntent)
            AppLogger.i(AppLogCategory.GOOGLE_PHOTOS, TAG, "Launched Google Photos app")
            true
        }.getOrDefault(false)
    }

    fun deleteMaterializedFileIfOwned(context: Context, uriString: String) {
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.authority == "${context.packageName}.fileprovider") {
                val segment = uri.lastPathSegment ?: return@runCatching
                val candidate = File(File(context.filesDir, CACHE_DIR_NAME), segment)
                if (candidate.exists()) {
                    candidate.delete()
                }
            }
        }
    }

    fun stripCacheHashPrefix(fileName: String): String {
        val match = Regex("^[0-9a-f]{10}_(.+)$").matchEntire(fileName)
        return match?.groupValues?.getOrNull(1) ?: fileName
    }

    fun openInGooglePhotos(context: Context, photo: PhotoItem): Boolean {
        val targetUri = if (photo.uri.scheme == ContentResolver.SCHEME_FILE) {
            val path = photo.uri.path ?: return false
            runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
            }.getOrNull() ?: return false
        } else {
            photo.uri
        }

        val mime = photo.mimeType.ifBlank {
            if (photo.isVideo) "video/*" else "image/*"
        }

        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(targetUri, mime)
            setPackage(GOOGLE_PHOTOS_PACKAGE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (runCatching { context.startActivity(viewIntent); true }.getOrDefault(false)) {
            AppLogger.i(AppLogCategory.GOOGLE_PHOTOS, TAG, "Opened ${photo.displayName} in Google Photos (ACTION_VIEW)")
            return true
        }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, targetUri)
            setPackage(GOOGLE_PHOTOS_PACKAGE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (runCatching { context.startActivity(sendIntent); true }.getOrDefault(false)) {
            AppLogger.i(AppLogCategory.GOOGLE_PHOTOS, TAG, "Sent ${photo.displayName} to Google Photos (ACTION_SEND)")
            return true
        }

        val genericView = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(targetUri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(genericView, "Open in Google Photos"))
            true
        }.getOrDefault(false)
    }

    private fun sha256Short(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(5).joinToString("") { "%02x".format(it) }
    }
}
