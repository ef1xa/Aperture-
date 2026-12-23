package com.example.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.CollectionFolderSorter
import com.example.data.GooglePhotosBridge
import com.example.data.ScannedFolder
import com.example.data.applyVideoThumbnailOptions
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun FoldersScreen(
    folders: List<ScannedFolder>,
    isSelectionMode: Boolean,
    selectedFolderPaths: Set<String>,
    onFolderClick: (ScannedFolder) -> Unit,
    onFolderLongClick: (ScannedFolder) -> Unit,
    onOpenFolderOptions: (ScannedFolder) -> Unit,
    onConnectCameraFolder: () -> Unit,
    isRootActive: Boolean = false,
    onOpenRootExplorer: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var folderAsList by rememberSaveable { mutableStateOf(false) }

    if (folderAsList) {
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .testTag("folders_list_view"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "on_device_header_list") {
                OnDeviceHeaderRow(
                    folderCount = folders.size,
                    folderAsList = true,
                    isRootActive = isRootActive,
                    onOpenRootExplorer = onOpenRootExplorer,
                    onToggleLayout = { folderAsList = false }
                )
            }

            if (folders.isEmpty()) {
                item(key = "empty_device_folders_list") {
                    EmptyDeviceFoldersCard(onConnectCameraFolder = onConnectCameraFolder)
                }
            } else {
                items(folders, key = { it.path }) { folder ->
                    FolderListRow(
                        folder = folder,
                        isSelectionMode = isSelectionMode,
                        isSelected = folder.path in selectedFolderPaths,
                        onClick = { onFolderClick(folder) },
                        onLongClick = { onFolderLongClick(folder) },
                        onOpenOptions = { onOpenFolderOptions(folder) }
                    )
                }
            }
        }
    } else {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val cols = when {
                maxWidth >= 840.dp -> 4
                maxWidth >= 600.dp -> 3
                else -> 2
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("folders_grid_view"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(
                    key = "on_device_header_grid",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    OnDeviceHeaderRow(
                        folderCount = folders.size,
                        folderAsList = false,
                        isRootActive = isRootActive,
                        onOpenRootExplorer = onOpenRootExplorer,
                        onToggleLayout = { folderAsList = true }
                    )
                }

                if (folders.isEmpty()) {
                    item(
                        key = "empty_device_folders_grid",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        EmptyDeviceFoldersCard(onConnectCameraFolder = onConnectCameraFolder)
                    }
                } else {
                    items(folders, key = { it.path }) { folder ->
                        FolderGridCard(
                            folder = folder,
                            isSelectionMode = isSelectionMode,
                            isSelected = folder.path in selectedFolderPaths,
                            onClick = { onFolderClick(folder) },
                            onLongClick = { onFolderLongClick(folder) },
                            onOpenOptions = { onOpenFolderOptions(folder) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnDeviceHeaderRow(
    folderCount: Int,
    folderAsList: Boolean,
    isRootActive: Boolean,
    onOpenRootExplorer: (() -> Unit)?,
    onToggleLayout: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "On this device",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Camera first  •  $folderCount folder${if (folderCount == 1) "" else "s"} newest to oldest",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isRootActive && onOpenRootExplorer != null) {
            Surface(
                onClick = onOpenRootExplorer,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .testTag("collections_open_root_explorer_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Root",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        IconButton(
            onClick = onToggleLayout,
            modifier = Modifier.testTag("toggle_folders_layout_button")
        ) {
            Icon(
                imageVector = if (folderAsList) Icons.Filled.GridView else Icons.AutoMirrored.Filled.ViewList,
                contentDescription = stringResource(R.string.cd_view_mode),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyDeviceFoldersCard(
    onConnectCameraFolder: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.FolderOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.scanner_no_root_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.scanner_no_root_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onConnectCameraFolder,
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("folders_connect_camera_button")
            ) {
                Text(stringResource(R.string.action_scan_phone_storage))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderGridCard(
    folder: ScannedFolder,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenOptions: () -> Unit
) {
    val context = LocalContext.current
    val dateLabel = remember(folder.name, folder.lastModifiedMillis) {
        formatFolderTimestampLabel(folder)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("folder_card_${folder.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(16.dp)
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (folder.coverUri != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(folder.coverUri)
                        .crossfade(true)
                        .size(512)
                        .applyVideoThumbnailOptions(isVideo = folder.coverIsVideo)
                        .build(),
                    contentDescription = folder.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = stringResource(R.string.cd_folder_icon),
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    modifier = Modifier.size(44.dp)
                )
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                )
            }

            if (folder.isDefaultCameraRoot) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Camera",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            } else if (folder.path == GooglePhotosBridge.GOOGLE_PHOTOS_FOLDER) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.google_photos_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }

            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else Color.Black.copy(alpha = 0.45f)
                        )
                        .border(
                            width = 2.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.9f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else {
                IconButton(
                    onClick = onOpenOptions,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .testTag("folder_options_${folder.name.lowercase()}")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.50f),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.action_folder_options),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (folder.coverIsVideo) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = "Contains videos",
                        tint = Color.White,
                        modifier = Modifier
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                            .size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = folder.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Text(
            text = buildString {
                append("${folder.photoCount} item${if (folder.photoCount == 1) "" else "s"}")
                if (dateLabel != null) {
                    append("  •  $dateLabel")
                } else {
                    append("  •  ${folder.path}")
                }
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
private fun FolderListRow(
    folder: ScannedFolder,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenOptions: () -> Unit
) {
    val context = LocalContext.current
    val dateLabel = remember(folder.name, folder.lastModifiedMillis) {
        formatFolderTimestampLabel(folder)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
                else Color.Transparent
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 8.dp, horizontal = 6.dp)
            .testTag("folder_row_${folder.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            if (folder.coverUri != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(folder.coverUri)
                        .crossfade(true)
                        .size(200)
                        .applyVideoThumbnailOptions(isVideo = folder.coverIsVideo)
                        .build(),
                    contentDescription = folder.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = stringResource(R.string.cd_folder_icon),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (folder.isSubfolderOfCamera) {
                    Icon(
                        imageVector = Icons.Filled.SubdirectoryArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = buildString {
                    if (dateLabel != null) {
                        append(dateLabel)
                        append("  •  ")
                    }
                    append(folder.path)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${folder.photoCount}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = Formatters.formatFileSize(folder.totalSizeBytes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isSelectionMode) {
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else Color.Transparent
                    )
                    .border(
                        width = 2.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        } else {
            IconButton(
                onClick = onOpenOptions,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("folder_row_options_${folder.name.lowercase()}")
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = stringResource(R.string.action_folder_options),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun FolderFileOperationsSheet(
    targetFolders: List<ScannedFolder>,
    totalItemCount: Int,
    totalVideoCount: Int,
    printablePhotoCount: Int,
    totalSizeBytes: Long,
    onCopyTo: () -> Unit,
    onMoveTo: () -> Unit,
    onRenameSingle: ((ScannedFolder) -> Unit)?,
    onSelectItemsInSingle: ((ScannedFolder) -> Unit)?,
    onPrintPhotos: () -> Unit,
    onShareAll: () -> Unit,
    onLockAll: () -> Unit,
    onExportGooglePhotos: () -> Unit,
    onMoveToBin: () -> Unit,
    onDeletePermanently: () -> Unit,
    isRootActive: Boolean = false
) {
    val singleFolder = targetFolders.singleOrNull()
    val hasMedia = totalItemCount > 0
    val canRename = singleFolder != null &&
        hasMedia &&
        !singleFolder.isDefaultCameraRoot &&
        singleFolder.path != GooglePhotosBridge.GOOGLE_PHOTOS_FOLDER

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = singleFolder?.name
                    ?: "${targetFolders.size} folders selected",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isRootActive) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = stringResource(R.string.root_fm_badge_active),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = buildString {
                append("$totalItemCount item${if (totalItemCount == 1) "" else "s"}")
                if (totalVideoCount > 0) {
                    append(" ($totalVideoCount video${if (totalVideoCount == 1) "" else "s"})")
                }
                if (totalSizeBytes > 0L) {
                    append("  •  ")
                    append(Formatters.formatFileSize(totalSizeBytes))
                }
                if (singleFolder != null) {
                    append("  •  ${singleFolder.path}")
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (singleFolder != null && hasMedia && onSelectItemsInSingle != null) {
                FolderActionSheetRow(
                    icon = Icons.Filled.Checklist,
                    title = stringResource(R.string.action_select_items_in_folder),
                    subtitle = "Open folder with all items selected",
                    onClick = { onSelectItemsInSingle(singleFolder) },
                    testTag = "sheet_folder_op_select_items"
                )
            }
            if (hasMedia) {
                FolderActionSheetRow(
                    icon = Icons.Filled.ContentCopy,
                    title = stringResource(R.string.action_copy_to),
                    subtitle = "Keep originals and copy folder media into another folder",
                    onClick = onCopyTo,
                    testTag = "sheet_folder_op_copy_to"
                )
                FolderActionSheetRow(
                    icon = Icons.AutoMirrored.Filled.DriveFileMove,
                    title = stringResource(R.string.action_move_to),
                    subtitle = "Transfer folder media into another existing or new folder",
                    onClick = onMoveTo,
                    testTag = "sheet_folder_op_move_to"
                )
                if (canRename && singleFolder != null && onRenameSingle != null) {
                    FolderActionSheetRow(
                        icon = Icons.Filled.DriveFileRenameOutline,
                        title = stringResource(R.string.action_rename_folder),
                        subtitle = "Move all media into a renamed sibling folder",
                        onClick = { onRenameSingle(singleFolder) },
                        testTag = "sheet_folder_op_rename"
                    )
                }
                if (printablePhotoCount > 0) {
                    FolderActionSheetRow(
                        icon = Icons.Filled.Print,
                        title = if (printablePhotoCount == 1) {
                            stringResource(R.string.action_print)
                        } else {
                            stringResource(R.string.action_print_photos, printablePhotoCount)
                        },
                        subtitle = if (printablePhotoCount == 1) {
                            "Send photo to Android print service"
                        } else {
                            "Print $printablePhotoCount photos as a multi-page document"
                        },
                        onClick = onPrintPhotos,
                        testTag = "sheet_folder_op_print"
                    )
                }
                FolderActionSheetRow(
                    icon = Icons.Filled.Share,
                    title = stringResource(R.string.action_share),
                    subtitle = "Share photos & videos from ${if (singleFolder != null) "this folder" else "selected folders"}",
                    onClick = onShareAll,
                    testTag = "sheet_folder_op_share"
                )
                FolderActionSheetRow(
                    icon = Icons.Filled.Lock,
                    title = stringResource(R.string.action_move_to_vault),
                    subtitle = "Hide folder media inside Locked Folder",
                    onClick = onLockAll,
                    testTag = "sheet_folder_op_lock"
                )
                FolderActionSheetRow(
                    icon = Icons.Filled.CloudUpload,
                    title = stringResource(R.string.action_export_google_photos),
                    subtitle = "Back up folder media to Google Photos",
                    onClick = onExportGooglePhotos,
                    testTag = "sheet_folder_op_export_google"
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                FolderActionSheetRow(
                    icon = Icons.Filled.DeleteOutline,
                    title = stringResource(R.string.action_move_to_bin),
                    subtitle = "Recoverable from Recycle Bin for 30 days",
                    onClick = onMoveToBin,
                    testTag = "sheet_folder_op_trash"
                )
                FolderActionSheetRow(
                    icon = Icons.Filled.DeleteForever,
                    title = stringResource(R.string.action_delete_permanently_short),
                    subtitle = "Erase media immediately without Recycle Bin",
                    isDestructive = true,
                    onClick = onDeletePermanently,
                    testTag = "sheet_folder_op_delete_permanently"
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "This folder currently has no indexed photos or videos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderActionSheetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    val containerColor = if (isDestructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val iconBg = if (isDestructive) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val iconTint = if (isDestructive) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val titleColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = iconBg,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = titleColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun RenameFolderDialog(
    folder: ScannedFolder,
    onDismiss: () -> Unit,
    onConfirmRename: (String) -> Unit
) {
    var nameInput by rememberSaveable(folder.path) { mutableStateOf(folder.name) }
    val previewPath = remember(folder.path, nameInput, folder.videoCount) {
        CollectionFolderSorter.buildSiblingRenamedPath(
            currentFolderPath = folder.path,
            newFolderName = nameInput,
            hasAnyVideo = folder.videoCount > 0
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_folder_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text(stringResource(R.string.rename_folder_input_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_folder_input")
                )
                if (previewPath != null) {
                    Text(
                        text = "New path: $previewPath",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmRename(nameInput.trim()) },
                enabled = previewPath != null,
                modifier = Modifier.testTag("rename_folder_confirm_button")
            ) {
                Text(stringResource(R.string.action_rename))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("rename_folder_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private fun formatFolderTimestampLabel(folder: ScannedFolder): String? {
    val parsedName = CollectionFolderSorter.parseNameTimestamp(folder.name)
    val mediaTs = folder.lastModifiedMillis.coerceAtLeast(0L)
    if (parsedName != null && mediaTs !in parsedName.periodStartMillis..parsedName.periodEndMillis) {
        return parsedName.displayLabel
    }
    val effectiveTs = CollectionFolderSorter.effectiveTimestampMillis(folder)
    if (effectiveTs <= 0L) return null

    val nowCal = Calendar.getInstance()
    val tsCal = Calendar.getInstance().apply { timeInMillis = effectiveTs }
    val pattern = if (nowCal.get(Calendar.YEAR) == tsCal.get(Calendar.YEAR)) {
        "MMM d"
    } else {
        "MMM yyyy"
    }
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(effectiveTs))
}
