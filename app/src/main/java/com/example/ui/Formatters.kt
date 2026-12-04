package com.example.ui

import android.content.Context
import android.content.Intent
import com.example.data.PhotoItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

enum class PhotoGroupingMode {
    DAY,
    MONTH,
    YEAR,
    ALL_PHOTOS
}

data class PhotoDateGroup(
    val headerKey: String,
    val title: String,
    val subtitle: String?,
    val photos: List<PhotoItem>
)

object Formatters {

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt()
            .coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatShortDate(millis: Long): String {
        if (millis <= 0L) return "Unknown date"
        val formatter = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        return formatter.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "Unknown date"
        val formatter = SimpleDateFormat("EEE, MMM d, yyyy • h:mm a", Locale.getDefault())
        return formatter.format(Date(millis))
    }

    fun formatDuration(durationMillis: Long): String {
        if (durationMillis <= 0L) return "0:00"
        val totalSeconds = (durationMillis / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatMimeShort(mimeType: String): String {
        return mimeType.substringAfter('/', "MEDIA").uppercase(Locale.US)
            .replace("JPEG", "JPG")
            .replace("X-ADOBE-DNG", "DNG")
            .replace("QUICKTIME", "MOV")
            .replace("X-MATROSKA", "MKV")
            .replace("3GPP", "3GP")
            .replace("X-M4V", "M4V")
            .replace("X-MSVIDEO", "AVI")
    }

    fun groupPhotosByDate(
        photos: List<PhotoItem>,
        groupByMonth: Boolean,
        useOriginalTimestamp: Boolean = false
    ): List<PhotoDateGroup> {
        return groupPhotosByTimeline(
            photos = photos,
            groupingMode = if (groupByMonth) PhotoGroupingMode.MONTH else PhotoGroupingMode.DAY,
            useOriginalTimestamp = useOriginalTimestamp
        )
    }

    fun groupPhotosByTimeline(
        photos: List<PhotoItem>,
        groupingMode: PhotoGroupingMode,
        useOriginalTimestamp: Boolean = false
    ): List<PhotoDateGroup> {
        if (photos.isEmpty() || groupingMode == PhotoGroupingMode.ALL_PHOTOS) return emptyList()

        val nowCal = Calendar.getInstance()
        val currentYear = nowCal.get(Calendar.YEAR)
        val currentDayOfYear = nowCal.get(Calendar.DAY_OF_YEAR)

        val dayFormatSameYear = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        val dayFormatOtherYear = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        val yearFormat = SimpleDateFormat("yyyy", Locale.US)
        val keyDayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val keyMonthFormat = SimpleDateFormat("yyyy-MM", Locale.US)

        val grouped = LinkedHashMap<String, MutableList<PhotoItem>>()
        val labels = HashMap<String, String>()

        for (photo in photos) {
            val rawMillis = if (useOriginalTimestamp) {
                photo.effectiveOriginalTimestampMillis
            } else {
                photo.dateModifiedMillis
            }
            val date = Date(rawMillis.takeIf { it > 0L } ?: System.currentTimeMillis())
            val key = when (groupingMode) {
                PhotoGroupingMode.DAY -> keyDayFormat.format(date)
                PhotoGroupingMode.MONTH -> keyMonthFormat.format(date)
                PhotoGroupingMode.YEAR -> yearFormat.format(date)
                PhotoGroupingMode.ALL_PHOTOS -> "all"
            }
            grouped.getOrPut(key) { mutableListOf() }.add(photo)

            if (!labels.containsKey(key)) {
                labels[key] = when (groupingMode) {
                    PhotoGroupingMode.MONTH -> monthFormat.format(date)
                    PhotoGroupingMode.YEAR -> yearFormat.format(date)
                    PhotoGroupingMode.ALL_PHOTOS -> "All Photos"
                    PhotoGroupingMode.DAY -> {
                        val cal = Calendar.getInstance().apply { time = date }
                        val year = cal.get(Calendar.YEAR)
                        val day = cal.get(Calendar.DAY_OF_YEAR)
                        when {
                            year == currentYear && day == currentDayOfYear -> "Today"
                            year == currentYear && day == currentDayOfYear - 1 -> "Yesterday"
                            year == currentYear -> dayFormatSameYear.format(date)
                            else -> dayFormatOtherYear.format(date)
                        }
                    }
                }
            }
        }

        return grouped.entries.map { (key, list) ->
            val folders = list.map { it.folderName }.distinct()
            val subtitle = when {
                groupingMode == PhotoGroupingMode.YEAR -> "${list.size} item${if (list.size == 1) "" else "s"}"
                folders.size == 1 -> folders.first()
                folders.size > 1 -> "${folders.first()} +${folders.size - 1}"
                else -> null
            }
            PhotoDateGroup(
                headerKey = key,
                title = labels[key] ?: key,
                subtitle = subtitle,
                photos = list
            )
        }
    }

    fun sharePhoto(context: Context, photo: PhotoItem) {
        val fallbackType = if (photo.isVideo) "video/*" else "image/*"
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = photo.mimeType.ifBlank { fallbackType }
            putExtra(Intent.EXTRA_STREAM, photo.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, photo.displayName)
        runCatching { context.startActivity(chooser) }
    }

    fun sharePhotos(context: Context, photos: List<PhotoItem>) {
        if (photos.isEmpty()) return
        if (photos.size == 1) {
            sharePhoto(context, photos.first())
            return
        }
        val uris = ArrayList(photos.map { it.uri })
        val allVideos = photos.all { it.isVideo }
        val allPhotos = photos.none { it.isVideo }
        val shareMime = when {
            allVideos -> "video/*"
            allPhotos -> "image/*"
            else -> "*/*"
        }
        val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = shareMime
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share ${photos.size} items")
        runCatching { context.startActivity(chooser) }
    }

    fun openLocationInGoogleMaps(
        context: Context,
        latitude: Double,
        longitude: Double,
        label: String
    ) {
        val encodedLabel = android.net.Uri.encode(label)
        val geoUri = android.net.Uri.parse("geo:$latitude,$longitude?q=$latitude,$longitude($encodedLabel)")

        val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        val openedMaps = runCatching {
            context.startActivity(mapsIntent)
            true
        }.getOrDefault(false)

        if (!openedMaps) {
            val genericGeo = Intent(Intent.ACTION_VIEW, geoUri)
            val openedGeneric = runCatching {
                context.startActivity(genericGeo)
                true
            }.getOrDefault(false)

            if (!openedGeneric) {
                val webUri = android.net.Uri.parse(
                    "https://www.google.com/maps/search/?api=1&query=$latitude,$longitude"
                )
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
            }
        }
    }

    fun navigateInGoogleMaps(
        context: Context,
        latitude: Double,
        longitude: Double
    ) {
        val navUri = android.net.Uri.parse("google.navigation:q=$latitude,$longitude")
        val mapsNavIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        val openedNav = runCatching {
            context.startActivity(mapsNavIntent)
            true
        }.getOrDefault(false)

        if (!openedNav) {
            val webDirectionsUri = android.net.Uri.parse(
                "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude"
            )
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webDirectionsUri)) }
        }
    }

    fun formatFullDateTime(millis: Long): String {
        if (millis <= 0L) return "Unknown date"
        val formatter = SimpleDateFormat("EEEE, MMM d, yyyy • h:mm a", Locale.getDefault())
        return formatter.format(Date(millis))
    }
}
