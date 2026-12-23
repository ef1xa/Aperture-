package com.example.ui

import android.app.Activity
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.HdrImageUtils
import com.example.data.PhotoExifDetails
import com.example.data.PhotoItem
import com.example.data.PrivateVaultItem
import com.example.data.applyVideoThumbnailOptions

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun PrivateFolderOverlay(
    vaultItems: List<PrivateVaultItem>,
    isUnlocked: Boolean,
    hasCustomPin: Boolean,
    isActionRunning: Boolean,
    onUnlockSuccess: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onSetPin: (String) -> Unit,
    onRemovePin: () -> Unit,
    onImportPickerUris: (List<Uri>) -> Unit,
    onRestoreToGallery: (List<PrivateVaultItem>) -> Unit,
    onDeleteForever: (List<PrivateVaultItem>) -> Unit,
    onLoadDetails: suspend (PhotoItem) -> PhotoExifDetails,
    onLockAndClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { HdrImageUtils.findActivity(context) }

    // Prevent screenshots & recent-apps thumbnail leaks while Locked Folder is displayed
    DisposableEffect(activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    val biometricManager = remember(context) { BiometricManager.from(context) }
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val canUseDeviceAuth = remember(biometricManager) {
        biometricManager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    var authError by remember { mutableStateOf<String?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val isSelectionMode = selectedIds.isNotEmpty()
    var pendingDeleteConfirm by remember { mutableStateOf<List<PrivateVaultItem>>(emptyList()) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var activeVaultViewerPhotoId by remember { mutableStateOf<String?>(null) }

    val vaultPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportPickerUris(uris)
        }
    }

    val launchBiometricPrompt: () -> Unit = remember(activity, canUseDeviceAuth) {
        {
            authError = null
            val fragmentActivity = activity as? FragmentActivity
            if (fragmentActivity != null && canUseDeviceAuth) {
                val executor = ContextCompat.getMainExecutor(fragmentActivity)
                val prompt = BiometricPrompt(
                    fragmentActivity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            authError = null
                            onUnlockSuccess()
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                                errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                                errorCode != BiometricPrompt.ERROR_CANCELED
                            ) {
                                authError = errString.toString()
                            }
                        }

                        override fun onAuthenticationFailed() {
                            authError = "Authentication did not match. Try again."
                        }
                    }
                )
                val promptInfo = BiometricPrompt.PromptInfo.Builder()
                    .setTitle(context.getString(R.string.private_vault_title))
                    .setSubtitle("Verify identity to access private photos & videos")
                    .setAllowedAuthenticators(authenticators)
                    .build()
                runCatching { prompt.authenticate(promptInfo) }.onFailure {
                    authError = "Unable to open system lock prompt. Set or use an app PIN."
                }
            }
        }
    }

    LaunchedEffect(isUnlocked, canUseDeviceAuth, hasCustomPin) {
        if (!isUnlocked && canUseDeviceAuth && !hasCustomPin) {
            launchBiometricPrompt()
        }
    }

    BackHandler(enabled = activeVaultViewerPhotoId == null) {
        if (isSelectionMode) {
            selectedIds = emptySet()
        } else {
            onLockAndClose()
        }
    }

    val viewerPhotos = remember(vaultItems) {
        vaultItems.map { it.toViewerPhotoItem() }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("private_folder_overlay"),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    if (isSelectionMode) {
                                        selectedIds = emptySet()
                                    } else {
                                        onLockAndClose()
                                    }
                                },
                                modifier = Modifier.testTag("vault_back_button")
                            ) {
                                Icon(
                                    imageVector = if (isSelectionMode) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back)
                                )
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = if (isSelectionMode) {
                                        "${selectedIds.size} selected"
                                    } else {
                                        stringResource(R.string.private_vault_title)
                                    },
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                                if (isUnlocked && !isSelectionMode && vaultItems.isNotEmpty()) {
                                    val totalBytes = remember(vaultItems) { vaultItems.sumOf { it.sizeBytes } }
                                    Text(
                                        text = "${vaultItems.size} private item${if (vaultItems.size == 1) "" else "s"} • ${Formatters.formatFileSize(totalBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        actions = {
                            if (isUnlocked) {
                                if (vaultItems.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            selectedIds = if (selectedIds.size == vaultItems.size) {
                                                emptySet()
                                            } else {
                                                vaultItems.mapTo(HashSet()) { it.id }
                                            }
                                        },
                                        modifier = Modifier.testTag("vault_select_all_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SelectAll,
                                            contentDescription = stringResource(R.string.action_select_all),
                                            tint = if (selectedIds.size == vaultItems.size) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }
                                if (!isSelectionMode) {
                                    IconButton(
                                        onClick = {
                                            vaultPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                            )
                                        },
                                        modifier = Modifier.testTag("vault_add_media_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AddPhotoAlternate,
                                            contentDescription = stringResource(R.string.action_pick_photos)
                                        )
                                    }
                                    IconButton(
                                        onClick = { showPinSetupDialog = true },
                                        modifier = Modifier.testTag("vault_pin_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Pin,
                                            contentDescription = stringResource(R.string.vault_set_pin_title)
                                        )
                                    }
                                }
                            }
                        }
                    )
                    if (isActionRunning) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                        )
                    }
                }
            },
            bottomBar = {
                if (isUnlocked && isSelectionMode) {
                    val selectedItems = remember(vaultItems, selectedIds) {
                        vaultItems.filter { it.id in selectedIds }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 4.dp
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Button(
                                onClick = {
                                    onRestoreToGallery(selectedItems)
                                    selectedIds = emptySet()
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LockOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore")
                            }
                            OutlinedButton(
                                onClick = { pendingDeleteConfirm = selectedItems },
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteForever,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (!isUnlocked) {
                VaultLockGateScreen(
                    itemCount = vaultItems.size,
                    canUseDeviceAuth = canUseDeviceAuth,
                    hasCustomPin = hasCustomPin,
                    authError = authError,
                    onLaunchDeviceAuth = launchBiometricPrompt,
                    onVerifyPin = { pin ->
                        val ok = onVerifyPin(pin)
                        if (!ok) {
                            authError = "Incorrect PIN. Please try again."
                        } else {
                            authError = null
                        }
                        ok
                    },
                    onCreatePin = { pin ->
                        authError = null
                        onSetPin(pin)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            } else if (vaultItems.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 460.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(28.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.vault_empty_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.vault_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = {
                                    vaultPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add Private Photos & Videos")
                            }
                        }
                    }
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    val cols = when {
                        maxWidth >= 840.dp -> 5
                        maxWidth >= 600.dp -> 4
                        else -> 3
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        contentPadding = PaddingValues(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(vaultItems, key = { it.id }) { item ->
                            val selected = item.id in selectedIds
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .combinedClickable(
                                        onClick = {
                                            if (isSelectionMode) {
                                                selectedIds = if (selected) selectedIds - item.id else selectedIds + item.id
                                            } else {
                                                activeVaultViewerPhotoId = item.vaultUriString
                                            }
                                        },
                                        onLongClick = {
                                            selectedIds = selectedIds + item.id
                                        }
                                    )
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(item.vaultUri)
                                        .size(360)
                                        .crossfade(true)
                                        .applyVideoThumbnailOptions(isVideo = item.isVideo)
                                        .build(),
                                    contentDescription = item.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (item.isVideo) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayCircleFilled,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = Formatters.formatDuration(item.durationMillis),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val viewerId = activeVaultViewerPhotoId
        if (isUnlocked && viewerId != null) {
            PhotoViewerOverlay(
                photos = viewerPhotos,
                initialPhotoId = viewerId,
                onEditPhoto = {},
                onSharePhoto = { photo -> Formatters.sharePhoto(context, photo) },
                onMoveToVault = null,
                onRestoreFromVault = { photo ->
                    val target = vaultItems.firstOrNull { it.vaultUriString == photo.id }
                    if (target != null) {
                        onRestoreToGallery(listOf(target))
                        activeVaultViewerPhotoId = null
                    }
                },
                onDeletePhoto = { photo ->
                    val target = vaultItems.firstOrNull { it.vaultUriString == photo.id }
                    if (target != null) {
                        pendingDeleteConfirm = listOf(target)
                    }
                },
                onLoadDetails = onLoadDetails,
                onClose = { activeVaultViewerPhotoId = null }
            )
        }
    }

    if (pendingDeleteConfirm.isNotEmpty()) {
        val toDelete = pendingDeleteConfirm
        AlertDialog(
            onDismissRequest = { pendingDeleteConfirm = emptyList() },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text("Delete ${toDelete.size} private item(s) permanently?")
            },
            text = {
                Text("Private items deleted from Locked Folder cannot be recovered.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteConfirm = emptyList()
                        selectedIds = emptySet()
                        activeVaultViewerPhotoId = null
                        onDeleteForever(toDelete)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.recycle_bin_delete_forever))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteConfirm = emptyList() }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showPinSetupDialog) {
        VaultPinSetupDialog(
            hasExistingPin = hasCustomPin,
            canUseDeviceAuth = canUseDeviceAuth,
            onSavePin = { pin ->
                showPinSetupDialog = false
                onSetPin(pin)
            },
            onRemovePin = {
                showPinSetupDialog = false
                onRemovePin()
            },
            onDismiss = { showPinSetupDialog = false }
        )
    }
}

@Composable
private fun VaultLockGateScreen(
    itemCount: Int,
    canUseDeviceAuth: Boolean,
    hasCustomPin: Boolean,
    authError: String?,
    onLaunchDeviceAuth: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onCreatePin: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var pinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val needsInitialSetup = !canUseDeviceAuth && !hasCustomPin

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.padding(24.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (needsInitialSetup) stringResource(R.string.vault_set_pin_title) else stringResource(R.string.private_vault_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (needsInitialSetup) {
                        "Your device has no screen lock configured. Create a 4–8 digit PIN to protect your Locked Folder."
                    } else if (itemCount > 0) {
                        "$itemCount private item${if (itemCount == 1) "" else "s"} protected"
                    } else {
                        stringResource(R.string.private_vault_desc)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                val shownError = localError ?: authError
                if (!shownError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = shownError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                if (hasCustomPin || needsInitialSetup) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { next ->
                            if (next.length <= 8 && next.all { it.isDigit() }) {
                                pinInput = next
                                localError = null
                            }
                        },
                        label = { Text(if (needsInitialSetup) "New PIN (4–8 digits)" else "Enter Vault PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_pin_input")
                    )

                    if (needsInitialSetup) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = confirmPinInput,
                            onValueChange = { next ->
                                if (next.length <= 8 && next.all { it.isDigit() }) {
                                    confirmPinInput = next
                                    localError = null
                                }
                            },
                            label = { Text("Confirm PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            if (needsInitialSetup) {
                                when {
                                    pinInput.length < 4 -> localError = "PIN must be at least 4 digits"
                                    pinInput != confirmPinInput -> localError = "PINs do not match"
                                    else -> onCreatePin(pinInput)
                                }
                            } else {
                                if (pinInput.length < 4) {
                                    localError = "Enter your 4–8 digit PIN"
                                } else {
                                    onVerifyPin(pinInput)
                                }
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("vault_pin_submit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Password,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (needsInitialSetup) "Set PIN & Open" else stringResource(R.string.vault_unlock_pin))
                    }
                }

                if (canUseDeviceAuth) {
                    if (hasCustomPin) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onLaunchDeviceAuth,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("vault_biometric_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.vault_unlock_biometric))
                        }
                    } else {
                        Button(
                            onClick = onLaunchDeviceAuth,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("vault_biometric_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.vault_unlock_biometric))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultPinSetupDialog(
    hasExistingPin: Boolean,
    canUseDeviceAuth: Boolean,
    onSavePin: (String) -> Unit,
    onRemovePin: () -> Unit,
    onDismiss: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vault_set_pin_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (canUseDeviceAuth) {
                        "Set an optional 4–8 digit App PIN, or leave unset to rely solely on device biometrics / screen lock."
                    } else {
                        "Choose a 4–8 digit PIN to protect your Locked Folder."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
                    label = { Text("PIN (4–8 digits)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) confirm = it },
                    label = { Text("Confirm PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!error.isNullOrBlank()) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (hasExistingPin && canUseDeviceAuth) {
                    TextButton(onClick = onRemovePin) {
                        Text("Remove custom PIN (use device lock only)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        pin.length < 4 -> error = "PIN must be at least 4 digits"
                        pin != confirm -> error = "PINs do not match"
                        else -> onSavePin(pin)
                    }
                }
            ) {
                Text("Save PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
