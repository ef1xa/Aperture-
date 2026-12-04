package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.tan

private data class SlippyTileSpec(
    val zoom: Int,
    val centerX: Int,
    val centerY: Int,
    val fracX: Float,
    val fracY: Float,
    val maxTileIndex: Int
)

private fun computeSlippyTile(latitude: Double, longitude: Double, zoom: Int = 15): SlippyTileSpec {
    val n = 1 shl zoom
    val clampedLat = latitude.coerceIn(-85.0511, 85.0511)
    val latRad = Math.toRadians(clampedLat)
    val exactX = ((longitude + 180.0) / 360.0) * n
    val exactY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    val cx = floor(exactX).toInt()
    val cy = floor(exactY).toInt()
    return SlippyTileSpec(
        zoom = zoom,
        centerX = cx,
        centerY = cy,
        fracX = (exactX - cx).toFloat(),
        fracY = (exactY - cy).toFloat(),
        maxTileIndex = n
    )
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
        computeSlippyTile(latitude = latitude, longitude = longitude, zoom = 15)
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

        // 3x3 real slippy map tile mosaic aligned so (latitude, longitude) sits dead center
        for (dy in -1..1) {
            val ty = (tileSpec.centerY + dy).coerceIn(0, tileSpec.maxTileIndex - 1)
            for (dx in -1..1) {
                val tx = ((tileSpec.centerX + dx) % tileSpec.maxTileIndex + tileSpec.maxTileIndex) % tileSpec.maxTileIndex
                val tileUrl = if (isDarkSurface) {
                    "https://a.basemaps.cartocdn.com/dark_all/${tileSpec.zoom}/$tx/$ty.png"
                } else {
                    "https://a.basemaps.cartocdn.com/rastertiles/voyager/${tileSpec.zoom}/$tx/$ty.png"
                }

                val leftPx = (boxWidthPx / 2f) + ((dx - tileSpec.fracX) * tileSizePx)
                val topPx = (boxHeightPx / 2f) + ((dy - tileSpec.fracY) * tileSizePx)

                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(tileUrl)
                        .addHeader("User-Agent", "AperturePhotoGallery/1.0 (Android)")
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

        // Subtle attribution badge required for OSM/CARTO map tiles
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.45f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
        ) {
            Text(
                text = "© OSM · CARTO",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
