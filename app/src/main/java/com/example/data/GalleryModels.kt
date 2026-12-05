package com.example.data

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.example.R

enum class GalleryViewMode(@StringRes val labelRes: Int) {
    GRID_STANDARD(R.string.view_grid_standard),
    GRID_COMPACT(R.string.view_grid_compact),
    GRID_COMFORTABLE(R.string.view_grid_comfortable),
    MASONRY(R.string.view_masonry),
    LIST(R.string.view_list)
}

enum class SortOrder(@StringRes val labelRes: Int) {
    DATE_TAKEN_NEWEST(R.string.sort_taken_newest),
    DATE_TAKEN_OLDEST(R.string.sort_taken_oldest),
    NEWEST(R.string.sort_newest),
    OLDEST(R.string.sort_oldest),
    NAME_ASC(R.string.sort_name_asc),
    NAME_DESC(R.string.sort_name_desc),
    SIZE_DESC(R.string.sort_size_desc),
    SIZE_ASC(R.string.sort_size_asc);

    val isChronological: Boolean
        get() = this == DATE_TAKEN_NEWEST || this == DATE_TAKEN_OLDEST || this == NEWEST || this == OLDEST

    val usesOriginalTimestamp: Boolean
        get() = this == DATE_TAKEN_NEWEST || this == DATE_TAKEN_OLDEST
}

enum class MediaType {
    PHOTO,
    VIDEO
}

enum class MediaFilter(@StringRes val labelRes: Int) {
    ALL(R.string.filter_all_media),
    PHOTOS(R.string.filter_photos_only),
    VIDEOS(R.string.filter_videos_only)
}

enum class PhotoSource {
    CAMERA_FOLDER_SAF,
    MEDIA_STORE_CAMERA,
    PHOTO_PICKER,
    GOOGLE_PHOTOS
}

enum class MainDestination(@StringRes val labelRes: Int) {
    GALLERY(R.string.nav_gallery),
    FOLDERS(R.string.nav_folders)
}

enum class MediaStorageAccess {
    NONE,
    PARTIAL,
    FULL
}

@Immutable
data class PhotoItem(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val folderPath: String,
    val folderName: String,
    val sizeBytes: Long,
    val dateModifiedMillis: Long,
    val dateTakenMillis: Long? = null,
    val mimeType: String,
    val width: Int = 0,
    val height: Int = 0,
    val mediaType: MediaType = MediaType.PHOTO,
    val durationMillis: Long = 0L,
    val source: PhotoSource
) {
    val isVideo: Boolean
        get() = mediaType == MediaType.VIDEO

    val effectiveOriginalTimestampMillis: Long
        get() = dateTakenMillis?.takeIf { it > 0L } ?: dateModifiedMillis

    val aspectRatioHint: Float
        get() = if (width > 0 && height > 0) {
            (width.toFloat() / height.toFloat()).coerceIn(0.62f, 1.65f)
        } else {
            // Deterministic editorial ratio variation for masonry when dimensions aren't indexed yet
            val ratios = floatArrayOf(0.78f, 1.0f, 1.25f, 0.85f, 1.15f, 0.72f)
            ratios[(displayName.hashCode().and(Int.MAX_VALUE)) % ratios.size]
        }
}

@Immutable
data class ScannedFolder(
    val path: String,
    val name: String,
    val photoCount: Int,
    val videoCount: Int = 0,
    val totalSizeBytes: Long,
    val coverUri: Uri?,
    val coverIsVideo: Boolean = false,
    val lastModifiedMillis: Long,
    val isDefaultCameraRoot: Boolean,
    val isSubfolderOfCamera: Boolean
)

data class ConnectedTreeRoot(
    val uriString: String,
    val displayPath: String,
    val isDefaultCamera: Boolean,
    val isPermissionValid: Boolean
)

data class ScanProgress(
    val isScanning: Boolean = false,
    val currentFolder: String = "",
    val foldersScanned: Int = 0,
    val photosFound: Int = 0,
    val lastScanTimestampMillis: Long = 0L,
    val lastScanDurationMs: Long = 0L
)

@Immutable
data class PhotoExifDetails(
    val photoId: String = "",
    val isVideo: Boolean = false,
    val width: Int = 0,
    val height: Int = 0,
    val durationMillis: Long = 0L,
    val frameRate: String? = null,
    val bitrateKbps: Int? = null,
    val cameraMake: String? = null,
    val cameraModel: String? = null,
    val lensModel: String? = null,
    val fNumber: String? = null,
    val exposureTime: String? = null,
    val iso: String? = null,
    val focalLength: String? = null,
    val dateTaken: String? = null,
    val dateTakenMillis: Long? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationLabel: String? = null,
    val isUltraHdr: Boolean = false,
    val hdrBoostLabel: String? = null
) {
    val hasLocation: Boolean
        get() = latitude != null && longitude != null && !latitude.isNaN() && !longitude.isNaN()

    val formattedCoordinates: String?
        get() {
            val lat = latitude ?: return null
            val lng = longitude ?: return null
            val latDir = if (lat >= 0) "N" else "S"
            val lngDir = if (lng >= 0) "E" else "W"
            return String.format(
                java.util.Locale.US,
                "%.4f° %s, %.4f° %s",
                kotlin.math.abs(lat),
                latDir,
                kotlin.math.abs(lng),
                lngDir
            )
        }

    val hasCameraData: Boolean
        get() = !cameraMake.isNullOrBlank() ||
            !cameraModel.isNullOrBlank() ||
            !fNumber.isNullOrBlank() ||
            !exposureTime.isNullOrBlank() ||
            !iso.isNullOrBlank() ||
            !focalLength.isNullOrBlank()

    val formattedCamera: String?
        get() {
            val make = cameraMake?.trim().orEmpty()
            val model = cameraModel?.trim().orEmpty()
            return when {
                model.isBlank() && make.isBlank() -> null
                make.isNotBlank() && model.startsWith(make, ignoreCase = true) -> model
                make.isNotBlank() && model.NotBlankOrEmpty() -> "$make $model"
                else -> model.ifBlank { make }
            }
        }

    val formattedExposureLine: String?
        get() {
            val parts = buildList {
                focalLength?.let { add(it) }
                fNumber?.let { add(it) }
                exposureTime?.let { add(it) }
                iso?.let { add("ISO $it") }
            }
            return parts.takeIf { it.isNotEmpty() }?.joinToString("  •  ")
        }
}

private fun String.NotBlankOrEmpty(): Boolean = isNotBlank()

data class ScanResult(
    val photos: List<PhotoItem>,
    val folders: List<ScannedFolder>,
    val roots: List<ConnectedTreeRoot>,
    val foldersScannedCount: Int,
    val durationMs: Long,
    val filteredLowQualityCount: Int = 0
)
