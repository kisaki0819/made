package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.FloatingLyricsConfig
import com.example.model.SortOrder
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lingying_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val FILTER_SHORT_AUDIO = booleanPreferencesKey("filter_short_audio")
        val VIDEO_GRID_MODE = booleanPreferencesKey("video_grid_mode")
        val AUDIO_SORT = stringPreferencesKey("audio_sort")
        val VIDEO_SORT = stringPreferencesKey("video_sort")
        val FLOATING_DESKTOP_ENABLED = booleanPreferencesKey("floating_desktop_enabled")
        val FLOATING_INAPP_ENABLED = booleanPreferencesKey("floating_inapp_enabled")
        val FLOATING_FONT_SIZE = floatPreferencesKey("floating_font_size")
        val FLOATING_BG_ALPHA = floatPreferencesKey("floating_bg_alpha")
        val FLOATING_COLOR_PRESET = intPreferencesKey("floating_color_preset")
        val FLOATING_LOCKED = booleanPreferencesKey("floating_locked")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.DARK)
    }

    val filterShortAudio: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.FILTER_SHORT_AUDIO] ?: true
    }

    val videoGridMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.VIDEO_GRID_MODE] ?: true
    }

    val audioSortOrder: Flow<SortOrder> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.AUDIO_SORT] ?: SortOrder.DATE_DESC.name
        runCatching { SortOrder.valueOf(raw) }.getOrDefault(SortOrder.DATE_DESC)
    }

    val videoSortOrder: Flow<SortOrder> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.VIDEO_SORT] ?: SortOrder.DATE_DESC.name
        runCatching { SortOrder.valueOf(raw) }.getOrDefault(SortOrder.DATE_DESC)
    }

    val floatingLyricsConfig: Flow<FloatingLyricsConfig> = context.dataStore.data.map { prefs ->
        FloatingLyricsConfig(
            desktopEnabled = prefs[Keys.FLOATING_DESKTOP_ENABLED] ?: false,
            inAppEnabled = prefs[Keys.FLOATING_INAPP_ENABLED] ?: false,
            fontSizeSp = prefs[Keys.FLOATING_FONT_SIZE] ?: 16f,
            bgAlpha = prefs[Keys.FLOATING_BG_ALPHA] ?: 0.72f,
            colorPreset = prefs[Keys.FLOATING_COLOR_PRESET] ?: 0,
            locked = prefs[Keys.FLOATING_LOCKED] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setFilterShortAudio(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FILTER_SHORT_AUDIO] = enabled }
    }

    suspend fun setVideoGridMode(grid: Boolean) {
        context.dataStore.edit { it[Keys.VIDEO_GRID_MODE] = grid }
    }

    suspend fun setAudioSortOrder(order: SortOrder) {
        context.dataStore.edit { it[Keys.AUDIO_SORT] = order.name }
    }

    suspend fun setVideoSortOrder(order: SortOrder) {
        context.dataStore.edit { it[Keys.VIDEO_SORT] = order.name }
    }

    suspend fun updateFloatingLyricsConfig(transform: (FloatingLyricsConfig) -> FloatingLyricsConfig) {
        context.dataStore.edit { prefs ->
            val current = FloatingLyricsConfig(
                desktopEnabled = prefs[Keys.FLOATING_DESKTOP_ENABLED] ?: false,
                inAppEnabled = prefs[Keys.FLOATING_INAPP_ENABLED] ?: false,
                fontSizeSp = prefs[Keys.FLOATING_FONT_SIZE] ?: 16f,
                bgAlpha = prefs[Keys.FLOATING_BG_ALPHA] ?: 0.72f,
                colorPreset = prefs[Keys.FLOATING_COLOR_PRESET] ?: 0,
                locked = prefs[Keys.FLOATING_LOCKED] ?: false
            )
            val updated = transform(current)
            prefs[Keys.FLOATING_DESKTOP_ENABLED] = updated.desktopEnabled
            prefs[Keys.FLOATING_INAPP_ENABLED] = updated.inAppEnabled
            prefs[Keys.FLOATING_FONT_SIZE] = updated.fontSizeSp
            prefs[Keys.FLOATING_BG_ALPHA] = updated.bgAlpha
            prefs[Keys.FLOATING_COLOR_PRESET] = updated.colorPreset
            prefs[Keys.FLOATING_LOCKED] = updated.locked
        }
    }
}
