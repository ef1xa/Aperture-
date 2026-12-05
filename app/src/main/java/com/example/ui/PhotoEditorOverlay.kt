package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PhotoItem
import com.example.editor.AdjustTool
import com.example.editor.CropAspectRatio
import com.example.editor.DrawStroke
import com.example.editor.NormalizedCropRect
import com.example.editor.NormalizedPoint
import com.example.editor.OfflinePhotoEditorEngine
import com.example.editor.PhotoEditRecipe
import com.example.editor.PhotoFilterPreset
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EditorTab(val label: String, val icon: ImageVector) {
    ADJUST("Adjust", Icons.Filled.Tune),
    FILTERS("Filters", Icons.Filled.Palette),
    CROP("Crop", Icons.Filled.Crop),
    MARKUP("Markup", Icons.Filled.Brush)
}

@Composable
fun PhotoEditorOverlay(
    photo: PhotoItem,
    onSave: (PhotoEditRecipe, (Uri?) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var baseBitmap by remember(photo.id) { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember(photo.id) { mutableStateOf<Bitmap?>(null) }
    var filterThumbnails by remember(photo.id) { mutableStateOf<Map<PhotoFilterPreset, Bitmap>>(emptyMap()) }
    var isSaving by remember { mutableStateOf(false) }
    var isAutoEnhancing by remember { mutableStateOf(false) }
    var isAutoEnhanced by remember(photo.id) { mutableStateOf(false) }
    var preAutoEnhanceRecipe by remember(photo.id) { mutableStateOf<PhotoEditRecipe?>(null) }
    var editorToastMessage by remember(photo.id) { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var isComparingOriginal by remember { mutableStateOf(false) }

    var activeTab by remember { mutableStateOf(EditorTab.ADJUST) }
    var selectedAdjustTool by remember { mutableStateOf(AdjustTool.EXPOSURE) }

    var selectedBrushColor by remember { mutableStateOf(Color(0xFFEF4444)) }
    var brushWidthFraction by remember { mutableFloatStateOf(0.012f) }
    var isHighlighter by remember { mutableStateOf(false) }

    var recipe by remember(photo.id) { mutableStateOf(PhotoEditRecipe()) }
    var dragBaselineRecipe by remember(photo.id) { mutableStateOf<PhotoEditRecipe?>(null) }
    val undoStack = remember(photo.id) { mutableStateListOf<PhotoEditRecipe>() }
    val redoStack = remember(photo.id) { mutableStateListOf<PhotoEditRecipe>() }

    // GPU-accelerated zoom & pan state for the editor canvas (1x..5x)
    val scaleAnim = remember(photo.id) { Animatable(PhotoZoomMath.MIN_SETTLED_SCALE) }
    val offsetAnim = remember(photo.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var activeZoomJob by remember(photo.id) { mutableStateOf<Job?>(null) }
    val zoomSpringFloat = remember {
        spring<Float>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
    }
    val zoomSpringOffset = remember {
        spring<Offset>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
    }
    val zoomFlingDecay = remember { exponentialDecay<Offset>(frictionMultiplier = 2.6f) }

    fun animateZoomTo(targetScale: Float, targetOffset: Offset) {
        activeZoomJob?.cancel()
        activeZoomJob = scope.launch {
            offsetAnim.updateBounds(lowerBound = null, upperBound = null)
            launch { scaleAnim.animateTo(targetScale, zoomSpringFloat) }
            launch { offsetAnim.animateTo(targetOffset, zoomSpringOffset) }
        }
    }

    val hasAnyEdits = recipe.hasEdits()

    LaunchedEffect(editorToastMessage) {
        if (editorToastMessage != null) {
            delay(1800L)
            editorToastMessage = null
        }
    }

    // Automatically return to 1x when switching to Crop so crop handles stay full-frame & unobstructed.
    LaunchedEffect(activeTab) {
        if (activeTab == EditorTab.CROP && (scaleAnim.value > 1.01f || offsetAnim.value != Offset.Zero)) {
            animateZoomTo(PhotoZoomMath.MIN_SETTLED_SCALE, Offset.Zero)
        }
    }

    fun pushRecipeUpdate(nextRecipe: PhotoEditRecipe, recordUndo: Boolean = true) {
        dragBaselineRecipe = null
        if (nextRecipe == recipe) return
        if (recordUndo) {
            undoStack.add(recipe)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
        recipe = nextRecipe
    }

    fun updateRecipeDuringDrag(nextRecipe: PhotoEditRecipe) {
        if (dragBaselineRecipe == null) {
            dragBaselineRecipe = recipe
        }
        recipe = nextRecipe
    }

    fun commitRecipeDrag() {
        val base = dragBaselineRecipe
        dragBaselineRecipe = null
        if (base != null && base != recipe) {
            undoStack.add(base)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
    }

    fun performUndo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.add(recipe)
        recipe = prev
        if (!prev.hasToneOrColorEdits()) {
            isAutoEnhanced = false
            preAutoEnhanceRecipe = null
        }
    }

    fun performRedo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.add(recipe)
        recipe = next
    }

    LaunchedEffect(photo.id, photo.uri) {
        val decoded = OfflinePhotoEditorEngine.decodeBaseBitmap(
            context = context,
            uri = photo.uri,
            maxEdgePx = OfflinePhotoEditorEngine.PREVIEW_MAX_EDGE_PX
        )
        baseBitmap = decoded
        previewBitmap = decoded
    }

    // Never call Bitmap.recycle() manually on bitmaps displayed by Jetpack Compose:
    // HWUI RenderThread may still read the previous frame asynchronously; Android's GC +
    // NativeAllocationRegistry safely reclaims unreferenced bitmaps without native crashes.
    LaunchedEffect(baseBitmap) {
        val src = baseBitmap ?: return@LaunchedEffect
        val thumbs = try {
            OfflinePhotoEditorEngine.generateFilterThumbnails(src)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (err: Throwable) {
            AppLogger.e(AppLogCategory.PHOTO_EDITOR, "PhotoEditor", "Failed to generate filter thumbnails", err)
            emptyMap()
        }
        filterThumbnails = thumbs
    }

    LaunchedEffect(baseBitmap, recipe, activeTab == EditorTab.CROP) {
        val src = baseBitmap ?: return@LaunchedEffect
        val applyCrop = activeTab != EditorTab.CROP
        val rendered = try {
            OfflinePhotoEditorEngine.renderBitmap(
                baseBitmap = src,
                recipe = recipe,
                applyCropRect = applyCrop,
                includeStrokes = activeTab != EditorTab.CROP
            )
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (err: Throwable) {
            AppLogger.e(AppLogCategory.PHOTO_EDITOR, "PhotoEditor", "Failed to render preview bitmap", err)
            null
        }
        if (rendered != null && !rendered.isRecycled) {
            previewBitmap = rendered
        }
    }

    fun requestExit() {
        if (isSaving) return
        if (hasAnyEdits) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    BackHandler(enabled = true) {
        requestExit()
    }

    Surface(
        color = Color(0xFF0B0D10),
        contentColor = Color.White,
        modifier = modifier
            .fillMaxSize()
            .testTag("photo_editor_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Toolbar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = { requestExit() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("editor_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = { performUndo() },
                    enabled = undoStack.isNotEmpty() && !isSaving,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("editor_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.editor_undo),
                        tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f)
                    )
                }

                IconButton(
                    onClick = { performRedo() },
                    enabled = redoStack.isNotEmpty() && !isSaving,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("editor_redo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = stringResource(R.string.editor_redo),
                        tint = if (redoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.35f)
                    )
                }

                IconButton(
                    onClick = {
                        isAutoEnhanced = false
                        preAutoEnhanceRecipe = null
                        pushRecipeUpdate(PhotoEditRecipe(), recordUndo = true)
                    },
                    enabled = hasAnyEdits && !isSaving,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("editor_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.editor_reset),
                        tint = if (hasAnyEdits) Color.White else Color.White.copy(alpha = 0.35f)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                Button(
                    onClick = {
                        if (isSaving) return@Button
                        isSaving = true
                        onSave(recipe) { _ ->
                            isSaving = false
                            onDismiss()
                        }
                    },
                    enabled = !isSaving && baseBitmap != null,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("editor_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.editor_saving))
                    } else {
                        Text(stringResource(R.string.editor_save_copy))
                    }
                }
            }

            // Center Image Canvas with GPU Zoom & Pan support
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                val displayedBitmap = if (isComparingOriginal) baseBitmap else previewBitmap
                if (displayedBitmap == null || displayedBitmap.isRecycled) {
                    CircularProgressIndicator(color = Color.White)
                } else {
                    val displayedImageBitmap = remember(displayedBitmap) {
                        displayedBitmap.asImageBitmap()
                    }
                    BoxWithConstraints(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .testTag("editor_zoom_canvas")
                    ) {
                        val density = LocalDensity.current
                        val containerW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                        val containerH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                        val bmpW = displayedBitmap.width.coerceAtLeast(1).toFloat()
                        val bmpH = displayedBitmap.height.coerceAtLeast(1).toFloat()
                        val bmpAspect = bmpW / bmpH
                        val (renderW, renderH) = PhotoZoomMath.computeFittedImageSize(
                            containerWidth = containerW,
                            containerHeight = containerH,
                            imageWidth = bmpW,
                            imageHeight = bmpH
                        )

                        // Keep zoom pan bounds valid on orientation changes, crops, or 90-degree rotations
                        LaunchedEffect(containerW, containerH, renderW, renderH) {
                            val clamped = PhotoZoomMath.clampOffset(
                                rawOffset = offsetAnim.value,
                                scale = scaleAnim.value,
                                containerWidth = containerW,
                                containerHeight = containerH,
                                fittedWidth = renderW,
                                fittedHeight = renderH
                            )
                            if (clamped != offsetAnim.value) {
                                offsetAnim.snapTo(clamped)
                            }
                        }

                        val activeMarkupPoints = remember(photo.id) { mutableStateListOf<NormalizedPoint>() }
                        val latestBrushColor by rememberUpdatedState(selectedBrushColor)
                        val latestBrushWidth by rememberUpdatedState(brushWidthFraction)
                        val latestIsHighlighter by rememberUpdatedState(isHighlighter)
                        val latestCropRect by rememberUpdatedState(recipe.cropRect)
                        val latestRecipe by rememberUpdatedState(recipe)

                        val isZoomEnabled = activeTab != EditorTab.CROP
                        val isMarkupActive = !isComparingOriginal && activeTab == EditorTab.MARKUP

                        val zoomGestureModifier = if (isZoomEnabled && !isMarkupActive) {
                            Modifier
                                .pointerInput(photo.id, containerW, containerH, renderW, renderH) {
                                    detectTapGestures(
                                        onDoubleTap = { tapOffset ->
                                            val (targetScale, targetOffset) = PhotoZoomMath.computeDoubleTapTarget(
                                                currentScale = scaleAnim.value,
                                                tapOffset = tapOffset,
                                                containerWidth = containerW,
                                                containerHeight = containerH,
                                                fittedWidth = renderW,
                                                fittedHeight = renderH
                                            )
                                            animateZoomTo(targetScale, targetOffset)
                                        }
                                    )
                                }
                                .pointerInput(photo.id, containerW, containerH, renderW, renderH) {
                                    awaitEachGesture {
                                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                                        activeZoomJob?.cancel()

                                        var liveScale = scaleAnim.value.takeIf { it.isFinite() && it > 0f }
                                            ?: PhotoZoomMath.MIN_SETTLED_SCALE
                                        var liveOffset = offsetAnim.value
                                        var didTransform = false
                                        var wasMultiTouch = false
                                        val velocityTracker = VelocityTracker()
                                        velocityTracker.addPosition(firstDown.uptimeMillis, firstDown.position)

                                        do {
                                            val event = awaitPointerEvent()
                                            val pressedChanges = event.changes.filter { it.pressed }
                                            val activePointers = pressedChanges.size
                                            if (activePointers == 0) break
                                            if (activePointers > 1) wasMultiTouch = true

                                            val shouldTransform = activePointers > 1 || liveScale > 1.02f
                                            if (shouldTransform) {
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
                                                    containerWidth = containerW,
                                                    containerHeight = containerH,
                                                    fittedWidth = renderW,
                                                    fittedHeight = renderH
                                                )
                                                liveScale = nextScale
                                                liveOffset = nextOffset
                                                didTransform = true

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
                                            }
                                        } while (event.changes.any { it.pressed })

                                        if (didTransform) {
                                            val endScale = liveScale
                                            val settledScale = endScale.coerceIn(
                                                PhotoZoomMath.MIN_SETTLED_SCALE,
                                                PhotoZoomMath.MAX_SETTLED_SCALE
                                            )
                                            if (settledScale <= 1.02f) {
                                                animateZoomTo(PhotoZoomMath.MIN_SETTLED_SCALE, Offset.Zero)
                                            } else if (endScale != settledScale) {
                                                val clamped = PhotoZoomMath.clampOffset(
                                                    rawOffset = liveOffset,
                                                    scale = settledScale,
                                                    containerWidth = containerW,
                                                    containerHeight = containerH,
                                                    fittedWidth = renderW,
                                                    fittedHeight = renderH
                                                )
                                                animateZoomTo(settledScale, clamped)
                                            } else if (!wasMultiTouch) {
                                                val velocity = velocityTracker.calculateVelocity()
                                                val vx = velocity.x.takeIf { it.isFinite() } ?: 0f
                                                val vy = velocity.y.takeIf { it.isFinite() } ?: 0f
                                                if (vx * vx + vy * vy > 250f * 250f) {
                                                    val (bx, by) = PhotoZoomMath.computePanBounds(
                                                        scale = settledScale,
                                                        containerWidth = containerW,
                                                        containerHeight = containerH,
                                                        fittedWidth = renderW,
                                                        fittedHeight = renderH
                                                    )
                                                    activeZoomJob = scope.launch {
                                                        offsetAnim.updateBounds(
                                                            lowerBound = Offset(-bx, -by),
                                                            upperBound = Offset(bx, by)
                                                        )
                                                        offsetAnim.animateDecay(
                                                            initialVelocity = Offset(vx, vy),
                                                            animationSpec = zoomFlingDecay
                                                        )
                                                        offsetAnim.updateBounds(lowerBound = null, upperBound = null)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                        } else if (isMarkupActive) {
                            // Unified Markup + 2-finger Zoom/Pan gesture handler:
                            // 1 finger draws strokes accurately under the active zoom transform;
                            // 2 fingers pinch-to-zoom and pan the canvas smoothly.
                            Modifier.pointerInput(photo.id, containerW, containerH, renderW, renderH) {
                                awaitEachGesture {
                                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                                    activeZoomJob?.cancel()

                                    var liveScale = scaleAnim.value.takeIf { it.isFinite() && it > 0f }
                                        ?: PhotoZoomMath.MIN_SETTLED_SCALE
                                    var liveOffset = offsetAnim.value
                                    var didMultiTouch = false
                                    var drawingStroke = false

                                    fun mapTouchToNormalized(pt: Offset): NormalizedPoint? {
                                        val norm = PhotoZoomMath.screenPointToNormalizedImagePoint(
                                            screenPoint = pt,
                                            scale = liveScale,
                                            offset = liveOffset,
                                            containerWidth = containerW,
                                            containerHeight = containerH,
                                            fittedWidth = renderW,
                                            fittedHeight = renderH,
                                            clampToImage = true
                                        ) ?: return null
                                        val crop = latestCropRect.normalized()
                                        return NormalizedPoint(
                                            x = crop.left + norm.first * crop.width,
                                            y = crop.top + norm.second * crop.height
                                        )
                                    }

                                    activeMarkupPoints.clear()
                                    val startNorm = mapTouchToNormalized(firstDown.position)
                                    if (startNorm != null) {
                                        activeMarkupPoints.add(startNorm)
                                        drawingStroke = true
                                    }

                                    do {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.filter { it.pressed }
                                        val activePointers = pressed.size
                                        if (activePointers == 0) break

                                        if (activePointers > 1) {
                                            if (!didMultiTouch) {
                                                didMultiTouch = true
                                                // Cancel any accidental short tap-start when user puts second finger down to pinch
                                                if (activeMarkupPoints.size <= 4) {
                                                    activeMarkupPoints.clear()
                                                    drawingStroke = false
                                                }
                                            }
                                            val zoomChange = event.calculateZoom()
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
                                                containerWidth = containerW,
                                                containerHeight = containerH,
                                                fittedWidth = renderW,
                                                fittedHeight = renderH
                                            )
                                            liveScale = nextScale
                                            liveOffset = nextOffset
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                offsetAnim.updateBounds(lowerBound = null, upperBound = null)
                                                scaleAnim.snapTo(nextScale)
                                                offsetAnim.snapTo(nextOffset)
                                            }
                                            event.changes.forEach { it.consume() }
                                        } else if (!didMultiTouch && drawingStroke) {
                                            val primary = pressed.first()
                                            if (primary.positionChanged()) {
                                                primary.consume()
                                                mapTouchToNormalized(primary.position)?.let { pt ->
                                                    activeMarkupPoints.add(pt)
                                                }
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })

                                    if (didMultiTouch) {
                                        val settledScale = liveScale.coerceIn(
                                            PhotoZoomMath.MIN_SETTLED_SCALE,
                                            PhotoZoomMath.MAX_SETTLED_SCALE
                                        )
                                        if (settledScale <= 1.02f) {
                                            animateZoomTo(PhotoZoomMath.MIN_SETTLED_SCALE, Offset.Zero)
                                        } else if (settledScale != liveScale) {
                                            val clamped = PhotoZoomMath.clampOffset(
                                                rawOffset = liveOffset,
                                                scale = settledScale,
                                                containerWidth = containerW,
                                                containerHeight = containerH,
                                                fittedWidth = renderW,
                                                fittedHeight = renderH
                                            )
                                            animateZoomTo(settledScale, clamped)
                                        }
                                    } else if (drawingStroke && activeMarkupPoints.isNotEmpty()) {
                                        val stroke = DrawStroke(
                                            points = activeMarkupPoints.toList(),
                                            colorArgb = latestBrushColor.toArgb(),
                                            widthFraction = latestBrushWidth,
                                            isHighlighter = latestIsHighlighter
                                        )
                                        pushRecipeUpdate(latestRecipe.copy(strokes = latestRecipe.strokes + stroke))
                                    }
                                    activeMarkupPoints.clear()
                                }
                            }
                        } else {
                            Modifier
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(zoomGestureModifier)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(
                                        width = with(density) { renderW.toDp() },
                                        height = with(density) { renderH.toDp() }
                                    )
                                    .graphicsLayer {
                                        val s = scaleAnim.value.takeIf { it.isFinite() && it > 0f } ?: 1f
                                        val ox = offsetAnim.value.x.takeIf { it.isFinite() } ?: 0f
                                        val oy = offsetAnim.value.y.takeIf { it.isFinite() } ?: 0f
                                        scaleX = s
                                        scaleY = s
                                        translationX = ox
                                        translationY = oy
                                    }
                            ) {
                                Image(
                                    bitmap = displayedImageBitmap,
                                    contentDescription = photo.displayName,
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (!isComparingOriginal && activeTab == EditorTab.CROP) {
                                    CropOverlayGrid(
                                        cropRect = recipe.cropRect,
                                        aspectRatio = recipe.aspectRatio,
                                        imageAspect = bmpAspect,
                                        onCropRectChange = { updated ->
                                            recipe = recipe.copy(cropRect = updated)
                                        },
                                        onCommit = { prev ->
                                            if (prev != recipe.cropRect) {
                                                undoStack.add(recipe.copy(cropRect = prev))
                                                redoStack.clear()
                                            }
                                        }
                                    )
                                }

                                if (isMarkupActive) {
                                    MarkupStrokePreviewOverlay(
                                        activePoints = activeMarkupPoints,
                                        cropRect = recipe.cropRect,
                                        brushColor = selectedBrushColor,
                                        brushWidthFraction = brushWidthFraction,
                                        isHighlighter = isHighlighter
                                    )
                                }
                            }
                        }

                        // Floating Original Compare badge or brief Auto-Enhance status pill
                        val topStatusBadge = when {
                            isComparingOriginal -> stringResource(R.string.editor_original_badge)
                            editorToastMessage != null -> editorToastMessage
                            else -> null
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = topStatusBadge != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                            ) {
                                Text(
                                    text = topStatusBadge.orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Floating Zoom control pill (TopEnd): shows live zoom factor when zoomed or quick zoom-in toggle
                        if (isZoomEnabled) {
                            val currentZoom = scaleAnim.value.takeIf { it.isFinite() && it > 0f } ?: 1f
                            val isZoomedIn = currentZoom > 1.04f
                            Surface(
                                onClick = {
                                    if (isZoomedIn) {
                                        animateZoomTo(PhotoZoomMath.MIN_SETTLED_SCALE, Offset.Zero)
                                    } else {
                                        animateZoomTo(PhotoZoomMath.DOUBLE_TAP_SCALE, Offset.Zero)
                                    }
                                },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = if (isZoomedIn) 0.76f else 0.52f),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isZoomedIn) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                    } else {
                                        Color.White.copy(alpha = 0.18f)
                                    }
                                ),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 8.dp, end = 6.dp)
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("editor_zoom_pill")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(
                                        horizontal = if (isZoomedIn) 12.dp else 10.dp,
                                        vertical = 8.dp
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (isZoomedIn) Icons.Filled.ZoomOutMap else Icons.Filled.ZoomIn,
                                        contentDescription = stringResource(
                                            if (isZoomedIn) R.string.editor_zoom_reset else R.string.editor_zoom_in
                                        ),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    if (isZoomedIn) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "${"%.1f".format(currentZoom)}×",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Control Panel
            Surface(
                color = Color(0xFF14171C),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(top = 10.dp, bottom = 10.dp)
                ) {
                    when (activeTab) {
                        EditorTab.CROP -> {
                            CropControlsPanel(
                                recipe = recipe,
                                onRotate90 = {
                                    pushRecipeUpdate(
                                        recipe.copy(rotationQuarterTurns = (recipe.rotationQuarterTurns + 1) % 4)
                                    )
                                },
                                onFlipHorizontal = {
                                    pushRecipeUpdate(recipe.copy(flipHorizontal = !recipe.flipHorizontal))
                                },
                                onStraightenChange = { deg ->
                                    updateRecipeDuringDrag(recipe.copy(straightenDegrees = deg))
                                },
                                onStraightenCommit = {
                                    commitRecipeDrag()
                                },
                                onSelectAspect = { aspect ->
                                    val src = baseBitmap
                                    val origAspect = if (src != null) {
                                        src.width.toFloat() / src.height.coerceAtLeast(1).toFloat()
                                    } else 1f
                                    val fitted = fitCropToAspect(recipe.cropRect, aspect.targetRatio(origAspect), origAspect)
                                    pushRecipeUpdate(recipe.copy(aspectRatio = aspect, cropRect = fitted))
                                }
                            )
                        }

                        EditorTab.FILTERS -> {
                            FiltersControlsPanel(
                                currentFilter = recipe.filter,
                                filterStrength = recipe.filterStrength,
                                thumbnails = filterThumbnails,
                                onSelectFilter = { preset ->
                                    pushRecipeUpdate(recipe.copy(filter = preset))
                                },
                                onStrengthChange = { nextStrength ->
                                    updateRecipeDuringDrag(recipe.copy(filterStrength = nextStrength))
                                },
                                onStrengthCommit = {
                                    commitRecipeDrag()
                                }
                            )
                        }

                        EditorTab.ADJUST -> {
                            AdjustControlsPanel(
                                recipe = recipe,
                                selectedTool = selectedAdjustTool,
                                onSelectTool = { selectedAdjustTool = it },
                                onToolValueChange = { tool, value ->
                                    updateRecipeDuringDrag(recipe.withValue(tool, value))
                                },
                                onToolValueCommit = {
                                    commitRecipeDrag()
                                },
                                onToolValueReset = { tool ->
                                    pushRecipeUpdate(recipe.withValue(tool, tool.defaultValue))
                                }
                            )
                        }

                        EditorTab.MARKUP -> {
                            MarkupControlsPanel(
                                selectedColor = selectedBrushColor,
                                brushWidthFraction = brushWidthFraction,
                                isHighlighter = isHighlighter,
                                hasStrokes = recipe.strokes.isNotEmpty(),
                                onSelectColor = { selectedBrushColor = it },
                                onBrushSizeChange = { brushWidthFraction = it },
                                onToggleHighlighter = { isHighlighter = it },
                                onUndoStroke = {
                                    if (recipe.strokes.isNotEmpty()) {
                                        pushRecipeUpdate(recipe.copy(strokes = recipe.strokes.dropLast(1)))
                                    }
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Bottom Quick Actions Row: Auto-Enhance & Hold-to-Compare
                    val autoAppliedMsg = stringResource(R.string.editor_auto_enhance_applied)
                    val autoRemovedMsg = stringResource(R.string.editor_auto_enhance_removed)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        // Toggleable Auto-Enhance pill
                        Surface(
                            onClick = {
                                val src = baseBitmap ?: return@Surface
                                if (isAutoEnhancing || isSaving) return@Surface
                                if (isAutoEnhanced) {
                                    val baseline = preAutoEnhanceRecipe ?: PhotoEditRecipe()
                                    val reverted = recipe.copy(
                                        exposure = baseline.exposure,
                                        contrast = baseline.contrast,
                                        highlights = baseline.highlights,
                                        shadows = baseline.shadows,
                                        blackPoint = baseline.blackPoint,
                                        vibrance = baseline.vibrance,
                                        saturation = baseline.saturation,
                                        warmth = baseline.warmth,
                                        sharpen = baseline.sharpen
                                    )
                                    isAutoEnhanced = false
                                    preAutoEnhanceRecipe = null
                                    pushRecipeUpdate(reverted)
                                    editorToastMessage = autoRemovedMsg
                                    AppLogger.i(AppLogCategory.PHOTO_EDITOR, "PhotoEditor", "Auto-Enhance toggled off")
                                } else {
                                    isAutoEnhancing = true
                                    val snapshotBefore = recipe
                                    scope.launch {
                                        val enhanced = try {
                                            OfflinePhotoEditorEngine.computeAutoEnhance(src, snapshotBefore)
                                        } catch (cancel: CancellationException) {
                                            throw cancel
                                        } catch (err: Throwable) {
                                            AppLogger.e(AppLogCategory.PHOTO_EDITOR, "PhotoEditor", "Auto-Enhance failed", err)
                                            snapshotBefore
                                        }
                                        preAutoEnhanceRecipe = snapshotBefore
                                        isAutoEnhanced = true
                                        pushRecipeUpdate(enhanced)
                                        editorToastMessage = autoAppliedMsg
                                        isAutoEnhancing = false
                                    }
                                }
                            },
                            enabled = baseBitmap != null && !isSaving,
                            shape = CircleShape,
                            color = if (isAutoEnhanced) {
                                Color(0xFFFBBF24).copy(alpha = 0.22f)
                            } else {
                                Color.White.copy(alpha = 0.08f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isAutoEnhanced) {
                                    Color(0xFFFBBF24).copy(alpha = 0.8f)
                                } else {
                                    Color.White.copy(alpha = 0.16f)
                                }
                            ),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                                .testTag("editor_auto_enhance_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                if (isAutoEnhancing) {
                                    CircularProgressIndicator(
                                        color = Color(0xFFFBBF24),
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.AutoFixHigh,
                                        contentDescription = stringResource(R.string.editor_auto_enhance),
                                        tint = if (isAutoEnhanced) Color(0xFFFDE047) else Color(0xFFFBBF24),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.editor_auto_enhance),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isAutoEnhanced) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (isAutoEnhanced) Color(0xFFFDE047) else Color.White
                                )
                            }
                        }

                        // Hold-to-Compare Original pill
                        Surface(
                            shape = CircleShape,
                            color = if (isComparingOriginal) {
                                Color(0xFFFBBF24).copy(alpha = 0.22f)
                            } else {
                                Color.White.copy(alpha = 0.08f)
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isComparingOriginal) {
                                    Color(0xFFFBBF24).copy(alpha = 0.8f)
                                } else {
                                    Color.White.copy(alpha = 0.16f)
                                }
                            ),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                                .clip(CircleShape)
                                .pointerInput(hasAnyEdits) {
                                    detectTapGestures(
                                        onPress = {
                                            isComparingOriginal = true
                                            tryAwaitRelease()
                                            isComparingOriginal = false
                                        }
                                    )
                                }
                                .testTag("editor_compare_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Compare,
                                    contentDescription = stringResource(R.string.editor_compare),
                                    tint = if (isComparingOriginal) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = stringResource(R.string.editor_compare),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isComparingOriginal) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (isComparingOriginal) Color(0xFFFDE047) else Color.White
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                    Spacer(modifier = Modifier.height(4.dp))

                    // Bottom Editor Tabs
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        EditorTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { activeTab = tab }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("editor_tab_${tab.name.lowercase()}")
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.White.copy(alpha = 0.65f)
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.White.copy(alpha = 0.65f)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDismiss()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.editor_discard_action),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun CropOverlayGrid(
    cropRect: NormalizedCropRect,
    aspectRatio: CropAspectRatio,
    imageAspect: Float,
    onCropRectChange: (NormalizedCropRect) -> Unit,
    onCommit: (NormalizedCropRect) -> Unit
) {
    var activeRect by remember { mutableStateOf(cropRect) }
    LaunchedEffect(cropRect) {
        activeRect = cropRect
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(aspectRatio, imageAspect) {
                var dragMode = 0 // 0=none, 1=TL, 2=TR, 3=BL, 4=BR, 5=move
                var startRect = activeRect
                detectDragGestures(
                    onDragStart = { startOffset ->
                        startRect = activeRect
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val l = activeRect.left * w
                        val t = activeRect.top * h
                        val r = activeRect.right * w
                        val b = activeRect.bottom * h
                        val touchR = 52f

                        dragMode = when {
                            abs(startOffset.x - l) <= touchR && abs(startOffset.y - t) <= touchR -> 1
                            abs(startOffset.x - r) <= touchR && abs(startOffset.y - t) <= touchR -> 2
                            abs(startOffset.x - l) <= touchR && abs(startOffset.y - b) <= touchR -> 3
                            abs(startOffset.x - r) <= touchR && abs(startOffset.y - b) <= touchR -> 4
                            startOffset.x in l..r && startOffset.y in t..b -> 5
                            else -> 0
                        }
                    },
                    onDragEnd = {
                        onCommit(startRect)
                        dragMode = 0
                    },
                    onDragCancel = { dragMode = 0 },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val dx = dragAmount.x / w
                        val dy = dragAmount.y / h
                        val cur = activeRect
                        val minE = NormalizedCropRect.MIN_EXTENT

                        val updated = when (dragMode) {
                            1 -> cur.copy(
                                left = (cur.left + dx).coerceIn(0f, cur.right - minE),
                                top = (cur.top + dy).coerceIn(0f, cur.bottom - minE)
                            )
                            2 -> cur.copy(
                                right = (cur.right + dx).coerceIn(cur.left + minE, 1f),
                                top = (cur.top + dy).coerceIn(0f, cur.bottom - minE)
                            )
                            3 -> cur.copy(
                                left = (cur.left + dx).coerceIn(0f, cur.right - minE),
                                bottom = (cur.bottom + dy).coerceIn(cur.top + minE, 1f)
                            )
                            4 -> cur.copy(
                                right = (cur.right + dx).coerceIn(cur.left + minE, 1f),
                                bottom = (cur.bottom + dy).coerceIn(cur.top + minE, 1f)
                            )
                            5 -> {
                                val cw = cur.width
                                val ch = cur.height
                                val nl = (cur.left + dx).coerceIn(0f, 1f - cw)
                                val nt = (cur.top + dy).coerceIn(0f, 1f - ch)
                                NormalizedCropRect(nl, nt, nl + cw, nt + ch)
                            }
                            else -> cur
                        }
                        val targetRatio = aspectRatio.targetRatio(imageAspect)
                        val finalRect = if (dragMode in 1..4 && targetRatio != null) {
                            fitCropToAspect(updated, targetRatio, imageAspect)
                        } else {
                            updated.normalized()
                        }
                        activeRect = finalRect
                        onCropRectChange(finalRect)
                    }
                )
            }
    ) {
        val l = activeRect.left * size.width
        val t = activeRect.top * size.height
        val r = activeRect.right * size.width
        val b = activeRect.bottom * size.height
        val cw = r - l
        val ch = b - t

        // Dim outside crop region
        val scrim = Color.Black.copy(alpha = 0.58f)
        drawRect(scrim, topLeft = Offset.Zero, size = Size(size.width, t))
        drawRect(scrim, topLeft = Offset(0f, b), size = Size(size.width, size.height - b))
        drawRect(scrim, topLeft = Offset(0f, t), size = Size(l, ch))
        drawRect(scrim, topLeft = Offset(r, t), size = Size(size.width - r, ch))

        // Crop border
        drawRect(
            color = Color.White,
            topLeft = Offset(l, t),
            size = Size(cw, ch),
            style = Stroke(width = 2.dp.toPx())
        )

        // Rule of thirds lines
        val gridColor = Color.White.copy(alpha = 0.42f)
        drawLine(gridColor, Offset(l + cw / 3f, t), Offset(l + cw / 3f, b), strokeWidth = 1.dp.toPx())
        drawLine(gridColor, Offset(l + 2f * cw / 3f, t), Offset(l + 2f * cw / 3f, b), strokeWidth = 1.dp.toPx())
        drawLine(gridColor, Offset(l, t + ch / 3f), Offset(r, t + ch / 3f), strokeWidth = 1.dp.toPx())
        drawLine(gridColor, Offset(l, t + 2f * ch / 3f), Offset(r, t + 2f * ch / 3f), strokeWidth = 1.dp.toPx())

        // Corner handles
        val handleLen = 18.dp.toPx()
        val handleStroke = 3.5.dp.toPx()
        listOf(
            Offset(l, t) to (1f to 1f),
            Offset(r, t) to (-1f to 1f),
            Offset(l, b) to (1f to -1f),
            Offset(r, b) to (-1f to -1f)
        ).forEach { (pt, dir) ->
            drawLine(Color.White, pt, Offset(pt.x + dir.first * handleLen, pt.y), strokeWidth = handleStroke)
            drawLine(Color.White, pt, Offset(pt.x, pt.y + dir.second * handleLen), strokeWidth = handleStroke)
        }
    }
}

private fun fitCropToAspect(
    rect: NormalizedCropRect,
    targetAspect: Float?,
    imageAspect: Float
): NormalizedCropRect {
    if (targetAspect == null || imageAspect <= 0f) return rect.normalized()
    val normRatio = targetAspect / imageAspect
    val cx = (rect.left + rect.right) * 0.5f
    val cy = (rect.top + rect.bottom) * 0.5f
    var w = rect.width
    var h = w / normRatio
    if (h > rect.height) {
        h = rect.height
        w = h * normRatio
    }
    w = w.coerceIn(NormalizedCropRect.MIN_EXTENT, 1f)
    h = h.coerceIn(NormalizedCropRect.MIN_EXTENT, 1f)
    val l = (cx - w * 0.5f).coerceIn(0f, 1f - w)
    val t = (cy - h * 0.5f).coerceIn(0f, 1f - h)
    return NormalizedCropRect(l, t, l + w, t + h).normalized()
}

@Composable
private fun MarkupStrokePreviewOverlay(
    activePoints: List<NormalizedPoint>,
    cropRect: NormalizedCropRect,
    brushColor: Color,
    brushWidthFraction: Float,
    isHighlighter: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (activePoints.isEmpty()) return@Canvas
        val crop = cropRect.normalized()
        val minDim = min(size.width, size.height).coerceAtLeast(1f)
        val color = brushColor.copy(alpha = if (isHighlighter) 0.45f else 1f)
        val strokeWidth = (brushWidthFraction * minDim).coerceAtLeast(3f)

        if (activePoints.size == 1) {
            val pt = activePoints.first()
            val sx = ((pt.x - crop.left) / crop.width) * size.width
            val sy = ((pt.y - crop.top) / crop.height) * size.height
            drawCircle(
                color = color,
                radius = strokeWidth * 0.5f,
                center = Offset(sx, sy)
            )
        } else {
            val path = Path()
            activePoints.forEachIndexed { idx, pt ->
                val sx = ((pt.x - crop.left) / crop.width) * size.width
                val sy = ((pt.y - crop.top) / crop.height) * size.height
                if (idx == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
private fun CropControlsPanel(
    recipe: PhotoEditRecipe,
    onRotate90: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onStraightenChange: (Float) -> Unit,
    onStraightenCommit: () -> Unit,
    onSelectAspect: (CropAspectRatio) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Straighten ${recipe.straightenDegrees.roundToInt()}°",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.width(104.dp)
            )
            Slider(
                value = recipe.straightenDegrees,
                onValueChange = { deg ->
                    onStraightenChange(deg)
                },
                onValueChangeFinished = onStraightenCommit,
                valueRange = -45f..45f,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onRotate90,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Rotate90DegreesCw,
                    contentDescription = "Rotate 90 degrees",
                    tint = Color.White
                )
            }
            IconButton(
                onClick = onFlipHorizontal,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Flip,
                    contentDescription = "Flip horizontally",
                    tint = if (recipe.flipHorizontal) MaterialTheme.colorScheme.primary else Color.White
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            CropAspectRatio.entries.forEach { aspect ->
                FilterChip(
                    selected = recipe.aspectRatio == aspect,
                    onClick = { onSelectAspect(aspect) },
                    label = { Text(aspect.label) }
                )
            }
        }
    }
}

@Composable
private fun FiltersControlsPanel(
    currentFilter: PhotoFilterPreset,
    filterStrength: Float,
    thumbnails: Map<PhotoFilterPreset, Bitmap>,
    onSelectFilter: (PhotoFilterPreset) -> Unit,
    onStrengthChange: (Float) -> Unit,
    onStrengthCommit: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (currentFilter != PhotoFilterPreset.NONE) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "Intensity ${(filterStrength * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.width(104.dp)
                )
                Slider(
                    value = filterStrength,
                    onValueChange = onStrengthChange,
                    onValueChangeFinished = onStrengthCommit,
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(PhotoFilterPreset.entries) { preset ->
                val selected = currentFilter == preset
                val thumb = thumbnails[preset]
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectFilter(preset) }
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.22f)
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .background(Color(preset.previewColorHex))
                    ) {
                        if (thumb != null && !thumb.isRecycled) {
                            val thumbImg = remember(thumb) { thumb.asImageBitmap() }
                            Image(
                                bitmap = thumbImg,
                                contentDescription = preset.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.White.copy(alpha = 0.78f)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdjustControlsPanel(
    recipe: PhotoEditRecipe,
    selectedTool: AdjustTool,
    onSelectTool: (AdjustTool) -> Unit,
    onToolValueChange: (AdjustTool, Float) -> Unit,
    onToolValueCommit: () -> Unit,
    onToolValueReset: (AdjustTool) -> Unit
) {
    val activeValue = recipe.getValue(selectedTool)
    val percent = (activeValue * 100f).roundToInt()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "${selectedTool.label} ${if (percent > 0 && selectedTool.isBipolar) "+$percent" else "$percent"}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier
                    .width(126.dp)
                    .clickable { onToolValueReset(selectedTool) }
            )
            Slider(
                value = activeValue,
                onValueChange = { onToolValueChange(selectedTool, it) },
                onValueChangeFinished = onToolValueCommit,
                valueRange = selectedTool.minValue..selectedTool.maxValue,
                modifier = Modifier.weight(1f)
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(AdjustTool.entries) { tool ->
                val selected = selectedTool == tool
                val modified = abs(recipe.getValue(tool) - tool.defaultValue) > 0.01f
                Surface(
                    shape = CircleShape,
                    color = when {
                        selected -> MaterialTheme.colorScheme.primary
                        modified -> Color.White.copy(alpha = 0.16f)
                        else -> Color.White.copy(alpha = 0.07f)
                    },
                    border = if (modified && !selected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                    } else null,
                    modifier = Modifier
                        .clickable { onSelectTool(tool) }
                ) {
                    Text(
                        text = tool.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkupControlsPanel(
    selectedColor: Color,
    brushWidthFraction: Float,
    isHighlighter: Boolean,
    hasStrokes: Boolean,
    onSelectColor: (Color) -> Unit,
    onBrushSizeChange: (Float) -> Unit,
    onToggleHighlighter: (Boolean) -> Unit,
    onUndoStroke: () -> Unit
) {
    val palette = remember {
        listOf(
            Color(0xFFEF4444),
            Color(0xFFF59E0B),
            Color(0xFF10B981),
            Color(0xFF3B82F6),
            Color(0xFF8B5CF6),
            Color(0xFFFFFFFF),
            Color(0xFF111827)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isHighlighter,
                    onClick = { onToggleHighlighter(false) },
                    label = { Text("Pen") }
                )
                FilterChip(
                    selected = isHighlighter,
                    onClick = { onToggleHighlighter(true) },
                    label = { Text("Marker") }
                )
            }
            TextButton(
                onClick = onUndoStroke,
                enabled = hasStrokes
            ) {
                Text("Undo stroke")
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                palette.forEach { color ->
                    val active = selectedColor == color
                    Box(
                        modifier = Modifier
                            .size(if (active) 30.dp else 24.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (active) 2.5.dp else 1.dp,
                                color = if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.4f),
                                shape = CircleShape
                            )
                            .clickable { onSelectColor(color) }
                    )
                }
            }

            Slider(
                value = brushWidthFraction,
                onValueChange = onBrushSizeChange,
                valueRange = 0.005f..0.032f,
                modifier = Modifier.width(110.dp)
            )
        }
    }
}
