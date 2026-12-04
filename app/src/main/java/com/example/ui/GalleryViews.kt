package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.GalleryViewMode
import com.example.data.MediaFilter
import com.example.data.PhotoItem
import com.example.data.ScannedFolder
import com.example.data.SortOrder
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

fun GalleryViewMode.icon(): ImageVector = when (this) {
    GalleryViewMode.GRID_STANDARD -> Icons.Filled.GridView
    GalleryViewMode.GRID_COMPACT -> Icons.Filled.Apps
    GalleryViewMode.GRID_COMFORTABLE -> Icons.Filled.ViewAgenda
    GalleryViewMode.MASONRY -> Icons.Filled.Dashboard
    GalleryViewMode.LIST -> Icons.AutoMirrored.Filled.ViewList
}

@Composable
fun ViewModeRibbon(
    currentMode: GalleryViewMode,
    onSelectMode: (GalleryViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("view_mode_ribbon"),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(GalleryViewMode.entries, key = { it.name }) { mode ->
            val selected = mode == currentMode
            FilterChip(
                selected = selected,
                onClick = { onSelectMode(mode) },
                shape = RoundedCornerShape(50),
                label = {
                    Text(
                        text = stringResource(mode.labelRes),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = mode.icon(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    iconColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                    selectedBorderColor = Color.Transparent
                ),
                modifier = Modifier.testTag("view_mode_chip_${mode.name.lowercase()}")
            )
        }
    }
}

@Composable
fun MediaFilterStrip(
    currentFilter: MediaFilter,
    totalCount: Int,
    photoCount: Int,
    videoCount: Int,
    onSelectFilter: (MediaFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("media_filter_strip"),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(MediaFilter.entries, key = { it.name }) { filter ->
            val selected = filter == currentFilter
            val count = when (filter) {
                MediaFilter.ALL -> totalCount
                MediaFilter.PHOTOS -> photoCount
                MediaFilter.VIDEOS -> videoCount
            }
            val icon = when (filter) {
                MediaFilter.ALL -> null
                MediaFilter.PHOTOS -> Icons.Filled.Photo
                MediaFilter.VIDEOS -> Icons.Filled.Videocam
            }
            Surface(
                onClick = { onSelectFilter(filter) },
                shape = RoundedCornerShape(50),
                color = if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.testTag("media_filter_chip_${filter.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "${stringResource(filter.labelRes)} ($count)",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
fun VideoDurationBadge(
    durationMillis: Long,
    compactIconOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.66f),
        contentColor = Color.White,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compactIconOnly) 3.dp else 6.dp,
                vertical = 2.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!compactIconOnly && durationMillis > 0L) {
                Text(
                    text = Formatters.formatDuration(durationMillis),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White
                )
            }
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Video",
                tint = Color.White,
                modifier = Modifier.size(if (compactIconOnly) 11.dp else 14.dp)
            )
        }
    }
}

@Composable
fun FolderHighlightsCarousel(
    folders: List<ScannedFolder>,
    selectedFolderPath: String?,
    onSelectFolder: (String?) -> Unit,
    onOpenAllCollections: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val highlightFolders = remember(folders) {
        folders.filter { it.photoCount > 0 || it.isDefaultCameraRoot }
    }
    if (highlightFolders.isEmpty()) return

    val context = LocalContext.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.nav_folders),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = "${highlightFolders.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            if (onOpenAllCollections != null) {
                Surface(
                    onClick = onOpenAllCollections,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.testTag("photos_collections_see_all_button")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.collections_see_all),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("folder_highlights_carousel"),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        items(highlightFolders, key = { "highlight_${it.path}" }) { folder ->
            val isSelected = selectedFolderPath == folder.path
            Box(
                modifier = Modifier
                    .width(126.dp)
                    .height(164.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable {
                        onSelectFolder(if (isSelected) null else folder.path)
                    }
                    .testTag("highlight_card_${folder.name.lowercase()}")
            ) {
                if (folder.coverUri != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(folder.coverUri)
                            .crossfade(true)
                            .size(420)
                            .build(),
                        contentDescription = folder.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.12f),
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                )

                if (isSelected) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected folder",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = if (folder.isDefaultCameraRoot) "Camera" else folder.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${folder.photoCount} item${if (folder.photoCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
        }
    }
}

@Composable
fun SubfolderFilterStrip(
    folders: List<ScannedFolder>,
    selectedFolderPath: String?,
    totalPhotosCount: Int,
    onSelectFolder: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (folders.size <= 1 && selectedFolderPath == null) return

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("subfolder_filter_strip"),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "all_camera_root") {
            val isAllSelected = selectedFolderPath == null
            Surface(
                onClick = { onSelectFolder(null) },
                shape = RoundedCornerShape(50),
                color = if (isAllSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                contentColor = if (isAllSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.testTag("folder_chip_all")
            ) {
                Text(
                    text = "All ($totalPhotosCount)",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        items(folders, key = { it.path }) { folder ->
            val selected = selectedFolderPath == folder.path
            Surface(
                onClick = { onSelectFolder(folder.path) },
                shape = RoundedCornerShape(50),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.testTag("folder_chip_${folder.name.lowercase()}")
            ) {
                Text(
                    text = "${folder.name} • ${folder.photoCount}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
fun GalleryPhotosContent(
    photos: List<PhotoItem>,
    folders: List<ScannedFolder>,
    selectedFolderPath: String?,
    viewMode: GalleryViewMode,
    gridColumns: Int,
    sortOrder: SortOrder,
    isSelectionMode: Boolean,
    selectedPhotoIds: Set<String>,
    onSelectFolder: (String?) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit,
    onSharePhoto: (PhotoItem) -> Unit,
    onOpenAllCollections: (() -> Unit)? = null,
    topContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val isDateSorted = sortOrder.isChronological
    val useOriginalTimestamp = sortOrder.usesOriginalTimestamp
    val showCarousel = folders.isNotEmpty() && selectedFolderPath == null && !isSelectionMode

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val isExpanded = maxWidth >= 840.dp

        when (viewMode) {
            GalleryViewMode.GRID_STANDARD -> {
                val baseSteps = when {
                    isExpanded -> listOf(2, 4, 5, 6, 8, 10, 12, 14, 16)
                    isWide -> listOf(2, 3, 4, 5, 6, 8, 10, 12, 14)
                    else -> listOf(1, 2, 3, 4, 5, 6, 8, 10, 12)
                }
                val zoomSteps = remember(baseSteps, photos.size) {
                    val maxStep = baseSteps.last()
                    val desiredMax = photos.size.coerceIn(6, maxStep)
                    val filtered = baseSteps.filter { it <= desiredMax }
                    if (photos.size in 7 until maxStep && photos.size !in filtered) {
                        (filtered + photos.size).sorted()
                    } else {
                        filtered
                    }
                }
                val defaultCols = when {
                    isExpanded -> 6
                    isWide -> 4
                    else -> 3
                }
                var livePinchColumns by remember { mutableStateOf<Int?>(null) }
                val persistedCols = remember(gridColumns, zoomSteps, defaultCols) {
                    if (gridColumns <= 0) {
                        defaultCols
                    } else {
                        zoomSteps.minByOrNull { abs(it - gridColumns) } ?: defaultCols
                    }
                }
                LaunchedEffect(persistedCols) {
                    if (livePinchColumns == persistedCols) {
                        livePinchColumns = null
                    }
                }
                val activeCols = livePinchColumns?.let { live ->
                    zoomSteps.minByOrNull { abs(it - live) } ?: persistedCols
                } ?: persistedCols

                val groupingMode = remember(activeCols, isWide, isDateSorted) {
                    if (!isDateSorted) {
                        PhotoGroupingMode.ALL_PHOTOS
                    } else if (isWide) {
                        when {
                            activeCols <= 4 -> PhotoGroupingMode.DAY
                            activeCols <= 6 -> PhotoGroupingMode.MONTH
                            activeCols <= 8 -> PhotoGroupingMode.YEAR
                            else -> PhotoGroupingMode.ALL_PHOTOS
                        }
                    } else {
                        when {
                            activeCols <= 3 -> PhotoGroupingMode.DAY
                            activeCols <= 5 -> PhotoGroupingMode.MONTH
                            activeCols <= 7 -> PhotoGroupingMode.YEAR
                            else -> PhotoGroupingMode.ALL_PHOTOS
                        }
                    }
                }

                PinchZoomTimelineGrid(
                    photos = photos,
                    folders = folders,
                    selectedFolderPath = selectedFolderPath,
                    columns = activeCols,
                    zoomSteps = zoomSteps,
                    groupingMode = groupingMode,
                    useOriginalTimestamp = useOriginalTimestamp,
                    showCarousel = showCarousel,
                    isSelectionMode = isSelectionMode,
                    selectedPhotoIds = selectedPhotoIds,
                    topContentPadding = topContentPadding,
                    onLiveColumnsChange = { livePinchColumns = it },
                    onCommitColumns = { committed ->
                        livePinchColumns = if (committed == persistedCols) null else committed
                        onGridColumnsChange(committed)
                    },
                    onSelectFolder = onSelectFolder,
                    onOpenAllCollections = onOpenAllCollections,
                    onPhotoClick = onPhotoClick,
                    onPhotoLongClick = onPhotoLongClick
                )
            }

            GalleryViewMode.GRID_COMPACT -> {
                val cols = when {
                    isExpanded -> 8
                    isWide -> 6
                    else -> 4
                }
                TimelinePhotoGrid(
                    photos = photos,
                    folders = folders,
                    selectedFolderPath = selectedFolderPath,
                    columns = cols,
                    groupByDate = isDateSorted,
                    groupByMonth = true,
                    useOriginalTimestamp = useOriginalTimestamp,
                    showCarousel = showCarousel,
                    isSelectionMode = isSelectionMode,
                    selectedPhotoIds = selectedPhotoIds,
                    topContentPadding = topContentPadding,
                    onSelectFolder = onSelectFolder,
                    onOpenAllCollections = onOpenAllCollections,
                    onPhotoClick = onPhotoClick,
                    onPhotoLongClick = onPhotoLongClick
                )
            }

            GalleryViewMode.GRID_COMFORTABLE -> {
                val cols = when {
                    isExpanded -> 4
                    isWide -> 3
                    else -> 2
                }
                ComfortablePhotoGrid(
                    photos = photos,
                    folders = folders,
                    selectedFolderPath = selectedFolderPath,
                    columns = cols,
                    groupByDate = isDateSorted,
                    useOriginalTimestamp = useOriginalTimestamp,
                    showCarousel = showCarousel,
                    isSelectionMode = isSelectionMode,
                    selectedPhotoIds = selectedPhotoIds,
                    topContentPadding = topContentPadding,
                    onSelectFolder = onSelectFolder,
                    onOpenAllCollections = onOpenAllCollections,
                    onPhotoClick = onPhotoClick,
                    onPhotoLongClick = onPhotoLongClick
                )
            }

            GalleryViewMode.MASONRY -> {
                val cols = when {
                    isExpanded -> 4
                    isWide -> 3
                    else -> 2
                }
                MasonryPhotoWall(
                    photos = photos,
                    folders = folders,
                    selectedFolderPath = selectedFolderPath,
                    columns = cols,
                    useOriginalTimestamp = useOriginalTimestamp,
                    showCarousel = showCarousel,
                    isSelectionMode = isSelectionMode,
                    selectedPhotoIds = selectedPhotoIds,
                    topContentPadding = topContentPadding,
                    onSelectFolder = onSelectFolder,
                    onOpenAllCollections = onOpenAllCollections,
                    onPhotoClick = onPhotoClick,
                    onPhotoLongClick = onPhotoLongClick
                )
            }

            GalleryViewMode.LIST -> {
                DetailedPhotoList(
                    photos = photos,
                    folders = folders,
                    selectedFolderPath = selectedFolderPath,
                    groupByDate = isDateSorted,
                    useOriginalTimestamp = useOriginalTimestamp,
                    showCarousel = showCarousel,
                    isSelectionMode = isSelectionMode,
                    selectedPhotoIds = selectedPhotoIds,
                    topContentPadding = topContentPadding,
                    onSelectFolder = onSelectFolder,
                    onOpenAllCollections = onOpenAllCollections,
                    onPhotoClick = onPhotoClick,
                    onPhotoLongClick = onPhotoLongClick,
                    onSharePhoto = onSharePhoto
                )
            }
        }
    }
}

@Composable
private fun SelectionCheckBadge(
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(
                if (isSelected) {
                    MaterialTheme.colorScheme.surface
                } else {
                    Color.Black.copy(alpha = 0.28f)
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = if (isSelected) "Selected" else "Not selected",
            tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun DateSectionHeader(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinchZoomTimelineGrid(
    photos: List<PhotoItem>,
    folders: List<ScannedFolder>,
    selectedFolderPath: String?,
    columns: Int,
    zoomSteps: List<Int>,
    groupingMode: PhotoGroupingMode,
    useOriginalTimestamp: Boolean,
    showCarousel: Boolean,
    isSelectionMode: Boolean,
    selectedPhotoIds: Set<String>,
    topContentPadding: Dp,
    onLiveColumnsChange: (Int) -> Unit,
    onCommitColumns: (Int) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onOpenAllCollections: (() -> Unit)?,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val gridState = rememberLazyGridState()
    val currentColumnsState by rememberUpdatedState(columns)
    val currentStepsState by rememberUpdatedState(zoomSteps)
    val onLiveColumnsChangeState by rememberUpdatedState(onLiveColumnsChange)
    val onCommitColumnsState by rememberUpdatedState(onCommitColumns)
    val topContentPaddingPx = with(density) { topContentPadding.toPx() }

    var isActivelyPinching by remember { mutableStateOf(false) }
    var showZoomHud by remember { mutableStateOf(false) }
    var rawPinchFeedbackScale by remember { mutableFloatStateOf(1f) }
    var pinchPivotYFraction by remember { mutableFloatStateOf(0.5f) }
    var gridWidthPx by remember { mutableIntStateOf(1) }
    var gridHeightPx by remember { mutableIntStateOf(1) }

    // Scroll anchor preserved only when grouping header layout changes across Day/Month/Year/All
    var pendingAnchorPhotoId by remember { mutableStateOf<String?>(null) }
    var pendingAnchorViewportY by remember { mutableFloatStateOf(0f) }
    var previousGroupingMode by remember { mutableStateOf(groupingMode) }

    val animatedGridScale by animateFloatAsState(
        targetValue = rawPinchFeedbackScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 180f
        ),
        label = "pinchGridFeedback"
    )

    LaunchedEffect(isActivelyPinching, columns) {
        if (!isActivelyPinching && showZoomHud) {
            delay(1100L)
            showZoomHud = false
        }
    }

    val dateGroups = remember(photos, groupingMode, useOriginalTimestamp) {
        if (groupingMode != PhotoGroupingMode.ALL_PHOTOS) {
            Formatters.groupPhotosByTimeline(
                photos = photos,
                groupingMode = groupingMode,
                useOriginalTimestamp = useOriginalTimestamp
            )
        } else {
            emptyList()
        }
    }

    val photoIdToGridIndex = remember(photos, dateGroups, groupingMode, showCarousel) {
        val map = HashMap<String, Int>(photos.size + 16)
        var cursor = 0
        if (showCarousel) {
            cursor++
        }
        if (groupingMode != PhotoGroupingMode.ALL_PHOTOS) {
            for (group in dateGroups) {
                cursor++ // date header item
                for (photo in group.photos) {
                    map[photo.id] = cursor++
                }
            }
        } else {
            for (photo in photos) {
                map[photo.id] = cursor++
            }
        }
        map
    }

    // Re-anchor scroll only when grouping mode changes (headers added/removed); otherwise LazyGrid stays stable
    LaunchedEffect(groupingMode, photoIdToGridIndex) {
        val groupingChanged = previousGroupingMode != groupingMode
        previousGroupingMode = groupingMode
        val anchorId = pendingAnchorPhotoId
        pendingAnchorPhotoId = null
        if (groupingChanged && anchorId != null) {
            val newPhotoIndex = photoIdToGridIndex[anchorId]
            if (newPhotoIndex != null) {
                val estTileSizePx = (gridWidthPx.toFloat() / columns.coerceAtLeast(1)).coerceAtLeast(48f)
                val rowsAboveAnchor = ((pendingAnchorViewportY - topContentPaddingPx) / estTileSizePx)
                    .roundToInt()
                    .coerceAtLeast(0)
                val targetIndex = (newPhotoIndex - rowsAboveAnchor * columns).coerceAtLeast(0)
                gridState.scrollToItem(index = targetIndex, scrollOffset = 0)
            }
        }
    }

    val spacing = when {
        columns == 1 -> 8.dp
        columns == 2 -> 4.dp
        columns <= 4 -> 2.dp
        else -> 1.5.dp
    }
    val horizontalPad = if (columns == 1) 8.dp else 0.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                gridWidthPx = size.width
                gridHeightPx = size.height
            }
            .pointerInput(Unit) {
                val logStepRatio = ln(1.36f)
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var pinchDetected = false
                    var totalZoom = 1f
                    var startStepIdx = 0
                    var activeStepIdx = 0
                    var lastStepTimestampMs = 0L

                    do {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val steps = currentStepsState
                            if (!pinchDetected) {
                                pinchDetected = true
                                isActivelyPinching = true
                                showZoomHud = true
                                startStepIdx = steps.indexOf(currentColumnsState).let { idx ->
                                    if (idx >= 0) idx else steps.indexOfFirst { c -> c >= currentColumnsState }.coerceAtLeast(0)
                                }
                                activeStepIdx = startStepIdx
                                lastStepTimestampMs = android.os.SystemClock.uptimeMillis()
                            }

                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (centroid.y.isFinite() && gridHeightPx > 0) {
                                pinchPivotYFraction = (centroid.y / gridHeightPx.toFloat()).coerceIn(0.15f, 0.85f)
                            }

                            val zoomChange = event.calculateZoom()
                            if (zoomChange.isFinite() && zoomChange > 0f && zoomChange != 1f) {
                                totalZoom = (totalZoom * zoomChange).coerceIn(0.10f, 10.0f)
                                val continuousStep = (startStepIdx.toFloat() - ln(totalZoom) / logStepRatio)
                                    .coerceIn(-0.45f, steps.lastIndex.toFloat() + 0.45f)

                                val nowMs = android.os.SystemClock.uptimeMillis()
                                val canStepNow = (nowMs - lastStepTimestampMs) >= 180L
                                if (canStepNow) {
                                    var nextStepIdx = activeStepIdx
                                    if (continuousStep >= activeStepIdx + 0.60f && activeStepIdx < steps.lastIndex) {
                                        nextStepIdx = activeStepIdx + 1
                                    } else if (continuousStep <= activeStepIdx - 0.60f && activeStepIdx > 0) {
                                        nextStepIdx = activeStepIdx - 1
                                    }

                                    if (nextStepIdx != activeStepIdx) {
                                        val targetCentroidY = if (centroid.y.isFinite()) centroid.y else gridHeightPx * 0.5f
                                        val anchorItem = gridState.layoutInfo.visibleItemsInfo
                                            .filter { info ->
                                                val k = info.key as? String
                                                k != null &&
                                                    k != "memories_carousel_header" &&
                                                    !k.startsWith("date_header_")
                                            }
                                            .minByOrNull { info ->
                                                val itemCenterY = info.offset.y + info.size.height * 0.5f
                                                abs(itemCenterY - targetCentroidY)
                                            }
                                        if (anchorItem != null) {
                                            pendingAnchorPhotoId = anchorItem.key as? String
                                            pendingAnchorViewportY = anchorItem.offset.y.toFloat()
                                        }

                                        activeStepIdx = nextStepIdx
                                        lastStepTimestampMs = nowMs
                                        onLiveColumnsChangeState(steps[nextStepIdx])
                                    }
                                }

                                // Soft rubber-band feedback only at zoom boundaries (no sawtooth jump between steps)
                                rawPinchFeedbackScale = when {
                                    activeStepIdx == 0 && continuousStep < 0f -> {
                                        (1f + (-continuousStep) * 0.06f).coerceIn(1f, 1.035f)
                                    }
                                    activeStepIdx == steps.lastIndex && continuousStep > steps.lastIndex -> {
                                        (1f - (continuousStep - steps.lastIndex) * 0.06f).coerceIn(0.965f, 1f)
                                    }
                                    else -> 1f
                                }
                            }
                            event.changes.forEach { it.consume() }
                        } else if (pinchDetected) {
                            // Hold cleanly until remaining finger lifts so grid doesn't scroll-jump
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })

                    if (pinchDetected) {
                        isActivelyPinching = false
                        rawPinchFeedbackScale = 1f
                        onCommitColumnsState(currentColumnsState)
                    }
                }
            }
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = animatedGridScale
                    scaleY = animatedGridScale
                    transformOrigin = TransformOrigin(0.5f, pinchPivotYFraction)
                }
                .testTag("photo_grid_${columns}col"),
            contentPadding = PaddingValues(
                start = horizontalPad,
                end = horizontalPad,
                top = topContentPadding,
                bottom = 120.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            if (showCarousel) {
                item(
                    key = "memories_carousel_header",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    FolderHighlightsCarousel(
                        folders = folders,
                        selectedFolderPath = selectedFolderPath,
                        onSelectFolder = onSelectFolder,
                        onOpenAllCollections = onOpenAllCollections,
                        modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)
                    )
                }
            }

            if (groupingMode != PhotoGroupingMode.ALL_PHOTOS) {
                dateGroups.forEach { group ->
                    item(
                        key = "date_header_${group.headerKey}",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        DateSectionHeader(title = group.title, subtitle = group.subtitle)
                    }

                    items(group.photos, key = { it.id }) { photo ->
                        SelectableSquareTile(
                            photo = photo,
                            columns = columns,
                            context = context,
                            isSelectionMode = isSelectionMode,
                            isSelected = photo.id in selectedPhotoIds,
                            onPhotoClick = onPhotoClick,
                            onPhotoLongClick = onPhotoLongClick,
                            modifier = Modifier.animateItem(
                                fadeInSpec = null,
                                fadeOutSpec = null,
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 135f
                                )
                            )
                        )
                    }
                }
            } else {
                items(photos, key = { it.id }) { photo ->
                    SelectableSquareTile(
                        photo = photo,
                        columns = columns,
                        context = context,
                        isSelectionMode = isSelectionMode,
                        isSelected = photo.id in selectedPhotoIds,
                        onPhotoClick = onPhotoClick,
                        onPhotoLongClick = onPhotoLongClick,
                        modifier = Modifier.animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = 135f
                            )
                        )
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showZoomHud,
            enter = fadeIn(animationSpec = tween(220)),
            exit = fadeOut(animationSpec = tween(320)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = topContentPadding + 10.dp)
        ) {
            val densityLabel = when (groupingMode) {
                PhotoGroupingMode.DAY -> if (columns == 1) "Large" else "Day"
                PhotoGroupingMode.MONTH -> "Month"
                PhotoGroupingMode.YEAR -> "Year"
                PhotoGroupingMode.ALL_PHOTOS -> "All Photos"
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f),
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("grid_zoom_hud_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (columns >= 8) Icons.Filled.Apps else Icons.Filled.GridView,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$densityLabel  •  $columns col${if (columns == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}

@Composable
private fun TimelinePhotoGrid(
    photos: List<PhotoItem>,
    folders: List<ScannedFolder>,
    selectedFolderPath: String?,
    columns: Int,
    groupByDate: Boolean,
    groupByMonth: Boolean,
    useOriginalTimestamp: Boolean,
    showCarousel: Boolean,
    isSelectionMode: Boolean,
    selectedPhotoIds: Set<String>,
    topContentPadding: Dp,
    onSelectFolder: (String?) -> Unit,
    onOpenAllCollections: (() -> Unit)?,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit
) {
    val context = LocalContext.current
    val dateGroups = remember(photos, groupByDate, groupByMonth, useOriginalTimestamp) {
        if (groupByDate) Formatters.groupPhotosByDate(photos, groupByMonth, useOriginalTimestamp) else emptyList()
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier
            .fillMaxSize()
            .testTag("photo_grid_${columns}col"),
        contentPadding = PaddingValues(top = topContentPadding, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (showCarousel) {
            item(
                key = "memories_carousel_header",
                span = { GridItemSpan(maxLineSpan) }
            ) {
                FolderHighlightsCarousel(
                    folders = folders,
                    selectedFolderPath = selectedFolderPath,
                    onSelectFolder = onSelectFolder,
                    onOpenAllCollections = onOpenAllCollections,
                    modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)
                )
            }
        }

        if (groupByDate) {
            dateGroups.forEach { group ->
                item(
                    key = "date_header_${group.headerKey}",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    DateSectionHeader(title = group.title, subtitle = group.subtitle)
                }

                items(group.photos, key = { it.id }) { photo ->
                    SelectableSquareTile(
                        photo = photo,
                        columns = columns,
                        context = context,
                        isSelectionMode = isSelectionMode,
                        isSelected = photo.id in selectedPhotoIds,
                        onPhotoClick = onPhotoClick,
                        onPhotoLongClick = onPhotoLongClick
                    )
                }
            }
        } else {
            items(photos, key = { it.id }) { photo ->
                SelectableSquareTile(
                    photo = photo,
                    columns = columns,
                    context = context,
                    isSelectionMode = isSelectionMode,
                    isSelected = photo.id in selectedPhotoIds,
                    onPhotoClick = onPhotoClick,
                    onPhotoLongClick = onPhotoLongClick
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SelectableSquareTile(
    photo: PhotoItem,
    columns: Int,
    context: android.content.Context,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val tileScale by animateFloatAsState(
        targetValue = if (isSelected) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "tileSelectionScale"
    )
    // Stable cache key & remembered ImageRequest prevents Coil re-decoding flicker during pinch zoom
    val decodeTargetPx = if (columns <= 1) 960 else 384
    val gridCacheKey = if (columns <= 1) "${photo.id}_lg" else "${photo.id}_grid"
    val tileRatio = if (columns == 1) photo.aspectRatioHint else 1f
    val cornerDp = when {
        isSelected -> 12.dp
        columns == 1 -> 14.dp
        else -> 0.dp
    }
    val imageModel = remember(photo.id, photo.uri, decodeTargetPx, gridCacheKey) {
        ImageRequest.Builder(context)
            .data(photo.uri)
            .memoryCacheKey(gridCacheKey)
            .placeholderMemoryCacheKey("${photo.id}_grid")
            .crossfade(false)
            .size(decodeTargetPx)
            .build()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(tileRatio)
            .clip(RoundedCornerShape(cornerDp))
            .background(
                if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            )
            .combinedClickable(
                onClick = { onPhotoClick(photo) },
                onLongClick = { onPhotoLongClick(photo) }
            )
            .testTag("photo_grid_item_${photo.displayName}")
    ) {
        AsyncImage(
            model = imageModel,
            contentDescription = photo.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = tileScale
                    scaleY = tileScale
                }
                .clip(RoundedCornerShape(cornerDp))
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(cornerDp)
                        )
                    } else {
                        Modifier
                    }
                )
        )

        if (photo.isVideo) {
            VideoDurationBadge(
                durationMillis = photo.durationMillis,
                compactIconOnly = columns >= 6,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(if (columns >= 6) 3.dp else 5.dp)
            )
        }

        if (isSelectionMode) {
            SelectionCheckBadge(
                isSelected = isSelected,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(if (columns >= 6) 3.dp else 6.dp)
            )
        }
    }
}

@Composable
private fun ComfortablePhotoGrid(
    photos: List<PhotoItem>,
    folders: List<ScannedFolder>,
    selectedFolderPath: String?,
    columns: Int,
    groupByDate: Boolean,
    useOriginalTimestamp: Boolean,
    showCarousel: Boolean,
    isSelectionMode: Boolean,
    selectedPhotoIds: Set<String>,
    topContentPadding: Dp,
    onSelectFolder: (String?) -> Unit,
    onOpenAllCollections: (() -> Unit)?,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit
) {
    val context = LocalContext.current
    val dateGroups = remember(photos, groupByDate, useOriginalTimestamp) {
        if (groupByDate) Formatters.groupPhotosByDate(photos, groupByMonth = false, useOriginalTimestamp = useOriginalTimestamp) else emptyList()
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier
            .fillMaxSize()
            .testTag("photo_editorial_grid"),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = topContentPadding + 4.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showCarousel) {
            item(
                key = "comfortable_carousel",
                span = { GridItemSpan(maxLineSpan) }
            ) {
                FolderHighlightsCarousel(
                    folders = folders,
                    selectedFolderPath = selectedFolderPath,
                    onSelectFolder = onSelectFolder,
                    onOpenAllCollections = onOpenAllCollections,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }

        if (groupByDate) {
            dateGroups.forEach { group ->
                item(
                    key = "comfortable_header_${group.headerKey}",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    DateSectionHeader(
                        title = group.title,
                        subtitle = group.subtitle,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                items(group.photos, key = { it.id }) { photo ->
                    ComfortablePhotoCard(
                        photo = photo,
                        context = context,
                        isSelectionMode = isSelectionMode,
                        isSelected = photo.id in selectedPhotoIds,
                        onPhotoClick = onPhotoClick,
                        onPhotoLongClick = onPhotoLongClick
                    )
                }
            }
        } else {
            items(photos, key = { it.id }) { photo ->
                ComfortablePhotoCard(
                    photo = photo,
                    context = context,
                    isSelectionMode = isSelectionMode,
                    isSelected = photo.id in selectedPhotoIds,
                    onPhotoClick = onPhotoClick,
                    onPhotoLongClick = onPhotoLongClick
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ComfortablePhotoCard(
    photo: PhotoItem,
    context: android.content.Context,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = { onPhotoClick(photo) },
                onLongClick = { onPhotoLongClick(photo) }
            )
            .testTag("photo_editorial_card_${photo.displayName}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(14.dp)
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(photo.uri)
                    .crossfade(true)
                    .size(640)
                    .build(),
                contentDescription = photo.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (photo.isVideo) {
                VideoDurationBadge(
                    durationMillis = photo.durationMillis,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                )
            }
            if (isSelectionMode) {
                SelectionCheckBadge(
                    isSelected = isSelected,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = photo.displayName,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Text(
            text = buildString {
                append(photo.folderName)
                if (photo.isVideo && photo.durationMillis > 0L) {
                    append(" • ")
                    append(Formatters.formatDuration(photo.durationMillis))
                }
                append(" • ")
                append(Formatters.formatFileSize(photo.sizeBytes))
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MasonryPhotoWall(
    photos: List<PhotoItem>,
    folders: List<ScannedFolder>,
    selectedFolderPath: String?,
    columns: Int,
    useOriginalTimestamp: Boolean,
    showCarousel: Boolean,
    isSelectionMode: Boolean,
    selectedPhotoIds: Set<String>,
    topContentPadding: Dp,
    onSelectFolder: (String?) -> Unit,
    onOpenAllCollections: (() -> Unit)?,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit
) {
    val context = LocalContext.current
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(columns),
        modifier = Modifier
            .fillMaxSize()
            .testTag("photo_masonry_grid"),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = topContentPadding + 8.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalItemSpacing = 8.dp
    ) {
        if (showCarousel) {
            item(
                key = "masonry_carousel",
                span = StaggeredGridItemSpan.FullLine
            ) {
                FolderHighlightsCarousel(
                    folders = folders,
                    selectedFolderPath = selectedFolderPath,
                    onSelectFolder = onSelectFolder,
                    onOpenAllCollections = onOpenAllCollections,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
        items(photos, key = { it.id }) { photo ->
            val isSelected = photo.id in selectedPhotoIds
            val displayMillis = if (useOriginalTimestamp) {
                photo.effectiveOriginalTimestampMillis
            } else {
                photo.dateModifiedMillis
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(photo.aspectRatioHint)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .then(
                        if (isSelected) {
                            Modifier.border(
                                width = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(14.dp)
                            )
                        } else {
                            Modifier
                        }
                    )
                    .combinedClickable(
                        onClick = { onPhotoClick(photo) },
                        onLongClick = { onPhotoLongClick(photo) }
                    )
                    .testTag("photo_masonry_item_${photo.displayName}")
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(photo.uri)
                        .crossfade(true)
                        .size(720)
                        .build(),
                    contentDescription = photo.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (photo.isVideo) {
                    VideoDurationBadge(
                        durationMillis = photo.durationMillis,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    )
                }
                if (isSelectionMode) {
                    SelectionCheckBadge(
                        isSelected = isSelected,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = Formatters.formatShortDate(displayMillis),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailedPhotoList(
    photos: List<PhotoItem>,
    folders: List<ScannedFolder>,
    selectedFolderPath: String?,
    groupByDate: Boolean,
    useOriginalTimestamp: Boolean,
    showCarousel: Boolean,
    isSelectionMode: Boolean,
    selectedPhotoIds: Set<String>,
    topContentPadding: Dp,
    onSelectFolder: (String?) -> Unit,
    onOpenAllCollections: (() -> Unit)?,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit,
    onSharePhoto: (PhotoItem) -> Unit
) {
    val context = LocalContext.current
    val dateGroups = remember(photos, groupByDate, useOriginalTimestamp) {
        if (groupByDate) Formatters.groupPhotosByDate(photos, groupByMonth = false, useOriginalTimestamp = useOriginalTimestamp) else emptyList()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("photo_detailed_list"),
        contentPadding = PaddingValues(top = topContentPadding, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (showCarousel) {
            item(key = "list_carousel") {
                FolderHighlightsCarousel(
                    folders = folders,
                    selectedFolderPath = selectedFolderPath,
                    onSelectFolder = onSelectFolder,
                    onOpenAllCollections = onOpenAllCollections,
                    modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)
                )
            }
        }
        if (groupByDate) {
            dateGroups.forEach { group ->
                item(key = "list_header_${group.headerKey}") {
                    DateSectionHeader(title = group.title, subtitle = group.subtitle)
                }
                items(group.photos, key = { it.id }) { photo ->
                    SelectableListRow(
                        photo = photo,
                        context = context,
                        useOriginalTimestamp = useOriginalTimestamp,
                        isSelectionMode = isSelectionMode,
                        isSelected = photo.id in selectedPhotoIds,
                        onPhotoClick = onPhotoClick,
                        onPhotoLongClick = onPhotoLongClick,
                        onSharePhoto = onSharePhoto
                    )
                }
            }
        } else {
            items(photos, key = { it.id }) { photo ->
                SelectableListRow(
                    photo = photo,
                    context = context,
                    useOriginalTimestamp = useOriginalTimestamp,
                    isSelectionMode = isSelectionMode,
                    isSelected = photo.id in selectedPhotoIds,
                    onPhotoClick = onPhotoClick,
                    onPhotoLongClick = onPhotoLongClick,
                    onSharePhoto = onSharePhoto
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SelectableListRow(
    photo: PhotoItem,
    context: android.content.Context,
    useOriginalTimestamp: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit,
    onSharePhoto: (PhotoItem) -> Unit
) {
    val displayMillis = if (useOriginalTimestamp) {
        photo.effectiveOriginalTimestampMillis
    } else {
        photo.dateModifiedMillis
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                } else {
                    Color.Transparent
                }
            )
            .combinedClickable(
                onClick = { onPhotoClick(photo) },
                onLongClick = { onPhotoLongClick(photo) }
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("photo_list_item_${photo.displayName}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(photo.uri)
                    .crossfade(true)
                    .size(256)
                    .build(),
                contentDescription = photo.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (photo.isVideo) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Video",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (isSelectionMode) {
                SelectionCheckBadge(
                    isSelected = isSelected,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = photo.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = photo.folderPath,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = Formatters.formatMimeShort(photo.mimeType),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (photo.isVideo && photo.durationMillis > 0L) {
                    Text(
                        text = "• ${Formatters.formatDuration(photo.durationMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = buildString {
                    append(Formatters.formatDateTime(displayMillis))
                    if (photo.sizeBytes > 0L) {
                        append("  •  ")
                        append(Formatters.formatFileSize(photo.sizeBytes))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!isSelectionMode) {
            IconButton(
                onClick = { onSharePhoto(photo) },
                modifier = Modifier.testTag("share_list_item_${photo.displayName}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = stringResource(R.string.action_share),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
