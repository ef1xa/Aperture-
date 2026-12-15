package com.example.ui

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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChmodPermissions
import com.example.data.RootAccessStatus
import com.example.data.RootFileEntry
import com.example.data.RootFileManager
import com.example.data.RootOperationResult
import com.example.data.RootShellSanitizer
import com.example.data.RootStatusInfo
import kotlinx.coroutines.launch

private enum class RootClipboardOp {
    COPY,
    MOVE
}

private data class RootClipboardItem(
    val entry: RootFileEntry,
    val operation: RootClipboardOp
)

private data class RootQuickShortcut(
    val label: String,
    val path: String
)

private val ROOT_SHORTCUTS = listOf(
    RootQuickShortcut("Storage", "/storage/emulated/0"),
    RootQuickShortcut("DCIM", "/storage/emulated/0/DCIM"),
    RootQuickShortcut("Pictures", "/storage/emulated/0/Pictures"),
    RootQuickShortcut("Root /", "/"),
    RootQuickShortcut("System", "/system"),
    RootQuickShortcut("Temp", "/data/local/tmp")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RootFileExplorerOverlay(
    rootStatus: RootStatusInfo,
    initialPath: String = RootFileManager.DEFAULT_START_PATH,
    onCheckRootAccess: () -> Unit,
    onListDirectory: suspend (String) -> Result<List<RootFileEntry>>,
    onCreateDirectory: suspend (String, String) -> RootOperationResult,
    onRenameEntry: suspend (String, String) -> RootOperationResult,
    onCopyEntry: suspend (String, String) -> RootOperationResult,
    onMoveEntry: suspend (String, String) -> RootOperationResult,
    onDeleteEntry: suspend (String) -> RootOperationResult,
    onChmodEntry: suspend (String, String) -> RootOperationResult,
    onReadDetails: suspend (String) -> RootOperationResult,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentPath by remember { mutableStateOf(initialPath) }
    var entries by remember { mutableStateOf<List<RootFileEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showHidden by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var reloadNonce by remember { mutableIntStateOf(0) }

    var clipboardItem by remember { mutableStateOf<RootClipboardItem?>(null) }
    var selectedEntryForSheet by remember { mutableStateOf<RootFileEntry?>(null) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var entryPendingRename by remember { mutableStateOf<RootFileEntry?>(null) }
    var entryPendingChmod by remember { mutableStateOf<RootFileEntry?>(null) }
    var entryPendingDelete by remember { mutableStateOf<RootFileEntry?>(null) }
    var entryDetailsDialog by remember { mutableStateOf<Pair<RootFileEntry, String>?>(null) }
    var isActionBusy by remember { mutableStateOf(false) }

    BackHandler {
        if (currentPath != "/" && currentPath != RootFileManager.DEFAULT_START_PATH) {
            currentPath = RootShellSanitizer.parentPathOf(currentPath)
        } else {
            onClose()
        }
    }

    LaunchedEffect(currentPath, reloadNonce, rootStatus.status) {
        isLoading = true
        errorMessage = null
        val result = onListDirectory(currentPath)
        result.onSuccess { list ->
            entries = list
            errorMessage = null
        }.onFailure { err ->
            entries = emptyList()
            errorMessage = err.message ?: "Unable to read directory"
        }
        isLoading = false
    }

    val filteredEntries = remember(entries, showHidden, searchQuery) {
        val q = searchQuery.trim().lowercase()
        entries.filter { entry ->
            (showHidden || !entry.isHidden) &&
                (q.isEmpty() || entry.name.lowercase().contains(q))
        }
    }

    fun runAction(block: suspend () -> RootOperationResult) {
        scope.launch {
            isActionBusy = true
            val res = block()
            isActionBusy = false
            snackbarHostState.showSnackbar(res.message)
            if (res.success) {
                reloadNonce++
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("root_file_explorer_overlay"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("root_explorer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.root_fm_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (rootStatus.isGranted) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                }
                            ) {
                                Text(
                                    text = if (rootStatus.isGranted) "uid=0" else "Standard",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (rootStatus.isGranted) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = currentPath,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showHidden = !showHidden },
                        modifier = Modifier.testTag("root_explorer_toggle_hidden_button")
                    ) {
                        Icon(
                            imageVector = if (showHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = stringResource(R.string.root_fm_show_hidden),
                            tint = if (showHidden) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showCreateFolderDialog = true },
                        enabled = rootStatus.isGranted && !isActionBusy,
                        modifier = Modifier.testTag("root_explorer_new_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CreateNewFolder,
                            contentDescription = stringResource(R.string.root_fm_new_folder)
                        )
                    }
                    IconButton(
                        onClick = { reloadNonce++ },
                        modifier = Modifier.testTag("root_explorer_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = stringResource(R.string.root_fm_refresh)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Root status banner when su is not yet granted
            AnimatedVisibility(visible = !rootStatus.isGranted) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rootStatus.status.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = rootStatus.detailMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onCheckRootAccess,
                            enabled = rootStatus.status != RootAccessStatus.CHECKING,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("root_explorer_retry_root_button")
                        ) {
                            Text(
                                text = if (rootStatus.status == RootAccessStatus.CHECKING) "Checking…" else "Check Root",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }

            // Quick jump chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ROOT_SHORTCUTS, key = { it.path }) { shortcut ->
                    val isSelected = currentPath == shortcut.path
                    FilterChip(
                        selected = isSelected,
                        onClick = { currentPath = shortcut.path },
                        label = { Text(shortcut.label) },
                        modifier = Modifier.testTag("root_shortcut_${shortcut.label.lowercase().replace(" ", "_")}")
                    )
                }
            }

            // Breadcrumb bar + Up button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { currentPath = RootShellSanitizer.parentPathOf(currentPath) },
                    enabled = currentPath != "/",
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("root_explorer_up_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowUpward,
                        contentDescription = stringResource(R.string.root_fm_parent_dir)
                    )
                }

                val segments = remember(currentPath) {
                    if (currentPath == "/") emptyList() else currentPath.trim('/').split('/')
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { currentPath = "/" },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "/",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace)
                        )
                    }
                    var running = ""
                    segments.forEachIndexed { idx, segment ->
                        running = "$running/$segment"
                        val targetPath = running
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        TextButton(
                            onClick = { currentPath = targetPath },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = segment,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (idx == segments.lastIndex) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Filter bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.root_fm_search_placeholder)) },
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
                                contentDescription = stringResource(R.string.action_close)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("root_explorer_search_input")
            )

            // Active Copy / Move clipboard banner
            AnimatedVisibility(
                visible = clipboardItem != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val clip = clipboardItem
                if (clip != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentPaste,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (clip.operation == RootClipboardOp.COPY) {
                                        "Copy: ${clip.entry.name}"
                                    } else {
                                        "Move: ${clip.entry.name}"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Navigate to destination and tap Paste here",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Button(
                                onClick = {
                                    val pending = clip
                                    clipboardItem = null
                                    runAction {
                                        when (pending.operation) {
                                            RootClipboardOp.COPY -> onCopyEntry(pending.entry.path, currentPath)
                                            RootClipboardOp.MOVE -> onMoveEntry(pending.entry.path, currentPath)
                                        }
                                    }
                                },
                                enabled = rootStatus.isGranted && !isActionBusy,
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("root_explorer_paste_button")
                            ) {
                                Text(stringResource(R.string.root_fm_paste_here))
                            }
                            IconButton(
                                onClick = { clipboardItem = null },
                                modifier = Modifier.testTag("root_explorer_clear_clipboard_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.action_cancel),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = errorMessage ?: "Unable to access directory",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (!rootStatus.isGranted) {
                                    Button(onClick = onCheckRootAccess, shape = RoundedCornerShape(50)) {
                                        Text(stringResource(R.string.root_fm_test_action))
                                    }
                                }
                                OutlinedButton(
                                    onClick = { currentPath = RootFileManager.DEFAULT_START_PATH },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text("Go to Storage")
                                }
                            }
                        }
                    }
                }

                filteredEntries.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "No files match \"$searchQuery\""
                            } else {
                                "Empty directory"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("root_explorer_list"),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 36.dp)
                    ) {
                        items(filteredEntries, key = { it.path }) { entry ->
                            RootDirectoryRow(
                                entry = entry,
                                onClick = {
                                    if (entry.isDirectory || entry.isSymlink) {
                                        currentPath = entry.path
                                    } else {
                                        selectedEntryForSheet = entry
                                    }
                                },
                                onOpenOptions = { selectedEntryForSheet = entry }
                            )
                        }
                        item(key = "root_nav_inset_spacer") {
                            Spacer(modifier = Modifier.navigationBarsPadding())
                        }
                    }
                }
            }
        }
    }

    // Per-item Root Actions Sheet
    val sheetEntry = selectedEntryForSheet
    if (sheetEntry != null) {
        val isProtected = RootShellSanitizer.isProtectedSystemPath(sheetEntry.path)
        ModalBottomSheet(
            onDismissRequest = { selectedEntryForSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = sheetEntry.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${sheetEntry.permissions} (${sheetEntry.octalMode}) • ${sheetEntry.owner}:${sheetEntry.group} • ${sheetEntry.path}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))

                RootSheetActionRow(
                    icon = Icons.Filled.ContentCopy,
                    title = "Copy",
                    subtitle = "Copy item to clipboard and paste into any folder",
                    enabled = rootStatus.isGranted,
                    testTag = "root_action_copy",
                    onClick = {
                        selectedEntryForSheet = null
                        clipboardItem = RootClipboardItem(sheetEntry, RootClipboardOp.COPY)
                    }
                )
                RootSheetActionRow(
                    icon = Icons.AutoMirrored.Filled.DriveFileMove,
                    title = "Move / Cut",
                    subtitle = if (isProtected) "Protected system path" else "Move item directly to another folder",
                    enabled = rootStatus.isGranted && !isProtected,
                    testTag = "root_action_move",
                    onClick = {
                        selectedEntryForSheet = null
                        clipboardItem = RootClipboardItem(sheetEntry, RootClipboardOp.MOVE)
                    }
                )
                RootSheetActionRow(
                    icon = Icons.Filled.DriveFileRenameOutline,
                    title = stringResource(R.string.action_rename),
                    subtitle = if (isProtected) "Protected system path" else "Rename this ${if (sheetEntry.isDirectory) "folder" else "file"}",
                    enabled = rootStatus.isGranted && !isProtected,
                    testTag = "root_action_rename",
                    onClick = {
                        selectedEntryForSheet = null
                        entryPendingRename = sheetEntry
                    }
                )
                RootSheetActionRow(
                    icon = Icons.Filled.Security,
                    title = stringResource(R.string.root_fm_chmod_title),
                    subtitle = "Change Unix owner/group/other permissions (${sheetEntry.octalMode})",
                    enabled = rootStatus.isGranted,
                    testTag = "root_action_chmod",
                    onClick = {
                        selectedEntryForSheet = null
                        entryPendingChmod = sheetEntry
                    }
                )
                RootSheetActionRow(
                    icon = Icons.Filled.Info,
                    title = stringResource(R.string.root_fm_properties_title),
                    subtitle = "Inspect full stat metadata and SELinux attributes",
                    enabled = rootStatus.isGranted,
                    testTag = "root_action_properties",
                    onClick = {
                        selectedEntryForSheet = null
                        scope.launch {
                            val res = onReadDetails(sheetEntry.path)
                            entryDetailsDialog = sheetEntry to (res.output.ifBlank { res.message })
                        }
                    }
                )
                RootSheetActionRow(
                    icon = Icons.Filled.DeleteForever,
                    title = stringResource(R.string.action_delete_permanently_short),
                    subtitle = if (isProtected) "Protected system path cannot be deleted" else "Remove permanently via root",
                    enabled = rootStatus.isGranted && !isProtected,
                    destructive = true,
                    testTag = "root_action_delete",
                    onClick = {
                        selectedEntryForSheet = null
                        entryPendingDelete = sheetEntry
                    }
                )
            }
        }
    }

    // Create Folder Dialog
    if (showCreateFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        val isValid = RootShellSanitizer.validateEntryName(folderName) != null
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text(stringResource(R.string.root_fm_new_folder)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Create inside $currentPath",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.rename_folder_input_label)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("root_create_folder_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = folderName.trim()
                        showCreateFolderDialog = false
                        runAction { onCreateDirectory(currentPath, name) }
                    },
                    enabled = isValid
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Rename Dialog
    val renameEntry = entryPendingRename
    if (renameEntry != null) {
        var newName by remember(renameEntry) { mutableStateOf(renameEntry.name) }
        val validName = RootShellSanitizer.validateEntryName(newName)
        AlertDialog(
            onDismissRequest = { entryPendingRename = null },
            title = { Text(stringResource(R.string.action_rename)) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text("New name") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("root_rename_entry_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = renameEntry
                        val cleaned = newName.trim()
                        entryPendingRename = null
                        runAction { onRenameEntry(target.path, cleaned) }
                    },
                    enabled = validName != null && validName != renameEntry.name
                ) {
                    Text(stringResource(R.string.action_rename))
                }
            },
            dismissButton = {
                TextButton(onClick = { entryPendingRename = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Chmod Permissions Dialog
    val chmodTarget = entryPendingChmod
    if (chmodTarget != null) {
        var perms by remember(chmodTarget) { mutableStateOf(ChmodPermissions.fromOctal(chmodTarget.octalMode)) }
        AlertDialog(
            onDismissRequest = { entryPendingChmod = null },
            title = { Text(stringResource(R.string.root_fm_chmod_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = perms.toSymbolicString(chmodTarget.isDirectory),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = perms.toOctalString(),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = { perms = ChmodPermissions.fromOctal("0644") },
                            label = { Text("0644") }
                        )
                        AssistChip(
                            onClick = { perms = ChmodPermissions.fromOctal("0755") },
                            label = { Text("0755") }
                        )
                        AssistChip(
                            onClick = { perms = ChmodPermissions.fromOctal("0600") },
                            label = { Text("0600") }
                        )
                    }

                    ChmodMatrixRow(
                        label = "Owner",
                        read = perms.ownerRead,
                        write = perms.ownerWrite,
                        exec = perms.ownerExec,
                        onRead = { perms = perms.copy(ownerRead = it) },
                        onWrite = { perms = perms.copy(ownerWrite = it) },
                        onExec = { perms = perms.copy(ownerExec = it) }
                    )
                    ChmodMatrixRow(
                        label = "Group",
                        read = perms.groupRead,
                        write = perms.groupWrite,
                        exec = perms.groupExec,
                        onRead = { perms = perms.copy(groupRead = it) },
                        onWrite = { perms = perms.copy(groupWrite = it) },
                        onExec = { perms = perms.copy(groupExec = it) }
                    )
                    ChmodMatrixRow(
                        label = "Other",
                        read = perms.otherRead,
                        write = perms.otherWrite,
                        exec = perms.otherExec,
                        onRead = { perms = perms.copy(otherRead = it) },
                        onWrite = { perms = perms.copy(otherWrite = it) },
                        onExec = { perms = perms.copy(otherExec = it) }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = chmodTarget
                        val octal = perms.toOctalString()
                        entryPendingChmod = null
                        runAction { onChmodEntry(target.path, octal) }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { entryPendingChmod = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Delete Confirmation Dialog
    val deleteTarget = entryPendingDelete
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { entryPendingDelete = null },
            title = { Text(stringResource(R.string.root_fm_delete_title)) },
            text = {
                Text(
                    text = "Permanently remove \"${deleteTarget.path}\" using root? This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = deleteTarget
                        entryPendingDelete = null
                        runAction { onDeleteEntry(target.path) }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { entryPendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Properties / Stat Output Dialog
    val detailsPair = entryDetailsDialog
    if (detailsPair != null) {
        AlertDialog(
            onDismissRequest = { entryDetailsDialog = null },
            title = { Text(detailsPair.first.name) },
            text = {
                Text(
                    text = detailsPair.second,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(onClick = { entryDetailsDialog = null }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun RootDirectoryRow(
    entry: RootFileEntry,
    onClick: () -> Unit,
    onOpenOptions: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            .testTag("root_entry_${entry.name}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    when {
                        entry.isDirectory -> MaterialTheme.colorScheme.primaryContainer
                        entry.isSymlink -> MaterialTheme.colorScheme.tertiaryContainer
                        entry.isImageOrVideo -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when {
                    entry.isDirectory -> Icons.Filled.Folder
                    entry.isSymlink -> Icons.Filled.Link
                    entry.isImageOrVideo -> Icons.Filled.Image
                    else -> Icons.AutoMirrored.Filled.InsertDriveFile
                },
                contentDescription = null,
                tint = when {
                    entry.isDirectory -> MaterialTheme.colorScheme.onPrimaryContainer
                    entry.isSymlink -> MaterialTheme.colorScheme.onTertiaryContainer
                    entry.isImageOrVideo -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (entry.symlinkTarget != null) "${entry.name} → ${entry.symlinkTarget}" else entry.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            val metaText = buildString {
                append(entry.permissions)
                append(" • ")
                append("${entry.owner}:${entry.group}")
                if (!entry.isDirectory && entry.sizeBytes > 0L) {
                    append(" • ")
                    append(Formatters.formatFileSize(entry.sizeBytes))
                }
            }
            Text(
                text = metaText,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onOpenOptions,
            modifier = Modifier
                .size(48.dp)
                .testTag("root_entry_menu_${entry.name}")
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Item options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RootSheetActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    destructive: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (destructive && enabled) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (destructive && enabled) MaterialTheme.colorScheme.onErrorContainer else contentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f)
                )
            }
        }
    }
}

@Composable
private fun ChmodMatrixRow(
    label: String,
    read: Boolean,
    write: Boolean,
    exec: Boolean,
    onRead: (Boolean) -> Unit,
    onWrite: (Boolean) -> Unit,
    onExec: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.width(58.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = read, onCheckedChange = onRead)
            Text("R", style = MaterialTheme.typography.labelMedium)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = write, onCheckedChange = onWrite)
            Text("W", style = MaterialTheme.typography.labelMedium)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = exec, onCheckedChange = onExec)
            Text("X", style = MaterialTheme.typography.labelMedium)
        }
    }
}
