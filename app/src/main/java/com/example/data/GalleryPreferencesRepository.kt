package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.logging.AppLogCategory
import com.example.logging.AppLogLevel
import com.example.logging.LoggerConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.galleryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aperture_gallery_preferences"
)

data class GalleryPreferences(
    val viewMode: GalleryViewMode = GalleryViewMode.GRID_STANDARD,
    val gridColumns: Int = 0,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val includeSubfolders: Boolean = true,
    val darkTheme: Boolean = false,
    val hdrViewingEnabled: Boolean = true,
    val loggerConfig: LoggerConfig = LoggerConfig(),
    val connectedTreeUris: Set<String> = emptySet(),
    val importedPhotoUris: Set<String> = emptySet(),
    val googlePhotosUris: Set<String> = emptySet(),
    val keepHigherQualityOnGooglePhotos: Boolean = true,
    val skipDuplicatesOnGooglePhotos: Boolean = true,
    val autoSyncGooglePhotosCheck: Boolean = true,
    val lastGooglePhotosSyncMillis: Long = 0L,
    val exportedGooglePhotosRecords: List<ExportedGooglePhotoRecord> = emptyList(),
    val smartQualityFilter: Boolean = true,
    val vaultPinHash: String = "",
    val vaultPinSalt: String = "",
    val themeConfig: AppThemeConfig = AppThemeConfig(),
    val syncStorageRetention: SyncStorageRetention = SyncStorageRetention.KEEP_BOTH,
    val googleDriveAccountEmail: String = "",
    val googleDriveAccountName: String = "",
    val googleDriveFolderId: String = "",
    val lastGoogleDriveBackupMillis: Long = 0L,
    val googleDriveBackedUpSha256s: Set<String> = emptySet()
) {
    val hasCustomVaultPin: Boolean
        get() = vaultPinHash.isNotBlank() && vaultPinSalt.isNotBlank()

    val isGoogleDriveConnected: Boolean
        get() = googleDriveAccountEmail.isNotBlank()
}

class GalleryPreferencesRepository(private val context: Context) {

    private object Keys {
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val INCLUDE_SUBFOLDERS = booleanPreferencesKey("include_subfolders")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val HDR_VIEWING_ENABLED = booleanPreferencesKey("hdr_viewing_enabled")
        val LOGGER_ENABLED = booleanPreferencesKey("logger_enabled")
        val LOGGER_MIN_LEVEL = stringPreferencesKey("logger_min_level")
        val LOGGER_PERSIST_FILE = booleanPreferencesKey("logger_persist_file")
        val LOGGER_MIRROR_LOGCAT = booleanPreferencesKey("logger_mirror_logcat")
        val LOGGER_CAPTURE_CRASHES = booleanPreferencesKey("logger_capture_crashes")
        val LOGGER_MAX_BUFFER = intPreferencesKey("logger_max_buffer")
        val LOGGER_CATEGORIES = stringSetPreferencesKey("logger_categories")
        val CONNECTED_TREE_URIS = stringSetPreferencesKey("connected_tree_uris")
        val IMPORTED_PHOTO_URIS = stringSetPreferencesKey("imported_photo_uris")
        val GOOGLE_PHOTOS_URIS = stringSetPreferencesKey("google_photos_uris")
        val KEEP_HIGHER_QUALITY_GOOGLE_PHOTOS = booleanPreferencesKey("keep_higher_quality_google_photos")
        val SKIP_DUPLICATES_GOOGLE_PHOTOS = booleanPreferencesKey("skip_duplicates_google_photos")
        val AUTO_SYNC_GOOGLE_PHOTOS_CHECK = booleanPreferencesKey("auto_sync_google_photos_check")
        val LAST_GOOGLE_PHOTOS_SYNC_MILLIS = longPreferencesKey("last_google_photos_sync_millis")
        val EXPORTED_GOOGLE_PHOTOS_RECORDS = stringPreferencesKey("exported_google_photos_records")
        val SMART_QUALITY_FILTER = booleanPreferencesKey("smart_quality_filter")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE_PRESET = stringPreferencesKey("theme_palette_preset")
        val THEME_CUSTOM_SEED_ARGB = longPreferencesKey("theme_custom_seed_argb")
        val THEME_DARK_SURFACE_STYLE = stringPreferencesKey("theme_dark_surface_style")
        val THEME_CORNER_STYLE = stringPreferencesKey("theme_corner_style")
        val THEME_FONT_SCALE = stringPreferencesKey("theme_font_scale")
        val THEME_TINTED_SURFACES = booleanPreferencesKey("theme_tinted_surfaces")
        val SYNC_STORAGE_RETENTION = stringPreferencesKey("sync_storage_retention")
        val GOOGLE_DRIVE_ACCOUNT_EMAIL = stringPreferencesKey("google_drive_account_email")
        val GOOGLE_DRIVE_ACCOUNT_NAME = stringPreferencesKey("google_drive_account_name")
        val GOOGLE_DRIVE_FOLDER_ID = stringPreferencesKey("google_drive_folder_id")
        val LAST_GOOGLE_DRIVE_BACKUP_MILLIS = longPreferencesKey("last_google_drive_backup_millis")
        val GOOGLE_DRIVE_BACKED_UP_SHA256S = stringSetPreferencesKey("google_drive_backed_up_sha256s")
    }

    val preferencesFlow: Flow<GalleryPreferences> = context.galleryDataStore.data.map { prefs ->
        val viewMode = prefs[Keys.VIEW_MODE]?.let { raw ->
            runCatching { GalleryViewMode.valueOf(raw) }.getOrNull()
        } ?: GalleryViewMode.GRID_STANDARD

        val sortOrder = prefs[Keys.SORT_ORDER]?.let { raw ->
            runCatching { SortOrder.valueOf(raw) }.getOrNull()
        } ?: SortOrder.NEWEST

        val minLevel = prefs[Keys.LOGGER_MIN_LEVEL]?.let { raw ->
            runCatching { AppLogLevel.valueOf(raw) }.getOrNull()
        } ?: AppLogLevel.DEBUG

        val enabledCategories = prefs[Keys.LOGGER_CATEGORIES]?.mapNotNull { raw ->
            if (raw == "AI_EDITOR") {
                AppLogCategory.PHOTO_EDITOR
            } else {
                runCatching { AppLogCategory.valueOf(raw) }.getOrNull()
            }
        }?.toSet() ?: AppLogCategory.entries.toSet()

        val loggerConfig = LoggerConfig(
            enabled = prefs[Keys.LOGGER_ENABLED] ?: true,
            minLevel = minLevel,
            persistToFile = prefs[Keys.LOGGER_PERSIST_FILE] ?: true,
            mirrorToLogcat = prefs[Keys.LOGGER_MIRROR_LOGCAT] ?: true,
            captureUncaughtExceptions = prefs[Keys.LOGGER_CAPTURE_CRASHES] ?: true,
            maxBufferEntries = (prefs[Keys.LOGGER_MAX_BUFFER] ?: 500).coerceIn(100, 5000),
            enabledCategories = enabledCategories
        )

        val exportedRecords = prefs[Keys.EXPORTED_GOOGLE_PHOTOS_RECORDS]?.let { raw ->
            ExportedGooglePhotoCodec.decode(raw)
        } ?: emptyList()

        val legacyDark = prefs[Keys.DARK_THEME] ?: false
        val themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: if (legacyDark) ThemeMode.DARK else ThemeMode.LIGHT

        val palettePreset = prefs[Keys.THEME_PALETTE_PRESET]?.let { raw ->
            runCatching { ThemePalettePreset.valueOf(raw) }.getOrNull()
        } ?: ThemePalettePreset.OCEAN_BLUE

        val darkSurfaceStyle = prefs[Keys.THEME_DARK_SURFACE_STYLE]?.let { raw ->
            runCatching { DarkSurfaceStyle.valueOf(raw) }.getOrNull()
        } ?: DarkSurfaceStyle.CHARCOAL

        val cornerStyle = prefs[Keys.THEME_CORNER_STYLE]?.let { raw ->
            runCatching { CornerStyle.valueOf(raw) }.getOrNull()
        } ?: CornerStyle.BALANCED

        val fontScale = prefs[Keys.THEME_FONT_SCALE]?.let { raw ->
            runCatching { FontScaleOption.valueOf(raw) }.getOrNull()
        } ?: FontScaleOption.STANDARD

        val themeConfig = AppThemeConfig(
            themeMode = themeMode,
            palettePreset = palettePreset,
            customSeedColorArgb = prefs[Keys.THEME_CUSTOM_SEED_ARGB] ?: 0xFF0B57D0L,
            darkSurfaceStyle = darkSurfaceStyle,
            cornerStyle = cornerStyle,
            fontScale = fontScale,
            tintedSurfaces = prefs[Keys.THEME_TINTED_SURFACES] ?: true
        )

        val syncRetention = prefs[Keys.SYNC_STORAGE_RETENTION]?.let { raw ->
            runCatching { SyncStorageRetention.valueOf(raw) }.getOrNull()
        } ?: SyncStorageRetention.KEEP_BOTH

        GalleryPreferences(
            viewMode = viewMode,
            gridColumns = (prefs[Keys.GRID_COLUMNS] ?: 0).coerceIn(0, 16),
            sortOrder = sortOrder,
            includeSubfolders = prefs[Keys.INCLUDE_SUBFOLDERS] ?: true,
            darkTheme = themeMode == ThemeMode.DARK,
            hdrViewingEnabled = prefs[Keys.HDR_VIEWING_ENABLED] ?: true,
            loggerConfig = loggerConfig,
            connectedTreeUris = prefs[Keys.CONNECTED_TREE_URIS] ?: emptySet(),
            importedPhotoUris = prefs[Keys.IMPORTED_PHOTO_URIS] ?: emptySet(),
            googlePhotosUris = prefs[Keys.GOOGLE_PHOTOS_URIS] ?: emptySet(),
            keepHigherQualityOnGooglePhotos = prefs[Keys.KEEP_HIGHER_QUALITY_GOOGLE_PHOTOS] ?: true,
            skipDuplicatesOnGooglePhotos = prefs[Keys.SKIP_DUPLICATES_GOOGLE_PHOTOS] ?: true,
            autoSyncGooglePhotosCheck = prefs[Keys.AUTO_SYNC_GOOGLE_PHOTOS_CHECK] ?: true,
            lastGooglePhotosSyncMillis = prefs[Keys.LAST_GOOGLE_PHOTOS_SYNC_MILLIS] ?: 0L,
            exportedGooglePhotosRecords = exportedRecords,
            smartQualityFilter = prefs[Keys.SMART_QUALITY_FILTER] ?: true,
            vaultPinHash = prefs[Keys.VAULT_PIN_HASH] ?: "",
            vaultPinSalt = prefs[Keys.VAULT_PIN_SALT] ?: "",
            themeConfig = themeConfig,
            syncStorageRetention = syncRetention,
            googleDriveAccountEmail = prefs[Keys.GOOGLE_DRIVE_ACCOUNT_EMAIL] ?: "",
            googleDriveAccountName = prefs[Keys.GOOGLE_DRIVE_ACCOUNT_NAME] ?: "",
            googleDriveFolderId = prefs[Keys.GOOGLE_DRIVE_FOLDER_ID] ?: "",
            lastGoogleDriveBackupMillis = prefs[Keys.LAST_GOOGLE_DRIVE_BACKUP_MILLIS] ?: 0L,
            googleDriveBackedUpSha256s = prefs[Keys.GOOGLE_DRIVE_BACKED_UP_SHA256S] ?: emptySet()
        )
    }

    suspend fun setViewMode(mode: GalleryViewMode) {
        context.galleryDataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun setGridColumns(columns: Int) {
        context.galleryDataStore.edit { it[Keys.GRID_COLUMNS] = columns.coerceIn(0, 16) }
    }

    suspend fun setSortOrder(order: SortOrder) {
        context.galleryDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setIncludeSubfolders(include: Boolean) {
        context.galleryDataStore.edit { it[Keys.INCLUDE_SUBFOLDERS] = include }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.galleryDataStore.edit {
            it[Keys.DARK_THEME] = dark
            it[Keys.THEME_MODE] = if (dark) ThemeMode.DARK.name else ThemeMode.LIGHT.name
        }
    }

    suspend fun setThemeConfig(config: AppThemeConfig) {
        context.galleryDataStore.edit {
            it[Keys.THEME_MODE] = config.themeMode.name
            it[Keys.DARK_THEME] = config.themeMode == ThemeMode.DARK
            it[Keys.THEME_PALETTE_PRESET] = config.palettePreset.name
            it[Keys.THEME_CUSTOM_SEED_ARGB] = config.customSeedColorArgb
            it[Keys.THEME_DARK_SURFACE_STYLE] = config.darkSurfaceStyle.name
            it[Keys.THEME_CORNER_STYLE] = config.cornerStyle.name
            it[Keys.THEME_FONT_SCALE] = config.fontScale.name
            it[Keys.THEME_TINTED_SURFACES] = config.tintedSurfaces
        }
    }

    suspend fun setHdrViewingEnabled(enabled: Boolean) {
        context.galleryDataStore.edit { it[Keys.HDR_VIEWING_ENABLED] = enabled }
    }

    suspend fun setLoggerConfig(config: LoggerConfig) {
        context.galleryDataStore.edit { prefs ->
            prefs[Keys.LOGGER_ENABLED] = config.enabled
            prefs[Keys.LOGGER_MIN_LEVEL] = config.minLevel.name
            prefs[Keys.LOGGER_PERSIST_FILE] = config.persistToFile
            prefs[Keys.LOGGER_MIRROR_LOGCAT] = config.mirrorToLogcat
            prefs[Keys.LOGGER_CAPTURE_CRASHES] = config.captureUncaughtExceptions
            prefs[Keys.LOGGER_MAX_BUFFER] = config.maxBufferEntries.coerceIn(100, 5000)
            prefs[Keys.LOGGER_CATEGORIES] = config.enabledCategories.map { it.name }.toSet()
        }
    }

    suspend fun addConnectedTreeUri(uriString: String) {
        context.galleryDataStore.edit { prefs ->
            val current = prefs[Keys.CONNECTED_TREE_URIS] ?: emptySet()
            prefs[Keys.CONNECTED_TREE_URIS] = current + uriString
        }
    }

    suspend fun removeConnectedTreeUri(uriString: String) {
        context.galleryDataStore.edit { prefs ->
            val current = prefs[Keys.CONNECTED_TREE_URIS] ?: emptySet()
            prefs[Keys.CONNECTED_TREE_URIS] = current - uriString
        }
    }

    suspend fun addImportedPhotoUris(uris: Collection<String>) {
        context.galleryDataStore.edit { prefs ->
            val current = prefs[Keys.IMPORTED_PHOTO_URIS] ?: emptySet()
            prefs[Keys.IMPORTED_PHOTO_URIS] = current + uris
        }
    }

    suspend fun removeImportedPhotoUris(uris: Collection<String>) {
        context.galleryDataStore.edit { prefs ->
            val current = prefs[Keys.IMPORTED_PHOTO_URIS] ?: emptySet()
            prefs[Keys.IMPORTED_PHOTO_URIS] = current - uris.toSet()
        }
    }

    suspend fun addGooglePhotosUris(uris: Collection<String>) {
        context.galleryDataStore.edit { prefs ->
            val current = prefs[Keys.GOOGLE_PHOTOS_URIS] ?: emptySet()
            prefs[Keys.GOOGLE_PHOTOS_URIS] = current + uris
        }
    }

    suspend fun removeGooglePhotosUris(uris: Collection<String>) {
        context.galleryDataStore.edit { prefs ->
            val current = prefs[Keys.GOOGLE_PHOTOS_URIS] ?: emptySet()
            prefs[Keys.GOOGLE_PHOTOS_URIS] = current - uris.toSet()
        }
    }

    suspend fun setKeepHigherQualityOnGooglePhotos(enabled: Boolean) {
        context.galleryDataStore.edit { it[Keys.KEEP_HIGHER_QUALITY_GOOGLE_PHOTOS] = enabled }
    }

    suspend fun setSkipDuplicatesOnGooglePhotos(enabled: Boolean) {
        context.galleryDataStore.edit { it[Keys.SKIP_DUPLICATES_GOOGLE_PHOTOS] = enabled }
    }

    suspend fun setAutoSyncGooglePhotosCheck(enabled: Boolean) {
        context.galleryDataStore.edit { it[Keys.AUTO_SYNC_GOOGLE_PHOTOS_CHECK] = enabled }
    }

    suspend fun setLastGooglePhotosSyncMillis(timestampMillis: Long) {
        context.galleryDataStore.edit { it[Keys.LAST_GOOGLE_PHOTOS_SYNC_MILLIS] = timestampMillis }
    }

    suspend fun setSyncStorageRetention(retention: SyncStorageRetention) {
        context.galleryDataStore.edit { it[Keys.SYNC_STORAGE_RETENTION] = retention.name }
    }

    suspend fun setGoogleDriveAccount(email: String, displayName: String) {
        context.galleryDataStore.edit {
            it[Keys.GOOGLE_DRIVE_ACCOUNT_EMAIL] = email
            it[Keys.GOOGLE_DRIVE_ACCOUNT_NAME] = displayName
        }
    }

    suspend fun setGoogleDriveFolderId(folderId: String) {
        context.galleryDataStore.edit { it[Keys.GOOGLE_DRIVE_FOLDER_ID] = folderId }
    }

    suspend fun recordGoogleDriveBackedUpSha256s(
        sha256s: Collection<String>,
        timestampMillis: Long
    ) {
        context.galleryDataStore.edit { prefs ->
            val current = prefs[Keys.GOOGLE_DRIVE_BACKED_UP_SHA256S] ?: emptySet()
            prefs[Keys.GOOGLE_DRIVE_BACKED_UP_SHA256S] = (current + sha256s)
                .filter { it.isNotBlank() }
                .toList()
                .takeLast(5000)
                .toSet()
            prefs[Keys.LAST_GOOGLE_DRIVE_BACKUP_MILLIS] = timestampMillis
        }
    }

    suspend fun clearGoogleDriveConnection() {
        context.galleryDataStore.edit {
            it.remove(Keys.GOOGLE_DRIVE_ACCOUNT_EMAIL)
            it.remove(Keys.GOOGLE_DRIVE_ACCOUNT_NAME)
            it.remove(Keys.GOOGLE_DRIVE_FOLDER_ID)
            it.remove(Keys.LAST_GOOGLE_DRIVE_BACKUP_MILLIS)
            it.remove(Keys.GOOGLE_DRIVE_BACKED_UP_SHA256S)
        }
    }

    suspend fun addExportedGooglePhotoRecords(newRecords: List<ExportedGooglePhotoRecord>) {
        if (newRecords.isEmpty()) return
        context.galleryDataStore.edit { prefs ->
            val existing = prefs[Keys.EXPORTED_GOOGLE_PHOTOS_RECORDS]?.let {
                ExportedGooglePhotoCodec.decode(it)
            } ?: emptyList()
            val mergedBySha = LinkedHashMap<String, ExportedGooglePhotoRecord>()
            for (rec in existing) {
                mergedBySha[rec.sha256] = rec
            }
            for (rec in newRecords) {
                val prev = mergedBySha[rec.sha256]
                if (prev == null || rec.sizeBytes >= prev.sizeBytes || rec.exportedAtMillis > prev.exportedAtMillis) {
                    mergedBySha[rec.sha256] = rec
                }
            }
            prefs[Keys.EXPORTED_GOOGLE_PHOTOS_RECORDS] =
                ExportedGooglePhotoCodec.encode(mergedBySha.values.toList())
        }
    }

    suspend fun setSmartQualityFilter(enabled: Boolean) {
        context.galleryDataStore.edit { it[Keys.SMART_QUALITY_FILTER] = enabled }
    }

    suspend fun setVaultPin(pin: String) {
        val salt = VaultPinCrypto.generateSaltHex()
        val hash = VaultPinCrypto.hashPin(pin, salt)
        context.galleryDataStore.edit {
            it[Keys.VAULT_PIN_SALT] = salt
            it[Keys.VAULT_PIN_HASH] = hash
        }
    }

    suspend fun clearVaultPin() {
        context.galleryDataStore.edit {
            it.remove(Keys.VAULT_PIN_SALT)
            it.remove(Keys.VAULT_PIN_HASH)
        }
    }
}
