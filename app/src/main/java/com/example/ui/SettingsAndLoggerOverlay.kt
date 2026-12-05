package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.VerifiedUser
import com.example.BuildConfig
import com.example.R
import com.example.ai.AppCheckTokenProbeResult
import com.example.ai.applyCustomDebugAppCheckToken
import com.example.ai.clearCustomDebugAppCheckToken
import com.example.ai.getFirebaseAppCheckConsoleUrl
import com.example.ai.getLastAppCheckInitStatus
import com.example.ai.getOrCreateDebugTokenCandidate
import com.example.ai.getSavedCustomDebugToken
import com.example.ai.probeAppCheckTokenStatus
import com.example.ai.resetAppCheckProviderBackoff
import com.example.data.AppThemeConfig
import com.example.data.ConnectedTreeRoot
import com.example.data.GooglePhotosSyncSummary
import com.example.data.MediaStorageAccess
import com.example.data.ScanProgress
import com.example.data.SyncStorageRetention
import com.example.data.ThemePalettePreset
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import com.example.logging.AppLogEntry
import com.example.logging.AppLogLevel
import com.example.logging.LoggerConfig
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndLoggerOverlay(
    darkTheme: Boolean,
    themeConfig: AppThemeConfig = AppThemeConfig(),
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
    scanProgress: ScanProgress = ScanProgress(),
    connectedRoots: List<ConnectedTreeRoot> = emptyList(),
    loggerConfig: LoggerConfig,
    isGooglePhotosInstalled: Boolean = false,
    googlePhotosCount: Int = 0,
    trashedCount: Int = 0,
    vaultCount: Int = 0,
    duplicateExtraCount: Int = 0,
    googlePhotosSyncSummary: GooglePhotosSyncSummary = GooglePhotosSyncSummary(),
    keepHigherQualityOnGooglePhotos: Boolean = true,
    skipDuplicatesOnGooglePhotos: Boolean = true,
    autoSyncGooglePhotosCheck: Boolean = true,
    syncStorageRetention: SyncStorageRetention = SyncStorageRetention.KEEP_BOTH,
    onToggleDarkTheme: () -> Unit,
    onUpdateThemeConfig: (AppThemeConfig) -> Unit = {},
    onResetThemeConfig: () -> Unit = {},
    onToggleIncludeSubfolders: (Boolean) -> Unit,
    onToggleSmartQualityFilter: (Boolean) -> Unit = {},
    onToggleKeepHigherQuality: (Boolean) -> Unit = {},
    onToggleSkipDuplicates: (Boolean) -> Unit = {},
    onToggleAutoSyncCheck: (Boolean) -> Unit = {},
    onSelectSyncStorageRetention: (SyncStorageRetention) -> Unit = {},
    onUpdateLoggerConfig: (LoggerConfig) -> Unit,
    onClearLogs: () -> Unit,
    onEmitTestLog: () -> Unit,
    onScanPhoneStorage: () -> Unit = {},
    onOpenAppPermissions: () -> Unit = {},
    onConnectCameraFolder: () -> Unit = {},
    onAddCustomFolder: () -> Unit = {},
    onImportPhotos: () -> Unit = {},
    onRescan: () -> Unit = {},
    onDisconnectRoot: (String) -> Unit = {},
    onOpenGooglePhotosSync: () -> Unit = {},
    onOpenPrivateVault: () -> Unit = {},
    onOpenDuplicateCheck: () -> Unit = {},
    onOpenRecycleBin: () -> Unit = {},
    onImportGooglePhotos: () -> Unit = {},
    onExportToGooglePhotos: () -> Unit = {},
    onOpenCloudMediaSettings: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val logEntries by AppLogger.entries.collectAsStateWithLifecycle()
    val logFileSizeBytes by AppLogger.logFileSizeBytes.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showThemeCustomizer by remember { mutableStateOf(false) }

    BackHandler(enabled = !showThemeCustomizer, onBack = onClose)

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

    Box(modifier = Modifier.fillMaxSize()) {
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
                    themeConfig = themeConfig,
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
                    scanProgress = scanProgress,
                    connectedRoots = connectedRoots,
                    loggerConfig = loggerConfig,
                    isGooglePhotosInstalled = isGooglePhotosInstalled,
                    googlePhotosCount = googlePhotosCount,
                    trashedCount = trashedCount,
                    vaultCount = vaultCount,
                    duplicateExtraCount = duplicateExtraCount,
                    googlePhotosSyncSummary = googlePhotosSyncSummary,
                    keepHigherQualityOnGooglePhotos = keepHigherQualityOnGooglePhotos,
                    skipDuplicatesOnGooglePhotos = skipDuplicatesOnGooglePhotos,
                    autoSyncGooglePhotosCheck = autoSyncGooglePhotosCheck,
                    syncStorageRetention = syncStorageRetention,
                    totalEntries = logEntries.size,
                    logFileSizeBytes = logFileSizeBytes,
                    onToggleDarkTheme = onToggleDarkTheme,
                    onUpdateThemeConfig = onUpdateThemeConfig,
                    onOpenThemeCustomizer = { showThemeCustomizer = true },
                    onToggleIncludeSubfolders = onToggleIncludeSubfolders,
                    onToggleSmartQualityFilter = onToggleSmartQualityFilter,
                    onToggleKeepHigherQuality = onToggleKeepHigherQuality,
                    onToggleSkipDuplicates = onToggleSkipDuplicates,
                    onToggleAutoSyncCheck = onToggleAutoSyncCheck,
                    onSelectSyncStorageRetention = onSelectSyncStorageRetention,
                    onUpdateLoggerConfig = onUpdateLoggerConfig,
                    onOpenLiveLogs = { selectedTab = 1 },
                    onEmitTestLog = {
                        onEmitTestLog()
                        scope.launch {
                            snackbarHostState.showSnackbar("Recorded diagnostic test entry")
                        }
                    },
                    onClearLogs = {
                        onClearLogs()
                        scope.launch {
                            snackbarHostState.showSnackbar("Cleared all app logs")
                        }
                    },
                    onScanPhoneStorage = onScanPhoneStorage,
                    onOpenAppPermissions = onOpenAppPermissions,
                    onConnectCameraFolder = onConnectCameraFolder,
                    onAddCustomFolder = onAddCustomFolder,
                    onImportPhotos = onImportPhotos,
                    onRescan = onRescan,
                    onDisconnectRoot = onDisconnectRoot,
                    onOpenGooglePhotosSync = onOpenGooglePhotosSync,
                    onOpenPrivateVault = onOpenPrivateVault,
                    onOpenDuplicateCheck = onOpenDuplicateCheck,
                    onOpenRecycleBin = onOpenRecycleBin,
                    onImportGooglePhotos = onImportGooglePhotos,
                    onExportToGooglePhotos = onExportToGooglePhotos,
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

        if (showThemeCustomizer) {
            ThemeCustomizerOverlay(
                themeConfig = themeConfig,
                onUpdateThemeConfig = onUpdateThemeConfig,
                onResetThemeConfig = onResetThemeConfig,
                onClose = { showThemeCustomizer = false }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoggerSettingsTab(
    darkTheme: Boolean,
    themeConfig: AppThemeConfig,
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
    scanProgress: ScanProgress,
    connectedRoots: List<ConnectedTreeRoot>,
    loggerConfig: LoggerConfig,
    isGooglePhotosInstalled: Boolean,
    googlePhotosCount: Int,
    trashedCount: Int,
    vaultCount: Int,
    duplicateExtraCount: Int,
    googlePhotosSyncSummary: GooglePhotosSyncSummary,
    keepHigherQualityOnGooglePhotos: Boolean,
    skipDuplicatesOnGooglePhotos: Boolean,
    autoSyncGooglePhotosCheck: Boolean,
    syncStorageRetention: SyncStorageRetention,
    totalEntries: Int,
    logFileSizeBytes: Long,
    onToggleDarkTheme: () -> Unit,
    onUpdateThemeConfig: (AppThemeConfig) -> Unit,
    onOpenThemeCustomizer: () -> Unit,
    onToggleIncludeSubfolders: (Boolean) -> Unit,
    onToggleSmartQualityFilter: (Boolean) -> Unit,
    onToggleKeepHigherQuality: (Boolean) -> Unit,
    onToggleSkipDuplicates: (Boolean) -> Unit,
    onToggleAutoSyncCheck: (Boolean) -> Unit,
    onSelectSyncStorageRetention: (SyncStorageRetention) -> Unit,
    onUpdateLoggerConfig: (LoggerConfig) -> Unit,
    onOpenLiveLogs: () -> Unit,
    onEmitTestLog: () -> Unit,
    onClearLogs: () -> Unit,
    onScanPhoneStorage: () -> Unit,
    onOpenAppPermissions: () -> Unit,
    onConnectCameraFolder: () -> Unit,
    onAddCustomFolder: () -> Unit,
    onImportPhotos: () -> Unit,
    onRescan: () -> Unit,
    onDisconnectRoot: (String) -> Unit,
    onOpenGooglePhotosSync: () -> Unit,
    onOpenPrivateVault: () -> Unit,
    onOpenDuplicateCheck: () -> Unit,
    onOpenRecycleBin: () -> Unit,
    onImportGooglePhotos: () -> Unit,
    onExportToGooglePhotos: () -> Unit,
    onOpenCloudMediaSettings: (() -> Unit)?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bufferOptions = remember { listOf(200, 500, 1000, 2000) }
    var showAdvancedLogger by remember { mutableStateOf(false) }
    var showAppCheckTools by remember { mutableStateOf(false) }
    var appCheckStatus by remember { mutableStateOf(getLastAppCheckInitStatus()) }
    var appCheckProbeResult by remember { mutableStateOf<AppCheckTokenProbeResult?>(null) }
    var isTestingAppCheck by remember { mutableStateOf(false) }
    var debugTokenInput by remember {
        mutableStateOf(
            getSavedCustomDebugToken(context).ifEmpty { getOrCreateDebugTokenCandidate(context) }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Appearance (quick mode, palette swatches & full Theme Studio)
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_display),
            icon = Icons.Filled.Palette
        ) {
            ThemeModeSegmentedRow(
                selectedMode = themeConfig.themeMode,
                onSelectMode = { mode ->
                    onUpdateThemeConfig(themeConfig.copy(themeMode = mode))
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            ThemePalettePresetStrip(
                selectedPreset = themeConfig.palettePreset,
                customSeedArgb = themeConfig.customSeedColorArgb,
                onSelectPreset = { preset ->
                    if (preset == ThemePalettePreset.CUSTOM) {
                        onUpdateThemeConfig(themeConfig.copy(palettePreset = ThemePalettePreset.CUSTOM))
                        onOpenThemeCustomizer()
                    } else {
                        onUpdateThemeConfig(
                            themeConfig.copy(
                                palettePreset = preset,
                                customSeedColorArgb = preset.seedColorArgb
                            )
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(8.dp))
            SettingsRowDivider()

            SettingsNavigationRow(
                icon = Icons.Filled.Tune,
                title = stringResource(R.string.theme_customize_title),
                subtitle = "Custom hex/HSL colors, AMOLED black, corners & text scale",
                badgeText = themeConfig.cornerStyle.label,
                badgeHighlighted = themeConfig.palettePreset == ThemePalettePreset.CUSTOM,
                testTag = "settings_customize_theme_row",
                onClick = onOpenThemeCustomizer
            )
        }

        // 2. Storage & Media (permissions, scanning, importing, connected folders)
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_storage_scanning),
            icon = Icons.Filled.Radar
        ) {
            val accessStatusTitle = when {
                mediaStorageAccess == MediaStorageAccess.FULL || hasPhoneStorageConnected ->
                    "Full phone storage access"
                mediaStorageAccess == MediaStorageAccess.PARTIAL ->
                    "Limited photo & video access"
                hasDefaultCameraConnected ->
                    "Connected folders active"
                else ->
                    "Storage permission needed"
            }
            val totalItems = photoCount + videoCount
            val sizeLabel = if (totalSizeBytes > 0L) Formatters.formatFileSize(totalSizeBytes) else "0 B"
            val accessBadgeText = when {
                mediaStorageAccess == MediaStorageAccess.FULL || hasPhoneStorageConnected -> "Full Access"
                mediaStorageAccess == MediaStorageAccess.PARTIAL -> "Limited"
                hasDefaultCameraConnected -> "Folders"
                else -> "Action Needed"
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = accessStatusTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$totalItems items ($photoCount photos, $videoCount videos) • $foldersCount folders • $sizeLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (mediaStorageAccess == MediaStorageAccess.FULL || hasDefaultCameraConnected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer
                            }
                        ) {
                            Text(
                                text = accessBadgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (mediaStorageAccess == MediaStorageAccess.FULL || hasDefaultCameraConnected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = scanProgress.isScanning) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            LinearProgressIndicator(
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(50))
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = stringResource(
                                    R.string.scanning_in_progress,
                                    scanProgress.currentFolder.ifBlank { "Phone Storage" }
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (!scanProgress.isScanning && scanProgress.lastScanTimestampMillis > 0L) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Last scan checked ${scanProgress.foldersScanned} folder(s) in ${scanProgress.lastScanDurationMs} ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (mediaStorageAccess != MediaStorageAccess.FULL) {
                Spacer(modifier = Modifier.height(10.dp))
                when (mediaStorageAccess) {
                    MediaStorageAccess.NONE -> {
                        Button(
                            onClick = onScanPhoneStorage,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_scan_phone_storage_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhoneAndroid,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_scan_phone_storage))
                        }
                    }

                    MediaStorageAccess.PARTIAL -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onScanPhoneStorage,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_scan_phone_storage_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhoneAndroid,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Allow All", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenAppPermissions,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_open_app_permissions_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_open_app_settings),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    MediaStorageAccess.FULL -> Unit
                }

                if (!hasDefaultCameraConnected) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onConnectCameraFolder,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_connect_dcim_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_connect_camera_folder))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onRescan,
                    enabled = !scanProgress.isScanning,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_scan_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Radar,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Scan", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onAddCustomFolder,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_add_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CreateNewFolder,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Add Folder", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                OutlinedButton(
                    onClick = onImportPhotos,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_import_photos_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Import", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (connectedRoots.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.scanner_connected_sources),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                connectedRoots.forEachIndexed { idx, root ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (root.isPermissionValid) {
                                Icons.Filled.CheckCircle
                            } else {
                                Icons.Filled.WarningAmber
                            },
                            contentDescription = null,
                            tint = if (root.isPermissionValid) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = root.displayPath,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (root.isPermissionValid) {
                                    if (root.isDefaultCamera) "Default camera folder • Active" else "Connected folder • Active"
                                } else {
                                    "Permission revoked • Reconnect"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onDisconnectRoot(root.uriString) },
                            modifier = Modifier.testTag("disconnect_root_${root.displayPath}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = stringResource(R.string.action_remove_folder),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (idx < connectedRoots.lastIndex) {
                        SettingsRowDivider()
                    }
                }
            }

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
        }

        // 3. Google Photos & Sync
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
                    val totalPending = googlePhotosSyncSummary.pendingUploadCount + googlePhotosSyncSummary.upgradesAvailableCount
                    if (totalPending > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "$totalPending",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onImportGooglePhotos,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_import_google_photos_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudQueue,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Import", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                FilledTonalButton(
                    onClick = onExportToGooglePhotos,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("settings_export_google_photos_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.action_export_google_photos_short),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onOpenCloudMediaSettings != null) {
                    OutlinedButton(
                        onClick = onOpenCloudMediaSettings,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_cloud_media_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Access", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            SettingsRowDivider()

            SettingsSwitchRow(
                icon = Icons.Filled.HighQuality,
                title = stringResource(R.string.gp_keep_hq_title),
                subtitle = stringResource(R.string.gp_keep_hq_desc),
                checked = keepHigherQualityOnGooglePhotos,
                testTag = "settings_gp_keep_hq_switch",
                onCheckedChange = onToggleKeepHigherQuality
            )

            SettingsRowDivider()

            SettingsSwitchRow(
                icon = Icons.Filled.FilterNone,
                title = stringResource(R.string.gp_skip_dupes_title),
                subtitle = stringResource(R.string.gp_skip_dupes_desc),
                checked = skipDuplicatesOnGooglePhotos,
                testTag = "settings_gp_skip_dupes_switch",
                onCheckedChange = onToggleSkipDuplicates
            )

            SettingsRowDivider()

            SettingsSwitchRow(
                icon = Icons.Filled.Sync,
                title = stringResource(R.string.gp_auto_sync_check_title),
                subtitle = stringResource(R.string.gp_auto_sync_check_desc),
                checked = autoSyncGooglePhotosCheck,
                testTag = "settings_gp_auto_sync_switch",
                onCheckedChange = onToggleAutoSyncCheck
            )

            SettingsRowDivider()

            Text(
                text = stringResource(R.string.gp_retention_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = syncStorageRetention.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SyncStorageRetention.entries.forEach { option ->
                    FilterChip(
                        selected = syncStorageRetention == option,
                        onClick = { onSelectSyncStorageRetention(option) },
                        label = { Text(option.label) },
                        modifier = Modifier.testTag("settings_retention_${option.name.lowercase()}")
                    )
                }
            }
        }

        // 4. Cleanup & Recovery
        SettingsSectionCard(
            title = stringResource(R.string.settings_section_library_tools),
            icon = Icons.Filled.PhotoLibrary
        ) {
            SettingsNavigationRow(
                icon = Icons.Filled.Lock,
                title = stringResource(R.string.private_vault_title),
                subtitle = stringResource(R.string.private_vault_desc),
                badgeText = if (vaultCount > 0) "$vaultCount item${if (vaultCount == 1) "" else "s"}" else "Protected",
                badgeHighlighted = vaultCount > 0,
                testTag = "settings_locked_folder_row",
                onClick = onOpenPrivateVault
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
                badgeHighlighted = trashedCount > 0,
                testTag = "settings_recycle_bin_row",
                onClick = onOpenRecycleBin
            )
        }

        // 5. Diagnostics (compact & non-intrusive; log export/copy live inside App Logs tab)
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

            SettingsRowDivider()

            SettingsNavigationRow(
                icon = Icons.Filled.Terminal,
                title = stringResource(R.string.action_view_logs),
                subtitle = "Filter, search, copy, or export diagnostic logs",
                badgeText = "$totalEntries",
                badgeHighlighted = false,
                testTag = "settings_open_live_logs_button",
                onClick = onOpenLiveLogs
            )

            SettingsRowDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showAppCheckTools = !showAppCheckTools }
                    .padding(vertical = 8.dp)
                    .testTag("settings_app_check_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_app_check_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = appCheckStatus?.let { "Provider: ${it.providerChoice.name}" }
                            ?: stringResource(R.string.settings_app_check_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (showAppCheckTools) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = showAppCheckTools,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = appCheckStatus?.toDiagnosticMessage() ?: "App Check not initialized",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            appCheckProbeResult?.let { probe ->
                                Text(
                                    text = probe.summary,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (probe.success) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    }
                                )
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = {
                            if (!isTestingAppCheck) {
                                isTestingAppCheck = true
                                scope.launch {
                                    // Reinstall active provider first to clear any prior "Too many attempts" backoff.
                                    appCheckStatus = resetAppCheckProviderBackoff(context)
                                    val result = probeAppCheckTokenStatus(forceRefresh = true)
                                    appCheckProbeResult = result
                                    if (result.success) {
                                        AppLogger.i(AppLogCategory.APP, "AppCheckTest", result.summary)
                                    } else {
                                        AppLogger.e(AppLogCategory.APP, "AppCheckTest", result.summary)
                                    }
                                    isTestingAppCheck = false
                                }
                            }
                        },
                        enabled = !isTestingAppCheck,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_test_app_check_button")
                    ) {
                        Text(
                            text = if (isTestingAppCheck) "Testing App Check…" else stringResource(R.string.settings_app_check_test_button)
                        )
                    }

                    if (BuildConfig.DEBUG) {
                        Text(
                            text = stringResource(R.string.settings_app_check_debug_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val consoleUrl = remember { getFirebaseAppCheckConsoleUrl() }
                        if (consoleUrl != null) {
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(consoleUrl))
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_open_firebase_console_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_app_check_open_console))
                            }
                        }
                        OutlinedTextField(
                            value = debugTokenInput,
                            onValueChange = { debugTokenInput = it },
                            singleLine = true,
                            label = { Text("Firebase App Check Debug Token (UUID)") },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("App Check Debug Token", debugTokenInput.trim()))
                                    },
                                    modifier = Modifier.testTag("settings_copy_debug_token_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy debug token",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_debug_token_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val clean = debugTokenInput.trim()
                                    if (clean.isNotEmpty()) {
                                        val updated = applyCustomDebugAppCheckToken(context, clean)
                                        appCheckStatus = updated
                                        AppLogger.i(AppLogCategory.APP, "AppCheckInit", "Custom debug token applied: ${updated.toDiagnosticMessage()}")
                                        isTestingAppCheck = true
                                        scope.launch {
                                            val result = probeAppCheckTokenStatus(forceRefresh = true)
                                            appCheckProbeResult = result
                                            if (result.success) {
                                                AppLogger.i(AppLogCategory.APP, "AppCheckTest", result.summary)
                                            } else {
                                                AppLogger.e(AppLogCategory.APP, "AppCheckTest", result.summary)
                                            }
                                            isTestingAppCheck = false
                                        }
                                    }
                                },
                                enabled = debugTokenInput.isNotBlank() && !isTestingAppCheck,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_apply_debug_token_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_app_check_apply_debug),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val updated = clearCustomDebugAppCheckToken(context)
                                    appCheckStatus = updated
                                    appCheckProbeResult = null
                                    AppLogger.i(AppLogCategory.APP, "AppCheckInit", "Reset to default provider: ${updated.toDiagnosticMessage()}")
                                },
                                enabled = !isTestingAppCheck,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_reset_recaptcha_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_app_check_reset_recaptcha),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            SettingsRowDivider()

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
