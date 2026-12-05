package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import com.example.data.GridThumbnailRequests
import com.example.data.MediaFilter
import com.example.data.PhotoItem
import com.example.data.ScannedFolder
import com.example.data.SortOrder
import com.example.data.ThumbnailTier
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlin.math.ln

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
                    val coverRequest = remember(folder.coverUri) {
                        ImageRequest.Builder(context)
                            .data(folder.coverUri)
                            .memoryCacheKey("folder_cover_${folder.path}")
                            .size(320)
                            .allowRgb565(true)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = coverRequest,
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
                val zoomSteps = remember(isWide, isExpanded, photos.size) {
                    TimelineZoomMath.zoomStepsForLayout(
                        isWide = isWide,
                        isExpanded = isExpanded,
                        photoCount = photos.size
                    )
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
                    TimelineZoomMath.groupingModeForColumns(
                        columns = activeCols,
                        isWide = isWide,
                        isDateSorted = isDateSorted
                    )
                }

                PinchZoomTimelineGrid(
                    photos = photos,
                    folders = folders,
                    selectedFolderPath = selectedFolderPath,
                    columns = activeCols,
                    zoomSteps = zoomSteps,
                    groupingMode = groupingMode,
                    isWide = isWide,
                    isExpanded = isExpanded,
                    isDateSorted = isDateSorted,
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

@Immutable
private data class GridZoomSnapshot(
    val columns: Int,
    val groupingMode: PhotoGroupingMode
)

@Stable
private class PinchDissolveState {
    var dissolveProgress by mutableFloatStateOf(0f)
    var isZoomingOut by mutableStateOf(true)
    var focalPhotoIndex by mutableIntStateOf(0)
}

private class GridAnchorHolder {
    var anchorPhotoId: String? = null
    var anchorViewportY: Float = 0f
    var activeGridState: LazyGridState? = null
}

private fun buildPhotoGridIndexMap(
    photos: List<PhotoItem>,
    dateGroups: List<PhotoDateGroup>,
    groupingMode: PhotoGroupingMode,
    showCarousel: Boolean
): HashMap<String, Int> {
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
    return map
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
    isWide: Boolean,
    isExpanded: Boolean,
    isDateSorted: Boolean,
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
    val currentColumnsState by rememberUpdatedState(columns)
    val currentStepsState by rememberUpdatedState(zoomSteps)
    val onLiveColumnsChangeState by rememberUpdatedState(onLiveColumnsChange)
    val onCommitColumnsState by rememberUpdatedState(onCommitColumns)
    val topContentPaddingPx = with(density) { topContentPadding.toPx() }

    val anchorHolder = remember { GridAnchorHolder() }
    val dissolveState = remember { PinchDissolveState() }

    var isActivelyPinching by remember { mutableStateOf(false) }
    var showZoomHud by remember { mutableStateOf(false) }
    var rawPinchScale by remember { mutableFloatStateOf(1f) }
    var rawDissolveTarget by remember { mutableFloatStateOf(0f) }
    var pinchPivotXFraction by remember { mutableFloatStateOf(0.5f) }
    var pinchPivotYFraction by remember { mutableFloatStateOf(0.5f) }
    var gridWidthPx by remember { mutableIntStateOf(1) }
    var gridHeightPx by remember { mutableIntStateOf(1) }

    val animatedGridScale by animateFloatAsState(
        targetValue = rawPinchScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = if (isActivelyPinching) 520f else 320f
        ),
        label = "pinchGridFeedback"
    )
    val animatedDissolveProgress by animateFloatAsState(
        targetValue = rawDissolveTarget,
        animationSpec = tween(
            durationMillis = if (isActivelyPinching) 90 else 220,
            easing = FastOutSlowInEasing
        ),
        label = "pinchTileDissolve"
    )
    // Sync animated dissolve progress without triggering child tile recompositions (read in graphicsLayer)
    dissolveState.dissolveProgress = animatedDissolveProgress

    LaunchedEffect(isActivelyPinching, columns) {
        if (!isActivelyPinching && showZoomHud) {
            delay(1800L)
            showZoomHud = false
        }
    }

    // Background micro-thumbnail warm-up on library load so zooming out to Year view has zero pop-in lag
    LaunchedEffect(photos) {
        if (photos.isNotEmpty()) {
            delay(120L)
            GridThumbnailRequests.prefetchWindow(
                context = context,
                photos = photos,
                startIndex = 0,
                endIndexInclusive = minOf(photos.lastIndex, 160),
                tier = ThumbnailTier.MICRO
            )
        }
    }

    fun captureAnchorNear(targetCentroidY: Float) {
        val activeState = anchorHolder.activeGridState ?: return
        val anchorItem = activeState.layoutInfo.visibleItemsInfo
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
            anchorHolder.anchorPhotoId = anchorItem.key as? String
            anchorHolder.anchorViewportY = anchorItem.offset.y.toFloat()
            dissolveState.focalPhotoIndex = anchorItem.index
        }
    }

    val currentSnapshot = remember(columns, groupingMode) {
        GridZoomSnapshot(columns = columns, groupingMode = groupingMode)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                gridWidthPx = size.width
                gridHeightPx = size.height
            }
            .pointerInput(Unit) {
                val logStepRatio = ln(1.28f)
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
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (centroid.x.isFinite() && gridWidthPx > 0) {
                                pinchPivotXFraction = (centroid.x / gridWidthPx.toFloat()).coerceIn(0.15f, 0.85f)
                            }
                            if (centroid.y.isFinite() && gridHeightPx > 0) {
                                pinchPivotYFraction = (centroid.y / gridHeightPx.toFloat()).coerceIn(0.15f, 0.85f)
                            }
                            if (!pinchDetected) {
                                pinchDetected = true
                                isActivelyPinching = true
                                showZoomHud = true
                                startStepIdx = steps.indexOf(currentColumnsState).let { idx ->
                                    if (idx >= 0) idx else steps.indexOfFirst { c -> c >= currentColumnsState }.coerceAtLeast(0)
                                }
                                activeStepIdx = startStepIdx
                                lastStepTimestampMs = android.os.SystemClock.uptimeMillis()
                                val targetY = if (centroid.y.isFinite()) centroid.y else gridHeightPx * 0.5f
                                captureAnchorNear(targetY)
                            }

                            val zoomChange = event.calculateZoom()
                            if (zoomChange.isFinite() && zoomChange > 0f && zoomChange != 1f) {
                                totalZoom = (totalZoom * zoomChange).coerceIn(0.08f, 12.0f)
                                val continuousStep = (startStepIdx.toFloat() - ln(totalZoom) / logStepRatio)
                                    .coerceIn(-0.45f, steps.lastIndex.toFloat() + 0.45f)

                                val stepDelta = continuousStep - activeStepIdx.toFloat()
                                val canZoomOut = activeStepIdx < steps.lastIndex
                                val canZoomIn = activeStepIdx > 0

                                // Continuous 1:1 visual scale + staggered photo disappearing dissolve as pinch progresses
                                if (stepDelta > 0f && canZoomOut) {
                                    dissolveState.isZoomingOut = true
                                    val progress = (stepDelta / 0.56f).coerceIn(0f, 1f)
                                    rawPinchScale = (1f - progress * 0.11f).coerceIn(0.88f, 1f)
                                    rawDissolveTarget = progress
                                } else if (stepDelta < 0f && canZoomIn) {
                                    dissolveState.isZoomingOut = false
                                    val progress = (-stepDelta / 0.56f).coerceIn(0f, 1f)
                                    rawPinchScale = (1f + progress * 0.12f).coerceIn(1f, 1.13f)
                                    rawDissolveTarget = progress
                                } else {
                                    // Gentle boundary rubber-band at 1-Day / 1-Year limits
                                    rawDissolveTarget = 0f
                                    rawPinchScale = when {
                                        !canZoomIn && stepDelta < 0f -> (1f + (-stepDelta) * 0.08f).coerceIn(1f, 1.045f)
                                        !canZoomOut && stepDelta > 0f -> (1f - stepDelta * 0.08f).coerceIn(0.955f, 1f)
                                        else -> 1f
                                    }
                                }

                                val nowMs = android.os.SystemClock.uptimeMillis()
                                val canStepNow = (nowMs - lastStepTimestampMs) >= 125L
                                if (canStepNow) {
                                    var nextStepIdx = activeStepIdx
                                    if (stepDelta >= 0.56f && canZoomOut) {
                                        nextStepIdx = activeStepIdx + 1
                                    } else if (stepDelta <= -0.56f && canZoomIn) {
                                        nextStepIdx = activeStepIdx - 1
                                    }

                                    if (nextStepIdx != activeStepIdx) {
                                        val targetCentroidY = if (centroid.y.isFinite()) centroid.y else gridHeightPx * 0.5f
                                        captureAnchorNear(targetCentroidY)
                                        activeStepIdx = nextStepIdx
                                        lastStepTimestampMs = nowMs
                                        rawPinchScale = 1f
                                        rawDissolveTarget = 0f
                                        onLiveColumnsChangeState(steps[nextStepIdx])
                                    }
                                }
                            }
                            event.changes.forEach { it.consume() }
                        } else if (pinchDetected) {
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })

                    if (pinchDetected) {
                        isActivelyPinching = false
                        rawPinchScale = 1f
                        rawDissolveTarget = 0f
                        onCommitColumnsState(currentColumnsState)
                    }
                }
            }
    ) {
        AnimatedContent(
            targetState = currentSnapshot,
            transitionSpec = {
                val zoomingOut = targetState.columns > initialState.columns
                val origin = TransformOrigin(pinchPivotXFraction, pinchPivotYFraction)
                if (zoomingOut) {
                    // Zooming out (Day -> Month -> Year): old larger photos shrink & dissolve away smoothly
                    (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 1.15f,
                            transformOrigin = origin,
                            animationSpec = tween(260, easing = FastOutSlowInEasing)
                        ))
                        .togetherWith(
                            fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                                scaleOut(
                                    targetScale = 0.82f,
                                    transformOrigin = origin,
                                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                                )
                        )
                        .using(SizeTransform(clip = false))
                } else {
                    // Zooming in (Year -> Month -> Day): surrounding dense photos expand & disappear smoothly
                    (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                        scaleIn(
                            initialScale = 0.85f,
                            transformOrigin = origin,
                            animationSpec = tween(260, easing = FastOutSlowInEasing)
                        ))
                        .togetherWith(
                            fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                                scaleOut(
                                    targetScale = 1.18f,
                                    transformOrigin = origin,
                                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                                )
                        )
                        .using(SizeTransform(clip = false))
                }
            },
            label = "timelineZoomDissolve",
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = animatedGridScale
                    scaleY = animatedGridScale
                    transformOrigin = TransformOrigin(pinchPivotXFraction, pinchPivotYFraction)
                }
        ) { target ->
            val targetCols = target.columns
            val targetGrouping = target.groupingMode
            val dateGroups = remember(photos, targetGrouping, useOriginalTimestamp) {
                if (targetGrouping != PhotoGroupingMode.ALL_PHOTOS) {
                    Formatters.groupPhotosByTimeline(
                        photos = photos,
                        groupingMode = targetGrouping,
                        useOriginalTimestamp = useOriginalTimestamp
                    )
                } else {
                    emptyList()
                }
            }

            // Compute exact scroll index synchronously before frame 0 so there is zero scroll jump
            val initialAnchoredIndex = remember(target) {
                val anchorId = anchorHolder.anchorPhotoId
                if (anchorId != null) {
                    val indexMap = buildPhotoGridIndexMap(
                        photos = photos,
                        dateGroups = dateGroups,
                        groupingMode = targetGrouping,
                        showCarousel = showCarousel
                    )
                    val newPhotoIndex = indexMap[anchorId]
                    if (newPhotoIndex != null) {
                        TimelineZoomMath.computeAnchoredFirstVisibleIndex(
                            anchorPhotoIndex = newPhotoIndex,
                            anchorViewportOffsetY = anchorHolder.anchorViewportY,
                            topPaddingPx = topContentPaddingPx,
                            gridWidthPx = gridWidthPx,
                            targetColumns = targetCols
                        )
                    } else {
                        0
                    }
                } else {
                    0
                }
            }

            val layerGridState = rememberLazyGridState(
                initialFirstVisibleItemIndex = initialAnchoredIndex
            )

            // Keep activeGridState pointed at the current settled/incoming layer
            val isCurrentLayer = target == currentSnapshot
            LaunchedEffect(isCurrentLayer, layerGridState) {
                if (isCurrentLayer) {
                    anchorHolder.activeGridState = layerGridState
                }
            }

            // Reset scroll cleanly when switching folders
            var lastFolderPath by remember { mutableStateOf(selectedFolderPath) }
            LaunchedEffect(selectedFolderPath) {
                if (lastFolderPath != selectedFolderPath) {
                    lastFolderPath = selectedFolderPath
                    layerGridState.scrollToItem(0)
                }
            }

            // Continuous viewport prefetching: pre-decode tiles ahead of scroll & micro-tiles for instant Year zoom
            val flatOrderedPhotos = remember(photos, dateGroups, targetGrouping) {
                if (targetGrouping != PhotoGroupingMode.ALL_PHOTOS) {
                    dateGroups.flatMap { it.photos }
                } else {
                    photos
                }
            }
            LaunchedEffect(layerGridState, flatOrderedPhotos, targetCols, isCurrentLayer) {
                if (!isCurrentLayer || flatOrderedPhotos.isEmpty()) return@LaunchedEffect
                val activeTier = ThumbnailTier.forColumns(targetCols)
                val headerEstimate = if (targetGrouping != PhotoGroupingMode.ALL_PHOTOS) dateGroups.size else 0
                snapshotFlow {
                    val info = layerGridState.layoutInfo
                    val first = info.visibleItemsInfo.firstOrNull()?.index ?: 0
                    val count = info.visibleItemsInfo.size.coerceAtLeast(targetCols * 5)
                    first to count
                }
                    .distinctUntilChanged()
                    .collect { (firstGridIdx, visibleCount) ->
                        val ratio = if (flatOrderedPhotos.size + headerEstimate > 0) {
                            flatOrderedPhotos.size.toFloat() / (flatOrderedPhotos.size + headerEstimate).toFloat()
                        } else {
                            1f
                        }
                        val approxPhotoStart = (firstGridIdx * ratio).toInt().coerceIn(0, flatOrderedPhotos.lastIndex)
                        val lookbehind = (targetCols * 4).coerceIn(16, 48)
                        val lookahead = (visibleCount + targetCols * 10).coerceIn(48, 160)

                        GridThumbnailRequests.prefetchWindow(
                            context = context,
                            photos = flatOrderedPhotos,
                            startIndex = approxPhotoStart - lookbehind,
                            endIndexInclusive = approxPhotoStart + lookahead,
                            tier = activeTier
                        )
                        // Also keep tiny micro-thumbnails warm around viewport so zooming out to Year is instant
                        if (activeTier != ThumbnailTier.MICRO) {
                            GridThumbnailRequests.prefetchWindow(
                                context = context,
                                photos = flatOrderedPhotos,
                                startIndex = approxPhotoStart - 30,
                                endIndexInclusive = approxPhotoStart + 140,
                                tier = ThumbnailTier.MICRO
                            )
                        }
                    }
            }

            val spacing = when {
                targetCols == 1 -> 8.dp
                targetCols == 2 -> 4.dp
                targetCols <= 4 -> 2.dp
                else -> 1.5.dp
            }
            val horizontalPad = if (targetCols == 1) 8.dp else 0.dp

            LazyVerticalGrid(
                state = layerGridState,
                columns = GridCells.Fixed(targetCols),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("photo_grid_${targetCols}col"),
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
                        contentType = "carousel",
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

                if (targetGrouping != PhotoGroupingMode.ALL_PHOTOS) {
                    var runningGridIndex = if (showCarousel) 1 else 0
                    dateGroups.forEach { group ->
                        runningGridIndex++
                        item(
                            key = "date_header_${group.headerKey}",
                            contentType = "date_header",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            DateSectionHeader(
                                title = group.title,
                                subtitle = group.subtitle,
                                modifier = Modifier.graphicsLayer {
                                    val p = dissolveState.dissolveProgress
                                    if (p > 0.01f) {
                                        alpha = (1f - p * 0.65f).coerceIn(0.25f, 1f)
                                    }
                                }
                            )
                        }

                        val groupStartIdx = runningGridIndex
                        runningGridIndex += group.photos.size
                        itemsIndexed(
                            items = group.photos,
                            key = { _, item -> item.id },
                            contentType = { _, _ -> "photo_tile" }
                        ) { offsetInGroup, photo ->
                            SelectableSquareTile(
                                photo = photo,
                                columns = targetCols,
                                context = context,
                                isSelectionMode = isSelectionMode,
                                isSelected = photo.id in selectedPhotoIds,
                                onPhotoClick = onPhotoClick,
                                onPhotoLongClick = onPhotoLongClick,
                                dissolveState = if (isCurrentLayer) dissolveState else null,
                                tileGridIndex = groupStartIdx + offsetInGroup
                            )
                        }
                    }
                } else {
                    val startOffset = if (showCarousel) 1 else 0
                    itemsIndexed(
                        items = photos,
                        key = { _, item -> item.id },
                        contentType = { _, _ -> "photo_tile" }
                    ) { idx, photo ->
                        SelectableSquareTile(
                            photo = photo,
                            columns = targetCols,
                            context = context,
                            isSelectionMode = isSelectionMode,
                            isSelected = photo.id in selectedPhotoIds,
                            onPhotoClick = onPhotoClick,
                            onPhotoLongClick = onPhotoLongClick,
                            dissolveState = if (isCurrentLayer) dissolveState else null,
                            tileGridIndex = startOffset + idx
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showZoomHud,
            enter = fadeIn(animationSpec = tween(180)),
            exit = fadeOut(animationSpec = tween(280)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = topContentPadding + 10.dp)
        ) {
            if (isDateSorted) {
                val tiers = listOf(
                    PhotoGroupingMode.DAY to "Day",
                    PhotoGroupingMode.MONTH to "Month",
                    PhotoGroupingMode.YEAR to "Year"
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.testTag("grid_zoom_hud_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        tiers.forEach { (tierMode, label) ->
                            val isActive = groupingMode == tierMode
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                },
                                contentColor = if (isActive) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.78f)
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        val targetCols = TimelineZoomMath.targetColumnsForTier(
                                            tier = tierMode,
                                            isWide = isWide,
                                            isExpanded = isExpanded,
                                            zoomSteps = zoomSteps
                                        )
                                        if (targetCols != columns) {
                                            captureAnchorNear(gridHeightPx * 0.5f)
                                            pinchPivotXFraction = 0.5f
                                            pinchPivotYFraction = 0.5f
                                            onLiveColumnsChange(targetCols)
                                            onCommitColumns(targetCols)
                                        }
                                    }
                                    .testTag("zoom_tier_${label.lowercase()}")
                            ) {
                                Text(
                                    text = if (isActive && tierMode == PhotoGroupingMode.DAY && columns == 1) {
                                        "1 Day"
                                    } else if (isActive && tierMode == PhotoGroupingMode.YEAR && columns >= 8) {
                                        "1 Year"
                                    } else {
                                        label
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            } else {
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
                            imageVector = if (columns >= 6) Icons.Filled.Apps else Icons.Filled.GridView,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${TimelineZoomMath.timelineTierLabel(groupingMode, columns)}  •  $columns col${if (columns == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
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
    val gridState = rememberLazyGridState()
    val dateGroups = remember(photos, groupByDate, groupByMonth, useOriginalTimestamp) {
        if (groupByDate) Formatters.groupPhotosByDate(photos, groupByMonth, useOriginalTimestamp) else emptyList()
    }
    val flatPhotos = remember(photos, dateGroups, groupByDate) {
        if (groupByDate) dateGroups.flatMap { it.photos } else photos
    }

    LaunchedEffect(gridState, flatPhotos, columns) {
        if (flatPhotos.isEmpty()) return@LaunchedEffect
        val tier = ThumbnailTier.forColumns(columns)
        snapshotFlow {
            val info = gridState.layoutInfo
            (info.visibleItemsInfo.firstOrNull()?.index ?: 0) to info.visibleItemsInfo.size.coerceAtLeast(columns * 5)
        }
            .distinctUntilChanged()
            .collect { (firstIdx, visibleCount) ->
                val approx = firstIdx.coerceIn(0, flatPhotos.lastIndex)
                GridThumbnailRequests.prefetchWindow(
                    context = context,
                    photos = flatPhotos,
                    startIndex = approx - columns * 4,
                    endIndexInclusive = approx + visibleCount + columns * 8,
                    tier = tier
                )
            }
    }

    LazyVerticalGrid(
        state = gridState,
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
                contentType = "carousel",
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
                    contentType = "date_header",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    DateSectionHeader(title = group.title, subtitle = group.subtitle)
                }

                items(
                    items = group.photos,
                    key = { it.id },
                    contentType = { "photo_tile" }
                ) { photo ->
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
            items(
                items = photos,
                key = { it.id },
                contentType = { "photo_tile" }
            ) { photo ->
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
    modifier: Modifier = Modifier,
    dissolveState: PinchDissolveState? = null,
    tileGridIndex: Int = 0
) {
    // Only spin up selection spring animation when selection mode is active (saves 100+ Animatable coroutines in Year view)
    val tileScale = if (isSelectionMode) {
        animateFloatAsState(
            targetValue = if (isSelected) 0.88f else 1f,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
            label = "tileSelectionScale"
        ).value
    } else {
        1f
    }

    val tier = ThumbnailTier.forColumns(columns)
    val tileRatio = if (columns == 1) photo.aspectRatioHint else 1f
    val cornerDp = when {
        isSelected -> 12.dp
        columns == 1 -> 14.dp
        else -> 0.dp
    }
    val photoHash = remember(photo.id) { photo.id.hashCode() }
    val imageModel = remember(photo.id, photo.uri, tier) {
        GridThumbnailRequests.buildTierRequest(
            context = context,
            photo = photo,
            tier = tier
        )
    }

    val tileModifier = modifier
        .fillMaxWidth()
        .aspectRatio(tileRatio)
        .let { base ->
            if (dissolveState != null) {
                base.graphicsLayer {
                    val progress = dissolveState.dissolveProgress
                    if (progress > 0.005f) {
                        val transform = TimelineZoomMath.computeTileDissolveEffect(
                            photoIdHash = photoHash,
                            tileIndex = tileGridIndex,
                            focalItemIndex = dissolveState.focalPhotoIndex,
                            dissolveProgress = progress,
                            isZoomingOut = dissolveState.isZoomingOut
                        )
                        alpha = transform.alpha
                        scaleX = transform.scale
                        scaleY = transform.scale
                    }
                }
            } else {
                base
            }
        }
        .let { base ->
            if (cornerDp > 0.dp) base.clip(RoundedCornerShape(cornerDp)) else base
        }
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

    Box(modifier = tileModifier) {
        val imageModifier = Modifier
            .fillMaxSize()
            .let { base ->
                if (tileScale != 1f) {
                    base.graphicsLayer {
                        scaleX = tileScale
                        scaleY = tileScale
                    }
                } else {
                    base
                }
            }
            .let { base ->
                if (isSelected) {
                    base
                        .clip(RoundedCornerShape(cornerDp))
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(cornerDp)
                        )
                } else {
                    base
                }
            }

        AsyncImage(
            model = imageModel,
            contentDescription = photo.displayName,
            contentScale = ContentScale.Crop,
            modifier = imageModifier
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
            val cardRequest = remember(photo.id, photo.uri) {
                ImageRequest.Builder(context)
                    .data(photo.uri)
                    .memoryCacheKey("${photo.id}_grid")
                    .placeholderMemoryCacheKey("${photo.id}_micro")
                    .allowRgb565(true)
                    .crossfade(false)
                    .size(512)
                    .build()
            }
            AsyncImage(
                model = cardRequest,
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
                val masonryRequest = remember(photo.id, photo.uri) {
                    ImageRequest.Builder(context)
                        .data(photo.uri)
                        .memoryCacheKey("${photo.id}_grid")
                        .placeholderMemoryCacheKey("${photo.id}_micro")
                        .allowRgb565(true)
                        .crossfade(false)
                        .size(512)
                        .build()
                }
                AsyncImage(
                    model = masonryRequest,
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
            val listThumbRequest = remember(photo.id, photo.uri) {
                GridThumbnailRequests.buildTierRequest(
                    context = context,
                    photo = photo,
                    tier = ThumbnailTier.MICRO
                )
            }
            AsyncImage(
                model = listThumbRequest,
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
