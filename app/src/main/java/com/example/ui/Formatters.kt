package com.example.ui

import android.app.Activity
import android.app.WallpaperManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import androidx.compose.runtime.Immutable
import com.example.data.PhotoItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

enum class PhotoGroupingMode {
    DAY,
    WEEK,
    MONTH,
    YEAR,
    ALL_PHOTOS
}

@Immutable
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

        val nowMillis = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        val currentYear = cal.get(Calendar.YEAR)
        val currentDayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val currentWeekStartMillis = startOfCalendarWeekMillis(cal)
        val lastWeekStartMillis = (cal.clone() as Calendar).apply {
            timeInMillis = currentWeekStartMillis
            add(Calendar.DAY_OF_MONTH, -7)
        }.timeInMillis

        val dayFormatSameYear = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        val dayFormatOtherYear = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
        val weekMonthDayFormat = SimpleDateFormat("MMM d", Locale.getDefault())
        val weekMonthDayYearFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.getDefault())

        val grouped = LinkedHashMap<String, MutableList<PhotoItem>>()
        val labels = HashMap<String, String>()

        for (photo in photos) {
            val rawMillis = if (useOriginalTimestamp) {
                photo.effectiveOriginalTimestampMillis
            } else {
                photo.dateModifiedMillis
            }
            val effectiveMillis = if (rawMillis > 0L) rawMillis else nowMillis
            cal.timeInMillis = effectiveMillis
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)

            var weekStartMillis = 0L
            val key = when (groupingMode) {
                PhotoGroupingMode.DAY -> buildString(10) {
                    append(year).append('-')
                    if (month < 10) append('0')
                    append(month).append('-')
                    if (dayOfMonth < 10) append('0')
                    append(dayOfMonth)
                }
                PhotoGroupingMode.WEEK -> {
                    weekStartMillis = startOfCalendarWeekMillis(cal)
                    val wsCal = Calendar.getInstance().apply { timeInMillis = weekStartMillis }
                    val wy = wsCal.get(Calendar.YEAR)
                    val wm = wsCal.get(Calendar.MONTH) + 1
                    val wd = wsCal.get(Calendar.DAY_OF_MONTH)
                    buildString(12) {
                        append("W-").append(wy).append('-')
                        if (wm < 10) append('0')
                        append(wm).append('-')
                        if (wd < 10) append('0')
                        append(wd)
                    }
                }
                PhotoGroupingMode.MONTH -> buildString(7) {
                    append(year).append('-')
                    if (month < 10) append('0')
                    append(month)
                }
                PhotoGroupingMode.YEAR -> year.toString()
                PhotoGroupingMode.ALL_PHOTOS -> "all"
            }

            val bucket = grouped[key]
            if (bucket != null) {
                bucket.add(photo)
            } else {
                grouped[key] = mutableListOf(photo)
                val date = Date(effectiveMillis)
                labels[key] = when (groupingMode) {
                    PhotoGroupingMode.MONTH -> monthFormat.format(date)
                    PhotoGroupingMode.YEAR -> year.toString()
                    PhotoGroupingMode.ALL_PHOTOS -> "All Photos"
                    PhotoGroupingMode.WEEK -> when (weekStartMillis) {
                        currentWeekStartMillis -> "This week"
                        lastWeekStartMillis -> "Last week"
                        else -> {
                            val wsCal = Calendar.getInstance().apply { timeInMillis = weekStartMillis }
                            val weCal = (wsCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 6) }
                            val startYear = wsCal.get(Calendar.YEAR)
                            val endYear = weCal.get(Calendar.YEAR)
                            val startMonth = wsCal.get(Calendar.MONTH)
                            val endMonth = weCal.get(Calendar.MONTH)
                            val endDay = weCal.get(Calendar.DAY_OF_MONTH)
                            when {
                                startYear == endYear && startMonth == endMonth -> {
                                    val startStr = weekMonthDayFormat.format(wsCal.time)
                                    if (startYear == currentYear) {
                                        "$startStr – $endDay"
                                    } else {
                                        "$startStr – $endDay, $startYear"
                                    }
                                }
                                startYear == endYear -> {
                                    val startStr = weekMonthDayFormat.format(wsCal.time)
                                    val endStr = if (startYear == currentYear) {
                                        weekMonthDayFormat.format(weCal.time)
                                    } else {
                                        weekMonthDayYearFormat.format(weCal.time)
                                    }
                                    "$startStr – $endStr"
                                }
                                else -> {
                                    "${weekMonthDayYearFormat.format(wsCal.time)} – ${weekMonthDayYearFormat.format(weCal.time)}"
                                }
                            }
                        }
                    }
                    PhotoGroupingMode.DAY -> {
                        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
                        when {
                            year == currentYear && dayOfYear == currentDayOfYear -> "Today"
                            year == currentYear && dayOfYear == currentDayOfYear - 1 -> "Yesterday"
                            year == currentYear -> dayFormatSameYear.format(date)
                            else -> dayFormatOtherYear.format(date)
                        }
                    }
                }
            }
        }

        return grouped.entries.map { (key, list) ->
            val firstFolder = list.firstOrNull()?.folderName
            var extraFolders = 0
            if (firstFolder != null) {
                val seen = HashSet<String>(4)
                seen.add(firstFolder)
                for (i in 1 until list.size) {
                    if (seen.add(list[i].folderName)) {
                        extraFolders++
                    }
                }
            }
            val subtitle = when {
                groupingMode == PhotoGroupingMode.YEAR -> "${list.size} item${if (list.size == 1) "" else "s"}"
                firstFolder != null && extraFolders == 0 -> firstFolder
                firstFolder != null -> "$firstFolder +$extraFolders"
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

    private fun startOfCalendarWeekMillis(cal: Calendar): Long {
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val diffFromWeekStart = (dow - cal.firstDayOfWeek + 7) % 7
        return (cal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, -diffFromWeekStart)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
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
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        val openedMaps = runCatching {
            context.startActivity(mapsIntent)
            true
        }.getOrDefault(false)

        if (!openedMaps) {
            val webUri = android.net.Uri.parse(
                "https://www.google.com/maps/search/?api=1&query=$latitude,$longitude"
            )
            val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            runCatching { context.startActivity(webIntent) }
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
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        val openedNav = runCatching {
            context.startActivity(mapsNavIntent)
            true
        }.getOrDefault(false)

        if (!openedNav) {
            val webDirectionsUri = android.net.Uri.parse(
                "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude"
            )
            val webIntent = Intent(Intent.ACTION_VIEW, webDirectionsUri).apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            runCatching { context.startActivity(webIntent) }
        }
    }

    fun setAsWallpaper(context: Context, photo: PhotoItem): Boolean {
        if (photo.isVideo) return false
        val mime = photo.mimeType.ifBlank { "image/jpeg" }
        val cropWallpaperIntent = runCatching {
            WallpaperManager.getInstance(context).getCropAndSetWallpaperIntent(photo.uri).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }.getOrNull()

        if (cropWallpaperIntent != null && runCatching { context.startActivity(cropWallpaperIntent); true }.getOrDefault(false)) {
            return true
        }

        val attachIntent = Intent(Intent.ACTION_ATTACH_DATA).apply {
            setDataAndType(photo.uri, mime)
            putExtra("mimeType", mime)
            clipData = ClipData.newRawUri(photo.displayName, photo.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(attachIntent, "Set as wallpaper"))
            true
        }.getOrDefault(false)
    }

    fun setAsContactAvatar(context: Context, photo: PhotoItem): Boolean {
        if (photo.isVideo) return false
        val mime = photo.mimeType.ifBlank { "image/jpeg" }

        fun buildAttachIntent(targetPackage: String? = null): Intent {
            return Intent(Intent.ACTION_ATTACH_DATA).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                setDataAndType(photo.uri, mime)
                putExtra("mimeType", mime)
                clipData = ClipData.newRawUri(photo.displayName, photo.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (targetPackage != null) {
                    setPackage(targetPackage)
                }
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        // Prefer Google Contacts / Android Contacts directly if available, then fall back to system chooser
        val preferredPackages = listOf(
            "com.google.android.contacts",
            "com.android.contacts",
            "com.oplus.contacts",
            "com.coloros.contacts"
        )
        for (pkg in preferredPackages) {
            val intent = buildAttachIntent(pkg)
            val canResolve = runCatching {
                context.packageManager.resolveActivity(intent, 0) != null
            }.getOrDefault(false)
            if (canResolve && runCatching { context.startActivity(intent); true }.getOrDefault(false)) {
                return true
            }
        }

        return runCatching {
            context.startActivity(Intent.createChooser(buildAttachIntent(), "Set as contact avatar"))
            true
        }.getOrDefault(false)
    }

    fun openInSystemMediaViewer(context: Context, photo: PhotoItem): Boolean {
        val fallbackMime = if (photo.isVideo) "video/*" else "image/*"
        val effectiveMime = photo.mimeType.ifBlank { fallbackMime }

        fun buildBaseIntent(targetPackage: String? = null): Intent {
            return Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(photo.uri, effectiveMime)
                clipData = ClipData.newRawUri(photo.displayName, photo.uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (targetPackage != null) {
                    setPackage(targetPackage)
                }
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }

        val pm = context.packageManager
        val probe = buildBaseIntent()
        val handlers = runCatching {
            pm.queryIntentActivities(probe, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .filter { it != context.packageName }
                .distinct()
        }.getOrDefault(emptyList())

        // Let system default handle when no self-match exists, otherwise route to a system/external gallery or player
        val defaultResolve = runCatching { pm.resolveActivity(probe, 0) }.getOrNull()
        val defaultPkg = defaultResolve?.activityInfo?.packageName
        if (defaultPkg != null && defaultPkg != context.packageName && defaultPkg != "android") {
            val openedDefault = runCatching {
                context.startActivity(buildBaseIntent(defaultPkg))
                true
            }.getOrDefault(false)
            if (openedDefault) return true
        }

        if (handlers.size == 1) {
            val openedSingle = runCatching {
                context.startActivity(buildBaseIntent(handlers.first()))
                true
            }.getOrDefault(false)
            if (openedSingle) return true
        }

        val genericOpened = runCatching {
            val chooser = Intent.createChooser(buildBaseIntent(), photo.displayName).apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)

        return genericOpened
    }

    fun openPhoneCameraApp(context: Context): Boolean {
        val pm = context.packageManager
        val cameraProbe = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        val resolvedPkg = runCatching {
            val resolved = pm.resolveActivity(cameraProbe, 0)?.activityInfo?.packageName
            if (!resolved.isNullOrBlank() && resolved != "android" && resolved != context.packageName) {
                resolved
            } else {
                pm.queryIntentActivities(cameraProbe, 0)
                    .mapNotNull { it.activityInfo?.packageName }
                    .firstOrNull { it != context.packageName && it != "android" }
            }
        }.getOrNull()

        if (!resolvedPkg.isNullOrBlank()) {
            val launchIntent = runCatching {
                pm.getLaunchIntentForPackage(resolvedPkg)
            }.getOrNull()?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launchIntent != null && runCatching { context.startActivity(launchIntent); true }.getOrDefault(false)) {
                return true
            }
        }

        val fallbackIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            if (!resolvedPkg.isNullOrBlank()) {
                setPackage(resolvedPkg)
            }
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            context.startActivity(fallbackIntent)
            true
        }.getOrDefault(false)
    }

    fun formatFullDateTime(millis: Long): String {
        if (millis <= 0L) return "Unknown date"
        val formatter = SimpleDateFormat("EEEE, MMM d, yyyy • h:mm a", Locale.getDefault())
        return formatter.format(Date(millis))
    }
}
