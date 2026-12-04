package com.example.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.HdrStrong
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Portrait
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ai.AiEditPreset
import com.example.ai.AiPhotoEditorService
import com.example.data.PhotoItem
import com.example.viewmodel.AiEditorUiState

@Composable
fun AiPhotoEditorOverlay(
    photo: PhotoItem,
    editorState: AiEditorUiState,
    editHistory: List<Bitmap>,
    lastInstruction: String,
    isSaving: Boolean,
    onClose: () -> Unit,
    onApplyEdit: (instruction: String, label: String?) -> Unit,
    onCancelEdit: () -> Unit,
    onUndo: () -> Unit,
    onReset: () -> Unit,
    onSaveCopy: () -> Unit
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var customPrompt by remember(photo.id) { mutableStateOf("") }
    var selectedPresetId by remember(photo.id) { mutableStateOf<String?>(null) }
    var compareToggleOriginal by remember(photo.id) { mutableStateOf(false) }
    var isHoldingCompare by remember(photo.id) { mutableStateOf(false) }

    val currentEditedBitmap = editHistory.lastOrNull()
    val hasEdits = currentEditedBitmap != null
    val isProcessing = editorState is AiEditorUiState.Processing
    val showingOriginal = !hasEdits || compareToggleOriginal || isHoldingCompare

    BackHandler {
        if (isProcessing) {
            onCancelEdit()
        } else {
            onClose()
        }
    }

    val darkSurface = Color(0xFF0B0D11)
    val panelSurface = Color(0xFF151820)
    val accentBlue = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(darkSurface)
            .imePadding()
            .testTag("ai_photo_editor_overlay")
    ) {
        // 1. Studio Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (isProcessing) onCancelEdit() else onClose()
                },
                modifier = Modifier.testTag("ai_editor_close_button")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF8AB4F8),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.ai_editor_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (hasEdits) {
                        "${editHistory.size} edit${if (editHistory.size == 1) "" else "s"} applied"
                    } else {
                        photo.displayName
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (hasEdits && !isProcessing) {
                IconButton(
                    onClick = {
                        compareToggleOriginal = false
                        onUndo()
                    },
                    modifier = Modifier.testTag("ai_editor_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(R.string.ai_editor_undo),
                        tint = Color.White
                    )
                }

                IconButton(
                    onClick = {
                        compareToggleOriginal = false
                        selectedPresetId = null
                        onReset()
                    },
                    modifier = Modifier.testTag("ai_editor_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = stringResource(R.string.ai_editor_reset),
                        tint = Color.White
                    )
                }
            }

            Button(
                onClick = onSaveCopy,
                enabled = hasEdits && !isProcessing && !isSaving,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentBlue,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = Color.White.copy(alpha = 0.14f),
                    disabledContentColor = Color.White.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .padding(end = 6.dp)
                    .testTag("ai_editor_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ai_editor_saving),
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ai_editor_save_copy),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // 2. Main Photo Preview Canvas (with Press-and-Hold Original Comparison)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black)
                .pointerInput(hasEdits) {
                    if (hasEdits) {
                        detectTapGestures(
                            onPress = {
                                isHoldingCompare = true
                                tryAwaitRelease()
                                isHoldingCompare = false
                            }
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (showingOriginal || currentEditedBitmap == null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(photo.uri)
                        .crossfade(true)
                        .build(),
                    contentDescription = photo.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val imageBitmap = remember(currentEditedBitmap) {
                    currentEditedBitmap.asImageBitmap()
                }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = stringResource(R.string.ai_editor_edited_badge),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Original / AI Edited state pill & Compare toggle
            if (hasEdits && !isProcessing) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (showingOriginal) {
                            Color.Black.copy(alpha = 0.72f)
                        } else {
                            Color(0xFF1A73E8).copy(alpha = 0.9f)
                        },
                        contentColor = Color.White
                    ) {
                        Text(
                            text = stringResource(
                                if (showingOriginal) R.string.ai_editor_original_badge
                                else R.string.ai_editor_edited_badge
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                Surface(
                    onClick = { compareToggleOriginal = !compareToggleOriginal },
                    shape = RoundedCornerShape(50),
                    color = if (compareToggleOriginal) Color.White else Color.Black.copy(alpha = 0.68f),
                    contentColor = if (compareToggleOriginal) Color.Black else Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .testTag("ai_editor_compare_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Compare,
                            contentDescription = stringResource(R.string.ai_editor_compare),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.ai_editor_compare),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.56f),
                    contentColor = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ai_editor_hold_to_compare),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Active AI Generation Shimmer + Progress Overlay
            androidx.compose.animation.AnimatedVisibility(
                visible = isProcessing,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                val processingLabel = (editorState as? AiEditorUiState.Processing)?.activeLabel.orEmpty()
                AiProcessingShimmerOverlay(
                    activeLabel = processingLabel,
                    onCancel = onCancelEdit
                )
            }
        }

        // 3. Error Banner (visible, transparent failure feedback — no mocks)
        if (editorState is AiEditorUiState.Error) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .testTag("ai_editor_error_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = editorState.message,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (lastInstruction.isNotBlank()) {
                        TextButton(
                            onClick = { onApplyEdit(lastInstruction, null) },
                            modifier = Modifier.testTag("ai_editor_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.ai_editor_retry))
                        }
                    }
                }
            }
        }

        // Optional AI summary note on success
        val summaryNote = (editorState as? AiEditorUiState.Success)?.summary
        if (!summaryNote.isNullOrBlank() && !isProcessing) {
            Text(
                text = summaryNote,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
            )
        }

        // 4. Bottom Studio Controls Panel
        Surface(
            color = panelSurface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 14.dp, bottom = 14.dp)
            ) {
                // Curated One-Tap AI Presets
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AiPhotoEditorService.PRESETS, key = { it.id }) { preset ->
                        val isSelected = selectedPresetId == preset.id
                        FilterChip(
                            selected = isSelected,
                            enabled = !isProcessing,
                            onClick = {
                                selectedPresetId = preset.id
                                compareToggleOriginal = false
                                keyboardController?.hide()
                                onApplyEdit(preset.instruction, preset.label)
                            },
                            label = {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = presetIcon(preset),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White.copy(alpha = 0.08f),
                                labelColor = Color.White.copy(alpha = 0.92f),
                                iconColor = Color(0xFF8AB4F8),
                                selectedContainerColor = Color(0xFF1A73E8),
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = !isProcessing,
                                selected = isSelected,
                                borderColor = Color.White.copy(alpha = 0.14f),
                                selectedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.testTag("ai_preset_${preset.id}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Custom Natural-Language AI Prompt Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customPrompt,
                        onValueChange = { customPrompt = it },
                        enabled = !isProcessing,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.ai_editor_prompt_placeholder),
                                color = Color.White.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color.White.copy(alpha = 0.07f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
                            focusedBorderColor = Color(0xFF8AB4F8),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                            cursorColor = Color(0xFF8AB4F8)
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (customPrompt.isNotBlank() && !isProcessing) {
                                    selectedPresetId = null
                                    compareToggleOriginal = false
                                    keyboardController?.hide()
                                    onApplyEdit(customPrompt, null)
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_editor_prompt_input")
                    )

                    FilledIconButton(
                        onClick = {
                            if (customPrompt.isNotBlank() && !isProcessing) {
                                selectedPresetId = null
                                compareToggleOriginal = false
                                keyboardController?.hide()
                                onApplyEdit(customPrompt, null)
                            }
                        },
                        enabled = customPrompt.isNotBlank() && !isProcessing,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color(0xFF1A73E8),
                            contentColor = Color.White,
                            disabledContainerColor = Color.White.copy(alpha = 0.12f),
                            disabledContentColor = Color.White.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("ai_editor_apply_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoFixHigh,
                            contentDescription = stringResource(R.string.ai_editor_apply),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiProcessingShimmerOverlay(
    activeLabel: String,
    onCancel: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "aiShimmer")
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aiShimmerOffset"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.46f),
                        Color(0xFF8AB4F8).copy(alpha = 0.22f),
                        Color.Black.copy(alpha = 0.46f)
                    ),
                    start = Offset(shimmerOffset * 900f - 300f, 0f),
                    end = Offset(shimmerOffset * 900f + 300f, 900f)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF161A24).copy(alpha = 0.92f),
            modifier = Modifier
                .padding(horizontal = 28.dp)
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1A73E8).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = Color(0xFF8AB4F8),
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(30.dp)
                    )
                }

                if (activeLabel.isNotBlank()) {
                    Text(
                        text = activeLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }

                Text(
                    text = stringResource(R.string.ai_editor_processing),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f)
                )

                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.testTag("ai_editor_cancel_processing_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    }
}

private fun presetIcon(preset: AiEditPreset): ImageVector {
    return when (preset.id) {
        "auto_enhance" -> Icons.Filled.AutoFixHigh
        "golden_hour" -> Icons.Filled.WbTwilight
        "hdr_pop" -> Icons.Filled.HdrStrong
        "studio_portrait" -> Icons.Filled.Portrait
        "clean_up" -> Icons.Filled.CleaningServices
        "cinematic" -> Icons.Filled.MovieFilter
        "bw_film" -> Icons.Filled.FilterBAndW
        "sky_boost" -> Icons.Filled.WbSunny
        else -> Icons.Filled.Contrast
    }
}
