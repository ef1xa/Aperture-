package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.66f),
        contentColor = Color.White,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (durationMillis > 0L) {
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
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
fun FolderHighlightsCarousel(
    folders: List<ScannedFolder>,
    selectedFolderPath: String?,
    onSelectFolder: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val highlightFolders = remember(folders) {
        folders.filter { it.photoCount > 0 || it.isDefaultCameraRoot }
    }
    if (highlightFolders.isEmpty()) return

    val context = LocalContext.current
    LazyRow(
        modifier = modifier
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
    sortOrder: SortOrder,
    isSelectionMode: Boolean,
    selectedPhotoIds: Set<String>,
    onSelectFolder: (String?) -> Unit,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit,
    onSharePhoto: (PhotoItem) -> Unit,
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
                val cols = when {
                    isExpanded -> 6
                    isWide -> 4
                    else -> 3
                }
                TimelinePhotoGrid(
                    photos = photos,
                    folders = folders,
                    selectedFolderPath = selectedFolderPath,
                    columns = cols,
                    groupByDate = isDateSorted,
                    groupByMonth = false,
                    useOriginalTimestamp = useOriginalTimestamp,
                    showCarousel = showCarousel,
                    isSelectionMode = isSelectionMode,
                    selectedPhotoIds = selectedPhotoIds,
                    topContentPadding = topContentPadding,
                    onSelectFolder = onSelectFolder,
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
                    columns = cols,
                    useOriginalTimestamp = useOriginalTimestamp,
                    isSelectionMode = isSelectionMode,
                    selectedPhotoIds = selectedPhotoIds,
                    topContentPadding = topContentPadding,
                    onPhotoClick = onPhotoClick,
                    onPhotoLongClick = onPhotoLongClick
                )
            }

            GalleryViewMode.LIST -> {
                DetailedPhotoList(
                    photos = photos,
                    groupByDate = isDateSorted,
                    useOriginalTimestamp = useOriginalTimestamp,
                    isSelectionMode = isSelectionMode,
                    selectedPhotoIds = selectedPhotoIds,
                    topContentPadding = topContentPadding,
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
    context: android.content.Context,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit
) {
    val tileScale by animateFloatAsState(
        targetValue = if (isSelected) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "tileSelectionScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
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
            model = ImageRequest.Builder(context)
                .data(photo.uri)
                .crossfade(true)
                .size(420)
                .build(),
            contentDescription = photo.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = tileScale
                    scaleY = tileScale
                }
                .clip(RoundedCornerShape(if (isSelected) 12.dp else 0.dp))
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(12.dp)
                        )
                    } else {
                        Modifier
                    }
                )
        )

        if (photo.isVideo) {
            VideoDurationBadge(
                durationMillis = photo.durationMillis,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
            )
        }

        if (isSelectionMode) {
            SelectionCheckBadge(
                isSelected = isSelected,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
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
    columns: Int,
    useOriginalTimestamp: Boolean,
    isSelectionMode: Boolean,
    selectedPhotoIds: Set<String>,
    topContentPadding: Dp,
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
    groupByDate: Boolean,
    useOriginalTimestamp: Boolean,
    isSelectionMode: Boolean,
    selectedPhotoIds: Set<String>,
    topContentPadding: Dp,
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
