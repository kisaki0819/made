package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiTranslationProvider
import com.example.model.AppFontStyle
import com.example.model.CardSurfaceStyle
import com.example.model.ColorPaletteStyle
import com.example.model.CornerStyle
import com.example.model.CoverArtStyle
import com.example.model.EqualizerConfig
import com.example.model.EqualizerPreset
import com.example.model.FloatingLyricsConfig
import com.example.model.ListDensity
import com.example.model.LyricsApiConfig
import com.example.model.LyricsHighlightPreset
import com.example.model.MiniPlayerStyle
import com.example.model.MusicViewMode
import com.example.model.PlayerBgStyle
import com.example.model.RefreshRateMode
import com.example.model.SortOrder
import com.example.model.ThemeMode
import com.example.model.TranslationConfig
import com.example.model.TranslationEngineMode
import com.example.model.UiCustomizationConfig
import com.example.model.VideoViewMode
import com.example.model.VisualizerStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "lingying_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
        val APP_FONT = stringPreferencesKey("app_font")
        val LYRICS_FONT = stringPreferencesKey("lyrics_font")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val CORNER_STYLE = stringPreferencesKey("corner_style")
        val LIST_DENSITY = stringPreferencesKey("list_density")
        val COVER_ART_STYLE = stringPreferencesKey("cover_art_style")
        val PLAYER_BG_STYLE = stringPreferencesKey("player_bg_style")
        val VINYL_SPIN_SPEED = floatPreferencesKey("vinyl_spin_speed")
        val REFRESH_RATE_MODE = stringPreferencesKey("refresh_rate_mode")
        val AMBIENT_GLOW = floatPreferencesKey("ambient_glow")
        val LYRICS_FONT_SIZE = floatPreferencesKey("lyrics_font_size")
        val LYRICS_LINE_SPACING = floatPreferencesKey("lyrics_line_spacing")
        val LYRICS_HIGHLIGHT_PRESET = stringPreferencesKey("lyrics_highlight_preset")
        val LYRICS_CENTER_ALIGN = booleanPreferencesKey("lyrics_center_align")
        val SHOW_LYRICS_TRANSLATION = booleanPreferencesKey("show_lyrics_translation")
        val SHOW_QUALITY_BADGES = booleanPreferencesKey("show_quality_badges")
        val SHOW_QUICK_SHORTCUT_DECK = booleanPreferencesKey("show_quick_shortcut_deck")
        val VISUALIZER_STYLE = stringPreferencesKey("visualizer_style")
        val MINI_PLAYER_STYLE = stringPreferencesKey("mini_player_style")
        val CARD_SURFACE_STYLE = stringPreferencesKey("card_surface_style")
        val COVER_BORDER_GLOW = booleanPreferencesKey("cover_border_glow")

        val FILTER_SHORT_AUDIO = booleanPreferencesKey("filter_short_audio")
        val VIDEO_GRID_MODE = booleanPreferencesKey("video_grid_mode")
        val MUSIC_VIEW_MODE = stringPreferencesKey("music_view_mode")
        val VIDEO_VIEW_MODE = stringPreferencesKey("video_view_mode")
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

        val TRANSLATION_ENGINE_MODE = stringPreferencesKey("translation_engine_mode")
        val AUTO_RECOGNIZE_ALL_AUDIO = booleanPreferencesKey("auto_recognize_all_audio")
        val AUTO_TRANSLATE_FOREIGN_LYRICS = booleanPreferencesKey("auto_translate_foreign_lyrics")
        val TRANSLATION_PROVIDER = stringPreferencesKey("translation_provider")
        val TRANSLATION_BASE_URL = stringPreferencesKey("translation_base_url")
        val TRANSLATION_API_KEY = stringPreferencesKey("translation_api_key")
        val TRANSLATION_MODEL = stringPreferencesKey("translation_model")

        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val EQ_BASS_BOOST = intPreferencesKey("eq_bass_boost")
        val EQ_VIRTUALIZER = intPreferencesKey("eq_virtualizer")
    }

    private fun readUiConfig(prefs: Preferences): UiCustomizationConfig = UiCustomizationConfig(
        themeMode = parseEnum(prefs[Keys.THEME_MODE], ThemeMode.DARK),
        colorPalette = parseEnum(prefs[Keys.COLOR_PALETTE], ColorPaletteStyle.SAPPHIRE),
        customAccentArgb = prefs[Keys.CUSTOM_ACCENT_ARGB] ?: 0xFF38BDF8L,
        appFont = parseEnum(prefs[Keys.APP_FONT], AppFontStyle.NOTO_SANS_SC),
        lyricsFont = parseEnum(prefs[Keys.LYRICS_FONT], AppFontStyle.NOTO_SERIF_SC),
        fontScale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.25f),
        cornerStyle = parseEnum(prefs[Keys.CORNER_STYLE], CornerStyle.BALANCED),
        listDensity = parseEnum(prefs[Keys.LIST_DENSITY], ListDensity.STANDARD),
        coverArtStyle = parseEnum(prefs[Keys.COVER_ART_STYLE], CoverArtStyle.VINYL_DISC),
        playerBgStyle = parseEnum(prefs[Keys.PLAYER_BG_STYLE], PlayerBgStyle.AMBIENT_GRADIENT),
        vinylSpinSpeed = (prefs[Keys.VINYL_SPIN_SPEED] ?: 1.0f).coerceIn(0.4f, 2.0f),
        refreshRateMode = parseEnum(prefs[Keys.REFRESH_RATE_MODE], RefreshRateMode.HIGH_120HZ),
        ambientGlowIntensity = (prefs[Keys.AMBIENT_GLOW] ?: 0.85f).coerceIn(0.2f, 1.0f),
        lyricsFontSizeSp = (prefs[Keys.LYRICS_FONT_SIZE] ?: 21f).coerceIn(16f, 28f),
        lyricsLineSpacing = (prefs[Keys.LYRICS_LINE_SPACING] ?: 1.25f).coerceIn(1.0f, 1.8f),
        lyricsHighlightPreset = parseEnum(prefs[Keys.LYRICS_HIGHLIGHT_PRESET], LyricsHighlightPreset.PURE_WHITE),
        lyricsCenterAlign = prefs[Keys.LYRICS_CENTER_ALIGN] ?: true,
        showLyricsTranslation = prefs[Keys.SHOW_LYRICS_TRANSLATION] ?: true,
        showQualityBadges = prefs[Keys.SHOW_QUALITY_BADGES] ?: true,
        showQuickShortcutDeck = prefs[Keys.SHOW_QUICK_SHORTCUT_DECK] ?: true,
        visualizerStyle = parseEnum(prefs[Keys.VISUALIZER_STYLE], VisualizerStyle.GLOW_BARS),
        miniPlayerStyle = parseEnum(prefs[Keys.MINI_PLAYER_STYLE], MiniPlayerStyle.FLOATING_GLASS),
        cardSurfaceStyle = parseEnum(prefs[Keys.CARD_SURFACE_STYLE], CardSurfaceStyle.SOLID_TONAL),
        coverBorderGlow = prefs[Keys.COVER_BORDER_GLOW] ?: true
    )

    val uiCustomization: Flow<UiCustomizationConfig> = context.dataStore.data.map(::readUiConfig)

    val lyricsApiConfig: Flow<LyricsApiConfig> = context.dataStore.data.map { prefs ->
        LyricsApiConfig(
            baseUrl = prefs[Keys.LYRICS_API_BASE_URL] ?: "https://api.openai.com/v1",
            apiKey = prefs[Keys.LYRICS_API_KEY] ?: "",
            model = prefs[Keys.LYRICS_API_MODEL] ?: "whisper-1",
            language = prefs[Keys.LYRICS_API_LANGUAGE] ?: "zh"
        )
    }

    private fun readTranslationConfig(prefs: Preferences): TranslationConfig {
        val provider = parseEnum(prefs[Keys.TRANSLATION_PROVIDER], AiTranslationProvider.DEEPSEEK)
        return TranslationConfig(
            engineMode = parseEnum(prefs[Keys.TRANSLATION_ENGINE_MODE], TranslationEngineMode.AUTO_SMART),
            autoRecognizeAllAudio = prefs[Keys.AUTO_RECOGNIZE_ALL_AUDIO] ?: true,
            autoTranslateForeignLyrics = prefs[Keys.AUTO_TRANSLATE_FOREIGN_LYRICS] ?: true,
            provider = provider,
            baseUrl = prefs[Keys.TRANSLATION_BASE_URL] ?: provider.defaultBaseUrl,
            apiKey = prefs[Keys.TRANSLATION_API_KEY] ?: "",
            model = prefs[Keys.TRANSLATION_MODEL] ?: provider.defaultModel
        )
    }

    val translationConfig: Flow<TranslationConfig> = context.dataStore.data.map(::readTranslationConfig)

    private fun readEqualizerConfig(prefs: Preferences): EqualizerConfig {
        val preset = parseEnum(prefs[Keys.EQ_PRESET], EqualizerPreset.FLAT)
        val rawBands = prefs[Keys.EQ_BANDS]
            ?.split(",")
            ?.mapNotNull { it.trim().toFloatOrNull()?.coerceIn(-12f, 12f) }
            ?.takeIf { it.size == 5 }
            ?: preset.bandLevelsDb
        return EqualizerConfig(
            enabled = prefs[Keys.EQ_ENABLED] ?: false,
            preset = preset,
            bandLevelsDb = rawBands,
            bassBoostStrength = (prefs[Keys.EQ_BASS_BOOST] ?: 0).coerceIn(0, 100),
            virtualizerStrength = (prefs[Keys.EQ_VIRTUALIZER] ?: 0).coerceIn(0, 100)
        )
    }

    val equalizerConfig: Flow<EqualizerConfig> = context.dataStore.data.map(::readEqualizerConfig)

    val filterShortAudio: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.FILTER_SHORT_AUDIO] ?: true
    }

    val musicViewMode: Flow<MusicViewMode> = context.dataStore.data.map { prefs ->
        parseEnum(prefs[Keys.MUSIC_VIEW_MODE], MusicViewMode.LIST)
    }

    val videoViewMode: Flow<VideoViewMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.VIDEO_VIEW_MODE]
        if (!raw.isNullOrBlank()) {
            parseEnum(raw, VideoViewMode.GRID_2COL)
        } else {
            val legacyGrid = prefs[Keys.VIDEO_GRID_MODE] ?: true
            if (legacyGrid) VideoViewMode.GRID_2COL else VideoViewMode.LIST
        }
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
            val next = transform(readUiConfig(prefs))
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.COLOR_PALETTE] = next.colorPalette.name
            prefs[Keys.CUSTOM_ACCENT_ARGB] = next.customAccentArgb
            prefs[Keys.APP_FONT] = next.appFont.name
            prefs[Keys.LYRICS_FONT] = next.lyricsFont.name
            prefs[Keys.FONT_SCALE] = next.fontScale.coerceIn(0.85f, 1.25f)
            prefs[Keys.CORNER_STYLE] = next.cornerStyle.name
            prefs[Keys.LIST_DENSITY] = next.listDensity.name
            prefs[Keys.COVER_ART_STYLE] = next.coverArtStyle.name
            prefs[Keys.PLAYER_BG_STYLE] = next.playerBgStyle.name
            prefs[Keys.VINYL_SPIN_SPEED] = next.vinylSpinSpeed.coerceIn(0.4f, 2.0f)
            prefs[Keys.REFRESH_RATE_MODE] = next.refreshRateMode.name
            prefs[Keys.AMBIENT_GLOW] = next.ambientGlowIntensity.coerceIn(0.2f, 1.0f)
            prefs[Keys.LYRICS_FONT_SIZE] = next.lyricsFontSizeSp.coerceIn(16f, 28f)
            prefs[Keys.LYRICS_LINE_SPACING] = next.lyricsLineSpacing.coerceIn(1.0f, 1.8f)
            prefs[Keys.LYRICS_HIGHLIGHT_PRESET] = next.lyricsHighlightPreset.name
            prefs[Keys.LYRICS_CENTER_ALIGN] = next.lyricsCenterAlign
            prefs[Keys.SHOW_LYRICS_TRANSLATION] = next.showLyricsTranslation
            prefs[Keys.SHOW_QUALITY_BADGES] = next.showQualityBadges
            prefs[Keys.SHOW_QUICK_SHORTCUT_DECK] = next.showQuickShortcutDeck
            prefs[Keys.VISUALIZER_STYLE] = next.visualizerStyle.name
            prefs[Keys.MINI_PLAYER_STYLE] = next.miniPlayerStyle.name
            prefs[Keys.CARD_SURFACE_STYLE] = next.cardSurfaceStyle.name
            prefs[Keys.COVER_BORDER_GLOW] = next.coverBorderGlow
        }
    }

    suspend fun saveLyricsApiConfig(config: LyricsApiConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LYRICS_API_BASE_URL] = config.baseUrl.trim()
            prefs[Keys.LYRICS_API_KEY] = config.apiKey.trim()
            prefs[Keys.LYRICS_API_MODEL] = config.model.trim()
            prefs[Keys.LYRICS_API_LANGUAGE] = config.language.trim()
        }
    }

    suspend fun updateTranslationConfig(transform: (TranslationConfig) -> TranslationConfig) {
        context.dataStore.edit { prefs ->
            val next = transform(readTranslationConfig(prefs))
            prefs[Keys.TRANSLATION_ENGINE_MODE] = next.engineMode.name
            prefs[Keys.AUTO_RECOGNIZE_ALL_AUDIO] = next.autoRecognizeAllAudio
            prefs[Keys.AUTO_TRANSLATE_FOREIGN_LYRICS] = next.autoTranslateForeignLyrics
            prefs[Keys.TRANSLATION_PROVIDER] = next.provider.name
            prefs[Keys.TRANSLATION_BASE_URL] = next.baseUrl.trim()
            prefs[Keys.TRANSLATION_API_KEY] = next.apiKey.trim()
            prefs[Keys.TRANSLATION_MODEL] = next.model.trim()
        }
    }

    suspend fun updateEqualizerConfig(transform: (EqualizerConfig) -> EqualizerConfig) {
        context.dataStore.edit { prefs ->
            val next = transform(readEqualizerConfig(prefs))
            prefs[Keys.EQ_ENABLED] = next.enabled
            prefs[Keys.EQ_PRESET] = next.preset.name
            prefs[Keys.EQ_BANDS] = next.bandLevelsDb.take(5).joinToString(",") { String.format("%.1f", it.coerceIn(-12f, 12f)) }
            prefs[Keys.EQ_BASS_BOOST] = next.bassBoostStrength.coerceIn(0, 100)
            prefs[Keys.EQ_VIRTUALIZER] = next.virtualizerStrength.coerceIn(0, 100)
        }
    }

    suspend fun setFilterShortAudio(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FILTER_SHORT_AUDIO] = enabled }
    }

    suspend fun setMusicViewMode(mode: MusicViewMode) {
        context.dataStore.edit { it[Keys.MUSIC_VIEW_MODE] = mode.name }
    }

    suspend fun setVideoViewMode(mode: VideoViewMode) {
        context.dataStore.edit {
            it[Keys.VIDEO_VIEW_MODE] = mode.name
            it[Keys.VIDEO_GRID_MODE] = mode != VideoViewMode.LIST
        }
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
