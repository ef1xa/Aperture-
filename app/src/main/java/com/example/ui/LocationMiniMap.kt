package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

data class SlippyTileSpec(
    val zoom: Int,
    val centerX: Int,
    val centerY: Int,
    val fracX: Float,
    val fracY: Float,
    val maxTileIndex: Int
)

object MapTileMath {
    const val MIN_ZOOM = 3
    const val MAX_ZOOM = 18
    const val MAX_LATITUDE = 85.0511

    fun clampZoom(zoom: Int): Int = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)

    fun clampLatitude(latitude: Double): Double = latitude.coerceIn(-MAX_LATITUDE, MAX_LATITUDE)

    fun normalizeLongitude(longitude: Double): Double {
        var lng = ((longitude + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
        if (lng == -180.0 && longitude > 0.0) lng = 180.0
        return lng
    }

    fun latLngToTileCoords(latitude: Double, longitude: Double, zoom: Int): Pair<Double, Double> {
        val z = clampZoom(zoom)
        val n = (1 shl z).toDouble()
        val clampedLat = clampLatitude(latitude)
        val latRad = Math.toRadians(clampedLat)
        val exactX = ((normalizeLongitude(longitude) + 180.0) / 360.0) * n
        val exactY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
        return exactX to exactY
    }

    fun tileCoordsToLatLng(exactX: Double, exactY: Double, zoom: Int): Pair<Double, Double> {
        val z = clampZoom(zoom)
        val n = (1 shl z).toDouble()
        val wrappedX = ((exactX % n) + n) % n
        val clampedY = exactY.coerceIn(0.0, n)
        val lng = (wrappedX / n) * 360.0 - 180.0
        val latRad = atan(sinh(PI * (1.0 - 2.0 * clampedY / n)))
        val lat = clampLatitude(Math.toDegrees(latRad))
        return lat to normalizeLongitude(lng)
    }

    fun computeSlippyTile(latitude: Double, longitude: Double, zoom: Int = 15): SlippyTileSpec {
        val z = clampZoom(zoom)
        val n = 1 shl z
        val (exactX, exactY) = latLngToTileCoords(latitude, longitude, z)
        val cx = floor(exactX).toInt()
        val cy = floor(exactY).toInt()
        return SlippyTileSpec(
            zoom = z,
            centerX = cx,
            centerY = cy,
            fracX = (exactX - cx).toFloat(),
            fracY = (exactY - cy).toFloat(),
            maxTileIndex = n
        )
    }

    fun panCenterByPixels(
        centerLat: Double,
        centerLng: Double,
        deltaPxX: Float,
        deltaPxY: Float,
        zoom: Int,
        tileSizePx: Float
    ): Pair<Double, Double> {
        if (tileSizePx <= 0f || !deltaPxX.isFinite() || !deltaPxY.isFinite()) {
            return centerLat to centerLng
        }
        val (exactX, exactY) = latLngToTileCoords(centerLat, centerLng, zoom)
        val nextX = exactX - (deltaPxX / tileSizePx)
        val nextY = exactY - (deltaPxY / tileSizePx)
        return tileCoordsToLatLng(nextX, nextY, zoom)
    }

    fun computePinPixelOffset(
        pinLat: Double,
        pinLng: Double,
        centerLat: Double,
        centerLng: Double,
        zoom: Int,
        tileSizePx: Float
    ): Offset {
        val z = clampZoom(zoom)
        val n = (1 shl z).toDouble()
        val (pinX, pinY) = latLngToTileCoords(pinLat, pinLng, z)
        val (centerX, centerY) = latLngToTileCoords(centerLat, centerLng, z)
        var dx = pinX - centerX
        if (dx > n / 2.0) dx -= n
        if (dx < -n / 2.0) dx += n
        val dy = pinY - centerY
        return Offset(
            x = (dx * tileSizePx).toFloat(),
            y = (dy * tileSizePx).toFloat()
        )
    }

    /**
     * Builds a Google Maps raster tile URL (`mt0..mt3.google.com`) for slippy tile `(x, y, zoom)`.
     */
    fun buildGoogleMapsTileUrl(tileX: Int, tileY: Int, zoom: Int): String {
        val z = clampZoom(zoom)
        val n = 1 shl z
        val safeX = ((tileX % n) + n) % n
        val safeY = tileY.coerceIn(0, n - 1)
        val shard = (safeX + safeY) and 3
        return "https://mt$shard.google.com/vt/lyrs=m&hl=en&x=$safeX&y=$safeY&z=$z"
    }
}

/**
 * Renders a crisp exact-coordinate 3x3 slippy-map mini-map with a centered Material 3 pin
 * and graceful offline topographic grid fallback.
 */
@Composable
fun LocationMiniMap(
    latitude: Double,
    longitude: Double,
    placeLabel: String?,
    coordinatesText: String,
    onClickMap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val tileSpec = remember(latitude, longitude) {
        MapTileMath.computeSlippyTile(latitude = latitude, longitude = longitude, zoom = 15)
    }
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val roadLineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(188.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClickMap)
            .testTag("photo_location_minimap")
    ) {
        val density = LocalDensity.current
        val boxWidthPx = with(density) { maxWidth.toPx() }
        val boxHeightPx = with(density) { maxHeight.toPx() }
        val tileSizeDp = 192.dp
        val tileSizePx = with(density) { tileSizeDp.toPx() }

        // Instant clean topographic fallback backdrop while tiles load or when offline
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 28.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }
            // Subtle diagonal road contour lines
            drawLine(
                color = roadLineColor,
                start = Offset(0f, size.height * 0.72f),
                end = Offset(size.width, size.height * 0.28f),
                strokeWidth = 6.dp.toPx()
            )
            drawLine(
                color = roadLineColor,
                start = Offset(size.width * 0.25f, 0f),
                end = Offset(size.width * 0.68f, size.height),
                strokeWidth = 4.dp.toPx()
            )
        }

        // 3x3 Google Maps tile mosaic aligned so (latitude, longitude) sits dead center
        for (dy in -1..1) {
            val ty = (tileSpec.centerY + dy).coerceIn(0, tileSpec.maxTileIndex - 1)
            for (dx in -1..1) {
                val tx = ((tileSpec.centerX + dx) % tileSpec.maxTileIndex + tileSpec.maxTileIndex) % tileSpec.maxTileIndex
                val tileUrl = MapTileMath.buildGoogleMapsTileUrl(
                    tileX = tx,
                    tileY = ty,
                    zoom = tileSpec.zoom
                )

                val leftPx = (boxWidthPx / 2f) + ((dx - tileSpec.fracX) * tileSizePx)
                val topPx = (boxHeightPx / 2f) + ((dy - tileSpec.fracY) * tileSizePx)

                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(tileUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .size(tileSizeDp)
                        .offset {
                            IntOffset(
                                x = leftPx.roundToInt(),
                                y = topPx.roundToInt()
                            )
                        }
                )
            }
        }

        // Centered pulsing-halo Material 3 Location Pin
        Box(
            modifier = Modifier.align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = "Photo location pin",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Bottom-left frosted location pill
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            tonalElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            Text(
                text = placeLabel?.takeIf { it.isNotBlank() } ?: coordinatesText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        // Google Maps badge
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.52f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        ) {
            Text(
                text = "Google Maps",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * Full-screen interactive slippy-tile map showing where a photo or video was captured,
 * supporting pan, pinch/button zoom, recenter, and one-tap handoff to Google Maps.
 */
@Composable
fun PhotoMapOverlay(
    photoTitle: String,
    capturedDateText: String,
    latitude: Double,
    longitude: Double,
    placeLabel: String?,
    coordinatesText: String,
    onOpenInExternalMaps: () -> Unit,
    onNavigateInMaps: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDarkSurface = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

    var centerLat by remember(latitude, longitude) { mutableDoubleStateOf(latitude) }
    var centerLng by remember(latitude, longitude) { mutableDoubleStateOf(longitude) }
    var zoomLevel by remember(latitude, longitude) { mutableIntStateOf(15) }
    var pinchAccumulator by remember { mutableFloatStateOf(1f) }

    BackHandler(enabled = true, onBack = onClose)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier
            .fillMaxSize()
            .testTag("photo_map_overlay")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val boxWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val boxHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
            val tileSizeDp = 256.dp
            val tileSizePx = with(density) { tileSizeDp.toPx() }.coerceAtLeast(1f)

            val tileSpec = remember(centerLat, centerLng, zoomLevel) {
                MapTileMath.computeSlippyTile(centerLat, centerLng, zoomLevel)
            }
            val halfCols = (ceil((boxWidthPx / 2f) / tileSizePx).toInt() + 1).coerceIn(1, 4)
            val halfRows = (ceil((boxHeightPx / 2f) / tileSizePx).toInt() + 1).coerceIn(1, 5)

            // Interactive map surface with pan + pinch zoom
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(tileSizePx) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (pan != Offset.Zero) {
                                val (nextLat, nextLng) = MapTileMath.panCenterByPixels(
                                    centerLat = centerLat,
                                    centerLng = centerLng,
                                    deltaPxX = pan.x,
                                    deltaPxY = pan.y,
                                    zoom = zoomLevel,
                                    tileSizePx = tileSizePx
                                )
                                centerLat = nextLat
                                centerLng = nextLng
                            }
                            if (zoom.isFinite() && zoom != 1f) {
                                pinchAccumulator *= zoom
                                if (pinchAccumulator >= 1.38f && zoomLevel < MapTileMath.MAX_ZOOM) {
                                    zoomLevel = MapTileMath.clampZoom(zoomLevel + 1)
                                    pinchAccumulator = 1f
                                } else if (pinchAccumulator <= 0.72f && zoomLevel > MapTileMath.MIN_ZOOM) {
                                    zoomLevel = MapTileMath.clampZoom(zoomLevel - 1)
                                    pinchAccumulator = 1f
                                }
                            }
                        }
                    }
            ) {
                // Clean topographic grid fallback when tiles are loading or offline
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 36.dp.toPx()
                    var x = 0f
                    while (x < size.width) {
                        drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        x += step
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(gridLineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        y += step
                    }
                }

                // Dynamic Google Maps tile grid covering viewport
                for (dy in -halfRows..halfRows) {
                    val rawY = tileSpec.centerY + dy
                    if (rawY < 0 || rawY >= tileSpec.maxTileIndex) continue
                    for (dx in -halfCols..halfCols) {
                        val tx = ((tileSpec.centerX + dx) % tileSpec.maxTileIndex + tileSpec.maxTileIndex) % tileSpec.maxTileIndex
                        val tileUrl = MapTileMath.buildGoogleMapsTileUrl(
                            tileX = tx,
                            tileY = rawY,
                            zoom = tileSpec.zoom
                        )
                        val leftPx = (boxWidthPx / 2f) + ((dx - tileSpec.fracX) * tileSizePx)
                        val topPx = (boxHeightPx / 2f) + ((dy - tileSpec.fracY) * tileSizePx)

                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(tileUrl)
                                .crossfade(false)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .size(tileSizeDp)
                                .offset {
                                    IntOffset(
                                        x = leftPx.roundToInt(),
                                        y = topPx.roundToInt()
                                    )
                                }
                        )
                    }
                }

                // Photo capture pin anchored to exact (latitude, longitude)
                val pinOffset = MapTileMath.computePinPixelOffset(
                    pinLat = latitude,
                    pinLng = longitude,
                    centerLat = centerLat,
                    centerLng = centerLng,
                    zoom = zoomLevel,
                    tileSizePx = tileSizePx
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset {
                            IntOffset(
                                x = pinOffset.x.roundToInt(),
                                y = pinOffset.y.roundToInt()
                            )
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.24f))
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 8.dp,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = stringResource(R.string.details_location),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Top floating header
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("photo_map_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = placeLabel?.takeIf { it.isNotBlank() } ?: stringResource(R.string.map_overlay_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$photoTitle • $capturedDateText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Right-side Zoom & Recenter Controls
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = { zoomLevel = MapTileMath.clampZoom(zoomLevel + 1) },
                            enabled = zoomLevel < MapTileMath.MAX_ZOOM,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("photo_map_zoom_in")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.map_zoom_in),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { zoomLevel = MapTileMath.clampZoom(zoomLevel - 1) },
                            enabled = zoomLevel > MapTileMath.MIN_ZOOM,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("photo_map_zoom_out")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Remove,
                                contentDescription = stringResource(R.string.map_zoom_out),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    tonalElevation = 6.dp,
                    shadowElevation = 6.dp
                ) {
                    IconButton(
                        onClick = {
                            centerLat = latitude
                            centerLng = longitude
                            zoomLevel = 15
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("photo_map_recenter")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MyLocation,
                            contentDescription = stringResource(R.string.map_recenter),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Bottom location summary & external Maps handoff card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = placeLabel?.takeIf { it.isNotBlank() } ?: stringResource(R.string.details_location),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$coordinatesText  •  Zoom $zoomLevel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Text(
                                text = "Google Maps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onOpenInExternalMaps,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("photo_map_open_external_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Map,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_open_maps),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onNavigateInMaps,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("photo_map_directions_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Directions,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_directions_short),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
