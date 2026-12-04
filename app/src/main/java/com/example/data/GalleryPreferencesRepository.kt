package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val includeSubfolders: Boolean = true,
    val darkTheme: Boolean = false,
    val hdrViewingEnabled: Boolean = true,
    val loggerConfig: LoggerConfig = LoggerConfig(),
    val connectedTreeUris: Set<String> = emptySet(),
    val importedPhotoUris: Set<String> = emptySet(),
    val googlePhotosUris: Set<String> = emptySet()
)

class GalleryPreferencesRepository(private val context: Context) {

    private object Keys {
        val VIEW_MODE = stringPreferencesKey("view_mode")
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
            runCatching { AppLogCategory.valueOf(raw) }.getOrNull()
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

        GalleryPreferences(
            viewMode = viewMode,
            sortOrder = sortOrder,
            includeSubfolders = prefs[Keys.INCLUDE_SUBFOLDERS] ?: true,
            darkTheme = prefs[Keys.DARK_THEME] ?: false,
            hdrViewingEnabled = prefs[Keys.HDR_VIEWING_ENABLED] ?: true,
            loggerConfig = loggerConfig,
            connectedTreeUris = prefs[Keys.CONNECTED_TREE_URIS] ?: emptySet(),
            importedPhotoUris = prefs[Keys.IMPORTED_PHOTO_URIS] ?: emptySet(),
            googlePhotosUris = prefs[Keys.GOOGLE_PHOTOS_URIS] ?: emptySet()
        )
    }

    suspend fun setViewMode(mode: GalleryViewMode) {
        context.galleryDataStore.edit { it[Keys.VIEW_MODE] = mode.name }
    }

    suspend fun setSortOrder(order: SortOrder) {
        context.galleryDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setIncludeSubfolders(include: Boolean) {
        context.galleryDataStore.edit { it[Keys.INCLUDE_SUBFOLDERS] = include }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.galleryDataStore.edit { it[Keys.DARK_THEME] = dark }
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
}
