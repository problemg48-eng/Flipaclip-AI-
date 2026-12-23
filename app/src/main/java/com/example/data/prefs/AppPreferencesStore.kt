package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.flipaclipDataStore: DataStore<Preferences> by preferencesDataStore(name = "flipaclip_prefs")

data class AppPreferences(
    val setupCompleted: Boolean = false,
    val themeMode: String = "DARK", // DARK, LIGHT, SYSTEM
    val language: String = "English",
    val hapticsEnabled: Boolean = true,
    val autosaveEnabled: Boolean = true,
    val defaultBrushType: String = "PEN",
    val defaultBrushSize: Float = 8f,
    val defaultBrushOpacity: Float = 1f,
    val defaultFps: Int = 12,
    val defaultAspectRatio: String = "16:9",
    val defaultOnionOpacity: Float = 0.35f,
    val showGridByDefault: Boolean = false,
    val exportLoopGif: Boolean = true
)

class AppPreferencesStore(private val context: Context) {
    private object Keys {
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val AUTOSAVE = booleanPreferencesKey("autosave_enabled")
        val DEFAULT_BRUSH_TYPE = stringPreferencesKey("default_brush_type")
        val DEFAULT_BRUSH_SIZE = floatPreferencesKey("default_brush_size")
        val DEFAULT_BRUSH_OPACITY = floatPreferencesKey("default_brush_opacity")
        val DEFAULT_FPS = intPreferencesKey("default_fps")
        val DEFAULT_ASPECT = stringPreferencesKey("default_aspect")
        val DEFAULT_ONION_OPACITY = floatPreferencesKey("default_onion_opacity")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val EXPORT_LOOP_GIF = booleanPreferencesKey("export_loop_gif")
    }

    val preferences: Flow<AppPreferences> = context.flipaclipDataStore.data.map { prefs ->
        AppPreferences(
            setupCompleted = prefs[Keys.SETUP_COMPLETED] ?: false,
            themeMode = prefs[Keys.THEME_MODE] ?: "DARK",
            language = prefs[Keys.LANGUAGE] ?: "English",
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            autosaveEnabled = prefs[Keys.AUTOSAVE] ?: true,
            defaultBrushType = prefs[Keys.DEFAULT_BRUSH_TYPE] ?: "PEN",
            defaultBrushSize = prefs[Keys.DEFAULT_BRUSH_SIZE] ?: 8f,
            defaultBrushOpacity = prefs[Keys.DEFAULT_BRUSH_OPACITY] ?: 1f,
            defaultFps = prefs[Keys.DEFAULT_FPS] ?: 12,
            defaultAspectRatio = prefs[Keys.DEFAULT_ASPECT] ?: "16:9",
            defaultOnionOpacity = prefs[Keys.DEFAULT_ONION_OPACITY] ?: 0.35f,
            showGridByDefault = prefs[Keys.SHOW_GRID] ?: false,
            exportLoopGif = prefs[Keys.EXPORT_LOOP_GIF] ?: true
        )
    }

    suspend fun setSetupCompleted(done: Boolean) {
        context.flipaclipDataStore.edit { it[Keys.SETUP_COMPLETED] = done }
    }

    suspend fun setThemeMode(mode: String) {
        context.flipaclipDataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setLanguage(language: String) {
        context.flipaclipDataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.flipaclipDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setAutosaveEnabled(enabled: Boolean) {
        context.flipaclipDataStore.edit { it[Keys.AUTOSAVE] = enabled }
    }

    suspend fun setDefaultBrushType(type: String) {
        context.flipaclipDataStore.edit { it[Keys.DEFAULT_BRUSH_TYPE] = type }
    }

    suspend fun setDefaultBrushSize(size: Float) {
        context.flipaclipDataStore.edit { it[Keys.DEFAULT_BRUSH_SIZE] = size }
    }

    suspend fun setDefaultBrushOpacity(opacity: Float) {
        context.flipaclipDataStore.edit { it[Keys.DEFAULT_BRUSH_OPACITY] = opacity }
    }

    suspend fun setDefaultFps(fps: Int) {
        context.flipaclipDataStore.edit { it[Keys.DEFAULT_FPS] = fps.coerceIn(1, 60) }
    }

    suspend fun setDefaultAspectRatio(aspect: String) {
        context.flipaclipDataStore.edit { it[Keys.DEFAULT_ASPECT] = aspect }
    }

    suspend fun setDefaultOnionOpacity(opacity: Float) {
        context.flipaclipDataStore.edit { it[Keys.DEFAULT_ONION_OPACITY] = opacity.coerceIn(0.05f, 0.9f) }
    }

    suspend fun setShowGridByDefault(show: Boolean) {
        context.flipaclipDataStore.edit { it[Keys.SHOW_GRID] = show }
    }

    suspend fun setExportLoopGif(loop: Boolean) {
        context.flipaclipDataStore.edit { it[Keys.EXPORT_LOOP_GIF] = loop }
    }
}
