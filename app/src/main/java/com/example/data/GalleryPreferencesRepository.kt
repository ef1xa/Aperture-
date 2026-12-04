package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
    val connectedTreeUris: Set<String> = emptySet(),
    val importedPhotoUris: Set<String> = emptySet()
)

class GalleryPreferencesRepository(private val context: Context) {

    private object Keys {
        val VIEW_MODE = stringPreferencesKey("view_mode")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val INCLUDE_SUBFOLDERS = booleanPreferencesKey("include_subfolders")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val HDR_VIEWING_ENABLED = booleanPreferencesKey("hdr_viewing_enabled")
        val CONNECTED_TREE_URIS = stringSetPreferencesKey("connected_tree_uris")
        val IMPORTED_PHOTO_URIS = stringSetPreferencesKey("imported_photo_uris")
    }

    val preferencesFlow: Flow<GalleryPreferences> = context.galleryDataStore.data.map { prefs ->
        val viewMode = prefs[Keys.VIEW_MODE]?.let { raw ->
            runCatching { GalleryViewMode.valueOf(raw) }.getOrNull()
        } ?: GalleryViewMode.GRID_STANDARD

        val sortOrder = prefs[Keys.SORT_ORDER]?.let { raw ->
            runCatching { SortOrder.valueOf(raw) }.getOrNull()
        } ?: SortOrder.NEWEST

        GalleryPreferences(
            viewMode = viewMode,
            sortOrder = sortOrder,
            includeSubfolders = prefs[Keys.INCLUDE_SUBFOLDERS] ?: true,
            darkTheme = prefs[Keys.DARK_THEME] ?: false,
            hdrViewingEnabled = prefs[Keys.HDR_VIEWING_ENABLED] ?: true,
            connectedTreeUris = prefs[Keys.CONNECTED_TREE_URIS] ?: emptySet(),
            importedPhotoUris = prefs[Keys.IMPORTED_PHOTO_URIS] ?: emptySet()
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
}
