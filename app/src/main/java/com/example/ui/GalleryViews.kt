package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.filled.DragIndicator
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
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
import com.example.data.applyVideoThumbnailOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderHighlightsCarousel(
    folders: List<ScannedFolder>,
    selectedFolderPath: String?,
    onSelectFolder: (String?) -> Unit,
    onOpenAllCollections: (() -> Unit)? = null,
    onReorderFolders: ((List<String>) -> Unit)? = null,
    hasCustomCollectionsOrder: Boolean = false,
    onResetCollectionsOrder: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val highlightFolders = remember(folders) {
        folders.filter { it.photoCount > 0 || it.isDefaultCameraRoot }
    }
    if (highlightFolders.isEmpty()) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val currentOnReorder by rememberUpdatedState(onReorderFolders)

    // Local live order while dragging so cards glide at 60/120fps without waiting for DataStore
    var localFolders by remember { mutableStateOf(highlightFolders) }
    var pendingCommittedOrder by remember { mutableStateOf<List<String>?>(null) }
    var draggedPath by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var lastPointerX by remember { mutableFloatStateOf(0f) }
    var didReorderDuringDrag by remember { mutableStateOf(false) }

    LaunchedEffect(highlightFolders, draggedPath, pendingCommittedOrder) {
        if (draggedPath == null) {
            val pending = pendingCommittedOrder
            if (pending == null) {
                localFolders = highlightFolders
            } else {
                val incomingPaths = highlightFolders.map { it.path }
                if (incomingPaths == pending) {
                    pendingCommittedOrder = null
                    localFolders = highlightFolders
                } else {
                    // Keep dropped order visible until DataStore emits the saved order
                    val byPath = highlightFolders.associateBy { it.path }
                    val ordered = pending.mapNotNull { byPath[it] }
                    val extras = highlightFolders.filter { it.path !in pending.toHashSet() }
                    localFolders = ordered + extras
                }
            }
        }
    }

    LaunchedEffect(pendingCommittedOrder) {
        if (pendingCommittedOrder != null) {
            delay(800L)
            pendingCommittedOrder = null
        }
    }

    fun trySwapDraggedWithNeighbors() {
        val activePath = draggedPath ?: return
        val currentIdx = localFolders.indexOfFirst { it.path == activePath }
        if (currentIdx < 0) return

        val visibleItems = listState.layoutInfo.visibleItemsInfo
        val activeKey = "highlight_$activePath"
        val currentInfo = visibleItems.firstOrNull { it.key == activeKey } ?: return
        val draggedCenter = currentInfo.offset + currentInfo.size / 2f + dragOffsetX

        if (dragOffsetX > 0f && currentIdx < localFolders.lastIndex) {
            val nextFolder = localFolders[currentIdx + 1]
            val nextInfo = visibleItems.firstOrNull { it.key == "highlight_${nextFolder.path}" }
            if (nextInfo != null && draggedCenter > nextInfo.offset + nextInfo.size / 2f) {
                val updated = localFolders.toMutableList()
                updated.add(currentIdx + 1, updated.removeAt(currentIdx))
                localFolders = updated
                dragOffsetX -= (nextInfo.offset - currentInfo.offset).toFloat()
                didReorderDuringDrag = true
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                return
            }
        } else if (dragOffsetX < 0f && currentIdx > 0) {
            val prevFolder = localFolders[currentIdx - 1]
            val prevInfo = visibleItems.firstOrNull { it.key == "highlight_${prevFolder.path}" }
            if (prevInfo != null && draggedCenter < prevInfo.offset + prevInfo.size / 2f) {
                val updated = localFolders.toMutableList()
                updated.add(currentIdx - 1, updated.removeAt(currentIdx))
                localFolders = updated
                dragOffsetX += (currentInfo.offset - prevInfo.offset).toFloat()
                didReorderDuringDrag = true
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    // Smooth auto-scroll when dragging a collection card near the left or right viewport edge
    LaunchedEffect(draggedPath) {
        if (draggedPath == null) return@LaunchedEffect
        val edgeThresholdPx = with(density) { 52.dp.toPx() }
        val maxScrollStepPx = with(density) { 14.dp.toPx() }
        while (draggedPath != null) {
            val viewportWidth = listState.layoutInfo.viewportSize.width.toFloat()
            if (viewportWidth > 0f) {
                val scrollDelta = when {
                    lastPointerX > viewportWidth - edgeThresholdPx && listState.canScrollForward -> {
                        val factor = ((lastPointerX - (viewportWidth - edgeThresholdPx)) / edgeThresholdPx)
                            .coerceIn(0.2f, 1f)
                        factor * maxScrollStepPx
                    }
                    lastPointerX < edgeThresholdPx && listState.canScrollBackward -> {
                        val factor = ((edgeThresholdPx - lastPointerX) / edgeThresholdPx)
                            .coerceIn(0.2f, 1f)
                        -factor * maxScrollStepPx
                    }
                    else -> 0f
                }
                if (scrollDelta != 0f) {
                    val consumed = listState.scrollBy(scrollDelta)
                    if (consumed != 0f) {
                        dragOffsetX += consumed
                        trySwapDraggedWithNeighbors()
                    }
                }
            }
            delay(16L)
        }
    }

    val isDragging = draggedPath != null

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
                        text = "${localFolders.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isDragging) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.testTag("photos_collections_drag_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DragIndicator,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.collections_drag_to_reorder),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                } else {
                    if (hasCustomCollectionsOrder && onResetCollectionsOrder != null) {
                        Surface(
                            onClick = {
                                pendingCommittedOrder = null
                                onResetCollectionsOrder()
                            },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.testTag("photos_collections_reset_order_button")
                        ) {
                            Text(
                                text = stringResource(R.string.collections_reset_order),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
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
            }
        }

        val reorderModifier = if (onReorderFolders != null && localFolders.size > 1) {
            Modifier.pointerInput(listState) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { startOffset ->
                        val contentX = startOffset.x + listState.layoutInfo.viewportStartOffset
                        val hit = listState.layoutInfo.visibleItemsInfo.firstOrNull { item ->
                            contentX >= item.offset && contentX <= (item.offset + item.size)
                        }
                        val hitKey = hit?.key as? String
                        val hitPath = hitKey?.removePrefix("highlight_")
                        if (hitPath != null && localFolders.any { it.path == hitPath }) {
                            draggedPath = hitPath
                            dragOffsetX = 0f
                            lastPointerX = startOffset.x
                            didReorderDuringDrag = false
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (draggedPath != null) {
                            change.consume()
                            lastPointerX = change.position.x
                            dragOffsetX += dragAmount.x
                            trySwapDraggedWithNeighbors()
                        }
                    },
                    onDragEnd = {
                        val shouldCommit = didReorderDuringDrag
                        val finalOrder = localFolders.map { it.path }
                        draggedPath = null
                        dragOffsetX = 0f
                        didReorderDuringDrag = false
                        if (shouldCommit) {
                            pendingCommittedOrder = finalOrder
                            currentOnReorder?.invoke(finalOrder)
                        }
                    },
                    onDragCancel = {
                        val shouldCommit = didReorderDuringDrag
                        val finalOrder = localFolders.map { it.path }
                        draggedPath = null
                        dragOffsetX = 0f
                        didReorderDuringDrag = false
                        if (shouldCommit) {
                            pendingCommittedOrder = finalOrder
                            currentOnReorder?.invoke(finalOrder)
                        }
                    }
                )
            }
        } else {
            Modifier
        }

        LazyRow(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .then(reorderModifier)
                .testTag("folder_highlights_carousel"),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(localFolders, key = { "highlight_${it.path}" }) { folder ->
                val isSelected = selectedFolderPath == folder.path
                val isDraggedItem = draggedPath == folder.path
                val cardScale by animateFloatAsState(
                    targetValue = if (isDraggedItem) 1.06f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "collectionCardScale"
                )
                val itemModifier = if (isDraggedItem) {
                    Modifier.zIndex(10f)
                } else {
                    Modifier
                        .zIndex(0f)
                        .animateItem(
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                }

                Box(
                    modifier = itemModifier
                        .width(126.dp)
                        .height(164.dp)
                        .graphicsLayer {
                            translationX = if (isDraggedItem) dragOffsetX else 0f
                            scaleX = cardScale
                            scaleY = cardScale
                            shadowElevation = if (isDraggedItem) 24f else 0f
                            alpha = if (isDraggedItem) 0.96f else 1f
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .then(
                            if (isDraggedItem) {
                                Modifier.border(
                                    width = 2.5.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(18.dp)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(enabled = !isDragging) {
                            onSelectFolder(if (isSelected) null else folder.path)
                        }
                        .testTag("highlight_card_${folder.name.lowercase()}")
                ) {
                    if (folder.coverUri != null) {
                        val coverRequest = remember(folder.coverUri, folder.coverIsVideo) {
                            ImageRequest.Builder(context)
                                .data(folder.coverUri)
                                .memoryCacheKey("folder_cover_${folder.path}")
                                .size(320)
                                .allowRgb565(true)
                                .allowHardware(!folder.coverIsVideo)
                                .crossfade(false)
                                .applyVideoThumbnailOptions(isVideo = folder.coverIsVideo)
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

                    if (isDraggedItem) {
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
                                    imageVector = Icons.Filled.DragIndicator,
                                    contentDescription = stringResource(R.string.collections_drag_to_reorder),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    } else if (isSelected) {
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
    onReorderFolders: ((List<String>) -> Unit)? = null,
    hasCustomCollectionsOrder: Boolean = false,
    onResetCollectionsOrder: (() -> Unit)? = null,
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
                    isExpanded -> 5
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
                    onReorderFolders = onReorderFolders,
                    hasCustomCollectionsOrder = hasCustomCollectionsOrder,
                    onResetCollectionsOrder = onResetCollectionsOrder,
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
                    onReorderFolders = onReorderFolders,
                    hasCustomCollectionsOrder = hasCustomCollectionsOrder,
                    onResetCollectionsOrder = onResetCollectionsOrder,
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
                    onReorderFolders = onReorderFolders,
                    hasCustomCollectionsOrder = hasCustomCollectionsOrder,
                    onResetCollectionsOrder = onResetCollectionsOrder,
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
                    onReorderFolders = onReorderFolders,
                    hasCustomCollectionsOrder = hasCustomCollectionsOrder,
                    onResetCollectionsOrder = onResetCollectionsOrder,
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
                    onReorderFolders = onReorderFolders,
                    hasCustomCollectionsOrder = hasCustomCollectionsOrder,
                    onResetCollectionsOrder = onResetCollectionsOrder,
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

@Stable
private class PinchDissolveState {
    var dissolveProgress by mutableFloatStateOf(0f)
    var isZoomingOut by mutableStateOf(true)
    var focalPhotoIndex by mutableIntStateOf(0)
}

@Stable
private class ContinuousZoomController {
    var isPinching by mutableStateOf(false)
    var isAnimating by mutableStateOf(false)
    var boundaryRubberScale by mutableFloatStateOf(1f)
    var pivotXFraction by mutableFloatStateOf(0.5f)
    var pivotYFraction by mutableFloatStateOf(0.5f)
}

private class GridAnchorHolder {
    var anchorPhotoId: String? = null
    var anchorViewportY: Float = 0f
    val gridStatesByLevel = HashMap<Int, LazyGridState>()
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
    onReorderFolders: ((List<String>) -> Unit)?,
    hasCustomCollectionsOrder: Boolean,
    onResetCollectionsOrder: (() -> Unit)?,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val currentStepsState by rememberUpdatedState(zoomSteps)
    val onLiveColumnsChangeState by rememberUpdatedState(onLiveColumnsChange)
    val onCommitColumnsState by rememberUpdatedState(onCommitColumns)
    val topContentPaddingPx = with(density) { topContentPadding.toPx() }

    val initialLevelIndex = remember(zoomSteps) {
        TimelineZoomMath.levelIndexForColumns(columns, zoomSteps)
    }
    val levelAnimatable = remember { Animatable(initialLevelIndex.toFloat()) }
    val zoomController = remember { ContinuousZoomController() }
    val anchorHolder = remember { GridAnchorHolder() }
    val dissolveState = remember { PinchDissolveState() }

    var showZoomHud by remember { mutableStateOf(false) }
    var gridWidthPx by remember { mutableIntStateOf(1) }
    var gridHeightPx by remember { mutableIntStateOf(1) }

    val animatedRubberScale by animateFloatAsState(
        targetValue = zoomController.boundaryRubberScale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 420f
        ),
        label = "boundaryRubberScale"
    )

    // Keep animatable synced if persisted column count loads or changes externally while idle
    LaunchedEffect(columns, zoomSteps) {
        if (!zoomController.isPinching && !zoomController.isAnimating) {
            val targetIdx = TimelineZoomMath.levelIndexForColumns(columns, zoomSteps).toFloat()
            if (abs(levelAnimatable.value - targetIdx) > 0.01f) {
                levelAnimatable.snapTo(targetIdx)
            }
        }
    }

    // Precompute Day, Week, Month, and Year groups off the main thread so adjacent layers mount in 0ms during pinch
    var precomputedGroups by remember(photos, isDateSorted, useOriginalTimestamp) {
        mutableStateOf<Map<PhotoGroupingMode, List<PhotoDateGroup>>>(emptyMap())
    }
    LaunchedEffect(photos, isDateSorted, useOriginalTimestamp) {
        if (!isDateSorted || photos.isEmpty()) {
            precomputedGroups = emptyMap()
            return@LaunchedEffect
        }
        val computed = withContext(Dispatchers.Default) {
            mapOf(
                PhotoGroupingMode.DAY to Formatters.groupPhotosByTimeline(
                    photos = photos,
                    groupingMode = PhotoGroupingMode.DAY,
                    useOriginalTimestamp = useOriginalTimestamp
                ),
                PhotoGroupingMode.WEEK to Formatters.groupPhotosByTimeline(
                    photos = photos,
                    groupingMode = PhotoGroupingMode.WEEK,
                    useOriginalTimestamp = useOriginalTimestamp
                ),
                PhotoGroupingMode.MONTH to Formatters.groupPhotosByTimeline(
                    photos = photos,
                    groupingMode = PhotoGroupingMode.MONTH,
                    useOriginalTimestamp = useOriginalTimestamp
                ),
                PhotoGroupingMode.YEAR to Formatters.groupPhotosByTimeline(
                    photos = photos,
                    groupingMode = PhotoGroupingMode.YEAR,
                    useOriginalTimestamp = useOriginalTimestamp
                )
            )
        }
        precomputedGroups = computed
    }

    // Background micro-thumbnail warm-up so zooming all the way out to 1 Year displays instantly with zero lag
    LaunchedEffect(photos) {
        if (photos.isNotEmpty()) {
            delay(100L)
            GridThumbnailRequests.prefetchWindow(
                context = context,
                photos = photos,
                startIndex = 0,
                endIndexInclusive = minOf(photos.lastIndex, 180),
                tier = ThumbnailTier.MICRO
            )
        }
    }

    // Auto-hide zoom HUD pill cleanly after pinch/glide finishes
    LaunchedEffect(zoomController.isPinching, zoomController.isAnimating, showZoomHud) {
        if (!zoomController.isPinching && !zoomController.isAnimating && showZoomHud) {
            delay(1800L)
            showZoomHud = false
        }
    }

    fun captureAnchorNear(targetCentroidY: Float) {
        val dominantLevel = levelAnimatable.value
            .roundToInt()
            .coerceIn(0, currentStepsState.lastIndex)
        val activeState = anchorHolder.gridStatesByLevel[dominantLevel]
            ?: anchorHolder.gridStatesByLevel.values.firstOrNull()
            ?: return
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

    fun animateToLevel(targetIdx: Int, fromTap: Boolean) {
        val steps = currentStepsState
        val safeTarget = targetIdx.coerceIn(0, steps.lastIndex)
        val distance = abs(safeTarget.toFloat() - levelAnimatable.value)
        dissolveState.isZoomingOut = safeTarget.toFloat() >= levelAnimatable.value
        coroutineScope.launch {
            zoomController.isAnimating = true
            try {
                if (fromTap) {
                    val duration = (280 + (distance * 150f).roundToInt()).coerceIn(280, 620)
                    levelAnimatable.animateTo(
                        targetValue = safeTarget.toFloat(),
                        animationSpec = tween(
                            durationMillis = duration,
                            easing = FastOutSlowInEasing
                        )
                    )
                } else {
                    levelAnimatable.animateTo(
                        targetValue = safeTarget.toFloat(),
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 340f
                        )
                    )
                }
            } finally {
                zoomController.isAnimating = false
                zoomController.boundaryRubberScale = 1f
                val committedCols = steps[safeTarget]
                onLiveColumnsChangeState(committedCols)
                onCommitColumnsState(committedCols)
            }
        }
    }

    // Only recomposes layer structure when crossing an integer level boundary (0<->1, 1<->2, 2<->3) or settling
    val activeLayerPair by remember(zoomSteps) {
        derivedStateOf {
            val maxIdx = zoomSteps.lastIndex.coerceAtLeast(0)
            val v = levelAnimatable.value.coerceIn(0f, maxIdx.toFloat())
            val lo = floor(v).toInt().coerceIn(0, maxIdx)
            val hi = ceil(v).toInt().coerceIn(0, maxIdx)
            val frac = v - lo.toFloat()
            when {
                lo == hi || frac <= 0.002f -> lo to -1
                frac >= 0.998f -> hi to -1
                else -> lo to hi
            }
        }
    }

    val hudActiveLevel by remember(zoomSteps) {
        derivedStateOf {
            levelAnimatable.value.roundToInt().coerceIn(0, zoomSteps.lastIndex.coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                gridWidthPx = size.width
                gridHeightPx = size.height
            }
            .pointerInput(Unit) {
                val logPerLevel = ln(1.68f)
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var pinchDetected = false
                    var totalZoom = 1f
                    var startLevel = 0f
                    var lastLevel = 0f
                    var lastDeltaSign = 0f

                    do {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val steps = currentStepsState
                            val maxLevel = steps.lastIndex.toFloat().coerceAtLeast(0f)
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (centroid.x.isFinite() && gridWidthPx > 0) {
                                zoomController.pivotXFraction = (centroid.x / gridWidthPx.toFloat()).coerceIn(0.15f, 0.85f)
                            }
                            if (centroid.y.isFinite() && gridHeightPx > 0) {
                                zoomController.pivotYFraction = (centroid.y / gridHeightPx.toFloat()).coerceIn(0.15f, 0.85f)
                            }

                            if (!pinchDetected) {
                                pinchDetected = true
                                zoomController.isPinching = true
                                showZoomHud = true
                                coroutineScope.launch { levelAnimatable.stop() }
                                zoomController.isAnimating = false
                                startLevel = levelAnimatable.value.coerceIn(0f, maxLevel)
                                lastLevel = startLevel
                                lastDeltaSign = 0f
                                totalZoom = 1f
                                val targetY = if (centroid.y.isFinite()) centroid.y else gridHeightPx * 0.5f
                                captureAnchorNear(targetY)
                            }

                            val zoomChange = event.calculateZoom()
                            if (zoomChange.isFinite() && zoomChange > 0f && zoomChange != 1f) {
                                totalZoom = (totalZoom * zoomChange).coerceIn(0.05f, 20.0f)
                                val rawLevel = startLevel - ln(totalZoom) / logPerLevel
                                val clampedLevel = rawLevel.coerceIn(0f, maxLevel)
                                val frameDelta = clampedLevel - lastLevel
                                if (abs(frameDelta) > 0.002f) {
                                    lastDeltaSign = frameDelta
                                    dissolveState.isZoomingOut = frameDelta > 0f
                                }
                                lastLevel = clampedLevel

                                // Soft optical rubber-band only beyond 1 Day / 1 Year limits
                                zoomController.boundaryRubberScale = when {
                                    rawLevel < 0f -> (1f + (-rawLevel) * 0.09f).coerceIn(1f, 1.055f)
                                    rawLevel > maxLevel -> (1f - (rawLevel - maxLevel) * 0.09f).coerceIn(0.945f, 1f)
                                    else -> 1f
                                }

                                coroutineScope.launch {
                                    levelAnimatable.snapTo(clampedLevel)
                                }
                            }
                            event.changes.forEach { it.consume() }
                        } else if (pinchDetected) {
                            // Consume remaining single-finger lift so the grid never scroll-jumps after pinching
                            event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })

                    if (pinchDetected) {
                        zoomController.isPinching = false
                        zoomController.boundaryRubberScale = 1f
                        val steps = currentStepsState
                        val targetIdx = TimelineZoomMath.snapTargetLevel(
                            continuousLevel = levelAnimatable.value,
                            lastStepDeltaSign = lastDeltaSign,
                            maxIndex = steps.lastIndex.coerceAtLeast(0)
                        )
                        animateToLevel(targetIdx, fromTap = false)
                    }
                }
            }
    ) {
        val (lowerIdx, upperIdx) = activeLayerPair
        // Render denser (upper) layer underneath and larger-tile (lower) layer on top for zero-bleed cross-dissolve.
        // Using key(levelIdx) preserves the exact LazyVerticalGrid when a layer shifts from upper -> lower mid-sweep!
        val visibleLevels = if (upperIdx >= 0) listOf(upperIdx, lowerIdx) else listOf(lowerIdx)

        visibleLevels.forEach { levelIdx ->
            key(levelIdx) {
                val targetCols = zoomSteps[levelIdx]
                val targetGrouping = remember(targetCols, isWide, isDateSorted) {
                    TimelineZoomMath.groupingModeForColumns(
                        columns = targetCols,
                        isWide = isWide,
                        isDateSorted = isDateSorted
                    )
                }
                val dateGroups = remember(precomputedGroups, photos, targetGrouping, useOriginalTimestamp) {
                    if (targetGrouping == PhotoGroupingMode.ALL_PHOTOS) {
                        emptyList()
                    } else {
                        precomputedGroups[targetGrouping] ?: Formatters.groupPhotosByTimeline(
                            photos = photos,
                            groupingMode = targetGrouping,
                            useOriginalTimestamp = useOriginalTimestamp
                        )
                    }
                }

                // Compute exact anchored index synchronously on mount so frame 0 aligns directly under user's fingers
                val initialAnchoredIndex = remember(levelIdx) {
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

                DisposableEffect(levelIdx, layerGridState) {
                    anchorHolder.gridStatesByLevel[levelIdx] = layerGridState
                    onDispose {
                        if (anchorHolder.gridStatesByLevel[levelIdx] === layerGridState) {
                            anchorHolder.gridStatesByLevel.remove(levelIdx)
                        }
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

                // Continuous viewport prefetching on dominant layer so scrolling and zooming out stay lag-free
                val isRestingLayer = upperIdx == -1 && levelIdx == lowerIdx
                val flatOrderedPhotos = remember(photos, dateGroups, targetGrouping) {
                    if (targetGrouping != PhotoGroupingMode.ALL_PHOTOS) {
                        dateGroups.flatMap { it.photos }
                    } else {
                        photos
                    }
                }
                LaunchedEffect(layerGridState, flatOrderedPhotos, targetCols, isRestingLayer) {
                    if (!isRestingLayer || flatOrderedPhotos.isEmpty()) return@LaunchedEffect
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
                            if (activeTier != ThumbnailTier.MICRO) {
                                GridThumbnailRequests.prefetchWindow(
                                    context = context,
                                    photos = flatOrderedPhotos,
                                    startIndex = approxPhotoStart - 30,
                                    endIndexInclusive = approxPhotoStart + 150,
                                    tier = ThumbnailTier.MICRO
                                )
                            }
                        }
                }

                val isTopLayer = levelIdx == lowerIdx
                val isTransitioningTopLayer = upperIdx >= 0 && isTopLayer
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
                    userScrollEnabled = !zoomController.isPinching && !zoomController.isAnimating,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (isTopLayer) 1f else 0f)
                        .graphicsLayer {
                            val blend = TimelineZoomMath.computeCrossZoomBlend(
                                continuousLevel = levelAnimatable.value,
                                zoomSteps = zoomSteps
                            )
                            val rubber = animatedRubberScale
                            val layerScale = if (levelIdx == blend.lowerIndex) {
                                blend.lowerScale * rubber
                            } else if (levelIdx == blend.upperIndex) {
                                blend.upperScale * rubber
                            } else {
                                rubber
                            }
                            val layerAlpha = if (levelIdx == blend.lowerIndex) {
                                blend.lowerAlpha
                            } else if (levelIdx == blend.upperIndex) {
                                blend.upperAlpha
                            } else {
                                0f
                            }
                            // Sync staggered tile dissolve progress in draw phase (zero recompositions)
                            if (isTransitioningTopLayer) {
                                dissolveState.dissolveProgress = blend.fraction
                            }
                            scaleX = layerScale
                            scaleY = layerScale
                            alpha = layerAlpha
                            transformOrigin = TransformOrigin(
                                zoomController.pivotXFraction,
                                zoomController.pivotYFraction
                            )
                        }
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
                                onReorderFolders = onReorderFolders,
                                hasCustomCollectionsOrder = hasCustomCollectionsOrder,
                                onResetCollectionsOrder = onResetCollectionsOrder,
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
                                    subtitle = group.subtitle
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
                                    dissolveState = if (isTransitioningTopLayer) dissolveState else null,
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
                                dissolveState = if (isTransitioningTopLayer) dissolveState else null,
                                tileGridIndex = startOffset + idx
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showZoomHud,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(260)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = topContentPadding + 10.dp)
                .zIndex(2f)
        ) {
            if (isDateSorted && zoomSteps.size >= 5) {
                val tierLabels = listOf("1 Day", "Day", "Week", "Month", "1 Year")
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shadowElevation = 6.dp,
                    modifier = Modifier.testTag("grid_zoom_hud_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        tierLabels.forEachIndexed { idx, label ->
                            val isActive = hudActiveLevel == idx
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
                                        if (idx != hudActiveLevel || zoomController.isAnimating) {
                                            showZoomHud = true
                                            captureAnchorNear(gridHeightPx * 0.5f)
                                            zoomController.pivotXFraction = 0.5f
                                            zoomController.pivotYFraction = 0.5f
                                            animateToLevel(idx, fromTap = true)
                                        }
                                    }
                                    .testTag("zoom_tier_${label.lowercase().replace(" ", "_")}")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                val activeColsHud = zoomSteps.getOrElse(hudActiveLevel) { columns }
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
                            imageVector = if (activeColsHud >= 5) Icons.Filled.Apps else Icons.Filled.GridView,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "$activeColsHud col${if (activeColsHud == 1) "" else "s"}",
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
    onReorderFolders: ((List<String>) -> Unit)?,
    hasCustomCollectionsOrder: Boolean,
    onResetCollectionsOrder: (() -> Unit)?,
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
                    onReorderFolders = onReorderFolders,
                    hasCustomCollectionsOrder = hasCustomCollectionsOrder,
                    onResetCollectionsOrder = onResetCollectionsOrder,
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
    onReorderFolders: ((List<String>) -> Unit)?,
    hasCustomCollectionsOrder: Boolean,
    onResetCollectionsOrder: (() -> Unit)?,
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
                    onReorderFolders = onReorderFolders,
                    hasCustomCollectionsOrder = hasCustomCollectionsOrder,
                    onResetCollectionsOrder = onResetCollectionsOrder,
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
            val cardRequest = remember(photo.id, photo.uri, photo.isVideo, photo.durationMillis) {
                ImageRequest.Builder(context)
                    .data(photo.uri)
                    .memoryCacheKey("${photo.id}_grid")
                    .placeholderMemoryCacheKey("${photo.id}_micro")
                    .allowRgb565(true)
                    .allowHardware(!photo.isVideo)
                    .crossfade(false)
                    .size(512)
                    .applyVideoThumbnailOptions(
                        isVideo = photo.isVideo,
                        durationMillis = photo.durationMillis
                    )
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
    onReorderFolders: ((List<String>) -> Unit)?,
    hasCustomCollectionsOrder: Boolean,
    onResetCollectionsOrder: (() -> Unit)?,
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
                    onReorderFolders = onReorderFolders,
                    hasCustomCollectionsOrder = hasCustomCollectionsOrder,
                    onResetCollectionsOrder = onResetCollectionsOrder,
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
                val masonryRequest = remember(photo.id, photo.uri, photo.isVideo, photo.durationMillis) {
                    ImageRequest.Builder(context)
                        .data(photo.uri)
                        .memoryCacheKey("${photo.id}_grid")
                        .placeholderMemoryCacheKey("${photo.id}_micro")
                        .allowRgb565(true)
                        .allowHardware(!photo.isVideo)
                        .crossfade(false)
                        .size(512)
                        .applyVideoThumbnailOptions(
                            isVideo = photo.isVideo,
                            durationMillis = photo.durationMillis
                        )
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
    onReorderFolders: ((List<String>) -> Unit)?,
    hasCustomCollectionsOrder: Boolean,
    onResetCollectionsOrder: (() -> Unit)?,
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
                    onReorderFolders = onReorderFolders,
                    hasCustomCollectionsOrder = hasCustomCollectionsOrder,
                    onResetCollectionsOrder = onResetCollectionsOrder,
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
