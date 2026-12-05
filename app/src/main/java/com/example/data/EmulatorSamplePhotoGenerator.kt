package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class SampleSceneStyle {
    ALPINE_SUNSET,
    AURORA_NIGHT,
    OCEAN_GOLDEN_HOUR,
    NEON_CITYLINE,
    DESERT_DUNES,
    MISTY_FOREST,
    BOTANICAL_BOKEH,
    SUNLIT_ARCHES,
    COASTAL_CLIFFS,
    EDITORIAL_GEOMETRY
}

data class SamplePhotoSpec(
    val index: Int,
    val displayName: String,
    val relativePath: String,
    val width: Int,
    val height: Int,
    val dateTakenMillis: Long,
    val sceneStyle: SampleSceneStyle,
    val paletteSeed: Int,
    val cameraMake: String,
    val cameraModel: String,
    val fNumber: String,
    val exposureTime: String,
    val iso: String,
    val focalLength: String,
    val latitude: Double,
    val longitude: Double
)

object EmulatorSamplePhotoPlanner {

    private data class Landmark(val label: String, val lat: Double, val lng: Double)

    private val landmarks = listOf(
        Landmark("San Francisco", 37.8199, -122.4783),
        Landmark("Dolomites", 46.5405, 12.1357),
        Landmark("Tokyo", 35.6595, 139.7004),
        Landmark("Paris", 48.8584, 2.2945),
        Landmark("Hallstatt", 47.5622, 13.6493),
        Landmark("Reykjavik", 64.1466, -21.9426),
        Landmark("Amalfi", 40.6340, 14.6027),
        Landmark("Yosemite", 37.7459, -119.5332),
        Landmark("Kyoto", 35.0116, 135.6761),
        Landmark("Santorini", 36.4618, 25.3753)
    )

    private val cameraProfiles = listOf(
        arrayOf("Google", "Pixel 9 Pro", "1.7", "0.002", "64", "24/1"),
        arrayOf("Google", "Pixel 9 Pro", "2.8", "0.004", "125", "113/1"),
        arrayOf("Leica", "Q3", "2.0", "0.001", "100", "28/1"),
        arrayOf("Fujifilm", "X100VI", "2.0", "0.008", "200", "23/1"),
        arrayOf("Sony", "ILCE-7CM2", "2.8", "0.005", "400", "35/1")
    )

    // Relative paths all under DCIM/Camera so Android MediaStore returns app-owned items
    // immediately even before broad storage permission is granted.
    private val folderAssignments = listOf(
        "DCIM/Camera/",
        "DCIM/Camera/",
        "DCIM/Camera/",
        "DCIM/Camera/",
        "DCIM/Camera/",
        "DCIM/Camera/",
        "DCIM/Camera/",
        "DCIM/Camera/",
        "DCIM/Camera/2026 Alps Trip/",
        "DCIM/Camera/2026 Alps Trip/",
        "DCIM/Camera/2026 Alps Trip/",
        "DCIM/Camera/2026 Alps Trip/",
        "DCIM/Camera/May 2026/",
        "DCIM/Camera/May 2026/",
        "DCIM/Camera/May 2026/",
        "DCIM/Camera/City Nights/",
        "DCIM/Camera/City Nights/",
        "DCIM/Camera/City Nights/",
        "DCIM/Camera/Coastal Views/",
        "DCIM/Camera/Coastal Views/"
    )

    // Day offsets spanning Today, This week, Last weeks, Months, and 1 Year
    private val dayOffsets = listOf(
        0.04, 0.12, 0.25, 0.40,
        1.2, 2.3, 3.6, 5.1,
        9.4, 14.2, 19.7, 26.3,
        42.0, 68.5, 112.0, 165.0,
        228.0, 290.0, 345.0, 410.0
    )

    fun isEmulatorBuild(
        fingerprint: String = Build.FINGERPRINT.orEmpty(),
        model: String = Build.MODEL.orEmpty(),
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        brand: String = Build.BRAND.orEmpty(),
        device: String = Build.DEVICE.orEmpty(),
        product: String = Build.PRODUCT.orEmpty(),
        hardware: String = Build.HARDWARE.orEmpty()
    ): Boolean {
        val fp = fingerprint.lowercase(Locale.US)
        val mdl = model.lowercase(Locale.US)
        val mfg = manufacturer.lowercase(Locale.US)
        val br = brand.lowercase(Locale.US)
        val dev = device.lowercase(Locale.US)
        val prod = product.lowercase(Locale.US)
        val hw = hardware.lowercase(Locale.US)

        return fp.startsWith("generic") ||
            fp.startsWith("unknown") ||
            fp.contains("emulator") ||
            fp.contains("cuttlefish") ||
            mdl.contains("google_sdk") ||
            mdl.contains("emulator") ||
            mdl.contains("android sdk built for") ||
            mdl.contains("cuttlefish") ||
            mfg.contains("genymotion") ||
            hw.contains("goldfish") ||
            hw.contains("ranchu") ||
            hw.contains("cutf") ||
            prod.contains("sdk") ||
            prod.contains("emulator") ||
            prod.contains("cf_x86") ||
            prod.contains("aosp_cf") ||
            (br.startsWith("generic") && dev.startsWith("generic"))
    }

    fun toExifDms(coordinate: Double): String {
        val absolute = abs(coordinate)
        val degrees = floor(absolute).toInt()
        val minutesFull = (absolute - degrees) * 60.0
        val minutes = floor(minutesFull).toInt()
        val secondsHundredths = ((minutesFull - minutes) * 60.0 * 100.0).roundToInt()
        return "$degrees/1,$minutes/1,$secondsHundredths/100"
    }

    fun buildSampleSpecs(
        count: Int = 20,
        nowMillis: Long = System.currentTimeMillis(),
        seed: Long = nowMillis
    ): List<SamplePhotoSpec> {
        if (count <= 0) return emptyList()
        val rng = Random(seed)
        val styles = SampleSceneStyle.entries.toList()
        val shuffledFolders = folderAssignments.shuffled(rng)
        val dateStampFmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

        return (0 until count).map { i ->
            val offsetDays = dayOffsets[i % dayOffsets.size] + (i / dayOffsets.size) * 3.0
            val jitterMinutes = rng.nextInt(-35, 36)
            val dateTakenMillis = (nowMillis - (offsetDays * 86_400_000.0).toLong() + jitterMinutes * 60_000L)
                .coerceAtMost(nowMillis - 10_000L)
            val isLandscape = (i % 3 != 0) xor rng.nextBoolean()
            val width = if (isLandscape) 1440 else 1080
            val height = if (isLandscape) 1080 else 1440
            val folder = if (i < 4) "DCIM/Camera/" else shuffledFolders[i % shuffledFolders.size]
            val style = styles[(i + rng.nextInt(styles.size)) % styles.size]
            val landmark = landmarks[(i + rng.nextInt(landmarks.size)) % landmarks.size]
            val camera = cameraProfiles[rng.nextInt(cameraProfiles.size)]
            val uniqueTag = rng.nextInt(100, 999)
            val stamp = dateStampFmt.format(Date(dateTakenMillis))

            SamplePhotoSpec(
                index = i,
                displayName = "IMG_${stamp}_${uniqueTag}.jpg",
                relativePath = folder,
                width = width,
                height = height,
                dateTakenMillis = dateTakenMillis,
                sceneStyle = style,
                paletteSeed = rng.nextInt(),
                cameraMake = camera[0],
                cameraModel = camera[1],
                fNumber = camera[2],
                exposureTime = camera[3],
                iso = camera[4],
                focalLength = camera[5],
                latitude = landmark.lat + rng.nextDouble(-0.015, 0.015),
                longitude = landmark.lng + rng.nextDouble(-0.015, 0.015)
            )
        }
    }
}

object EmulatorSamplePhotoGenerator {

    /**
     * Generates [count] distinct, high-resolution procedural JPEG photos and inserts them
     * into Android's MediaStore under DCIM/Camera (and subfolders) with realistic timestamps,
     * camera EXIF metadata, and GPS coordinates.
     */
    suspend fun generateSamplePhotosInMediaStore(
        context: Context,
        count: Int = 20,
        seed: Long = System.currentTimeMillis()
    ): List<Uri> = withContext(Dispatchers.IO) {
        val specs = EmulatorSamplePhotoPlanner.buildSampleSpecs(
            count = count,
            nowMillis = System.currentTimeMillis(),
            seed = seed
        )
        val createdUris = ArrayList<Uri>(specs.size)
        val exifDateFmt = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US)

        for (spec in specs) {
            val uri = insertRenderedSample(context, spec, exifDateFmt)
            if (uri != null) {
                createdUris.add(uri)
            }
        }
        AppLogger.i(
            AppLogCategory.MEDIA,
            "SamplePhotos",
            "Generated ${createdUris.size}/$count sample photos in MediaStore"
        )
        createdUris
    }

    private fun insertRenderedSample(
        context: Context,
        spec: SamplePhotoSpec,
        exifDateFmt: SimpleDateFormat
    ): Uri? {
        val bitmap = renderProceduralPhoto(spec)
        val tempFile = File(context.cacheDir, "sample_${spec.index}_${System.nanoTime()}.jpg")
        try {
            FileOutputStream(tempFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
        } finally {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }

        runCatching {
            val exif = ExifInterface(tempFile.absolutePath)
            val dateText = exifDateFmt.format(Date(spec.dateTakenMillis))
            exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, dateText)
            exif.setAttribute(ExifInterface.TAG_DATETIME, dateText)
            exif.setAttribute(ExifInterface.TAG_MAKE, spec.cameraMake)
            exif.setAttribute(ExifInterface.TAG_MODEL, spec.cameraModel)
            exif.setAttribute(ExifInterface.TAG_F_NUMBER, spec.fNumber)
            exif.setAttribute(ExifInterface.TAG_EXPOSURE_TIME, spec.exposureTime)
            exif.setAttribute(ExifInterface.TAG_FOCAL_LENGTH, spec.focalLength)
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, EmulatorSamplePhotoPlanner.toExifDms(spec.latitude))
            exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, if (spec.latitude >= 0.0) "N" else "S")
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, EmulatorSamplePhotoPlanner.toExifDms(spec.longitude))
            exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, if (spec.longitude >= 0.0) "E" else "W")
            exif.saveAttributes()
        }

        return try {
            val resolver = context.contentResolver
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val dateSeconds = (spec.dateTakenMillis / 1000L).coerceAtLeast(1L)
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, spec.displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.WIDTH, spec.width)
                put(MediaStore.Images.Media.HEIGHT, spec.height)
                put(MediaStore.Images.Media.DATE_TAKEN, spec.dateTakenMillis)
                put(MediaStore.Images.Media.DATE_MODIFIED, dateSeconds)
                put(MediaStore.Images.Media.DATE_ADDED, dateSeconds)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, spec.relativePath)
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val inserted = resolver.insert(collection, values) ?: return null
            val wrote = resolver.openOutputStream(inserted, "w")?.use { out ->
                tempFile.inputStream().use { input ->
                    input.copyTo(out)
                }
                true
            } ?: false

            if (!wrote) {
                runCatching { resolver.delete(inserted, null, null) }
                return null
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publish = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                    put(MediaStore.Images.Media.DATE_TAKEN, spec.dateTakenMillis)
                    put(MediaStore.Images.Media.DATE_MODIFIED, dateSeconds)
                }
                resolver.update(inserted, publish, null, null)
            }
            inserted
        } catch (t: Throwable) {
            AppLogger.w(
                AppLogCategory.MEDIA,
                "SamplePhotos",
                "Failed to insert sample photo ${spec.displayName}: ${t.message}"
            )
            null
        } finally {
            tempFile.delete()
        }
    }

    private fun renderProceduralPhoto(spec: SamplePhotoSpec): Bitmap {
        val w = spec.width
        val h = spec.height
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rng = Random(spec.paletteSeed)
        val wf = w.toFloat()
        val hf = h.toFloat()

        when (spec.sceneStyle) {
            SampleSceneStyle.ALPINE_SUNSET -> drawAlpineSunset(canvas, wf, hf, rng)
            SampleSceneStyle.AURORA_NIGHT -> drawAuroraNight(canvas, wf, hf, rng)
            SampleSceneStyle.OCEAN_GOLDEN_HOUR -> drawOceanGoldenHour(canvas, wf, hf, rng)
            SampleSceneStyle.NEON_CITYLINE -> drawNeonCityline(canvas, wf, hf, rng)
            SampleSceneStyle.DESERT_DUNES -> drawDesertDunes(canvas, wf, hf, rng)
            SampleSceneStyle.MISTY_FOREST -> drawMistyForest(canvas, wf, hf, rng)
            SampleSceneStyle.BOTANICAL_BOKEH -> drawBotanicalBokeh(canvas, wf, hf, rng)
            SampleSceneStyle.SUNLIT_ARCHES -> drawSunlitArches(canvas, wf, hf, rng)
            SampleSceneStyle.COASTAL_CLIFFS -> drawCoastalCliffs(canvas, wf, hf, rng)
            SampleSceneStyle.EDITORIAL_GEOMETRY -> drawEditorialGeometry(canvas, wf, hf, rng)
        }

        drawSubtleVignetteAndBokehDust(canvas, wf, hf, rng)
        return bmp
    }

    private fun hsv(hue: Float, sat: Float, value: Float, alpha: Int = 255): Int {
        val h = ((hue % 360f) + 360f) % 360f
        return Color.HSVToColor(alpha, floatArrayOf(h, sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)))
    }

    private fun drawAlpineSunset(canvas: Canvas, w: Float, h: Float, rng: Random) {
        val baseHue = rng.nextFloat() * 45f + 5f // warm coral/gold/rose
        val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * 0.68f,
                intArrayOf(
                    hsv(baseHue + 205f, 0.55f, 0.28f),
                    hsv(baseHue + 335f, 0.48f, 0.62f),
                    hsv(baseHue + 18f, 0.72f, 0.94f)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, skyPaint)

        // Glowing sun disc
        val sunX = w * (0.28f + rng.nextFloat() * 0.44f)
        val sunY = h * (0.34f + rng.nextFloat() * 0.14f)
        val sunRadius = w * 0.24f
        val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                sunX, sunY, sunRadius,
                intArrayOf(
                    Color.argb(245, 255, 250, 224),
                    hsv(baseHue + 26f, 0.65f, 1f, 150),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.18f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(sunX, sunY, sunRadius, sunPaint)

        // 4 layered mountain ridges
        val ridgeCount = 4
        for (layer in 0 until ridgeCount) {
            val t = layer / (ridgeCount - 1f)
            val baseY = h * (0.46f + t * 0.24f)
            val amp = h * (0.14f - t * 0.03f)
            val path = Path().apply {
                moveTo(0f, h)
                lineTo(0f, baseY)
                val steps = 12
                for (s in 1..steps) {
                    val x = w * (s.toFloat() / steps)
                    val peak = sin(s * (0.9f + layer * 0.35f) + rng.nextFloat() * 1.4f) * amp * 0.6f +
                        (rng.nextFloat() - 0.5f) * amp * 0.55f
                    lineTo(x, baseY - abs(peak) + t * 18f)
                }
                lineTo(w, h)
                close()
            }
            val ridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = hsv(baseHue + 218f + layer * 6f, 0.38f + t * 0.18f, 0.42f - t * 0.26f)
            }
            canvas.drawPath(path, ridgePaint)
        }

        // Reflective lake foreground
        val lakeTop = h * 0.72f
        val lakePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, lakeTop, 0f, h,
                hsv(baseHue + 22f, 0.55f, 0.65f),
                hsv(baseHue + 215f, 0.58f, 0.18f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, lakeTop, w, h, lakePaint)

        val shimmerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 255, 240, 200)
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 26) {
            val ry = lakeTop + (h - lakeTop) * (i / 26f) + rng.nextFloat() * 8f
            val spread = (1f - i / 28f) * w * 0.26f + w * 0.04f
            shimmerPaint.strokeWidth = 3f + i * 0.25f
            canvas.drawLine(sunX - spread, ry, sunX + spread, ry, shimmerPaint)
        }
    }

    private fun drawAuroraNight(canvas: Canvas, w: Float, h: Float, rng: Random) {
        val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h,
                intArrayOf(Color.rgb(6, 11, 28), Color.rgb(12, 26, 48), Color.rgb(10, 18, 32)),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, skyPaint)

        // Stars
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 140) {
            val sx = rng.nextFloat() * w
            val sy = rng.nextFloat() * h * 0.72f
            val sr = 1.2f + rng.nextFloat() * 2.8f
            starPaint.color = Color.argb(rng.nextInt(120, 255), 230, 244, 255)
            canvas.drawCircle(sx, sy, sr, starPaint)
        }

        // Aurora ribbons
        val auroraHue = if (rng.nextBoolean()) 152f else 172f
        for (ribbon in 0 until 3) {
            val yStart = h * (0.14f + ribbon * 0.12f)
            val ribbonPath = Path().apply {
                moveTo(-w * 0.1f, yStart + h * 0.22f)
                cubicTo(
                    w * 0.25f, yStart - h * 0.12f,
                    w * 0.65f, yStart + h * 0.18f,
                    w * 1.1f, yStart - h * 0.04f
                )
                lineTo(w * 1.1f, yStart + h * 0.24f)
                cubicTo(
                    w * 0.65f, yStart + h * 0.42f,
                    w * 0.25f, yStart + h * 0.12f,
                    -w * 0.1f, yStart + h * 0.44f
                )
                close()
            }
            val auroraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, yStart - h * 0.1f, 0f, yStart + h * 0.35f,
                    intArrayOf(
                        Color.TRANSPARENT,
                        hsv(auroraHue + ribbon * 38f, 0.85f, 0.92f, 155),
                        hsv(auroraHue + 95f + ribbon * 20f, 0.78f, 0.82f, 95),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.35f, 0.68f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(ribbonPath, auroraPaint)
        }

        // Snowy silhouette peaks
        val ridge = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.76f)
            lineTo(w * 0.22f, h * 0.62f)
            lineTo(w * 0.45f, h * 0.74f)
            lineTo(w * 0.74f, h * 0.58f)
            lineTo(w, h * 0.72f)
            lineTo(w, h)
            close()
        }
        canvas.drawPath(ridge, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(9, 15, 24) })
    }

    private fun drawOceanGoldenHour(canvas: Canvas, w: Float, h: Float, rng: Random) {
        val horizonY = h * (0.48f + rng.nextFloat() * 0.1f)
        val warmHue = 16f + rng.nextFloat() * 24f
        canvas.drawRect(
            0f, 0f, w, horizonY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, horizonY,
                    intArrayOf(
                        hsv(215f, 0.48f, 0.52f),
                        hsv(warmHue + 12f, 0.56f, 0.86f),
                        hsv(warmHue + 28f, 0.78f, 0.98f)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Soft clouds
        val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(65, 255, 242, 224) }
        for (i in 0 until 8) {
            val cx = rng.nextFloat() * w
            val cy = h * (0.1f + rng.nextFloat() * 0.28f)
            canvas.drawOval(RectF(cx - w * 0.18f, cy - 22f, cx + w * 0.18f, cy + 22f), cloudPaint)
        }

        // Sun
        val sunX = w * (0.35f + rng.nextFloat() * 0.3f)
        canvas.drawCircle(
            sunX, horizonY - h * 0.04f, w * 0.09f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 245, 205) }
        )

        // Sea
        canvas.drawRect(
            0f, horizonY, w, h,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, horizonY, 0f, h,
                    intArrayOf(
                        hsv(warmHue + 16f, 0.58f, 0.68f),
                        hsv(204f, 0.65f, 0.44f),
                        hsv(210f, 0.74f, 0.22f)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Wave highlights
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        for (i in 0 until 45) {
            val progress = i / 45f
            val wy = horizonY + (h - horizonY) * progress
            val halfSpan = (0.08f + progress * 0.28f) * w
            val cx = sunX + (rng.nextFloat() - 0.5f) * w * 0.15f
            wavePaint.color = Color.argb((125 - progress * 65).toInt().coerceIn(25, 130), 255, 228, 178)
            wavePaint.strokeWidth = 3f + progress * 7f
            canvas.drawLine(cx - halfSpan * 0.6f, wy, cx + halfSpan * 0.6f, wy, wavePaint)
        }
    }

    private fun drawNeonCityline(canvas: Canvas, w: Float, h: Float, rng: Random) {
        val neonHue = listOf(190f, 315f, 265f, 22f)[rng.nextInt(4)]
        canvas.drawRect(
            0f, 0f, w, h,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        hsv(245f, 0.62f, 0.14f),
                        hsv(neonHue, 0.64f, 0.36f),
                        hsv(230f, 0.70f, 0.10f)
                    ),
                    floatArrayOf(0f, 0.58f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Skyline buildings
        val buildingCount = 11
        val bWidth = w / buildingCount
        for (i in 0 until buildingCount) {
            val left = i * bWidth - 4f
            val bh = h * (0.28f + rng.nextFloat() * 0.44f)
            val top = h * 0.80f - bh
            val right = left + bWidth + 6f
            val bPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = hsv(235f + rng.nextInt(-10, 10), 0.35f, 0.10f + rng.nextFloat() * 0.08f)
            }
            canvas.drawRect(left, top, right, h * 0.82f, bPaint)

            // Lit windows
            val winPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            var wy = top + 20f
            while (wy < h * 0.78f) {
                var wx = left + 12f
                while (wx < right - 18f) {
                    if (rng.nextFloat() > 0.42f) {
                        winPaint.color = if (rng.nextFloat() > 0.3f) {
                            hsv(42f + rng.nextFloat() * 14f, 0.55f, 0.96f, 220)
                        } else {
                            hsv(neonHue, 0.75f, 1f, 220)
                        }
                        canvas.drawRect(wx, wy, wx + 10f, wy + 16f, winPaint)
                    }
                    wx += 20f
                }
                wy += 28f
            }
        }

        // Wet street reflections
        val streetTop = h * 0.80f
        canvas.drawRect(0f, streetTop, w, h, Paint().apply { color = Color.rgb(12, 14, 24) })
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 24) {
            val rx = rng.nextFloat() * w
            val ry = streetTop + rng.nextFloat() * (h - streetTop)
            val rad = 24f + rng.nextFloat() * 75f
            glowPaint.shader = RadialGradient(
                rx, ry, rad,
                hsv(if (i % 2 == 0) neonHue else (neonHue + 145f), 0.85f, 0.95f, 130),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(rx, ry, rad, glowPaint)
        }
    }

    private fun drawDesertDunes(canvas: Canvas, w: Float, h: Float, rng: Random) {
        canvas.drawRect(
            0f, 0f, w, h,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h * 0.52f,
                    hsv(204f, 0.58f, 0.76f),
                    hsv(34f, 0.42f, 0.96f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        val duneHues = floatArrayOf(28f, 24f, 20f, 16f)
        for (d in duneHues.indices) {
            val baseY = h * (0.44f + d * 0.13f)
            val crestX = w * (0.2f + rng.nextFloat() * 0.6f)
            val path = Path().apply {
                moveTo(0f, h)
                lineTo(0f, baseY + h * 0.05f)
                quadTo(crestX, baseY - h * 0.08f, w, baseY + h * 0.04f)
                lineTo(w, h)
                close()
            }
            val dunePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, baseY - h * 0.08f, w, h,
                    hsv(duneHues[d], 0.68f, 0.90f - d * 0.14f),
                    hsv(duneHues[d] - 6f, 0.76f, 0.55f - d * 0.10f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(path, dunePaint)
        }
    }

    private fun drawMistyForest(canvas: Canvas, w: Float, h: Float, rng: Random) {
        val hue = 156f + rng.nextFloat() * 28f
        canvas.drawRect(
            0f, 0f, w, h,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h,
                    hsv(hue, 0.22f, 0.92f),
                    hsv(hue, 0.36f, 0.58f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // 5 fog-faded pine tree layers
        for (layer in 0 until 5) {
            val t = layer / 4f
            val baseY = h * (0.36f + t * 0.44f)
            val treePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = hsv(hue + 8f, 0.32f + t * 0.25f, 0.54f - t * 0.42f)
            }
            val treeCount = 14 - layer * 2
            for (i in 0..treeCount) {
                val tx = (i / treeCount.toFloat()) * w + (rng.nextFloat() - 0.5f) * 40f
                val th = h * (0.14f + t * 0.18f) * (0.75f + rng.nextFloat() * 0.45f)
                val tw = th * 0.36f
                val treePath = Path().apply {
                    moveTo(tx, baseY - th)
                    lineTo(tx - tw, baseY + h * 0.25f)
                    lineTo(tx + tw, baseY + h * 0.25f)
                    close()
                }
                canvas.drawPath(treePath, treePaint)
            }
            // Mist veil between layers
            val mistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, baseY - 30f, 0f, baseY + 120f,
                    Color.argb(95, 228, 240, 238),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, baseY - 30f, w, baseY + 120f, mistPaint)
        }
    }

    private fun drawBotanicalBokeh(canvas: Canvas, w: Float, h: Float, rng: Random) {
        val baseHue = 108f + rng.nextFloat() * 48f
        canvas.drawRect(
            0f, 0f, w, h,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w, h,
                    hsv(baseHue, 0.62f, 0.24f),
                    hsv(baseHue + 35f, 0.55f, 0.48f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Dreamy bokeh lights
        val bokehPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 28) {
            val bx = rng.nextFloat() * w
            val by = rng.nextFloat() * h
            val br = w * (0.04f + rng.nextFloat() * 0.13f)
            val bh = if (i % 3 == 0) 48f else baseHue + rng.nextFloat() * 40f
            bokehPaint.shader = RadialGradient(
                bx, by, br,
                hsv(bh, 0.52f, 0.98f, 120),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(bx, by, br, bokehPaint)
        }

        // Crisp foreground botanical leaves
        val leafPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 12) {
            val angle = rng.nextFloat() * 360f
            val cx = rng.nextFloat() * w
            val cy = rng.nextFloat() * h
            val lw = w * (0.14f + rng.nextFloat() * 0.16f)
            val lh = lw * 0.42f
            leafPaint.color = hsv(baseHue + rng.nextFloat() * 20f - 10f, 0.62f, 0.22f + rng.nextFloat() * 0.36f, 220)
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(angle)
            val leaf = Path().apply {
                moveTo(-lw, 0f)
                quadTo(0f, -lh, lw, 0f)
                quadTo(0f, lh, -lw, 0f)
                close()
            }
            canvas.drawPath(leaf, leafPaint)
            canvas.restore()
        }
    }

    private fun drawSunlitArches(canvas: Canvas, w: Float, h: Float, rng: Random) {
        val accentHue = 16f + rng.nextFloat() * 24f
        // Cobalt sky backdrop
        canvas.drawRect(
            0f, 0f, w, h,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h,
                    hsv(212f, 0.72f, 0.78f),
                    hsv(200f, 0.45f, 0.94f),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Nested sandstone architectural walls with cutout arches
        for (depth in 0 until 3) {
            val inset = depth * w * 0.10f
            val archTop = h * (0.14f + depth * 0.08f)
            val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = hsv(accentHue, 0.44f - depth * 0.06f, 0.88f - depth * 0.18f)
            }
            val wallPath = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(inset, archTop, w - inset, h, Path.Direction.CW)
                val innerInset = inset + w * 0.14f
                val innerWidth = (w - 2f * innerInset).coerceAtLeast(w * 0.12f)
                val archRect = RectF(
                    innerInset,
                    archTop + h * 0.10f,
                    innerInset + innerWidth,
                    archTop + h * 0.10f + innerWidth
                )
                val cutout = Path().apply {
                    moveTo(innerInset, h)
                    lineTo(innerInset, archRect.centerY())
                    arcTo(archRect, 180f, 180f, false)
                    lineTo(innerInset + innerWidth, h)
                    close()
                }
                addPath(cutout)
            }
            canvas.drawPath(wallPath, wallPaint)
        }
    }

    private fun drawCoastalCliffs(canvas: Canvas, w: Float, h: Float, rng: Random) {
        // Sky
        canvas.drawRect(
            0f, 0f, w, h * 0.48f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h * 0.48f,
                    hsv(206f, 0.56f, 0.82f),
                    hsv(195f, 0.24f, 0.95f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Turquoise ocean
        canvas.drawRect(
            0f, h * 0.46f, w, h,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, h * 0.46f, w, h,
                    hsv(192f, 0.76f, 0.62f),
                    hsv(208f, 0.82f, 0.30f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // Dramatic cliff headland
        val cliffLeft = rng.nextBoolean()
        val cliffPath = Path().apply {
            if (cliffLeft) {
                moveTo(0f, h)
                lineTo(0f, h * 0.34f)
                lineTo(w * 0.34f, h * 0.40f)
                lineTo(w * 0.58f, h * 0.56f)
                lineTo(w * 0.42f, h)
            } else {
                moveTo(w, h)
                lineTo(w, h * 0.34f)
                lineTo(w * 0.66f, h * 0.40f)
                lineTo(w * 0.42f, h * 0.56f)
                lineTo(w * 0.58f, h)
            }
            close()
        }
        canvas.drawPath(
            cliffPath,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, h * 0.34f, 0f, h,
                    hsv(104f, 0.46f, 0.46f),
                    hsv(26f, 0.36f, 0.24f),
                    Shader.TileMode.CLAMP
                )
            }
        )
        // White sea foam arc along cliff edge
        val foamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, 240, 250, 255)
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
        }
        val foamX = if (cliffLeft) w * 0.50f else w * 0.50f
        canvas.drawArc(
            RectF(foamX - w * 0.22f, h * 0.52f, foamX + w * 0.22f, h * 0.95f),
            if (cliffLeft) -40f else 140f,
            90f,
            false,
            foamPaint
        )
    }

    private fun drawEditorialGeometry(canvas: Canvas, w: Float, h: Float, rng: Random) {
        val baseHue = rng.nextFloat() * 360f
        canvas.drawColor(hsv(baseHue, 0.14f, 0.94f))

        val shapesPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 7) {
            val hue = (baseHue + i * 48f) % 360f
            shapesPaint.color = hsv(hue, 0.58f + rng.nextFloat() * 0.22f, 0.42f + rng.nextFloat() * 0.45f, 215)
            val cx = rng.nextFloat() * w
            val cy = rng.nextFloat() * h
            val r = w * (0.14f + rng.nextFloat() * 0.30f)
            when (i % 3) {
                0 -> canvas.drawCircle(cx, cy, r, shapesPaint)
                1 -> canvas.drawRoundRect(RectF(cx - r, cy - r * 0.65f, cx + r, cy + r * 0.65f), 48f, 48f, shapesPaint)
                else -> {
                    val arcRect = RectF(cx - r, cy - r, cx + r, cy + r)
                    canvas.drawArc(arcRect, rng.nextFloat() * 360f, 180f, true, shapesPaint)
                }
            }
        }
    }

    private fun drawSubtleVignetteAndBokehDust(canvas: Canvas, w: Float, h: Float, rng: Random) {
        val vignette = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.5f, h * 0.5f,
                maxOf(w, h) * 0.78f,
                intArrayOf(Color.TRANSPARENT, Color.argb(46, 0, 0, 0)),
                floatArrayOf(0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, vignette)

        // Subtle sunlit floating dust / film accents
        val speckPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 18) {
            val angle = rng.nextDouble() * 2.0 * PI
            val dist = rng.nextFloat() * minOf(w, h) * 0.45f
            val x = w * 0.5f + (cos(angle) * dist).toFloat()
            val y = h * 0.5f + (sin(angle) * dist).toFloat()
            speckPaint.color = Color.argb(rng.nextInt(16, 48), 255, 255, 255)
            canvas.drawCircle(x, y, 2f + rng.nextFloat() * 5f, speckPaint)
        }
    }
}
