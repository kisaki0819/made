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
import com.example.model.ColorPaletteStyle
import com.example.model.CornerStyle
import com.example.model.CoverArtStyle
import com.example.model.FloatingLyricsConfig
import com.example.model.ListDensity
import com.example.model.LyricsApiConfig
import com.example.model.RefreshRateMode
import com.example.model.SortOrder
import com.example.model.ThemeMode
import com.example.model.UiCustomizationConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lingying_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val CORNER_STYLE = stringPreferencesKey("corner_style")
        val LIST_DENSITY = stringPreferencesKey("list_density")
        val COVER_ART_STYLE = stringPreferencesKey("cover_art_style")
        val REFRESH_RATE_MODE = stringPreferencesKey("refresh_rate_mode")
        val AMBIENT_GLOW = floatPreferencesKey("ambient_glow")
        val LYRICS_FONT_SIZE = floatPreferencesKey("lyrics_font_size")
        val LYRICS_CENTER_ALIGN = booleanPreferencesKey("lyrics_center_align")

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

        val LYRICS_API_BASE_URL = stringPreferencesKey("lyrics_api_base_url")
        val LYRICS_API_KEY = stringPreferencesKey("lyrics_api_key")
        val LYRICS_API_MODEL = stringPreferencesKey("lyrics_api_model")
        val LYRICS_API_LANGUAGE = stringPreferencesKey("lyrics_api_language")
    }

    val uiCustomization: Flow<UiCustomizationConfig> = context.dataStore.data.map { prefs ->
        UiCustomizationConfig(
            themeMode = parseEnum(prefs[Keys.THEME_MODE], ThemeMode.DARK),
            colorPalette = parseEnum(prefs[Keys.COLOR_PALETTE], ColorPaletteStyle.SAPPHIRE),
            cornerStyle = parseEnum(prefs[Keys.CORNER_STYLE], CornerStyle.BALANCED),
            listDensity = parseEnum(prefs[Keys.LIST_DENSITY], ListDensity.STANDARD),
            coverArtStyle = parseEnum(prefs[Keys.COVER_ART_STYLE], CoverArtStyle.VINYL_DISC),
            refreshRateMode = parseEnum(prefs[Keys.REFRESH_RATE_MODE], RefreshRateMode.HIGH_120HZ),
            ambientGlowIntensity = prefs[Keys.AMBIENT_GLOW] ?: 0.85f,
            lyricsFontSizeSp = prefs[Keys.LYRICS_FONT_SIZE] ?: 21f,
            lyricsCenterAlign = prefs[Keys.LYRICS_CENTER_ALIGN] ?: true
        )
    }

    val themeMode: Flow<ThemeMode> = uiCustomization.map { it.themeMode }

    val lyricsApiConfig: Flow<LyricsApiConfig> = context.dataStore.data.map { prefs ->
        LyricsApiConfig(
            baseUrl = prefs[Keys.LYRICS_API_BASE_URL] ?: "https://api.openai.com/v1",
            apiKey = prefs[Keys.LYRICS_API_KEY] ?: "",
            model = prefs[Keys.LYRICS_API_MODEL] ?: "whisper-1",
            language = prefs[Keys.LYRICS_API_LANGUAGE] ?: "zh"
        )
    }

    val filterShortAudio: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.FILTER_SHORT_AUDIO] ?: true
    }

    val videoGridMode: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.VIDEO_GRID_MODE] ?: true
    }

    val audioSortOrder: Flow<SortOrder> = context.dataStore.data.map { prefs ->
        parseEnum(prefs[Keys.AUDIO_SORT], SortOrder.DATE_DESC)
    }

    val videoSortOrder: Flow<SortOrder> = context.dataStore.data.map { prefs ->
        parseEnum(prefs[Keys.VIDEO_SORT], SortOrder.DATE_DESC)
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

    suspend fun updateUiCustomization(transform: (UiCustomizationConfig) -> UiCustomizationConfig) {
        context.dataStore.edit { prefs ->
            val current = UiCustomizationConfig(
                themeMode = parseEnum(prefs[Keys.THEME_MODE], ThemeMode.DARK),
                colorPalette = parseEnum(prefs[Keys.COLOR_PALETTE], ColorPaletteStyle.SAPPHIRE),
                cornerStyle = parseEnum(prefs[Keys.CORNER_STYLE], CornerStyle.BALANCED),
                listDensity = parseEnum(prefs[Keys.LIST_DENSITY], ListDensity.STANDARD),
                coverArtStyle = parseEnum(prefs[Keys.COVER_ART_STYLE], CoverArtStyle.VINYL_DISC),
                refreshRateMode = parseEnum(prefs[Keys.REFRESH_RATE_MODE], RefreshRateMode.HIGH_120HZ),
                ambientGlowIntensity = prefs[Keys.AMBIENT_GLOW] ?: 0.85f,
                lyricsFontSizeSp = prefs[Keys.LYRICS_FONT_SIZE] ?: 21f,
                lyricsCenterAlign = prefs[Keys.LYRICS_CENTER_ALIGN] ?: true
            )
            val next = transform(current)
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.COLOR_PALETTE] = next.colorPalette.name
            prefs[Keys.CORNER_STYLE] = next.cornerStyle.name
            prefs[Keys.LIST_DENSITY] = next.listDensity.name
            prefs[Keys.COVER_ART_STYLE] = next.coverArtStyle.name
            prefs[Keys.REFRESH_RATE_MODE] = next.refreshRateMode.name
            prefs[Keys.AMBIENT_GLOW] = next.ambientGlowIntensity
            prefs[Keys.LYRICS_FONT_SIZE] = next.lyricsFontSizeSp
            prefs[Keys.LYRICS_CENTER_ALIGN] = next.lyricsCenterAlign
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        updateUiCustomization { it.copy(themeMode = mode) }
    }

    suspend fun saveLyricsApiConfig(config: LyricsApiConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LYRICS_API_BASE_URL] = config.baseUrl.trim()
            prefs[Keys.LYRICS_API_KEY] = config.apiKey.trim()
            prefs[Keys.LYRICS_API_MODEL] = config.model.trim()
            prefs[Keys.LYRICS_API_LANGUAGE] = config.language.trim()
        }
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

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
