package com.example.data

import java.util.Locale

enum class QualityRejectionReason {
    JUNK_OR_THUMBNAIL_FOLDER,
    LOW_RESOLUTION_PHOTO,
    LOW_RESOLUTION_VIDEO,
    TINY_LOW_QUALITY_FILE,
    LOW_BITRATE_VIDEO,
    OVERCOMPRESSED_PHOTO,
    SUPERSEDED_BY_HIGHER_QUALITY_COPY
}

data class QualityCandidate(
    val id: String,
    val displayName: String,
    val folderPath: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val isVideo: Boolean,
    val durationMillis: Long,
    val effectiveTimestampMillis: Long,
    val source: PhotoSource
)

data class QualityFilterReport(
    val kept: List<PhotoItem>,
    val rejectedCount: Int,
    val rejectedByReason: Map<QualityRejectionReason, Int> = emptyMap()
)

data class CandidateFilterReport(
    val keptIds: Set<String>,
    val rejectedCount: Int,
    val rejectedByReason: Map<QualityRejectionReason, Int> = emptyMap()
)

object SmartMediaQualityAlgorithm {

    const val MIN_PHOTO_SHORT_SIDE_PX = 480
    const val MIN_PHOTO_PIXEL_COUNT = 307_200L // ~640x480
    const val MIN_PHOTO_FILE_BYTES = 35_000L // 35 KB
    const val MIN_OVERCOMPRESSED_PIXEL_THRESHOLD = 900_000L // ~1 MP
    const val MIN_BYTES_PER_PIXEL = 0.035

    const val MIN_VIDEO_SHORT_SIDE_PX = 480
    const val MIN_VIDEO_FILE_BYTES = 180_000L // 180 KB
    const val MIN_VIDEO_BITRATE_BPS = 350_000L // 350 kbps

    private val JUNK_FOLDER_TOKENS = setOf(
        ".thumbnails",
        "thumbnails",
        "thumbnail",
        "albumthumbs",
        ".trash",
        ".trashed",
        "trash",
        ".cache",
        "cache",
        "temp",
        "tmp",
        "stickers",
        "whatsapp stickers",
        "whatsapp animated gifs",
        ".statuses",
        "statuses",
        "avatars",
        "profile photos",
        ".links"
    )

    private val FILENAME_COPY_SUFFIX = Regex(
        "(?:[_-]copy|\\(\\d+\\)|[_-]edited|[_-]compressed|[_-]thumb)$",
        RegexOption.IGNORE_CASE
    )

    fun isJunkOrThumbnailFolder(folderPath: String): Boolean {
        val segments = folderPath
            .lowercase(Locale.US)
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (segments.any { it in JUNK_FOLDER_TOKENS || it.startsWith(".thumb") }) {
            return true
        }
        val lowerPath = folderPath.lowercase(Locale.US)
        return lowerPath.contains("android/data/") ||
            lowerPath.contains("android/obb/") ||
            lowerPath.contains("/.statuses")
    }

    fun PhotoItem.toQualityCandidate(): QualityCandidate = QualityCandidate(
        id = id,
        displayName = displayName,
        folderPath = folderPath,
        mimeType = mimeType,
        width = width,
        height = height,
        sizeBytes = sizeBytes,
        isVideo = isVideo,
        durationMillis = durationMillis,
        effectiveTimestampMillis = effectiveOriginalTimestampMillis,
        source = source
    )

    fun evaluateSingleItem(item: PhotoItem): QualityRejectionReason? =
        evaluateCandidate(item.toQualityCandidate())

    fun evaluateCandidate(item: QualityCandidate): QualityRejectionReason? {
        // Never drop user-explicitly imported Google Photos items unless duplicate rule handles it
        if (item.source == PhotoSource.GOOGLE_PHOTOS) return null

        if (isJunkOrThumbnailFolder(item.folderPath)) {
            return QualityRejectionReason.JUNK_OR_THUMBNAIL_FOLDER
        }

        val w = item.width
        val h = item.height
        val hasDims = w > 0 && h > 0
        val shortSide = if (hasDims) minOf(w, h) else 0
        val pixels = if (hasDims) w.toLong() * h.toLong() else 0L
        val size = item.sizeBytes

        return if (item.isVideo) {
            when {
                size in 1 until MIN_VIDEO_FILE_BYTES -> QualityRejectionReason.TINY_LOW_QUALITY_FILE
                hasDims && shortSide < MIN_VIDEO_SHORT_SIDE_PX -> QualityRejectionReason.LOW_RESOLUTION_VIDEO
                item.durationMillis >= 2_000L && size > 0L &&
                    ((size * 8L * 1000L) / item.durationMillis) < MIN_VIDEO_BITRATE_BPS ->
                    QualityRejectionReason.LOW_BITRATE_VIDEO
                else -> null
            }
        } else {
            val isGif = item.mimeType.equals("image/gif", ignoreCase = true) ||
                item.displayName.endsWith(".gif", ignoreCase = true)
            when {
                isGif && size in 1 until 80_000L -> QualityRejectionReason.TINY_LOW_QUALITY_FILE
                size in 1 until MIN_PHOTO_FILE_BYTES -> QualityRejectionReason.TINY_LOW_QUALITY_FILE
                hasDims && (shortSide < MIN_PHOTO_SHORT_SIDE_PX || pixels < MIN_PHOTO_PIXEL_COUNT) ->
                    QualityRejectionReason.LOW_RESOLUTION_PHOTO
                hasDims && size > 0L && pixels >= MIN_OVERCOMPRESSED_PIXEL_THRESHOLD &&
                    (size.toDouble() / pixels.toDouble()) < MIN_BYTES_PER_PIXEL ->
                    QualityRejectionReason.OVERCOMPRESSED_PHOTO
                else -> null
            }
        }
    }

    fun scoreCandidateQuality(item: QualityCandidate): Long {
        val pixels = if (item.width > 0 && item.height > 0) {
            item.width.toLong() * item.height.toLong()
        } else {
            0L
        }
        val sizeScore = (item.sizeBytes.coerceAtMost(2_000_000_000L) / 1024L) * 40L
        val bitrateBonus = if (item.isVideo && item.durationMillis > 0L && item.sizeBytes > 0L) {
            ((item.sizeBytes * 8L) / item.durationMillis).coerceAtMost(500_000L) * 10L
        } else {
            0L
        }
        val folderTier = folderPriorityScore(item.folderPath, item.source)
        return pixels * 10_000L + sizeScore + bitrateBonus + folderTier
    }

    private fun folderPriorityScore(folderPath: String, source: PhotoSource): Long {
        val lower = folderPath.lowercase(Locale.US)
        val folderBonus = when {
            lower == "dcim/camera" || lower.startsWith("dcim/camera/") -> 500L
            lower.startsWith("dcim/") -> 400L
            lower.startsWith("movies/") || lower.startsWith("pictures/") -> 300L
            lower.contains("whatsapp") || lower.contains("telegram") || lower.contains("messenger") -> 50L
            lower.contains("download") -> 100L
            else -> 200L
        }
        val sourceBonus = when (source) {
            PhotoSource.CAMERA_FOLDER_SAF -> 40L
            PhotoSource.MEDIA_STORE_CAMERA -> 35L
            PhotoSource.PHOTO_PICKER -> 20L
            PhotoSource.GOOGLE_PHOTOS -> 10L
        }
        return folderBonus + sourceBonus
    }

    fun normalizedStemKey(displayName: String, isVideo: Boolean): String {
        val base = displayName.substringBeforeLast('.').trim()
        val stripped = base.replace(FILENAME_COPY_SUFFIX, "").lowercase(Locale.US)
        val prefix = if (isVideo) "V" else "P"
        return "$prefix:$stripped"
    }

    fun filterSmartQuality(items: List<PhotoItem>): QualityFilterReport {
        if (items.isEmpty()) return QualityFilterReport(emptyList(), 0)
        val candidateReport = filterCandidates(items.map { it.toQualityCandidate() })
        val kept = items.filter { it.id in candidateReport.keptIds }
        return QualityFilterReport(
            kept = kept,
            rejectedCount = items.size - kept.size,
            rejectedByReason = candidateReport.rejectedByReason
        )
    }

    fun filterCandidates(candidates: List<QualityCandidate>): CandidateFilterReport {
        if (candidates.isEmpty()) return CandidateFilterReport(emptySet(), 0)

        val reasonCounts = LinkedHashMap<QualityRejectionReason, Int>()
        val passedSingleGate = ArrayList<QualityCandidate>(candidates.size)

        for (item in candidates) {
            val rejection = evaluateCandidate(item)
            if (rejection != null) {
                reasonCounts[rejection] = (reasonCounts[rejection] ?: 0) + 1
            } else {
                passedSingleGate.add(item)
            }
        }

        // Across storage folders, if multiple copies share the same normalized media stem & media type
        // (e.g., original in DCIM/Camera vs compressed forward in WhatsApp/Download), keep only the highest quality.
        val groupedByStem = passedSingleGate.groupBy { normalizedStemKey(it.displayName, it.isVideo) }
        val keptIds = LinkedHashSet<String>(passedSingleGate.size)

        for ((_, group) in groupedByStem) {
            if (group.size == 1) {
                keptIds.add(group.first().id)
            } else {
                val clusters = clusterSameMediaCopies(group)
                for (cluster in clusters) {
                    val best = cluster.maxBy { scoreCandidateQuality(it) }
                    keptIds.add(best.id)
                    val dropped = cluster.size - 1
                    if (dropped > 0) {
                        reasonCounts[QualityRejectionReason.SUPERSEDED_BY_HIGHER_QUALITY_COPY] =
                            (reasonCounts[QualityRejectionReason.SUPERSEDED_BY_HIGHER_QUALITY_COPY] ?: 0) + dropped
                    }
                }
            }
        }

        val totalRejected = candidates.size - keptIds.size
        return CandidateFilterReport(
            keptIds = keptIds,
            rejectedCount = totalRejected,
            rejectedByReason = reasonCounts
        )
    }

    private fun clusterSameMediaCopies(candidates: List<QualityCandidate>): List<List<QualityCandidate>> {
        val sorted = candidates.sortedByDescending { scoreCandidateQuality(it) }
        val clusters = mutableListOf<MutableList<QualityCandidate>>()

        for (item in sorted) {
            val match = clusters.firstOrNull { cluster ->
                val rep = cluster.first()
                // Never drop user's explicit Google Photos cloud copy via storage filename heuristic alone;
                // exact cross-library duplicates are handled cleanly by DuplicatePhotoDetector.
                if (item.source == PhotoSource.GOOGLE_PHOTOS || rep.source == PhotoSource.GOOGLE_PHOTOS) {
                    false
                } else if (item.displayName.equals(rep.displayName, ignoreCase = true)) {
                    aspectCompatible(item, rep)
                } else {
                    // Same normalized stem (e.g. IMG_1234 vs IMG_1234(1)): require compatible aspect ratio & similar timestamp
                    aspectCompatible(item, rep) && (
                        item.effectiveTimestampMillis == 0L ||
                            rep.effectiveTimestampMillis == 0L ||
                            kotlin.math.abs(item.effectiveTimestampMillis - rep.effectiveTimestampMillis) <= 86_400_000L
                        )
                }
            }
            if (match != null) {
                match.add(item)
            } else {
                clusters.add(mutableListOf(item))
            }
        }
        return clusters
    }

    private fun aspectCompatible(a: QualityCandidate, b: QualityCandidate): Boolean {
        if (a.width <= 0 || a.height <= 0 || b.width <= 0 || b.height <= 0) return true
        return DuplicateQualityLogic.aspectRatioMatches(a.width, a.height, b.width, b.height)
    }
}
