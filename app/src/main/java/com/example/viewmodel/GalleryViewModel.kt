package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.database.ContentObserver
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiPhotoEditorService
import com.example.data.CameraFolderScanner
import com.example.data.ConnectedTreeRoot
import com.example.data.GalleryPreferences
import com.example.data.GalleryPreferencesRepository
import com.example.data.GalleryViewMode
import com.example.data.GooglePhotosBridge
import com.example.data.MainDestination
import com.example.data.MediaFilter
import com.example.data.PhotoExifDetails
import com.example.data.PhotoItem
import com.example.data.PhotoSource
import com.example.data.ScanProgress
import com.example.data.ScannedFolder
import com.example.data.SortOrder
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import com.example.logging.LoggerConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AiEditorUiState {
    data object Idle : AiEditorUiState
    data class Processing(val activeLabel: String) : AiEditorUiState
    data class Success(val editedBitmap: Bitmap, val summary: String? = null) : AiEditorUiState
    data class Error(val message: String) : AiEditorUiState
}

data class GalleryUiState(
    val destination: MainDestination = MainDestination.GALLERY,
    val viewMode: GalleryViewMode = GalleryViewMode.GRID_STANDARD,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val includeSubfolders: Boolean = true,
    val darkTheme: Boolean = false,
    val hdrViewingEnabled: Boolean = true,
    val loggerConfig: LoggerConfig = LoggerConfig(),
    val allPhotos: List<PhotoItem> = emptyList(),
    val visiblePhotos: List<PhotoItem> = emptyList(),
    val scannedFolders: List<ScannedFolder> = emptyList(),
    val connectedRoots: List<ConnectedTreeRoot> = emptyList(),
    val selectedFolderPath: String? = null,
    val mediaFilter: MediaFilter = MediaFilter.ALL,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isSelectionMode: Boolean = false,
    val selectedPhotoIds: Set<String> = emptySet(),
    val pendingMediaStoreDeleteUris: List<Uri> = emptyList(),
    val scanProgress: ScanProgress = ScanProgress(),
    val activeViewerPhotoId: String? = null,
    val inspectedExif: PhotoExifDetails? = null,
    val isLoadingExif: Boolean = false,
    val aiEditorPhoto: PhotoItem? = null,
    val aiEditorState: AiEditorUiState = AiEditorUiState.Idle,
    val aiEditHistory: List<Bitmap> = emptyList(),
    val aiLastInstruction: String = "",
    val aiIsSaving: Boolean = false,
    val statusBannerMessage: String? = null,
    val isGooglePhotosInstalled: Boolean = false
) {
    val hasDefaultCameraConnected: Boolean
        get() = connectedRoots.any { it.isDefaultCamera && it.isPermissionValid }

    val cameraSubfoldersCount: Int
        get() = scannedFolders.count { it.isSubfolderOfCamera }

    val totalSizeBytes: Long
        get() = allPhotos.sumOf { it.sizeBytes }

    val videoCount: Int
        get() = allPhotos.count { it.isVideo }

    val photoOnlyCount: Int
        get() = allPhotos.count { !it.isVideo }

    val googlePhotosCount: Int
        get() = allPhotos.count { it.source == PhotoSource.GOOGLE_PHOTOS }

    val selectedPhotos: List<PhotoItem>
        get() = visiblePhotos.filter { it.id in selectedPhotoIds }
}

private data class InternalState(
    val destination: MainDestination = MainDestination.GALLERY,
    val allPhotos: List<PhotoItem> = emptyList(),
    val scannedFolders: List<ScannedFolder> = emptyList(),
    val connectedRoots: List<ConnectedTreeRoot> = emptyList(),
    val selectedFolderPath: String? = null,
    val mediaFilter: MediaFilter = MediaFilter.ALL,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isSelectionMode: Boolean = false,
    val selectedPhotoIds: Set<String> = emptySet(),
    val pendingMediaStoreDeleteUris: List<Uri> = emptyList(),
    val scanProgress: ScanProgress = ScanProgress(),
    val activeViewerPhotoId: String? = null,
    val inspectedExif: PhotoExifDetails? = null,
    val isLoadingExif: Boolean = false,
    val aiEditorPhoto: PhotoItem? = null,
    val aiEditorState: AiEditorUiState = AiEditorUiState.Idle,
    val aiEditHistory: List<Bitmap> = emptyList(),
    val aiLastInstruction: String = "",
    val aiIsSaving: Boolean = false,
    val statusBannerMessage: String? = null,
    val isGooglePhotosInstalled: Boolean = false
)

class GalleryViewModel(
    application: Application,
    private val preferencesRepository: GalleryPreferencesRepository,
    private val scanner: CameraFolderScanner,
    private val aiPhotoEditorService: AiPhotoEditorService
) : AndroidViewModel(application) {

    private val internalState = MutableStateFlow(InternalState())
    private var latestPreferences = GalleryPreferences()
    private var scanJob: Job? = null
    private var exifJob: Job? = null
    private var timestampJob: Job? = null
    private var aiEditJob: Job? = null
    private var pendingCaptureUri: Uri? = null
    private var pendingVideoCaptureUri: Uri? = null
    private var pendingOpenViewerUri: String? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val debouncedMediaRescan = Runnable { triggerRescan() }

    private val mediaObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            mainHandler.removeCallbacks(debouncedMediaRescan)
            mainHandler.postDelayed(debouncedMediaRescan, 450L)
        }
    }

    val uiState: StateFlow<GalleryUiState> = combine(
        preferencesRepository.preferencesFlow,
        internalState
    ) { prefs, state ->
        val filtered = filterAndSortPhotos(
            photos = state.allPhotos,
            selectedFolder = state.selectedFolderPath,
            mediaFilter = state.mediaFilter,
            searchQuery = state.searchQuery,
            sortOrder = prefs.sortOrder
        )
        val visibleIds = filtered.mapTo(HashSet()) { it.id }
        val activeSelectedIds = state.selectedPhotoIds.filterTo(HashSet()) { it in visibleIds }

        GalleryUiState(
            destination = state.destination,
            viewMode = prefs.viewMode,
            sortOrder = prefs.sortOrder,
            includeSubfolders = prefs.includeSubfolders,
            darkTheme = prefs.darkTheme,
            hdrViewingEnabled = prefs.hdrViewingEnabled,
            loggerConfig = prefs.loggerConfig,
            allPhotos = state.allPhotos,
            visiblePhotos = filtered,
            scannedFolders = state.scannedFolders,
            connectedRoots = state.connectedRoots,
            selectedFolderPath = state.selectedFolderPath,
            mediaFilter = state.mediaFilter,
            searchQuery = state.searchQuery,
            isSearchActive = state.isSearchActive,
            isSelectionMode = state.isSelectionMode,
            selectedPhotoIds = activeSelectedIds,
            pendingMediaStoreDeleteUris = state.pendingMediaStoreDeleteUris,
            scanProgress = state.scanProgress,
            activeViewerPhotoId = state.activeViewerPhotoId,
            inspectedExif = state.inspectedExif,
            isLoadingExif = state.isLoadingExif,
            aiEditorPhoto = state.aiEditorPhoto,
            aiEditorState = state.aiEditorState,
            aiEditHistory = state.aiEditHistory,
            aiLastInstruction = state.aiLastInstruction,
            aiIsSaving = state.aiIsSaving,
            statusBannerMessage = state.statusBannerMessage,
            isGooglePhotosInstalled = state.isGooglePhotosInstalled
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = GalleryUiState()
    )

    init {
        refreshGooglePhotosAvailability()

        runCatching {
            application.contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaObserver
            )
            application.contentResolver.registerContentObserver(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                true,
                mediaObserver
            )
        }

        viewModelScope.launch {
            preferencesRepository.preferencesFlow
                .distinctUntilChanged { old, new -> old.loggerConfig == new.loggerConfig }
                .collect { prefs ->
                    AppLogger.updateConfig(prefs.loggerConfig)
                }
        }

        viewModelScope.launch {
            preferencesRepository.preferencesFlow
                .distinctUntilChanged { old, new ->
                    old.includeSubfolders == new.includeSubfolders &&
                        old.connectedTreeUris == new.connectedTreeUris &&
                        old.importedPhotoUris == new.importedPhotoUris &&
                        old.googlePhotosUris == new.googlePhotosUris
                }
                .collect { prefs ->
                    latestPreferences = prefs
                    triggerRescan(prefs)
                }
        }
    }

    fun refreshGooglePhotosAvailability() {
        val installed = GooglePhotosBridge.isGooglePhotosInstalled(getApplication())
        internalState.update { state ->
            if (state.isGooglePhotosInstalled == installed) state else state.copy(isGooglePhotosInstalled = installed)
        }
    }

    override fun onCleared() {
        super.onCleared()
        mainHandler.removeCallbacks(debouncedMediaRescan)
        runCatching {
            getApplication<Application>().contentResolver.unregisterContentObserver(mediaObserver)
        }
    }

    fun selectDestination(destination: MainDestination) {
        AppLogger.d(AppLogCategory.NAVIGATION, "GalleryVM", "Switched tab to ${destination.name}")
        internalState.update {
            it.copy(
                destination = destination,
                isSelectionMode = if (destination != MainDestination.GALLERY) false else it.isSelectionMode,
                selectedPhotoIds = if (destination != MainDestination.GALLERY) emptySet() else it.selectedPhotoIds
            )
        }
    }

    fun setViewMode(mode: GalleryViewMode) {
        viewModelScope.launch {
            preferencesRepository.setViewMode(mode)
        }
    }

    fun setSortOrder(order: SortOrder) {
        AppLogger.i(AppLogCategory.UI, "GalleryVM", "Sort order changed to ${order.name}")
        viewModelScope.launch {
            preferencesRepository.setSortOrder(order)
            if (order.usesOriginalTimestamp) {
                hydrateOriginalTimestamps(internalState.value.allPhotos)
            }
        }
    }

    fun toggleIncludeSubfolders(include: Boolean) {
        AppLogger.i(AppLogCategory.SCANNER, "GalleryVM", "Include subfolders set to $include")
        viewModelScope.launch {
            preferencesRepository.setIncludeSubfolders(include)
        }
    }

    fun toggleDarkTheme() {
        val next = !uiState.value.darkTheme
        AppLogger.d(AppLogCategory.UI, "GalleryVM", "Dark theme set to $next")
        viewModelScope.launch {
            preferencesRepository.setDarkTheme(next)
        }
    }

    fun toggleHdrViewing() {
        val next = !uiState.value.hdrViewingEnabled
        AppLogger.i(AppLogCategory.MEDIA, "GalleryVM", "Ultra HDR viewing set to $next")
        viewModelScope.launch {
            preferencesRepository.setHdrViewingEnabled(next)
        }
    }

    fun updateLoggerConfig(config: LoggerConfig) {
        AppLogger.updateConfig(config)
        viewModelScope.launch {
            preferencesRepository.setLoggerConfig(config)
        }
    }

    fun clearAppLogs() {
        AppLogger.clearLogs()
    }

    fun emitDiagnosticTestLog() {
        val state = uiState.value
        AppLogger.i(
            AppLogCategory.APP,
            "Diagnostics",
            "Test log recorded: media=${state.allPhotos.size} (${state.photoOnlyCount} photos, ${state.videoCount} videos), folders=${state.scannedFolders.size}, hdr=${state.hdrViewingEnabled}"
        )
    }

    fun selectFolder(folderPath: String?, switchToGallery: Boolean = false) {
        AppLogger.d(
            AppLogCategory.NAVIGATION,
            "GalleryVM",
            "Selected folder=${folderPath ?: "ALL"} (switchToGallery=$switchToGallery)"
        )
        internalState.update { state ->
            state.copy(
                selectedFolderPath = folderPath,
                destination = if (switchToGallery) MainDestination.GALLERY else state.destination,
                isSelectionMode = false,
                selectedPhotoIds = emptySet()
            )
        }
    }

    fun setMediaFilter(filter: MediaFilter) {
        internalState.update { state ->
            state.copy(
                mediaFilter = filter,
                isSelectionMode = false,
                selectedPhotoIds = emptySet()
            )
        }
    }

    fun setSearchActive(active: Boolean) {
        internalState.update {
            it.copy(
                isSearchActive = active,
                searchQuery = if (!active) "" else it.searchQuery
            )
        }
    }

    fun updateSearchQuery(query: String) {
        internalState.update { it.copy(searchQuery = query) }
    }

    fun enterSelectionMode(initialPhotoId: String? = null) {
        internalState.update { state ->
            state.copy(
                isSelectionMode = true,
                selectedPhotoIds = if (initialPhotoId != null) {
                    state.selectedPhotoIds + initialPhotoId
                } else {
                    state.selectedPhotoIds
                }
            )
        }
    }

    fun togglePhotoSelection(photoId: String) {
        internalState.update { state ->
            val updated = if (photoId in state.selectedPhotoIds) {
                state.selectedPhotoIds - photoId
            } else {
                state.selectedPhotoIds + photoId
            }
            state.copy(
                isSelectionMode = updated.isNotEmpty() || state.isSelectionMode,
                selectedPhotoIds = updated
            )
        }
    }

    fun toggleSelectAllVisible() {
        val visibleIds = uiState.value.visiblePhotos.mapTo(LinkedHashSet()) { it.id }
        internalState.update { state ->
            val allSelected = visibleIds.isNotEmpty() && visibleIds.all { it in state.selectedPhotoIds }
            state.copy(
                isSelectionMode = true,
                selectedPhotoIds = if (allSelected) emptySet() else visibleIds
            )
        }
    }

    fun clearSelection() {
        internalState.update {
            it.copy(
                isSelectionMode = false,
                selectedPhotoIds = emptySet()
            )
        }
    }

    fun deletePhotos(photos: List<PhotoItem>) {
        if (photos.isEmpty()) return
        viewModelScope.launch {
            val outcome = scanner.deletePhotos(photos)

            if (outcome.removedImportedUris.isNotEmpty()) {
                preferencesRepository.removeImportedPhotoUris(outcome.removedImportedUris)
            }
            if (outcome.removedGooglePhotosUris.isNotEmpty()) {
                preferencesRepository.removeGooglePhotosUris(outcome.removedGooglePhotosUris)
            }

            if (outcome.deletedIds.isNotEmpty()) {
                internalState.update { state ->
                    val remaining = state.allPhotos.filterNot { it.id in outcome.deletedIds }
                    val remainingSelected = state.selectedPhotoIds - outcome.deletedIds
                    val updatedViewerId = if (state.activeViewerPhotoId in outcome.deletedIds) {
                        val currentVisible = uiState.value.visiblePhotos
                        val oldIdx = currentVisible.indexOfFirst { it.id == state.activeViewerPhotoId }
                        val nextVisible = currentVisible.filterNot { it.id in outcome.deletedIds }
                        nextVisible.getOrNull(oldIdx.coerceAtMost(nextVisible.lastIndex))?.id
                    } else {
                        state.activeViewerPhotoId
                    }

                    state.copy(
                        allPhotos = remaining,
                        selectedPhotoIds = remainingSelected,
                        isSelectionMode = remainingSelected.isNotEmpty(),
                        activeViewerPhotoId = updatedViewerId,
                        inspectedExif = if (state.inspectedExif?.photoId in outcome.deletedIds) null else state.inspectedExif
                    )
                }
                triggerRescan()
            }

            if (outcome.requiresMediaStoreConsentUris.isNotEmpty()) {
                internalState.update {
                    it.copy(pendingMediaStoreDeleteUris = outcome.requiresMediaStoreConsentUris)
                }
            } else {
                val deletedCount = outcome.deletedIds.size
                val message = when {
                    deletedCount > 0 && outcome.failedCount > 0 ->
                        "Deleted $deletedCount item${if (deletedCount == 1) "" else "s"}; ${outcome.failedCount} could not be deleted"
                    deletedCount > 0 ->
                        "Deleted $deletedCount item${if (deletedCount == 1) "" else "s"}"
                    outcome.failedCount > 0 ->
                        "Unable to delete. Reconnect folder with write permission in Scanner."
                    else -> null
                }
                if (message != null) {
                    internalState.update { it.copy(statusBannerMessage = message) }
                }
            }
        }
    }

    fun onMediaStoreDeleteConsentResult(approved: Boolean) {
        val pendingCount = internalState.value.pendingMediaStoreDeleteUris.size
        internalState.update {
            it.copy(
                pendingMediaStoreDeleteUris = emptyList(),
                isSelectionMode = if (approved) false else it.isSelectionMode,
                selectedPhotoIds = if (approved) emptySet() else it.selectedPhotoIds,
                statusBannerMessage = if (approved && pendingCount > 0) {
                    "Deleted $pendingCount item${if (pendingCount == 1) "" else "s"}"
                } else {
                    it.statusBannerMessage
                }
            )
        }
        if (approved) {
            triggerRescan()
        }
    }

    fun openPhotoViewer(photoId: String) {
        AppLogger.d(AppLogCategory.NAVIGATION, "GalleryVM", "Opened full-screen viewer for $photoId")
        internalState.update {
            it.copy(
                activeViewerPhotoId = photoId,
                inspectedExif = null,
                isLoadingExif = false
            )
        }
    }

    fun closePhotoViewer() {
        AppLogger.d(AppLogCategory.NAVIGATION, "GalleryVM", "Closed full-screen viewer")
        exifJob?.cancel()
        aiEditJob?.cancel()
        internalState.update {
            it.copy(
                activeViewerPhotoId = null,
                inspectedExif = null,
                isLoadingExif = false,
                aiEditorPhoto = null,
                aiEditorState = AiEditorUiState.Idle,
                aiEditHistory = emptyList(),
                aiLastInstruction = "",
                aiIsSaving = false
            )
        }
    }

    fun openAiPhotoEditor(photo: PhotoItem) {
        if (photo.isVideo) return
        AppLogger.i(AppLogCategory.AI_EDITOR, "GalleryVM", "Opened AI Photo Editor for ${photo.displayName}")
        aiEditJob?.cancel()
        internalState.update {
            it.copy(
                aiEditorPhoto = photo,
                aiEditorState = AiEditorUiState.Idle,
                aiEditHistory = emptyList(),
                aiLastInstruction = "",
                aiIsSaving = false
            )
        }
    }

    fun closeAiPhotoEditor() {
        aiEditJob?.cancel()
        internalState.update {
            it.copy(
                aiEditorPhoto = null,
                aiEditorState = AiEditorUiState.Idle,
                aiEditHistory = emptyList(),
                aiLastInstruction = "",
                aiIsSaving = false
            )
        }
    }

    fun applyAiPhotoEdit(instruction: String, label: String? = null) {
        val targetPhoto = internalState.value.aiEditorPhoto ?: return
        val trimmed = instruction.trim()
        if (trimmed.isEmpty()) return

        val baseBitmap = internalState.value.aiEditHistory.lastOrNull()
        aiEditJob?.cancel()
        aiEditJob = viewModelScope.launch {
            internalState.update {
                it.copy(
                    aiEditorState = AiEditorUiState.Processing(label ?: "Custom AI edit"),
                    aiLastInstruction = trimmed
                )
            }
            try {
                val result = aiPhotoEditorService.editPhoto(
                    sourceUri = targetPhoto.uri,
                    baseBitmapOverride = baseBitmap,
                    instruction = trimmed
                )
                internalState.update { state ->
                    val updatedHistory = (state.aiEditHistory + result.editedBitmap).takeLast(5)
                    state.copy(
                        aiEditorState = AiEditorUiState.Success(
                            editedBitmap = result.editedBitmap,
                            summary = result.summary
                        ),
                        aiEditHistory = updatedHistory
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                internalState.update { state ->
                    state.copy(
                        aiEditorState = AiEditorUiState.Error(
                            e.message?.takeIf { it.isNotBlank() }
                                ?: "AI photo editing failed. Please try again."
                        )
                    )
                }
            }
        }
    }

    fun cancelAiPhotoEdit() {
        aiEditJob?.cancel()
        internalState.update { state ->
            val previous = state.aiEditHistory.lastOrNull()
            state.copy(
                aiEditorState = if (previous != null) {
                    AiEditorUiState.Success(previous)
                } else {
                    AiEditorUiState.Idle
                }
            )
        }
    }

    fun undoAiPhotoEdit() {
        aiEditJob?.cancel()
        internalState.update { state ->
            val trimmed = state.aiEditHistory.dropLast(1)
            val prev = trimmed.lastOrNull()
            state.copy(
                aiEditHistory = trimmed,
                aiEditorState = if (prev != null) {
                    AiEditorUiState.Success(prev)
                } else {
                    AiEditorUiState.Idle
                }
            )
        }
    }

    fun resetAiPhotoEdit() {
        aiEditJob?.cancel()
        internalState.update { state ->
            state.copy(
                aiEditHistory = emptyList(),
                aiEditorState = AiEditorUiState.Idle
            )
        }
    }

    fun saveAiEditedPhoto() {
        val currentState = internalState.value
        val sourcePhoto = currentState.aiEditorPhoto ?: return
        val bitmapToSave = currentState.aiEditHistory.lastOrNull() ?: return
        if (currentState.aiIsSaving) return

        viewModelScope.launch {
            internalState.update { it.copy(aiIsSaving = true) }
            val savedUri = scanner.saveEditedPhoto(bitmapToSave, sourcePhoto.displayName)
            if (savedUri != null) {
                AppLogger.i(AppLogCategory.AI_EDITOR, "GalleryVM", "Saved AI edited copy for ${sourcePhoto.displayName} -> $savedUri")
                internalState.update {
                    it.copy(
                        aiIsSaving = false,
                        aiEditorPhoto = null,
                        aiEditorState = AiEditorUiState.Idle,
                        aiEditHistory = emptyList(),
                        aiLastInstruction = "",
                        statusBannerMessage = "Saved AI edited copy to DCIM/Camera"
                    )
                }
                triggerRescan()
            } else {
                internalState.update {
                    it.copy(
                        aiIsSaving = false,
                        aiEditorState = AiEditorUiState.Error("Could not save edited photo to DCIM/Camera.")
                    )
                }
            }
        }
    }

    fun loadExifForPhoto(photo: PhotoItem) {
        if (internalState.value.inspectedExif?.photoId == photo.id && !internalState.value.isLoadingExif) {
            return
        }
        exifJob?.cancel()
        exifJob = viewModelScope.launch {
            internalState.update { it.copy(isLoadingExif = true, inspectedExif = null) }
            val exif = scanner.readExifDetails(photo)
            internalState.update { it.copy(isLoadingExif = false, inspectedExif = exif) }
        }
    }

    fun dismissBanner() {
        internalState.update { it.copy(statusBannerMessage = null) }
    }

    fun onTreeFolderGranted(treeUri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        val grantedReadWrite = runCatching {
            resolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            true
        }.getOrDefault(false)

        if (!grantedReadWrite) {
            runCatching {
                resolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        val decoded = CameraFolderScanner.decodeTreePath(treeUri)
        viewModelScope.launch {
            preferencesRepository.addConnectedTreeUri(treeUri.toString())
            internalState.update {
                it.copy(statusBannerMessage = "Connected $decoded for folder scanning")
            }
        }
    }

    fun disconnectTreeFolder(uriString: String) {
        val resolver = getApplication<Application>().contentResolver
        runCatching {
            resolver.releasePersistableUriPermission(
                Uri.parse(uriString),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        viewModelScope.launch {
            preferencesRepository.removeConnectedTreeUri(uriString)
            internalState.update {
                it.copy(
                    selectedFolderPath = null,
                    isSelectionMode = false,
                    selectedPhotoIds = emptySet(),
                    statusBannerMessage = "Disconnected folder source"
                )
            }
        }
    }

    fun onPhotosImported(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val cloudPersisted = mutableListOf<String>()
            val regularPersisted = mutableListOf<String>()

            withContext(Dispatchers.IO) {
                for (uri in uris) {
                    if (GooglePhotosBridge.isGooglePhotosCloudUri(uri)) {
                        GooglePhotosBridge.persistOrMaterializeUri(app, uri)?.let { cloudPersisted.add(it) }
                    } else {
                        val persistedDirectly = runCatching {
                            app.contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                            true
                        }.getOrDefault(false)
                        if (persistedDirectly) {
                            regularPersisted.add(uri.toString())
                        } else {
                            GooglePhotosBridge.persistOrMaterializeUri(app, uri)?.let { regularPersisted.add(it) }
                        }
                    }
                }
            }

            if (cloudPersisted.isNotEmpty()) {
                preferencesRepository.addGooglePhotosUris(cloudPersisted)
                AppLogger.i(
                    AppLogCategory.GOOGLE_PHOTOS,
                    "GalleryVM",
                    "Imported ${cloudPersisted.size} cloud photo/video item(s) via Photo Picker"
                )
            }
            if (regularPersisted.isNotEmpty()) {
                preferencesRepository.addImportedPhotoUris(regularPersisted)
            }

            val totalImported = cloudPersisted.size + regularPersisted.size
            if (totalImported > 0) {
                internalState.update {
                    it.copy(
                        statusBannerMessage = if (cloudPersisted.isNotEmpty() && regularPersisted.isEmpty()) {
                            "Added $totalImported item${if (totalImported == 1) "" else "s"} from Google Photos"
                        } else {
                            "Imported $totalImported item${if (totalImported == 1) "" else "s"}"
                        }
                    )
                }
            }
        }
    }

    fun importFromGooglePhotos(uris: List<Uri>, openFirstInViewer: Boolean = false) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            val persisted = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    GooglePhotosBridge.persistOrMaterializeUri(app, uri)
                }.distinct()
            }

            if (persisted.isEmpty()) {
                AppLogger.w(
                    AppLogCategory.GOOGLE_PHOTOS,
                    "GalleryVM",
                    "Could not import ${uris.size} item(s) from Google Photos"
                )
                internalState.update {
                    it.copy(statusBannerMessage = "Could not access selected Google Photos media")
                }
                return@launch
            }

            AppLogger.i(
                AppLogCategory.GOOGLE_PHOTOS,
                "GalleryVM",
                "Imported ${persisted.size} item(s) into Google Photos collection (openViewer=$openFirstInViewer)"
            )

            val firstId = persisted.first()
            val alreadyInMemory = internalState.value.allPhotos.any { it.id == firstId }
            if (openFirstInViewer) {
                if (alreadyInMemory) {
                    internalState.update { state ->
                        state.copy(
                            destination = MainDestination.GALLERY,
                            selectedFolderPath = null,
                            mediaFilter = MediaFilter.ALL,
                            isSearchActive = false,
                            searchQuery = "",
                            activeViewerPhotoId = firstId,
                            inspectedExif = null,
                            isLoadingExif = false
                        )
                    }
                } else {
                    pendingOpenViewerUri = firstId
                }
            }

            val existingPrefs = latestPreferences.googlePhotosUris
            preferencesRepository.addGooglePhotosUris(persisted)

            if (!openFirstInViewer || persisted.size > 1) {
                internalState.update {
                    it.copy(
                        statusBannerMessage = "Imported ${persisted.size} item${if (persisted.size == 1) "" else "s"} from Google Photos"
                    )
                }
            }

            // Force rescan if all URIs were already persisted previously so viewer/banner still reflects fresh state
            if (persisted.all { it in existingPrefs } && !alreadyInMemory) {
                triggerRescan()
            }
        }
    }

    fun handleIncomingExternalIntent(intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_SEND &&
            action != Intent.ACTION_SEND_MULTIPLE &&
            action != Intent.ACTION_VIEW
        ) {
            return
        }

        val uris = GooglePhotosBridge.extractUrisFromIntent(intent)
        if (uris.isEmpty()) return

        AppLogger.i(
            AppLogCategory.GOOGLE_PHOTOS,
            "GalleryVM",
            "Handling incoming intent ($action) with ${uris.size} media URI(s)"
        )
        importFromGooglePhotos(
            uris = uris,
            openFirstInViewer = (action == Intent.ACTION_VIEW || uris.size == 1)
        )
    }

    fun openPhotoInGooglePhotos(photo: PhotoItem) {
        val opened = GooglePhotosBridge.openInGooglePhotos(getApplication(), photo)
        if (!opened) {
            internalState.update {
                it.copy(statusBannerMessage = "Google Photos is unavailable to open this item")
            }
        }
    }

    fun prepareCameraCaptureUri(): Uri? {
        val uri = scanner.createCameraCaptureUri()
        pendingCaptureUri = uri
        return uri
    }

    fun onCameraCaptureFinished(success: Boolean) {
        val uri = pendingCaptureUri
        pendingCaptureUri = null
        if (success) {
            internalState.update {
                it.copy(statusBannerMessage = "Saved new photo to DCIM/Camera")
            }
            triggerRescan()
        } else if (uri != null) {
            scanner.deletePendingUriIfEmpty(uri)
        }
    }

    fun prepareVideoCaptureUri(): Uri? {
        val uri = scanner.createVideoCaptureUri()
        pendingVideoCaptureUri = uri
        return uri
    }

    fun onVideoCaptureFinished(success: Boolean) {
        val uri = pendingVideoCaptureUri
        pendingVideoCaptureUri = null
        if (success) {
            internalState.update {
                it.copy(statusBannerMessage = "Saved new video to DCIM/Camera")
            }
            triggerRescan()
        } else if (uri != null) {
            scanner.deletePendingUriIfEmpty(uri)
        }
    }

    fun triggerRescan(overridePrefs: GalleryPreferences? = null) {
        val prefs = overridePrefs ?: latestPreferences
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            AppLogger.i(
                AppLogCategory.SCANNER,
                "GalleryVM",
                "Starting scan (roots=${prefs.connectedTreeUris.size}, imported=${prefs.importedPhotoUris.size}, googlePhotos=${prefs.googlePhotosUris.size}, subfolders=${prefs.includeSubfolders})"
            )
            internalState.update { state ->
                state.copy(
                    scanProgress = state.scanProgress.copy(
                        isScanning = true,
                        currentFolder = CameraFolderScanner.DEFAULT_CAMERA_RELATIVE_PATH,
                        foldersScanned = 0,
                        photosFound = 0
                    )
                )
            }

            val result = scanner.scanAll(
                connectedTreeUris = prefs.connectedTreeUris,
                importedPhotoUris = prefs.importedPhotoUris,
                googlePhotosUris = prefs.googlePhotosUris,
                includeSubfolders = prefs.includeSubfolders,
                onProgress = { folder, foldersScanned, photosFound ->
                    internalState.update { state ->
                        state.copy(
                            scanProgress = state.scanProgress.copy(
                                isScanning = true,
                                currentFolder = folder,
                                foldersScanned = foldersScanned,
                                photosFound = photosFound
                            )
                        )
                    }
                }
            )

            AppLogger.i(
                AppLogCategory.SCANNER,
                "GalleryVM",
                "Scan completed in ${result.durationMs}ms: found ${result.photos.size} items across ${result.folders.size} folders"
            )

            val openTargetId = pendingOpenViewerUri?.takeIf { targetId ->
                result.photos.any { it.id == targetId }
            }
            if (openTargetId != null) {
                pendingOpenViewerUri = null
            }

            internalState.update { state ->
                val validSelectedFolder = if (openTargetId != null) {
                    null
                } else {
                    state.selectedFolderPath?.takeIf { selected ->
                        result.folders.any { it.path == selected }
                    }
                }
                state.copy(
                    destination = if (openTargetId != null) MainDestination.GALLERY else state.destination,
                    allPhotos = result.photos,
                    scannedFolders = result.folders,
                    connectedRoots = result.roots,
                    selectedFolderPath = validSelectedFolder,
                    mediaFilter = if (openTargetId != null) MediaFilter.ALL else state.mediaFilter,
                    isSearchActive = if (openTargetId != null) false else state.isSearchActive,
                    searchQuery = if (openTargetId != null) "" else state.searchQuery,
                    activeViewerPhotoId = openTargetId ?: state.activeViewerPhotoId,
                    inspectedExif = if (openTargetId != null) null else state.inspectedExif,
                    isLoadingExif = if (openTargetId != null) false else state.isLoadingExif,
                    scanProgress = ScanProgress(
                        isScanning = false,
                        currentFolder = "",
                        foldersScanned = result.foldersScannedCount,
                        photosFound = result.photos.size,
                        lastScanTimestampMillis = System.currentTimeMillis(),
                        lastScanDurationMs = result.durationMs
                    )
                )
            }

            hydrateOriginalTimestamps(result.photos)
        }
    }

    private fun hydrateOriginalTimestamps(photos: List<PhotoItem>) {
        val needsHydration = photos.any {
            it.dateTakenMillis == null || it.dateTakenMillis <= 0L || (it.isVideo && it.durationMillis <= 0L)
        }
        if (!needsHydration) return
        timestampJob?.cancel()
        timestampJob = viewModelScope.launch {
            val resolvedMap = scanner.resolveMediaMetadata(photos)
            if (resolvedMap.isEmpty()) return@launch
            internalState.update { state ->
                val updatedPhotos = state.allPhotos.map { item ->
                    val meta = resolvedMap[item.id]
                    if (meta != null) {
                        item.copy(
                            dateTakenMillis = meta.dateTakenMillis?.takeIf { it > 0L } ?: item.dateTakenMillis,
                            durationMillis = meta.durationMillis?.takeIf { it > 0L } ?: item.durationMillis,
                            width = if (item.width <= 0 && meta.width > 0) meta.width else item.width,
                            height = if (item.height <= 0 && meta.height > 0) meta.height else item.height
                        )
                    } else {
                        item
                    }
                }
                state.copy(allPhotos = updatedPhotos)
            }
        }
    }

    private fun filterAndSortPhotos(
        photos: List<PhotoItem>,
        selectedFolder: String?,
        mediaFilter: MediaFilter,
        searchQuery: String,
        sortOrder: SortOrder
    ): List<PhotoItem> {
        val query = searchQuery.trim().lowercase()
        val filtered = photos.filter { photo ->
            val matchesFolder = selectedFolder == null || photo.folderPath == selectedFolder
            val matchesType = when (mediaFilter) {
                MediaFilter.ALL -> true
                MediaFilter.PHOTOS -> !photo.isVideo
                MediaFilter.VIDEOS -> photo.isVideo
            }
            val matchesQuery = query.isEmpty() ||
                photo.displayName.lowercase().contains(query) ||
                photo.folderPath.lowercase().contains(query) ||
                (photo.isVideo && "video".contains(query))
            matchesFolder && matchesType && matchesQuery
        }

        return when (sortOrder) {
            SortOrder.DATE_TAKEN_NEWEST -> filtered.sortedByDescending { it.effectiveOriginalTimestampMillis }
            SortOrder.DATE_TAKEN_OLDEST -> filtered.sortedBy { it.effectiveOriginalTimestampMillis }
            SortOrder.NEWEST -> filtered.sortedByDescending { it.dateModifiedMillis }
            SortOrder.OLDEST -> filtered.sortedBy { it.dateModifiedMillis }
            SortOrder.NAME_ASC -> filtered.sortedBy { it.displayName.lowercase() }
            SortOrder.NAME_DESC -> filtered.sortedByDescending { it.displayName.lowercase() }
            SortOrder.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            SortOrder.SIZE_ASC -> filtered.sortedBy { it.sizeBytes }
        }
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val prefsRepo = GalleryPreferencesRepository(application)
            val scanner = CameraFolderScanner(application)
            val aiEditorService = AiPhotoEditorService(application)
            return GalleryViewModel(application, prefsRepo, scanner, aiEditorService) as T
        }
    }
}
