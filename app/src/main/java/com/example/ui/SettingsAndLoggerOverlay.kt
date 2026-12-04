package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.GooglePhotosSyncSummary
import com.example.data.MediaStorageAccess
import com.example.logging.AppLogCategory
import com.example.logging.AppLogEntry
import com.example.logging.AppLogLevel
import com.example.logging.AppLogger
import com.example.logging.LoggerConfig
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndLoggerOverlay(
    darkTheme: Boolean,
    includeSubfolders: Boolean,
    smartQualityFilter: Boolean = true,
    filteredLowQualityCount: Int = 0,
    photoCount: Int = 0,
    videoCount: Int = 0,
    foldersCount: Int = 0,
    totalSizeBytes: Long = 0L,
    hasPhoneStorageConnected: Boolean = false,
    hasDefaultCameraConnected: Boolean = false,
    mediaStorageAccess: MediaStorageAccess = MediaStorageAccess.NONE,
    loggerConfig: LoggerConfig,
    isGooglePhotosInstalled: Boolean = false,
    googlePhotosCount: Int = 0,
    trashedCount: Int = 0,
    duplicateExtraCount: Int = 0,
    googlePhotosSyncSummary: GooglePhotosSyncSummary = GooglePhotosSyncSummary(),
    keepHigherQualityOnGooglePhotos: Boolean = true,
    skipDuplicatesOnGooglePhotos: Boolean = true,
    autoSyncGooglePhotosCheck: Boolean = true,
    onToggleDarkTheme: () -> Unit,
    onToggleIncludeSubfolders: (Boolean) -> Unit,
    onToggleSmartQualityFilter: (Boolean) -> Unit = {},
    onToggleKeepHigherQuality: (Boolean) -> Unit = {},
    onToggleSkipDuplicates: (Boolean) -> Unit = {},
    onToggleAutoSyncCheck: (Boolean) -> Unit = {},
    onUpdateLoggerConfig: (LoggerConfig) -> Unit,
    onClearLogs: () -> Unit,
    onEmitTestLog: () -> Unit,
    onOpenScanner: () -> Unit = {},
    onOpenGooglePhotosSync: () -> Unit = {},
    onOpenDuplicateCheck: () -> Unit = {},
    onOpenRecycleBin: () -> Unit = {},
    onImportGooglePhotos: () -> Unit = {},
    onOpenCloudMediaSettings: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val logEntries by AppLogger.entries.collectAsStateWithLifecycle()
    val logFileSizeBytes by AppLogger.logFileSizeBytes.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }

    BackHandler(onBack = onClose)

    val shareExportedLogs: (List<AppLogEntry>) -> Unit = { entriesToShare ->
        scope.launch {
            val uri = AppLogger.exportLogsToShareableUri(context, entriesToShare)
            if (uri != null) {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Aperture App Diagnostic Logs")
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(intent, "Export Aperture Logs"))
                }.onFailure {
                    snackbarHostState.showSnackbar("No app available to share log file.")
                }
            } else {
                snackbarHostState.showSnackbar("Unable to create log export file.")
            }
        }
    }

    val copyLogsToClipboard: (List<AppLogEntry>) -> Unit = { entriesToCopy ->
        val report = AppLogger.formatLogsReport(entriesToCopy)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Aperture Logs", report))
        scope.launch {
            snackbarHostState.showSnackbar("Copied ${entriesToCopy.size} log entries to clipboard")
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_logger_overlay"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.action_back)
                            )
                        }
                    },
                    title = {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { shareExportedLogs(logEntries) },
                            modifier = Modifier.testTag("settings_export_top_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = stringResource(R.string.action_export_logs),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )

                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.testTag("settings_tab_general"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(stringResource(R.string.settings_tab_general))
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.testTag("settings_tab_logs"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Terminal,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("${stringResource(R.string.settings_tab_logs)} (${logEntries.size})")
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (selectedTab == 0) {
                LoggerSettingsTab(
                    darkTheme = darkTheme,
                    includeSubfolders = includeSubfolders,
                    smartQualityFilter = smartQualityFilter,
                    filteredLowQualityCount = filteredLowQualityCount,
                    photoCount = photoCount,
                    videoCount = videoCount,
                    foldersCount = foldersCount,
                    totalSizeBytes = totalSizeBytes,
                    hasPhoneStorageConnected = hasPhoneStorageConnected,
                    hasDefaultCameraConnected = hasDefaultCameraConnected,
                    mediaStorageAccess = mediaStorageAccess,
                    loggerConfig = loggerConfig,
                    isGooglePhotosInstalled = isGooglePhotosInstalled,
                    googlePhotosCount = googlePhotosCount,
                    trashedCount = trashedCount,
                    duplicateExtraCount = duplicateExtraCount,
                    googlePhotosSyncSummary = googlePhotosSyncSummary,
                    keepHigherQualityOnGooglePhotos = keepHigherQualityOnGooglePhotos,
                    skipDuplicatesOnGooglePhotos = skipDuplicatesOnGooglePhotos,
                    autoSyncGooglePhotosCheck = autoSyncGooglePhotosCheck,
                    totalEntries = logEntries.size,
                    logFileSizeBytes = logFileSizeBytes,
                    onToggleDarkTheme = onToggleDarkTheme,
                    onToggleIncludeSubfolders = onToggleIncludeSubfolders,
                    onToggleSmartQualityFilter = onToggleSmartQualityFilter,
                    onToggleKeepHigherQuality = onToggleKeepHigherQuality,
                    onToggleSkipDuplicates = onToggleSkipDuplicates,
                    onToggleAutoSyncCheck = onToggleAutoSyncCheck,
                    onUpdateLoggerConfig = onUpdateLoggerConfig,
                    onOpenLiveLogs = { selectedTab = 1 },
                    onEmitTestLog = {
                        onEmitTestLog()
                        scope.launch {
                            snackbarHostState.showSnackbar("Recorded diagnostic test entry")
                        }
                    },
                    onExportLogs = { shareExportedLogs(logEntries) },
                    onClearLogs = {
                        onClearLogs()
                        scope.launch {
                            snackbarHostState.showSnackbar("Cleared all app logs")
                        }
                    },
                    onOpenScanner = onOpenScanner,
                    onOpenGooglePhotosSync = onOpenGooglePhotosSync,
                    onOpenDuplicateCheck = onOpenDuplicateCheck,
                    onOpenRecycleBin = onOpenRecycleBin,
                    onImportGooglePhotos = onImportGooglePhotos,
                    onOpenCloudMediaSettings = onOpenCloudMediaSettings
                )
            } else {
                LiveLogsTab(
                    entries = logEntries,
                    loggerEnabled = loggerConfig.enabled,
                    onCopyFiltered = copyLogsToClipboard,
                    onExportFiltered = shareExportedLogs,
                    onClearLogs = {
                        onClearLogs()
                        scope.launch {
                            snackbarHostState.showSnackbar("Cleared all app logs")
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoggerSettingsTab(
    darkTheme: Boolean,
    includeSubfolders: Boolean,
    smartQualityFilter: Boolean,
    filteredLowQualityCount: Int,
    photoCount: Int,
    videoCount: Int,
    foldersCount: Int,
    totalSizeBytes: Long,
    hasPhoneStorageConnected: Boolean,
    hasDefaultCameraConnected: Boolean,
    mediaStorageAccess: MediaStorageAccess,
    loggerConfig: LoggerConfig,
    isGooglePhotosInstalled: Boolean,
    googlePhotosCount: Int,
    trashedCount: Int,
    duplicateExtraCount: Int,
    googlePhotosSyncSummary: GooglePhotosSyncSummary,
    keepHigherQualityOnGooglePhotos: Boolean,
    skipDuplicatesOnGooglePhotos: Boolean,
    autoSyncGooglePhotosCheck: Boolean,
    totalEntries: Int,
    logFileSizeBytes: Long,
    onToggleDarkTheme: () -> Unit,
    onToggleIncludeSubfolders: (Boolean) -> Unit,
    onToggleSmartQualityFilter: (Boolean) -> Unit,
    onToggleKeepHigherQuality: (Boolean) -> Unit,
    onToggleSkipDuplicates: (Boolean) -> Unit,
    onToggleAutoSyncCheck: (Boolean) -> Unit,
    onUpdateLoggerConfig: (LoggerConfig) -> Unit,
    onOpenLiveLogs: () -> Unit,
    onEmitTestLog: () -> Unit,
    onExportLogs: () -> Unit,
    onClearLogs: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenGooglePhotosSync: () -> Unit,
    onOpenDuplicateCheck: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onImportGooglePhotos: () -> Unit,
    onOpenCloudMediaSettings: (() -> Unit)?
) {
    val bufferOptions = remember { listOf(200, 500, 1000, 2000) }
    var showAdvancedLogger by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Library Overview Hero Card
        SettingsLibraryHeroCard(
            photoCount = photoCount,
            videoCount = videoCount,
            foldersCount = foldersCount,
            totalSizeBytes = totalSizeBytes,
            hasPhoneStorageConnected = hasPhoneStorageConnected,
            hasDefaultCameraConnected = hasDefaultCameraConnected,
            mediaStorageAccess = mediaStorageAccess,
            smartQualityFilter = smartQualityFilter,
            filteredLowQualityCount = filteredLowQualityCount,
            onOpenScanner = onOpenScanner
        )

        // 1. Library & Storage
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_library),
            icon = Icons.Filled.PhotoLibrary
        ) {
            val scannerStatusLabel = when {
                mediaStorageAccess == MediaStorageAccess.FULL || hasPhoneStorageConnected -> "Full Access"
                mediaStorageAccess == MediaStorageAccess.PARTIAL -> "Limited"
                hasDefaultCameraConnected -> "Connected"
                else -> "Allow Access"
            }
            SettingsNavigationRow(
                icon = Icons.Filled.Radar,
                title = stringResource(R.string.settings_scanner_title),
                subtitle = stringResource(R.string.settings_scanner_desc),
                badgeText = scannerStatusLabel,
                badgeHighlighted = mediaStorageAccess != MediaStorageAccess.FULL && !hasDefaultCameraConnected,
                testTag = "settings_open_scanner_row",
                onClick = onOpenScanner
            )

            SettingsRowDivider()

            SettingsSwitchRow(
                icon = Icons.Filled.FolderCopy,
                title = stringResource(R.string.scanner_include_subfolders),
                subtitle = stringResource(R.string.scanner_include_subfolders_desc),
                checked = includeSubfolders,
                testTag = "settings_subfolders_switch",
                onCheckedChange = onToggleIncludeSubfolders
            )

            SettingsRowDivider()

            val smartQualitySubtitle = if (smartQualityFilter && filteredLowQualityCount > 0) {
                "${stringResource(R.string.scanner_smart_quality_desc)} ($filteredLowQualityCount skipped)"
            } else {
                stringResource(R.string.scanner_smart_quality_desc)
            }
            SettingsSwitchRow(
                icon = Icons.Filled.HighQuality,
                title = stringResource(R.string.scanner_smart_quality_title),
                subtitle = smartQualitySubtitle,
                checked = smartQualityFilter,
                testTag = "settings_smart_quality_switch",
                onCheckedChange = onToggleSmartQualityFilter
            )

            SettingsRowDivider()

            SettingsNavigationRow(
                icon = Icons.Filled.FilterNone,
                title = stringResource(R.string.settings_duplicate_check_title),
                subtitle = stringResource(R.string.settings_duplicate_check_desc),
                badgeText = if (duplicateExtraCount > 0) "$duplicateExtraCount extra" else null,
                badgeHighlighted = duplicateExtraCount > 0,
                testTag = "settings_duplicate_check_row",
                onClick = onOpenDuplicateCheck
            )

            SettingsRowDivider()

            SettingsNavigationRow(
                icon = Icons.Filled.DeleteOutline,
                title = stringResource(R.string.settings_recycle_bin_title),
                subtitle = stringResource(R.string.settings_recycle_bin_desc),
                badgeText = if (trashedCount > 0) "$trashedCount item${if (trashedCount == 1) "" else "s"}" else "Empty",
                badgeHighlighted = false,
                testTag = "settings_recycle_bin_row",
                onClick = onOpenRecycleBin
            )
        }

        // 2. Google Photos & Sync Policies
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_google_photos),
            icon = if (isGooglePhotosInstalled) Icons.Filled.CloudDone else Icons.Filled.CloudQueue
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isGooglePhotosInstalled) {
                                "Google Photos connected"
                            } else {
                                "System Cloud Picker mode"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${googlePhotosSyncSummary.backedUpLocalCount + googlePhotosCount} synced  •  " +
                                "${googlePhotosSyncSummary.pendingUploadCount} pending  •  " +
                                "${googlePhotosSyncSummary.upgradesAvailableCount} upgrades",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (googlePhotosSyncSummary.pendingUploadCount + googlePhotosSyncSummary.upgradesAvailableCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${googlePhotosSyncSummary.pendingUploadCount + googlePhotosSyncSummary.upgradesAvailableCount}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            SettingsSwitchRow(
                icon = Icons.Filled.HighQuality,
                title = stringResource(R.string.gp_keep_hq_title),
                subtitle = stringResource(R.string.gp_keep_hq_desc),
                checked = keepHigherQualityOnGooglePhotos,
                testTag = "settings_gp_keep_hq_switch",
                onCheckedChange = onToggleKeepHigherQuality
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 4.dp)
            )

            SettingsSwitchRow(
                icon = Icons.Filled.FilterNone,
                title = stringResource(R.string.gp_skip_dupes_title),
                subtitle = stringResource(R.string.gp_skip_dupes_desc),
                checked = skipDuplicatesOnGooglePhotos,
                testTag = "settings_gp_skip_dupes_switch",
                onCheckedChange = onToggleSkipDuplicates
            )

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(vertical = 4.dp)
            )

            SettingsSwitchRow(
                icon = Icons.Filled.Sync,
                title = stringResource(R.string.gp_auto_sync_check_title),
                subtitle = stringResource(R.string.gp_auto_sync_check_desc),
                checked = autoSyncGooglePhotosCheck,
                testTag = "settings_gp_auto_sync_switch",
                onCheckedChange = onToggleAutoSyncCheck
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onOpenGooglePhotosSync,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_open_google_photos_sync_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudSync,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_sync_google_photos))
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onImportGooglePhotos,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_import_google_photos_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudQueue,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Import",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onOpenCloudMediaSettings != null) {
                    OutlinedButton(
                        onClick = onOpenCloudMediaSettings,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_cloud_media_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Cloud Settings",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3. Appearance
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_display),
            icon = Icons.Filled.Palette
        ) {
            SettingsSwitchRow(
                icon = Icons.Filled.DarkMode,
                title = stringResource(R.string.settings_dark_theme),
                subtitle = stringResource(R.string.settings_dark_theme_desc),
                checked = darkTheme,
                testTag = "settings_dark_theme_switch",
                onCheckedChange = { onToggleDarkTheme() }
            )
        }

        // 4. Developer Diagnostics (compact with collapsible Advanced Options)
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_diagnostics),
            icon = Icons.Filled.Terminal
        ) {
            SettingsSwitchRow(
                icon = Icons.Filled.BugReport,
                title = stringResource(R.string.settings_logger_enabled),
                subtitle = if (loggerConfig.enabled) {
                    val fileNote = if (logFileSizeBytes > 0L) " • ${Formatters.formatFileSize(logFileSizeBytes)}" else ""
                    "${loggerConfig.minLevel.label} level • $totalEntries entries$fileNote"
                } else {
                    stringResource(R.string.settings_logger_enabled_desc)
                },
                checked = loggerConfig.enabled,
                testTag = "settings_logger_enabled_switch",
                onCheckedChange = { enabled ->
                    onUpdateLoggerConfig(loggerConfig.copy(enabled = enabled))
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenLiveLogs,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_open_live_logs_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${stringResource(R.string.action_view_logs)} ($totalEntries)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onExportLogs,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_export_logs_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Export Logs",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showAdvancedLogger = !showAdvancedLogger }
                    .padding(vertical = 8.dp)
                    .testTag("settings_advanced_logger_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_advanced_logger_toggle),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.settings_advanced_logger_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (showAdvancedLogger) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = showAdvancedLogger,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(bottom = 10.dp)
                    )

                    Text(
                        text = stringResource(R.string.settings_logger_min_level),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppLogLevel.entries.forEach { level ->
                            FilterChip(
                                selected = loggerConfig.minLevel == level,
                                enabled = loggerConfig.enabled,
                                onClick = {
                                    onUpdateLoggerConfig(loggerConfig.copy(minLevel = level))
                                },
                                label = { Text(level.label) },
                                modifier = Modifier.testTag("settings_log_level_${level.name.lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    val fileSizeLabel = if (logFileSizeBytes > 0L) {
                        "${stringResource(R.string.settings_logger_persist_file_desc)} (${Formatters.formatFileSize(logFileSizeBytes)})"
                    } else {
                        stringResource(R.string.settings_logger_persist_file_desc)
                    }

                    SettingsSwitchRow(
                        icon = Icons.Filled.Description,
                        title = stringResource(R.string.settings_logger_persist_file),
                        subtitle = fileSizeLabel,
                        checked = loggerConfig.persistToFile,
                        enabled = loggerConfig.enabled,
                        testTag = "settings_logger_file_switch",
                        onCheckedChange = { persist ->
                            onUpdateLoggerConfig(loggerConfig.copy(persistToFile = persist))
                        }
                    )

                    SettingsSwitchRow(
                        icon = Icons.Filled.Terminal,
                        title = stringResource(R.string.settings_logger_logcat),
                        subtitle = stringResource(R.string.settings_logger_logcat_desc),
                        checked = loggerConfig.mirrorToLogcat,
                        enabled = loggerConfig.enabled,
                        testTag = "settings_logger_logcat_switch",
                        onCheckedChange = { mirror ->
                            onUpdateLoggerConfig(loggerConfig.copy(mirrorToLogcat = mirror))
                        }
                    )

                    SettingsSwitchRow(
                        icon = Icons.Filled.BugReport,
                        title = stringResource(R.string.settings_logger_crashes),
                        subtitle = stringResource(R.string.settings_logger_crashes_desc),
                        checked = loggerConfig.captureUncaughtExceptions,
                        enabled = loggerConfig.enabled,
                        testTag = "settings_logger_crashes_switch",
                        onCheckedChange = { capture ->
                            onUpdateLoggerConfig(loggerConfig.copy(captureUncaughtExceptions = capture))
                        }
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    Text(
                        text = "${stringResource(R.string.settings_logger_buffer)} ($totalEntries stored)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        bufferOptions.forEach { limit ->
                            FilterChip(
                                selected = loggerConfig.maxBufferEntries == limit,
                                enabled = loggerConfig.enabled,
                                onClick = {
                                    onUpdateLoggerConfig(loggerConfig.copy(maxBufferEntries = limit))
                                },
                                label = { Text("$limit") },
                                modifier = Modifier.testTag("settings_log_buffer_$limit")
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(vertical = 10.dp)
                    )

                    Text(
                        text = stringResource(R.string.settings_logger_categories),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppLogCategory.entries.forEach { category ->
                            val isSelected = category in loggerConfig.enabledCategories
                            FilterChip(
                                selected = isSelected,
                                enabled = loggerConfig.enabled,
                                onClick = {
                                    val updated = if (isSelected) {
                                        loggerConfig.enabledCategories - category
                                    } else {
                                        loggerConfig.enabledCategories + category
                                    }
                                    onUpdateLoggerConfig(loggerConfig.copy(enabledCategories = updated))
                                },
                                label = { Text(category.label) },
                                modifier = Modifier.testTag("settings_log_cat_${category.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onEmitTestLog,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_emit_test_log_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BugReport,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_emit_test_log),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onClearLogs,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_clear_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_clear_logs),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun LiveLogsTab(
    entries: List<AppLogEntry>,
    loggerEnabled: Boolean,
    onCopyFiltered: (List<AppLogEntry>) -> Unit,
    onExportFiltered: (List<AppLogEntry>) -> Unit,
    onClearLogs: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedLevel by remember { mutableStateOf<AppLogLevel?>(null) }
    var selectedCategory by remember { mutableStateOf<AppLogCategory?>(null) }

    val filteredEntries = remember(entries, searchQuery, selectedLevel, selectedCategory) {
        val query = searchQuery.trim().lowercase()
        entries.asReversed().filter { entry ->
            val levelOk = selectedLevel == null || entry.level == selectedLevel
            val catOk = selectedCategory == null || entry.category == selectedCategory
            val queryOk = query.isEmpty() ||
                entry.tag.lowercase().contains(query) ||
                entry.message.lowercase().contains(query) ||
                entry.category.label.lowercase().contains(query) ||
                entry.stackTrace?.lowercase()?.contains(query) == true
            levelOk && catOk && queryOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .navigationBarsPadding()
    ) {
        if (!loggerEnabled) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "App logger is currently paused. Re-enable it in the Settings tab to capture new events.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // Search input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_clear_search),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            placeholder = {
                Text(
                    text = stringResource(R.string.logs_search_placeholder),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("logs_search_input")
        )

        // Severity filter row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedLevel == null,
                onClick = { selectedLevel = null },
                label = { Text("All (${entries.size})") },
                modifier = Modifier.testTag("logs_filter_level_all")
            )
            AppLogLevel.entries.asReversed().forEach { level ->
                val count = entries.count { it.level == level }
                FilterChip(
                    selected = selectedLevel == level,
                    onClick = { selectedLevel = if (selectedLevel == level) null else level },
                    label = { Text("${level.shortTag} ($count)") },
                    modifier = Modifier.testTag("logs_filter_level_${level.name.lowercase()}")
                )
            }
        }

        // Category filter row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("All Modules") },
                modifier = Modifier.testTag("logs_filter_cat_all")
            )
            AppLogCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                    label = { Text(cat.label) },
                    modifier = Modifier.testTag("logs_filter_cat_${cat.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (filteredEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = stringResource(R.string.logs_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.logs_empty_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("live_logs_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredEntries, key = { it.id }) { entry ->
                    LogEntryCard(entry = entry)
                }
            }
        }

        // Bottom Quick Action Strip
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onCopyFiltered(filteredEntries) },
                    enabled = filteredEntries.isNotEmpty(),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("logs_copy_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_copy_logs), maxLines = 1)
                }

                Button(
                    onClick = { onExportFiltered(filteredEntries) },
                    enabled = filteredEntries.isNotEmpty(),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("logs_export_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export", maxLines = 1)
                }

                IconButton(
                    onClick = onClearLogs,
                    enabled = entries.isNotEmpty(),
                    modifier = Modifier.testTag("logs_clear_icon_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = stringResource(R.string.action_clear_logs),
                        tint = if (entries.isNotEmpty()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LogEntryCard(entry: AppLogEntry) {
    var expanded by remember(entry.id) { mutableStateOf(false) }
    val hasStack = !entry.stackTrace.isNullOrBlank()
    val (badgeBg, badgeFg) = levelColors(entry.level)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (entry.level == AppLogLevel.ERROR) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (hasStack) Modifier.clickable { expanded = !expanded } else Modifier
            )
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = entry.level.shortTag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        ),
                        color = badgeFg
                    )
                }

                Text(
                    text = AppLogger.formatShortTime(entry.timestampMillis),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = entry.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = entry.tag,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (hasStack) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 17.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (expanded && !entry.stackTrace.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = entry.stackTrace,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun levelColors(level: AppLogLevel): Pair<Color, Color> {
    return when (level) {
        AppLogLevel.ERROR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        AppLogLevel.WARN -> Color(0xFFFFE082) to Color(0xFF4E342E)
        AppLogLevel.INFO -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        AppLogLevel.DEBUG -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        AppLogLevel.VERBOSE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
private fun SettingsLibraryHeroCard(
    photoCount: Int,
    videoCount: Int,
    foldersCount: Int,
    totalSizeBytes: Long,
    hasPhoneStorageConnected: Boolean,
    hasDefaultCameraConnected: Boolean,
    mediaStorageAccess: MediaStorageAccess,
    smartQualityFilter: Boolean,
    filteredLowQualityCount: Int,
    onOpenScanner: () -> Unit
) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.surfaceContainerHigh
        )
    )

    Surface(
        onClick = onOpenScanner,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_hero_card")
    ) {
        Column(
            modifier = Modifier
                .background(gradient)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ApertureBrandMark(size = 42.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aperture Library",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            mediaStorageAccess == MediaStorageAccess.FULL || hasPhoneStorageConnected ->
                                "Phone Storage access active • Smart indexing"
                            mediaStorageAccess == MediaStorageAccess.PARTIAL ->
                                "Limited photo access • Tap to allow all"
                            hasDefaultCameraConnected -> "Connected folders active"
                            else -> "Tap to allow Phone Storage scan access"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (smartQualityFilter) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    }
                ) {
                    Text(
                        text = if (smartQualityFilter) {
                            if (filteredLowQualityCount > 0) "Smart -$filteredLowQualityCount" else "Smart Filter"
                        } else {
                            "Filter Off"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (smartQualityFilter) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroStatChip(label = "Photos", value = "$photoCount", modifier = Modifier.weight(1f))
                HeroStatChip(label = "Videos", value = "$videoCount", modifier = Modifier.weight(1f))
                HeroStatChip(label = "Folders", value = "$foldersCount", modifier = Modifier.weight(1f))
                HeroStatChip(
                    label = "Storage",
                    value = if (totalSizeBytes > 0L) Formatters.formatFileSize(totalSizeBytes) else "0 B",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        modifier = Modifier.padding(start = 50.dp, top = 4.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 8.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (checked && enabled) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = when {
                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        checked -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                }
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SettingsNavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String?,
    badgeHighlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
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
        if (!badgeText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (badgeHighlighted) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                }
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = if (badgeHighlighted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
