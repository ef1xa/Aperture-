package com.example.ui

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.CameraFolderScanner
import com.example.data.DecodedViewerPhoto
import com.example.data.HdrImageUtils
import com.example.data.PhotoExifDetails
import com.example.data.PhotoItem
import com.example.data.applyVideoThumbnailOptions
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal enum class FolderTransferMode {
    COPY,
    MOVE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoViewerOverlay(
    photos: List<PhotoItem>,
    initialPhotoId: String,
    onEditPhoto: (PhotoItem) -> Unit,
    onSharePhoto: (PhotoItem) -> Unit,
    onDeletePhoto: (PhotoItem) -> Unit,
    onLoadDetails: suspend (PhotoItem) -> PhotoExifDetails,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    availableFolderPaths: List<String> = emptyList(),
    onCopyPhotoToFolder: ((PhotoItem, String) -> Unit)? = null,
    onMovePhotoToFolder: ((PhotoItem, String) -> Unit)? = null,
    onMoveToVault: ((PhotoItem) -> Unit)? = null,
    onRestoreFromVault: ((PhotoItem) -> Unit)? = null
) {
    if (photos.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val activity = remember(context) { HdrImageUtils.findActivity(context) }

    val initialIndex = remember(initialPhotoId, photos) {
        photos.indexOfFirst { it.id == initialPhotoId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex,
        pageCount = { photos.size }
    )

    // Keep pager aligned only when initialPhotoId changes (e.g., saving an edited copy),
    // without snapping away from the current page if a swiped-to photo is deleted.
    var lastScrolledInitialId by remember { mutableStateOf(initialPhotoId) }
    LaunchedEffect(initialPhotoId, photos.size) {
        if (lastScrolledInitialId != initialPhotoId) {
            val target = photos.indexOfFirst { it.id == initialPhotoId }
            if (target >= 0) {
                lastScrolledInitialId = initialPhotoId
                if (target != pagerState.currentPage && !pagerState.isScrollInProgress) {
                    pagerState.scrollToPage(target)
                }
            }
        }
    }

    val currentPhoto = photos.getOrElse(pagerState.currentPage) { photos.first() }
    var showChrome by remember { mutableStateOf(true) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var pendingFolderTransferMode by remember { mutableStateOf<FolderTransferMode?>(null) }
    var hdrEnabled by remember { mutableStateOf(true) }
    var isCurrentPageZoomed by remember { mutableStateOf(false) }
    var requestedOrientationOverride by remember {
        mutableIntStateOf(ActivityInfo.SCREEN_ORIENTATION_SENSOR)
    }
    var mediaLocationVersion by remember { mutableIntStateOf(0) }

    val mediaLocationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            mediaLocationVersion++
        }
    }
    val hasMediaLocationPermission = remember(context, mediaLocationVersion) {
        CameraFolderScanner.hasMediaLocationPermission(context)
    }

    val gainmapPresenceByPhotoId = remember { mutableStateMapOf<String, Boolean>() }
    val currentHasGainmap = !currentPhoto.isVideo && (gainmapPresenceByPhotoId[currentPhoto.id] == true)

    // Enable sensor-based auto-rotate for photos & videos while the viewer is open,
    // plus edge-to-edge display cutout support, restoring the previous Activity state on exit.
    DisposableEffect(activity, view) {
        val window = activity?.window
        val previousOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val previousCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && window != null) {
            window.attributes.layoutInDisplayCutoutMode
        } else {
            null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && window != null) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (window != null) {
            WindowCompat.getInsetsController(window, view).systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        onDispose {
            HdrImageUtils.applyWindowHdrMode(activity, enableHdr = false)
            activity?.requestedOrientation = previousOrientation
            if (window != null) {
                WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && previousCutoutMode != null) {
                    window.attributes = window.attributes.apply {
                        layoutInDisplayCutoutMode = previousCutoutMode
                    }
                }
            }
        }
    }

    LaunchedEffect(activity, requestedOrientationOverride) {
        activity?.requestedOrientation = requestedOrientationOverride
    }

    // True immersive fullscreen: hide Android status & navigation bars whenever chrome is hidden
    val isImmersiveFullscreen = !showChrome && !showDetailsSheet && pendingFolderTransferMode == null
    LaunchedEffect(activity, view, isImmersiveFullscreen) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isImmersiveFullscreen) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(activity, hdrEnabled, currentHasGainmap) {
        HdrImageUtils.applyWindowHdrMode(
            activity = activity,
            enableHdr = hdrEnabled && currentHasGainmap
        )
    }

    var detailsForCurrentPhoto by remember(currentPhoto.id, mediaLocationVersion) {
        mutableStateOf<PhotoExifDetails?>(null)
    }
    var isLoadingDetails by remember(currentPhoto.id, mediaLocationVersion) {
        mutableStateOf(false)
    }

    // Preload photo/video metadata (including GPS coordinates) so Details opens instantly
    LaunchedEffect(currentPhoto.id, mediaLocationVersion) {
        isLoadingDetails = true
        detailsForCurrentPhoto = runCatching { onLoadDetails(currentPhoto) }.getOrNull()
        isLoadingDetails = false
    }

    BackHandler(enabled = true) {
        when {
            pendingFolderTransferMode != null -> pendingFolderTransferMode = null
            showOverflowMenu -> showOverflowMenu = false
            showDetailsSheet -> showDetailsSheet = false
            !showChrome -> showChrome = true
            else -> onClose()
        }
    }

    var verticalDragOffset by remember(currentPhoto.id) { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(currentPhoto.id, isCurrentPageZoomed) {
                if (!isCurrentPageZoomed) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            when {
                                verticalDragOffset > 150f -> onClose()
                                verticalDragOffset < -110f -> showDetailsSheet = true
                            }
                            verticalDragOffset = 0f
                        },
                        onDragCancel = { verticalDragOffset = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            verticalDragOffset += dragAmount
                        }
                    )
                }
            }
            .testTag("photo_viewer_overlay")
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isCurrentPageZoomed,
            beyondViewportPageCount = 1,
            key = { index -> photos[index].id },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val dismissDrag = verticalDragOffset.coerceAtLeast(0f)
                    if (dismissDrag > 0f) {
                        translationY = dismissDrag * 0.45f
                        val scaleFactor = (1f - dismissDrag / 1800f).coerceIn(0.86f, 1f)
                        scaleX = scaleFactor
                        scaleY = scaleFactor
                    }
                }
        ) { page ->
            val photo = photos[page]
            val isCurrent = page == pagerState.currentPage
            if (photo.isVideo) {
                VideoPlayerPage(
                    video = photo,
                    isCurrentPage = isCurrent,
                    showControls = showChrome,
                    onToggleControls = { showChrome = !showChrome }
                )
            } else {
                ZoomablePhotoPage(
                    photo = photo,
                    isCurrentPage = isCurrent,
                    hdrEnabled = hdrEnabled,
                    onGainmapDetected = { hasGainmap ->
                        gainmapPresenceByPhotoId[photo.id] = hasGainmap
                    },
                    onZoomChanged = { zoomed ->
                        if (isCurrent) {
                            isCurrentPageZoomed = zoomed
                        }
                    },
                    onTap = { showChrome = !showChrome }
                )
            }
        }

        // Top translucent gradient bar (NO Photos App button in fullscreen photo viewer)
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("viewer_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = Formatters.formatDateTime(currentPhoto.effectiveOriginalTimestampMillis),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentPhoto.folderName,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            val isCurrentlyLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                            requestedOrientationOverride = if (isCurrentlyLandscape) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("viewer_rotate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ScreenRotation,
                            contentDescription = stringResource(R.string.action_rotate_screen),
                            tint = Color.White
                        )
                    }

                    IconButton(
                        onClick = { showChrome = false },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("viewer_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = stringResource(R.string.action_fullscreen),
                            tint = Color.White
                        )
                    }

                    // Top-right 3-dots Options Menu
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("viewer_more_options_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.action_more_options),
                                tint = Color.White
                            )
                        }

                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            if (onCopyPhotoToFolder != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_copy_to)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        pendingFolderTransferMode = FolderTransferMode.COPY
                                    },
                                    modifier = Modifier.testTag("viewer_menu_copy_to")
                                )
                            }
                            if (onMovePhotoToFolder != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_move_to)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        pendingFolderTransferMode = FolderTransferMode.MOVE
                                    },
                                    modifier = Modifier.testTag("viewer_menu_move_to")
                                )
                            }
                            if (!currentPhoto.isVideo) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_set_as_wallpaper)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Wallpaper,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        Formatters.setAsWallpaper(context, currentPhoto)
                                    },
                                    modifier = Modifier.testTag("viewer_menu_wallpaper")
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_set_as_contact_avatar)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.AccountCircle,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        Formatters.setAsContactAvatar(context, currentPhoto)
                                    },
                                    modifier = Modifier.testTag("viewer_menu_contact_avatar")
                                )
                            }
                            HorizontalDivider()
                            if (onMoveToVault != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_lock_short)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onMoveToVault(currentPhoto)
                                    },
                                    modifier = Modifier.testTag("viewer_menu_lock")
                                )
                            }
                            if (onRestoreFromVault != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.recycle_bin_restore)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.LockOpen,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onRestoreFromVault(currentPhoto)
                                    },
                                    modifier = Modifier.testTag("viewer_menu_unlock")
                                )
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.action_delete),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    onDeletePhoto(currentPhoto)
                                },
                                modifier = Modifier.testTag("viewer_menu_delete")
                            )
                        }
                    }
                }
            }
        }

        // Clean single-row Bottom Action Dock (Print integrated here; no floating pills above)
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.42f),
                                Color.Black.copy(alpha = 0.84f)
                            )
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!currentPhoto.isVideo && onRestoreFromVault == null) {
                        ViewerBottomActionButton(
                            icon = Icons.Filled.Edit,
                            label = stringResource(R.string.action_edit),
                            onClick = { onEditPhoto(currentPhoto) },
                            tag = "viewer_edit_button"
                        )
                    }
                    if (onRestoreFromVault != null) {
                        ViewerBottomActionButton(
                            icon = Icons.Filled.LockOpen,
                            label = stringResource(R.string.recycle_bin_restore),
                            onClick = { onRestoreFromVault(currentPhoto) },
                            tag = "viewer_unlock_button"
                        )
                    }
                    ViewerBottomActionButton(
                        icon = Icons.Filled.Share,
                        label = stringResource(R.string.action_share),
                        onClick = { onSharePhoto(currentPhoto) },
                        tag = "viewer_share_button"
                    )
                    if (!currentPhoto.isVideo) {
                        ViewerBottomActionButton(
                            icon = Icons.Filled.Print,
                            label = stringResource(R.string.action_print),
                            onClick = { PhotoPrintHelper.printPhoto(context, currentPhoto) },
                            tag = "viewer_print_button"
                        )
                    }
                    ViewerBottomActionButton(
                        icon = Icons.Outlined.Info,
                        label = stringResource(R.string.action_details),
                        onClick = { showDetailsSheet = true },
                        tag = "viewer_details_button"
                    )
                    ViewerBottomActionButton(
                        icon = Icons.Filled.DeleteOutline,
                        label = stringResource(R.string.action_delete),
                        onClick = { onDeletePhoto(currentPhoto) },
                        tag = "viewer_delete_button"
                    )
                }
            }
        }
    }

    if (showDetailsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDetailsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            MediaDetailsSheetContent(
                photo = currentPhoto,
                details = detailsForCurrentPhoto,
                isLoading = isLoadingDetails,
                hasUltraHdrGainmap = currentHasGainmap,
                hdrEnabled = hdrEnabled,
                onToggleHdr = { hdrEnabled = it },
                hasMediaLocationPermission = hasMediaLocationPermission,
                onRequestMediaLocationPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        mediaLocationPermissionLauncher.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
                    }
                },
                onOpenInGoogleMaps = { lat, lng, label ->
                    Formatters.openLocationInGoogleMaps(context, lat, lng, label)
                },
                onNavigateInGoogleMaps = { lat, lng ->
                    Formatters.navigateInGoogleMaps(context, lat, lng)
                }
            )
        }
    }

    val activeTransferMode = pendingFolderTransferMode
    if (activeTransferMode != null) {
        ModalBottomSheet(
            onDismissRequest = { pendingFolderTransferMode = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            DestinationFolderPickerSheet(
                mode = activeTransferMode,
                photo = currentPhoto,
                availableFolderPaths = availableFolderPaths,
                onSelectFolder = { destination ->
                    pendingFolderTransferMode = null
                    when (activeTransferMode) {
                        FolderTransferMode.COPY -> onCopyPhotoToFolder?.invoke(currentPhoto, destination)
                        FolderTransferMode.MOVE -> onMovePhotoToFolder?.invoke(currentPhoto, destination)
                    }
                }
            )
        }
    }
}

@Composable
internal fun DestinationFolderPickerSheet(
    mode: FolderTransferMode,
    photo: PhotoItem,
    availableFolderPaths: List<String>,
    onSelectFolder: (String) -> Unit,
    subtitleOverride: String? = null,
    isBatchSelection: Boolean = false,
    hasAnyVideo: Boolean = photo.isVideo
) {
    var customFolderName by remember { mutableStateOf("") }

    val candidateFolders = remember(availableFolderPaths, hasAnyVideo) {
        val defaults = if (hasAnyVideo) {
            listOf("DCIM/Camera", "Movies", "Pictures")
        } else {
            listOf("DCIM/Camera", "Pictures", "Pictures/Favorites")
        }
        (defaults + availableFolderPaths)
            .map { CameraFolderScanner.normalizeDestinationRelativePath(it, hasAnyVideo).trimEnd('/') }
            .distinct()
            .sortedWith(compareBy<String> { it != "DCIM/Camera" }.thenBy { it.lowercase() })
    }
    val currentNormalizedFolder = remember(photo.folderPath, photo.isVideo, isBatchSelection) {
        if (isBatchSelection) {
            null
        } else {
            CameraFolderScanner.normalizeDestinationRelativePath(photo.folderPath, photo.isVideo).trimEnd('/')
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(
            text = stringResource(
                if (mode == FolderTransferMode.COPY) R.string.folder_picker_copy_title else R.string.folder_picker_move_title
            ),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitleOverride ?: photo.displayName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = customFolderName,
                onValueChange = { customFolderName = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.folder_picker_new_folder_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.CreateNewFolder,
                        contentDescription = null
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("folder_picker_new_name_input")
            )
            Button(
                onClick = {
                    val trimmed = customFolderName.trim()
                    if (trimmed.isNotEmpty()) {
                        onSelectFolder(trimmed)
                    }
                },
                enabled = customFolderName.trim().isNotEmpty(),
                shape = CircleShape,
                modifier = Modifier.testTag("folder_picker_create_confirm")
            ) {
                Text(stringResource(if (mode == FolderTransferMode.COPY) R.string.action_copy_to else R.string.action_move_to).trimEnd('…'))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            candidateFolders.forEach { folder ->
                val isCurrent = currentNormalizedFolder != null && folder.equals(currentNormalizedFolder, ignoreCase = true)
                val isDisabled = mode == FolderTransferMode.MOVE && isCurrent
                Surface(
                    onClick = { if (!isDisabled) onSelectFolder(folder) },
                    enabled = !isDisabled,
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = null,
                            tint = if (isDisabled) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = folder.substringAfterLast('/'),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isDisabled) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isCurrent) "$folder • Current folder" else folder,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun ViewerBottomActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.92f)
        )
    }
}

/**
 * Fluid, NaN-safe zoomable photo canvas.
 * Runs pinch, pan, spring double-tap, elastic bounce-back, and fling decay purely in the
 * GPU graphicsLayer draw phase (zero per-frame recompositions) with aspect-aware bounds.
 */
@Composable
private fun ZoomablePhotoPage(
    photo: PhotoItem,
    isCurrentPage: Boolean,
    hdrEnabled: Boolean,
    onGainmapDetected: (Boolean) -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onTap: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hdrDecoded by remember(photo.id) { mutableStateOf<DecodedViewerPhoto?>(null) }
    var loadedIntrinsicW by remember(photo.id) { mutableFloatStateOf(photo.width.toFloat()) }
    var loadedIntrinsicH by remember(photo.id) { mutableFloatStateOf(photo.height.toFloat()) }

    LaunchedEffect(photo.id, photo.uri) {
        val decoded = HdrImageUtils.decodeUltraHdrAwareBitmap(context, photo.uri)
        hdrDecoded = decoded
        if (decoded != null && !decoded.bitmap.isRecycled) {
            loadedIntrinsicW = decoded.bitmap.width.toFloat()
            loadedIntrinsicH = decoded.bitmap.height.toFloat()
        }
        onGainmapDetected(decoded?.hasGainmap == true)
        if (decoded?.hasGainmap == true) {
            AppLogger.d(AppLogCategory.MEDIA, "PhotoViewer", "Ultra HDR active for current photo")
        }
    }

    val scaleAnim = remember(photo.id) { Animatable(PhotoZoomMath.MIN_SETTLED_SCALE) }
    val offsetAnim = remember(photo.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var activeMotionJob by remember(photo.id) { mutableStateOf<Job?>(null) }
    var lastReportedZoomed by remember(photo.id) { mutableStateOf(false) }

    fun reportZoomState(zoomed: Boolean) {
        if (lastReportedZoomed != zoomed) {
            lastReportedZoomed = zoomed
            onZoomChanged(zoomed)
        }
    }

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            activeMotionJob?.cancel()
            activeMotionJob = null
            if (scaleAnim.value != PhotoZoomMath.MIN_SETTLED_SCALE || offsetAnim.value != Offset.Zero) {
                scaleAnim.snapTo(PhotoZoomMath.MIN_SETTLED_SCALE)
                offsetAnim.snapTo(Offset.Zero)
            }
            reportZoomState(false)
        } else {
            reportZoomState(scaleAnim.value > 1.02f)
        }
    }

    val activeHdrBitmap = if (hdrEnabled && hdrDecoded?.hasGainmap == true) {
        hdrDecoded?.bitmap?.takeIf { !it.isRecycled }
    } else {
        null
    }
    val hdrImageBitmap = remember(activeHdrBitmap) {
        activeHdrBitmap?.asImageBitmap()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val (fittedW, fittedH) = PhotoZoomMath.computeFittedImageSize(
            containerWidth = maxW,
            containerHeight = maxH,
            imageWidth = loadedIntrinsicW,
            imageHeight = loadedIntrinsicH
        )

        // Keep zoomed offset safely clamped whenever the device rotates between portrait and landscape
        LaunchedEffect(maxW, maxH, fittedW, fittedH) {
            val currentScale = scaleAnim.value
            if (currentScale > 1.02f) {
                val clamped = PhotoZoomMath.clampOffset(
                    rawOffset = offsetAnim.value,
                    scale = currentScale,
                    containerWidth = maxW,
                    containerHeight = maxH,
                    fittedWidth = fittedW,
                    fittedHeight = fittedH
                )
                if (clamped != offsetAnim.value) {
                    offsetAnim.snapTo(clamped)
                }
            } else if (offsetAnim.value != Offset.Zero) {
                offsetAnim.snapTo(Offset.Zero)
            }
        }

        val springSpecFloat = remember {
            spring<Float>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        }
        val springSpecOffset = remember {
            spring<Offset>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        }
        val flingDecay = remember { exponentialDecay<Offset>(frictionMultiplier = 1.9f) }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(photo.id, maxW, maxH, fittedW, fittedH) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { tapOffset ->
                            activeMotionJob?.cancel()
                            val (targetScale, targetOffset) = PhotoZoomMath.computeDoubleTapTarget(
                                currentScale = scaleAnim.value,
                                tapOffset = tapOffset,
                                containerWidth = maxW,
                                containerHeight = maxH,
                                fittedWidth = fittedW,
                                fittedHeight = fittedH
                            )
                            reportZoomState(targetScale > 1.02f)
                            activeMotionJob = scope.launch {
                                offsetAnim.updateBounds(lowerBound = null, upperBound = null)
                                val scaleJob = launch {
                                    scaleAnim.animateTo(targetScale, animationSpec = springSpecFloat)
                                }
                                val offsetJob = launch {
                                    offsetAnim.animateTo(targetOffset, animationSpec = springSpecOffset)
                                }
                                scaleJob.join()
                                offsetJob.join()
                                reportZoomState(scaleAnim.value > 1.02f)
                            }
                        }
                    )
                }
                .pointerInput(photo.id, maxW, maxH, fittedW, fittedH) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        // Interrupt any ongoing fling or spring immediately for zero-latency touch.
                        activeMotionJob?.cancel()
                        activeMotionJob = null

                        val velocityTracker = VelocityTracker()
                        var wasMultiTouch = false
                        var didTransform = false
                        var liveScale = scaleAnim.value.takeIf { it.isFinite() && it > 0f } ?: PhotoZoomMath.MIN_SETTLED_SCALE
                        var liveOffset = offsetAnim.value.let {
                            if (it.isSpecified && it.x.isFinite() && it.y.isFinite()) it else Offset.Zero
                        }

                        do {
                            val event = awaitPointerEvent()
                            val pressedChanges = event.changes.filter { it.pressed }
                            val activePointers = pressedChanges.size
                            if (activePointers == 0) {
                                break
                            }

                            if (activePointers > 1) {
                                wasMultiTouch = true
                            }

                            val isZoomed = liveScale > 1.02f || activePointers > 1

                            if (isZoomed) {
                                val zoomChange = if (activePointers > 1) event.calculateZoom() else 1f
                                val panChange = event.calculatePan()
                                val rawCentroid = event.calculateCentroid(useCurrent = false)
                                val safeCentroid = if (rawCentroid.isSpecified && rawCentroid.x.isFinite() && rawCentroid.y.isFinite()) {
                                    rawCentroid
                                } else {
                                    event.calculateCentroid(useCurrent = true)
                                }

                                val (nextScale, nextOffset) = PhotoZoomMath.computePinchAndPan(
                                    currentScale = liveScale,
                                    currentOffset = liveOffset,
                                    zoomChange = zoomChange,
                                    panChange = panChange,
                                    centroid = safeCentroid,
                                    containerWidth = maxW,
                                    containerHeight = maxH,
                                    fittedWidth = fittedW,
                                    fittedHeight = fittedH
                                )

                                liveScale = nextScale
                                liveOffset = nextOffset
                                didTransform = true
                                reportZoomState(nextScale > 1.02f || activePointers > 1)

                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                    offsetAnim.updateBounds(lowerBound = null, upperBound = null)
                                    scaleAnim.snapTo(nextScale)
                                    offsetAnim.snapTo(nextOffset)
                                }

                                if (activePointers == 1 && !wasMultiTouch) {
                                    val primary = pressedChanges.first()
                                    velocityTracker.addPosition(primary.uptimeMillis, primary.position)
                                }

                                event.changes.forEach { change ->
                                    if (change.positionChanged() || activePointers > 1) {
                                        change.consume()
                                    }
                                }
                            } else if (firstDown.id != pressedChanges.first().id) {
                                // Track pointer handoff smoothly without consuming 1x pager swipes.
                                velocityTracker.resetTracking()
                            }
                        } while (event.changes.any { it.pressed })

                        if (didTransform) {
                            val endScale = liveScale
                            val settledScale = endScale.coerceIn(
                                PhotoZoomMath.MIN_SETTLED_SCALE,
                                PhotoZoomMath.MAX_SETTLED_SCALE
                            )

                            if (settledScale <= 1.02f) {
                                reportZoomState(false)
                                activeMotionJob = scope.launch {
                                    offsetAnim.updateBounds(lowerBound = null, upperBound = null)
                                    launch { scaleAnim.animateTo(PhotoZoomMath.MIN_SETTLED_SCALE, springSpecFloat) }
                                    launch { offsetAnim.animateTo(Offset.Zero, springSpecOffset) }
                                }
                            } else if (endScale != settledScale) {
                                // Elastic bounce-back from over-zoom (> 5x) to 5x.
                                val clampedTargetOffset = PhotoZoomMath.clampOffset(
                                    rawOffset = liveOffset,
                                    scale = settledScale,
                                    containerWidth = maxW,
                                    containerHeight = maxH,
                                    fittedWidth = fittedW,
                                    fittedHeight = fittedH
                                )
                                reportZoomState(true)
                                activeMotionJob = scope.launch {
                                    offsetAnim.updateBounds(lowerBound = null, upperBound = null)
                                    launch { scaleAnim.animateTo(settledScale, springSpecFloat) }
                                    launch { offsetAnim.animateTo(clampedTargetOffset, springSpecOffset) }
                                }
                            } else if (!wasMultiTouch) {
                                // Smooth inertial fling when panning a zoomed-in photo.
                                val velocity = velocityTracker.calculateVelocity()
                                val vx = velocity.x.takeIf { it.isFinite() } ?: 0f
                                val vy = velocity.y.takeIf { it.isFinite() } ?: 0f
                                val speedSq = vx * vx + vy * vy
                                if (speedSq > 250f * 250f) {
                                    val (boundX, boundY) = PhotoZoomMath.computePanBounds(
                                        scale = settledScale,
                                        containerWidth = maxW,
                                        containerHeight = maxH,
                                        fittedWidth = fittedW,
                                        fittedHeight = fittedH
                                    )
                                    activeMotionJob = scope.launch {
                                        offsetAnim.updateBounds(
                                            lowerBound = Offset(-boundX, -boundY),
                                            upperBound = Offset(boundX, boundY)
                                        )
                                        offsetAnim.animateDecay(
                                            initialVelocity = Offset(vx, vy),
                                            animationSpec = flingDecay
                                        )
                                        offsetAnim.updateBounds(lowerBound = null, upperBound = null)
                                    }
                                }
                            }
                        }
                    }
                }
        ) {
            val transformModifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = scaleAnim.value.takeIf { it.isFinite() && it > 0f } ?: 1f
                    val ox = offsetAnim.value.x.takeIf { it.isFinite() } ?: 0f
                    val oy = offsetAnim.value.y.takeIf { it.isFinite() } ?: 0f
                    scaleX = s
                    scaleY = s
                    translationX = ox
                    translationY = oy
                }

            if (hdrImageBitmap != null) {
                Image(
                    bitmap = hdrImageBitmap,
                    contentDescription = photo.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = transformModifier
                )
            } else {
                AsyncImage(
                    model = remember(photo.uri, photo.isVideo, photo.durationMillis) {
                        ImageRequest.Builder(context)
                            .data(photo.uri)
                            .crossfade(false)
                            .applyVideoThumbnailOptions(
                                isVideo = photo.isVideo,
                                durationMillis = photo.durationMillis
                            )
                            .build()
                    },
                    onSuccess = { success ->
                        val size = success.painter.intrinsicSize
                        if (size.width.isFinite() && size.height.isFinite() && size.width > 0f && size.height > 0f) {
                            loadedIntrinsicW = size.width
                            loadedIntrinsicH = size.height
                        }
                    },
                    contentDescription = photo.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = transformModifier
                )
            }
        }
    }
}

@Composable
private fun MediaDetailsSheetContent(
    photo: PhotoItem,
    details: PhotoExifDetails?,
    isLoading: Boolean,
    hasUltraHdrGainmap: Boolean,
    hdrEnabled: Boolean,
    onToggleHdr: (Boolean) -> Unit,
    hasMediaLocationPermission: Boolean,
    onRequestMediaLocationPermission: () -> Unit,
    onOpenInGoogleMaps: (Double, Double, String) -> Unit,
    onNavigateInGoogleMaps: (Double, Double) -> Unit
) {
    val effectiveDateMillis = details?.dateTakenMillis ?: photo.effectiveOriginalTimestampMillis

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        // Header: Media Name & Capture Date
        Column {
            Text(
                text = stringResource(R.string.details_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = Formatters.formatFullDateTime(effectiveDateMillis),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (isLoading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                    text = "Reading metadata…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Section 1: Location (Google Maps preview + Open + Navigate)
        if (!isLoading && details != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.details_location),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (details.hasLocation) {
                        val lat = details.latitude!!
                        val lng = details.longitude!!
                        val coordText = details.formattedCoordinates ?: ""
                        val mapLabel = details.locationLabel?.takeIf { it.isNotBlank() } ?: photo.displayName

                        LocationMiniMap(
                            latitude = lat,
                            longitude = lng,
                            placeLabel = details.locationLabel,
                            coordinatesText = coordText,
                            onClickMap = { onOpenInGoogleMaps(lat, lng, mapLabel) }
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { onOpenInGoogleMaps(lat, lng, mapLabel) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("details_open_google_maps_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Map,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_open_google_maps),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = { onNavigateInGoogleMaps(lat, lng) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("details_navigate_maps_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Directions,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_directions_short),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else if (!hasMediaLocationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Text(
                            text = stringResource(R.string.details_location_permission_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.details_location_permission_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onRequestMediaLocationPermission,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("details_grant_media_location_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.details_location_permission_action))
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.details_no_location),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Section 2: Camera & Display (Photos) or Video Specifications (Videos)
        if (!isLoading && details != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (photo.isVideo) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Videocam,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.details_video_specs),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (details.durationMillis > 0L) {
                            DetailRow(label = "Duration", value = Formatters.formatDuration(details.durationMillis))
                        }
                        details.frameRate?.let { DetailRow(label = "Frame rate", value = it) }
                        details.bitrateKbps?.let { kbps ->
                            val formatted = if (kbps >= 1000) {
                                String.format(java.util.Locale.US, "%.1f Mbps", kbps / 1000f)
                            } else {
                                "$kbps kbps"
                            }
                            DetailRow(label = "Bitrate", value = formatted)
                        }
                        details.formattedCamera?.let {
                            DetailRow(label = stringResource(R.string.details_device_taken), value = it)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.details_camera_info),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (details.hasCameraData) {
                            DetailRow(
                                label = stringResource(R.string.details_camera),
                                value = details.formattedCamera ?: stringResource(R.string.details_unknown_device)
                            )
                            details.lensModel?.let { DetailRow(label = "Lens", value = it) }
                            details.formattedExposureLine?.let {
                                DetailRow(label = stringResource(R.string.details_lens_settings), value = it)
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.details_no_exif),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (hasUltraHdrGainmap || details.isUltraHdr) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("details_hdr_toggle_row")
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(
                                        text = stringResource(R.string.details_hdr_switch_label),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.details_hdr_switch_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = hdrEnabled,
                                    onCheckedChange = onToggleHdr,
                                    modifier = Modifier.testTag("viewer_hdr_toggle")
                                )
                            }
                        } else {
                            DetailRow(
                                label = stringResource(R.string.details_dynamic_range),
                                value = stringResource(R.string.details_sdr_format)
                            )
                        }
                    }
                }
            }
        }

        // Section 3: File Information
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = stringResource(R.string.details_file_info),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                DetailRow(label = stringResource(R.string.details_filename), value = photo.displayName)
                DetailRow(label = stringResource(R.string.details_folder), value = photo.folderPath)

                val w = details?.width?.takeIf { it > 0 } ?: photo.width
                val h = details?.height?.takeIf { it > 0 } ?: photo.height
                val resolutionText = if (w > 0 && h > 0) "$w × $h px" else null
                val summaryLine = listOfNotNull(
                    resolutionText,
                    Formatters.formatFileSize(photo.sizeBytes),
                    Formatters.formatMimeShort(photo.mimeType)
                ).joinToString("  •  ")
                DetailRow(
                    label = "${stringResource(R.string.details_dimensions)} & ${stringResource(R.string.details_size)}",
                    value = summaryLine
                )
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
