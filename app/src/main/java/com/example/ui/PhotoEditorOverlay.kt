package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Rotate90DegreesCw
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PhotoItem
import com.example.editor.AdjustTool
import com.example.editor.CropAspectRatio
import com.example.editor.DrawStroke
import com.example.editor.GeminiAiEditState
import com.example.editor.GeminiEditMode
import com.example.editor.GeminiEditPreset
import com.example.editor.NormalizedCropRect
import com.example.editor.NormalizedPoint
import com.example.editor.OfflinePhotoEditorEngine
import com.example.editor.PhotoEditRecipe
import com.example.editor.PhotoFilterPreset
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private enum class EditorTab(val label: String, val icon: ImageVector) {
    GEMINI_AI("Gemini AI", Icons.Filled.AutoAwesome),
    CROP("Crop", Icons.Filled.Crop),
    FILTERS("Filters", Icons.Filled.Palette),
    ADJUST("Adjust", Icons.Filled.Tune),
    MARKUP("Markup", Icons.Filled.Brush)
}

private data class EditorSnapshot(
    val recipe: PhotoEditRecipe,
    val aiBitmap: Bitmap?
)

@Composable
fun PhotoEditorOverlay(
    photo: PhotoItem,
    geminiEditState: GeminiAiEditState = GeminiAiEditState.Idle,
    onRunGeminiMagicEdit: (Bitmap, String, (Bitmap) -> Unit) -> Unit = { _, _, _ -> },
    onRunGeminiSmartGrade: (Bitmap, String, PhotoEditRecipe, (PhotoEditRecipe, String) -> Unit) -> Unit = { _, _, _, _ -> },
    onClearGeminiState: (Boolean) -> Unit = {},
    onSave: (PhotoEditRecipe, Bitmap?, (Uri?) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var originalBaseBitmap by remember(photo.id) { mutableStateOf<Bitmap?>(null) }
    var activeAiBitmap by remember(photo.id) { mutableStateOf<Bitmap?>(null) }
    val generatedAiBitmaps = remember(photo.id) { mutableListOf<Bitmap>() }
    var previewBitmap by remember(photo.id) { mutableStateOf<Bitmap?>(null) }
    var filterThumbnails by remember(photo.id) { mutableStateOf<Map<PhotoFilterPreset, Bitmap>>(emptyMap()) }
    var isSaving by remember { mutableStateOf(false) }
    var isAutoEnhancing by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var isComparingOriginal by remember { mutableStateOf(false) }

    var activeTab by remember { mutableStateOf(EditorTab.GEMINI_AI) }
    var selectedAdjustTool by remember { mutableStateOf(AdjustTool.EXPOSURE) }
    var aiPromptText by remember(photo.id) { mutableStateOf("") }
    var selectedAiPreset by remember(photo.id) { mutableStateOf<GeminiEditPreset?>(null) }
    var lastAiMode by remember(photo.id) { mutableStateOf(GeminiEditMode.MAGIC_EDIT) }

    var selectedBrushColor by remember { mutableStateOf(Color(0xFFEF4444)) }
    var brushWidthFraction by remember { mutableFloatStateOf(0.012f) }
    var isHighlighter by remember { mutableStateOf(false) }

    var recipe by remember(photo.id) { mutableStateOf(PhotoEditRecipe()) }
    var dragBaselineSnapshot by remember(photo.id) { mutableStateOf<EditorSnapshot?>(null) }
    val undoStack = remember(photo.id) { mutableStateListOf<EditorSnapshot>() }
    val redoStack = remember(photo.id) { mutableStateListOf<EditorSnapshot>() }

    val activeBaseBitmap = activeAiBitmap ?: originalBaseBitmap
    val hasAnyEdits = recipe.hasEdits() || activeAiBitmap != null
    val isAiBusy = geminiEditState is GeminiAiEditState.Generating

    fun pushSnapshot(nextRecipe: PhotoEditRecipe, nextAiBitmap: Bitmap? = activeAiBitmap, recordUndo: Boolean = true) {
        dragBaselineSnapshot = null
        if (nextRecipe == recipe && nextAiBitmap === activeAiBitmap) return
        if (recordUndo) {
            undoStack.add(EditorSnapshot(recipe, activeAiBitmap))
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
        recipe = nextRecipe
        activeAiBitmap = nextAiBitmap
    }

    fun pushRecipeUpdate(nextRecipe: PhotoEditRecipe, recordUndo: Boolean = true) {
        pushSnapshot(nextRecipe = nextRecipe, nextAiBitmap = activeAiBitmap, recordUndo = recordUndo)
    }

    fun updateRecipeDuringDrag(nextRecipe: PhotoEditRecipe) {
        if (dragBaselineSnapshot == null) {
            dragBaselineSnapshot = EditorSnapshot(recipe, activeAiBitmap)
        }
        recipe = nextRecipe
    }

    fun commitRecipeDrag() {
        val base = dragBaselineSnapshot
        dragBaselineSnapshot = null
        if (base != null && (base.recipe != recipe || base.aiBitmap !== activeAiBitmap)) {
            undoStack.add(base)
            if (undoStack.size > 40) undoStack.removeAt(0)
            redoStack.clear()
        }
    }

    fun performUndo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.add(EditorSnapshot(recipe, activeAiBitmap))
        recipe = prev.recipe
        activeAiBitmap = prev.aiBitmap
    }

    fun performRedo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.add(EditorSnapshot(recipe, activeAiBitmap))
        recipe = next.recipe
        activeAiBitmap = next.aiBitmap
    }

    fun triggerMagicEdit() {
        val input = previewBitmap ?: activeBaseBitmap ?: return
        val prompt = aiPromptText.trim().ifEmpty { selectedAiPreset?.instruction.orEmpty() }
        lastAiMode = GeminiEditMode.MAGIC_EDIT
        onRunGeminiMagicEdit(input, prompt) { editedBitmap ->
            generatedAiBitmaps.add(editedBitmap)
            pushSnapshot(nextRecipe = PhotoEditRecipe(), nextAiBitmap = editedBitmap, recordUndo = true)
        }
    }

    fun triggerSmartTone() {
        val input = activeBaseBitmap ?: return
        val goal = aiPromptText.trim().ifEmpty { selectedAiPreset?.instruction.orEmpty() }
        lastAiMode = GeminiEditMode.SMART_TONE
        onRunGeminiSmartGrade(input, goal, recipe) { nextRecipe, _ ->
            pushRecipeUpdate(nextRecipe, recordUndo = true)
        }
    }

    LaunchedEffect(photo.id, photo.uri) {
        onClearGeminiState(false)
        val decoded = OfflinePhotoEditorEngine.decodeBaseBitmap(
            context = context,
            uri = photo.uri,
            maxEdgePx = OfflinePhotoEditorEngine.PREVIEW_MAX_EDGE_PX
        )
        originalBaseBitmap = decoded
        previewBitmap = decoded
    }

    LaunchedEffect(activeBaseBitmap) {
        val src = activeBaseBitmap ?: return@LaunchedEffect
        val oldThumbs = filterThumbnails
        filterThumbnails = OfflinePhotoEditorEngine.generateFilterThumbnails(src)
        oldThumbs.values.forEach { if (!it.isRecycled) it.recycle() }
    }

    DisposableEffect(photo.id) {
        onDispose {
            onClearGeminiState(true)
            filterThumbnails.values.forEach { if (!it.isRecycled) it.recycle() }
            val currentPreview = previewBitmap
            val currentOrig = originalBaseBitmap
            if (currentPreview != null &&
                currentPreview !== currentOrig &&
                currentPreview !in generatedAiBitmaps &&
                !currentPreview.isRecycled
            ) {
                currentPreview.recycle()
            }
            generatedAiBitmaps.forEach { if (!it.isRecycled) it.recycle() }
            generatedAiBitmaps.clear()
            if (currentOrig != null && !currentOrig.isRecycled) {
                currentOrig.recycle()
            }
        }
    }

    LaunchedEffect(activeBaseBitmap, recipe, activeTab == EditorTab.CROP) {
        val src = activeBaseBitmap ?: return@LaunchedEffect
        val applyCrop = activeTab != EditorTab.CROP
        val rendered = OfflinePhotoEditorEngine.renderBitmap(
            baseBitmap = src,
            recipe = recipe,
            applyCropRect = applyCrop,
            includeStrokes = activeTab != EditorTab.CROP
        )
        val old = previewBitmap
        previewBitmap = rendered
        if (old != null &&
            old !== originalBaseBitmap &&
            old !== src &&
            old !== rendered &&
            old !in generatedAiBitmaps &&
            !old.isRecycled
        ) {
            old.recycle()
        }
    }

    fun requestExit() {
        if (isSaving) return
        if (hasAnyEdits) {
            showDiscardDialog = true
        } else {
            onClearGeminiState(true)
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
            .imePadding()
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
                    enabled = undoStack.isNotEmpty() && !isSaving && !isAiBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("editor_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.editor_undo),
                        tint = if (undoStack.isNotEmpty() && !isAiBusy) Color.White else Color.White.copy(alpha = 0.35f)
                    )
                }

                IconButton(
                    onClick = { performRedo() },
                    enabled = redoStack.isNotEmpty() && !isSaving && !isAiBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("editor_redo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = stringResource(R.string.editor_redo),
                        tint = if (redoStack.isNotEmpty() && !isAiBusy) Color.White else Color.White.copy(alpha = 0.35f)
                    )
                }

                IconButton(
                    onClick = {
                        onClearGeminiState(false)
                        pushSnapshot(nextRecipe = PhotoEditRecipe(), nextAiBitmap = null, recordUndo = true)
                    },
                    enabled = hasAnyEdits && !isSaving && !isAiBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("editor_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.editor_reset),
                        tint = if (hasAnyEdits && !isAiBusy) Color.White else Color.White.copy(alpha = 0.35f)
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // Auto-Enhance
                IconButton(
                    onClick = {
                        val src = activeBaseBitmap ?: return@IconButton
                        if (isAutoEnhancing || isSaving || isAiBusy) return@IconButton
                        isAutoEnhancing = true
                        scope.launch {
                            val enhanced = OfflinePhotoEditorEngine.computeAutoEnhance(src, recipe)
                            pushRecipeUpdate(enhanced)
                            isAutoEnhancing = false
                        }
                    },
                    enabled = activeBaseBitmap != null && !isSaving && !isAiBusy,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("editor_auto_enhance_button")
                ) {
                    if (isAutoEnhancing) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AutoFixHigh,
                            contentDescription = stringResource(R.string.editor_auto_enhance),
                            tint = Color(0xFFFBBF24)
                        )
                    }
                }

                // Hold to compare Original
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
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
                    Icon(
                        imageVector = Icons.Filled.Compare,
                        contentDescription = stringResource(R.string.editor_compare),
                        tint = if (isComparingOriginal) Color(0xFFFBBF24) else Color.White.copy(alpha = 0.9f)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Button(
                    onClick = {
                        if (isSaving || isAiBusy) return@Button
                        isSaving = true
                        onSave(recipe, activeAiBitmap) { _ ->
                            isSaving = false
                            onDismiss()
                        }
                    },
                    enabled = !isSaving && !isAiBusy && activeBaseBitmap != null,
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

            // Center Image Canvas
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                val displayedBitmap = if (isComparingOriginal) originalBaseBitmap else previewBitmap
                if (displayedBitmap == null) {
                    CircularProgressIndicator(color = Color.White)
                } else {
                    BoxWithConstraints(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val density = LocalDensity.current
                        val containerW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                        val containerH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                        val bmpAspect = displayedBitmap.width.toFloat() / displayedBitmap.height.coerceAtLeast(1).toFloat()
                        val containerAspect = containerW / containerH

                        val (renderW, renderH) = if (bmpAspect > containerAspect) {
                            containerW to (containerW / bmpAspect)
                        } else {
                            (containerH * bmpAspect) to containerH
                        }

                        Box(
                            modifier = Modifier
                                .size(
                                    width = with(density) { renderW.toDp() },
                                    height = with(density) { renderH.toDp() }
                                )
                        ) {
                            Image(
                                bitmap = displayedBitmap.asImageBitmap(),
                                contentDescription = photo.displayName,
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )

                            if (!isComparingOriginal && activeTab == EditorTab.CROP && !isAiBusy) {
                                CropOverlayGrid(
                                    cropRect = recipe.cropRect,
                                    aspectRatio = recipe.aspectRatio,
                                    imageAspect = bmpAspect,
                                    onCropRectChange = { updated ->
                                        recipe = recipe.copy(cropRect = updated)
                                    },
                                    onCommit = { prev ->
                                        if (prev != recipe.cropRect) {
                                            undoStack.add(EditorSnapshot(recipe.copy(cropRect = prev), activeAiBitmap))
                                            redoStack.clear()
                                        }
                                    }
                                )
                            }

                            if (!isComparingOriginal && activeTab == EditorTab.MARKUP && !isAiBusy) {
                                MarkupDrawCanvas(
                                    strokes = recipe.strokes,
                                    cropRect = recipe.cropRect,
                                    brushColor = selectedBrushColor,
                                    brushWidthFraction = brushWidthFraction,
                                    isHighlighter = isHighlighter,
                                    onAddStroke = { stroke ->
                                        pushRecipeUpdate(recipe.copy(strokes = recipe.strokes + stroke))
                                    }
                                )
                            }

                            if (geminiEditState is GeminiAiEditState.Generating) {
                                GeminiGeneratingShimmerOverlay(
                                    mode = geminiEditState.mode,
                                    onCancel = { onClearGeminiState(true) }
                                )
                            }
                        }

                        if (isComparingOriginal) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 12.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.editor_original_badge),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        } else if (activeAiBitmap != null && !isAiBusy) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.88f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(top = 8.dp, start = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.editor_ai_tab),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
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
                        EditorTab.GEMINI_AI -> {
                            GeminiAiControlsPanel(
                                promptText = aiPromptText,
                                selectedPreset = selectedAiPreset,
                                geminiEditState = geminiEditState,
                                enabled = activeBaseBitmap != null && !isSaving,
                                onPromptChange = { updated ->
                                    aiPromptText = updated
                                    if (selectedAiPreset != null && updated != selectedAiPreset?.instruction) {
                                        selectedAiPreset = null
                                    }
                                },
                                onSelectPreset = { preset ->
                                    selectedAiPreset = preset
                                    aiPromptText = preset.instruction
                                },
                                onRunMagicEdit = { triggerMagicEdit() },
                                onRunSmartTone = { triggerSmartTone() },
                                onRetry = {
                                    if (lastAiMode == GeminiEditMode.SMART_TONE) {
                                        triggerSmartTone()
                                    } else {
                                        triggerMagicEdit()
                                    }
                                },
                                onDismissStatus = { onClearGeminiState(false) }
                            )
                        }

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
                                    val src = activeBaseBitmap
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
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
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
                        onClearGeminiState(true)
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
private fun MarkupDrawCanvas(
    strokes: List<DrawStroke>,
    cropRect: NormalizedCropRect,
    brushColor: Color,
    brushWidthFraction: Float,
    isHighlighter: Boolean,
    onAddStroke: (DrawStroke) -> Unit
) {
    val activePoints = remember { mutableStateListOf<NormalizedPoint>() }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(brushColor, brushWidthFraction, isHighlighter, cropRect) {
                detectDragGestures(
                    onDragStart = { start ->
                        activePoints.clear()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val crop = cropRect.normalized()
                        val nx = crop.left + (start.x / w).coerceIn(0f, 1f) * crop.width
                        val ny = crop.top + (start.y / h).coerceIn(0f, 1f) * crop.height
                        activePoints.add(NormalizedPoint(nx, ny))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        val crop = cropRect.normalized()
                        val nx = crop.left + (change.position.x / w).coerceIn(0f, 1f) * crop.width
                        val ny = crop.top + (change.position.y / h).coerceIn(0f, 1f) * crop.height
                        activePoints.add(NormalizedPoint(nx, ny))
                    },
                    onDragEnd = {
                        if (activePoints.isNotEmpty()) {
                            onAddStroke(
                                DrawStroke(
                                    points = activePoints.toList(),
                                    colorArgb = brushColor.toArgb(),
                                    widthFraction = brushWidthFraction,
                                    isHighlighter = isHighlighter
                                )
                            )
                        }
                        activePoints.clear()
                    },
                    onDragCancel = { activePoints.clear() }
                )
            }
    ) {
        val crop = cropRect.normalized()
        val minDim = min(size.width, size.height).coerceAtLeast(1f)

        fun renderStroke(stroke: DrawStroke) {
            if (stroke.points.isEmpty()) return
            val path = Path()
            stroke.points.forEachIndexed { idx, pt ->
                val sx = ((pt.x - crop.left) / crop.width) * size.width
                val sy = ((pt.y - crop.top) / crop.height) * size.height
                if (idx == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
            }
            val color = Color(stroke.colorArgb).copy(alpha = if (stroke.isHighlighter) 0.45f else 1f)
            drawPath(
                path = path,
                color = color,
                style = Stroke(
                    width = (stroke.widthFraction * minDim).coerceAtLeast(3f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        strokes.forEach { renderStroke(it) }
        if (activePoints.isNotEmpty()) {
            renderStroke(
                DrawStroke(
                    points = activePoints.toList(),
                    colorArgb = brushColor.toArgb(),
                    widthFraction = brushWidthFraction,
                    isHighlighter = isHighlighter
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
                            Image(
                                bitmap = thumb.asImageBitmap(),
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

@Composable
private fun GeminiGeneratingShimmerOverlay(
    mode: GeminiEditMode,
    onCancel: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "gemini_shimmer")
    val progress by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gemini_shimmer_sweep"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .testTag("editor_ai_loading_overlay")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sweepWidth = size.width * 0.45f
            val startX = size.width * progress
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.14f),
                    Color(0xFF60A5FA).copy(alpha = 0.18f),
                    Color.Transparent
                ),
                start = Offset(startX - sweepWidth, 0f),
                end = Offset(startX, size.height)
            )
            drawRect(brush = brush)
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF161B22).copy(alpha = 0.94f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = stringResource(
                        if (mode == GeminiEditMode.MAGIC_EDIT) {
                            R.string.editor_ai_generating_notice
                        } else {
                            R.string.editor_ai_grading_notice
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("editor_ai_cancel_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GeminiAiControlsPanel(
    promptText: String,
    selectedPreset: GeminiEditPreset?,
    geminiEditState: GeminiAiEditState,
    enabled: Boolean,
    onPromptChange: (String) -> Unit,
    onSelectPreset: (GeminiEditPreset) -> Unit,
    onRunMagicEdit: () -> Unit,
    onRunSmartTone: () -> Unit,
    onRetry: () -> Unit,
    onDismissStatus: () -> Unit
) {
    val isGenerating = geminiEditState is GeminiAiEditState.Generating

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        if (geminiEditState is GeminiAiEditState.Error) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_ai_error_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = geminiEditState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRetry,
                        enabled = enabled && !isGenerating,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("editor_ai_retry_button")
                    ) {
                        Text(
                            text = stringResource(R.string.editor_ai_retry),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else if (geminiEditState is GeminiAiEditState.Success) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_ai_success_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = geminiEditState.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissStatus,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Quick Gemini AI Preset Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(GeminiEditPreset.entries) { preset ->
                val isSelected = selectedPreset == preset
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.White.copy(alpha = 0.08f)
                    },
                    border = if (isSelected) {
                        null
                    } else {
                        BorderStroke(1.dp, Color(preset.badgeColorHex).copy(alpha = 0.45f))
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = enabled && !isGenerating) {
                            onSelectPreset(preset)
                        }
                        .testTag("editor_ai_preset_${preset.name.lowercase()}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else Color(preset.badgeColorHex)
                                )
                        )
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else Color.White
                        )
                    }
                }
            }
        }

        // Prompt Input Field
        OutlinedTextField(
            value = promptText,
            onValueChange = onPromptChange,
            enabled = enabled && !isGenerating,
            singleLine = true,
            placeholder = {
                Text(
                    text = stringResource(R.string.editor_ai_prompt_hint),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.White.copy(alpha = 0.48f)
                )
            },
            trailingIcon = {
                if (promptText.isNotEmpty() && !isGenerating) {
                    IconButton(
                        onClick = { onPromptChange("") },
                        modifier = Modifier.testTag("editor_ai_clear_prompt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_clear_search),
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (enabled && !isGenerating && promptText.isNotBlank()) {
                        onRunMagicEdit()
                    }
                }
            ),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                disabledTextColor = Color.White.copy(alpha = 0.5f),
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                cursorColor = MaterialTheme.colorScheme.primary,
                focusedContainerColor = Color.White.copy(alpha = 0.05f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.04f)
            ),
            textStyle = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_ai_prompt_input")
        )

        // Action Buttons: Gemini Magic Edit (Generative) & AI Smart Tone (Fast Grading)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onRunMagicEdit,
                enabled = enabled && !isGenerating && (promptText.isNotBlank() || selectedPreset != null),
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1.25f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("editor_ai_magic_edit_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.editor_ai_generate_button),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onRunSmartTone,
                enabled = enabled && !isGenerating,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("editor_ai_smart_tone_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoFixHigh,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.editor_ai_smart_grade_button),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
