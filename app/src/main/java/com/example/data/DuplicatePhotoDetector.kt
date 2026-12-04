package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

enum class DuplicateMatchType {
    EXACT_FILE,
    QUALITY_VARIANT
}

data class MediaFingerprint(
    val id: String,
    val displayName: String,
    val sha256: String,
    val dHash: Long?,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val dateTakenMillis: Long?,
    val mediaType: MediaType,
    val source: PhotoSource,
    val hasRichExif: Boolean = false
) {
    val pixelCount: Long
        get() = if (width > 0 && height > 0) width.toLong() * height.toLong() else 0L

    val megapixels: Double
        get() = pixelCount / 1_000_000.0
}

data class DuplicateCandidate(
    val photo: PhotoItem,
    val fingerprint: MediaFingerprint,
    val qualityScore: Long,
    val isRecommendedKeep: Boolean,
    val qualityLabel: String,
    val comparisonNote: String
)

data class DuplicateGroup(
    val groupId: String,
    val matchType: DuplicateMatchType,
    val items: List<DuplicateCandidate>,
    val recommendedKeepId: String,
    val reclaimableBytes: Long
)

data class ExportedGooglePhotoRecord(
    val sha256: String,
    val dHash: Long?,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val displayName: String,
    val mediaType: MediaType,
    val exportedAtMillis: Long
) {
    val pixelCount: Long
        get() = if (width > 0 && height > 0) width.toLong() * height.toLong() else 0L
}

object ExportedGooglePhotoCodec {
    fun encode(records: List<ExportedGooglePhotoRecord>): String {
        val array = JSONArray()
        for (record in records.takeLast(1500)) {
            val obj = JSONObject().apply {
                put("sha256", record.sha256)
                if (record.dHash != null) put("dHash", record.dHash)
                put("width", record.width)
                put("height", record.height)
                put("sizeBytes", record.sizeBytes)
                put("displayName", record.displayName)
                put("mediaType", record.mediaType.name)
                put("exportedAtMillis", record.exportedAtMillis)
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun decode(raw: String): List<ExportedGooglePhotoRecord> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val sha = obj.optString("sha256")
                    if (sha.isBlank()) continue
                    val dHash = if (obj.has("dHash") && !obj.isNull("dHash")) obj.optLong("dHash") else null
                    val type = runCatching {
                        MediaType.valueOf(obj.optString("mediaType"))
                    }.getOrDefault(MediaType.PHOTO)
                    add(
                        ExportedGooglePhotoRecord(
                            sha256 = sha,
                            dHash = dHash,
                            width = obj.optInt("width", 0),
                            height = obj.optInt("height", 0),
                            sizeBytes = obj.optLong("sizeBytes", 0L),
                            displayName = obj.optString("displayName", "Photo"),
                            mediaType = type,
                            exportedAtMillis = obj.optLong("exportedAtMillis", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

enum class ExportMatchStatus {
    NEW_TO_GOOGLE_PHOTOS,
    HIGHER_QUALITY_UPGRADE,
    LOWER_QUALITY_LOCAL,
    EXACT_ALREADY_ON_GOOGLE_PHOTOS
}

data class GooglePhotosExportCandidate(
    val photo: PhotoItem,
    val localFingerprint: MediaFingerprint,
    val status: ExportMatchStatus,
    val matchedGooglePhotoItem: PhotoItem?,
    val matchedCloudPixels: Long,
    val matchedCloudWidth: Int,
    val matchedCloudHeight: Int,
    val matchedCloudSizeBytes: Long,
    val statusDetail: String
)

data class GooglePhotosExportAnalysis(
    val candidates: List<GooglePhotosExportCandidate>,
    val newCount: Int,
    val upgradeCount: Int,
    val lowerQualityLocalCount: Int,
    val exactDuplicateCount: Int
) {
    val totalCount: Int
        get() = candidates.size
}

enum class ImportDuplicatePolicy {
    KEEP_HIGHER_QUALITY,
    SKIP_DUPLICATES,
    IMPORT_ALL
}

data class ImportCandidateInspection(
    val originalUri: Uri,
    val persistedOrStagedUriString: String,
    val fingerprint: MediaFingerprint,
    val matchedExistingPhoto: PhotoItem?,
    val matchedExistingFingerprint: MediaFingerprint?,
    val matchType: DuplicateMatchType?,
    val incomingIsHigherQuality: Boolean,
    val incomingIsEqualQuality: Boolean,
    val comparisonLabel: String
) {
    val isDuplicate: Boolean
        get() = matchedExistingPhoto != null
}

data class ImportDuplicateAnalysis(
    val candidates: List<ImportCandidateInspection>,
    val fromGooglePhotos: Boolean,
    val openFirstInViewer: Boolean
) {
    val uniqueCount: Int
        get() = candidates.count { !it.isDuplicate }
    val duplicateCount: Int
        get() = candidates.count { it.isDuplicate }
    val higherQualityIncomingCount: Int
        get() = candidates.count { it.isDuplicate && it.incomingIsHigherQuality }
}

enum class SyncStorageRetention(
    val label: String,
    val shortLabel: String,
    val subtitle: String
) {
    KEEP_BOTH(
        label = "Keep on Both",
        shortLabel = "Both",
        subtitle = "Keep synced photos on both Phone Storage and Google Photos"
    ),
    KEEP_ON_PHONE_ONLY(
        label = "Keep on Phone Storage",
        shortLabel = "Phone Only",
        subtitle = "Keep local files on Phone Storage and remove matched Google Photos copies from Aperture"
    ),
    KEEP_ON_GOOGLE_PHOTOS_ONLY(
        label = "Keep on Google Photos",
        shortLabel = "Google Photos",
        subtitle = "Keep Google Photos copies and move backed-up phone files to Recycle Bin"
    )
}

data class GooglePhotosSyncSummary(
    val syncedLibraryCount: Int = 0,
    val backedUpLocalCount: Int = 0,
    val pendingUploadCount: Int = 0,
    val upgradesAvailableCount: Int = 0,
    val lowerQualityLocalCount: Int = 0,
    val duplicateGroupCount: Int = 0,
    val lowerQualityDuplicateCount: Int = 0,
    val lowerQualityPhoneCount: Int = 0,
    val lowerQualityGooglePhotosCount: Int = 0,
    val reclaimableDuplicateBytes: Long = 0L,
    val lastSyncMillis: Long = 0L,
    val isSyncing: Boolean = false,
    val syncProcessedCount: Int = 0,
    val syncTotalCount: Int = 0,
    val syncPhaseLabel: String = "",
    val syncCompletedSeq: Int = 0,
    val backedUpLocalPhotoIds: List<String> = emptyList(),
    val backedUpLocalReclaimableBytes: Long = 0L,
    val matchedGooglePhotoIds: List<String> = emptyList(),
    val matchedGooglePhotosReclaimableBytes: Long = 0L,
    val allGooglePhotoIds: List<String> = emptyList()
)

object DuplicateQualityLogic {

    const val MAX_DHASH_HAMMING_DISTANCE = 6

    fun computeQualityScore(
        width: Int,
        height: Int,
        sizeBytes: Long,
        source: PhotoSource,
        hasRichExif: Boolean = false
    ): Long {
        val pixels = if (width > 0 && height > 0) width.toLong() * height.toLong() else 0L
        // Pixels dominate (1 MP difference outweighs file size), file size breaks compression ties,
        // EXIF & local original source give subtle tie-breaker preference.
        val sourceTieBreaker = when (source) {
            PhotoSource.CAMERA_FOLDER_SAF -> 30L
            PhotoSource.MEDIA_STORE_CAMERA -> 25L
            PhotoSource.PHOTO_PICKER -> 15L
            PhotoSource.GOOGLE_PHOTOS -> 10L
        }
        val exifBonus = if (hasRichExif) 5L else 0L
        return pixels * 10_000L + (sizeBytes.coerceAtMost(500_000_000L) / 1024L) * 40L + sourceTieBreaker + exifBonus
    }

    fun compareQuality(
        aWidth: Int,
        aHeight: Int,
        aSizeBytes: Long,
        bWidth: Int,
        bHeight: Int,
        bSizeBytes: Long
    ): Int {
        val aPixels = if (aWidth > 0 && aHeight > 0) aWidth.toLong() * aHeight.toLong() else 0L
        val bPixels = if (bWidth > 0 && bHeight > 0) bWidth.toLong() * bHeight.toLong() else 0L

        if (aPixels > 0L && bPixels > 0L) {
            val minP = minOf(aPixels, bPixels).toDouble()
            val ratioDiff = abs(aPixels - bPixels).toDouble() / minP
            // Significant resolution difference (> 3%)
            if (ratioDiff > 0.03) {
                return aPixels.compareTo(bPixels)
            }
        } else if (aPixels != bPixels) {
            return aPixels.compareTo(bPixels)
        }

        if (aSizeBytes > 0L && bSizeBytes > 0L) {
            val minS = minOf(aSizeBytes, bSizeBytes).toDouble()
            val sizeRatioDiff = abs(aSizeBytes - bSizeBytes).toDouble() / minS
            if (sizeRatioDiff > 0.05) {
                return aSizeBytes.compareTo(bSizeBytes)
            }
        }
        return 0
    }

    fun hammingDistance(a: Long, b: Long): Int {
        return java.lang.Long.bitCount(a xor b)
    }

    fun aspectRatioMatches(w1: Int, h1: Int, w2: Int, h2: Int): Boolean {
        if (w1 <= 0 || h1 <= 0 || w2 <= 0 || h2 <= 0) return true
        val r1 = w1.toDouble() / h1.toDouble()
        val r2 = w2.toDouble() / h2.toDouble()
        val diff = abs(r1 - r2) / maxOf(r1, r2)
        return diff <= 0.08
    }

    fun isDuplicateMatch(a: MediaFingerprint, b: MediaFingerprint): DuplicateMatchType? {
        if (a.mediaType != b.mediaType) return null
        if (a.sha256.isNotBlank() && a.sha256 == b.sha256 && a.sizeBytes > 0L && b.sizeBytes > 0L) {
            return DuplicateMatchType.EXACT_FILE
        }
        if (a.dHash != null && b.dHash != null) {
            val dist = hammingDistance(a.dHash, b.dHash)
            if (dist <= MAX_DHASH_HAMMING_DISTANCE &&
                aspectRatioMatches(a.width, a.height, b.width, b.height)
            ) {
                return DuplicateMatchType.QUALITY_VARIANT
            }
        }
        return null
    }

    fun findDuplicateGroups(
        photosWithFingerprints: List<Pair<PhotoItem, MediaFingerprint>>
    ): List<DuplicateGroup> {
        if (photosWithFingerprints.size < 2) return emptyList()

        val n = photosWithFingerprints.size
        val parent = IntArray(n) { it }
        val edgeType = HashMap<Pair<Int, Int>, DuplicateMatchType>()

        fun find(x: Int): Int {
            var cur = x
            while (parent[cur] != cur) {
                parent[cur] = parent[parent[cur]]
                cur = parent[cur]
            }
            return cur
        }

        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        // Fast pass 1: exact SHA-256 grouping
        val byHash = HashMap<String, MutableList<Int>>()
        for (i in 0 until n) {
            val fp = photosWithFingerprints[i].second
            if (fp.sha256.isNotBlank() && fp.sizeBytes > 0L) {
                byHash.getOrPut(fp.sha256) { mutableListOf() }.add(i)
            }
        }
        for ((_, indices) in byHash) {
            if (indices.size > 1) {
                val first = indices.first()
                for (idx in 1 until indices.size) {
                    val other = indices[idx]
                    union(first, other)
                    edgeType[minOf(first, other) to maxOf(first, other)] = DuplicateMatchType.EXACT_FILE
                }
            }
        }

        // Pass 2: perceptual visual similarity (dHash) within same mediaType
        for (i in 0 until n) {
            val fpA = photosWithFingerprints[i].second
            if (fpA.dHash == null) continue
            for (j in i + 1 until n) {
                if (find(i) == find(j)) continue
                val fpB = photosWithFingerprints[j].second
                if (fpB.dHash == null || fpA.mediaType != fpB.mediaType) continue
                val match = isDuplicateMatch(fpA, fpB)
                if (match != null) {
                    union(i, j)
                    edgeType[i to j] = match
                }
            }
        }

        val clusters = HashMap<Int, MutableList<Int>>()
        for (i in 0 until n) {
            clusters.getOrPut(find(i)) { mutableListOf() }.add(i)
        }

        return clusters.values
            .filter { it.size > 1 }
            .mapNotNull { memberIndices ->
                val scored = memberIndices.map { idx ->
                    val (photo, fp) = photosWithFingerprints[idx]
                    val score = computeQualityScore(
                        width = fp.width,
                        height = fp.height,
                        sizeBytes = fp.sizeBytes,
                        source = photo.source,
                        hasRichExif = fp.hasRichExif
                    )
                    Triple(idx, photo to fp, score)
                }.sortedByDescending { it.third }

                val best = scored.first()
                val bestFp = best.second.second
                val allExact = scored.drop(1).all { candidate ->
                    candidate.second.second.sha256.isNotBlank() &&
                        candidate.second.second.sha256 == bestFp.sha256
                }
                val matchType = if (allExact) DuplicateMatchType.EXACT_FILE else DuplicateMatchType.QUALITY_VARIANT

                val candidates = scored.mapIndexed { rank, (_, pair, score) ->
                    val (photo, fp) = pair
                    val isKeep = rank == 0
                    val note = when {
                        isKeep -> "Highest quality"
                        fp.sha256 == bestFp.sha256 && fp.sha256.isNotBlank() -> "Exact duplicate"
                        bestFp.pixelCount > 0L && fp.pixelCount in 1 until bestFp.pixelCount -> {
                            val pct = ((bestFp.pixelCount - fp.pixelCount) * 100.0 / bestFp.pixelCount).toInt().coerceAtLeast(1)
                            "Lower resolution (-$pct% pixels)"
                        }
                        bestFp.sizeBytes > 0L && fp.sizeBytes in 1 until bestFp.sizeBytes -> {
                            val pct = ((bestFp.sizeBytes - fp.sizeBytes) * 100.0 / bestFp.sizeBytes).toInt().coerceAtLeast(1)
                            "Smaller file (-$pct%)"
                        }
                        else -> "Visual duplicate"
                    }
                    DuplicateCandidate(
                        photo = photo,
                        fingerprint = fp,
                        qualityScore = score,
                        isRecommendedKeep = isKeep,
                        qualityLabel = formatQualityLabel(fp),
                        comparisonNote = note
                    )
                }

                val reclaimable = candidates.drop(1).sumOf { it.photo.sizeBytes.coerceAtLeast(0L) }
                DuplicateGroup(
                    groupId = best.second.first.id,
                    matchType = matchType,
                    items = candidates,
                    recommendedKeepId = best.second.first.id,
                    reclaimableBytes = reclaimable
                )
            }
            .sortedByDescending { it.reclaimableBytes }
    }

    fun formatQualityLabel(fp: MediaFingerprint): String {
        return buildString {
            if (fp.width > 0 && fp.height > 0) {
                if (fp.mediaType == MediaType.PHOTO && fp.megapixels >= 0.4) {
                    append(String.format(Locale.US, "%.1f MP • ", fp.megapixels))
                }
                append("${fp.width}×${fp.height}")
            } else {
                append(if (fp.mediaType == MediaType.VIDEO) "Video" else "Photo")
            }
            if (fp.sizeBytes > 0L) {
                append(" • ${formatCompactBytes(fp.sizeBytes)}")
            }
        }
    }

    fun formatCompactBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }
}

class DuplicatePhotoDetector(private val context: Context) {

    companion object {
        private const val TAG = "DuplicatePhotoDetector"
    }

    private val fingerprintCache = ConcurrentHashMap<String, MediaFingerprint>()

    suspend fun getFingerprint(photo: PhotoItem): MediaFingerprint = withContext(Dispatchers.IO) {
        val cacheKey = "${photo.id}|${photo.sizeBytes}|${photo.dateModifiedMillis}"
        fingerprintCache[cacheKey]?.let { return@withContext it }

        val fp = extractFingerprint(
            id = photo.id,
            uri = photo.uri,
            displayName = photo.displayName,
            sizeBytes = photo.sizeBytes,
            knownWidth = photo.width,
            knownHeight = photo.height,
            dateTakenMillis = photo.dateTakenMillis,
            mediaType = photo.mediaType,
            source = photo.source
        )
        fingerprintCache[cacheKey] = fp
        fp
    }

    suspend fun scanLibraryDuplicates(
        photos: List<PhotoItem>,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> }
    ): List<DuplicateGroup> =
        withContext(Dispatchers.IO) {
            val total = photos.size
            if (total < 2) {
                onProgress(total, total)
                return@withContext emptyList()
            }
            val start = System.currentTimeMillis()
            val paired = ArrayList<Pair<PhotoItem, MediaFingerprint>>(total)
            photos.forEachIndexed { index, photo ->
                paired.add(photo to getFingerprint(photo))
                val processed = index + 1
                if (processed == total || processed % 8 == 0) {
                    onProgress(processed, total)
                }
            }
            val groups = DuplicateQualityLogic.findDuplicateGroups(paired)
            AppLogger.i(
                AppLogCategory.SCANNER,
                TAG,
                "Duplicate scan checked ${photos.size} items in ${System.currentTimeMillis() - start}ms -> ${groups.size} group(s)"
            )
            groups
        }

    suspend fun analyzeGooglePhotosExport(
        candidates: List<PhotoItem>,
        allLibraryPhotos: List<PhotoItem>,
        exportedRecords: List<ExportedGooglePhotoRecord>,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> }
    ): GooglePhotosExportAnalysis = withContext(Dispatchers.IO) {
        val googlePhotosItems = allLibraryPhotos.filter { it.source == PhotoSource.GOOGLE_PHOTOS }
        val googleItemFingerprints = googlePhotosItems.map { it to getFingerprint(it) }
        val total = candidates.size
        val analyzed = ArrayList<GooglePhotosExportCandidate>(total)

        candidates.forEachIndexed { idx, localPhoto ->
            val candidate = analyzeSingleExportCandidate(
                localPhoto = localPhoto,
                googleItemFingerprints = googleItemFingerprints,
                exportedRecords = exportedRecords
            )
            analyzed.add(candidate)
            val processed = idx + 1
            if (processed == total || processed % 10 == 0) {
                onProgress(processed, total)
            }
        }
        if (total == 0) {
            onProgress(0, 0)
        }

        GooglePhotosExportAnalysis(
            candidates = analyzed,
            newCount = analyzed.count { it.status == ExportMatchStatus.NEW_TO_GOOGLE_PHOTOS },
            upgradeCount = analyzed.count { it.status == ExportMatchStatus.HIGHER_QUALITY_UPGRADE },
            lowerQualityLocalCount = analyzed.count { it.status == ExportMatchStatus.LOWER_QUALITY_LOCAL },
            exactDuplicateCount = analyzed.count { it.status == ExportMatchStatus.EXACT_ALREADY_ON_GOOGLE_PHOTOS }
        )
    }

    private suspend fun analyzeSingleExportCandidate(
        localPhoto: PhotoItem,
        googleItemFingerprints: List<Pair<PhotoItem, MediaFingerprint>>,
        exportedRecords: List<ExportedGooglePhotoRecord>
    ): GooglePhotosExportCandidate {
        val localFp = getFingerprint(localPhoto)

        // If user picked an item that is already in the Google Photos source folder
        if (localPhoto.source == PhotoSource.GOOGLE_PHOTOS) {
            return GooglePhotosExportCandidate(
                photo = localPhoto,
                localFingerprint = localFp,
                status = ExportMatchStatus.EXACT_ALREADY_ON_GOOGLE_PHOTOS,
                matchedGooglePhotoItem = localPhoto,
                matchedCloudPixels = localFp.pixelCount,
                matchedCloudWidth = localFp.width,
                matchedCloudHeight = localFp.height,
                matchedCloudSizeBytes = localFp.sizeBytes,
                statusDetail = "Already in synced Google Photos library"
            )
        }

            // 1. Check against synced GOOGLE_PHOTOS items
            var matchedCloudPhoto: PhotoItem? = null
            var matchedCloudFp: MediaFingerprint? = null
            var isExactMatch = false

            for ((gpItem, gpFp) in googleItemFingerprints) {
                val match = DuplicateQualityLogic.isDuplicateMatch(localFp, gpFp)
                if (match != null) {
                    matchedCloudPhoto = gpItem
                    matchedCloudFp = gpFp
                    isExactMatch = (match == DuplicateMatchType.EXACT_FILE)
                    if (isExactMatch) break
                }
            }

            if (matchedCloudPhoto != null && matchedCloudFp != null) {
                val cmp = DuplicateQualityLogic.compareQuality(
                    localFp.width,
                    localFp.height,
                    localFp.sizeBytes,
                    matchedCloudFp.width,
                    matchedCloudFp.height,
                    matchedCloudFp.sizeBytes
                )
                val status = when {
                    isExactMatch || cmp == 0 -> ExportMatchStatus.EXACT_ALREADY_ON_GOOGLE_PHOTOS
                    cmp > 0 -> ExportMatchStatus.HIGHER_QUALITY_UPGRADE
                    else -> ExportMatchStatus.LOWER_QUALITY_LOCAL
                }
                val detail = when (status) {
                    ExportMatchStatus.EXACT_ALREADY_ON_GOOGLE_PHOTOS ->
                        "Exact copy already on Google Photos (${DuplicateQualityLogic.formatQualityLabel(matchedCloudFp)})"
                    ExportMatchStatus.HIGHER_QUALITY_UPGRADE ->
                        "Local (${DuplicateQualityLogic.formatQualityLabel(localFp)}) is higher quality than Google Photos (${DuplicateQualityLogic.formatQualityLabel(matchedCloudFp)})"
                    ExportMatchStatus.LOWER_QUALITY_LOCAL ->
                        "Google Photos has higher quality (${DuplicateQualityLogic.formatQualityLabel(matchedCloudFp)}) vs Local (${DuplicateQualityLogic.formatQualityLabel(localFp)})"
                    ExportMatchStatus.NEW_TO_GOOGLE_PHOTOS -> ""
                }
            return GooglePhotosExportCandidate(
                photo = localPhoto,
                localFingerprint = localFp,
                status = status,
                matchedGooglePhotoItem = matchedCloudPhoto,
                matchedCloudPixels = matchedCloudFp.pixelCount,
                matchedCloudWidth = matchedCloudFp.width,
                matchedCloudHeight = matchedCloudFp.height,
                matchedCloudSizeBytes = matchedCloudFp.sizeBytes,
                statusDetail = detail
            )
        }

        // 2. Check against persisted export history records
        var matchedRecord: ExportedGooglePhotoRecord? = null
        var recordExact = false
        for (rec in exportedRecords) {
            val recAsFp = MediaFingerprint(
                id = rec.sha256,
                displayName = rec.displayName,
                sha256 = rec.sha256,
                dHash = rec.dHash,
                width = rec.width,
                height = rec.height,
                sizeBytes = rec.sizeBytes,
                dateTakenMillis = null,
                mediaType = rec.mediaType,
                source = PhotoSource.GOOGLE_PHOTOS
            )
            val match = DuplicateQualityLogic.isDuplicateMatch(localFp, recAsFp)
            if (match != null) {
                matchedRecord = rec
                recordExact = (match == DuplicateMatchType.EXACT_FILE)
                if (recordExact) break
            }
        }

        if (matchedRecord != null) {
            val cmp = DuplicateQualityLogic.compareQuality(
                localFp.width,
                localFp.height,
                localFp.sizeBytes,
                matchedRecord.width,
                matchedRecord.height,
                matchedRecord.sizeBytes
            )
            val status = when {
                recordExact || cmp == 0 -> ExportMatchStatus.EXACT_ALREADY_ON_GOOGLE_PHOTOS
                cmp > 0 -> ExportMatchStatus.HIGHER_QUALITY_UPGRADE
                else -> ExportMatchStatus.LOWER_QUALITY_LOCAL
            }
            val cloudDesc = buildString {
                if (matchedRecord.width > 0 && matchedRecord.height > 0) {
                    append("${matchedRecord.width}×${matchedRecord.height} • ")
                }
                append(DuplicateQualityLogic.formatCompactBytes(matchedRecord.sizeBytes))
            }
            val detail = when (status) {
                ExportMatchStatus.EXACT_ALREADY_ON_GOOGLE_PHOTOS ->
                    "Already exported to Google Photos ($cloudDesc)"
                ExportMatchStatus.HIGHER_QUALITY_UPGRADE ->
                    "Local (${DuplicateQualityLogic.formatQualityLabel(localFp)}) upgrades previous export ($cloudDesc)"
                ExportMatchStatus.LOWER_QUALITY_LOCAL ->
                    "Google Photos already received higher quality ($cloudDesc)"
                ExportMatchStatus.NEW_TO_GOOGLE_PHOTOS -> ""
            }
            return GooglePhotosExportCandidate(
                photo = localPhoto,
                localFingerprint = localFp,
                status = status,
                matchedGooglePhotoItem = null,
                matchedCloudPixels = matchedRecord.pixelCount,
                matchedCloudWidth = matchedRecord.width,
                matchedCloudHeight = matchedRecord.height,
                matchedCloudSizeBytes = matchedRecord.sizeBytes,
                statusDetail = detail
            )
        }

        return GooglePhotosExportCandidate(
            photo = localPhoto,
            localFingerprint = localFp,
            status = ExportMatchStatus.NEW_TO_GOOGLE_PHOTOS,
            matchedGooglePhotoItem = null,
            matchedCloudPixels = 0L,
            matchedCloudWidth = 0,
            matchedCloudHeight = 0,
            matchedCloudSizeBytes = 0L,
            statusDetail = "Not yet exported to Google Photos (${DuplicateQualityLogic.formatQualityLabel(localFp)})"
        )
    }

    suspend fun computeSyncSummary(
        allLibraryPhotos: List<PhotoItem>,
        exportedRecords: List<ExportedGooglePhotoRecord>,
        lastSyncMillis: Long,
        duplicateGroups: List<DuplicateGroup> = emptyList(),
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> }
    ): GooglePhotosSyncSummary = withContext(Dispatchers.IO) {
        val localCandidates = allLibraryPhotos.filter { it.source != PhotoSource.GOOGLE_PHOTOS }
        val exportAnalysis = analyzeGooglePhotosExport(
            candidates = localCandidates,
            allLibraryPhotos = allLibraryPhotos,
            exportedRecords = exportedRecords,
            onProgress = onProgress
        )
        var lowerPhone = 0
        var lowerGoogle = 0
        var reclaimable = 0L
        for (group in duplicateGroups) {
            reclaimable += group.reclaimableBytes
            for (candidate in group.items) {
                if (candidate.photo.id != group.recommendedKeepId) {
                    if (candidate.photo.source == PhotoSource.GOOGLE_PHOTOS) {
                        lowerGoogle++
                    } else {
                        lowerPhone++
                    }
                }
            }
        }
        val allGoogleItems = allLibraryPhotos.filter { it.source == PhotoSource.GOOGLE_PHOTOS }
        val backedUpLocalItems = exportAnalysis.candidates
            .filter {
                it.status == ExportMatchStatus.EXACT_ALREADY_ON_GOOGLE_PHOTOS ||
                    it.status == ExportMatchStatus.LOWER_QUALITY_LOCAL
            }
            .map { it.photo }
            .distinctBy { it.id }

        val matchedGoogleMap = LinkedHashMap<String, PhotoItem>()
        for (candidate in exportAnalysis.candidates) {
            val matchedGp = candidate.matchedGooglePhotoItem
            if (matchedGp != null) {
                matchedGoogleMap[matchedGp.id] = matchedGp
            }
        }
        for (group in duplicateGroups) {
            val hasPhone = group.items.any { it.photo.source != PhotoSource.GOOGLE_PHOTOS }
            val hasGoogle = group.items.any { it.photo.source == PhotoSource.GOOGLE_PHOTOS }
            if (hasPhone && hasGoogle) {
                for (item in group.items) {
                    if (item.photo.source == PhotoSource.GOOGLE_PHOTOS) {
                        matchedGoogleMap[item.photo.id] = item.photo
                    }
                }
            }
        }

        GooglePhotosSyncSummary(
            syncedLibraryCount = allGoogleItems.size,
            backedUpLocalCount = exportAnalysis.exactDuplicateCount,
            pendingUploadCount = exportAnalysis.newCount,
            upgradesAvailableCount = exportAnalysis.upgradeCount,
            lowerQualityLocalCount = exportAnalysis.lowerQualityLocalCount,
            duplicateGroupCount = duplicateGroups.size,
            lowerQualityDuplicateCount = lowerPhone + lowerGoogle,
            lowerQualityPhoneCount = lowerPhone,
            lowerQualityGooglePhotosCount = lowerGoogle,
            reclaimableDuplicateBytes = reclaimable,
            lastSyncMillis = lastSyncMillis,
            isSyncing = false,
            backedUpLocalPhotoIds = backedUpLocalItems.map { it.id },
            backedUpLocalReclaimableBytes = backedUpLocalItems.sumOf { it.sizeBytes.coerceAtLeast(0L) },
            matchedGooglePhotoIds = matchedGoogleMap.keys.toList(),
            matchedGooglePhotosReclaimableBytes = matchedGoogleMap.values.sumOf { it.sizeBytes.coerceAtLeast(0L) },
            allGooglePhotoIds = allGoogleItems.map { it.id }
        )
    }

    suspend fun analyzeIncomingImports(
        persistedPairs: List<Pair<Uri, String>>,
        existingPhotos: List<PhotoItem>,
        fromGooglePhotos: Boolean,
        openFirstInViewer: Boolean
    ): ImportDuplicateAnalysis = withContext(Dispatchers.IO) {
        val existingFingerprints = existingPhotos.map { it to getFingerprint(it) }

        val inspections = persistedPairs.map { (origUri, persistedUriStr) ->
            val resolvedUri = Uri.parse(persistedUriStr)
            val meta = inspectUriBasicMeta(resolvedUri)
            val fp = extractFingerprint(
                id = persistedUriStr,
                uri = resolvedUri,
                displayName = meta.displayName,
                sizeBytes = meta.sizeBytes,
                knownWidth = 0,
                knownHeight = 0,
                dateTakenMillis = null,
                mediaType = meta.mediaType,
                source = if (fromGooglePhotos) PhotoSource.GOOGLE_PHOTOS else PhotoSource.PHOTO_PICKER
            )

            var bestMatchPhoto: PhotoItem? = null
            var bestMatchFp: MediaFingerprint? = null
            var bestMatchType: DuplicateMatchType? = null

            for ((existingItem, existingFp) in existingFingerprints) {
                val match = DuplicateQualityLogic.isDuplicateMatch(fp, existingFp)
                if (match != null) {
                    bestMatchPhoto = existingItem
                    bestMatchFp = existingFp
                    bestMatchType = match
                    if (match == DuplicateMatchType.EXACT_FILE) break
                }
            }

            val cmp = if (bestMatchFp != null) {
                DuplicateQualityLogic.compareQuality(
                    fp.width, fp.height, fp.sizeBytes,
                    bestMatchFp.width, bestMatchFp.height, bestMatchFp.sizeBytes
                )
            } else {
                0
            }

            val incomingHigher = bestMatchFp != null && cmp > 0
            val incomingEqual = bestMatchFp != null && (bestMatchType == DuplicateMatchType.EXACT_FILE || cmp == 0)

            val label = when {
                bestMatchPhoto == null || bestMatchFp == null ->
                    "New • ${DuplicateQualityLogic.formatQualityLabel(fp)}"
                incomingHigher ->
                    "Higher quality incoming (${DuplicateQualityLogic.formatQualityLabel(fp)}) vs in-app (${DuplicateQualityLogic.formatQualityLabel(bestMatchFp)})"
                incomingEqual ->
                    "Exact duplicate of ${bestMatchPhoto.displayName}"
                else ->
                    "In-app copy is higher quality (${DuplicateQualityLogic.formatQualityLabel(bestMatchFp)}) vs incoming (${DuplicateQualityLogic.formatQualityLabel(fp)})"
            }

            ImportCandidateInspection(
                originalUri = origUri,
                persistedOrStagedUriString = persistedUriStr,
                fingerprint = fp,
                matchedExistingPhoto = bestMatchPhoto,
                matchedExistingFingerprint = bestMatchFp,
                matchType = bestMatchType,
                incomingIsHigherQuality = incomingHigher,
                incomingIsEqualQuality = incomingEqual,
                comparisonLabel = label
            )
        }

        ImportDuplicateAnalysis(
            candidates = inspections,
            fromGooglePhotos = fromGooglePhotos,
            openFirstInViewer = openFirstInViewer
        )
    }

    private data class BasicUriMeta(
        val displayName: String,
        val sizeBytes: Long,
        val mediaType: MediaType
    )

    private fun inspectUriBasicMeta(uri: Uri): BasicUriMeta {
        val resolver = context.contentResolver
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Media"
        var size = 0L
        runCatching {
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
        }
        val cleanName = GooglePhotosBridge.stripCacheHashPrefix(name)
        val mime = runCatching { resolver.getType(uri) }.getOrNull().orEmpty()
        val isVideo = mime.startsWith("video/", ignoreCase = true) ||
            cleanName.substringAfterLast('.', "").lowercase(Locale.US) in setOf("mp4", "mov", "mkv", "webm", "3gp", "m4v", "avi")
        return BasicUriMeta(
            displayName = cleanName,
            sizeBytes = size,
            mediaType = if (isVideo) MediaType.VIDEO else MediaType.PHOTO
        )
    }

    private fun extractFingerprint(
        id: String,
        uri: Uri,
        displayName: String,
        sizeBytes: Long,
        knownWidth: Int,
        knownHeight: Int,
        dateTakenMillis: Long?,
        mediaType: MediaType,
        source: PhotoSource
    ): MediaFingerprint {
        val (sha256, measuredSize) = computeSha256AndSize(uri)
        val finalSize = if (sizeBytes > 0L) sizeBytes else measuredSize

        var width = knownWidth
        var height = knownHeight
        var dHash: Long? = null
        var hasRichExif = false

        if (mediaType == MediaType.PHOTO) {
            if (width <= 0 || height <= 0) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeStream(stream, null, opts)
                        if (opts.outWidth > 0 && opts.outHeight > 0) {
                            width = opts.outWidth
                            height = opts.outHeight
                        }
                    }
                }
            }
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val orientation = exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                    if ((orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                            orientation == ExifInterface.ORIENTATION_TRANSVERSE) &&
                        width > 0 && height > 0
                    ) {
                        val tmp = width
                        width = height
                        height = tmp
                    }
                    hasRichExif = !exif.getAttribute(ExifInterface.TAG_MAKE).isNullOrBlank() ||
                        !exif.getAttribute(ExifInterface.TAG_MODEL).isNullOrBlank()
                }
            }
            dHash = computeImageDHash(uri, width, height)
        } else {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                if (width <= 0 || height <= 0) {
                    val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    val rot = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    if (rawW > 0 && rawH > 0) {
                        width = if (rot == 90 || rot == 270) rawH else rawW
                        height = if (rot == 90 || rot == 270) rawW else rawH
                    }
                }
                val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null) {
                    dHash = computeBitmapDHash(frame)
                    frame.recycle()
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { retriever.release() }
            }
        }

        return MediaFingerprint(
            id = id,
            displayName = displayName,
            sha256 = sha256,
            dHash = dHash,
            width = width,
            height = height,
            sizeBytes = finalSize,
            dateTakenMillis = dateTakenMillis,
            mediaType = mediaType,
            source = source,
            hasRichExif = hasRichExif
        )
    }

    private fun computeSha256AndSize(uri: Uri): Pair<String, Long> {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            val buffer = ByteArray(32 * 1024)
            context.contentResolver.openInputStream(uri)?.use { stream ->
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    total += read
                }
            } ?: return@runCatching "" to 0L
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            hex to total
        }.getOrDefault("" to 0L)
    }

    private fun computeImageDHash(uri: Uri, width: Int, height: Int): Long? {
        return runCatching {
            val sampleSize = if (width > 0 && height > 0) {
                var s = 1
                val maxDim = maxOf(width, height)
                while (maxDim / s > 160) {
                    s *= 2
                }
                s
            } else {
                8
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return@runCatching null

            try {
                computeBitmapDHash(decoded)
            } finally {
                decoded.recycle()
            }
        }.getOrNull()
    }

    private fun computeBitmapDHash(source: Bitmap): Long {
        val scaled = Bitmap.createScaledBitmap(source, 9, 8, true)
        return try {
            var hash = 0L
            var bit = 0
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val leftPixel = scaled.getPixel(x, y)
                    val rightPixel = scaled.getPixel(x + 1, y)
                    val leftLum = luminance(leftPixel)
                    val rightLum = luminance(rightPixel)
                    if (leftLum > rightLum) {
                        hash = hash or (1L shl bit)
                    }
                    bit++
                }
            }
            hash
        } finally {
            if (scaled !== source) {
                scaled.recycle()
            }
        }
    }

    private fun luminance(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return (r * 299 + g * 587 + b * 114) / 1000
    }
}
