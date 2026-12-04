package com.example.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EditorTab(val label: String, val icon: ImageVector) {
    ADJUST("Adjust", Icons.Filled.Tune),
    FILTERS("Filters", Icons.Filled.FilterVintage),
    CROP("Crop", Icons.Filled.Crop),
    DRAW("Markup", Icons.Filled.Brush)
}

private enum class CropHandle {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    TOP,
    RIGHT,
    BOTTOM,
    BODY
}

private val StudioInkPalette = listOf(
    0xFFFFFFFF.toInt(),
    0xFF111318.toInt(),
    0xFFEF4444.toInt(),
    0xFFF59E0B.toInt(),
    0xFF10B981.toInt(),
    0xFF3B82F6.toInt(),
    0xFFA855F7.toInt(),
    0xFFEC4899.toInt()
)

private val StudioBg = Color(0xFF0A0B0E)
private val StudioSurface = Color(0xFF14161D)
private val StudioCard = Color(0xFF1E222C)

@Composable
fun PhotoEditorOverlay(
    photo: PhotoItem,
    isSaving: Boolean,
    errorMessage: String?,
    onDismissError: () -> Unit,
    onClose: () -> Unit,
    onSaveCopy: (PhotoEditRecipe) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var baseBitmap by remember(photo.id) { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember(photo.id) { mutableStateOf<Bitmap?>(null) }
    var filterThumbnails by remember(photo.id) { mutableStateOf<Map<PhotoFilterPreset, Bitmap>>(emptyMap()) }
    var isDecoding by remember(photo.id) { mutableStateOf(true) }
    var decodeFailed by remember(photo.id) { mutableStateOf(false) }

    var recipe by remember(photo.id) { mutableStateOf(PhotoEditRecipe()) }
    var undoStack by remember(photo.id) { mutableStateOf<List<PhotoEditRecipe>>(emptyList()) }
    var redoStack by remember(photo.id) { mutableStateOf<List<PhotoEditRecipe>>(emptyList()) }
    var sliderStartRecipe by remember(photo.id) { mutableStateOf<PhotoEditRecipe?>(null) }

    var activeTab by remember(photo.id) { mutableStateOf(EditorTab.ADJUST) }
    var activeAdjustTool by remember(photo.id) { mutableStateOf(AdjustTool.EXPOSURE) }
    var selectedInkArgb by remember(photo.id) { mutableIntStateOf(StudioInkPalette[2]) }
    var strokeSizeFraction by remember(photo.id) { mutableFloatStateOf(0.014f) }
    var isHighlighter by remember(photo.id) { mutableStateOf(false) }
    var liveStroke by remember(photo.id) { mutableStateOf<DrawStroke?>(null) }
    var isComparingOriginal by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    fun pushUndoSnapshot(previous: PhotoEditRecipe) {
        if (previous == recipe) return
        undoStack = (undoStack + previous).takeLast(35)
        redoStack = emptyList()
    }

    fun commitRecipe(next: PhotoEditRecipe) {
        if (next == recipe) return
        undoStack = (undoStack + recipe).takeLast(35)
        redoStack = emptyList()
        recipe = next
    }

    fun handleUndo() {
        val prev = undoStack.lastOrNull() ?: return
        redoStack = (redoStack + recipe).takeLast(35)
        undoStack = undoStack.dropLast(1)
        recipe = prev
    }

    fun handleRedo() {
        val next = redoStack.lastOrNull() ?: return
        undoStack = (undoStack + recipe).takeLast(35)
        redoStack = redoStack.dropLast(1)
        recipe = next
    }

    fun handleCloseRequest() {
        if (isSaving) return
        if (recipe.hasEdits()) {
            showDiscardDialog = true
        } else {
            onClose()
        }
    }

    BackHandler { handleCloseRequest() }

    // Decode preview bitmap + filter thumbnails once per photo
    LaunchedEffect(photo.id) {
        isDecoding = true
        decodeFailed = false
        val decoded = OfflinePhotoEditorEngine.decodeBaseBitmap(
            context = context,
            uri = photo.uri,
            maxEdgePx = OfflinePhotoEditorEngine.PREVIEW_MAX_EDGE_PX
        )
        baseBitmap = decoded
        previewBitmap = decoded
        isDecoding = false
        if (decoded == null) {
            decodeFailed = true
        } else {
            filterThumbnails = OfflinePhotoEditorEngine.generateFilterThumbnails(decoded)
        }
    }

    // Re-render preview whenever recipe or active tab changes (Crop tab shows uncropped canvas under crop box)
    LaunchedEffect(baseBitmap, recipe, activeTab) {
        val base = baseBitmap ?: return@LaunchedEffect
        val applyCrop = activeTab != EditorTab.CROP
        val rendered = OfflinePhotoEditorEngine.renderBitmap(
            baseBitmap = base,
            recipe = recipe,
            applyCropRect = applyCrop,
            includeStrokes = true
        )
        previewBitmap = rendered
    }

    val hasEdits = recipe.hasEdits()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBg)
            .testTag("photo_editor_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Studio Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { handleCloseRequest() },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("editor_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = { handleUndo() },
                    enabled = undoStack.isNotEmpty() && !isSaving,
                    modifier = Modifier.testTag("editor_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.editor_undo),
                        tint = if (undoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.28f)
                    )
                }

                IconButton(
                    onClick = { handleRedo() },
                    enabled = redoStack.isNotEmpty() && !isSaving,
                    modifier = Modifier.testTag("editor_redo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = stringResource(R.string.editor_redo),
                        tint = if (redoStack.isNotEmpty()) Color.White else Color.White.copy(alpha = 0.28f)
                    )
                }

                if (hasEdits) {
                    IconButton(
                        onClick = { commitRecipe(PhotoEditRecipe()) },
                        enabled = !isSaving,
                        modifier = Modifier.testTag("editor_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = stringResource(R.string.editor_reset),
                            tint = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Auto Enhance button
                Surface(
                    onClick = {
                        val base = baseBitmap ?: return@Surface
                        scope.launch {
                            val enhanced = OfflinePhotoEditorEngine.computeAutoEnhance(base, recipe)
                            commitRecipe(enhanced)
                        }
                    },
                    enabled = baseBitmap != null && !isSaving,
                    shape = RoundedCornerShape(50),
                    color = StudioCard,
                    contentColor = MaterialTheme.colorScheme.primary,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .height(38.dp)
                        .testTag("editor_auto_enhance_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.editor_auto_enhance),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Save Copy button
                Button(
                    onClick = { onSaveCopy(recipe) },
                    enabled = hasEdits && !isSaving && baseBitmap != null,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = StudioCard,
                        disabledContentColor = Color.White.copy(alpha = 0.35f)
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("editor_save_copy_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.editor_saving),
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.editor_save_copy),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Center Photo Stage
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isDecoding -> {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }

                    decodeFailed || baseBitmap == null -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Could not load this photo for editing.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            TextButton(onClick = onClose) {
                                Text(stringResource(R.string.action_close))
                            }
                        }
                    }

                    else -> {
                        val activeBitmap = if (isComparingOriginal && activeTab != EditorTab.CROP) {
                            baseBitmap!!
                        } else {
                            previewBitmap ?: baseBitmap!!
                        }

                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                            val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                            val imageRect = remember(stageW, stageH, activeBitmap.width, activeBitmap.height) {
                                computeFitRect(
                                    containerW = stageW,
                                    containerH = stageH,
                                    imageW = activeBitmap.width.toFloat(),
                                    imageH = activeBitmap.height.toFloat()
                                )
                            }

                            val imageBitmap = remember(activeBitmap) { activeBitmap.asImageBitmap() }

                            val compareGestureModifier = if (
                                (activeTab == EditorTab.ADJUST || activeTab == EditorTab.FILTERS) && hasEdits
                            ) {
                                Modifier.pointerInput(photo.id, hasEdits) {
                                    detectTapGestures(
                                        onPress = {
                                            isComparingOriginal = true
                                            try {
                                                awaitRelease()
                                            } finally {
                                                isComparingOriginal = false
                                            }
                                        }
                                    )
                                }
                            } else {
                                Modifier
                            }

                            Image(
                                bitmap = imageBitmap,
                                contentDescription = photo.displayName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(compareGestureModifier)
                                    .testTag("editor_preview_image")
                            )

                            if (activeTab == EditorTab.CROP) {
                                val orientedAspect = remember(baseBitmap, recipe.rotationQuarterTurns) {
                                    val b = baseBitmap!!
                                    val turns = ((recipe.rotationQuarterTurns % 4) + 4) % 4
                                    if (turns % 2 == 1) {
                                        b.height.toFloat() / b.width.coerceAtLeast(1).toFloat()
                                    } else {
                                        b.width.toFloat() / b.height.coerceAtLeast(1).toFloat()
                                    }
                                }
                                CropOverlayStage(
                                    imageRect = imageRect,
                                    cropRect = recipe.cropRect,
                                    lockedAspect = recipe.aspectRatio.targetRatio(orientedAspect),
                                    onDragStart = {
                                        if (sliderStartRecipe == null) {
                                            sliderStartRecipe = recipe
                                        }
                                    },
                                    onCropChange = { updatedCrop ->
                                        recipe = recipe.copy(cropRect = updatedCrop)
                                    },
                                    onDragEnd = {
                                        sliderStartRecipe?.let { start ->
                                            pushUndoSnapshot(start)
                                            sliderStartRecipe = null
                                        }
                                    }
                                )
                            }

                            if (activeTab == EditorTab.DRAW) {
                                DrawOverlayStage(
                                    imageRect = imageRect,
                                    activeCrop = recipe.cropRect.normalized(),
                                    selectedColorArgb = selectedInkArgb,
                                    strokeWidthFraction = strokeSizeFraction,
                                    isHighlighter = isHighlighter,
                                    liveStroke = liveStroke,
                                    onStrokeUpdate = { liveStroke = it },
                                    onStrokeCommit = { finishedStroke ->
                                        liveStroke = null
                                        commitRecipe(recipe.copy(strokes = recipe.strokes + finishedStroke))
                                    }
                                )
                            }

                            // Top-center status pill (Original / Edited / Straighten angle)
                            androidx.compose.animation.AnimatedVisibility(
                                visible = isComparingOriginal ||
                                    (activeTab == EditorTab.CROP && abs(recipe.straightenDegrees) > 0.1f),
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 8.dp)
                            ) {
                                val badgeText = when {
                                    isComparingOriginal -> stringResource(R.string.editor_original_badge)
                                    else -> String.format(
                                        java.util.Locale.US,
                                        "%+.1f°",
                                        recipe.straightenDegrees
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            // Quick Compare hold button in corner during Adjust / Filters
                            if ((activeTab == EditorTab.ADJUST || activeTab == EditorTab.FILTERS) && hasEdits) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isComparingOriginal) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.Black.copy(alpha = 0.62f)
                                    },
                                    contentColor = if (isComparingOriginal) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        Color.White
                                    },
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                        .pointerInput(Unit) {
                                            detectTapGestures(
                                                onPress = {
                                                    isComparingOriginal = true
                                                    try {
                                                        awaitRelease()
                                                    } finally {
                                                        isComparingOriginal = false
                                                    }
                                                }
                                            )
                                        }
                                        .testTag("editor_compare_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Compare,
                                            contentDescription = stringResource(R.string.editor_compare),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.editor_compare),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Inline error banner if save failed
            AnimatedVisibility(visible = !errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissError) {
                            Text("OK")
                        }
                    }
                }
            }

            // Studio Control Deck
            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 8.dp)
                ) {
                    when (activeTab) {
                        EditorTab.ADJUST -> {
                            AdjustControlsPanel(
                                recipe = recipe,
                                activeTool = activeAdjustTool,
                                onSelectTool = { activeAdjustTool = it },
                                onValueChanging = { tool, value ->
                                    if (sliderStartRecipe == null) {
                                        sliderStartRecipe = recipe
                                    }
                                    recipe = recipe.withValue(tool, value)
                                },
                                onValueChangeFinished = {
                                    sliderStartRecipe?.let { start ->
                                        pushUndoSnapshot(start)
                                        sliderStartRecipe = null
                                    }
                                },
                                onResetTool = { tool ->
                                    commitRecipe(recipe.withValue(tool, tool.defaultValue))
                                }
                            )
                        }

                        EditorTab.FILTERS -> {
                            FiltersControlsPanel(
                                activeFilter = recipe.filter,
                                filterStrength = recipe.filterStrength,
                                thumbnails = filterThumbnails,
                                onSelectPreset = { preset ->
                                    val nextStrength = if (preset == PhotoFilterPreset.NONE) {
                                        1f
                                    } else if (recipe.filter == PhotoFilterPreset.NONE) {
                                        1f
                                    } else {
                                        recipe.filterStrength
                                    }
                                    commitRecipe(recipe.copy(filter = preset, filterStrength = nextStrength))
                                },
                                onStrengthChanging = { strength ->
                                    if (sliderStartRecipe == null) {
                                        sliderStartRecipe = recipe
                                    }
                                    recipe = recipe.copy(filterStrength = strength)
                                },
                                onStrengthChangeFinished = {
                                    sliderStartRecipe?.let { start ->
                                        pushUndoSnapshot(start)
                                        sliderStartRecipe = null
                                    }
                                }
                            )
                        }

                        EditorTab.CROP -> {
                            val orientedAspect = remember(baseBitmap, recipe.rotationQuarterTurns) {
                                val b = baseBitmap ?: return@remember 1f
                                val turns = ((recipe.rotationQuarterTurns % 4) + 4) % 4
                                if (turns % 2 == 1) {
                                    b.height.toFloat() / b.width.coerceAtLeast(1).toFloat()
                                } else {
                                    b.width.toFloat() / b.height.coerceAtLeast(1).toFloat()
                                }
                            }
                            CropControlsPanel(
                                recipe = recipe,
                                orientedAspect = orientedAspect,
                                onSelectAspect = { aspect ->
                                    val target = aspect.targetRatio(orientedAspect)
                                    val nextCrop = if (target == null) {
                                        recipe.cropRect
                                    } else {
                                        fitCropToAspect(recipe.cropRect, target, orientedAspect)
                                    }
                                    commitRecipe(recipe.copy(aspectRatio = aspect, cropRect = nextCrop))
                                },
                                onRotateLeft = {
                                    commitRecipe(
                                        recipe.copy(
                                            rotationQuarterTurns = (recipe.rotationQuarterTurns + 3) % 4,
                                            cropRect = NormalizedCropRect.FULL
                                        )
                                    )
                                },
                                onRotateRight = {
                                    commitRecipe(
                                        recipe.copy(
                                            rotationQuarterTurns = (recipe.rotationQuarterTurns + 1) % 4,
                                            cropRect = NormalizedCropRect.FULL
                                        )
                                    )
                                },
                                onFlipHorizontal = {
                                    commitRecipe(recipe.copy(flipHorizontal = !recipe.flipHorizontal))
                                },
                                onFlipVertical = {
                                    commitRecipe(recipe.copy(flipVertical = !recipe.flipVertical))
                                },
                                onStraightenChanging = { deg ->
                                    if (sliderStartRecipe == null) {
                                        sliderStartRecipe = recipe
                                    }
                                    recipe = recipe.copy(straightenDegrees = deg)
                                },
                                onStraightenFinished = {
                                    sliderStartRecipe?.let { start ->
                                        pushUndoSnapshot(start)
                                        sliderStartRecipe = null
                                    }
                                },
                                onResetCrop = {
                                    commitRecipe(
                                        recipe.copy(
                                            rotationQuarterTurns = 0,
                                            straightenDegrees = 0f,
                                            flipHorizontal = false,
                                            flipVertical = false,
                                            cropRect = NormalizedCropRect.FULL,
                                            aspectRatio = CropAspectRatio.FREE
                                        )
                                    )
                                }
                            )
                        }

                        EditorTab.DRAW -> {
                            DrawControlsPanel(
                                selectedColorArgb = selectedInkArgb,
                                strokeSizeFraction = strokeSizeFraction,
                                isHighlighter = isHighlighter,
                                hasStrokes = recipe.strokes.isNotEmpty(),
                                onSelectColor = { selectedInkArgb = it },
                                onChangeSize = { strokeSizeFraction = it },
                                onToggleHighlighter = { isHighlighter = it },
                                onUndoStroke = {
                                    if (recipe.strokes.isNotEmpty()) {
                                        commitRecipe(recipe.copy(strokes = recipe.strokes.dropLast(1)))
                                    }
                                },
                                onClearStrokes = {
                                    if (recipe.strokes.isNotEmpty()) {
                                        commitRecipe(recipe.copy(strokes = emptyList()))
                                    }
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Bottom Category Selector Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EditorTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            Surface(
                                onClick = { activeTab = tab },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                } else {
                                    Color.Transparent
                                },
                                contentColor = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.68f)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("editor_tab_${tab.name.lowercase()}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        )
                                    )
                                }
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
                Button(
                    onClick = {
                        showDiscardDialog = false
                        onClose()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("editor_confirm_discard_button")
                ) {
                    Text(stringResource(R.string.editor_discard_action))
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
private fun AdjustControlsPanel(
    recipe: PhotoEditRecipe,
    activeTool: AdjustTool,
    onSelectTool: (AdjustTool) -> Unit,
    onValueChanging: (AdjustTool, Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onResetTool: (AdjustTool) -> Unit
) {
    val currentVal = recipe.getValue(activeTool)
    val displayNumber = (currentVal * 100f).roundToInt()
    val isModified = abs(currentVal - activeTool.defaultValue) > 0.01f

    Column(modifier = Modifier.fillMaxWidth()) {
        // Active slider header with live value & quick reset
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = activeTool.label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (activeTool.isBipolar && displayNumber > 0) "+$displayNumber" else "$displayNumber",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (isModified) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.6f)
            )
            Spacer(modifier = Modifier.weight(1f))
            if (isModified) {
                Surface(
                    onClick = { onResetTool(activeTool) },
                    shape = RoundedCornerShape(50),
                    color = StudioCard,
                    contentColor = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.testTag("editor_reset_active_tool_button")
                ) {
                    Text(
                        text = stringResource(R.string.editor_reset),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Slider(
            value = currentVal,
            onValueChange = { onValueChanging(activeTool, it) },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = activeTool.minValue..activeTool.maxValue,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("editor_adjust_slider")
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(AdjustTool.entries, key = { it.name }) { tool ->
                val selected = tool == activeTool
                val toolVal = recipe.getValue(tool)
                val toolModified = abs(toolVal - tool.defaultValue) > 0.01f
                Surface(
                    onClick = { onSelectTool(tool) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else StudioCard,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White,
                    border = if (!selected && toolModified) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                    } else {
                        null
                    },
                    modifier = Modifier.testTag("editor_adjust_chip_${tool.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = tool.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                        if (toolModified) {
                            val num = (toolVal * 100f).roundToInt()
                            Text(
                                text = if (tool.isBipolar && num > 0) "+$num" else "$num",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FiltersControlsPanel(
    activeFilter: PhotoFilterPreset,
    filterStrength: Float,
    thumbnails: Map<PhotoFilterPreset, Bitmap>,
    onSelectPreset: (PhotoFilterPreset) -> Unit,
    onStrengthChanging: (Float) -> Unit,
    onStrengthChangeFinished: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (activeFilter != PhotoFilterPreset.NONE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${activeFilter.label} intensity",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${(filterStrength * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = filterStrength,
                onValueChange = onStrengthChanging,
                onValueChangeFinished = onStrengthChangeFinished,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("editor_filter_strength_slider")
            )
        } else {
            Text(
                text = "Tap a look to apply film & color grading",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.65f),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(PhotoFilterPreset.entries, key = { it.name }) { preset ->
                val selected = preset == activeFilter
                val thumb = thumbnails[preset]
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectPreset(preset) }
                        .padding(2.dp)
                        .testTag("editor_filter_card_${preset.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White.copy(alpha = 0.16f)
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .background(Color(preset.previewColorHex)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumb != null) {
                            val imgBmp = remember(thumb) { thumb.asImageBitmap() }
                            Image(
                                bitmap = imgBmp,
                                contentDescription = preset.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CropControlsPanel(
    recipe: PhotoEditRecipe,
    orientedAspect: Float,
    onSelectAspect: (CropAspectRatio) -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onStraightenChanging: (Float) -> Unit,
    onStraightenFinished: () -> Unit,
    onResetCrop: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // Straighten slider
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Straighten",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = String.format(java.util.Locale.US, "%+.1f°", recipe.straightenDegrees),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (abs(recipe.straightenDegrees) > 0.1f) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.White.copy(alpha = 0.6f)
                }
            )
            Spacer(modifier = Modifier.weight(1f))
            if (recipe.hasGeometryEdits()) {
                Surface(
                    onClick = onResetCrop,
                    shape = RoundedCornerShape(50),
                    color = StudioCard,
                    contentColor = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.testTag("editor_reset_crop_button")
                ) {
                    Text(
                        text = "Reset Crop",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Slider(
            value = recipe.straightenDegrees,
            onValueChange = onStraightenChanging,
            onValueChangeFinished = onStraightenFinished,
            valueRange = -45f..45f,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("editor_straighten_slider")
        )

        // Transform buttons + Aspect ratios
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransformActionChip(
                icon = Icons.AutoMirrored.Filled.RotateLeft,
                label = "-90°",
                testTag = "editor_rotate_left_button",
                onClick = onRotateLeft
            )
            TransformActionChip(
                icon = Icons.AutoMirrored.Filled.RotateRight,
                label = "+90°",
                testTag = "editor_rotate_right_button",
                onClick = onRotateRight
            )
            TransformActionChip(
                icon = Icons.Filled.Flip,
                label = "Flip H",
                selected = recipe.flipHorizontal,
                testTag = "editor_flip_h_button",
                onClick = onFlipHorizontal
            )
            TransformActionChip(
                icon = Icons.Filled.Flip,
                label = "Flip V",
                selected = recipe.flipVertical,
                testTag = "editor_flip_v_button",
                onClick = onFlipVertical
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(26.dp)
                    .background(Color.White.copy(alpha = 0.16f))
            )

            CropAspectRatio.entries.forEach { aspect ->
                val selected = recipe.aspectRatio == aspect
                Surface(
                    onClick = { onSelectAspect(aspect) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else StudioCard,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White,
                    modifier = Modifier.testTag("editor_aspect_${aspect.name.lowercase()}")
                ) {
                    Text(
                        text = aspect.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
        }
        // Keep parameter referenced to avoid unused parameter inspection
        if (orientedAspect < 0f) Unit
    }
}

@Composable
private fun TransformActionChip(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else StudioCard,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else Color.White,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun DrawControlsPanel(
    selectedColorArgb: Int,
    strokeSizeFraction: Float,
    isHighlighter: Boolean,
    hasStrokes: Boolean,
    onSelectColor: (Int) -> Unit,
    onChangeSize: (Float) -> Unit,
    onToggleHighlighter: (Boolean) -> Unit,
    onUndoStroke: () -> Unit,
    onClearStrokes: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = { onToggleHighlighter(false) },
                shape = RoundedCornerShape(50),
                color = if (!isHighlighter) MaterialTheme.colorScheme.primary else StudioCard,
                contentColor = if (!isHighlighter) MaterialTheme.colorScheme.onPrimary else Color.White,
                modifier = Modifier.testTag("editor_draw_pen_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Filled.Draw, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text("Pen", style = MaterialTheme.typography.labelMedium)
                }
            }

            Surface(
                onClick = { onToggleHighlighter(true) },
                shape = RoundedCornerShape(50),
                color = if (isHighlighter) MaterialTheme.colorScheme.primary else StudioCard,
                contentColor = if (isHighlighter) MaterialTheme.colorScheme.onPrimary else Color.White,
                modifier = Modifier.testTag("editor_draw_highlighter_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Filled.Brush, contentDescription = null, modifier = Modifier.size(15.dp))
                    Text("Highlighter", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            IconButton(
                onClick = onUndoStroke,
                enabled = hasStrokes,
                modifier = Modifier.size(36.dp).testTag("editor_draw_undo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo stroke",
                    tint = if (hasStrokes) Color.White else Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onClearStrokes,
                enabled = hasStrokes,
                modifier = Modifier.size(36.dp).testTag("editor_draw_clear_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Clear markup",
                    tint = if (hasStrokes) MaterialTheme.colorScheme.error else Color.White.copy(alpha = 0.25f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Slider(
            value = strokeSizeFraction,
            onValueChange = onChangeSize,
            valueRange = 0.005f..0.045f,
            colors = SliderDefaults.colors(
                thumbColor = Color(selectedColorArgb),
                activeTrackColor = Color(selectedColorArgb),
                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("editor_draw_size_slider")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioInkPalette.forEachIndexed { idx, argb ->
                val selected = argb == selectedColorArgb
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(
                            width = if (selected) 3.dp else 1.5.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(argb) }
                        .testTag("editor_ink_swatch_$idx")
                )
            }
        }
    }
}

@Composable
private fun CropOverlayStage(
    imageRect: Rect,
    cropRect: NormalizedCropRect,
    lockedAspect: Float?,
    onDragStart: () -> Unit,
    onCropChange: (NormalizedCropRect) -> Unit,
    onDragEnd: () -> Unit
) {
    val density = LocalDensity.current
    val hitRadiusPx = with(density) { 28.dp.toPx() }
    var activeHandle by remember { mutableStateOf(CropHandle.NONE) }
    var currentCrop by remember { mutableStateOf(cropRect) }

    LaunchedEffect(cropRect) {
        currentCrop = cropRect
    }

    val primaryColor = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(imageRect, lockedAspect) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val r = toScreenRect(currentCrop, imageRect)
                        activeHandle = detectCropHandle(startOffset, r, hitRadiusPx)
                        if (activeHandle != CropHandle.NONE) {
                            onDragStart()
                        }
                    },
                    onDragEnd = {
                        if (activeHandle != CropHandle.NONE) {
                            onDragEnd()
                        }
                        activeHandle = CropHandle.NONE
                    },
                    onDragCancel = {
                        if (activeHandle != CropHandle.NONE) {
                            onDragEnd()
                        }
                        activeHandle = CropHandle.NONE
                    },
                    onDrag = { change, dragAmount ->
                        if (activeHandle == CropHandle.NONE) return@detectDragGestures
                        change.consume()
                        val updated = applyCropDrag(
                            crop = currentCrop,
                            handle = activeHandle,
                            dxNorm = dragAmount.x / imageRect.width.coerceAtLeast(1f),
                            dyNorm = dragAmount.y / imageRect.height.coerceAtLeast(1f),
                            imageAspect = imageRect.width / imageRect.height.coerceAtLeast(1f),
                            lockedAspect = lockedAspect
                        )
                        currentCrop = updated
                        onCropChange(updated)
                    }
                )
            }
            .testTag("editor_crop_overlay")
    ) {
        val r = toScreenRect(currentCrop, imageRect)

        // Dim outside the active crop region
        val scrim = Color.Black.copy(alpha = 0.56f)
        // Top strip
        drawRect(scrim, Offset(imageRect.left, imageRect.top), Size(imageRect.width, (r.top - imageRect.top).coerceAtLeast(0f)))
        // Bottom strip
        drawRect(scrim, Offset(imageRect.left, r.bottom), Size(imageRect.width, (imageRect.bottom - r.bottom).coerceAtLeast(0f)))
        // Left strip
        drawRect(scrim, Offset(imageRect.left, r.top), Size((r.left - imageRect.left).coerceAtLeast(0f), r.height))
        // Right strip
        drawRect(scrim, Offset(r.right, r.top), Size((imageRect.right - r.right).coerceAtLeast(0f), r.height))

        // Crop border
        drawRect(
            color = Color.White,
            topLeft = r.topLeft,
            size = r.size,
            style = Stroke(width = 2.dp.toPx())
        )

        // Rule-of-thirds grid
        val thirdW = r.width / 3f
        val thirdH = r.height / 3f
        val gridColor = Color.White.copy(alpha = 0.36f)
        for (i in 1..2) {
            drawLine(
                color = gridColor,
                start = Offset(r.left + thirdW * i, r.top),
                end = Offset(r.left + thirdW * i, r.bottom),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = gridColor,
                start = Offset(r.left, r.top + thirdH * i),
                end = Offset(r.right, r.top + thirdH * i),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Crisp L-bracket corner handles
        val handleLen = min(22.dp.toPx(), min(r.width, r.height) * 0.3f)
        val strokeW = 4.dp.toPx()
        // Top-left
        drawLine(primaryColor, r.topLeft, Offset(r.left + handleLen, r.top), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(primaryColor, r.topLeft, Offset(r.left, r.top + handleLen), strokeWidth = strokeW, cap = StrokeCap.Round)
        // Top-right
        drawLine(primaryColor, Offset(r.right, r.top), Offset(r.right - handleLen, r.top), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(primaryColor, Offset(r.right, r.top), Offset(r.right, r.top + handleLen), strokeWidth = strokeW, cap = StrokeCap.Round)
        // Bottom-left
        drawLine(primaryColor, Offset(r.left, r.bottom), Offset(r.left + handleLen, r.bottom), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(primaryColor, Offset(r.left, r.bottom), Offset(r.left, r.bottom - handleLen), strokeWidth = strokeW, cap = StrokeCap.Round)
        // Bottom-right
        drawLine(primaryColor, r.bottomRight, Offset(r.right - handleLen, r.bottom), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(primaryColor, r.bottomRight, Offset(r.right, r.bottom - handleLen), strokeWidth = strokeW, cap = StrokeCap.Round)
    }
}

@Composable
private fun DrawOverlayStage(
    imageRect: Rect,
    activeCrop: NormalizedCropRect,
    selectedColorArgb: Int,
    strokeWidthFraction: Float,
    isHighlighter: Boolean,
    liveStroke: DrawStroke?,
    onStrokeUpdate: (DrawStroke?) -> Unit,
    onStrokeCommit: (DrawStroke) -> Unit
) {
    var activePoints by remember { mutableStateOf<List<NormalizedPoint>>(emptyList()) }

    fun toPreCropNormalized(pos: Offset): NormalizedPoint {
        val nx = ((pos.x - imageRect.left) / imageRect.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val ny = ((pos.y - imageRect.top) / imageRect.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return NormalizedPoint(
            x = activeCrop.left + nx * activeCrop.width,
            y = activeCrop.top + ny * activeCrop.height
        )
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(imageRect, activeCrop, selectedColorArgb, strokeWidthFraction, isHighlighter) {
                detectDragGestures(
                    onDragStart = { offset ->
                        if (imageRect.contains(offset)) {
                            val pt = toPreCropNormalized(offset)
                            activePoints = listOf(pt)
                            onStrokeUpdate(
                                DrawStroke(
                                    points = activePoints,
                                    colorArgb = selectedColorArgb,
                                    widthFraction = strokeWidthFraction,
                                    isHighlighter = isHighlighter
                                )
                            )
                        }
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        if (activePoints.isNotEmpty()) {
                            val pt = toPreCropNormalized(change.position)
                            val last = activePoints.last()
                            if (hypot((pt.x - last.x).toDouble(), (pt.y - last.y).toDouble()) > 0.0025) {
                                activePoints = activePoints + pt
                                onStrokeUpdate(
                                    DrawStroke(
                                        points = activePoints,
                                        colorArgb = selectedColorArgb,
                                        widthFraction = strokeWidthFraction,
                                        isHighlighter = isHighlighter
                                    )
                                )
                            }
                        }
                    },
                    onDragEnd = {
                        if (activePoints.isNotEmpty()) {
                            onStrokeCommit(
                                DrawStroke(
                                    points = activePoints,
                                    colorArgb = selectedColorArgb,
                                    widthFraction = strokeWidthFraction,
                                    isHighlighter = isHighlighter
                                )
                            )
                            activePoints = emptyList()
                        } else {
                            onStrokeUpdate(null)
                        }
                    },
                    onDragCancel = {
                        activePoints = emptyList()
                        onStrokeUpdate(null)
                    }
                )
            }
            .testTag("editor_draw_canvas")
    ) {
        val stroke = liveStroke ?: return@Canvas
        if (stroke.points.isEmpty()) return@Canvas
        val minDim = min(imageRect.width, imageRect.height).coerceAtLeast(1f)
        val strokeColor = Color(stroke.colorArgb).copy(
            alpha = if (stroke.isHighlighter) 0.45f else 1f
        )
        val widthPx = (stroke.widthFraction * minDim).coerceAtLeast(2f)

        val path = Path()
        var prevX = 0f
        var prevY = 0f
        stroke.points.forEachIndexed { idx, pt ->
            val sx = imageRect.left + ((pt.x - activeCrop.left) / activeCrop.width.coerceAtLeast(0.01f)) * imageRect.width
            val sy = imageRect.top + ((pt.y - activeCrop.top) / activeCrop.height.coerceAtLeast(0.01f)) * imageRect.height
            if (idx == 0) {
                path.moveTo(sx, sy)
            } else {
                path.quadraticTo(prevX, prevY, (prevX + sx) * 0.5f, (prevY + sy) * 0.5f)
            }
            prevX = sx
            prevY = sy
        }
        path.lineTo(prevX, prevY)

        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(
                width = widthPx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            ),
            blendMode = BlendMode.SrcOver
        )
    }
}

private fun computeFitRect(
    containerW: Float,
    containerH: Float,
    imageW: Float,
    imageH: Float
): Rect {
    if (imageW <= 0f || imageH <= 0f) return Rect(0f, 0f, containerW, containerH)
    val scale = min(containerW / imageW, containerH / imageH)
    val drawnW = imageW * scale
    val drawnH = imageH * scale
    val left = (containerW - drawnW) * 0.5f
    val top = (containerH - drawnH) * 0.5f
    return Rect(left, top, left + drawnW, top + drawnH)
}

private fun toScreenRect(crop: NormalizedCropRect, imageRect: Rect): Rect {
    return Rect(
        left = imageRect.left + crop.left * imageRect.width,
        top = imageRect.top + crop.top * imageRect.height,
        right = imageRect.left + crop.right * imageRect.width,
        bottom = imageRect.top + crop.bottom * imageRect.height
    )
}

private fun detectCropHandle(
    pos: Offset,
    r: Rect,
    hitRadius: Float
): CropHandle {
    fun near(a: Offset, b: Offset): Boolean =
        hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()) <= hitRadius

    return when {
        near(pos, r.topLeft) -> CropHandle.TOP_LEFT
        near(pos, Offset(r.right, r.top)) -> CropHandle.TOP_RIGHT
        near(pos, Offset(r.left, r.bottom)) -> CropHandle.BOTTOM_LEFT
        near(pos, r.bottomRight) -> CropHandle.BOTTOM_RIGHT
        abs(pos.x - r.left) <= hitRadius && pos.y in r.top..r.bottom -> CropHandle.LEFT
        abs(pos.x - r.right) <= hitRadius && pos.y in r.top..r.bottom -> CropHandle.RIGHT
        abs(pos.y - r.top) <= hitRadius && pos.x in r.left..r.right -> CropHandle.TOP
        abs(pos.y - r.bottom) <= hitRadius && pos.x in r.left..r.right -> CropHandle.BOTTOM
        r.contains(pos) -> CropHandle.BODY
        else -> CropHandle.NONE
    }
}

private fun applyCropDrag(
    crop: NormalizedCropRect,
    handle: CropHandle,
    dxNorm: Float,
    dyNorm: Float,
    imageAspect: Float,
    lockedAspect: Float?
): NormalizedCropRect {
    val minSize = NormalizedCropRect.MIN_EXTENT
    if (handle == CropHandle.BODY) {
        val w = crop.width
        val h = crop.height
        val newLeft = (crop.left + dxNorm).coerceIn(0f, 1f - w)
        val newTop = (crop.top + dyNorm).coerceIn(0f, 1f - h)
        return NormalizedCropRect(newLeft, newTop, newLeft + w, newTop + h)
    }

    var l = crop.left
    var t = crop.top
    var r = crop.right
    var b = crop.bottom

    when (handle) {
        CropHandle.TOP_LEFT -> {
            l = (l + dxNorm).coerceIn(0f, r - minSize)
            t = (t + dyNorm).coerceIn(0f, b - minSize)
        }
        CropHandle.TOP_RIGHT -> {
            r = (r + dxNorm).coerceIn(l + minSize, 1f)
            t = (t + dyNorm).coerceIn(0f, b - minSize)
        }
        CropHandle.BOTTOM_LEFT -> {
            l = (l + dxNorm).coerceIn(0f, r - minSize)
            b = (b + dyNorm).coerceIn(t + minSize, 1f)
        }
        CropHandle.BOTTOM_RIGHT -> {
            r = (r + dxNorm).coerceIn(l + minSize, 1f)
            b = (b + dyNorm).coerceIn(t + minSize, 1f)
        }
        CropHandle.LEFT -> l = (l + dxNorm).coerceIn(0f, r - minSize)
        CropHandle.RIGHT -> r = (r + dxNorm).coerceIn(l + minSize, 1f)
        CropHandle.TOP -> t = (t + dyNorm).coerceIn(0f, b - minSize)
        CropHandle.BOTTOM -> b = (b + dyNorm).coerceIn(t + minSize, 1f)
        else -> Unit
    }

    if (lockedAspect == null) {
        return NormalizedCropRect(l, t, r, b).normalized()
    }

    // Maintain locked aspect ratio in normalized image coordinates: (w * imageAspect) / h == lockedAspect
    val normAspect = (lockedAspect / imageAspect).coerceIn(0.15f, 6.5f)
    var w = (r - l).coerceAtLeast(minSize)
    var h = w / normAspect

    if (handle == CropHandle.TOP || handle == CropHandle.BOTTOM) {
        h = (b - t).coerceAtLeast(minSize)
        w = h * normAspect
    }

    // Clamp to bounds while preserving exact aspect
    when (handle) {
        CropHandle.TOP_LEFT -> {
            val maxW = min(r, b * normAspect)
            w = w.coerceIn(minSize, maxW)
            h = w / normAspect
            l = r - w
            t = b - h
        }
        CropHandle.TOP_RIGHT -> {
            val maxW = min(1f - l, b * normAspect)
            w = w.coerceIn(minSize, maxW)
            h = w / normAspect
            r = l + w
            t = b - h
        }
        CropHandle.BOTTOM_LEFT -> {
            val maxW = min(r, (1f - t) * normAspect)
            w = w.coerceIn(minSize, maxW)
            h = w / normAspect
            l = r - w
            b = t + h
        }
        else -> {
            val maxW = min(1f - l, (1f - t) * normAspect)
            w = w.coerceIn(minSize, maxW)
            h = w / normAspect
            r = l + w
            b = t + h
        }
    }

    return NormalizedCropRect(l, t, r, b).normalized()
}

private fun fitCropToAspect(
    current: NormalizedCropRect,
    targetAspect: Float,
    imageAspect: Float
): NormalizedCropRect {
    val normRatio = (targetAspect / imageAspect.coerceAtLeast(0.1f)).coerceIn(0.15f, 6.5f)
    val cx = (current.left + current.right) * 0.5f
    val cy = (current.top + current.bottom) * 0.5f

    var w = current.width
    var h = w / normRatio
    if (h > current.height) {
        h = current.height
        w = h * normRatio
    }
    w = max(w, NormalizedCropRect.MIN_EXTENT).coerceAtMost(1f)
    h = (w / normRatio).coerceAtMost(1f)
    w = h * normRatio

    val left = (cx - w * 0.5f).coerceIn(0f, 1f - w)
    val top = (cy - h * 0.5f).coerceIn(0f, 1f - h)
    return NormalizedCropRect(left, top, left + w, top + h).normalized()
}
