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

    fun formatMimeShort(mimeType: String): String {
        return mimeType.substringAfter('/', "IMG").uppercase(Locale.US)
            .replace("JPEG", "JPG")
            .replace("X-ADOBE-DNG", "DNG")
    }

    fun groupPhotosByDate(
        photos: List<PhotoItem>,
        groupByMonth: Boolean
    ): List<PhotoDateGroup> {
        if (photos.isEmpty()) return emptyList()

        val nowCal = Calendar.getInstance()
        val currentYear = nowCal.get(Calendar.YEAR)
        val currentDayOfYear = nowCal.get(Calendar.DAY_OF_YEAR)

        val dayFormatSameYear = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        val dayFormatOtherYear = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
        val keyDayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val keyMonthFormat = SimpleDateFormat("yyyy-MM", Locale.US)

        val grouped = LinkedHashMap<String, MutableList<PhotoItem>>()
        val labels = HashMap<String, String>()

        for (photo in photos) {
            val date = Date(photo.dateModifiedMillis.takeIf { it > 0L } ?: System.currentTimeMillis())
            val key = if (groupByMonth) keyMonthFormat.format(date) else keyDayFormat.format(date)
            grouped.getOrPut(key) { mutableListOf() }.add(photo)

            if (!labels.containsKey(key)) {
                labels[key] = if (groupByMonth) {
                    monthFormat.format(date)
                } else {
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

        return grouped.entries.map { (key, list) ->
            val folders = list.map { it.folderName }.distinct()
            val subtitle = when {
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
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = photo.mimeType.ifBlank { "image/*" }
            putExtra(Intent.EXTRA_STREAM, photo.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, photo.displayName)
        runCatching { context.startActivity(chooser) }
    }
}
