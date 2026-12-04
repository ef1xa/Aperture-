package com.example.ui

import android.os.Build
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HdrOff
import androidx.compose.material.icons.filled.HdrOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.DecodedViewerPhoto
import com.example.data.HdrImageUtils
import com.example.data.PhotoExifDetails
import com.example.data.PhotoItem
import com.example.data.PhotoSource
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoViewerOverlay(
    photos: List<PhotoItem>,
    initialPhotoId: String,
    inspectedExif: PhotoExifDetails?,
    isLoadingExif: Boolean,
    hdrViewingEnabled: Boolean,
    onToggleHdrViewing: () -> Unit,
    onOpenEditor: (PhotoItem) -> Unit,
    onClose: () -> Unit,
    onShare: (PhotoItem) -> Unit,
    onExportToGooglePhotos: (PhotoItem) -> Unit = {},
    onRequestDelete: (PhotoItem) -> Unit,
    onOpenMaps: (latitude: Double, longitude: Double, label: String) -> Unit,
    onNavigateMaps: (latitude: Double, longitude: Double) -> Unit,
    onRequestExif: (PhotoItem) -> Unit
) {
    if (photos.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    val context = LocalContext.current
    val activity = remember(context) { HdrImageUtils.findActivity(context) }
    val displayHdrCaps = remember(context) { HdrImageUtils.queryDisplayHdrCapabilities(context) }

    val initialIndex = remember(photos, initialPhotoId) {
        photos.indexOfFirst { it.id == initialPhotoId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { photos.size })
    var showChrome by remember { mutableStateOf(true) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    val gainmapDetectedById = remember { mutableStateMapOf<String, Boolean>() }
    val gainmapBoostById = remember { mutableStateMapOf<String, String?>() }

    BackHandler {
        if (showDetailsSheet) {
            showDetailsSheet = false
        } else {
            onClose()
        }
    }

    val currentPhoto = photos.getOrElse(pagerState.currentPage) { photos.first() }
    val activeExif = inspectedExif?.takeIf { it.photoId == currentPhoto.id }
    val currentHasUltraHdr = !currentPhoto.isVideo && (
        gainmapDetectedById[currentPhoto.id] == true || activeExif?.isUltraHdr == true
    )
    val currentHdrBoostLabel = gainmapBoostById[currentPhoto.id] ?: activeExif?.hdrBoostLabel

    // Dynamically enable Android 14+ COLOR_MODE_HDR only when viewing an Ultra HDR image with HDR enabled
    DisposableEffect(activity, hdrViewingEnabled, currentPhoto.id, currentHasUltraHdr, currentPhoto.isVideo) {
        val enableHdr = hdrViewingEnabled && !currentPhoto.isVideo && currentHasUltraHdr
        HdrImageUtils.applyWindowHdrMode(activity, enableHdr)
        onDispose {
            HdrImageUtils.applyWindowHdrMode(activity, false)
        }
    }

    LaunchedEffect(currentPhoto.id) {
        onRequestExif(currentPhoto)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("photo_viewer_overlay")
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val photo = photos[page]
            if (photo.isVideo) {
                VideoPlayerPage(
                    video = photo,
                    isCurrentPage = page == pagerState.currentPage,
                    showChrome = showChrome,
                    pausePlayback = showDetailsSheet,
                    onTapToggleChrome = { showChrome = !showChrome },
                    onPullUpDetails = { showDetailsSheet = true }
                )
            } else {
                ZoomablePhotoPage(
                    photo = photo,
                    isCurrentPage = page == pagerState.currentPage,
                    hdrViewingEnabled = hdrViewingEnabled,
                    onGainmapDetected = { id, hasGainmap, boostLabel ->
                        gainmapDetectedById[id] = hasGainmap
                        if (boostLabel != null) {
                            gainmapBoostById[id] = boostLabel
                        }
                    },
                    onTapToggleChrome = { showChrome = !showChrome },
                    onPullUpDetails = { showDetailsSheet = true }
                )
            }
        }

        // Top translucent bar
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("viewer_back_button")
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
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = Formatters.formatDateTime(
                            activeExif?.dateTakenMillis ?: currentPhoto.effectiveOriginalTimestampMillis
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${currentPhoto.folderPath}  •  ${pagerState.currentPage + 1} of ${photos.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!currentPhoto.isVideo) {
                    HdrToggleButton(
                        hdrViewingEnabled = hdrViewingEnabled,
                        hasUltraHdr = currentHasUltraHdr,
                        hdrBoostLabel = currentHdrBoostLabel,
                        onToggle = onToggleHdrViewing
                    )
                }

                IconButton(
                    onClick = { showDetailsSheet = true },
                    modifier = Modifier.testTag("viewer_top_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = stringResource(R.string.action_details),
                        tint = Color.White
                    )
                }
            }
        }

        // Bottom pull-up handle + labeled action bar
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.86f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Interactive pull-up cue pill
                Surface(
                    onClick = { showDetailsSheet = true },
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.14f),
                    contentColor = Color.White,
                    modifier = Modifier.testTag("viewer_pull_up_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (activeExif?.hasLocation == true) {
                                activeExif.locationLabel ?: stringResource(R.string.viewer_pull_up_hint)
                            } else {
                                stringResource(R.string.viewer_pull_up_hint)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LightboxActionItem(
                        icon = Icons.Filled.Share,
                        label = "Share",
                        testTag = "viewer_share_button",
                        onClick = { onShare(currentPhoto) }
                    )

                    if (!currentPhoto.isVideo) {
                        LightboxActionItem(
                            icon = Icons.Filled.Tune,
                            label = stringResource(R.string.action_edit),
                            testTag = "viewer_edit_button",
                            onClick = { onOpenEditor(currentPhoto) }
                        )
                    }

                    LightboxActionItem(
                        icon = Icons.Filled.CloudUpload,
                        label = stringResource(R.string.action_export_google_photos_short),
                        testTag = "viewer_export_google_photos_button",
                        onClick = { onExportToGooglePhotos(currentPhoto) }
                    )

                    if (activeExif != null && activeExif.hasLocation) {
                        LightboxActionItem(
                            icon = Icons.Filled.LocationOn,
                            label = stringResource(R.string.action_maps_short),
                            testTag = "viewer_maps_button",
                            onClick = {
                                onOpenMaps(
                                    activeExif.latitude!!,
                                    activeExif.longitude!!,
                                    activeExif.locationLabel ?: currentPhoto.displayName
                                )
                            }
                        )
                    }

                    LightboxActionItem(
                        icon = Icons.Filled.Info,
                        label = "About",
                        testTag = "viewer_info_button",
                        onClick = { showDetailsSheet = true }
                    )

                    LightboxActionItem(
                        icon = Icons.Filled.DeleteOutline,
                        label = stringResource(R.string.action_delete),
                        testTag = "viewer_delete_button",
                        onClick = { onRequestDelete(currentPhoto) }
                    )
                }
            }
        }
    }

    if (showDetailsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDetailsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            PhotoDetailsSheet(
                photo = currentPhoto,
                exif = activeExif,
                isLoading = isLoadingExif,
                isUltraHdr = currentHasUltraHdr,
                hdrBoostLabel = currentHdrBoostLabel,
                hdrViewingEnabled = hdrViewingEnabled,
                displaySupportsHdr = displayHdrCaps.displaySupportsHdr,
                onExportToGooglePhotos = {
                    showDetailsSheet = false
                    onExportToGooglePhotos(currentPhoto)
                },
                onOpenMaps = { lat, lng ->
                    onOpenMaps(lat, lng, activeExif?.locationLabel ?: currentPhoto.displayName)
                },
                onNavigateMaps = { lat, lng ->
                    onNavigateMaps(lat, lng)
                }
            )
        }
    }
}

@Composable
private fun ZoomablePhotoPage(
    photo: PhotoItem,
    isCurrentPage: Boolean,
    hdrViewingEnabled: Boolean,
    onGainmapDetected: (photoId: String, hasGainmap: Boolean, boostLabel: String?) -> Unit,
    onTapToggleChrome: () -> Unit,
    onPullUpDetails: () -> Unit
) {
    val context = LocalContext.current
    val pullUpThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    var scale by remember(photo.id) { mutableFloatStateOf(1f) }
    var offset by remember(photo.id) { mutableStateOf(Offset.Zero) }
    var isActivelyTransforming by remember(photo.id) { mutableStateOf(false) }
    var pullUpOffsetY by remember(photo.id) { mutableFloatStateOf(0f) }
    var decodedHdrPhoto by remember(photo.id) { mutableStateOf<DecodedViewerPhoto?>(null) }

    val animatedScale by animateFloatAsState(
        targetValue = scale,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = if (isActivelyTransforming) Spring.StiffnessHigh else 230f
        ),
        label = "viewerZoomScale"
    )
    val animatedOffset by animateOffsetAsState(
        targetValue = offset,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = if (isActivelyTransforming) Spring.StiffnessHigh else 230f
        ),
        label = "viewerZoomOffset"
    )
    val animatedPullUpY by animateFloatAsState(
        targetValue = pullUpOffsetY,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f),
        label = "pullUpRubberBand"
    )

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage && (scale != 1f || pullUpOffsetY != 0f)) {
            isActivelyTransforming = false
            scale = 1f
            offset = Offset.Zero
            pullUpOffsetY = 0f
        }
    }

    // On Android 14+, decode with ImageDecoder to preserve Ultra HDR gainmaps for native HDR display
    LaunchedEffect(photo.id, isCurrentPage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && isCurrentPage) {
            val decoded = HdrImageUtils.decodeUltraHdrAwareBitmap(context, photo.uri)
            decodedHdrPhoto = decoded
            if (decoded != null) {
                onGainmapDetected(photo.id, decoded.hasGainmap, decoded.gainmapBoostLabel)
            }
        } else if (!isCurrentPage) {
            decodedHdrPhoto = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(photo.id) {
                detectTapGestures(
                    onTap = { onTapToggleChrome() },
                    onDoubleTap = { tapOffset ->
                        isActivelyTransforming = false
                        if (scale > 1.1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            val targetScale = 2.4f
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f
                            val maxOffsetX = (size.width * (targetScale - 1f)) / 2f
                            val maxOffsetY = (size.height * (targetScale - 1f)) / 2f
                            val targetOffsetX = ((centerX - tapOffset.x) * (targetScale - 1f))
                                .coerceIn(-maxOffsetX, maxOffsetX)
                            val targetOffsetY = ((centerY - tapOffset.y) * (targetScale - 1f))
                                .coerceIn(-maxOffsetY, maxOffsetY)
                            scale = targetScale
                            offset = Offset(targetOffsetX, targetOffsetY)
                        }
                    }
                )
            }
            .pointerInput(photo.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var totalDx = 0f
                    var totalDy = 0f
                    var isVerticalPullUp = false
                    var triggeredPullUp = false

                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()

                        if (pointerCount >= 2 || scale > 1.02f) {
                            isActivelyTransforming = true
                            pullUpOffsetY = 0f
                            val oldScale = scale
                            val newScale = (oldScale * zoomChange).coerceIn(0.88f, 5f)
                            scale = newScale
                            if (newScale > 1.01f) {
                                val centroid = event.calculateCentroid(useCurrent = true)
                                val zoomRatio = if (oldScale > 0f) newScale / oldScale else 1f
                                val centerOffset = if (centroid.x.isFinite() && centroid.y.isFinite()) {
                                    Offset(centroid.x - size.width / 2f, centroid.y - size.height / 2f)
                                } else {
                                    Offset.Zero
                                }
                                val zoomedOffset = (offset - centerOffset) * zoomRatio + centerOffset + panChange
                                val maxOffsetX = (size.width * (newScale - 1f)) / 2f
                                val maxOffsetY = (size.height * (newScale - 1f)) / 2f
                                offset = Offset(
                                    x = zoomedOffset.x.coerceIn(-maxOffsetX, maxOffsetX),
                                    y = zoomedOffset.y.coerceIn(-maxOffsetY, maxOffsetY)
                                )
                            } else {
                                offset = Offset.Zero
                            }
                            if (pointerCount >= 2 || scale > 1.02f) {
                                event.changes.forEach { it.consume() }
                            }
                        } else if (pointerCount == 1) {
                            totalDx += panChange.x
                            totalDy += panChange.y

                            // Lock into vertical pull-up only when gesture is clearly upward (never blocking HorizontalPager)
                            if (!isVerticalPullUp && totalDy < -18f && abs(totalDy) > abs(totalDx) * 1.35f) {
                                isVerticalPullUp = true
                            }

                            if (isVerticalPullUp) {
                                pullUpOffsetY = (totalDy * 0.35f).coerceIn(-110f, 0f)
                                event.changes.forEach { it.consume() }
                                if (!triggeredPullUp && totalDy < -pullUpThresholdPx) {
                                    triggeredPullUp = true
                                    onPullUpDetails()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    isActivelyTransforming = false
                    if (scale < 1f) {
                        scale = 1f
                        offset = Offset.Zero
                    }
                    pullUpOffsetY = 0f
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val displayScale = if (isActivelyTransforming) scale else animatedScale
        val displayOffset = if (isActivelyTransforming) offset else animatedOffset
        val transformModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = displayScale
                scaleY = displayScale
                translationX = displayOffset.x
                translationY = displayOffset.y + animatedPullUpY
            }

        val activeHdrBitmap = decodedHdrPhoto?.takeIf { it.hasGainmap && hdrViewingEnabled }?.bitmap
        if (activeHdrBitmap != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Native hardware-accelerated ImageView renders Android 14+ Ultra HDR gainmaps at full dynamic range
            AndroidView(
                factory = { viewContext ->
                    ImageView(viewContext).apply {
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        adjustViewBounds = false
                    }
                },
                update = { imageView ->
                    imageView.setImageBitmap(activeHdrBitmap)
                    imageView.contentDescription = photo.displayName
                },
                modifier = transformModifier
            )
        } else {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(photo.uri)
                    .crossfade(true)
                    .build(),
                contentDescription = photo.displayName,
                contentScale = ContentScale.Fit,
                modifier = transformModifier
            )
        }
    }
}

@Composable
private fun LightboxActionItem(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotoDetailsSheet(
    photo: PhotoItem,
    exif: PhotoExifDetails?,
    isLoading: Boolean,
    isUltraHdr: Boolean,
    hdrBoostLabel: String?,
    hdrViewingEnabled: Boolean,
    displaySupportsHdr: Boolean,
    onExportToGooglePhotos: () -> Unit,
    onOpenMaps: (latitude: Double, longitude: Double) -> Unit,
    onNavigateMaps: (latitude: Double, longitude: Double) -> Unit
) {
    val effectiveTakenMillis = exif?.dateTakenMillis?.takeIf { it > 0L }
        ?: photo.effectiveOriginalTimestampMillis

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .testTag("photo_details_sheet")
    ) {
        // 1. Prominent Date & Time Taken Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CalendarToday,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(
                    if (photo.isVideo) R.string.details_recorded_on else R.string.details_taken_on
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = Formatters.formatFullDateTime(effectiveTakenMillis),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(16.dp))

        // 2. Mini-Map & Navigate in Google Maps (shown whenever GPS coordinates are present)
        if (exif != null && exif.hasLocation) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    LocationMiniMap(
                        latitude = exif.latitude!!,
                        longitude = exif.longitude!!,
                        placeLabel = exif.locationLabel,
                        coordinatesText = exif.formattedCoordinates.orEmpty(),
                        onClickMap = { onOpenMaps(exif.latitude, exif.longitude) }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = exif.locationLabel?.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.details_location),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = exif.formattedCoordinates.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { onNavigateMaps(exif.latitude, exif.longitude) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("details_navigate_google_maps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Navigation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_navigate_maps))
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { onOpenMaps(exif.latitude, exif.longitude) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("details_open_google_maps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_open_maps))
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 3. Device Taken On + Camera Exposure Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = if (photo.isVideo) "Reading video & location metadata…" else "Reading device & location EXIF…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (photo.isVideo) Icons.Filled.Videocam else Icons.Filled.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    if (photo.isVideo && exif?.formattedCamera == null) {
                                        R.string.details_video_specs
                                    } else {
                                        R.string.details_device_taken
                                    }
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = exif?.formattedCamera
                                    ?: if (photo.isVideo) {
                                        val dur = exif?.durationMillis?.takeIf { it > 0L } ?: photo.durationMillis
                                        if (dur > 0L) {
                                            "Video • ${Formatters.formatDuration(dur)}"
                                        } else {
                                            "Video"
                                        }
                                    } else {
                                        stringResource(R.string.details_unknown_device)
                                    },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            exif?.lensModel?.let { lens ->
                                Text(
                                    text = lens,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    val badges = buildList {
                        if (photo.isVideo) {
                            val dur = exif?.durationMillis?.takeIf { it > 0L } ?: photo.durationMillis
                            if (dur > 0L) add(Formatters.formatDuration(dur))
                            exif?.frameRate?.let { add(it) }
                            exif?.bitrateKbps?.takeIf { it > 0 }?.let { kbps ->
                                if (kbps >= 1000) {
                                    add(String.format(java.util.Locale.US, "%.1f Mbps", kbps / 1000.0))
                                } else {
                                    add("$kbps kbps")
                                }
                            }
                        } else {
                            exif?.fNumber?.let { add(it) }
                            exif?.exposureTime?.let { add(it) }
                            exif?.focalLength?.let { add(it) }
                            exif?.iso?.let { add("ISO $it") }
                        }
                    }
                    if (badges.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            badges.forEach { badge ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        // 4. File & On-Device Folder Info
        DetailInfoRow(
            icon = if (photo.isVideo) Icons.Filled.Videocam else Icons.Filled.Image,
            title = photo.displayName,
            subtitle = buildString {
                val w = exif?.width?.takeIf { it > 0 } ?: photo.width
                val h = exif?.height?.takeIf { it > 0 } ?: photo.height
                if (w > 0 && h > 0) {
                    if (!photo.isVideo) {
                        val mp = (w.toLong() * h.toLong()) / 1_000_000.0
                        if (mp >= 0.5) {
                            append(String.format("%.1f MP  •  ", mp))
                        }
                    }
                    append("$w × $h  •  ")
                }
                if (photo.isVideo) {
                    val dur = exif?.durationMillis?.takeIf { it > 0L } ?: photo.durationMillis
                    if (dur > 0L) {
                        append("${Formatters.formatDuration(dur)}  •  ")
                    }
                }
                append(Formatters.formatFileSize(photo.sizeBytes))
                append("  •  ${Formatters.formatMimeShort(photo.mimeType)}")
            }
        )

        if (!photo.isVideo) {
            DetailInfoRow(
                icon = if (isUltraHdr && hdrViewingEnabled) Icons.Filled.HdrOn else Icons.Filled.HdrOff,
                title = stringResource(R.string.details_dynamic_range),
                subtitle = buildString {
                    when {
                        isUltraHdr && hdrViewingEnabled -> append(stringResource(R.string.details_ultra_hdr_active))
                        isUltraHdr -> append(stringResource(R.string.details_ultra_hdr_sdr_mode))
                        else -> append(stringResource(R.string.details_sdr_format))
                    }
                    if (isUltraHdr && !hdrBoostLabel.isNullOrBlank()) {
                        append("  •  Peak $hdrBoostLabel")
                    }
                    if (displaySupportsHdr) {
                        append("  •  HDR display ready")
                    }
                }
            )
        }

        DetailInfoRow(
            icon = if (photo.source == PhotoSource.GOOGLE_PHOTOS) Icons.Filled.CloudDone else Icons.Filled.FolderOpen,
            title = if (photo.source == PhotoSource.GOOGLE_PHOTOS) {
                stringResource(R.string.details_source_google_photos)
            } else {
                "On device"
            },
            subtitle = photo.folderPath
        )

        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onExportToGooglePhotos,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("details_export_google_photos_button")
        ) {
            Icon(
                imageVector = Icons.Filled.CloudUpload,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_export_google_photos))
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HdrToggleButton(
    hdrViewingEnabled: Boolean,
    hasUltraHdr: Boolean,
    hdrBoostLabel: String?,
    onToggle: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isUltraActive = hasUltraHdr && hdrViewingEnabled
    val borderColor by animateColorAsState(
        targetValue = when {
            isUltraActive -> Color(0xFFFFD54F).copy(alpha = 0.9f)
            hdrViewingEnabled -> Color.White.copy(alpha = 0.42f)
            else -> Color.White.copy(alpha = 0.2f)
        },
        animationSpec = tween(220),
        label = "hdrBorderColor"
    )
    val dotColor by animateColorAsState(
        targetValue = when {
            isUltraActive -> Color(0xFFFFD54F)
            hdrViewingEnabled -> Color(0xFF81C784)
            else -> Color.White.copy(alpha = 0.32f)
        },
        animationSpec = tween(220),
        label = "hdrDotColor"
    )
    val contentTint by animateColorAsState(
        targetValue = when {
            isUltraActive -> Color(0xFFFFECB3)
            hdrViewingEnabled -> Color.White
            else -> Color.White.copy(alpha = 0.62f)
        },
        animationSpec = tween(220),
        label = "hdrContentTint"
    )

    val backgroundBrush = when {
        isUltraActive -> Brush.horizontalGradient(
            colors = listOf(
                Color(0xFFFFB300).copy(alpha = 0.34f),
                Color(0xFFFF6F00).copy(alpha = 0.24f)
            )
        )
        hdrViewingEnabled -> Brush.horizontalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.18f),
                Color.White.copy(alpha = 0.12f)
            )
        )
        else -> Brush.horizontalGradient(
            colors = listOf(
                Color.Black.copy(alpha = 0.48f),
                Color.Black.copy(alpha = 0.36f)
            )
        )
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .padding(end = 4.dp)
            .clip(RoundedCornerShape(50))
            .background(backgroundBrush)
            .border(width = 1.2.dp, color = borderColor, shape = RoundedCornerShape(50))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            }
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("viewer_hdr_toggle_button"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Icon(
                imageVector = if (hdrViewingEnabled) Icons.Filled.HdrOn else Icons.Filled.HdrOff,
                contentDescription = stringResource(R.string.hdr_toggle_cd),
                tint = contentTint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = when {
                    isUltraActive && !hdrBoostLabel.isNullOrBlank() -> "ULTRA HDR • $hdrBoostLabel"
                    isUltraActive -> "ULTRA HDR"
                    hdrViewingEnabled -> "HDR ON"
                    else -> "HDR OFF"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = contentTint,
                maxLines = 1
            )
        }
    }
}

