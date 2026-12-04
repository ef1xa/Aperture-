package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import com.example.R
import com.example.data.ExportMatchStatus
import com.example.data.GooglePhotosExportAnalysis
import com.example.data.GooglePhotosExportCandidate
import com.example.data.GooglePhotosSyncSummary
import com.example.data.ImportDuplicateAnalysis
import com.example.data.ImportDuplicatePolicy
import com.example.data.PhotoItem

@Composable
fun GooglePhotosSyncSheet(
    summary: GooglePhotosSyncSummary,
    isGooglePhotosInstalled: Boolean,
    keepHigherQualityOnGooglePhotos: Boolean,
    skipDuplicatesOnGooglePhotos: Boolean,
    autoSyncCheck: Boolean,
    onSyncNow: () -> Unit,
    onExportPendingToGooglePhotos: () -> Unit,
    onImportFromGooglePhotos: () -> Unit,
    onOpenGooglePhotosApp: () -> Unit,
    onOpenCloudMediaSettings: (() -> Unit)?,
    onOpenSettings: () -> Unit = {},
    onReviewDuplicates: () -> Unit = {},
    onDeleteLowerQualityDuplicates: (permanently: Boolean) -> Unit = {},
    onAutoClose: () -> Unit = {}
) {
    var showCleanupConfirmDialog by remember { mutableStateOf(false) }
    var deletePermanently by remember { mutableStateOf(false) }
    val initialCompletedSeq = remember { summary.syncCompletedSeq }
    var syncRequestedInSheet by remember { mutableStateOf(summary.isSyncing) }
    var showSyncFinishedCard by remember { mutableStateOf(false) }

    LaunchedEffect(summary.isSyncing) {
        if (summary.isSyncing) {
            syncRequestedInSheet = true
            showSyncFinishedCard = false
        }
    }

    LaunchedEffect(summary.isSyncing, summary.syncCompletedSeq, syncRequestedInSheet) {
        if (syncRequestedInSheet && !summary.isSyncing && summary.syncCompletedSeq > initialCompletedSeq) {
            showSyncFinishedCard = true
            delay(750L)
            onAutoClose()
        }
    }

    val rawProgress = when {
        showSyncFinishedCard -> 1f
        summary.syncTotalCount > 0 ->
            (summary.syncProcessedCount.toFloat() / summary.syncTotalCount.toFloat()).coerceIn(0f, 1f)
        else -> 0f
    }
    val animatedSyncProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 220),
        label = "googlePhotosSyncProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("google_photos_sync_sheet")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.CloudSync,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.google_photos_sync_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (summary.lastSyncMillis > 0L) {
                        "Last synced ${Formatters.formatDateTime(summary.lastSyncMillis)}"
                    } else {
                        "Compare local camera photos & Google Photos library"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AnimatedVisibility(
            visible = summary.isSyncing || showSyncFinishedCard,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (showSyncFinishedCard) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (showSyncFinishedCard) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp)
                    .testTag("gp_sync_progress_card")
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (showSyncFinishedCard) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = if (showSyncFinishedCard) {
                                    "Sync complete"
                                } else {
                                    summary.syncPhaseLabel.ifBlank { "Syncing library & checking duplicates…" }
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (summary.syncTotalCount > 0 || showSyncFinishedCard) {
                                "${(animatedSyncProgress * 100f).roundToInt()}%"
                            } else {
                                "Working…"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (summary.syncTotalCount > 0 || showSyncFinishedCard) {
                        LinearProgressIndicator(
                            progress = { animatedSyncProgress },
                            strokeCap = StrokeCap.Round,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .testTag("gp_sync_progress_bar")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (showSyncFinishedCard) {
                                "Checked ${summary.syncTotalCount} step(s) • Closing automatically"
                            } else {
                                "${summary.syncProcessedCount} of ${summary.syncTotalCount} items analyzed"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LinearProgressIndicator(
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .testTag("gp_sync_progress_bar")
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 2x2 sync status tiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SyncMetricTile(
                value = "${summary.syncedLibraryCount}",
                label = "In Photos",
                modifier = Modifier.weight(1f)
            )
            SyncMetricTile(
                value = "${summary.backedUpLocalCount}",
                label = "Matched",
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SyncMetricTile(
                value = "${summary.pendingUploadCount}",
                label = "New to Export",
                highlight = summary.pendingUploadCount > 0,
                modifier = Modifier.weight(1f)
            )
            SyncMetricTile(
                value = "${summary.upgradesAvailableCount}",
                label = "HQ Upgrades",
                highlight = summary.upgradesAvailableCount > 0,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        val activePolicies = buildList {
            if (keepHigherQualityOnGooglePhotos) add("Keep highest quality")
            if (skipDuplicatesOnGooglePhotos) add("Skip exact duplicates")
            if (autoSyncCheck) add("Auto-check scans")
        }
        Surface(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gp_sync_policy_summary_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sync policies (Settings)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (activePolicies.isEmpty()) {
                            "All filters disabled • Tap to configure in Settings"
                        } else {
                            activePolicies.joinToString(" • ")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onSyncNow,
            enabled = !summary.isSyncing,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gp_sync_now_button")
        ) {
            if (summary.isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.CloudSync,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                if (summary.isSyncing) {
                    "Syncing library & checking duplicates…"
                } else {
                    stringResource(R.string.action_sync_google_photos_now)
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        FilledTonalButton(
            onClick = onExportPendingToGooglePhotos,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gp_sync_export_pending_button")
        ) {
            Icon(
                imageVector = Icons.Filled.CloudUpload,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            val exportCount = summary.pendingUploadCount + summary.upgradesAvailableCount
            Text(
                if (exportCount > 0) {
                    "Export $exportCount New / Upgrade Item(s)"
                } else {
                    stringResource(R.string.action_export_google_photos)
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onImportFromGooglePhotos,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gp_sync_import_button")
        ) {
            Icon(
                imageVector = Icons.Filled.CloudDownload,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.action_import_google_photos_long))
        }

        if (summary.lowerQualityDuplicateCount > 0 || summary.lowerQualityLocalCount > 0) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gp_sync_duplicate_cleanup_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HighQuality,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val totalOffer = maxOf(
                                summary.lowerQualityDuplicateCount,
                                summary.lowerQualityLocalCount
                            )
                            Text(
                                text = "$totalOffer lower-quality duplicate(s) detected",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            val detailText = buildString {
                                append("Keeps highest quality photo across Phone Storage & Google Photos")
                                if (summary.lowerQualityPhoneCount > 0 || summary.lowerQualityGooglePhotosCount > 0) {
                                    append(" (${summary.lowerQualityPhoneCount} phone, ${summary.lowerQualityGooglePhotosCount} Google Photos)")
                                }
                                if (summary.reclaimableDuplicateBytes > 0L) {
                                    append(" • Save ${Formatters.formatFileSize(summary.reclaimableDuplicateBytes)}")
                                }
                            }
                            Text(
                                text = detailText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.88f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (summary.lowerQualityDuplicateCount > 0) {
                            Button(
                                onClick = {
                                    deletePermanently = false
                                    showCleanupConfirmDialog = true
                                },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("gp_sync_delete_lower_dupes_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CleaningServices,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Delete (${summary.lowerQualityDuplicateCount})",
                                    maxLines = 1
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onReviewDuplicates,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gp_sync_review_dupes_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FilterNone,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Review", maxLines = 1)
                        }
                    }
                }
            }
        }

        if (isGooglePhotosInstalled || onOpenCloudMediaSettings != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isGooglePhotosInstalled) {
                    OutlinedButton(
                        onClick = onOpenGooglePhotosApp,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Photos", maxLines = 1)
                    }
                }
                if (onOpenCloudMediaSettings != null) {
                    OutlinedButton(
                        onClick = onOpenCloudMediaSettings,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cloud Access", maxLines = 1)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
    }

    if (showCleanupConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showCleanupConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text("Delete ${summary.lowerQualityDuplicateCount} lower-quality duplicate(s)?")
            },
            text = {
                Column {
                    Text(
                        text = "Aperture will keep the highest-quality copy across Phone Storage and Google Photos in all ${summary.duplicateGroupCount} group(s) and remove lower-quality copies (${Formatters.formatFileSize(summary.reclaimableDuplicateBytes)}).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { deletePermanently = !deletePermanently }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = deletePermanently,
                            onCheckedChange = { deletePermanently = it }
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
                        val perm = deletePermanently
                        showCleanupConfirmDialog = false
                        onDeleteLowerQualityDuplicates(perm)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("gp_sync_confirm_delete_dupes_button")
                ) {
                    Text(
                        if (deletePermanently) {
                            stringResource(R.string.recycle_bin_delete_forever)
                        } else {
                            stringResource(R.string.action_move_to_bin)
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCleanupConfirmDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SyncMetricTile(
    value: String,
    label: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlight) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = if (highlight) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (highlight) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SyncPolicySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun GooglePhotosExportSheet(
    analysis: GooglePhotosExportAnalysis,
    defaultSkipDuplicates: Boolean,
    defaultKeepHigherQuality: Boolean,
    onOpenInGooglePhotos: (PhotoItem) -> Unit,
    onConfirmExport: (
        toExport: List<GooglePhotosExportCandidate>,
        lowerQualityLocalToTrash: List<PhotoItem>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    // All files start selected by default so batch export is ready immediately;
    // users can still toggle exclusion switches or individual checkboxes.
    var excludeLowerQualityLocal by remember(analysis) { mutableStateOf(false) }
    var excludeExactDuplicates by remember(analysis) { mutableStateOf(false) }
    var trashLowerQualityLocalCopies by remember(analysis) { mutableStateOf(false) }

    val selectionOverrides = remember(analysis) {
        mutableStateMapOf<String, Boolean>().apply {
            analysis.candidates.forEach { put(it.photo.id, true) }
        }
    }

    fun applyFilterSelection(skipLowerLocal: Boolean, skipExact: Boolean) {
        analysis.candidates.forEach { item ->
            val include = when (item.status) {
                ExportMatchStatus.NEW_TO_GOOGLE_PHOTOS -> true
                ExportMatchStatus.HIGHER_QUALITY_UPGRADE -> true
                ExportMatchStatus.LOWER_QUALITY_LOCAL -> !skipLowerLocal
                ExportMatchStatus.EXACT_ALREADY_ON_GOOGLE_PHOTOS -> !skipExact
            }
            selectionOverrides[item.photo.id] = include
        }
    }

    val selectedCandidates = analysis.candidates.filter { item ->
        selectionOverrides[item.photo.id] == true
    }
    val allSelected = analysis.candidates.isNotEmpty() && selectedCandidates.size == analysis.candidates.size
    val lowerQualityLocalItems = analysis.candidates
        .filter { it.status == ExportMatchStatus.LOWER_QUALITY_LOCAL }
        .map { it.photo }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("google_photos_export_sheet")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.gp_export_sheet_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "Checked ${analysis.totalCount} item(s) against Google Photos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExportCountPill(
                text = "${analysis.newCount} New",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
            ExportCountPill(
                text = "${analysis.upgradeCount} HQ Upgrades",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
            )
            ExportCountPill(
                text = "${analysis.exactDuplicateCount + analysis.lowerQualityLocalCount} Matched",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                SyncPolicySwitchRow(
                    title = "Skip lower-quality local duplicates",
                    subtitle = if (defaultKeepHigherQuality) {
                        "Uncheck lower-res local copies when Google Photos already holds higher quality"
                    } else {
                        "Keep higher quality on Google Photos & exclude lower-res local copies"
                    },
                    checked = excludeLowerQualityLocal,
                    onCheckedChange = { checked ->
                        excludeLowerQualityLocal = checked
                        applyFilterSelection(checked, excludeExactDuplicates)
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SyncPolicySwitchRow(
                    title = "Skip exact duplicates (${analysis.exactDuplicateCount})",
                    subtitle = if (defaultSkipDuplicates) {
                        "Uncheck files already matched identically on Google Photos"
                    } else {
                        "Exclude exact duplicates already backed up to Google Photos"
                    },
                    checked = excludeExactDuplicates,
                    onCheckedChange = { checked ->
                        excludeExactDuplicates = checked
                        applyFilterSelection(excludeLowerQualityLocal, checked)
                    }
                )
                if (lowerQualityLocalItems.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SyncPolicySwitchRow(
                        title = "Delete ${lowerQualityLocalItems.size} lower-quality local copy(ies)",
                        subtitle = "Keep the higher quality photo on Google Photos & move lower-res local duplicates to Recycle Bin",
                        checked = trashLowerQualityLocalCopies,
                        onCheckedChange = { trashLowerQualityLocalCopies = it }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Select All / Deselect All header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    val target = !allSelected
                    analysis.candidates.forEach { selectionOverrides[it.photo.id] = target }
                    if (target) {
                        excludeLowerQualityLocal = false
                        excludeExactDuplicates = false
                    }
                }
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("gp_export_select_all_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Select all files (${selectedCandidates.size}/${analysis.candidates.size})",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
            Checkbox(
                checked = allSelected,
                onCheckedChange = { target ->
                    analysis.candidates.forEach { selectionOverrides[it.photo.id] = target }
                    if (target) {
                        excludeLowerQualityLocal = false
                        excludeExactDuplicates = false
                    }
                },
                modifier = Modifier.testTag("gp_export_select_all_checkbox")
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 240.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(analysis.candidates, key = { it.photo.id }) { item ->
                val checked = selectionOverrides[item.photo.id] == true
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectionOverrides[item.photo.id] = !checked }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(item.photo.uri)
                                .crossfade(true)
                                .size(160)
                                .build(),
                            contentDescription = item.photo.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.photo.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.statusDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = when (item.status) {
                                    ExportMatchStatus.HIGHER_QUALITY_UPGRADE -> MaterialTheme.colorScheme.tertiary
                                    ExportMatchStatus.LOWER_QUALITY_LOCAL -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (item.matchedGooglePhotoItem != null &&
                            item.status == ExportMatchStatus.HIGHER_QUALITY_UPGRADE
                        ) {
                            IconButton(
                                onClick = { onOpenInGooglePhotos(item.matchedGooglePhotoItem) }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = "Open old Google Photos copy",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { selectionOverrides[item.photo.id] = it }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(
                onClick = {
                    val toTrash = if (trashLowerQualityLocalCopies) lowerQualityLocalItems else emptyList()
                    onConfirmExport(selectedCandidates, toTrash)
                },
                enabled = selectedCandidates.isNotEmpty() || (trashLowerQualityLocalCopies && lowerQualityLocalItems.isNotEmpty()),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .weight(1.4f)
                    .testTag("gp_confirm_export_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (selectedCandidates.isNotEmpty()) {
                        "Export (${selectedCandidates.size})"
                    } else if (trashLowerQualityLocalCopies && lowerQualityLocalItems.isNotEmpty()) {
                        "Clean Local (${lowerQualityLocalItems.size})"
                    } else {
                        "Nothing Selected"
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ExportCountPill(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun GooglePhotosImportDuplicateSheet(
    analysis: ImportDuplicateAnalysis,
    onConfirmImport: (
        policy: ImportDuplicatePolicy,
        moveLowerQualityLocalToBin: Boolean,
        selectedIncomingUris: Set<String>,
        permanentlyDeleteLowerQuality: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedPolicy by remember(analysis) { mutableStateOf(ImportDuplicatePolicy.KEEP_HIGHER_QUALITY) }
    var moveLowerQualityLocalToBin by remember(analysis) { mutableStateOf(true) }
    var permanentlyDeleteLowerQuality by remember(analysis) { mutableStateOf(false) }

    // All incoming files are selected by default
    val selectionMap = remember(analysis) {
        mutableStateMapOf<String, Boolean>().apply {
            analysis.candidates.forEach { put(it.persistedOrStagedUriString, true) }
        }
    }
    val selectedUris = selectionMap.filterValues { it }.keys
    val allSelected = analysis.candidates.isNotEmpty() && selectedUris.size == analysis.candidates.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("google_photos_import_duplicate_sheet")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.HighQuality,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.gp_import_dupe_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "${analysis.duplicateCount} duplicate(s) detected • ${analysis.uniqueCount} new item(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        ImportPolicyOptionCard(
            title = "Keep highest quality (Recommended)",
            subtitle = "Import new items + ${analysis.higherQualityIncomingCount} higher-res upgrade(s); skip lower-res duplicates.",
            selected = selectedPolicy == ImportDuplicatePolicy.KEEP_HIGHER_QUALITY,
            onClick = { selectedPolicy = ImportDuplicatePolicy.KEEP_HIGHER_QUALITY }
        )
        Spacer(modifier = Modifier.height(8.dp))
        ImportPolicyOptionCard(
            title = "Skip all duplicates",
            subtitle = "Import only the ${analysis.uniqueCount} new item(s) not already in Aperture.",
            selected = selectedPolicy == ImportDuplicatePolicy.SKIP_DUPLICATES,
            onClick = { selectedPolicy = ImportDuplicatePolicy.SKIP_DUPLICATES }
        )
        Spacer(modifier = Modifier.height(8.dp))
        ImportPolicyOptionCard(
            title = "Import all selected (${selectedUris.size})",
            subtitle = "Keep both existing phone storage photos and imported copies.",
            selected = selectedPolicy == ImportDuplicatePolicy.IMPORT_ALL,
            onClick = { selectedPolicy = ImportDuplicatePolicy.IMPORT_ALL }
        )

        if (selectedPolicy == ImportDuplicatePolicy.KEEP_HIGHER_QUALITY &&
            analysis.higherQualityIncomingCount > 0
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { moveLowerQualityLocalToBin = !moveLowerQualityLocalToBin }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = moveLowerQualityLocalToBin,
                    onCheckedChange = { moveLowerQualityLocalToBin = it }
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Offer to delete replaced lower-quality phone copy(ies)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (moveLowerQualityLocalToBin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { permanentlyDeleteLowerQuality = !permanentlyDeleteLowerQuality }
                        .padding(start = 16.dp, top = 2.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = permanentlyDeleteLowerQuality,
                        onCheckedChange = { permanentlyDeleteLowerQuality = it }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_delete_permanently),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Select All files bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    val target = !allSelected
                    analysis.candidates.forEach { selectionMap[it.persistedOrStagedUriString] = target }
                }
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("gp_import_select_all_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Select all files (${selectedUris.size}/${analysis.candidates.size})",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
            Checkbox(
                checked = allSelected,
                onCheckedChange = { target ->
                    analysis.candidates.forEach { selectionMap[it.persistedOrStagedUriString] = target }
                },
                modifier = Modifier.testTag("gp_import_select_all_checkbox")
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(analysis.candidates, key = { it.persistedOrStagedUriString }) { item ->
                val checked = selectionMap[item.persistedOrStagedUriString] == true
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectionMap[item.persistedOrStagedUriString] = !checked }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(android.net.Uri.parse(item.persistedOrStagedUriString))
                                .crossfade(true)
                                .size(140)
                                .build(),
                            contentDescription = item.fingerprint.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.fingerprint.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.comparisonLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (item.incomingIsHigherQuality) {
                                    MaterialTheme.colorScheme.primary
                                } else if (item.isDuplicate && !item.incomingIsEqualQuality) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { selectionMap[item.persistedOrStagedUriString] = it }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            ) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(
                onClick = {
                    onConfirmImport(
                        selectedPolicy,
                        moveLowerQualityLocalToBin,
                        selectedUris.toSet(),
                        permanentlyDeleteLowerQuality
                    )
                },
                enabled = selectedUris.isNotEmpty(),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .weight(1.5f)
                    .testTag("gp_confirm_import_policy_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudQueue,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import (${selectedUris.size})")
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ImportPolicyOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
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
