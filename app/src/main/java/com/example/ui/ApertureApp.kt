package com.example.ui

import android.app.Activity
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.CameraFolderScanner
import com.example.data.GalleryViewMode
import com.example.data.GooglePhotosBridge
import com.example.data.MainDestination
import com.example.data.MediaFilter
import com.example.data.PhotoItem
import com.example.data.SortOrder
import com.example.viewmodel.GalleryUiState
import com.example.viewmodel.GalleryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApertureApp(viewModel: GalleryViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showSortSheet by remember { mutableStateOf(false) }
    var showCaptureSheet by remember { mutableStateOf(false) }
    var showSettingsOverlay by remember { mutableStateOf(false) }
    var showRecycleBinOverlay by remember { mutableStateOf(false) }
    var showDuplicatesOverlay by remember { mutableStateOf(false) }
    var showGooglePhotosSyncSheet by remember { mutableStateOf(false) }
    var photosPendingDeleteConfirm by remember { mutableStateOf<List<PhotoItem>>(emptyList()) }
    var deletePermanentlyInstead by remember { mutableStateOf(false) }
    var isGalleryChromeVisible by remember { mutableStateOf(true) }
    var topChromeHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    val forceChromeVisible = uiState.destination != MainDestination.GALLERY ||
        uiState.isSelectionMode ||
        uiState.isSearchActive ||
        uiState.visiblePhotos.isEmpty()
    val showChromeBars = forceChromeVisible || isGalleryChromeVisible

    LaunchedEffect(
        uiState.destination,
        uiState.selectedFolderPath,
        uiState.mediaFilter,
        uiState.isSelectionMode,
        uiState.isSearchActive
    ) {
        isGalleryChromeVisible = true
    }

    val galleryNestedScrollConnection = remember {
        object : NestedScrollConnection {
            private var downScrollAccum = 0f
            private var upScrollAccum = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < -1f) {
                    upScrollAccum = 0f
                    downScrollAccum += -dy
                    if (downScrollAccum >= 28f && isGalleryChromeVisible) {
                        isGalleryChromeVisible = false
                        downScrollAccum = 0f
                    }
                } else if (dy > 1f) {
                    downScrollAccum = 0f
                    upScrollAccum += dy
                    if (upScrollAccum >= 20f && !isGalleryChromeVisible) {
                        isGalleryChromeVisible = true
                        upScrollAccum = 0f
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (available.y > 0f && !isGalleryChromeVisible) {
                    isGalleryChromeVisible = true
                    downScrollAccum = 0f
                    upScrollAccum = 0f
                }
                return Offset.Zero
            }
        }
    }

    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        treeUri?.let { viewModel.onTreeFolderGranted(it) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onPhotosImported(uris)
        }
    }

    val googlePhotosPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uris = GooglePhotosBridge.extractUrisFromIntent(result.data)
            if (uris.isNotEmpty()) {
                viewModel.importFromGooglePhotos(uris)
            }
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        viewModel.onCameraCaptureFinished(success)
    }

    val videoCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        viewModel.onVideoCaptureFinished(success)
    }

    val mediaStoreDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onMediaStoreDeleteConsentResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(uiState.pendingMediaStoreDeleteUris) {
        val pendingUris = uiState.pendingMediaStoreDeleteUris
        if (pendingUris.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, pendingUris)
                mediaStoreDeleteLauncher.launch(
                    IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                )
            }.onFailure {
                viewModel.onMediaStoreDeleteConsentResult(false)
            }
        }
    }

    val launchConnectCameraFolder = {
        folderTreeLauncher.launch(CameraFolderScanner.DEFAULT_CAMERA_INITIAL_URI)
    }

    val launchScanPhoneStorage = {
        folderTreeLauncher.launch(CameraFolderScanner.PHONE_STORAGE_INITIAL_URI)
    }

    val launchAddCustomFolder = {
        folderTreeLauncher.launch(null)
    }

    val launchPhotoPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    val launchGooglePhotosImport = {
        val intent = GooglePhotosBridge.buildGooglePhotosPickerIntent(context)
        if (intent != null) {
            googlePhotosPickerLauncher.launch(intent)
        } else {
            launchPhotoPicker()
        }
    }

    val cloudMediaSettingsIntent = remember(context) {
        GooglePhotosBridge.buildCloudMediaSettingsIntent(context)
    }
    val launchCloudMediaSettings: (() -> Unit)? = if (cloudMediaSettingsIntent != null) {
        {
            runCatching { context.startActivity(cloudMediaSettingsIntent) }
        }
    } else {
        null
    }

    val launchTakePhoto = {
        val outputUri = viewModel.prepareCameraCaptureUri()
        val launched = if (outputUri != null) {
            runCatching {
                cameraCaptureLauncher.launch(outputUri)
                true
            }.getOrDefault(false)
        } else {
            false
        }
        if (!launched) {
            val openedFallback = Formatters.openPhoneCameraApp(context, videoMode = false)
            if (!openedFallback) {
                viewModel.showBannerMessage("No camera app available on this device")
            }
        }
    }

    val launchRecordVideo = {
        val outputUri = viewModel.prepareVideoCaptureUri()
        val launched = if (outputUri != null) {
            runCatching {
                videoCaptureLauncher.launch(outputUri)
                true
            }.getOrDefault(false)
        } else {
            false
        }
        if (!launched) {
            val openedFallback = Formatters.openPhoneCameraApp(context, videoMode = true)
            if (!openedFallback) {
                viewModel.showBannerMessage("No video camera app available on this device")
            }
        }
    }

    val openCaptureChooser = {
        showCaptureSheet = true
    }

    val openMediaInPhoneApp: (PhotoItem) -> Unit = { photo ->
        val opened = Formatters.openInSystemMediaViewer(context, photo)
        if (!opened) {
            viewModel.showBannerMessage(
                if (photo.isVideo) "No video player app found on this device"
                else "No photo viewer app found on this device"
            )
        }
    }

    LaunchedEffect(uiState.statusBannerMessage) {
        val msg = uiState.statusBannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    BackHandler(
        enabled = uiState.isSelectionMode ||
            uiState.isSearchActive ||
            uiState.mediaFilter != MediaFilter.ALL ||
            uiState.selectedFolderPath != null ||
            uiState.destination != MainDestination.GALLERY
    ) {
        when {
            uiState.isSelectionMode -> viewModel.clearSelection()
            uiState.isSearchActive -> viewModel.setSearchActive(false)
            uiState.mediaFilter != MediaFilter.ALL -> viewModel.setMediaFilter(MediaFilter.ALL)
            uiState.selectedFolderPath != null -> viewModel.selectFolder(null)
            uiState.destination != MainDestination.GALLERY -> viewModel.selectDestination(MainDestination.GALLERY)
        }
    }

    val dockDestinations = remember {
        listOf(MainDestination.GALLERY, MainDestination.FOLDERS)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxHeight()
                            .testTag("navigation_rail")
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        ApertureBrandMark(size = 36.dp)
                        Spacer(modifier = Modifier.height(20.dp))
                        dockDestinations.forEach { dest ->
                            val selected = uiState.destination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectDestination(dest) },
                                icon = {
                                    Icon(
                                        imageVector = destinationIcon(dest, selected),
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.testTag("nav_rail_${dest.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val topChromePadding = with(density) { topChromeHeightPx.toDp() }

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .navigationBarsPadding()
                                    .padding(bottom = if (useNavigationRail || !showChromeBars) 12.dp else 94.dp)
                            )
                        },
                        floatingActionButton = {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = useNavigationRail &&
                                    showChromeBars &&
                                    uiState.destination == MainDestination.GALLERY &&
                                    !uiState.isSelectionMode,
                                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.navigationBarsPadding()
                                ) {
                                    FloatingActionButton(
                                        onClick = launchTakePhoto,
                                        shape = CircleShape,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.testTag("fab_capture_camera")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CameraAlt,
                                            contentDescription = stringResource(R.string.action_take_photo)
                                        )
                                    }
                                    FloatingActionButton(
                                        onClick = launchRecordVideo,
                                        shape = CircleShape,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.testTag("fab_capture_video")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Videocam,
                                            contentDescription = stringResource(R.string.action_record_video)
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            when (uiState.destination) {
                                MainDestination.GALLERY -> {
                                    GalleryTabContent(
                                        uiState = uiState,
                                        topContentPadding = topChromePadding,
                                        onSelectMediaFilter = { viewModel.setMediaFilter(it) },
                                        onSelectFolder = { viewModel.selectFolder(it) },
                                        onGridColumnsChange = { viewModel.setGridColumns(it) },
                                        onPhotoClick = { photo ->
                                            if (uiState.isSelectionMode) {
                                                viewModel.togglePhotoSelection(photo.id)
                                            } else {
                                                openMediaInPhoneApp(photo)
                                            }
                                        },
                                        onPhotoLongClick = { photo ->
                                            viewModel.enterSelectionMode(photo.id)
                                        },
                                        onSharePhoto = { Formatters.sharePhoto(context, it) },
                                        onConnectCameraFolder = launchConnectCameraFolder,
                                        onCapturePhoto = openCaptureChooser,
                                        onImportPhotos = launchPhotoPicker,
                                        onImportGooglePhotos = launchGooglePhotosImport,
                                        isGooglePhotosInstalled = uiState.isGooglePhotosInstalled,
                                        modifier = Modifier.nestedScroll(galleryNestedScrollConnection)
                                    )
                                }

                                MainDestination.FOLDERS -> {
                                    FoldersScreen(
                                        folders = uiState.scannedFolders,
                                        hasDefaultCameraConnected = uiState.hasDefaultCameraConnected,
                                        isGooglePhotosInstalled = uiState.isGooglePhotosInstalled,
                                        trashedCount = uiState.trashedCount,
                                        duplicateExtraCount = uiState.duplicateExtraCount,
                                        pendingSyncCount = uiState.googlePhotosSyncSummary.pendingUploadCount +
                                            uiState.googlePhotosSyncSummary.upgradesAvailableCount,
                                        onFolderClick = { folder ->
                                            viewModel.selectFolder(folder.path, switchToGallery = true)
                                        },
                                        onConnectCameraFolder = launchConnectCameraFolder,
                                        onCapturePhoto = openCaptureChooser,
                                        onImportPhotos = launchPhotoPicker,
                                        onImportGooglePhotos = launchGooglePhotosImport,
                                        onExportToGooglePhotos = { viewModel.requestBackupPendingToGooglePhotos() },
                                        onOpenGooglePhotosSync = { showGooglePhotosSyncSheet = true },
                                        onOpenRecycleBin = { showRecycleBinOverlay = true },
                                        onOpenDuplicateCheck = { showDuplicatesOverlay = true },
                                        onRescan = { viewModel.triggerRescan() },
                                        modifier = Modifier.padding(top = topChromePadding)
                                    )
                                }

                                MainDestination.SCANNER -> {
                                    ScannerScreen(
                                        uiState = uiState,
                                        onRescan = { viewModel.triggerRescan() },
                                        onConnectCameraFolder = launchConnectCameraFolder,
                                        onScanPhoneStorage = launchScanPhoneStorage,
                                        onAddCustomFolder = launchAddCustomFolder,
                                        onCapturePhoto = openCaptureChooser,
                                        onImportPhotos = launchPhotoPicker,
                                        onImportGooglePhotos = launchGooglePhotosImport,
                                        onExportToGooglePhotos = { viewModel.requestBackupPendingToGooglePhotos() },
                                        onOpenGooglePhotosSync = { showGooglePhotosSyncSheet = true },
                                        onOpenRecycleBin = { showRecycleBinOverlay = true },
                                        onOpenDuplicateCheck = { showDuplicatesOverlay = true },
                                        onOpenCloudMediaSettings = launchCloudMediaSettings,
                                        onToggleSubfolders = { viewModel.toggleIncludeSubfolders(it) },
                                        onToggleSmartQualityFilter = { viewModel.toggleSmartQualityFilter(it) },
                                        onDisconnectRoot = { viewModel.disconnectTreeFolder(it) },
                                        onOpenFolder = { folder ->
                                            viewModel.selectFolder(folder.path, switchToGallery = true)
                                        },
                                        modifier = Modifier.padding(top = topChromePadding)
                                    )
                                }
                            }
                        }
                    }

                    // All top bars grouped cleanly so they slide completely away on scroll
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showChromeBars,
                        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { size ->
                                    if (size.height > 0) {
                                        topChromeHeightPx = size.height
                                    }
                                }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (uiState.isSelectionMode && uiState.destination == MainDestination.GALLERY) {
                                    SelectionTopBar(
                                        selectedCount = uiState.selectedPhotoIds.size,
                                        totalCount = uiState.visiblePhotos.size,
                                        onClearSelection = { viewModel.clearSelection() },
                                        onToggleSelectAll = { viewModel.toggleSelectAllVisible() },
                                        onExportGooglePhotos = {
                                            if (uiState.selectedPhotos.isNotEmpty()) {
                                                viewModel.requestGooglePhotosExport(uiState.selectedPhotos)
                                            }
                                        },
                                        onShareSelected = {
                                            Formatters.sharePhotos(context, uiState.selectedPhotos)
                                        },
                                        onDeleteSelected = {
                                            if (uiState.selectedPhotos.isNotEmpty()) {
                                                deletePermanentlyInstead = false
                                                photosPendingDeleteConfirm = uiState.selectedPhotos
                                            }
                                        }
                                    )
                                } else {
                                    ApertureTopBar(
                                        uiState = uiState,
                                        onClearFolder = { viewModel.selectFolder(null) },
                                        onNavigateBackFromScanner = { viewModel.selectDestination(MainDestination.GALLERY) },
                                        onEnterSelection = { viewModel.enterSelectionMode() },
                                        onToggleSearch = { viewModel.setSearchActive(!uiState.isSearchActive) },
                                        onSearchChange = { viewModel.updateSearchQuery(it) },
                                        onOpenSort = { showSortSheet = true },
                                        onRescan = { viewModel.triggerRescan() },
                                        onOpenSettings = { showSettingsOverlay = true }
                                    )
                                }

                                AnimatedVisibility(
                                    visible = uiState.scanProgress.isScanning ||
                                        uiState.isAnalyzingExport ||
                                        uiState.isAnalyzingImport ||
                                        uiState.googlePhotosSyncSummary.isSyncing ||
                                        uiState.isTrashActionRunning
                                ) {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.5.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Screen-wide Material 3 Bottom Dock on compact screens — hides smoothly on scroll
                    if (!useNavigationRail && uiState.destination != MainDestination.SCANNER) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showChromeBars,
                            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        ) {
                            FloatingBottomDockContainer(
                                uiState = uiState,
                                dockDestinations = dockDestinations,
                                onSelectDestination = { viewModel.selectDestination(it) },
                                onTakePhoto = launchTakePhoto,
                                onRecordVideo = launchRecordVideo,
                                onExportGooglePhotos = {
                                    if (uiState.selectedPhotos.isNotEmpty()) {
                                        viewModel.requestGooglePhotosExport(uiState.selectedPhotos)
                                    }
                                },
                                onShareSelected = {
                                    Formatters.sharePhotos(context, uiState.selectedPhotos)
                                },
                                onDeleteSelected = {
                                    if (uiState.selectedPhotos.isNotEmpty()) {
                                        deletePermanentlyInstead = false
                                        photosPendingDeleteConfirm = uiState.selectedPhotos
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showRecycleBinOverlay) {
            RecycleBinOverlay(
                trashedItems = uiState.trashedItems,
                isActionRunning = uiState.isTrashActionRunning,
                onRestoreItems = { items -> viewModel.restoreFromRecycleBin(items) },
                onDeleteForever = { items -> viewModel.deleteForeverFromRecycleBin(items) },
                onEmptyBin = { viewModel.emptyRecycleBin() },
                onClose = { showRecycleBinOverlay = false }
            )
        }

        if (showDuplicatesOverlay) {
            DuplicatesOverlay(
                duplicateGroups = uiState.duplicateGroups,
                isScanning = uiState.isScanningDuplicates,
                hasScanned = uiState.hasScannedDuplicates,
                isCleaning = uiState.isCleaningDuplicates,
                totalLibraryPhotosCount = uiState.allPhotos.size,
                onRescanDuplicates = { viewModel.scanForDuplicates() },
                onCleanGroup = { groupId, keepIds, permanently ->
                    viewModel.cleanDuplicateGroup(groupId, keepIds, permanently)
                },
                onCleanAllBestQuality = { permanently ->
                    viewModel.cleanAllLowerQualityDuplicates(permanently)
                },
                onOpenPhoto = { photoId ->
                    val target = uiState.allPhotos.firstOrNull { it.id == photoId }
                    if (target != null) {
                        openMediaInPhoneApp(target)
                    }
                },
                onClose = { showDuplicatesOverlay = false }
            )
        }

        if (showSettingsOverlay) {
            SettingsAndLoggerOverlay(
                darkTheme = uiState.darkTheme,
                includeSubfolders = uiState.includeSubfolders,
                smartQualityFilter = uiState.smartQualityFilter,
                filteredLowQualityCount = uiState.filteredLowQualityCount,
                photoCount = uiState.photoOnlyCount,
                videoCount = uiState.videoCount,
                foldersCount = uiState.scannedFolders.size,
                totalSizeBytes = uiState.totalSizeBytes,
                hasPhoneStorageConnected = uiState.hasPhoneStorageConnected,
                hasDefaultCameraConnected = uiState.hasDefaultCameraConnected,
                loggerConfig = uiState.loggerConfig,
                isGooglePhotosInstalled = uiState.isGooglePhotosInstalled,
                googlePhotosCount = uiState.googlePhotosCount,
                trashedCount = uiState.trashedCount,
                duplicateExtraCount = uiState.duplicateExtraCount,
                googlePhotosSyncSummary = uiState.googlePhotosSyncSummary,
                keepHigherQualityOnGooglePhotos = uiState.keepHigherQualityOnGooglePhotos,
                skipDuplicatesOnGooglePhotos = uiState.skipDuplicatesOnGooglePhotos,
                autoSyncGooglePhotosCheck = uiState.autoSyncGooglePhotosCheck,
                onToggleDarkTheme = { viewModel.toggleDarkTheme() },
                onToggleIncludeSubfolders = { viewModel.toggleIncludeSubfolders(it) },
                onToggleSmartQualityFilter = { viewModel.toggleSmartQualityFilter(it) },
                onToggleKeepHigherQuality = { viewModel.setKeepHigherQualityOnGooglePhotos(it) },
                onToggleSkipDuplicates = { viewModel.setSkipDuplicatesOnGooglePhotos(it) },
                onToggleAutoSyncCheck = { viewModel.setAutoSyncGooglePhotosCheck(it) },
                onUpdateLoggerConfig = { viewModel.updateLoggerConfig(it) },
                onClearLogs = { viewModel.clearAppLogs() },
                onEmitTestLog = { viewModel.emitDiagnosticTestLog() },
                onOpenScanner = {
                    showSettingsOverlay = false
                    viewModel.selectDestination(MainDestination.SCANNER)
                },
                onOpenGooglePhotosSync = {
                    showSettingsOverlay = false
                    showGooglePhotosSyncSheet = true
                },
                onOpenDuplicateCheck = {
                    showSettingsOverlay = false
                    showDuplicatesOverlay = true
                },
                onOpenRecycleBin = {
                    showSettingsOverlay = false
                    showRecycleBinOverlay = true
                },
                onImportGooglePhotos = launchGooglePhotosImport,
                onOpenCloudMediaSettings = launchCloudMediaSettings,
                onClose = { showSettingsOverlay = false }
            )
        }
    }

    if (showSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            SortOptionsSheet(
                currentSort = uiState.sortOrder,
                onSelectSort = {
                    viewModel.setSortOrder(it)
                    showSortSheet = false
                }
            )
        }
    }

    if (showCaptureSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCaptureSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            CaptureMediaSheet(
                onTakePhoto = {
                    showCaptureSheet = false
                    launchTakePhoto()
                },
                onRecordVideo = {
                    showCaptureSheet = false
                    launchRecordVideo()
                }
            )
        }
    }

    if (showGooglePhotosSyncSheet) {
        ModalBottomSheet(
            onDismissRequest = { showGooglePhotosSyncSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            GooglePhotosSyncSheet(
                summary = uiState.googlePhotosSyncSummary,
                isGooglePhotosInstalled = uiState.isGooglePhotosInstalled,
                keepHigherQualityOnGooglePhotos = uiState.keepHigherQualityOnGooglePhotos,
                skipDuplicatesOnGooglePhotos = uiState.skipDuplicatesOnGooglePhotos,
                autoSyncCheck = uiState.autoSyncGooglePhotosCheck,
                onToggleKeepHigherQuality = { viewModel.setKeepHigherQualityOnGooglePhotos(it) },
                onToggleSkipDuplicates = { viewModel.setSkipDuplicatesOnGooglePhotos(it) },
                onToggleAutoSyncCheck = { viewModel.setAutoSyncGooglePhotosCheck(it) },
                onSyncNow = { viewModel.syncWithGooglePhotos() },
                onExportPendingToGooglePhotos = {
                    showGooglePhotosSyncSheet = false
                    viewModel.requestBackupPendingToGooglePhotos()
                },
                onImportFromGooglePhotos = {
                    showGooglePhotosSyncSheet = false
                    launchGooglePhotosImport()
                },
                onOpenGooglePhotosApp = { viewModel.openGooglePhotosApp() },
                onOpenCloudMediaSettings = launchCloudMediaSettings,
                onReviewDuplicates = {
                    showGooglePhotosSyncSheet = false
                    showDuplicatesOverlay = true
                },
                onDeleteLowerQualityDuplicates = { permanently ->
                    viewModel.cleanAllLowerQualityDuplicates(permanently)
                },
                onAutoClose = { showGooglePhotosSyncSheet = false }
            )
        }
    }

    val pendingExportAnalysis = uiState.pendingExportAnalysis
    if (pendingExportAnalysis != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismissExportAnalysis() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            GooglePhotosExportSheet(
                analysis = pendingExportAnalysis,
                defaultSkipDuplicates = uiState.skipDuplicatesOnGooglePhotos,
                defaultKeepHigherQuality = uiState.keepHigherQualityOnGooglePhotos,
                onOpenInGooglePhotos = { photo -> viewModel.openPhotoInGooglePhotos(photo) },
                onConfirmExport = { toExport, toTrash ->
                    viewModel.confirmGooglePhotosExport(toExport, toTrash)
                },
                onDismiss = { viewModel.dismissExportAnalysis() }
            )
        }
    }

    val pendingImportAnalysis = uiState.pendingImportAnalysis
    if (pendingImportAnalysis != null) {
        ModalBottomSheet(
            onDismissRequest = { viewModel.dismissImportAnalysis() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            GooglePhotosImportDuplicateSheet(
                analysis = pendingImportAnalysis,
                onConfirmImport = { policy, moveLowerToBin, selectedUris, permanently ->
                    viewModel.confirmImportWithPolicy(policy, moveLowerToBin, selectedUris, permanently)
                },
                onDismiss = { viewModel.dismissImportAnalysis() }
            )
        }
    }

    if (photosPendingDeleteConfirm.isNotEmpty()) {
        val count = photosPendingDeleteConfirm.size
        AlertDialog(
            onDismissRequest = { photosPendingDeleteConfirm = emptyList() },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(text = stringResource(R.string.delete_dialog_title, count))
            },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.delete_dialog_body),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { deletePermanentlyInstead = !deletePermanentlyInstead }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = deletePermanentlyInstead,
                            onCheckedChange = { deletePermanentlyInstead = it }
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_delete_permanently),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = photosPendingDeleteConfirm
                        val permanent = deletePermanentlyInstead
                        photosPendingDeleteConfirm = emptyList()
                        viewModel.deletePhotos(toDelete, permanently = permanent)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (deletePermanentlyInstead) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        contentColor = if (deletePermanentlyInstead) {
                            MaterialTheme.colorScheme.onError
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    ),
                    modifier = Modifier.testTag("confirm_delete_button")
                ) {
                    Text(
                        stringResource(
                            if (deletePermanentlyInstead) R.string.recycle_bin_delete_forever else R.string.action_move_to_bin
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { photosPendingDeleteConfirm = emptyList() },
                    modifier = Modifier.testTag("cancel_delete_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun FloatingBottomDockContainer(
    uiState: GalleryUiState,
    dockDestinations: List<MainDestination>,
    onSelectDestination: (MainDestination) -> Unit,
    onTakePhoto: () -> Unit,
    onRecordVideo: () -> Unit,
    onExportGooglePhotos: () -> Unit,
    onShareSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("floating_bottom_dock")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                AnimatedContent(
                    targetState = uiState.isSelectionMode && uiState.destination == MainDestination.GALLERY,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "wideDockTransition"
                ) { inSelectionMode ->
                    if (inSelectionMode) {
                        val hasSelected = uiState.selectedPhotoIds.isNotEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("floating_selection_dock"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "${uiState.selectedPhotoIds.size}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }

                            Surface(
                                onClick = onExportGooglePhotos,
                                enabled = hasSelected,
                                shape = RoundedCornerShape(50),
                                color = if (hasSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (hasSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dock_export_google_photos_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudUpload,
                                        contentDescription = stringResource(R.string.action_export_google_photos),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.action_export_google_photos_short),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                onClick = onShareSelected,
                                enabled = hasSelected,
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = if (hasSelected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dock_share_selected_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = stringResource(R.string.action_share),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Share",
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                onClick = onDeleteSelected,
                                enabled = hasSelected,
                                shape = RoundedCornerShape(50),
                                color = if (hasSelected) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (hasSelected) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dock_delete_selected_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = stringResource(R.string.action_delete),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.action_delete),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                dockDestinations.forEach { dest ->
                                    val selected = uiState.destination == dest
                                    Surface(
                                        onClick = { onSelectDestination(dest) },
                                        shape = RoundedCornerShape(24.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        contentColor = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("nav_tab_${dest.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = destinationIcon(dest, selected),
                                                contentDescription = stringResource(dest.labelRes),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(7.dp))
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            if (uiState.destination == MainDestination.GALLERY) {
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    ),
                                    modifier = Modifier.testTag("floating_capture_dock")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Surface(
                                            onClick = onTakePhoto,
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .testTag("fab_capture_camera")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.CameraAlt,
                                                    contentDescription = stringResource(R.string.action_take_photo),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }

                                        Surface(
                                            onClick = onRecordVideo,
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .testTag("fab_capture_video")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Filled.Videocam,
                                                    contentDescription = stringResource(R.string.action_record_video),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    totalCount: Int,
    onClearSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onExportGooglePhotos: () -> Unit,
    onShareSelected: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        ),
        navigationIcon = {
            IconButton(
                onClick = onClearSelection,
                modifier = Modifier.testTag("selection_close_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.action_close)
                )
            }
        },
        title = {
            Text(
                text = "$selectedCount of $totalCount selected",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        actions = {
            IconButton(
                onClick = onToggleSelectAll,
                modifier = Modifier.testTag("selection_select_all_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SelectAll,
                    contentDescription = stringResource(R.string.action_select_all),
                    tint = if (selectedCount == totalCount && totalCount > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            IconButton(
                onClick = onExportGooglePhotos,
                enabled = selectedCount > 0,
                modifier = Modifier.testTag("selection_export_google_photos_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = stringResource(R.string.action_export_google_photos)
                )
            }
            IconButton(
                onClick = onShareSelected,
                enabled = selectedCount > 0,
                modifier = Modifier.testTag("selection_share_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = stringResource(R.string.action_share)
                )
            }
            IconButton(
                onClick = onDeleteSelected,
                enabled = selectedCount > 0,
                modifier = Modifier.testTag("selection_delete_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = if (selectedCount > 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    }
                )
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApertureTopBar(
    uiState: GalleryUiState,
    onClearFolder: () -> Unit,
    onNavigateBackFromScanner: () -> Unit,
    onEnterSelection: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenSort: () -> Unit,
    onRescan: () -> Unit,
    onOpenSettings: () -> Unit
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        navigationIcon = {
            if (uiState.destination == MainDestination.SCANNER) {
                IconButton(
                    onClick = onNavigateBackFromScanner,
                    modifier = Modifier.testTag("top_bar_scanner_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            } else if (uiState.destination == MainDestination.GALLERY && uiState.selectedFolderPath != null && !uiState.isSearchActive) {
                IconButton(
                    onClick = onClearFolder,
                    modifier = Modifier.testTag("top_bar_clear_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
            }
        },
        title = {
            if (uiState.isSearchActive && uiState.destination == MainDestination.GALLERY) {
                SearchPillField(
                    query = uiState.searchQuery,
                    onQueryChange = onSearchChange,
                    onClose = onToggleSearch
                )
            } else if (uiState.destination == MainDestination.GALLERY && uiState.selectedFolderPath != null) {
                Column {
                    Text(
                        text = uiState.selectedFolderPath.substringAfterLast('/'),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${uiState.selectedFolderPath}  •  ${uiState.visiblePhotos.size} items",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ApertureBrandMark(size = 30.dp)
                    Text(
                        text = when (uiState.destination) {
                            MainDestination.GALLERY -> stringResource(R.string.app_name)
                            MainDestination.FOLDERS -> stringResource(R.string.nav_folders)
                            MainDestination.SCANNER -> stringResource(R.string.nav_scanner)
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        },
        actions = {
            if (!uiState.isSearchActive) {
                if (uiState.destination == MainDestination.GALLERY) {
                    if (uiState.visiblePhotos.isNotEmpty()) {
                        IconButton(
                            onClick = onEnterSelection,
                            modifier = Modifier.testTag("top_bar_select_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Checklist,
                                contentDescription = stringResource(R.string.action_select),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleSearch,
                        modifier = Modifier.testTag("top_bar_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSort,
                        modifier = Modifier.testTag("top_bar_sort_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = stringResource(R.string.cd_sort),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    IconButton(
                        onClick = onRescan,
                        modifier = Modifier.testTag("top_bar_rescan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.cd_rescan),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Settings & App Logger trigger button
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("top_bar_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.action_settings),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    )
}

@Composable
private fun SearchPillField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .padding(end = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.action_search),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gallery_search_input")
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.action_clear_search),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun GalleryTabContent(
    uiState: GalleryUiState,
    topContentPadding: Dp,
    onSelectMediaFilter: (MediaFilter) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onPhotoClick: (PhotoItem) -> Unit,
    onPhotoLongClick: (PhotoItem) -> Unit,
    onSharePhoto: (PhotoItem) -> Unit,
    onConnectCameraFolder: () -> Unit,
    onCapturePhoto: () -> Unit,
    onImportPhotos: () -> Unit,
    onImportGooglePhotos: () -> Unit,
    isGooglePhotosInstalled: Boolean,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        if (uiState.visiblePhotos.isEmpty()) {
            ApertureEmptyState(
                hasSearchOrFilter = uiState.searchQuery.isNotBlank() ||
                    uiState.selectedFolderPath != null ||
                    uiState.mediaFilter != MediaFilter.ALL,
                topContentPadding = topContentPadding,
                isGooglePhotosInstalled = isGooglePhotosInstalled,
                onClearFilter = {
                    onSelectFolder(null)
                    onSelectMediaFilter(MediaFilter.ALL)
                },
                onConnectCameraFolder = onConnectCameraFolder,
                onCapturePhoto = onCapturePhoto,
                onImportPhotos = onImportPhotos,
                onImportGooglePhotos = onImportGooglePhotos
            )
        } else {
            GalleryPhotosContent(
                photos = uiState.visiblePhotos,
                folders = uiState.scannedFolders,
                selectedFolderPath = uiState.selectedFolderPath,
                viewMode = GalleryViewMode.GRID_STANDARD,
                gridColumns = uiState.gridColumns,
                sortOrder = uiState.sortOrder,
                isSelectionMode = uiState.isSelectionMode,
                selectedPhotoIds = uiState.selectedPhotoIds,
                topContentPadding = topContentPadding,
                onSelectFolder = onSelectFolder,
                onGridColumnsChange = onGridColumnsChange,
                onPhotoClick = onPhotoClick,
                onPhotoLongClick = onPhotoLongClick,
                onSharePhoto = onSharePhoto,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ApertureEmptyState(
    hasSearchOrFilter: Boolean,
    topContentPadding: Dp,
    isGooglePhotosInstalled: Boolean,
    onClearFilter: () -> Unit,
    onConnectCameraFolder: () -> Unit,
    onCapturePhoto: () -> Unit,
    onImportPhotos: () -> Unit,
    onImportGooglePhotos: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = topContentPadding + 16.dp, bottom = 120.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_camera_gallery_hero_1796348386069),
                    contentDescription = stringResource(R.string.cd_hero_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(18.dp))
                )

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "DCIM/Camera",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (hasSearchOrFilter) {
                        stringResource(R.string.empty_folder_title)
                    } else {
                        "Your photos & videos, organized"
                    },
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (hasSearchOrFilter) {
                        "No photos or videos matched your current filter."
                    } else {
                        stringResource(R.string.scanner_no_root_body)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                if (hasSearchOrFilter) {
                    Button(
                        onClick = onClearFilter,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("empty_clear_filter_button")
                    ) {
                        Text("Show All Camera Media")
                    }
                } else {
                    Button(
                        onClick = onConnectCameraFolder,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("empty_connect_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_connect_camera_folder))
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCapturePhoto,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("empty_capture_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Capture", maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = onImportPhotos,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("empty_import_photos_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Import", maxLines = 1)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onImportGooglePhotos,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("empty_import_google_photos_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudQueue,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (isGooglePhotosInstalled) {
                                    R.string.action_import_google_photos_long
                                } else {
                                    R.string.action_cloud_picker
                                }
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SortOptionsSheet(
    currentSort: SortOrder,
    onSelectSort: (SortOrder) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Text(
            text = stringResource(R.string.sort_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(12.dp))

        SortOrder.entries.forEach { order ->
            val selected = order == currentSort
            Surface(
                onClick = { onSelectSort(order) },
                shape = RoundedCornerShape(50),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    Color.Transparent
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sort_option_${order.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(order.labelRes),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun CaptureMediaSheet(
    onTakePhoto: () -> Unit,
    onRecordVideo: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("capture_media_sheet")
    ) {
        Text(
            text = stringResource(R.string.capture_sheet_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                onClick = onTakePhoto,
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp)
                    .testTag("capture_sheet_photo_button")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.action_take_photo),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }

            Surface(
                onClick = onRecordVideo,
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .height(84.dp)
                    .testTag("capture_sheet_video_button")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.action_record_video),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

private fun destinationIcon(destination: MainDestination, selected: Boolean) = when (destination) {
    MainDestination.GALLERY -> if (selected) Icons.Filled.Photo else Icons.Outlined.Photo
    MainDestination.FOLDERS -> if (selected) Icons.Filled.PhotoLibrary else Icons.Outlined.PhotoLibrary
    MainDestination.SCANNER -> if (selected) Icons.Filled.Radar else Icons.Outlined.Radar
}
