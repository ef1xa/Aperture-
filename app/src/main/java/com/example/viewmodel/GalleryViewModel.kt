package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CameraFolderScanner
import com.example.data.ConnectedTreeRoot
import com.example.data.DuplicateGroup
import com.example.data.DuplicatePhotoDetector
import com.example.data.ExportedGooglePhotoRecord
import com.example.data.GalleryPreferences
import com.example.data.GalleryPreferencesRepository
import com.example.data.GalleryViewMode
import com.example.data.GooglePhotosBridge
import com.example.data.GooglePhotosExportAnalysis
import com.example.data.GooglePhotosExportCandidate
import com.example.data.GooglePhotosSyncSummary
import com.example.data.ImportDuplicateAnalysis
import com.example.data.ImportDuplicatePolicy
import com.example.data.MainDestination
import com.example.data.MediaFilter
import com.example.data.PendingTrashConsent
import com.example.data.PhotoExifDetails
import com.example.data.PhotoItem
import com.example.data.PhotoSource
import com.example.data.RecycleBinManager
import com.example.data.ScanProgress
import com.example.data.ScannedFolder
import com.example.data.SortOrder
import com.example.data.TrashedMediaItem
import com.example.editor.OfflinePhotoEditorEngine
import com.example.editor.PhotoEditRecipe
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

data class GalleryUiState(
    val destination: MainDestination = MainDestination.GALLERY,
    val viewMode: GalleryViewMode = GalleryViewMode.GRID_STANDARD,
    val gridColumns: Int = 0,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val includeSubfolders: Boolean = true,
    val smartQualityFilter: Boolean = true,
    val darkTheme: Boolean = false,
    val hdrViewingEnabled: Boolean = true,
    val keepHigherQualityOnGooglePhotos: Boolean = true,
    val skipDuplicatesOnGooglePhotos: Boolean = true,
    val autoSyncGooglePhotosCheck: Boolean = true,
    val loggerConfig: LoggerConfig = LoggerConfig(),
    val allPhotos: List<PhotoItem> = emptyList(),
    val visiblePhotos: List<PhotoItem> = emptyList(),
    val scannedFolders: List<ScannedFolder> = emptyList(),
    val connectedRoots: List<ConnectedTreeRoot> = emptyList(),
    val filteredLowQualityCount: Int = 0,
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
    val editingPhoto: PhotoItem? = null,
    val isSavingEditedPhoto: Boolean = false,
    val editorErrorMessage: String? = null,
    val statusBannerMessage: String? = null,
    val isGooglePhotosInstalled: Boolean = false,
    val trashedItems: List<TrashedMediaItem> = emptyList(),
    val isTrashActionRunning: Boolean = false,
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val isScanningDuplicates: Boolean = false,
    val hasScannedDuplicates: Boolean = false,
    val isCleaningDuplicates: Boolean = false,
    val pendingExportAnalysis: GooglePhotosExportAnalysis? = null,
    val isAnalyzingExport: Boolean = false,
    val pendingImportAnalysis: ImportDuplicateAnalysis? = null,
    val isAnalyzingImport: Boolean = false,
    val googlePhotosSyncSummary: GooglePhotosSyncSummary = GooglePhotosSyncSummary()
) {
    val hasPhoneStorageConnected: Boolean
        get() = connectedRoots.any {
            it.displayPath == CameraFolderScanner.PHONE_STORAGE_DISPLAY_NAME && it.isPermissionValid
        }

    val hasDefaultCameraConnected: Boolean
        get() = connectedRoots.any {
            (it.isDefaultCamera || it.displayPath == CameraFolderScanner.PHONE_STORAGE_DISPLAY_NAME) &&
                it.isPermissionValid
        }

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

    val trashedCount: Int
        get() = trashedItems.size

    val trashedSizeBytes: Long
        get() = trashedItems.sumOf { it.sizeBytes }

    val duplicateExtraCount: Int
        get() = duplicateGroups.sumOf { (it.items.size - 1).coerceAtLeast(0) }

    val duplicateReclaimableBytes: Long
        get() = duplicateGroups.sumOf { it.reclaimableBytes }
}

private data class InternalState(
    val destination: MainDestination = MainDestination.GALLERY,
    val allPhotos: List<PhotoItem> = emptyList(),
    val scannedFolders: List<ScannedFolder> = emptyList(),
    val connectedRoots: List<ConnectedTreeRoot> = emptyList(),
    val filteredLowQualityCount: Int = 0,
    val selectedFolderPath: String? = null,
    val mediaFilter: MediaFilter = MediaFilter.ALL,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val isSelectionMode: Boolean = false,
    val selectedPhotoIds: Set<String> = emptySet(),
    val pendingMediaStoreDeleteUris: List<Uri> = emptyList(),
    val pendingMediaStoreTrashConsents: List<PendingTrashConsent> = emptyList(),
    val scanProgress: ScanProgress = ScanProgress(),
    val activeViewerPhotoId: String? = null,
    val inspectedExif: PhotoExifDetails? = null,
    val isLoadingExif: Boolean = false,
    val editingPhoto: PhotoItem? = null,
    val isSavingEditedPhoto: Boolean = false,
    val editorErrorMessage: String? = null,
    val statusBannerMessage: String? = null,
    val isGooglePhotosInstalled: Boolean = false,
    val trashedItems: List<TrashedMediaItem> = emptyList(),
    val isTrashActionRunning: Boolean = false,
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val isScanningDuplicates: Boolean = false,
    val hasScannedDuplicates: Boolean = false,
    val isCleaningDuplicates: Boolean = false,
    val pendingExportAnalysis: GooglePhotosExportAnalysis? = null,
    val isAnalyzingExport: Boolean = false,
    val pendingImportAnalysis: ImportDuplicateAnalysis? = null,
    val isAnalyzingImport: Boolean = false,
    val googlePhotosSyncSummary: GooglePhotosSyncSummary = GooglePhotosSyncSummary()
)

class GalleryViewModel(
    application: Application,
    private val preferencesRepository: GalleryPreferencesRepository,
    private val scanner: CameraFolderScanner,
    private val recycleBinManager: RecycleBinManager = RecycleBinManager(application),
    private val duplicateDetector: DuplicatePhotoDetector = DuplicatePhotoDetector(application)
) : AndroidViewModel(application) {

    private val internalState = MutableStateFlow(InternalState())
    private var latestPreferences = GalleryPreferences()
    private var scanJob: Job? = null
    private var exifJob: Job? = null
    private var timestampJob: Job? = null
    private var saveEditJob: Job? = null
    private var duplicateScanJob: Job? = null
    private var syncJob: Job? = null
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
            gridColumns = prefs.gridColumns,
            sortOrder = prefs.sortOrder,
            includeSubfolders = prefs.includeSubfolders,
            smartQualityFilter = prefs.smartQualityFilter,
            darkTheme = prefs.darkTheme,
            hdrViewingEnabled = prefs.hdrViewingEnabled,
            keepHigherQualityOnGooglePhotos = prefs.keepHigherQualityOnGooglePhotos,
            skipDuplicatesOnGooglePhotos = prefs.skipDuplicatesOnGooglePhotos,
            autoSyncGooglePhotosCheck = prefs.autoSyncGooglePhotosCheck,
            loggerConfig = prefs.loggerConfig,
            allPhotos = state.allPhotos,
            visiblePhotos = filtered,
            scannedFolders = state.scannedFolders,
            connectedRoots = state.connectedRoots,
            filteredLowQualityCount = state.filteredLowQualityCount,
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
            editingPhoto = state.editingPhoto,
            isSavingEditedPhoto = state.isSavingEditedPhoto,
            editorErrorMessage = state.editorErrorMessage,
            statusBannerMessage = state.statusBannerMessage,
            isGooglePhotosInstalled = state.isGooglePhotosInstalled,
            trashedItems = state.trashedItems,
            isTrashActionRunning = state.isTrashActionRunning,
            duplicateGroups = state.duplicateGroups,
            isScanningDuplicates = state.isScanningDuplicates,
            hasScannedDuplicates = state.hasScannedDuplicates,
            isCleaningDuplicates = state.isCleaningDuplicates,
            pendingExportAnalysis = state.pendingExportAnalysis,
            isAnalyzingExport = state.isAnalyzingExport,
            pendingImportAnalysis = state.pendingImportAnalysis,
            isAnalyzingImport = state.isAnalyzingImport,
            googlePhotosSyncSummary = state.googlePhotosSyncSummary.copy(
                lastSyncMillis = maxOf(
                    state.googlePhotosSyncSummary.lastSyncMillis,
                    prefs.lastGooglePhotosSyncMillis
                )
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = GalleryUiState()
    )

    init {
        refreshGooglePhotosAvailability()
        refreshRecycleBin()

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
            var hasStartedInitialScan = false
            preferencesRepository.preferencesFlow
                .collect { prefs ->
                    val shouldRescan = !hasStartedInitialScan ||
                        latestPreferences.includeSubfolders != prefs.includeSubfolders ||
                        latestPreferences.smartQualityFilter != prefs.smartQualityFilter ||
                        latestPreferences.connectedTreeUris != prefs.connectedTreeUris ||
                        latestPreferences.importedPhotoUris != prefs.importedPhotoUris ||
                        latestPreferences.googlePhotosUris != prefs.googlePhotosUris

                    val syncPrefsChanged = latestPreferences.exportedGooglePhotosRecords != prefs.exportedGooglePhotosRecords
                    latestPreferences = prefs
                    hasStartedInitialScan = true

                    if (shouldRescan) {
                        triggerRescan(prefs)
                    } else if (syncPrefsChanged && internalState.value.allPhotos.isNotEmpty()) {
                        refreshGooglePhotosSyncSummary(internalState.value.allPhotos, prefs, recordSyncTime = false)
                    }
                }
        }
    }

    fun refreshGooglePhotosAvailability() {
        val installed = GooglePhotosBridge.isGooglePhotosInstalled(getApplication())
        internalState.update { state ->
            if (state.isGooglePhotosInstalled == installed) state else state.copy(isGooglePhotosInstalled = installed)
        }
    }

    fun refreshRecycleBin() {
        viewModelScope.launch {
            val items = recycleBinManager.loadTrashedItems(purgeExpired = true)
            internalState.update { it.copy(trashedItems = items) }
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

    fun setGridColumns(columns: Int) {
        val clamped = columns.coerceIn(0, 16)
        if (latestPreferences.gridColumns == clamped) return
        AppLogger.d(AppLogCategory.UI, "GalleryVM", "Grid zoom updated to $clamped columns")
        viewModelScope.launch {
            preferencesRepository.setGridColumns(clamped)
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

    fun toggleSmartQualityFilter(enabled: Boolean) {
        AppLogger.i(AppLogCategory.SCANNER, "GalleryVM", "Smart quality filter set to $enabled")
        viewModelScope.launch {
            preferencesRepository.setSmartQualityFilter(enabled)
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

    fun setKeepHigherQualityOnGooglePhotos(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setKeepHigherQualityOnGooglePhotos(enabled)
        }
    }

    fun setSkipDuplicatesOnGooglePhotos(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSkipDuplicatesOnGooglePhotos(enabled)
        }
    }

    fun setAutoSyncGooglePhotosCheck(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoSyncGooglePhotosCheck(enabled)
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
            "Test log recorded: media=${state.allPhotos.size} (${state.photoOnlyCount} photos, ${state.videoCount} videos), trash=${state.trashedCount}, dupGroups=${state.duplicateGroups.size}, hdr=${state.hdrViewingEnabled}"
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

    fun deletePhotos(photos: List<PhotoItem>, permanently: Boolean = false) {
        if (photos.isEmpty()) return
        if (permanently) {
            deletePhotosPermanentlyInternal(photos)
            return
        }

        viewModelScope.launch {
            internalState.update { it.copy(isTrashActionRunning = true) }
            val outcome = recycleBinManager.moveToRecycleBin(photos)

            if (outcome.removedImportedUris.isNotEmpty()) {
                preferencesRepository.removeImportedPhotoUris(outcome.removedImportedUris)
            }
            if (outcome.removedGooglePhotosUris.isNotEmpty()) {
                preferencesRepository.removeGooglePhotosUris(outcome.removedGooglePhotosUris)
            }

            if (outcome.movedOriginalIds.isNotEmpty()) {
                val updatedTrash = recycleBinManager.loadTrashedItems(purgeExpired = false)
                removeDeletedFromInMemoryState(outcome.movedOriginalIds, updatedTrash)
                triggerRescan()
            }

            internalState.update { it.copy(isTrashActionRunning = false) }

            if (outcome.pendingConsentItems.isNotEmpty()) {
                internalState.update {
                    it.copy(
                        pendingMediaStoreTrashConsents = outcome.pendingConsentItems,
                        pendingMediaStoreDeleteUris = outcome.requiresMediaStoreConsentUris
                    )
                }
            } else {
                val movedCount = outcome.movedOriginalIds.size
                val message = when {
                    movedCount > 0 && outcome.failedCount > 0 ->
                        "Moved $movedCount item${if (movedCount == 1) "" else "s"} to Recycle Bin; ${outcome.failedCount} failed"
                    movedCount > 0 ->
                        "Moved $movedCount item${if (movedCount == 1) "" else "s"} to Recycle Bin"
                    outcome.failedCount > 0 ->
                        "Unable to move item(s) to Recycle Bin. Check folder write access in Scanner."
                    else -> null
                }
                if (message != null) {
                    internalState.update { it.copy(statusBannerMessage = message) }
                }
            }
        }
    }

    private fun deletePhotosPermanentlyInternal(photos: List<PhotoItem>) {
        viewModelScope.launch {
            val outcome = scanner.deletePhotos(photos)

            if (outcome.removedImportedUris.isNotEmpty()) {
                preferencesRepository.removeImportedPhotoUris(outcome.removedImportedUris)
            }
            if (outcome.removedGooglePhotosUris.isNotEmpty()) {
                preferencesRepository.removeGooglePhotosUris(outcome.removedGooglePhotosUris)
            }

            if (outcome.deletedIds.isNotEmpty()) {
                removeDeletedFromInMemoryState(outcome.deletedIds, internalState.value.trashedItems)
                triggerRescan()
            }

            if (outcome.requiresMediaStoreConsentUris.isNotEmpty()) {
                internalState.update {
                    it.copy(
                        pendingMediaStoreTrashConsents = emptyList(),
                        pendingMediaStoreDeleteUris = outcome.requiresMediaStoreConsentUris
                    )
                }
            } else {
                val deletedCount = outcome.deletedIds.size
                val message = when {
                    deletedCount > 0 && outcome.failedCount > 0 ->
                        "Permanently deleted $deletedCount item${if (deletedCount == 1) "" else "s"}; ${outcome.failedCount} failed"
                    deletedCount > 0 ->
                        "Permanently deleted $deletedCount item${if (deletedCount == 1) "" else "s"}"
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

    private fun removeDeletedFromInMemoryState(
        removedIds: Set<String>,
        updatedTrash: List<TrashedMediaItem>
    ) {
        internalState.update { state ->
            val remaining = state.allPhotos.filterNot { it.id in removedIds }
            val remainingSelected = state.selectedPhotoIds - removedIds
            val updatedViewerId = if (state.activeViewerPhotoId in removedIds) {
                val currentVisible = uiState.value.visiblePhotos
                val oldIdx = currentVisible.indexOfFirst { it.id == state.activeViewerPhotoId }
                val nextVisible = currentVisible.filterNot { it.id in removedIds }
                nextVisible.getOrNull(oldIdx.coerceAtMost(nextVisible.lastIndex))?.id
            } else {
                state.activeViewerPhotoId
            }

            val updatedDupGroups = state.duplicateGroups.mapNotNull { group ->
                val remainingCandidates = group.items.filterNot { it.photo.id in removedIds }
                if (remainingCandidates.size <= 1) null else group.copy(
                    items = remainingCandidates,
                    reclaimableBytes = remainingCandidates.drop(1).sumOf { it.photo.sizeBytes }
                )
            }

            var lowerPhone = 0
            var lowerGoogle = 0
            var reclaimable = 0L
            for (group in updatedDupGroups) {
                reclaimable += group.reclaimableBytes
                for (candidate in group.items) {
                    if (candidate.photo.id != group.recommendedKeepId) {
                        if (candidate.photo.source == PhotoSource.GOOGLE_PHOTOS) lowerGoogle++ else lowerPhone++
                    }
                }
            }

            state.copy(
                allPhotos = remaining,
                selectedPhotoIds = remainingSelected,
                isSelectionMode = remainingSelected.isNotEmpty(),
                activeViewerPhotoId = updatedViewerId,
                inspectedExif = if (state.inspectedExif?.photoId in removedIds) null else state.inspectedExif,
                trashedItems = updatedTrash,
                duplicateGroups = updatedDupGroups,
                googlePhotosSyncSummary = state.googlePhotosSyncSummary.copy(
                    duplicateGroupCount = updatedDupGroups.size,
                    lowerQualityDuplicateCount = lowerPhone + lowerGoogle,
                    lowerQualityPhoneCount = lowerPhone,
                    lowerQualityGooglePhotosCount = lowerGoogle,
                    reclaimableDuplicateBytes = reclaimable
                )
            )
        }
    }

    fun onMediaStoreDeleteConsentResult(approved: Boolean) {
        val pendingTrash = internalState.value.pendingMediaStoreTrashConsents
        val pendingUrisCount = internalState.value.pendingMediaStoreDeleteUris.size

        viewModelScope.launch {
            if (pendingTrash.isNotEmpty()) {
                if (approved) {
                    val updatedTrash = recycleBinManager.commitPendingConsentItems(pendingTrash)
                    val movedIds = pendingTrash.mapTo(HashSet()) { it.originalPhoto.id }
                    removeDeletedFromInMemoryState(movedIds, updatedTrash)
                    internalState.update {
                        it.copy(
                            pendingMediaStoreDeleteUris = emptyList(),
                            pendingMediaStoreTrashConsents = emptyList(),
                            isSelectionMode = false,
                            selectedPhotoIds = emptySet(),
                            statusBannerMessage = "Moved ${movedIds.size} item${if (movedIds.size == 1) "" else "s"} to Recycle Bin"
                        )
                    }
                    triggerRescan()
                } else {
                    recycleBinManager.discardPendingConsentItems(pendingTrash)
                    internalState.update {
                        it.copy(
                            pendingMediaStoreDeleteUris = emptyList(),
                            pendingMediaStoreTrashConsents = emptyList()
                        )
                    }
                }
            } else {
                internalState.update {
                    it.copy(
                        pendingMediaStoreDeleteUris = emptyList(),
                        isSelectionMode = if (approved) false else it.isSelectionMode,
                        selectedPhotoIds = if (approved) emptySet() else it.selectedPhotoIds,
                        statusBannerMessage = if (approved && pendingUrisCount > 0) {
                            "Deleted $pendingUrisCount item${if (pendingUrisCount == 1) "" else "s"}"
                        } else {
                            it.statusBannerMessage
                        }
                    )
                }
                if (approved) {
                    triggerRescan()
                }
            }
        }
    }

    fun restoreFromRecycleBin(items: List<TrashedMediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            internalState.update { it.copy(isTrashActionRunning = true) }
            val outcome = recycleBinManager.restoreItems(items)
            if (outcome.restoredImportedUris.isNotEmpty()) {
                preferencesRepository.addImportedPhotoUris(outcome.restoredImportedUris)
            }
            if (outcome.restoredGooglePhotosUris.isNotEmpty()) {
                preferencesRepository.addGooglePhotosUris(outcome.restoredGooglePhotosUris)
            }
            internalState.update {
                it.copy(
                    trashedItems = outcome.remainingTrashedItems,
                    isTrashActionRunning = false,
                    statusBannerMessage = when {
                        outcome.restoredCount > 0 && outcome.failedCount > 0 ->
                            "Restored ${outcome.restoredCount} item(s); ${outcome.failedCount} could not be restored"
                        outcome.restoredCount > 0 ->
                            "Restored ${outcome.restoredCount} item${if (outcome.restoredCount == 1) "" else "s"} from Recycle Bin"
                        else -> "Could not restore selected item(s)"
                    }
                )
            }
            if (outcome.restoredCount > 0) {
                triggerRescan()
            }
        }
    }

    fun deleteForeverFromRecycleBin(items: List<TrashedMediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            internalState.update { it.copy(isTrashActionRunning = true) }
            val remaining = recycleBinManager.deletePermanently(items)
            internalState.update {
                it.copy(
                    trashedItems = remaining,
                    isTrashActionRunning = false,
                    statusBannerMessage = "Permanently deleted ${items.size} item${if (items.size == 1) "" else "s"}"
                )
            }
        }
    }

    fun emptyRecycleBin() {
        if (internalState.value.trashedItems.isEmpty()) return
        viewModelScope.launch {
            internalState.update { it.copy(isTrashActionRunning = true) }
            val remaining = recycleBinManager.emptyRecycleBin()
            internalState.update {
                it.copy(
                    trashedItems = remaining,
                    isTrashActionRunning = false,
                    statusBannerMessage = "Emptied Recycle Bin"
                )
            }
        }
    }

    // --- In-App Duplicate Photos Check ---

    fun scanForDuplicates() {
        val photos = internalState.value.allPhotos
        duplicateScanJob?.cancel()
        duplicateScanJob = viewModelScope.launch {
            internalState.update { it.copy(isScanningDuplicates = true) }
            val groups = duplicateDetector.scanLibraryDuplicates(photos)
            var lowerPhone = 0
            var lowerGoogle = 0
            var reclaimable = 0L
            for (group in groups) {
                reclaimable += group.reclaimableBytes
                for (candidate in group.items) {
                    if (candidate.photo.id != group.recommendedKeepId) {
                        if (candidate.photo.source == PhotoSource.GOOGLE_PHOTOS) lowerGoogle++ else lowerPhone++
                    }
                }
            }
            internalState.update {
                it.copy(
                    duplicateGroups = groups,
                    isScanningDuplicates = false,
                    hasScannedDuplicates = true,
                    googlePhotosSyncSummary = it.googlePhotosSyncSummary.copy(
                        duplicateGroupCount = groups.size,
                        lowerQualityDuplicateCount = lowerPhone + lowerGoogle,
                        lowerQualityPhoneCount = lowerPhone,
                        lowerQualityGooglePhotosCount = lowerGoogle,
                        reclaimableDuplicateBytes = reclaimable
                    )
                )
            }
        }
    }

    fun cleanDuplicateGroup(
        groupId: String,
        keepPhotoIds: Set<String>,
        permanently: Boolean = false
    ) {
        val group = internalState.value.duplicateGroups.firstOrNull { it.groupId == groupId } ?: return
        val toDelete = group.items
            .map { it.photo }
            .filterNot { it.id in keepPhotoIds }
        if (toDelete.isEmpty()) return

        deletePhotos(toDelete, permanently = permanently)
    }

    fun cleanAllLowerQualityDuplicates(permanently: Boolean = false) {
        val groups = internalState.value.duplicateGroups
        if (groups.isEmpty()) return
        val toDelete = groups.flatMap { group ->
            group.items
                .filterNot { it.photo.id == group.recommendedKeepId }
                .map { it.photo }
        }.distinctBy { it.id }

        if (toDelete.isEmpty()) return
        internalState.update { it.copy(isCleaningDuplicates = true) }
        deletePhotos(toDelete, permanently = permanently)
        internalState.update { it.copy(isCleaningDuplicates = false) }
    }

    // --- Google Photos Export, Import Duplicate Check & Two-Way Sync ---

    fun syncWithGooglePhotos() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            val photos = internalState.value.allPhotos
            val localCount = photos.count { it.source != PhotoSource.GOOGLE_PHOTOS }
            val totalSteps = (photos.size + localCount).coerceAtLeast(1)
            val nextSeq = internalState.value.googlePhotosSyncSummary.syncCompletedSeq + 1

            internalState.update {
                it.copy(
                    googlePhotosSyncSummary = it.googlePhotosSyncSummary.copy(
                        isSyncing = true,
                        syncProcessedCount = 0,
                        syncTotalCount = totalSteps,
                        syncPhaseLabel = "Comparing photos & checking duplicates…"
                    ),
                    isScanningDuplicates = true
                )
            }
            refreshGooglePhotosAvailability()
            val prefs = latestPreferences
            val now = System.currentTimeMillis()
            preferencesRepository.setLastGooglePhotosSyncMillis(now)

            val groups = duplicateDetector.scanLibraryDuplicates(photos) { processed, _ ->
                internalState.update { state ->
                    state.copy(
                        googlePhotosSyncSummary = state.googlePhotosSyncSummary.copy(
                            isSyncing = true,
                            syncProcessedCount = processed.coerceAtMost(photos.size),
                            syncTotalCount = totalSteps,
                            syncPhaseLabel = "Comparing photos & checking duplicates…"
                        )
                    )
                }
            }

            val summary = duplicateDetector.computeSyncSummary(
                allLibraryPhotos = photos,
                exportedRecords = prefs.exportedGooglePhotosRecords,
                lastSyncMillis = now,
                duplicateGroups = groups
            ) { processed, _ ->
                internalState.update { state ->
                    state.copy(
                        googlePhotosSyncSummary = state.googlePhotosSyncSummary.copy(
                            isSyncing = true,
                            syncProcessedCount = (photos.size + processed).coerceAtMost(totalSteps),
                            syncTotalCount = totalSteps,
                            syncPhaseLabel = "Checking Google Photos backup & quality…"
                        )
                    )
                }
            }.copy(
                syncProcessedCount = totalSteps,
                syncTotalCount = totalSteps,
                syncPhaseLabel = "Sync complete",
                syncCompletedSeq = nextSeq
            )

            val banner = buildString {
                append("Sync checked: ${summary.pendingUploadCount} new, ${summary.upgradesAvailableCount} upgrades")
                if (summary.lowerQualityDuplicateCount > 0) {
                    append(" • ${summary.lowerQualityDuplicateCount} lower-quality duplicate(s) found")
                }
            }
            internalState.update {
                it.copy(
                    duplicateGroups = groups,
                    hasScannedDuplicates = true,
                    isScanningDuplicates = false,
                    googlePhotosSyncSummary = summary,
                    statusBannerMessage = banner
                )
            }
            AppLogger.i(
                AppLogCategory.GOOGLE_PHOTOS,
                "GalleryVM",
                "Google Photos sync complete: synced=${summary.syncedLibraryCount}, backedUp=${summary.backedUpLocalCount}, pending=${summary.pendingUploadCount}, upgrades=${summary.upgradesAvailableCount}, lowerQualityDupes=${summary.lowerQualityDuplicateCount}"
            )
        }
    }

    private fun refreshGooglePhotosSyncSummary(
        photos: List<PhotoItem>,
        prefs: GalleryPreferences,
        recordSyncTime: Boolean
    ) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            val timestamp = if (recordSyncTime) System.currentTimeMillis() else prefs.lastGooglePhotosSyncMillis
            val existingSeq = internalState.value.googlePhotosSyncSummary.syncCompletedSeq
            val summary = duplicateDetector.computeSyncSummary(
                allLibraryPhotos = photos,
                exportedRecords = prefs.exportedGooglePhotosRecords,
                lastSyncMillis = timestamp,
                duplicateGroups = internalState.value.duplicateGroups
            ).copy(syncCompletedSeq = existingSeq)
            internalState.update { it.copy(googlePhotosSyncSummary = summary) }
        }
    }

    fun requestGooglePhotosExport(photos: List<PhotoItem>) {
        if (photos.isEmpty()) return
        viewModelScope.launch {
            internalState.update { it.copy(isAnalyzingExport = true) }
            val analysis = duplicateDetector.analyzeGooglePhotosExport(
                candidates = photos,
                allLibraryPhotos = internalState.value.allPhotos,
                exportedRecords = latestPreferences.exportedGooglePhotosRecords
            )
            internalState.update {
                it.copy(
                    isAnalyzingExport = false,
                    pendingExportAnalysis = analysis
                )
            }
        }
    }

    fun requestBackupPendingToGooglePhotos() {
        val localPhotos = internalState.value.allPhotos.filter { it.source != PhotoSource.GOOGLE_PHOTOS }
        if (localPhotos.isEmpty()) {
            internalState.update {
                it.copy(statusBannerMessage = "No local device photos available to export to Google Photos")
            }
            return
        }
        requestGooglePhotosExport(localPhotos)
    }

    fun dismissExportAnalysis() {
        internalState.update { it.copy(pendingExportAnalysis = null) }
    }

    fun confirmGooglePhotosExport(
        candidatesToExport: List<GooglePhotosExportCandidate>,
        lowerQualityLocalToTrash: List<PhotoItem>
    ) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            internalState.update { it.copy(pendingExportAnalysis = null) }

            if (lowerQualityLocalToTrash.isNotEmpty()) {
                deletePhotos(lowerQualityLocalToTrash, permanently = false)
            }

            if (candidatesToExport.isEmpty()) {
                if (lowerQualityLocalToTrash.isNotEmpty()) {
                    internalState.update {
                        it.copy(
                            statusBannerMessage = "Kept higher-quality copies on Google Photos & moved ${lowerQualityLocalToTrash.size} lower-quality local copy(ies) to Recycle Bin"
                        )
                    }
                }
                return@launch
            }

            val exportedCount = GooglePhotosBridge.exportPhotosToGooglePhotos(
                context = app,
                photos = candidatesToExport.map { it.photo }
            )
            if (exportedCount > 0) {
                val now = System.currentTimeMillis()
                val records = candidatesToExport.take(exportedCount).mapNotNull { item ->
                    val fp = item.localFingerprint
                    if (fp.sha256.isBlank()) null
                    else ExportedGooglePhotoRecord(
                        sha256 = fp.sha256,
                        dHash = fp.dHash,
                        width = fp.width,
                        height = fp.height,
                        sizeBytes = fp.sizeBytes,
                        displayName = item.photo.displayName,
                        mediaType = item.photo.mediaType,
                        exportedAtMillis = now
                    )
                }
                if (records.isNotEmpty()) {
                    preferencesRepository.addExportedGooglePhotoRecords(records)
                    preferencesRepository.setLastGooglePhotosSyncMillis(now)
                }
                val message = if (exportedCount < candidatesToExport.size) {
                    "Sent $exportedCount of ${candidatesToExport.size} items to Google Photos (tap Export again for the remaining ${candidatesToExport.size - exportedCount})"
                } else {
                    "Sent $exportedCount item${if (exportedCount == 1) "" else "s"} to Google Photos"
                }
                internalState.update {
                    it.copy(
                        isSelectionMode = false,
                        selectedPhotoIds = emptySet(),
                        statusBannerMessage = message
                    )
                }
            } else {
                internalState.update {
                    it.copy(statusBannerMessage = "Google Photos is unavailable to receive exported media")
                }
            }
        }
    }

    fun dismissImportAnalysis() {
        val analysis = internalState.value.pendingImportAnalysis ?: return
        internalState.update { it.copy(pendingImportAnalysis = null) }
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            analysis.candidates.forEach { candidate ->
                if (candidate.persistedOrStagedUriString != candidate.originalUri.toString()) {
                    GooglePhotosBridge.deleteMaterializedFileIfOwned(app, candidate.persistedOrStagedUriString)
                }
            }
        }
    }

    fun confirmImportWithPolicy(
        policy: ImportDuplicatePolicy,
        moveSupersededLocalToTrash: Boolean,
        selectedIncomingUris: Set<String>? = null,
        permanentlyDeleteLowerQuality: Boolean = false
    ) {
        val analysis = internalState.value.pendingImportAnalysis ?: return
        val app = getApplication<Application>()

        viewModelScope.launch {
            internalState.update { it.copy(pendingImportAnalysis = null) }

            val accepted = mutableListOf<String>()
            val rejected = mutableListOf<String>()
            val localToDelete = mutableListOf<PhotoItem>()

            for (item in analysis.candidates) {
                val isSelected = selectedIncomingUris == null ||
                    item.persistedOrStagedUriString in selectedIncomingUris
                val keep = isSelected && when (policy) {
                    ImportDuplicatePolicy.IMPORT_ALL -> true
                    ImportDuplicatePolicy.SKIP_DUPLICATES -> !item.isDuplicate
                    ImportDuplicatePolicy.KEEP_HIGHER_QUALITY ->
                        !item.isDuplicate || item.incomingIsHigherQuality
                }
                if (keep) {
                    accepted.add(item.persistedOrStagedUriString)
                    if (policy == ImportDuplicatePolicy.KEEP_HIGHER_QUALITY &&
                        moveSupersededLocalToTrash &&
                        item.incomingIsHigherQuality &&
                        item.matchedExistingPhoto != null
                    ) {
                        localToDelete.add(item.matchedExistingPhoto)
                    }
                } else {
                    if (item.persistedOrStagedUriString != item.originalUri.toString()) {
                        rejected.add(item.persistedOrStagedUriString)
                    }
                }
            }

            if (rejected.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    rejected.forEach { GooglePhotosBridge.deleteMaterializedFileIfOwned(app, it) }
                }
            }

            if (localToDelete.isNotEmpty()) {
                deletePhotos(
                    localToDelete.distinctBy { it.id },
                    permanently = permanentlyDeleteLowerQuality
                )
            }

            if (accepted.isNotEmpty()) {
                if (analysis.fromGooglePhotos) {
                    preferencesRepository.addGooglePhotosUris(accepted)
                } else {
                    val cloudUris = mutableListOf<String>()
                    val regularUris = mutableListOf<String>()
                    analysis.candidates.filter { it.persistedOrStagedUriString in accepted }.forEach {
                        if (GooglePhotosBridge.isGooglePhotosCloudUri(it.originalUri)) {
                            cloudUris.add(it.persistedOrStagedUriString)
                        } else {
                            regularUris.add(it.persistedOrStagedUriString)
                        }
                    }
                    if (cloudUris.isNotEmpty()) preferencesRepository.addGooglePhotosUris(cloudUris)
                    if (regularUris.isNotEmpty()) preferencesRepository.addImportedPhotoUris(regularUris)
                }
                val skippedCount = analysis.candidates.size - accepted.size
                val msg = buildString {
                    append("Imported ${accepted.size} item${if (accepted.size == 1) "" else "s"}")
                    if (skippedCount > 0) append(" • skipped $skippedCount duplicate/unselected")
                    if (localToDelete.isNotEmpty()) {
                        append(
                            if (permanentlyDeleteLowerQuality) {
                                " • deleted ${localToDelete.size} lower-quality copy(ies)"
                            } else {
                                " • moved ${localToDelete.size} lower-quality copy(ies) to Bin"
                            }
                        )
                    }
                }
                internalState.update { it.copy(statusBannerMessage = msg) }
            } else {
                internalState.update {
                    it.copy(statusBannerMessage = "No items imported (${analysis.candidates.size} skipped/unselected)")
                }
            }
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
        saveEditJob?.cancel()
        internalState.update {
            it.copy(
                activeViewerPhotoId = null,
                inspectedExif = null,
                isLoadingExif = false,
                editingPhoto = null,
                isSavingEditedPhoto = false,
                editorErrorMessage = null
            )
        }
    }

    fun openPhotoEditor(photo: PhotoItem) {
        if (photo.isVideo) return
        AppLogger.i(AppLogCategory.PHOTO_EDITOR, "GalleryVM", "Opened Photo Editor for ${photo.displayName}")
        saveEditJob?.cancel()
        internalState.update {
            it.copy(
                editingPhoto = photo,
                isSavingEditedPhoto = false,
                editorErrorMessage = null
            )
        }
    }

    fun closePhotoEditor() {
        saveEditJob?.cancel()
        internalState.update {
            it.copy(
                editingPhoto = null,
                isSavingEditedPhoto = false,
                editorErrorMessage = null
            )
        }
    }

    fun clearEditorError() {
        internalState.update { it.copy(editorErrorMessage = null) }
    }

    fun saveEditedPhoto(recipe: PhotoEditRecipe) {
        val currentState = internalState.value
        val sourcePhoto = currentState.editingPhoto ?: return
        if (currentState.isSavingEditedPhoto) return

        saveEditJob = viewModelScope.launch {
            internalState.update { it.copy(isSavingEditedPhoto = true, editorErrorMessage = null) }
            try {
                val app = getApplication<Application>()
                val fullResBase = OfflinePhotoEditorEngine.decodeBaseBitmap(
                    context = app,
                    uri = sourcePhoto.uri,
                    maxEdgePx = OfflinePhotoEditorEngine.EXPORT_MAX_EDGE_PX
                ) ?: throw IllegalStateException("Could not decode original photo for export.")

                val rendered = try {
                    OfflinePhotoEditorEngine.renderBitmap(
                        baseBitmap = fullResBase,
                        recipe = recipe,
                        applyCropRect = true,
                        includeStrokes = true
                    )
                } finally {
                    fullResBase.recycle()
                }

                val savedUri = try {
                    scanner.saveEditedPhoto(rendered, sourcePhoto.displayName, suffix = "EDIT")
                } finally {
                    if (!rendered.isRecycled) {
                        rendered.recycle()
                    }
                }

                if (savedUri != null) {
                    AppLogger.i(
                        AppLogCategory.PHOTO_EDITOR,
                        "GalleryVM",
                        "Saved edited copy for ${sourcePhoto.displayName} -> $savedUri"
                    )
                    internalState.update {
                        it.copy(
                            isSavingEditedPhoto = false,
                            editingPhoto = null,
                            editorErrorMessage = null,
                            statusBannerMessage = "Saved edited copy to DCIM/Camera"
                        )
                    }
                    triggerRescan()
                } else {
                    internalState.update {
                        it.copy(
                            isSavingEditedPhoto = false,
                            editorErrorMessage = "Could not save edited photo to DCIM/Camera."
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.e(AppLogCategory.PHOTO_EDITOR, "GalleryVM", "Failed to save edited photo", e)
                internalState.update {
                    it.copy(
                        isSavingEditedPhoto = false,
                        editorErrorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Could not export edited photo."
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
        val banner = if (decoded == CameraFolderScanner.PHONE_STORAGE_DISPLAY_NAME) {
            "Scanning Phone Storage with smart quality filter"
        } else {
            "Connected $decoded for folder scanning"
        }
        AppLogger.i(AppLogCategory.SCANNER, "GalleryVM", "Granted folder tree access: $decoded")
        viewModelScope.launch {
            preferencesRepository.addConnectedTreeUri(treeUri.toString())
            internalState.update {
                it.copy(statusBannerMessage = banner)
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
            internalState.update { it.copy(isAnalyzingImport = true) }

            val pairs = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    val persisted = if (GooglePhotosBridge.isGooglePhotosCloudUri(uri)) {
                        GooglePhotosBridge.persistOrMaterializeUri(app, uri)
                    } else {
                        val persistedDirectly = runCatching {
                            app.contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                            true
                        }.getOrDefault(false)
                        if (persistedDirectly) {
                            uri.toString()
                        } else {
                            GooglePhotosBridge.persistOrMaterializeUri(app, uri)
                        }
                    }
                    persisted?.let { uri to it }
                }
            }

            if (pairs.isEmpty()) {
                internalState.update { it.copy(isAnalyzingImport = false) }
                return@launch
            }

            val existing = internalState.value.allPhotos
            if (existing.isNotEmpty()) {
                val analysis = duplicateDetector.analyzeIncomingImports(
                    persistedPairs = pairs,
                    existingPhotos = existing,
                    fromGooglePhotos = false,
                    openFirstInViewer = false
                )
                if (analysis.duplicateCount > 0) {
                    internalState.update {
                        it.copy(isAnalyzingImport = false, pendingImportAnalysis = analysis)
                    }
                    return@launch
                }
            }

            val cloudPersisted = mutableListOf<String>()
            val regularPersisted = mutableListOf<String>()
            pairs.forEach { (origUri, persistedStr) ->
                if (GooglePhotosBridge.isGooglePhotosCloudUri(origUri)) {
                    cloudPersisted.add(persistedStr)
                } else {
                    regularPersisted.add(persistedStr)
                }
            }

            if (cloudPersisted.isNotEmpty()) {
                preferencesRepository.addGooglePhotosUris(cloudPersisted)
            }
            if (regularPersisted.isNotEmpty()) {
                preferencesRepository.addImportedPhotoUris(regularPersisted)
            }

            val totalImported = cloudPersisted.size + regularPersisted.size
            internalState.update {
                it.copy(
                    isAnalyzingImport = false,
                    statusBannerMessage = if (cloudPersisted.isNotEmpty() && regularPersisted.isEmpty()) {
                        "Added $totalImported item${if (totalImported == 1) "" else "s"} from Google Photos"
                    } else {
                        "Imported $totalImported item${if (totalImported == 1) "" else "s"}"
                    }
                )
            }
        }
    }

    fun importFromGooglePhotos(uris: List<Uri>, openFirstInViewer: Boolean = false) {
        if (uris.isEmpty()) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            internalState.update { it.copy(isAnalyzingImport = true) }

            val pairs = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    GooglePhotosBridge.persistOrMaterializeUri(app, uri)?.let { uri to it }
                }.distinctBy { it.second }
            }

            if (pairs.isEmpty()) {
                AppLogger.w(
                    AppLogCategory.GOOGLE_PHOTOS,
                    "GalleryVM",
                    "Could not import ${uris.size} item(s) from Google Photos"
                )
                internalState.update {
                    it.copy(
                        isAnalyzingImport = false,
                        statusBannerMessage = "Could not access selected Google Photos media"
                    )
                }
                return@launch
            }

            // When importing interactively (not single external ACTION_VIEW), run duplicate & quality check
            val existing = internalState.value.allPhotos
            if (!openFirstInViewer && existing.isNotEmpty()) {
                val analysis = duplicateDetector.analyzeIncomingImports(
                    persistedPairs = pairs,
                    existingPhotos = existing,
                    fromGooglePhotos = true,
                    openFirstInViewer = false
                )
                if (analysis.duplicateCount > 0) {
                    internalState.update {
                        it.copy(isAnalyzingImport = false, pendingImportAnalysis = analysis)
                    }
                    return@launch
                }
            }

            val persisted = pairs.map { it.second }
            AppLogger.i(
                AppLogCategory.GOOGLE_PHOTOS,
                "GalleryVM",
                "Imported ${persisted.size} item(s) into Google Photos collection (openViewer=$openFirstInViewer)"
            )

            val firstId = persisted.first()
            val alreadyInMemory = existing.any { it.id == firstId }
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

            internalState.update {
                it.copy(
                    isAnalyzingImport = false,
                    statusBannerMessage = if (!openFirstInViewer || persisted.size > 1) {
                        "Imported ${persisted.size} item${if (persisted.size == 1) "" else "s"} from Google Photos"
                    } else {
                        it.statusBannerMessage
                    }
                )
            }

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

    fun openGooglePhotosApp() {
        val opened = GooglePhotosBridge.openGooglePhotosApp(getApplication())
        if (!opened) {
            internalState.update {
                it.copy(statusBannerMessage = "Google Photos app is not installed on this device")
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
                "Starting scan (roots=${prefs.connectedTreeUris.size}, imported=${prefs.importedPhotoUris.size}, googlePhotos=${prefs.googlePhotosUris.size}, subfolders=${prefs.includeSubfolders}, smartQuality=${prefs.smartQualityFilter})"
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
                smartQualityFilter = prefs.smartQualityFilter,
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
                "Scan completed in ${result.durationMs}ms: found ${result.photos.size} items across ${result.folders.size} folders (filteredLowQuality=${result.filteredLowQualityCount})"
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
                    filteredLowQualityCount = result.filteredLowQualityCount,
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
            if (prefs.autoSyncGooglePhotosCheck) {
                refreshGooglePhotosSyncSummary(result.photos, prefs, recordSyncTime = false)
            }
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
            val recycleBin = RecycleBinManager(application)
            val duplicateDetector = DuplicatePhotoDetector(application)
            return GalleryViewModel(application, prefsRepo, scanner, recycleBin, duplicateDetector) as T
        }
    }
}
