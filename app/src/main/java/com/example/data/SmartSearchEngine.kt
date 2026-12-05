package com.example.data

import android.content.Context
import android.location.Geocoder
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

enum class SmartSearchPreset(
    val label: String,
    val subtitle: String
) {
    ALL("Everything", "Show all photos and videos"),
    PHOTOS_ONLY("Photos only", "Hide videos and motion clips"),
    VIDEOS_ONLY("Videos only", "All recorded clips and movies"),
    ULTRA_HDR("Ultra HDR", "Photos with HDR gain maps"),
    WITH_LOCATION("Has location", "Photos & videos with GPS coordinates"),
    SCREENSHOTS("Screenshots & screen", "Screenshots and screen recordings"),
    SELFIES("Selfies & portraits", "Front camera and portrait shots"),
    HIGH_RES("High resolution (12MP+)", "Sharp high-detail photos & 4K video"),
    LARGE_FILES("Large files (10MB+)", "Large raw photos & long videos"),
    RECENT_30_DAYS("Last 30 days", "Captured within the past month")
}

data class IndexedMediaTraits(
    val signature: String,
    val cameraLabel: String? = null,
    val placeLabel: String? = null,
    val hasLocation: Boolean = false,
    val isUltraHdr: Boolean = false
)

data class SmartSearchFacetSummary(
    val countsByPreset: Map<SmartSearchPreset, Int> = emptyMap(),
    val topCameras: List<Pair<String, Int>> = emptyList(),
    val topLocations: List<Pair<String, Int>> = emptyList(),
    val isIndexing: Boolean = false
)

class SmartSearchEngine(private val context: Context) {

    private val cacheLock = Any()
    private var inMemoryCache: MutableMap<String, IndexedMediaTraits>? = null

    companion object {
        private const val INDEX_FILE_NAME = "smart_search_index.json"
    }

    private fun indexFile(): File = File(context.filesDir, INDEX_FILE_NAME)

    fun signatureFor(photo: PhotoItem): String =
        "${photo.id}|${photo.sizeBytes}|${photo.dateModifiedMillis}"

    fun getCachedTraitsSnapshot(): Map<String, IndexedMediaTraits> {
        synchronized(cacheLock) {
            if (inMemoryCache == null) {
                inMemoryCache = loadCacheFromDiskLocked()
            }
            return inMemoryCache!!.toMap()
        }
    }

    suspend fun indexNewItems(
        photos: List<PhotoItem>,
        onBatchIndexed: (Map<String, IndexedMediaTraits>) -> Unit
    ) = withContext(Dispatchers.IO) {
        val currentMap = getCachedTraitsSnapshot().toMutableMap()
        val unindexed = photos.filter { signatureFor(it) !in currentMap }
        if (unindexed.isEmpty()) return@withContext

        var dirty = false
        var batchCount = 0
        for (photo in unindexed) {
            val sig = signatureFor(photo)
            val traits = extractQuickTraits(photo, sig)
            currentMap[sig] = traits
            synchronized(cacheLock) {
                if (inMemoryCache == null) {
                    inMemoryCache = mutableMapOf()
                }
                inMemoryCache!![sig] = traits
            }
            dirty = true
            batchCount++
            if (batchCount % 25 == 0) {
                onBatchIndexed(currentMap.toMap())
            }
        }
        if (dirty) {
            synchronized(cacheLock) {
                persistCacheLocked(currentMap)
            }
            onBatchIndexed(currentMap.toMap())
        }
    }

    fun matches(
        photo: PhotoItem,
        traits: IndexedMediaTraits?,
        preset: SmartSearchPreset,
        selectedCamera: String?,
        selectedLocation: String?,
        query: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!matchesPreset(photo, traits, preset, nowMillis)) return false

        if (!selectedCamera.isNullOrBlank()) {
            val cam = traits?.cameraLabel ?: return false
            if (!cam.equals(selectedCamera, ignoreCase = true)) return false
        }

        if (!selectedLocation.isNullOrBlank()) {
            val place = traits?.placeLabel ?: return false
            if (!place.contains(selectedLocation, ignoreCase = true)) return false
        }

        val cleanQuery = query.trim().lowercase(Locale.getDefault())
        if (cleanQuery.isEmpty()) return true

        val terms = cleanQuery.split(Regex("\\s+")).filter { it.isNotBlank() }
        val yearStr = SimpleDateFormat("yyyy MMMM MMM", Locale.US)
            .format(Date(photo.effectiveOriginalTimestampMillis))
            .lowercase(Locale.US)

        return terms.all { term ->
            photo.displayName.lowercase().contains(term) ||
                photo.folderPath.lowercase().contains(term) ||
                yearStr.contains(term) ||
                (photo.isVideo && ("video".contains(term) || "clip".contains(term) || "movie".contains(term))) ||
                (!photo.isVideo && "photo".contains(term)) ||
                (traits?.cameraLabel?.lowercase()?.contains(term) == true) ||
                (traits?.placeLabel?.lowercase()?.contains(term) == true) ||
                (traits?.isUltraHdr == true && ("hdr".contains(term) || "ultrahdr".contains(term))) ||
                (isScreenshot(photo) && "screenshot".contains(term)) ||
                (isSelfie(photo, traits) && "selfie".contains(term))
        }
    }

    fun buildFacetSummary(
        photos: List<PhotoItem>,
        traitsBySig: Map<String, IndexedMediaTraits>,
        isIndexing: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): SmartSearchFacetSummary {
        val presetCounts = LinkedHashMap<SmartSearchPreset, Int>()
        SmartSearchPreset.entries.forEach { presetCounts[it] = 0 }

        val cameraCounts = LinkedHashMap<String, Int>()
        val locationCounts = LinkedHashMap<String, Int>()

        for (photo in photos) {
            val traits = traitsBySig[signatureFor(photo)]
            for (preset in SmartSearchPreset.entries) {
                if (matchesPreset(photo, traits, preset, nowMillis)) {
                    presetCounts[preset] = (presetCounts[preset] ?: 0) + 1
                }
            }
            traits?.cameraLabel?.takeIf { it.isNotBlank() }?.let { cam ->
                cameraCounts[cam] = (cameraCounts[cam] ?: 0) + 1
            }
            traits?.placeLabel?.takeIf { it.isNotBlank() }?.let { loc ->
                locationCounts[loc] = (locationCounts[loc] ?: 0) + 1
            }
        }

        return SmartSearchFacetSummary(
            countsByPreset = presetCounts,
            topCameras = cameraCounts.entries
                .sortedByDescending { it.value }
                .take(5)
                .map { it.key to it.value },
            topLocations = locationCounts.entries
                .sortedByDescending { it.value }
                .take(5)
                .map { it.key to it.value },
            isIndexing = isIndexing
        )
    }

    private fun matchesPreset(
        photo: PhotoItem,
        traits: IndexedMediaTraits?,
        preset: SmartSearchPreset,
        nowMillis: Long
    ): Boolean {
        return when (preset) {
            SmartSearchPreset.ALL -> true
            SmartSearchPreset.PHOTOS_ONLY -> !photo.isVideo
            SmartSearchPreset.VIDEOS_ONLY -> photo.isVideo
            SmartSearchPreset.ULTRA_HDR -> !photo.isVideo && traits?.isUltraHdr == true
            SmartSearchPreset.WITH_LOCATION -> traits?.hasLocation == true
            SmartSearchPreset.SCREENSHOTS -> isScreenshot(photo)
            SmartSearchPreset.SELFIES -> isSelfie(photo, traits)
            SmartSearchPreset.HIGH_RES -> isHighRes(photo)
            SmartSearchPreset.LARGE_FILES -> photo.sizeBytes >= 10L * 1024L * 1024L
            SmartSearchPreset.RECENT_30_DAYS -> {
                val cutoff = nowMillis - 30L * 24L * 60L * 60L * 1000L
                photo.effectiveOriginalTimestampMillis >= cutoff
            }
        }
    }

    private fun isScreenshot(photo: PhotoItem): Boolean {
        val folder = photo.folderPath.lowercase(Locale.US)
        val name = photo.displayName.lowercase(Locale.US)
        return folder.contains("screenshot") ||
            folder.contains("screen_capture") ||
            folder.contains("screenrecord") ||
            name.startsWith("screenshot") ||
            name.startsWith("screen_recording") ||
            name.startsWith("screenrecord")
    }

    private fun isSelfie(photo: PhotoItem, traits: IndexedMediaTraits?): Boolean {
        val folder = photo.folderPath.lowercase(Locale.US)
        val name = photo.displayName.lowercase(Locale.US)
        val cam = traits?.cameraLabel?.lowercase(Locale.US).orEmpty()
        return folder.contains("selfie") ||
            name.contains("selfie") ||
            name.contains("portrait") ||
            cam.contains("front") ||
            cam.contains("true depth")
    }

    private fun isHighRes(photo: PhotoItem): Boolean {
        val w = photo.width
        val h = photo.height
        if (w <= 0 || h <= 0) return false
        return if (photo.isVideo) {
            min(w, h) >= 2160 || max(w, h) >= 3840
        } else {
            w.toLong() * h.toLong() >= 11_500_000L
        }
    }

    @Suppress("DEPRECATION")
    private fun extractQuickTraits(photo: PhotoItem, signature: String): IndexedMediaTraits {
        var cameraLabel: String? = null
        var hasLocation = false
        var placeLabel: String? = null
        var isUltraHdr = false

        if (photo.isVideo) {
            val retriever = MediaMetadataRetriever()
            try {
                val videoUri = CameraFolderScanner.resolveOriginalLocationUri(context, photo.uri)
                try {
                    retriever.setDataSource(context, videoUri)
                } catch (_: Throwable) {
                    retriever.setDataSource(context, photo.uri)
                }
                cameraLabel = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_WRITER)
                    ?.takeIf { it.isNotBlank() }
                    ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_AUTHOR)
                        ?.takeIf { it.isNotBlank() }
                val rawLoc = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)
                if (!rawLoc.isNullOrBlank()) {
                    val match = Regex("""([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""").find(rawLoc)
                    val lat = match?.groupValues?.getOrNull(1)?.toDoubleOrNull()
                    val lng = match?.groupValues?.getOrNull(2)?.toDoubleOrNull()
                    if (lat != null && lng != null && (lat != 0.0 || lng != 0.0)) {
                        hasLocation = true
                        placeLabel = reverseGeocodeCity(lat, lng)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { retriever.release() }
            }
        } else {
            runCatching {
                val exifUri = CameraFolderScanner.resolveOriginalLocationUri(context, photo.uri)
                val stream = runCatching { context.contentResolver.openInputStream(exifUri) }.getOrNull()
                    ?: context.contentResolver.openInputStream(photo.uri)
                stream?.use { input ->
                    val exif = ExifInterface(input)
                    val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
                    val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
                    cameraLabel = when {
                        model.isBlank() && make.isBlank() -> null
                        make.isNotBlank() && model.startsWith(make, ignoreCase = true) -> model
                        make.isNotBlank() && model.isNotBlank() -> "$make $model"
                        else -> model.ifBlank { make }
                    }
                    val latLong = FloatArray(2)
                    if (exif.getLatLong(latLong)) {
                        val lat = latLong[0].toDouble()
                        val lng = latLong[1].toDouble()
                        if (!lat.isNaN() && !lng.isNaN() && (lat != 0.0 || lng != 0.0)) {
                            hasLocation = true
                            placeLabel = reverseGeocodeCity(lat, lng)
                        }
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                isUltraHdr = HdrImageUtils.probeUltraHdrInfo(context, photo.uri).first
            }
        }

        return IndexedMediaTraits(
            signature = signature,
            cameraLabel = cameraLabel,
            placeLabel = placeLabel,
            hasLocation = hasLocation,
            isUltraHdr = isUltraHdr
        )
    }

    @Suppress("DEPRECATION")
    private fun reverseGeocodeCity(latitude: Double, longitude: Double): String? {
        if (!Geocoder.isPresent()) return null
        return runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            val addr = addresses?.firstOrNull() ?: return@runCatching null
            listOfNotNull(
                addr.locality?.takeIf { it.isNotBlank() } ?: addr.subAdminArea?.takeIf { it.isNotBlank() },
                addr.countryName?.takeIf { it.isNotBlank() }
            ).distinct().joinToString(", ").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun loadCacheFromDiskLocked(): MutableMap<String, IndexedMediaTraits> {
        val file = indexFile()
        if (!file.exists()) return mutableMapOf()
        val result = LinkedHashMap<String, IndexedMediaTraits>()
        runCatching {
            val array = JSONArray(file.readText())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val sig = obj.optString("s")
                if (sig.isBlank()) continue
                result[sig] = IndexedMediaTraits(
                    signature = sig,
                    cameraLabel = obj.optString("c").takeIf { it.isNotBlank() },
                    placeLabel = obj.optString("p").takeIf { it.isNotBlank() },
                    hasLocation = obj.optBoolean("l", false),
                    isUltraHdr = obj.optBoolean("h", false)
                )
            }
        }
        return result
    }

    private fun persistCacheLocked(map: Map<String, IndexedMediaTraits>) {
        runCatching {
            val array = JSONArray()
            map.values.toList().takeLast(3000).forEach { traits ->
                array.put(
                    JSONObject().apply {
                        put("s", traits.signature)
                        traits.cameraLabel?.let { put("c", it) }
                        traits.placeLabel?.let { put("p", it) }
                        if (traits.hasLocation) put("l", true)
                        if (traits.isUltraHdr) put("h", true)
                    }
                )
            }
            indexFile().writeText(array.toString())
        }
    }
}
