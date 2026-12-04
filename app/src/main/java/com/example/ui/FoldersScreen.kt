package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.GooglePhotosBridge
import com.example.data.ScannedFolder

@Composable
fun FoldersScreen(
    folders: List<ScannedFolder>,
    hasDefaultCameraConnected: Boolean,
    isGooglePhotosInstalled: Boolean = false,
    trashedCount: Int = 0,
    duplicateExtraCount: Int = 0,
    pendingSyncCount: Int = 0,
    onFolderClick: (ScannedFolder) -> Unit,
    onConnectCameraFolder: () -> Unit,
    onCapturePhoto: () -> Unit,
    onImportPhotos: () -> Unit,
    onImportGooglePhotos: () -> Unit = onImportPhotos,
    onExportToGooglePhotos: () -> Unit = {},
    onOpenGooglePhotosSync: () -> Unit = {},
    onOpenRecycleBin: () -> Unit = {},
    onOpenDuplicateCheck: () -> Unit = {},
    onRescan: () -> Unit,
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
            item(key = "collections_quick_grid_list") {
                CollectionsQuickActionGrid(
                    hasDefaultCameraConnected = hasDefaultCameraConnected,
                    isGooglePhotosInstalled = isGooglePhotosInstalled,
                    trashedCount = trashedCount,
                    duplicateExtraCount = duplicateExtraCount,
                    pendingSyncCount = pendingSyncCount,
                    onConnectCameraFolder = onConnectCameraFolder,
                    onRescan = onRescan,
                    onCapturePhoto = onCapturePhoto,
                    onImportPhotos = onImportPhotos,
                    onImportGooglePhotos = onImportGooglePhotos,
                    onExportToGooglePhotos = onExportToGooglePhotos,
                    onOpenGooglePhotosSync = onOpenGooglePhotosSync,
                    onOpenRecycleBin = onOpenRecycleBin,
                    onOpenDuplicateCheck = onOpenDuplicateCheck
                )
            }

            item(key = "on_device_header_list") {
                OnDeviceHeaderRow(
                    folderCount = folders.size,
                    folderAsList = true,
                    onToggleLayout = { folderAsList = false }
                )
            }

            if (folders.isEmpty()) {
                item(key = "empty_device_folders_list") {
                    EmptyDeviceFoldersCard(onConnectCameraFolder = onConnectCameraFolder)
                }
            } else {
                items(folders, key = { it.path }) { folder ->
                    FolderListRow(folder = folder, onClick = { onFolderClick(folder) })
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
                    key = "collections_quick_grid",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    CollectionsQuickActionGrid(
                        hasDefaultCameraConnected = hasDefaultCameraConnected,
                        isGooglePhotosInstalled = isGooglePhotosInstalled,
                        trashedCount = trashedCount,
                        duplicateExtraCount = duplicateExtraCount,
                        pendingSyncCount = pendingSyncCount,
                        onConnectCameraFolder = onConnectCameraFolder,
                        onRescan = onRescan,
                        onCapturePhoto = onCapturePhoto,
                        onImportPhotos = onImportPhotos,
                        onImportGooglePhotos = onImportGooglePhotos,
                        onExportToGooglePhotos = onExportToGooglePhotos,
                        onOpenGooglePhotosSync = onOpenGooglePhotosSync,
                        onOpenRecycleBin = onOpenRecycleBin,
                        onOpenDuplicateCheck = onOpenDuplicateCheck
                    )
                }

                item(
                    key = "on_device_header_grid",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    OnDeviceHeaderRow(
                        folderCount = folders.size,
                        folderAsList = false,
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
                        FolderGridCard(folder = folder, onClick = { onFolderClick(folder) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionsQuickActionGrid(
    hasDefaultCameraConnected: Boolean,
    isGooglePhotosInstalled: Boolean,
    trashedCount: Int,
    duplicateExtraCount: Int,
    pendingSyncCount: Int,
    onConnectCameraFolder: () -> Unit,
    onRescan: () -> Unit,
    onCapturePhoto: () -> Unit,
    onImportPhotos: () -> Unit,
    onImportGooglePhotos: () -> Unit,
    onExportToGooglePhotos: () -> Unit,
    onOpenGooglePhotosSync: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onOpenDuplicateCheck: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GooglePhotosQuickTile(
                icon = Icons.Filled.FolderOpen,
                label = if (hasDefaultCameraConnected) "DCIM/Camera" else "Connect Camera",
                testTag = "collections_connect_camera_tile",
                onClick = onConnectCameraFolder,
                modifier = Modifier.weight(1f)
            )
            GooglePhotosQuickTile(
                icon = Icons.Filled.Radar,
                label = "Scan Folders",
                testTag = "folders_rescan_button",
                onClick = onRescan,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GooglePhotosQuickTile(
                icon = Icons.Filled.CameraAlt,
                label = "Capture",
                testTag = "collections_capture_tile",
                onClick = onCapturePhoto,
                modifier = Modifier.weight(1f)
            )
            GooglePhotosQuickTile(
                icon = Icons.Filled.AddPhotoAlternate,
                label = "Import",
                testTag = "collections_import_tile",
                onClick = onImportPhotos,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GooglePhotosQuickTile(
                icon = Icons.Filled.FilterNone,
                label = if (duplicateExtraCount > 0) "Duplicates ($duplicateExtraCount)" else "Duplicates",
                testTag = "collections_duplicates_tile",
                onClick = onOpenDuplicateCheck,
                modifier = Modifier.weight(1f)
            )
            GooglePhotosQuickTile(
                icon = Icons.Filled.DeleteOutline,
                label = if (trashedCount > 0) "Recycle Bin ($trashedCount)" else "Recycle Bin",
                testTag = "collections_recycle_bin_tile",
                onClick = onOpenRecycleBin,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GooglePhotosQuickTile(
                icon = Icons.Filled.CloudQueue,
                label = stringResource(
                    if (isGooglePhotosInstalled) {
                        R.string.action_import_google_photos
                    } else {
                        R.string.action_cloud_picker
                    }
                ),
                testTag = "collections_google_photos_tile",
                onClick = onImportGooglePhotos,
                modifier = Modifier.weight(1f)
            )
            GooglePhotosQuickTile(
                icon = Icons.Filled.CloudUpload,
                label = "To Photos",
                testTag = "collections_export_google_photos_tile",
                onClick = onExportToGooglePhotos,
                modifier = Modifier.weight(1f)
            )
        }
        GooglePhotosQuickTile(
            icon = Icons.Filled.CloudSync,
            label = if (pendingSyncCount > 0) {
                "Sync Google Photos ($pendingSyncCount pending)"
            } else {
                stringResource(R.string.action_sync_google_photos)
            },
            testTag = "collections_sync_google_photos_tile",
            onClick = onOpenGooglePhotosSync,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun GooglePhotosQuickTile(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .height(54.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OnDeviceHeaderRow(
    folderCount: Int,
    folderAsList: Boolean,
    onToggleLayout: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "On this device",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "DCIM/Camera & $folderCount indexed folder${if (folderCount == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                Text(stringResource(R.string.action_connect_camera_folder))
            }
        }
    }
}

@Composable
private fun FolderGridCard(
    folder: ScannedFolder,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("folder_card_${folder.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            if (folder.coverUri != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(folder.coverUri)
                        .crossfade(true)
                        .size(512)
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
            if (folder.coverIsVideo) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = "Contains videos",
                        tint = androidx.compose.ui.graphics.Color.White,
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
                if (folder.videoCount > 0) {
                    append(" (${folder.videoCount} video${if (folder.videoCount == 1) "" else "s"})")
                }
                append("  •  ${folder.path}")
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun FolderListRow(
    folder: ScannedFolder,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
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
                text = folder.path,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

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
    }
}
