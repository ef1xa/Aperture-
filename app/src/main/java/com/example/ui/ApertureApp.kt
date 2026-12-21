package com.example.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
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
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HdrOn
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.example.data.MediaStorageAccess
import com.example.data.PhotoItem
import com.example.data.PhotoSource
import com.example.data.ScannedFolder
import com.example.data.SmartSearchFacetSummary
import com.example.data.SmartSearchPreset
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
    var showSettingsOverlay by remember { mutableStateOf(false) }
    var showPopularThemesOverlay by remember { mutableStateOf(false) }
    var showDirectThemeStudio by remember { mutableStateOf(false) }
    var showRecycleBinOverlay by remember { mutableStateOf(false) }
    var showDuplicatesOverlay by remember { mutableStateOf(false) }
    var showPrivateFolderOverlay by remember { mutableStateOf(false) }
    var showRootExplorerOverlay by remember { mutableStateOf(false) }
    var showGooglePhotosSyncSheet by remember { mutableStateOf(false) }
    var showSearchDropdown by remember { mutableStateOf(false) }
    var activeViewerPhotoId by remember { mutableStateOf<String?>(null) }
    var viewerUsesAllPhotos by remember { mutableStateOf(false) }
    var editingPhoto by remember { mutableStateOf<PhotoItem?>(null) }
    var photosPendingDeleteConfirm by remember { mutableStateOf<List<PhotoItem>>(emptyList()) }
    var photosPendingVaultConfirm by remember { mutableStateOf<List<PhotoItem>>(emptyList()) }
    var deletePermanentlyInstead by remember { mutableStateOf(false) }
    var showSelectionFileOpsSheet by remember { mutableStateOf(false) }
    var batchTransferMode by remember { mutableStateOf<FolderTransferMode?>(null) }
    var batchTransferPhotos by remember { mutableStateOf<List<PhotoItem>>(emptyList()) }
    var isFolderSelectionMode by remember { mutableStateOf(false) }
    var selectedFolderPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var folderOpsTargets by remember { mutableStateOf<List<ScannedFolder>>(emptyList()) }
    var folderPendingRename by remember { mutableStateOf<ScannedFolder?>(null) }
    var isGalleryChromeVisible by remember { mutableStateOf(true) }
    var topChromeHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    val selectedFoldersList = remember(uiState.scannedFolders, selectedFolderPaths) {
        if (selectedFolderPaths.isEmpty()) emptyList()
        else uiState.scannedFolders.filter { it.path in selectedFolderPaths }
    }
    val selectedFoldersPhotos = remember(uiState.allPhotos, selectedFoldersList) {
        if (selectedFoldersList.isEmpty()) emptyList()
        else {
            val activePaths = selectedFoldersList.mapTo(HashSet()) { it.path }
            uiState.allPhotos.filter { it.folderPath in activePaths }
        }
    }

    LaunchedEffect(uiState.destination) {
        if (uiState.destination != MainDestination.FOLDERS && isFolderSelectionMode) {
            isFolderSelectionMode = false
            selectedFolderPaths = emptySet()
        }
    }

    val forceChromeVisible = uiState.destination != MainDestination.GALLERY ||
        uiState.isSelectionMode ||
        isFolderSelectionMode ||
        uiState.isSearchActive ||
        uiState.hasActiveSmartSearch ||
        uiState.visiblePhotos.isEmpty()
    val showChromeBars = forceChromeVisible || isGalleryChromeVisible

    LaunchedEffect(
        uiState.destination,
        uiState.selectedFolderPath,
        uiState.mediaFilter,
        uiState.isSelectionMode,
        isFolderSelectionMode,
        uiState.isSearchActive,
        uiState.hasActiveSmartSearch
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

    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onStoragePermissionsResult()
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
        storagePermissionLauncher.launch(CameraFolderScanner.requiredStorageScanPermissions())
    }

    val openAppPermissionsSettings = {
        val settingsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        runCatching { context.startActivity(settingsIntent) }
        Unit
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

    val launchStockCamera = {
        val opened = Formatters.openPhoneCameraApp(context)
        if (!opened) {
            viewModel.showBannerMessage("No camera app available on this device")
        }
    }

    val openInInternalViewer: (PhotoItem) -> Unit = { photo ->
        viewerUsesAllPhotos = uiState.visiblePhotos.none { it.id == photo.id }
        activeViewerPhotoId = photo.id
    }

    LaunchedEffect(uiState.statusBannerMessage) {
        val msg = uiState.statusBannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    BackHandler(
        enabled = editingPhoto == null &&
            activeViewerPhotoId == null &&
            !showPrivateFolderOverlay &&
            !showRootExplorerOverlay &&
            !showSettingsOverlay &&
            !showRecycleBinOverlay &&
            !showDuplicatesOverlay &&
            (uiState.isSelectionMode ||
                isFolderSelectionMode ||
                uiState.isSearchActive ||
                uiState.hasActiveSmartSearch ||
                uiState.mediaFilter != MediaFilter.ALL ||
                uiState.selectedFolderPath != null ||
                uiState.destination != MainDestination.GALLERY)
    ) {
        when {
            isFolderSelectionMode -> {
                isFolderSelectionMode = false
                selectedFolderPaths = emptySet()
            }
            uiState.isSelectionMode -> viewModel.clearSelection()
            uiState.isSearchActive || uiState.hasActiveSmartSearch -> viewModel.clearSmartSearch()
            uiState.mediaFilter != MediaFilter.ALL -> viewModel.setMediaFilter(MediaFilter.ALL)
            uiState.selectedFolderPath != null -> viewModel.selectFolder(null)
            uiState.destination != MainDestination.GALLERY -> viewModel.selectDestination(MainDestination.GALLERY)
        }
    }

    val dockDestinations = remember {
        listOf(MainDestination.GALLERY)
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
                            val selected = !showPrivateFolderOverlay &&
                                !showRecycleBinOverlay &&
                                (uiState.destination == dest ||
                                    (dest == MainDestination.GALLERY && uiState.destination == MainDestination.FOLDERS))
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    showPrivateFolderOverlay = false
                                    showRecycleBinOverlay = false
                                    viewModel.selectDestination(dest)
                                },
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
                        NavigationRailItem(
                            selected = showPrivateFolderOverlay,
                            onClick = {
                                showRecycleBinOverlay = false
                                showPrivateFolderOverlay = true
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = stringResource(R.string.action_lock_short)
                                )
                            },
                            label = { Text(stringResource(R.string.action_lock_short)) },
                            colors = NavigationRailItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("nav_rail_lock")
                        )
                        NavigationRailItem(
                            selected = showRecycleBinOverlay,
                            onClick = {
                                showPrivateFolderOverlay = false
                                viewModel.refreshRecycleBin()
                                showRecycleBinOverlay = true
                            },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (uiState.trashedCount > 0) {
                                            Badge {
                                                Text(if (uiState.trashedCount > 99) "99+" else "${uiState.trashedCount}")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = stringResource(R.string.recycle_bin_title)
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.action_bin_short)) },
                            colors = NavigationRailItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.testTag("nav_rail_recycle_bin")
                        )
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
                                    !uiState.isSelectionMode,
                                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                            ) {
                                FloatingActionButton(
                                    onClick = launchStockCamera,
                                    shape = CircleShape,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .navigationBarsPadding()
                                        .testTag("fab_capture_camera")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = stringResource(R.string.action_launch_camera)
                                    )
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
                                        onClearSmartSearch = { viewModel.clearSmartSearch() },
                                        onSelectFolder = { viewModel.selectFolder(it) },
                                        onOpenAllCollections = { viewModel.selectDestination(MainDestination.FOLDERS) },
                                        onReorderFolders = { orderedPaths -> viewModel.reorderCollectionFolders(orderedPaths) },
                                        onResetCollectionsOrder = { viewModel.resetCollectionsOrder() },
                                        onGridColumnsChange = { viewModel.setGridColumns(it) },
                                        onPhotoClick = { photo ->
                                            if (uiState.isSelectionMode) {
                                                viewModel.togglePhotoSelection(photo.id)
                                            } else {
                                                openInInternalViewer(photo)
                                            }
                                        },
                                        onPhotoLongClick = { photo ->
                                            viewModel.enterSelectionMode(photo.id)
                                        },
                                        onSharePhoto = { Formatters.sharePhoto(context, it) },
                                        onConnectCameraFolder = launchScanPhoneStorage,
                                        onCapturePhoto = launchStockCamera,
                                        onImportPhotos = launchPhotoPicker,
                                        onImportGooglePhotos = launchGooglePhotosImport,
                                        isGooglePhotosInstalled = uiState.isGooglePhotosInstalled,
                                        modifier = Modifier.nestedScroll(galleryNestedScrollConnection)
                                    )
                                }

                                MainDestination.FOLDERS -> {
                                    FoldersScreen(
                                        folders = uiState.scannedFolders,
                                        isSelectionMode = isFolderSelectionMode,
                                        selectedFolderPaths = selectedFolderPaths,
                                        onFolderClick = { folder ->
                                            if (isFolderSelectionMode) {
                                                selectedFolderPaths = if (folder.path in selectedFolderPaths) {
                                                    selectedFolderPaths - folder.path
                                                } else {
                                                    selectedFolderPaths + folder.path
                                                }
                                            } else {
                                                viewModel.selectFolder(folder.path, switchToGallery = true)
                                            }
                                        },
                                        onFolderLongClick = { folder ->
                                            isFolderSelectionMode = true
                                            selectedFolderPaths = selectedFolderPaths + folder.path
                                        },
                                        onOpenFolderOptions = { folder ->
                                            folderOpsTargets = listOf(folder)
                                        },
                                        onConnectCameraFolder = launchScanPhoneStorage,
                                        isRootActive = uiState.isRootActive,
                                        onOpenRootExplorer = { showRootExplorerOverlay = true },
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
                                    val singleSelectedImage = uiState.selectedPhotos
                                        .singleOrNull()
                                        ?.takeIf { !it.isVideo }
                                    val printableSelectedCount = uiState.selectedPhotos.count { !it.isVideo }
                                    SelectionTopBar(
                                        selectedCount = uiState.selectedPhotoIds.size,
                                        totalCount = uiState.visiblePhotos.size,
                                        totalLibraryCount = uiState.allPhotos.size,
                                        isFolderSelectionBar = false,
                                        singleSelectedImage = singleSelectedImage,
                                        printablePhotoCount = printableSelectedCount,
                                        onClearSelection = { viewModel.clearSelection() },
                                        onToggleSelectAll = { viewModel.toggleSelectAllVisible() },
                                        onSelectAllAcrossApp = if (uiState.allPhotos.size > uiState.visiblePhotos.size) {
                                            { viewModel.selectAllPhotosAcrossApp() }
                                        } else {
                                            null
                                        },
                                        onCopySelected = {
                                            if (uiState.selectedPhotos.isNotEmpty()) {
                                                batchTransferPhotos = uiState.selectedPhotos
                                                batchTransferMode = FolderTransferMode.COPY
                                            }
                                        },
                                        onMoveSelected = {
                                            if (uiState.selectedPhotos.isNotEmpty()) {
                                                batchTransferPhotos = uiState.selectedPhotos
                                                batchTransferMode = FolderTransferMode.MOVE
                                            }
                                        },
                                        onLockSelected = {
                                            if (uiState.selectedPhotos.isNotEmpty()) {
                                                photosPendingVaultConfirm = uiState.selectedPhotos
                                            }
                                        },
                                        onExportGooglePhotos = {
                                            if (uiState.selectedPhotos.isNotEmpty()) {
                                                viewModel.requestGooglePhotosExport(uiState.selectedPhotos)
                                            }
                                        },
                                        onPrintSelected = {
                                            if (printableSelectedCount > 0) {
                                                PhotoPrintHelper.printPhotos(context, uiState.selectedPhotos)
                                            }
                                        },
                                        onSetWallpaperSingle = { photo ->
                                            Formatters.setAsWallpaper(context, photo)
                                        },
                                        onSetContactAvatarSingle = { photo ->
                                            Formatters.setAsContactAvatar(context, photo)
                                        },
                                        onShareSelected = {
                                            Formatters.sharePhotos(context, uiState.selectedPhotos)
                                        },
                                        onDeleteSelected = {
                                            if (uiState.selectedPhotos.isNotEmpty()) {
                                                deletePermanentlyInstead = false
                                                photosPendingDeleteConfirm = uiState.selectedPhotos
                                            }
                                        },
                                        onDeletePermanentlySelected = {
                                            if (uiState.selectedPhotos.isNotEmpty()) {
                                                deletePermanentlyInstead = true
                                                photosPendingDeleteConfirm = uiState.selectedPhotos
                                            }
                                        }
                                    )
                                } else if (isFolderSelectionMode && uiState.destination == MainDestination.FOLDERS) {
                                    val printableFolderPhotoCount = selectedFoldersPhotos.count { !it.isVideo }
                                    SelectionTopBar(
                                        selectedCount = selectedFoldersList.size,
                                        totalCount = uiState.scannedFolders.size,
                                        totalLibraryCount = uiState.allPhotos.size,
                                        isFolderSelectionBar = true,
                                        singleSelectedImage = null,
                                        printablePhotoCount = printableFolderPhotoCount,
                                        onClearSelection = {
                                            isFolderSelectionMode = false
                                            selectedFolderPaths = emptySet()
                                        },
                                        onToggleSelectAll = {
                                            val allPaths = uiState.scannedFolders.mapTo(LinkedHashSet()) { it.path }
                                            val allSelected = allPaths.isNotEmpty() && allPaths.all { it in selectedFolderPaths }
                                            selectedFolderPaths = if (allSelected) emptySet() else allPaths
                                        },
                                        onSelectAllAcrossApp = if (uiState.allPhotos.isNotEmpty()) {
                                            {
                                                isFolderSelectionMode = false
                                                selectedFolderPaths = emptySet()
                                                viewModel.selectAllPhotosAcrossApp()
                                            }
                                        } else {
                                            null
                                        },
                                        onCopySelected = {
                                            if (selectedFoldersPhotos.isNotEmpty()) {
                                                isFolderSelectionMode = false
                                                selectedFolderPaths = emptySet()
                                                batchTransferPhotos = selectedFoldersPhotos
                                                batchTransferMode = FolderTransferMode.COPY
                                            }
                                        },
                                        onMoveSelected = {
                                            if (selectedFoldersPhotos.isNotEmpty()) {
                                                isFolderSelectionMode = false
                                                selectedFolderPaths = emptySet()
                                                batchTransferPhotos = selectedFoldersPhotos
                                                batchTransferMode = FolderTransferMode.MOVE
                                            }
                                        },
                                        onLockSelected = {
                                            if (selectedFoldersPhotos.isNotEmpty()) {
                                                isFolderSelectionMode = false
                                                selectedFolderPaths = emptySet()
                                                photosPendingVaultConfirm = selectedFoldersPhotos
                                            }
                                        },
                                        onExportGooglePhotos = {
                                            if (selectedFoldersPhotos.isNotEmpty()) {
                                                isFolderSelectionMode = false
                                                selectedFolderPaths = emptySet()
                                                viewModel.requestGooglePhotosExport(selectedFoldersPhotos)
                                            }
                                        },
                                        onPrintSelected = {
                                            if (printableFolderPhotoCount > 0) {
                                                PhotoPrintHelper.printPhotos(context, selectedFoldersPhotos)
                                            }
                                        },
                                        onSetWallpaperSingle = {},
                                        onSetContactAvatarSingle = {},
                                        onShareSelected = {
                                            if (selectedFoldersPhotos.isNotEmpty()) {
                                                Formatters.sharePhotos(context, selectedFoldersPhotos)
                                            }
                                        },
                                        onDeleteSelected = {
                                            if (selectedFoldersPhotos.isNotEmpty()) {
                                                isFolderSelectionMode = false
                                                selectedFolderPaths = emptySet()
                                                deletePermanentlyInstead = false
                                                photosPendingDeleteConfirm = selectedFoldersPhotos
                                            }
                                        },
                                        onDeletePermanentlySelected = {
                                            if (selectedFoldersPhotos.isNotEmpty()) {
                                                isFolderSelectionMode = false
                                                selectedFolderPaths = emptySet()
                                                deletePermanentlyInstead = true
                                                photosPendingDeleteConfirm = selectedFoldersPhotos
                                            }
                                        }
                                    )
                                } else {
                                    ApertureTopBar(
                                        uiState = uiState,
                                        showSearchDropdown = showSearchDropdown,
                                        onOpenSearchDropdown = { showSearchDropdown = true },
                                        onDismissSearchDropdown = { showSearchDropdown = false },
                                        onStartKeywordSearch = {
                                            showSearchDropdown = false
                                            viewModel.selectDestination(MainDestination.GALLERY)
                                            viewModel.setSearchActive(true)
                                        },
                                        onSelectSmartPreset = { preset ->
                                            showSearchDropdown = false
                                            viewModel.setSmartSearchPreset(preset)
                                        },
                                        onSelectSmartCamera = { camera ->
                                            showSearchDropdown = false
                                            viewModel.setSmartSearchCamera(camera)
                                        },
                                        onSelectSmartLocation = { location ->
                                            showSearchDropdown = false
                                            viewModel.setSmartSearchLocation(location)
                                        },
                                        onClearSmartSearch = {
                                            showSearchDropdown = false
                                            viewModel.clearSmartSearch()
                                        },
                                        onBackToPhotos = { viewModel.selectDestination(MainDestination.GALLERY) },
                                        onClearFolder = { viewModel.selectFolder(null) },
                                        onEnterSelection = {
                                            if (uiState.destination == MainDestination.FOLDERS) {
                                                isFolderSelectionMode = true
                                            } else {
                                                viewModel.enterSelectionMode()
                                            }
                                        },
                                        onSelectAllHere = {
                                            if (uiState.destination == MainDestination.FOLDERS) {
                                                isFolderSelectionMode = true
                                                selectedFolderPaths = uiState.scannedFolders.mapTo(LinkedHashSet()) { it.path }
                                            } else {
                                                viewModel.toggleSelectAllVisible()
                                            }
                                        },
                                        onSelectAllAcrossApp = {
                                            isFolderSelectionMode = false
                                            selectedFolderPaths = emptySet()
                                            viewModel.selectAllPhotosAcrossApp()
                                        },
                                        onToggleSearch = { viewModel.setSearchActive(!uiState.isSearchActive) },
                                        onSearchChange = { viewModel.updateSearchQuery(it) },
                                        onOpenSort = { showSortSheet = true },
                                        onRescan = { viewModel.triggerRescan() },
                                        onOpenSettings = { showSettingsOverlay = true }
                                    )
                                }

                                AnimatedVisibility(
                                    visible = uiState.hasActiveSmartSearch &&
                                        uiState.destination == MainDestination.GALLERY &&
                                        !uiState.isSelectionMode
                                ) {
                                    ActiveSmartSearchBar(
                                        uiState = uiState,
                                        onOpenFilters = { showSearchDropdown = true },
                                        onClearPreset = { viewModel.setSmartSearchPreset(SmartSearchPreset.ALL) },
                                        onClearCamera = { viewModel.setSmartSearchCamera(null) },
                                        onClearLocation = { viewModel.setSmartSearchLocation(null) },
                                        onClearQuery = { viewModel.updateSearchQuery("") },
                                        onClearAll = { viewModel.clearSmartSearch() }
                                    )
                                }

                                AnimatedVisibility(
                                    visible = uiState.scanProgress.isScanning ||
                                        uiState.isAnalyzingExport ||
                                        uiState.isAnalyzingImport ||
                                        uiState.googlePhotosSyncSummary.isSyncing ||
                                        uiState.isTrashActionRunning ||
                                        uiState.isVaultActionRunning ||
                                        uiState.isGeneratingSamplePhotos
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
                    if (!useNavigationRail) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showChromeBars,
                            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        ) {
                            val dockInSelectionMode = (uiState.isSelectionMode && uiState.destination == MainDestination.GALLERY) ||
                                (isFolderSelectionMode && uiState.destination == MainDestination.FOLDERS)
                            val dockSelectionCount = if (uiState.destination == MainDestination.FOLDERS) {
                                selectedFoldersList.size
                            } else {
                                uiState.selectedPhotoIds.size
                            }
                            val dockSelectionEnabled = if (uiState.destination == MainDestination.FOLDERS) {
                                selectedFoldersPhotos.isNotEmpty()
                            } else {
                                uiState.selectedPhotoIds.isNotEmpty()
                            }
                            val dockPrintablePhotoCount = if (uiState.destination == MainDestination.FOLDERS) {
                                selectedFoldersPhotos.count { !it.isVideo }
                            } else {
                                uiState.selectedPhotos.count { !it.isVideo }
                            }
                            FloatingBottomDockContainer(
                                uiState = uiState,
                                dockDestinations = dockDestinations,
                                isPrivateVaultOpen = showPrivateFolderOverlay,
                                isRecycleBinOpen = showRecycleBinOverlay,
                                inSelectionMode = dockInSelectionMode,
                                selectionCount = dockSelectionCount,
                                selectionEnabled = dockSelectionEnabled,
                                printablePhotoCount = dockPrintablePhotoCount,
                                onSelectDestination = {
                                    showPrivateFolderOverlay = false
                                    showRecycleBinOverlay = false
                                    viewModel.selectDestination(it)
                                },
                                onOpenPrivateVault = {
                                    showRecycleBinOverlay = false
                                    showPrivateFolderOverlay = true
                                },
                                onOpenRecycleBin = {
                                    showPrivateFolderOverlay = false
                                    viewModel.refreshRecycleBin()
                                    showRecycleBinOverlay = true
                                },
                                onLaunchCamera = launchStockCamera,
                                onOpenFileOps = {
                                    if (uiState.destination == MainDestination.FOLDERS) {
                                        if (selectedFoldersList.isNotEmpty()) {
                                            folderOpsTargets = selectedFoldersList
                                        }
                                    } else if (uiState.selectedPhotos.isNotEmpty()) {
                                        showSelectionFileOpsSheet = true
                                    }
                                },
                                onPrintSelected = {
                                    if (uiState.destination == MainDestination.FOLDERS) {
                                        if (selectedFoldersPhotos.isNotEmpty()) {
                                            PhotoPrintHelper.printPhotos(context, selectedFoldersPhotos)
                                        }
                                    } else if (uiState.selectedPhotos.isNotEmpty()) {
                                        PhotoPrintHelper.printPhotos(context, uiState.selectedPhotos)
                                    }
                                },
                                onShareSelected = {
                                    if (uiState.destination == MainDestination.FOLDERS) {
                                        if (selectedFoldersPhotos.isNotEmpty()) {
                                            Formatters.sharePhotos(context, selectedFoldersPhotos)
                                        }
                                    } else {
                                        Formatters.sharePhotos(context, uiState.selectedPhotos)
                                    }
                                },
                                onDeleteSelected = {
                                    if (uiState.destination == MainDestination.FOLDERS) {
                                        if (selectedFoldersPhotos.isNotEmpty()) {
                                            isFolderSelectionMode = false
                                            selectedFolderPaths = emptySet()
                                            deletePermanentlyInstead = false
                                            photosPendingDeleteConfirm = selectedFoldersPhotos
                                        }
                                    } else if (uiState.selectedPhotos.isNotEmpty()) {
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
                onDismissGroup = { groupId ->
                    viewModel.dismissDuplicateGroup(groupId)
                },
                onCleanAllBestQuality = { permanently ->
                    viewModel.cleanAllLowerQualityDuplicates(permanently)
                },
                onOpenPhoto = { photoId ->
                    val target = uiState.allPhotos.firstOrNull { it.id == photoId }
                    if (target != null) {
                        openInInternalViewer(target)
                    }
                },
                onClose = { showDuplicatesOverlay = false }
            )
        }

        if (showPrivateFolderOverlay) {
            PrivateFolderOverlay(
                vaultItems = uiState.vaultItems,
                isUnlocked = uiState.isVaultUnlocked,
                hasCustomPin = uiState.hasCustomVaultPin,
                isActionRunning = uiState.isVaultActionRunning,
                onUnlockSuccess = { viewModel.unlockPrivateVaultSession() },
                onVerifyPin = { pin -> viewModel.verifyAndUnlockVaultPin(pin) },
                onSetPin = { pin -> viewModel.saveVaultPin(pin) },
                onRemovePin = { viewModel.removeCustomVaultPin() },
                onImportPickerUris = { uris -> viewModel.importPickerUrisToVault(uris) },
                onRestoreToGallery = { items -> viewModel.restoreFromVault(items) },
                onDeleteForever = { items -> viewModel.deleteForeverFromVault(items) },
                onLoadDetails = { photo -> viewModel.loadPhotoDetails(photo) },
                onLockAndClose = {
                    viewModel.lockPrivateVault()
                    showPrivateFolderOverlay = false
                }
            )
        }

        if (showSettingsOverlay) {
            SettingsAndLoggerOverlay(
                darkTheme = uiState.darkTheme,
                themeConfig = uiState.themeConfig,
                includeSubfolders = uiState.includeSubfolders,
                smartQualityFilter = uiState.smartQualityFilter,
                filteredLowQualityCount = uiState.filteredLowQualityCount,
                photoCount = uiState.photoOnlyCount,
                videoCount = uiState.videoCount,
                foldersCount = uiState.scannedFolders.size,
                totalSizeBytes = uiState.totalSizeBytes,
                hasPhoneStorageConnected = uiState.hasPhoneStorageConnected,
                hasDefaultCameraConnected = uiState.hasDefaultCameraConnected,
                mediaStorageAccess = uiState.mediaStorageAccess,
                scanProgress = uiState.scanProgress,
                connectedRoots = uiState.connectedRoots,
                loggerConfig = uiState.loggerConfig,
                isGooglePhotosInstalled = uiState.isGooglePhotosInstalled,
                googlePhotosCount = uiState.googlePhotosCount,
                trashedCount = uiState.trashedCount,
                vaultCount = uiState.vaultCount,
                duplicateExtraCount = uiState.duplicateExtraCount,
                googlePhotosSyncSummary = uiState.googlePhotosSyncSummary,
                keepHigherQualityOnGooglePhotos = uiState.keepHigherQualityOnGooglePhotos,
                skipDuplicatesOnGooglePhotos = uiState.skipDuplicatesOnGooglePhotos,
                autoSyncGooglePhotosCheck = uiState.autoSyncGooglePhotosCheck,
                syncStorageRetention = uiState.syncStorageRetention,
                onToggleDarkTheme = { viewModel.toggleDarkTheme() },
                onUpdateThemeConfig = { viewModel.updateThemeConfig(it) },
                onResetThemeConfig = { viewModel.resetThemeConfig() },
                onOpenPopularThemes = {
                    showSettingsOverlay = false
                    showPopularThemesOverlay = true
                },
                onToggleIncludeSubfolders = { viewModel.toggleIncludeSubfolders(it) },
                onToggleSmartQualityFilter = { viewModel.toggleSmartQualityFilter(it) },
                onToggleKeepHigherQuality = { viewModel.setKeepHigherQualityOnGooglePhotos(it) },
                onToggleSkipDuplicates = { viewModel.setSkipDuplicatesOnGooglePhotos(it) },
                onToggleAutoSyncCheck = { viewModel.setAutoSyncGooglePhotosCheck(it) },
                onSelectSyncStorageRetention = { viewModel.setSyncStorageRetention(it) },
                onUpdateLoggerConfig = { viewModel.updateLoggerConfig(it) },
                onClearLogs = { viewModel.clearAppLogs() },
                onEmitTestLog = { viewModel.emitDiagnosticTestLog() },
                onScanPhoneStorage = launchScanPhoneStorage,
                onOpenAppPermissions = openAppPermissionsSettings,
                onConnectCameraFolder = launchConnectCameraFolder,
                onAddCustomFolder = launchAddCustomFolder,
                onImportPhotos = {
                    showSettingsOverlay = false
                    launchPhotoPicker()
                },
                onRescan = { viewModel.triggerRescan() },
                onDisconnectRoot = { viewModel.disconnectTreeFolder(it) },
                onOpenGooglePhotosSync = {
                    showSettingsOverlay = false
                    showGooglePhotosSyncSheet = true
                },
                onOpenPrivateVault = {
                    showSettingsOverlay = false
                    showPrivateFolderOverlay = true
                },
                onOpenDuplicateCheck = {
                    showSettingsOverlay = false
                    showDuplicatesOverlay = true
                },
                onOpenRecycleBin = {
                    showSettingsOverlay = false
                    showRecycleBinOverlay = true
                },
                onImportGooglePhotos = {
                    showSettingsOverlay = false
                    launchGooglePhotosImport()
                },
                onExportToGooglePhotos = {
                    showSettingsOverlay = false
                    viewModel.requestBackupPendingToGooglePhotos()
                },
                isGeneratingSamplePhotos = uiState.isGeneratingSamplePhotos,
                onGenerateSamplePhotos = {
                    showSettingsOverlay = false
                    viewModel.generateSamplePhotos(20)
                },
                rootFileManagerEnabled = uiState.rootFileManagerEnabled,
                rootStatus = uiState.rootStatus,
                onToggleRootFileManager = { viewModel.setRootFileManagerEnabled(it) },
                onTestRootAccess = { viewModel.checkRootAccess(showBanner = true) },
                onOpenRootExplorer = {
                    showSettingsOverlay = false
                    showRootExplorerOverlay = true
                },
                onOpenCloudMediaSettings = launchCloudMediaSettings,
                onClose = { showSettingsOverlay = false }
            )
        }

        if (showRootExplorerOverlay) {
            RootFileExplorerOverlay(
                rootStatus = uiState.rootStatus,
                onCheckRootAccess = { viewModel.checkRootAccess(showBanner = true) },
                onListDirectory = { path -> viewModel.listRootDirectory(path) },
                onCreateDirectory = { parent, name -> viewModel.createRootDirectory(parent, name) },
                onRenameEntry = { src, name -> viewModel.renameRootEntry(src, name) },
                onCopyEntry = { src, destDir -> viewModel.copyRootEntry(src, destDir) },
                onMoveEntry = { src, destDir -> viewModel.moveRootEntry(src, destDir) },
                onDeleteEntry = { target -> viewModel.deleteRootEntry(target) },
                onChmodEntry = { target, octal -> viewModel.chmodRootEntry(target, octal) },
                onReadDetails = { target -> viewModel.readRootEntryDetails(target) },
                onClose = { showRootExplorerOverlay = false }
            )
        }

        if (showPopularThemesOverlay) {
            val previewSamples = remember(uiState.allPhotos) {
                uiState.allPhotos.filter { !it.isVideo }.take(9)
            }
            PopularThemesPreviewOverlay(
                currentThemeConfig = uiState.themeConfig,
                samplePhotos = previewSamples,
                onApplyTheme = { config ->
                    viewModel.updateThemeConfig(config.copy(fontScale = uiState.themeConfig.fontScale))
                },
                onOpenThemeStudio = {
                    showPopularThemesOverlay = false
                    showDirectThemeStudio = true
                },
                onClose = { showPopularThemesOverlay = false }
            )
        }

        if (showDirectThemeStudio) {
            ThemeCustomizerOverlay(
                themeConfig = uiState.themeConfig,
                onUpdateThemeConfig = { viewModel.updateThemeConfig(it) },
                onResetThemeConfig = { viewModel.resetThemeConfig() },
                onClose = { showDirectThemeStudio = false }
            )
        }

        val viewerPhotoId = activeViewerPhotoId
        if (viewerPhotoId != null) {
            val viewerPhotos = remember(uiState.visiblePhotos, uiState.allPhotos, viewerUsesAllPhotos) {
                if (viewerUsesAllPhotos) uiState.allPhotos else uiState.visiblePhotos
            }
            val availableFolderPaths = remember(uiState.scannedFolders) {
                uiState.scannedFolders
                    .map { it.path }
                    .filter { it.isNotBlank() && !it.equals("All Camera", ignoreCase = true) }
                    .distinct()
            }
            PhotoViewerOverlay(
                photos = viewerPhotos,
                initialPhotoId = viewerPhotoId,
                availableFolderPaths = availableFolderPaths,
                onCopyPhotoToFolder = { photo, destination ->
                    viewModel.copyPhotoToFolder(photo, destination)
                },
                onMovePhotoToFolder = { photo, destination ->
                    viewModel.movePhotoToFolder(photo, destination)
                },
                onEditPhoto = { photo ->
                    editingPhoto = photo
                },
                onMoveToVault = { photo ->
                    photosPendingVaultConfirm = listOf(photo)
                },
                onSharePhoto = { photo ->
                    Formatters.sharePhoto(context, photo)
                },
                onDeletePhoto = { photo ->
                    deletePermanentlyInstead = false
                    photosPendingDeleteConfirm = listOf(photo)
                },
                onLoadDetails = { photo ->
                    viewModel.loadPhotoDetails(photo)
                },
                onClose = { activeViewerPhotoId = null }
            )
        }

        val currentEditingPhoto = editingPhoto
        if (currentEditingPhoto != null) {
            PhotoEditorOverlay(
                photo = currentEditingPhoto,
                onSave = { recipe, onFinished ->
                    viewModel.saveEditedPhoto(currentEditingPhoto, recipe) { savedUri ->
                        if (savedUri != null) {
                            activeViewerPhotoId = savedUri.toString()
                        }
                        onFinished(savedUri)
                    }
                },
                onDismiss = {
                    editingPhoto = null
                }
            )
        }
    }

    if (showSelectionFileOpsSheet && uiState.selectedPhotos.isNotEmpty()) {
        val selectedList = uiState.selectedPhotos
        val singleImage = selectedList.singleOrNull()?.takeIf { !it.isVideo }
        val printableCount = selectedList.count { !it.isVideo }
        ModalBottomSheet(
            onDismissRequest = { showSelectionFileOpsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            SelectionFileOperationsSheet(
                selectedPhotos = selectedList,
                singleImage = singleImage,
                printablePhotoCount = printableCount,
                onCopyTo = {
                    showSelectionFileOpsSheet = false
                    batchTransferPhotos = selectedList
                    batchTransferMode = FolderTransferMode.COPY
                },
                onMoveTo = {
                    showSelectionFileOpsSheet = false
                    batchTransferPhotos = selectedList
                    batchTransferMode = FolderTransferMode.MOVE
                },
                onLockSelected = {
                    showSelectionFileOpsSheet = false
                    photosPendingVaultConfirm = selectedList
                },
                onExportGooglePhotos = {
                    showSelectionFileOpsSheet = false
                    viewModel.requestGooglePhotosExport(selectedList)
                },
                onPrintSelected = {
                    showSelectionFileOpsSheet = false
                    PhotoPrintHelper.printPhotos(context, selectedList)
                },
                onSetWallpaperSingle = { photo ->
                    showSelectionFileOpsSheet = false
                    Formatters.setAsWallpaper(context, photo)
                },
                onSetContactAvatarSingle = { photo ->
                    showSelectionFileOpsSheet = false
                    Formatters.setAsContactAvatar(context, photo)
                },
                onDeletePermanently = {
                    showSelectionFileOpsSheet = false
                    deletePermanentlyInstead = true
                    photosPendingDeleteConfirm = selectedList
                },
                isRootActive = uiState.isRootActive
            )
        }
    }

    if (folderOpsTargets.isNotEmpty()) {
        val targetPaths = remember(folderOpsTargets) { folderOpsTargets.mapTo(HashSet()) { it.path } }
        val targetPhotos = remember(uiState.allPhotos, targetPaths) {
            uiState.allPhotos.filter { it.folderPath in targetPaths }
        }
        val totalVideos = remember(targetPhotos) { targetPhotos.count { it.isVideo } }
        val printableFolderPhotos = (targetPhotos.size - totalVideos).coerceAtLeast(0)
        val totalBytes = remember(targetPhotos) { targetPhotos.sumOf { it.sizeBytes.coerceAtLeast(0L) } }
        ModalBottomSheet(
            onDismissRequest = { folderOpsTargets = emptyList() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            FolderFileOperationsSheet(
                targetFolders = folderOpsTargets,
                totalItemCount = targetPhotos.size,
                totalVideoCount = totalVideos,
                printablePhotoCount = printableFolderPhotos,
                totalSizeBytes = totalBytes,
                onCopyTo = {
                    folderOpsTargets = emptyList()
                    isFolderSelectionMode = false
                    selectedFolderPaths = emptySet()
                    if (targetPhotos.isNotEmpty()) {
                        batchTransferPhotos = targetPhotos
                        batchTransferMode = FolderTransferMode.COPY
                    }
                },
                onMoveTo = {
                    folderOpsTargets = emptyList()
                    isFolderSelectionMode = false
                    selectedFolderPaths = emptySet()
                    if (targetPhotos.isNotEmpty()) {
                        batchTransferPhotos = targetPhotos
                        batchTransferMode = FolderTransferMode.MOVE
                    }
                },
                onRenameSingle = { folder ->
                    folderOpsTargets = emptyList()
                    isFolderSelectionMode = false
                    selectedFolderPaths = emptySet()
                    folderPendingRename = folder
                },
                onSelectItemsInSingle = { folder ->
                    folderOpsTargets = emptyList()
                    isFolderSelectionMode = false
                    selectedFolderPaths = emptySet()
                    viewModel.openFolderAndSelectAll(folder.path)
                },
                onPrintPhotos = {
                    folderOpsTargets = emptyList()
                    if (printableFolderPhotos > 0) {
                        PhotoPrintHelper.printPhotos(context, targetPhotos)
                    }
                },
                onShareAll = {
                    folderOpsTargets = emptyList()
                    if (targetPhotos.isNotEmpty()) {
                        Formatters.sharePhotos(context, targetPhotos)
                    }
                },
                onLockAll = {
                    folderOpsTargets = emptyList()
                    isFolderSelectionMode = false
                    selectedFolderPaths = emptySet()
                    if (targetPhotos.isNotEmpty()) {
                        photosPendingVaultConfirm = targetPhotos
                    }
                },
                onExportGooglePhotos = {
                    folderOpsTargets = emptyList()
                    isFolderSelectionMode = false
                    selectedFolderPaths = emptySet()
                    if (targetPhotos.isNotEmpty()) {
                        viewModel.requestGooglePhotosExport(targetPhotos)
                    }
                },
                onMoveToBin = {
                    folderOpsTargets = emptyList()
                    isFolderSelectionMode = false
                    selectedFolderPaths = emptySet()
                    if (targetPhotos.isNotEmpty()) {
                        deletePermanentlyInstead = false
                        photosPendingDeleteConfirm = targetPhotos
                    }
                },
                onDeletePermanently = {
                    folderOpsTargets = emptyList()
                    isFolderSelectionMode = false
                    selectedFolderPaths = emptySet()
                    if (targetPhotos.isNotEmpty()) {
                        deletePermanentlyInstead = true
                        photosPendingDeleteConfirm = targetPhotos
                    }
                },
                isRootActive = uiState.isRootActive
            )
        }
    }

    val renameTarget = folderPendingRename
    if (renameTarget != null) {
        RenameFolderDialog(
            folder = renameTarget,
            onDismiss = { folderPendingRename = null },
            onConfirmRename = { newName ->
                folderPendingRename = null
                viewModel.renameFolder(renameTarget, newName)
            }
        )
    }

    val activeBatchTransferMode = batchTransferMode
    val activeBatchPhotos = batchTransferPhotos
    if (activeBatchTransferMode != null && activeBatchPhotos.isNotEmpty()) {
        val availableFolderPaths = remember(uiState.scannedFolders) {
            uiState.scannedFolders
                .map { it.path }
                .filter { it.isNotBlank() && !it.equals("All Camera", ignoreCase = true) }
                .distinct()
        }
        val subtitle = if (activeBatchPhotos.size == 1) {
            activeBatchPhotos.first().displayName
        } else {
            "${activeBatchPhotos.size} items selected"
        }
        ModalBottomSheet(
            onDismissRequest = {
                batchTransferMode = null
                batchTransferPhotos = emptyList()
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            DestinationFolderPickerSheet(
                mode = activeBatchTransferMode,
                photo = activeBatchPhotos.first(),
                availableFolderPaths = availableFolderPaths,
                subtitleOverride = subtitle,
                isBatchSelection = activeBatchPhotos.size > 1,
                hasAnyVideo = activeBatchPhotos.any { it.isVideo },
                onSelectFolder = { destination ->
                    val modeToRun = activeBatchTransferMode
                    val itemsToRun = activeBatchPhotos
                    batchTransferMode = null
                    batchTransferPhotos = emptyList()
                    when (modeToRun) {
                        FolderTransferMode.COPY -> viewModel.copyPhotosToFolder(itemsToRun, destination)
                        FolderTransferMode.MOVE -> viewModel.movePhotosToFolder(itemsToRun, destination)
                    }
                }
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
                syncStorageRetention = uiState.syncStorageRetention,
                duplicateGroups = uiState.duplicateGroups,
                hasScannedDuplicates = uiState.hasScannedDuplicates,
                onSelectSyncStorageRetention = { viewModel.setSyncStorageRetention(it) },
                onApplySyncStorageRetention = { retention, permanently ->
                    viewModel.applySyncStorageRetention(retention, permanently)
                },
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
                onOpenSettings = {
                    showGooglePhotosSyncSheet = false
                    showSettingsOverlay = true
                },
                onReviewDuplicates = {
                    showGooglePhotosSyncSheet = false
                    showDuplicatesOverlay = true
                },
                onCleanDuplicateGroup = { groupId, keepIds, permanently ->
                    viewModel.cleanDuplicateGroup(groupId, keepIds, permanently)
                },
                onDismissDuplicateGroup = { groupId ->
                    viewModel.dismissDuplicateGroup(groupId)
                },
                onOpenPhoto = { photoId ->
                    val target = uiState.allPhotos.firstOrNull { it.id == photoId }
                    if (target != null) {
                        showGooglePhotosSyncSheet = false
                        openInInternalViewer(target)
                    }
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

    if (photosPendingVaultConfirm.isNotEmpty()) {
        val toLock = photosPendingVaultConfirm
        AlertDialog(
            onDismissRequest = { photosPendingVaultConfirm = emptyList() },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(text = stringResource(R.string.vault_move_dialog_title, toLock.size))
            },
            text = {
                Text(
                    text = stringResource(R.string.vault_move_dialog_body),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        photosPendingVaultConfirm = emptyList()
                        if (toLock.any { it.id == activeViewerPhotoId }) {
                            activeViewerPhotoId = null
                        }
                        viewModel.moveToPrivateVault(toLock)
                    },
                    modifier = Modifier.testTag("confirm_move_to_vault_button")
                ) {
                    Text(stringResource(R.string.action_move_to_vault))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { photosPendingVaultConfirm = emptyList() },
                    modifier = Modifier.testTag("cancel_move_to_vault_button")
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
    isPrivateVaultOpen: Boolean,
    isRecycleBinOpen: Boolean,
    inSelectionMode: Boolean,
    selectionCount: Int,
    selectionEnabled: Boolean,
    printablePhotoCount: Int,
    onSelectDestination: (MainDestination) -> Unit,
    onOpenPrivateVault: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onLaunchCamera: () -> Unit,
    onOpenFileOps: () -> Unit,
    onPrintSelected: () -> Unit,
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
                    targetState = inSelectionMode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "wideDockTransition"
                ) { activeSelectionMode ->
                    if (activeSelectionMode) {
                        val hasSelected = selectionEnabled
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
                                    text = "$selectionCount",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }

                            Surface(
                                onClick = onOpenFileOps,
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
                                    .testTag("dock_file_ops_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                                        contentDescription = stringResource(R.string.action_file_operations),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.action_files_short),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                onClick = onPrintSelected,
                                enabled = printablePhotoCount > 0,
                                shape = CircleShape,
                                color = if (printablePhotoCount > 0) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (printablePhotoCount > 0) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("dock_print_selected_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Print,
                                        contentDescription = if (printablePhotoCount > 1) {
                                            stringResource(R.string.action_print_photos, printablePhotoCount)
                                        } else {
                                            stringResource(R.string.action_print)
                                        },
                                        modifier = Modifier.size(20.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                dockDestinations.forEach { dest ->
                                    val selected = !isPrivateVaultOpen &&
                                        !isRecycleBinOpen &&
                                        (uiState.destination == dest ||
                                            (dest == MainDestination.GALLERY && uiState.destination == MainDestination.FOLDERS))
                                    val tabWeight = when (dest) {
                                        MainDestination.GALLERY -> 1.08f
                                        MainDestination.FOLDERS -> 1.0f
                                    }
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
                                            .weight(tabWeight)
                                            .height(48.dp)
                                            .testTag("nav_tab_${dest.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = destinationIcon(dest, selected),
                                                contentDescription = stringResource(dest.labelRes),
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = onOpenPrivateVault,
                                    shape = RoundedCornerShape(24.dp),
                                    color = if (isPrivateVaultOpen) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (isPrivateVaultOpen) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier
                                        .weight(0.92f)
                                        .height(48.dp)
                                        .testTag("nav_tab_lock")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = stringResource(R.string.action_lock_short),
                                            tint = if (isPrivateVaultOpen) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.action_lock_short),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    onClick = onOpenRecycleBin,
                                    shape = RoundedCornerShape(24.dp),
                                    color = if (isRecycleBinOpen) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (isRecycleBinOpen) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier
                                        .weight(0.96f)
                                        .height(48.dp)
                                        .testTag("nav_tab_recycle_bin")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (uiState.trashedCount > 0) {
                                                    Badge {
                                                        Text(
                                                            if (uiState.trashedCount > 99) "99+" else "${uiState.trashedCount}"
                                                        )
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = stringResource(R.string.recycle_bin_title),
                                                tint = if (isRecycleBinOpen) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.error
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.action_bin_short),
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = onLaunchCamera,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("fab_capture_camera")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.CameraAlt,
                                        contentDescription = stringResource(R.string.action_launch_camera),
                                        modifier = Modifier.size(22.dp)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    totalCount: Int,
    totalLibraryCount: Int = totalCount,
    isFolderSelectionBar: Boolean = false,
    singleSelectedImage: PhotoItem?,
    printablePhotoCount: Int,
    onClearSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onSelectAllAcrossApp: (() -> Unit)? = null,
    onCopySelected: () -> Unit,
    onMoveSelected: () -> Unit,
    onLockSelected: () -> Unit,
    onExportGooglePhotos: () -> Unit,
    onPrintSelected: () -> Unit,
    onSetWallpaperSingle: (PhotoItem) -> Unit,
    onSetContactAvatarSingle: (PhotoItem) -> Unit,
    onShareSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onDeletePermanentlySelected: () -> Unit
) {
    var showFileOpsMenu by remember { mutableStateOf(false) }
    val showSelectAllAcrossApp = onSelectAllAcrossApp != null &&
        if (isFolderSelectionBar) totalLibraryCount > 0 else totalLibraryCount > totalCount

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
                text = "$selectedCount/$totalCount",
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
            Box {
                IconButton(
                    onClick = { showFileOpsMenu = true },
                    enabled = selectedCount > 0 || showSelectAllAcrossApp,
                    modifier = Modifier.testTag("selection_file_ops_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.action_file_operations)
                    )
                }
                DropdownMenu(
                    expanded = showFileOpsMenu,
                    onDismissRequest = { showFileOpsMenu = false }
                ) {
                    if (showSelectAllAcrossApp && onSelectAllAcrossApp != null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.action_select_all_across_app, totalLibraryCount),
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.SelectAll,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            onClick = {
                                showFileOpsMenu = false
                                onSelectAllAcrossApp()
                            },
                            modifier = Modifier.testTag("selection_menu_select_all_across_app")
                        )
                        if (selectedCount > 0) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                    if (selectedCount > 0) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_copy_to)) },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                        onClick = {
                            showFileOpsMenu = false
                            onCopySelected()
                        },
                        modifier = Modifier.testTag("selection_menu_copy_to")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_move_to)) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) },
                        onClick = {
                            showFileOpsMenu = false
                            onMoveSelected()
                        },
                        modifier = Modifier.testTag("selection_menu_move_to")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_move_to_vault)) },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        onClick = {
                            showFileOpsMenu = false
                            onLockSelected()
                        },
                        modifier = Modifier.testTag("selection_menu_lock")
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_export_google_photos)) },
                        leadingIcon = { Icon(Icons.Filled.CloudUpload, contentDescription = null) },
                        onClick = {
                            showFileOpsMenu = false
                            onExportGooglePhotos()
                        },
                        modifier = Modifier.testTag("selection_menu_export_google_photos")
                    )
                    if (printablePhotoCount > 0 || singleSelectedImage != null) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    }
                    if (printablePhotoCount > 0) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (printablePhotoCount == 1) {
                                        stringResource(R.string.action_print)
                                    } else {
                                        stringResource(R.string.action_print_photos, printablePhotoCount)
                                    }
                                )
                            },
                            leadingIcon = { Icon(Icons.Filled.Print, contentDescription = null) },
                            onClick = {
                                showFileOpsMenu = false
                                onPrintSelected()
                            },
                            modifier = Modifier.testTag("selection_menu_print")
                        )
                    }
                    if (singleSelectedImage != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_set_as_wallpaper)) },
                            leadingIcon = { Icon(Icons.Filled.Wallpaper, contentDescription = null) },
                            onClick = {
                                showFileOpsMenu = false
                                onSetWallpaperSingle(singleSelectedImage)
                            },
                            modifier = Modifier.testTag("selection_menu_wallpaper")
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_set_as_contact_avatar)) },
                            leadingIcon = { Icon(Icons.Filled.AccountCircle, contentDescription = null) },
                            onClick = {
                                showFileOpsMenu = false
                                onSetContactAvatarSingle(singleSelectedImage)
                            },
                            modifier = Modifier.testTag("selection_menu_contact_avatar")
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_delete_permanently_short),
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            showFileOpsMenu = false
                            onDeletePermanentlySelected()
                        },
                        modifier = Modifier.testTag("selection_menu_delete_permanently")
                    )
                    }
                }
            }
        }
    )
}

@Composable
private fun SelectionFileOperationsSheet(
    selectedPhotos: List<PhotoItem>,
    singleImage: PhotoItem?,
    printablePhotoCount: Int,
    onCopyTo: () -> Unit,
    onMoveTo: () -> Unit,
    onLockSelected: () -> Unit,
    onExportGooglePhotos: () -> Unit,
    onPrintSelected: () -> Unit,
    onSetWallpaperSingle: (PhotoItem) -> Unit,
    onSetContactAvatarSingle: (PhotoItem) -> Unit,
    onDeletePermanently: () -> Unit,
    isRootActive: Boolean = false
) {
    val totalBytes = remember(selectedPhotos) { selectedPhotos.sumOf { it.sizeBytes.coerceAtLeast(0L) } }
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
                text = stringResource(R.string.action_file_operations),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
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
                append("${selectedPhotos.size} item${if (selectedPhotos.size == 1) "" else "s"} selected")
                if (totalBytes > 0L) {
                    append("  •  ")
                    append(Formatters.formatFileSize(totalBytes))
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FileOperationRow(
                icon = Icons.Filled.ContentCopy,
                title = stringResource(R.string.action_copy_to),
                subtitle = "Keep originals and save copies into another folder",
                onClick = onCopyTo,
                testTag = "sheet_file_op_copy_to"
            )
            FileOperationRow(
                icon = Icons.AutoMirrored.Filled.DriveFileMove,
                title = stringResource(R.string.action_move_to),
                subtitle = "Transfer selected items to another folder",
                onClick = onMoveTo,
                testTag = "sheet_file_op_move_to"
            )
            FileOperationRow(
                icon = Icons.Filled.Lock,
                title = stringResource(R.string.action_move_to_vault),
                subtitle = "Hide behind Locked Folder authentication",
                onClick = onLockSelected,
                testTag = "sheet_file_op_lock"
            )
            FileOperationRow(
                icon = Icons.Filled.CloudUpload,
                title = stringResource(R.string.action_export_google_photos),
                subtitle = "Back up or share selected items to Google Photos",
                onClick = onExportGooglePhotos,
                testTag = "sheet_file_op_export_google"
            )
            if (printablePhotoCount > 0 || singleImage != null) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            }
            if (printablePhotoCount > 0) {
                FileOperationRow(
                    icon = Icons.Filled.Print,
                    title = if (printablePhotoCount == 1) {
                        stringResource(R.string.action_print)
                    } else {
                        stringResource(R.string.action_print_photos, printablePhotoCount)
                    },
                    subtitle = if (printablePhotoCount == 1) {
                        "Send photo to Android print service"
                    } else {
                        "Print $printablePhotoCount selected photos as a multi-page document"
                    },
                    onClick = onPrintSelected,
                    testTag = "sheet_file_op_print"
                )
            }
            if (singleImage != null) {
                FileOperationRow(
                    icon = Icons.Filled.Wallpaper,
                    title = stringResource(R.string.action_set_as_wallpaper),
                    subtitle = "Crop and apply to Home or Lock screen",
                    onClick = { onSetWallpaperSingle(singleImage) },
                    testTag = "sheet_file_op_wallpaper"
                )
                FileOperationRow(
                    icon = Icons.Filled.AccountCircle,
                    title = stringResource(R.string.action_set_as_contact_avatar),
                    subtitle = "Assign photo to a contact profile",
                    onClick = { onSetContactAvatarSingle(singleImage) },
                    testTag = "sheet_file_op_contact_avatar"
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            FileOperationRow(
                icon = Icons.Filled.DeleteForever,
                title = stringResource(R.string.action_delete_permanently_short),
                subtitle = "Remove immediately without moving to Recycle Bin",
                isDestructive = true,
                onClick = onDeletePermanently,
                testTag = "sheet_file_op_delete_permanently"
            )
        }
    }
}

@Composable
private fun FileOperationRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    isDestructive: Boolean = false
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isDestructive) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDestructive) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isDestructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApertureTopBar(
    uiState: GalleryUiState,
    showSearchDropdown: Boolean,
    onOpenSearchDropdown: () -> Unit,
    onDismissSearchDropdown: () -> Unit,
    onStartKeywordSearch: () -> Unit,
    onSelectSmartPreset: (SmartSearchPreset) -> Unit,
    onSelectSmartCamera: (String?) -> Unit,
    onSelectSmartLocation: (String?) -> Unit,
    onClearSmartSearch: () -> Unit,
    onBackToPhotos: () -> Unit,
    onClearFolder: () -> Unit,
    onEnterSelection: () -> Unit,
    onSelectAllHere: () -> Unit,
    onSelectAllAcrossApp: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenSort: () -> Unit,
    onRescan: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showSelectMenu by remember { mutableStateOf(false) }
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        ),
        navigationIcon = {
            if (uiState.destination == MainDestination.FOLDERS) {
                IconButton(
                    onClick = onBackToPhotos,
                    modifier = Modifier.testTag("top_bar_collections_back_button")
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
                    onOpenSmartMenu = onOpenSearchDropdown,
                    onClose = onToggleSearch,
                    showSmartMenu = showSearchDropdown,
                    onDismissSmartMenu = onDismissSearchDropdown,
                    uiState = uiState,
                    onSelectSmartPreset = onSelectSmartPreset,
                    onSelectSmartCamera = onSelectSmartCamera,
                    onSelectSmartLocation = onSelectSmartLocation,
                    onClearSmartSearch = onClearSmartSearch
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
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        actions = {
            if (!uiState.isSearchActive) {
                if (uiState.destination == MainDestination.GALLERY) {
                    if (uiState.allPhotos.isNotEmpty()) {
                        Box {
                            IconButton(
                                onClick = { showSelectMenu = true },
                                modifier = Modifier.testTag("top_bar_select_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Checklist,
                                    contentDescription = stringResource(R.string.action_select),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showSelectMenu,
                                onDismissRequest = { showSelectMenu = false }
                            ) {
                                if (uiState.visiblePhotos.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_select)) },
                                        leadingIcon = { Icon(Icons.Filled.Checklist, contentDescription = null) },
                                        onClick = {
                                            showSelectMenu = false
                                            onEnterSelection()
                                        },
                                        modifier = Modifier.testTag("top_bar_select_menu_enter")
                                    )
                                }
                                if (uiState.visiblePhotos.isNotEmpty() && uiState.visiblePhotos.size < uiState.allPhotos.size) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(stringResource(R.string.action_select_all_here, uiState.visiblePhotos.size))
                                        },
                                        leadingIcon = { Icon(Icons.Filled.SelectAll, contentDescription = null) },
                                        onClick = {
                                            showSelectMenu = false
                                            onSelectAllHere()
                                        },
                                        modifier = Modifier.testTag("top_bar_select_menu_all_visible")
                                    )
                                }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.action_select_all_photos_count, uiState.allPhotos.size),
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.SelectAll,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        showSelectMenu = false
                                        onSelectAllAcrossApp()
                                    },
                                    modifier = Modifier.testTag("top_bar_select_menu_all_library")
                                )
                            }
                        }
                    }
                    Box {
                        IconButton(
                            onClick = onOpenSearchDropdown,
                            modifier = Modifier.testTag("top_bar_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = stringResource(R.string.cd_search),
                                tint = if (uiState.hasActiveSmartSearch) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        SmartSearchDropdownMenu(
                            expanded = showSearchDropdown,
                            onDismiss = onDismissSearchDropdown,
                            includeKeywordAction = true,
                            facets = uiState.smartSearchFacets,
                            activePreset = uiState.smartSearchPreset,
                            activeCamera = uiState.smartSearchCamera,
                            activeLocation = uiState.smartSearchLocation,
                            hasActiveFilters = uiState.hasActiveSmartSearch,
                            onStartKeywordSearch = onStartKeywordSearch,
                            onSelectPreset = onSelectSmartPreset,
                            onSelectCamera = onSelectSmartCamera,
                            onSelectLocation = onSelectSmartLocation,
                            onClearAll = onClearSmartSearch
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
                    if (uiState.scannedFolders.isNotEmpty() || uiState.allPhotos.isNotEmpty()) {
                        Box {
                            IconButton(
                                onClick = { showSelectMenu = true },
                                modifier = Modifier.testTag("top_bar_select_folders_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Checklist,
                                    contentDescription = stringResource(R.string.action_select),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showSelectMenu,
                                onDismissRequest = { showSelectMenu = false }
                            ) {
                                if (uiState.scannedFolders.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_select_collections)) },
                                        leadingIcon = { Icon(Icons.Filled.Checklist, contentDescription = null) },
                                        onClick = {
                                            showSelectMenu = false
                                            onEnterSelection()
                                        },
                                        modifier = Modifier.testTag("top_bar_select_folders_menu_enter")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(stringResource(R.string.action_select_all_collections_count, uiState.scannedFolders.size))
                                        },
                                        leadingIcon = { Icon(Icons.Filled.SelectAll, contentDescription = null) },
                                        onClick = {
                                            showSelectMenu = false
                                            onSelectAllHere()
                                        },
                                        modifier = Modifier.testTag("top_bar_select_folders_menu_all_collections")
                                    )
                                }
                                if (uiState.allPhotos.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(R.string.action_select_all_photos_count, uiState.allPhotos.size),
                                                fontWeight = FontWeight.Medium
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.SelectAll,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        onClick = {
                                            showSelectMenu = false
                                            onSelectAllAcrossApp()
                                        },
                                        modifier = Modifier.testTag("top_bar_select_folders_menu_all_library")
                                    )
                                }
                            }
                        }
                    }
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
private fun SmartSearchDropdownMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    includeKeywordAction: Boolean,
    facets: SmartSearchFacetSummary,
    activePreset: SmartSearchPreset,
    activeCamera: String?,
    activeLocation: String?,
    hasActiveFilters: Boolean,
    onStartKeywordSearch: () -> Unit,
    onSelectPreset: (SmartSearchPreset) -> Unit,
    onSelectCamera: (String?) -> Unit,
    onSelectLocation: (String?) -> Unit,
    onClearAll: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .widthIn(min = 256.dp, max = 320.dp)
            .testTag("smart_search_dropdown")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Text(
                text = stringResource(R.string.smart_search_menu_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = if (facets.isIndexing) {
                    "Indexing on-device photos & EXIF…"
                } else {
                    "On-device filters & metadata search"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (includeKeywordAction) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.smart_search_keyword_action)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                onClick = onStartKeywordSearch,
                modifier = Modifier.testTag("smart_search_keyword_item")
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        }

        SmartSearchPreset.entries.forEach { preset ->
            val count = facets.countsByPreset[preset] ?: 0
            val selected = preset == activePreset
            if (preset == SmartSearchPreset.ALL || count > 0 || selected) {
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = smartPresetIcon(preset),
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        val next = if (selected && preset != SmartSearchPreset.ALL) {
                            SmartSearchPreset.ALL
                        } else {
                            preset
                        }
                        onSelectPreset(next)
                    },
                    modifier = Modifier.testTag("smart_search_preset_${preset.name.lowercase()}")
                )
            }
        }

        if (facets.topCameras.isNotEmpty()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = "Devices & Cameras",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
            facets.topCameras.forEach { (camera, count) ->
                val selected = activeCamera.equals(camera, ignoreCase = true)
                DropdownMenuItem(
                    text = {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = camera,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = { onSelectCamera(if (selected) null else camera) }
                )
            }
        }

        if (facets.topLocations.isNotEmpty()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = "Places",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
            facets.topLocations.forEach { (place, count) ->
                val selected = activeLocation.equals(place, ignoreCase = true)
                DropdownMenuItem(
                    text = {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = place,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else null,
                    onClick = { onSelectLocation(if (selected) null else place) }
                )
            }
        }

        if (hasActiveFilters) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.smart_search_clear_all),
                        color = MaterialTheme.colorScheme.error
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                onClick = onClearAll,
                modifier = Modifier.testTag("smart_search_clear_all_item")
            )
        }
    }
}

private fun smartPresetIcon(preset: SmartSearchPreset) = when (preset) {
    SmartSearchPreset.ALL -> Icons.Filled.Apps
    SmartSearchPreset.PHOTOS_ONLY -> Icons.Filled.Photo
    SmartSearchPreset.VIDEOS_ONLY -> Icons.Filled.Videocam
    SmartSearchPreset.ULTRA_HDR -> Icons.Filled.HdrOn
    SmartSearchPreset.WITH_LOCATION -> Icons.Filled.LocationOn
    SmartSearchPreset.SCREENSHOTS -> Icons.Filled.Screenshot
    SmartSearchPreset.SELFIES -> Icons.Filled.Face
    SmartSearchPreset.HIGH_RES -> Icons.Filled.HighQuality
    SmartSearchPreset.LARGE_FILES -> Icons.Filled.Storage
    SmartSearchPreset.RECENT_30_DAYS -> Icons.Filled.History
}

@Composable
private fun ActiveSmartSearchBar(
    uiState: GalleryUiState,
    onOpenFilters: () -> Unit,
    onClearPreset: () -> Unit,
    onClearCamera: () -> Unit,
    onClearLocation: () -> Unit,
    onClearQuery: () -> Unit,
    onClearAll: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("active_smart_search_bar")
    ) {
        Text(
            text = "${uiState.visiblePhotos.size} match${if (uiState.visiblePhotos.size == 1) "" else "es"}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (uiState.smartSearchPreset != SmartSearchPreset.ALL) {
            SmartFilterPillChip(
                label = uiState.smartSearchPreset.label,
                onDismiss = onClearPreset
            )
        }
        if (!uiState.smartSearchCamera.isNullOrBlank()) {
            SmartFilterPillChip(
                label = uiState.smartSearchCamera,
                onDismiss = onClearCamera
            )
        }
        if (!uiState.smartSearchLocation.isNullOrBlank()) {
            SmartFilterPillChip(
                label = uiState.smartSearchLocation,
                onDismiss = onClearLocation
            )
        }
        if (uiState.searchQuery.isNotBlank() && !uiState.isSearchActive) {
            SmartFilterPillChip(
                label = "\"${uiState.searchQuery}\"",
                onDismiss = onClearQuery
            )
        }
        Surface(
            onClick = onOpenFilters,
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = "Smart search filters",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Filters",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Surface(
            onClick = onClearAll,
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            Text(
                text = "Clear",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun SmartFilterPillChip(
    label: String,
    onDismiss: () -> Unit
) {
    Surface(
        onClick = onDismiss,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 11.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove $label",
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun SearchPillField(
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenSmartMenu: () -> Unit,
    onClose: () -> Unit,
    showSmartMenu: Boolean,
    onDismissSmartMenu: () -> Unit,
    uiState: GalleryUiState,
    onSelectSmartPreset: (SmartSearchPreset) -> Unit,
    onSelectSmartCamera: (String?) -> Unit,
    onSelectSmartLocation: (String?) -> Unit,
    onClearSmartSearch: () -> Unit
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
            Box {
                IconButton(
                    onClick = onOpenSmartMenu,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("search_pill_smart_filter_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = stringResource(R.string.smart_search_menu_title),
                        tint = if (uiState.smartSearchPreset != SmartSearchPreset.ALL ||
                            !uiState.smartSearchCamera.isNullOrBlank() ||
                            !uiState.smartSearchLocation.isNullOrBlank()
                        ) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
                SmartSearchDropdownMenu(
                    expanded = showSmartMenu,
                    onDismiss = onDismissSmartMenu,
                    includeKeywordAction = false,
                    facets = uiState.smartSearchFacets,
                    activePreset = uiState.smartSearchPreset,
                    activeCamera = uiState.smartSearchCamera,
                    activeLocation = uiState.smartSearchLocation,
                    hasActiveFilters = uiState.hasActiveSmartSearch,
                    onStartKeywordSearch = {},
                    onSelectPreset = onSelectSmartPreset,
                    onSelectCamera = onSelectSmartCamera,
                    onSelectLocation = onSelectSmartLocation,
                    onClearAll = onClearSmartSearch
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
    onClearSmartSearch: () -> Unit,
    onSelectFolder: (String?) -> Unit,
    onOpenAllCollections: () -> Unit,
    onReorderFolders: (List<String>) -> Unit,
    onResetCollectionsOrder: () -> Unit,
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
                hasSearchOrFilter = uiState.hasActiveSmartSearch ||
                    uiState.selectedFolderPath != null ||
                    uiState.mediaFilter != MediaFilter.ALL,
                folders = uiState.scannedFolders,
                hasCustomCollectionsOrder = uiState.hasCustomCollectionsOrder,
                topContentPadding = topContentPadding,
                isGooglePhotosInstalled = isGooglePhotosInstalled,
                onSelectFolder = onSelectFolder,
                onOpenAllCollections = onOpenAllCollections,
                onReorderFolders = onReorderFolders,
                onResetCollectionsOrder = onResetCollectionsOrder,
                onClearFilter = {
                    onSelectFolder(null)
                    onSelectMediaFilter(MediaFilter.ALL)
                    onClearSmartSearch()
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
                onOpenAllCollections = onOpenAllCollections,
                onReorderFolders = onReorderFolders,
                hasCustomCollectionsOrder = uiState.hasCustomCollectionsOrder,
                onResetCollectionsOrder = onResetCollectionsOrder,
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
    folders: List<ScannedFolder>,
    hasCustomCollectionsOrder: Boolean,
    topContentPadding: Dp,
    isGooglePhotosInstalled: Boolean,
    onSelectFolder: (String?) -> Unit,
    onOpenAllCollections: () -> Unit,
    onReorderFolders: (List<String>) -> Unit,
    onResetCollectionsOrder: () -> Unit,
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
            .padding(top = topContentPadding + 12.dp, bottom = 120.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (folders.isNotEmpty()) {
                FolderHighlightsCarousel(
                    folders = folders,
                    selectedFolderPath = null,
                    onSelectFolder = onSelectFolder,
                    onOpenAllCollections = onOpenAllCollections,
                    onReorderFolders = onReorderFolders,
                    hasCustomCollectionsOrder = hasCustomCollectionsOrder,
                    onResetCollectionsOrder = onResetCollectionsOrder,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 20.dp)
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
                        Text(stringResource(R.string.action_scan_phone_storage))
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

private fun destinationIcon(destination: MainDestination, selected: Boolean) = when (destination) {
    MainDestination.GALLERY -> if (selected) Icons.Filled.Photo else Icons.Outlined.Photo
    MainDestination.FOLDERS -> if (selected) Icons.Filled.PhotoLibrary else Icons.Outlined.PhotoLibrary
}
