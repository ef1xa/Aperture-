package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.DuplicateCandidate
import com.example.data.DuplicateGroup
import com.example.data.DuplicateMatchType
import com.example.data.applyVideoThumbnailOptions
import com.example.data.PhotoSource

private sealed interface PendingDuplicateClean {
    data object AllBestQuality : PendingDuplicateClean
    data class SingleGroup(
        val groupId: String,
        val keepIds: Set<String>,
        val deleteCount: Int,
        val phoneCount: Int,
        val googleCount: Int
    ) : PendingDuplicateClean
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesOverlay(
    duplicateGroups: List<DuplicateGroup>,
    isScanning: Boolean,
    hasScanned: Boolean,
    isCleaning: Boolean,
    totalLibraryPhotosCount: Int,
    onRescanDuplicates: () -> Unit,
    onCleanGroup: (groupId: String, keepIds: Set<String>, permanently: Boolean) -> Unit,
    onDismissGroup: (groupId: String) -> Unit = {},
    onCleanAllBestQuality: (permanently: Boolean) -> Unit,
    onOpenPhoto: (photoId: String) -> Unit,
    onClose: () -> Unit
) {
    LaunchedEffect(Unit) {
        if (!hasScanned && !isScanning) {
            onRescanDuplicates()
        }
    }

    BackHandler(onBack = onClose)

    val extraCount = duplicateGroups.sumOf { (it.items.size - 1).coerceAtLeast(0) }
    val reclaimableBytes = duplicateGroups.sumOf { it.reclaimableBytes }
    val lowerQualityItems = remember(duplicateGroups) {
        duplicateGroups.flatMap { group ->
            group.items.filterNot { it.photo.id == group.recommendedKeepId }
        }
    }
    val lowerPhoneCount = remember(lowerQualityItems) {
        lowerQualityItems.count { it.photo.source != PhotoSource.GOOGLE_PHOTOS }
    }
    val lowerGoogleCount = remember(lowerQualityItems) {
        lowerQualityItems.count { it.photo.source == PhotoSource.GOOGLE_PHOTOS }
    }

    var pendingClean by remember { mutableStateOf<PendingDuplicateClean?>(null) }
    var deletePermanently by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("duplicates_overlay"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("duplicates_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Text(
                        text = stringResource(R.string.duplicates_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                },
                actions = {
                    IconButton(
                        onClick = onRescanDuplicates,
                        enabled = !isScanning,
                        modifier = Modifier.testTag("duplicates_rescan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.duplicates_rescan)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "duplicates_summary_card") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isScanning) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(22.dp),
                                                strokeWidth = 2.5.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (duplicateGroups.isEmpty() && hasScanned) {
                                                    Icons.Filled.CheckCircle
                                                } else {
                                                    Icons.Filled.FilterNone
                                                },
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            isScanning -> stringResource(R.string.duplicates_scanning_title)
                                            duplicateGroups.isEmpty() && hasScanned -> stringResource(R.string.duplicates_none_title)
                                            else -> stringResource(
                                                R.string.duplicates_found_title,
                                                duplicateGroups.size,
                                                extraCount
                                            )
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = when {
                                            isScanning -> "Comparing Phone Storage & Google Photos ($totalLibraryPhotosCount items) to preserve the highest quality copy…"
                                            duplicateGroups.isEmpty() && hasScanned -> "Checked $totalLibraryPhotosCount items across Phone Storage & Google Photos using exact hash and perceptual quality analysis."
                                            else -> buildString {
                                                append("Highest quality copy across Phone Storage & Google Photos is always kept. ")
                                                append("Lower-quality copies: $lowerPhoneCount phone, $lowerGoogleCount Google Photos ")
                                                append("(save ${Formatters.formatFileSize(reclaimableBytes)}).")
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (!isScanning && duplicateGroups.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        deletePermanently = false
                                        pendingClean = PendingDuplicateClean.AllBestQuality
                                    },
                                    enabled = !isCleaning,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("duplicates_clean_all_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CleaningServices,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.duplicates_clean_all_cta,
                                            extraCount
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isScanning && hasScanned && duplicateGroups.isEmpty()) {
                    item(key = "duplicates_empty_hint") {
                        Text(
                            text = stringResource(R.string.duplicates_none_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 16.dp)
                        )
                    }
                }

                items(duplicateGroups, key = { it.groupId }) { group ->
                    DuplicateGroupCard(
                        group = group,
                        onOpenPhoto = onOpenPhoto,
                        onDismissGroup = { onDismissGroup(group.groupId) },
                        onRequestCleanGroup = { groupId, keepIds ->
                            val removing = group.items.filterNot { it.photo.id in keepIds }
                            deletePermanently = false
                            pendingClean = PendingDuplicateClean.SingleGroup(
                                groupId = groupId,
                                keepIds = keepIds,
                                deleteCount = removing.size,
                                phoneCount = removing.count { it.photo.source != PhotoSource.GOOGLE_PHOTOS },
                                googleCount = removing.count { it.photo.source == PhotoSource.GOOGLE_PHOTOS }
                            )
                        }
                    )
                }
            }
        }
    }

    val activeClean = pendingClean
    if (activeClean != null) {
        val totalToDelete = when (activeClean) {
            PendingDuplicateClean.AllBestQuality -> extraCount
            is PendingDuplicateClean.SingleGroup -> activeClean.deleteCount
        }
        val phoneCount = when (activeClean) {
            PendingDuplicateClean.AllBestQuality -> lowerPhoneCount
            is PendingDuplicateClean.SingleGroup -> activeClean.phoneCount
        }
        val googleCount = when (activeClean) {
            PendingDuplicateClean.AllBestQuality -> lowerGoogleCount
            is PendingDuplicateClean.SingleGroup -> activeClean.googleCount
        }
        AlertDialog(
            onDismissRequest = { pendingClean = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text("Delete $totalToDelete lower-quality duplicate${if (totalToDelete == 1) "" else "s"}?")
            },
            text = {
                Column {
                    Text(
                        text = "The highest-resolution copy in each group will be preserved. Removing $phoneCount phone file(s) and $googleCount Google Photos item(s).",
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
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val perm = deletePermanently
                        val target = activeClean
                        pendingClean = null
                        when (target) {
                            PendingDuplicateClean.AllBestQuality -> onCleanAllBestQuality(perm)
                            is PendingDuplicateClean.SingleGroup -> onCleanGroup(target.groupId, target.keepIds, perm)
                        }
                    }
                ) {
                    Text(
                        text = if (deletePermanently) {
                            stringResource(R.string.action_delete)
                        } else {
                            stringResource(R.string.action_move_to_bin)
                        },
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingClean = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DuplicateGroupCard(
    group: DuplicateGroup,
    onOpenPhoto: (photoId: String) -> Unit,
    onDismissGroup: () -> Unit,
    onRequestCleanGroup: (groupId: String, keepIds: Set<String>) -> Unit
) {
    val keepMap = remember(group.groupId, group.items) {
        mutableStateMapOf<String, Boolean>().apply {
            group.items.forEach { candidate ->
                this[candidate.photo.id] = candidate.isRecommendedKeep
            }
        }
    }

    val keepIds = keepMap.filterValues { it }.keys.toSet()
    val trashCount = group.items.count { it.photo.id !in keepIds }
    val phoneIds = remember(group.items) {
        group.items.filter { it.photo.source != PhotoSource.GOOGLE_PHOTOS }.map { it.photo.id }.toSet()
    }
    val googleIds = remember(group.items) {
        group.items.filter { it.photo.source == PhotoSource.GOOGLE_PHOTOS }.map { it.photo.id }.toSet()
    }
    val hasCrossSource = phoneIds.isNotEmpty() && googleIds.isNotEmpty()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("duplicate_group_${group.groupId}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (group.matchType == DuplicateMatchType.EXACT_FILE) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (group.matchType == DuplicateMatchType.EXACT_FILE) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            }
                        )
                        Text(
                            text = if (group.matchType == DuplicateMatchType.EXACT_FILE) {
                                "Exact Duplicates (${group.items.size})"
                            } else {
                                "Quality Variants (${group.items.size})"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (group.matchType == DuplicateMatchType.EXACT_FILE) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            }
                        )
                    }
                }

                Text(
                    text = "Save ${Formatters.formatFileSize(group.reclaimableBytes)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            group.items.forEachIndexed { idx, candidate ->
                val isKept = keepMap[candidate.photo.id] == true
                DuplicateCandidateRow(
                    candidate = candidate,
                    isKept = isKept,
                    onToggleKeep = {
                        keepMap[candidate.photo.id] = !isKept
                    },
                    onOpenPhoto = { onOpenPhoto(candidate.photo.id) }
                )
                if (idx < group.items.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = {
                        onRequestCleanGroup(group.groupId, setOf(group.recommendedKeepId))
                    },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.testTag("dup_keep_best_${group.groupId}")
                ) {
                    Text(
                        text = stringResource(R.string.duplicates_action_keep_best),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                if (hasCrossSource) {
                    Surface(
                        onClick = { onRequestCleanGroup(group.groupId, phoneIds) },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.testTag("dup_keep_phone_${group.groupId}")
                    ) {
                        Text(
                            text = stringResource(R.string.duplicates_action_keep_phone),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }

                    Surface(
                        onClick = { onRequestCleanGroup(group.groupId, googleIds) },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.testTag("dup_keep_google_${group.groupId}")
                    ) {
                        Text(
                            text = stringResource(R.string.duplicates_action_keep_google),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                Surface(
                    onClick = onDismissGroup,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.testTag("dup_keep_both_${group.groupId}")
                ) {
                    Text(
                        text = stringResource(R.string.duplicates_action_keep_both),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FilledTonalButton(
                onClick = { onRequestCleanGroup(group.groupId, keepIds) },
                enabled = trashCount > 0 && keepIds.isNotEmpty(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (keepIds.isEmpty()) {
                        "Keep at least 1 copy checked"
                    } else if (trashCount > 0) {
                        "Remove $trashCount selected copy${if (trashCount == 1) "" else "ies"}"
                    } else {
                        "Select copies to remove"
                    }
                )
            }
        }
    }
}

@Composable
private fun DuplicateCandidateRow(
    candidate: DuplicateCandidate,
    isKept: Boolean,
    onToggleKeep: () -> Unit,
    onOpenPhoto: () -> Unit
) {
    val photo = candidate.photo
    val context = LocalContext.current
    val isGooglePhotos = photo.source == PhotoSource.GOOGLE_PHOTOS

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggleKeep)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(onClick = onOpenPhoto)
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(photo.uri)
                    .crossfade(true)
                    .size(220)
                    .applyVideoThumbnailOptions(
                        isVideo = photo.isVideo,
                        durationMillis = photo.durationMillis
                    )
                    .build(),
                contentDescription = photo.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (candidate.isRecommendedKeep) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    }
                ) {
                    Text(
                        text = if (candidate.isRecommendedKeep) "Highest Quality • Keep" else "Lower Quality",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (candidate.isRecommendedKeep) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isGooglePhotos) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = if (isGooglePhotos) "Google Photos" else "Phone Storage",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isGooglePhotos) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = photo.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isGooglePhotos) {
                    candidate.qualityLabel
                } else {
                    "${candidate.qualityLabel} • ${photo.folderPath}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = candidate.comparisonNote,
                style = MaterialTheme.typography.labelSmall,
                color = if (candidate.isRecommendedKeep) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Checkbox(
                checked = isKept,
                onCheckedChange = { onToggleKeep() }
            )
            Text(
                text = if (isKept) "Keep" else "Delete",
                style = MaterialTheme.typography.labelSmall,
                color = if (isKept) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
        }
    }
}
