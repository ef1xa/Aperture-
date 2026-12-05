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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.HdrOff
import androidx.compose.material.icons.filled.HdrOn
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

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
    var showMapOverlay by remember { mutableStateOf(false) }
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
    val isImmersiveFullscreen = !showChrome && !showDetailsSheet && !showMapOverlay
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

    // Preload photo/video metadata (including GPS coordinates) so the Map action appears immediately
    LaunchedEffect(currentPhoto.id, mediaLocationVersion) {
        isLoadingDetails = true
        detailsForCurrentPhoto = runCatching { onLoadDetails(currentPhoto) }.getOrNull()
        isLoadingDetails = false
    }

    BackHandler(enabled = true) {
        when {
            showMapOverlay -> showMapOverlay = false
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

                    if (currentHasGainmap) {
                        HdrTogglePill(
                            enabled = hdrEnabled,
                            onToggle = { hdrEnabled = !hdrEnabled },
                            modifier = Modifier.padding(end = 4.dp)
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
                }
            }
        }

        // Bottom translucent action bar
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            val hasLocation = detailsForCurrentPhoto?.hasLocation == true
            val locationChipLabel = detailsForCurrentPhoto?.locationLabel?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.action_open_maps)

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
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Quick-access pill row: Location Map (when GPS exists), Print (for photos), and Swipe-up Details
                    if (!currentPhoto.isVideo || hasLocation) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 2.dp)
                        ) {
                            if (hasLocation) {
                                ViewerQuickPill(
                                    icon = Icons.Filled.LocationOn,
                                    label = locationChipLabel,
                                    highlighted = true,
                                    onClick = { showMapOverlay = true },
                                    tag = "viewer_quick_map_pill"
                                )
                            }
                            if (!currentPhoto.isVideo) {
                                ViewerQuickPill(
                                    icon = Icons.Filled.Print,
                                    label = stringResource(R.string.action_print),
                                    highlighted = false,
                                    onClick = { PhotoPrintHelper.printPhoto(context, currentPhoto) },
                                    tag = "viewer_quick_print_pill"
                                )
                                ViewerQuickPill(
                                    icon = Icons.Filled.KeyboardArrowUp,
                                    label = stringResource(R.string.viewer_pull_up_hint),
                                    highlighted = false,
                                    onClick = { showDetailsSheet = true },
                                    tag = "viewer_quick_details_pill"
                                )
                            }
                        }
                    }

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
                        if (onMoveToVault != null) {
                            ViewerBottomActionButton(
                                icon = Icons.Filled.Lock,
                                label = stringResource(R.string.action_lock_short),
                                onClick = { onMoveToVault(currentPhoto) },
                                tag = "viewer_lock_button"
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

        // Full-screen interactive Map Overlay for current photo/video
        val activeDetails = detailsForCurrentPhoto
        if (showMapOverlay && activeDetails != null && activeDetails.hasLocation) {
            val lat = activeDetails.latitude!!
            val lng = activeDetails.longitude!!
            val mapLabel = activeDetails.locationLabel?.takeIf { it.isNotBlank() } ?: currentPhoto.displayName
            PhotoMapOverlay(
                photoTitle = currentPhoto.displayName,
                capturedDateText = Formatters.formatDateTime(
                    activeDetails.dateTakenMillis ?: currentPhoto.effectiveOriginalTimestampMillis
                ),
                latitude = lat,
                longitude = lng,
                placeLabel = activeDetails.locationLabel,
                coordinatesText = activeDetails.formattedCoordinates ?: "",
                onOpenInExternalMaps = {
                    Formatters.openLocationInGoogleMaps(context, lat, lng, mapLabel)
                },
                onNavigateInMaps = {
                    Formatters.navigateInGoogleMaps(context, lat, lng)
                },
                onClose = { showMapOverlay = false }
            )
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
                hdrActive = hdrEnabled && currentHasGainmap,
                hasMediaLocationPermission = hasMediaLocationPermission,
                onRequestMediaLocationPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        mediaLocationPermissionLauncher.launch(Manifest.permission.ACCESS_MEDIA_LOCATION)
                    }
                },
                onPrintPhoto = {
                    showDetailsSheet = false
                    PhotoPrintHelper.printPhoto(context, currentPhoto)
                },
                onOpenInteractiveMap = {
                    showDetailsSheet = false
                    showMapOverlay = true
                },
                onOpenInMaps = { lat, lng, label ->
                    Formatters.openLocationInGoogleMaps(context, lat, lng, label)
                },
                onNavigateInMaps = { lat, lng ->
                    Formatters.navigateInGoogleMaps(context, lat, lng)
                }
            )
        }
    }
}

@Composable
private fun ViewerQuickPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Surface(
            shape = CircleShape,
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
            } else {
                Color.White.copy(alpha = 0.14f)
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.White.copy(alpha = 0.22f)
                }
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (highlighted) MaterialTheme.colorScheme.onPrimary else Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (highlighted) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.92f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HdrTogglePill(
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container = if (enabled) {
        Color(0xFFF59E0B).copy(alpha = 0.24f)
    } else {
        Color.White.copy(alpha = 0.14f)
    }
    val borderColor = if (enabled) {
        Color(0xFFFBBF24).copy(alpha = 0.85f)
    } else {
        Color.White.copy(alpha = 0.35f)
    }
    val contentTint = if (enabled) {
        Color(0xFFFDE68A)
    } else {
        Color.White.copy(alpha = 0.85f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width = 88.dp, height = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onToggle)
            .testTag("viewer_hdr_toggle")
    ) {
        Surface(
            shape = CircleShape,
            color = container,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Icon(
                    imageVector = if (enabled) Icons.Filled.HdrOn else Icons.Filled.HdrOff,
                    contentDescription = stringResource(R.string.hdr_toggle_cd),
                    tint = contentTint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(if (enabled) R.string.hdr_badge_on else R.string.hdr_badge_off),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = contentTint
                )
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
            AppLogger.d(AppLogCategory.MEDIA, "PhotoViewer", "Ultra HDR active for ${photo.displayName}")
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
                    model = remember(photo.uri) {
                        ImageRequest.Builder(context)
                            .data(photo.uri)
                            .crossfade(false)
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
    hdrActive: Boolean,
    hasMediaLocationPermission: Boolean,
    onRequestMediaLocationPermission: () -> Unit,
    onPrintPhoto: () -> Unit,
    onOpenInteractiveMap: () -> Unit,
    onOpenInMaps: (Double, Double, String) -> Unit,
    onNavigateInMaps: (Double, Double) -> Unit
) {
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
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.details_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!photo.isVideo) {
                FilledTonalButton(
                    onClick = onPrintPhoto,
                    shape = CircleShape,
                    modifier = Modifier.testTag("details_print_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Print,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_print_photo))
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        val effectiveDateMillis = details?.dateTakenMillis ?: photo.effectiveOriginalTimestampMillis
        DetailRow(
            label = stringResource(
                if (photo.isVideo) R.string.details_recorded_on else R.string.details_taken_on
            ),
            value = Formatters.formatFullDateTime(effectiveDateMillis)
        )

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(modifier = Modifier.height(12.dp))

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
        if (w > 0 && h > 0) {
            DetailRow(
                label = stringResource(R.string.details_dimensions),
                value = "$w × $h px"
            )
        }
        DetailRow(
            label = stringResource(R.string.details_size),
            value = Formatters.formatFileSize(photo.sizeBytes)
        )
        DetailRow(
            label = stringResource(R.string.details_type),
            value = Formatters.formatMimeShort(photo.mimeType)
        )

        if (!photo.isVideo && details != null) {
            DetailRow(
                label = stringResource(R.string.details_dynamic_range),
                value = when {
                    details.isUltraHdr && hdrActive -> stringResource(R.string.details_ultra_hdr_active)
                    details.isUltraHdr -> stringResource(R.string.details_ultra_hdr_sdr_mode)
                    else -> stringResource(R.string.details_sdr_format)
                }
            )
        }

        if (isLoading) {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(
                    text = "Reading metadata…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (details != null) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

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
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.details_location),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))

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
                    onClickMap = onOpenInteractiveMap
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilledTonalButton(
                        onClick = onOpenInteractiveMap,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("details_open_interactive_map_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.action_interactive_map),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onOpenInMaps(lat, lng, mapLabel) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("details_open_external_maps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.action_maps_short),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { onNavigateInMaps(lat, lng) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("details_navigate_maps_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Directions,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_navigate_maps))
                }
            } else if (!hasMediaLocationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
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
                    }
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
