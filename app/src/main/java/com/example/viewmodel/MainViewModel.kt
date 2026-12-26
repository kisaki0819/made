package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.lyrics.LrcParser
import com.example.lyrics.LyricsTranslationService
import com.example.model.AutoBatchLyricsProgress
import com.example.model.CustomSongCategory
import com.example.model.FloatingLyricsConfig
import com.example.model.LyricsApiConfig
import com.example.model.LyricsCandidate
import com.example.model.LyricsRecognitionUiState
import com.example.model.MediaFile
import com.example.model.MusicCategory
import com.example.model.OfflineLlmModelPreset
import com.example.model.OfflineLlmStatus
import com.example.model.OfflineModelMirror
import com.example.model.PlaylistSummary
import com.example.model.ScanProgressState
import com.example.model.SortOrder
import com.example.model.ThemeMode
import com.example.model.TranslationConfig
import com.example.model.UiCustomizationConfig
import com.example.model.VideoCategory
import com.example.player.AudioPlaybackUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MediaGroup(
    val key: String,
    val title: String,
    val subtitle: String,
    val coverUri: String?,
    val items: List<MediaFile>,
    val customCategoryId: Long? = null,
    val colorIndex: Int = 0
)

class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.repository
    private val preferences = container.preferences
    private val lyricsRecognition = container.lyricsRecognitionService
    private val lyricsTranslation = container.lyricsTranslationService
    private val offlineLlmManager = container.offlineLlmManager
    val coordinator = container.playbackCoordinator

    val playbackState: StateFlow<AudioPlaybackUiState> = coordinator.state
    val floatingConfig: StateFlow<FloatingLyricsConfig> = coordinator.floatingConfig
    val offlineLlmStatus: StateFlow<OfflineLlmStatus> = offlineLlmManager.status

    val uiCustomization: StateFlow<UiCustomizationConfig> = preferences.uiCustomization
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiCustomizationConfig())

    val lyricsApiConfig: StateFlow<LyricsApiConfig> = preferences.lyricsApiConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LyricsApiConfig())

    val translationConfig: StateFlow<TranslationConfig> = preferences.translationConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TranslationConfig())

    private val _lyricsRecognitionState = MutableStateFlow(LyricsRecognitionUiState())
    val lyricsRecognitionState: StateFlow<LyricsRecognitionUiState> = _lyricsRecognitionState.asStateFlow()

    private val _autoBatchProgress = MutableStateFlow(AutoBatchLyricsProgress())
    val autoBatchProgress: StateFlow<AutoBatchLyricsProgress> = _autoBatchProgress.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = preferences.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.DARK)

    val filterShortAudio: StateFlow<Boolean> = preferences.filterShortAudio
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val videoGridMode: StateFlow<Boolean> = preferences.videoGridMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val audioSortOrder: StateFlow<SortOrder> = preferences.audioSortOrder
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SortOrder.DATE_DESC)

    val videoSortOrder: StateFlow<SortOrder> = preferences.videoSortOrder
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SortOrder.DATE_DESC)

    val allAudio: StateFlow<List<MediaFile>> = repository.allAudio
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVideos: StateFlow<List<MediaFile>> = repository.allVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistSummary>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCategories: StateFlow<List<CustomSongCategory>> = repository.customCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val songCategoryIdsMap: StateFlow<Map<String, Set<Long>>> = repository.songCategoryIdsMap
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val favoriteUris: StateFlow<Set<String>> = repository.favoriteUris
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val savedLyricsUris: StateFlow<Set<String>> = repository.savedLyricsUris
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    // Music filters
    private val _musicCategory = MutableStateFlow(MusicCategory.ALL)
    val musicCategory: StateFlow<MusicCategory> = _musicCategory.asStateFlow()

    private val _musicSearchQuery = MutableStateFlow("")
    val musicSearchQuery: StateFlow<String> = _musicSearchQuery.asStateFlow()

    private val _selectedMusicGroupKey = MutableStateFlow<String?>(null)
    val selectedMusicGroupKey: StateFlow<String?> = _selectedMusicGroupKey.asStateFlow()

    // Video filters
    private val _videoCategory = MutableStateFlow(VideoCategory.ALL)
    val videoCategory: StateFlow<VideoCategory> = _videoCategory.asStateFlow()

    private val _videoSearchQuery = MutableStateFlow("")
    val videoSearchQuery: StateFlow<String> = _videoSearchQuery.asStateFlow()

    private val _selectedVideoGroupKey = MutableStateFlow<String?>(null)
    val selectedVideoGroupKey: StateFlow<String?> = _selectedVideoGroupKey.asStateFlow()

    // Scan status
    private val _scanState = MutableStateFlow(ScanProgressState())
    val scanState: StateFlow<ScanProgressState> = _scanState.asStateFlow()

    // User toast messages
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var batchAutoLyricsJob: Job? = null
    private val attemptedAutoUris = mutableSetOf<String>()
    private var hasTriggeredInitialAutoRecognize = false

    // Filtered & sorted audio list
    val filteredAudio: StateFlow<List<MediaFile>> = combine(
        allAudio,
        musicCategory,
        musicSearchQuery,
        audioSortOrder
    ) { list, category, query, sort ->
        val q = query.trim().lowercase()
        val queried = if (q.isEmpty()) list else list.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q) ||
                it.folderName.lowercase().contains(q) ||
                it.extension.lowercase().contains(q)
        }
        val categorized = when (category) {
            MusicCategory.LOSSLESS -> queried.filter { it.isLossless }
            MusicCategory.RECENT -> queried.sortedByDescending { it.dateAddedSec }
            else -> queried
        }
        sortMediaList(categorized, sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Grouped audio (for Custom / Artist / Album / Folder categories)
    val musicGroups: StateFlow<List<MediaGroup>> = combine(
        filteredAudio,
        musicCategory,
        customCategories,
        songCategoryIdsMap
    ) { list, category, customCats, catMap ->
        when (category) {
            MusicCategory.CUSTOM -> customCats.map { cat ->
                val matched = list.filter { track -> cat.id in (catMap[track.uri] ?: emptySet()) }
                MediaGroup(
                    key = "custom_${cat.id}",
                    title = cat.name,
                    subtitle = buildString {
                        append("${matched.size} 首歌曲")
                        if (cat.description.isNotBlank()) append(" · ${cat.description}")
                    },
                    coverUri = matched.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri ?: cat.coverUri,
                    items = matched,
                    customCategoryId = cat.id,
                    colorIndex = cat.colorIndex
                )
            }
            MusicCategory.ARTIST -> list.groupBy { it.artist }.map { (artist, items) ->
                MediaGroup(
                    key = artist,
                    title = artist,
                    subtitle = "${items.size} 首歌曲 · ${items.count { it.isLossless }} 首无损",
                    coverUri = items.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri,
                    items = items
                )
            }.sortedByDescending { it.items.size }
            MusicCategory.ALBUM -> list.groupBy { it.album }.map { (album, items) ->
                MediaGroup(
                    key = album,
                    title = album,
                    subtitle = "${items.firstOrNull()?.artist ?: "未知歌手"} · ${items.size} 首",
                    coverUri = items.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri,
                    items = items
                )
            }.sortedByDescending { it.items.size }
            MusicCategory.FOLDER -> list.groupBy { it.folderName }.map { (folder, items) ->
                MediaGroup(
                    key = folder,
                    title = folder,
                    subtitle = "${items.size} 首音频文件",
                    coverUri = items.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri,
                    items = items
                )
            }.sortedByDescending { it.items.size }
            else -> emptyList()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Filtered & sorted video list
    val filteredVideos: StateFlow<List<MediaFile>> = combine(
        allVideos,
        videoCategory,
        videoSearchQuery,
        videoSortOrder
    ) { list, category, query, sort ->
        val q = query.trim().lowercase()
        val queried = if (q.isEmpty()) list else list.filter {
            it.title.lowercase().contains(q) ||
                it.folderName.lowercase().contains(q) ||
                it.resolutionBadge.lowercase().contains(q)
        }
        val categorized = when (category) {
            VideoCategory.RECENT -> queried.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt }
            else -> queried
        }
        if (category == VideoCategory.RECENT) categorized else sortMediaList(categorized, sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Grouped videos (Folder / Resolution / Duration)
    val videoGroups: StateFlow<List<MediaGroup>> = combine(
        filteredVideos,
        videoCategory
    ) { list, category ->
        when (category) {
            VideoCategory.FOLDER -> list.groupBy { it.folderName }.map { (folder, items) ->
                MediaGroup(
                    key = folder,
                    title = folder,
                    subtitle = "${items.size} 个视频",
                    coverUri = items.firstOrNull()?.uri,
                    items = items
                )
            }.sortedByDescending { it.items.size }
            VideoCategory.RESOLUTION -> list.groupBy { it.resolutionBadge }.map { (res, items) ->
                MediaGroup(
                    key = res,
                    title = res,
                    subtitle = "${items.size} 个原画视频",
                    coverUri = items.firstOrNull()?.uri,
                    items = items
                )
            }.sortedByDescending { group ->
                when {
                    group.key.startsWith("4K") -> 4
                    group.key.startsWith("2K") -> 3
                    group.key.startsWith("1080") -> 2
                    group.key.startsWith("720") -> 1
                    else -> 0
                }
            }
            VideoCategory.DURATION -> list.groupBy { video ->
                when {
                    video.durationMs < 5 * 60_000L -> "短视频 (5分钟以内)"
                    video.durationMs <= 30 * 60_000L -> "中长视频 (5 - 30分钟)"
                    else -> "长片影剧 (30分钟以上)"
                }
            }.map { (bucket, items) ->
                MediaGroup(
                    key = bucket,
                    title = bucket,
                    subtitle = "${items.size} 个视频",
                    coverUri = items.firstOrNull()?.uri,
                    items = items
                )
            }
            else -> emptyList()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentPlayedMedia: StateFlow<List<MediaFile>> = repository.allMedia
        .combine(MutableStateFlow(Unit)) { list, _ ->
            list.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt }.take(50)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        coordinator.ensureConnected()
        viewModelScope.launch {
            repository.ensureBuiltInPlaylists()
            refreshDownloadedOfflineLanguages()
        }
        // Automatically recognize & translate all local audio tracks when the library loads
        viewModelScope.launch {
            allAudio.collect { tracks ->
                if (tracks.isNotEmpty() && !hasTriggeredInitialAutoRecognize) {
                    val cfg = preferences.translationConfig.first()
                    if (cfg.autoRecognizeAllAudio) {
                        hasTriggeredInitialAutoRecognize = true
                        startAutoRecognizeAllAudio(tracks, forceRetry = false)
                    }
                }
            }
        }
        // Also prioritize instant auto-recognition + translation whenever the playing track changes
        viewModelScope.launch {
            playbackState
                .map { it.currentTrack }
                .distinctUntilChanged { a, b -> a?.uri == b?.uri }
                .collect { track ->
                    if (track != null) {
                        autoProcessSingleTrackIfNeeded(track)
                    }
                }
        }
    }

    fun selectMusicCategory(category: MusicCategory) {
        _musicCategory.value = category
        _selectedMusicGroupKey.value = null
    }

    fun selectMusicGroup(groupKey: String?) {
        _selectedMusicGroupKey.value = groupKey
    }

    fun updateMusicSearch(query: String) {
        _musicSearchQuery.value = query
    }

    fun selectVideoCategory(category: VideoCategory) {
        _videoCategory.value = category
        _selectedVideoGroupKey.value = null
    }

    fun selectVideoGroup(groupKey: String?) {
        _selectedVideoGroupKey.value = groupKey
    }

    fun updateVideoSearch(query: String) {
        _videoSearchQuery.value = query
    }

    fun setAudioSortOrder(order: SortOrder) {
        viewModelScope.launch { preferences.setAudioSortOrder(order) }
    }

    fun setVideoSortOrder(order: SortOrder) {
        viewModelScope.launch { preferences.setVideoSortOrder(order) }
    }

    fun toggleVideoGridMode() {
        viewModelScope.launch { preferences.setVideoGridMode(!videoGridMode.value) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun updateUiCustomization(transform: (UiCustomizationConfig) -> UiCustomizationConfig) {
        viewModelScope.launch { preferences.updateUiCustomization(transform) }
    }

    fun saveLyricsApiConfig(config: LyricsApiConfig) {
        viewModelScope.launch {
            preferences.saveLyricsApiConfig(config)
            _messages.tryEmit("识别 API 配置已安全保存在本地")
        }
    }

    fun updateTranslationConfig(transform: (TranslationConfig) -> TranslationConfig) {
        viewModelScope.launch {
            preferences.updateTranslationConfig(transform)
        }
    }

    fun saveTranslationConfigWithToast(config: TranslationConfig) {
        viewModelScope.launch {
            preferences.updateTranslationConfig { config }
            _messages.tryEmit("歌词翻译与自动识词设置已保存")
        }
    }

    fun resetLyricsRecognitionState() {
        val currentOffline = _lyricsRecognitionState.value.downloadedOfflineLanguages
        _lyricsRecognitionState.value = LyricsRecognitionUiState(
            downloadedOfflineLanguages = currentOffline
        )
        refreshDownloadedOfflineLanguages()
    }

    fun refreshDownloadedOfflineLanguages() {
        viewModelScope.launch {
            val langs = lyricsTranslation.getDownloadedOfflineLanguages()
            _lyricsRecognitionState.update { it.copy(downloadedOfflineLanguages = langs) }
        }
    }

    fun downloadOfflineLanguagePack(langCode: String) {
        val langName = LyricsTranslationService.languageDisplayName(langCode)
        viewModelScope.launch {
            _lyricsRecognitionState.update {
                it.copy(
                    isTranslating = true,
                    errorMessage = null,
                    statusText = "正在下载「${langName} → 中文」离线翻译包（约 30MB）…"
                )
            }
            val result = lyricsTranslation.downloadOfflineLanguagePack(langCode)
            result.fold(
                onSuccess = {
                    val langs = lyricsTranslation.getDownloadedOfflineLanguages()
                    _lyricsRecognitionState.update {
                        it.copy(
                            isTranslating = false,
                            statusText = "「${langName}」离线翻译包已就绪，断网也能自动翻译！",
                            downloadedOfflineLanguages = langs
                        )
                    }
                    _messages.tryEmit("已下载「${langName}」本机离线翻译包")
                },
                onFailure = { e ->
                    _lyricsRecognitionState.update {
                        it.copy(
                            isTranslating = false,
                            errorMessage = e.message ?: "离线包下载失败，请检查网络连接后重试"
                        )
                    }
                }
            )
        }
    }

    fun deleteOfflineLanguagePack(langCode: String) {
        val langName = LyricsTranslationService.languageDisplayName(langCode)
        viewModelScope.launch {
            lyricsTranslation.deleteOfflineLanguagePack(langCode)
            refreshDownloadedOfflineLanguages()
            _messages.tryEmit("已移除「${langName}」离线翻译包")
        }
    }

    // Opt-in On-Device Offline LLM Management (Qwen2.5-0.5B / 1.5B / Custom .task)
    fun downloadOfflineLlmPreset(preset: OfflineLlmModelPreset, mirror: OfflineModelMirror) {
        viewModelScope.launch {
            val result = offlineLlmManager.downloadPresetModel(preset, mirror)
            result.fold(
                onSuccess = {
                    _messages.tryEmit("${preset.displayName} 下载完成，现可离线精翻外语歌词")
                },
                onFailure = { e ->
                    if (e !is kotlinx.coroutines.CancellationException) {
                        _messages.tryEmit(e.message ?: "离线大模型下载失败，可尝试切换下载源")
                    }
                }
            )
        }
    }

    fun cancelOfflineLlmDownload() {
        offlineLlmManager.cancelDownload()
        _messages.tryEmit("已取消离线大模型下载")
    }

    fun deleteOfflineLlmPreset(preset: OfflineLlmModelPreset) {
        viewModelScope.launch {
            offlineLlmManager.deletePresetModel(preset)
            _messages.tryEmit("已移除 ${preset.displayName}")
        }
    }

    fun importLocalOfflineLlmFile(uri: Uri) {
        viewModelScope.launch {
            val result = offlineLlmManager.importLocalModelFile(uri)
            result.fold(
                onSuccess = { name -> _messages.tryEmit("已导入端侧离线大模型：$name") },
                onFailure = { e -> _messages.tryEmit(e.message ?: "导入本地模型失败") }
            )
        }
    }

    fun deleteCustomOfflineLlm() {
        viewModelScope.launch {
            offlineLlmManager.deleteCustomImportedModel()
            _messages.tryEmit("已移除自定义本地大模型")
        }
    }

    /**
     * Automatically recognizes lyrics (and translates foreign lyrics to Chinese) for every audio file in the library.
     */
    fun triggerAutoRecognizeAllAudio(forceRetry: Boolean = false) {
        val list = allAudio.value
        if (list.isEmpty()) {
            _messages.tryEmit("当前本地音乐库为空，请先扫描本地音频")
            return
        }
        startAutoRecognizeAllAudio(list, forceRetry = forceRetry)
    }

    fun cancelAutoBatchLyrics() {
        batchAutoLyricsJob?.cancel()
        batchAutoLyricsJob = null
        _autoBatchProgress.update {
            it.copy(isRunning = false, statusNote = "已暂停自动识别")
        }
    }

    private fun startAutoRecognizeAllAudio(tracks: List<MediaFile>, forceRetry: Boolean) {
        if (batchAutoLyricsJob?.isActive == true) return
        if (forceRetry) attemptedAutoUris.clear()

        batchAutoLyricsJob = viewModelScope.launch(Dispatchers.IO) {
            val savedUris = repository.getSavedLyricsUris()
            val tCfg = preferences.translationConfig.first()

            val pending = tracks.filter { track ->
                val alreadySaved = track.uri in savedUris
                if (forceRetry) {
                    // When user explicitly requests a full pass, re-check missing lyrics OR foreign lyrics needing translation
                    !alreadySaved || (tCfg.autoTranslateForeignLyrics && track.uri !in attemptedAutoUris)
                } else {
                    !alreadySaved && track.uri !in attemptedAutoUris
                }
            }

            if (pending.isEmpty()) {
                if (forceRetry) {
                    _messages.tryEmit("所有本地音乐均已完成歌词识别")
                }
                return@launch
            }

            var matched = 0
            var translated = 0

            _autoBatchProgress.value = AutoBatchLyricsProgress(
                isRunning = true,
                totalCount = pending.size,
                processedCount = 0,
                matchedCount = 0,
                translatedCount = 0,
                statusNote = "正在自动识别全库歌词与外语翻译…"
            )

            pending.forEachIndexed { index, track ->
                if (!isActive) return@launch
                attemptedAutoUris.add(track.uri)

                _autoBatchProgress.update {
                    it.copy(
                        currentTitle = track.title,
                        processedCount = index + 1
                    )
                }

                // 1. Check existing saved / sibling / embedded lyrics first
                var rawLrc = repository.getRawLyricsForTrack(track)
                var fetchedOnline = false

                // 2. If still missing, query free online LRCLIB
                if (rawLrc.isNullOrBlank()) {
                    val best = lyricsRecognition.findBestAutoMatch(track)
                    if (best != null && best.bestLyrics.isNotBlank()) {
                        rawLrc = best.bestLyrics
                        fetchedOnline = true
                    }
                }

                if (!rawLrc.isNullOrBlank()) {
                    var finalLrc = rawLrc
                    val liveConfig = preferences.translationConfig.first()
                    if (liveConfig.autoTranslateForeignLyrics) {
                        val parsed = LrcParser.parse(finalLrc, 0L)
                        if (lyricsTranslation.needsChineseTranslation(parsed)) {
                            _autoBatchProgress.update {
                                it.copy(statusNote = "检测到外语歌词，正在自动翻译「${track.title}」…")
                            }
                            val trOutcome = lyricsTranslation.translateLyricsToBilingualLrc(
                                rawLrc = finalLrc,
                                config = liveConfig,
                                track = track
                            ).getOrNull()
                            if (trOutcome != null && !trOutcome.alreadyChinese) {
                                finalLrc = trOutcome.bilingualLrc
                                translated++
                            }
                        }
                    }

                    if (fetchedOnline || finalLrc != rawLrc || track.uri !in savedUris) {
                        repository.saveManualLyrics(track.uri, finalLrc, 0L)
                        matched++
                        if (coordinator.state.value.currentTrack?.uri == track.uri) {
                            coordinator.loadLyricsForCurrentTrack()
                        }
                    }
                }

                _autoBatchProgress.update {
                    it.copy(
                        matchedCount = matched,
                        translatedCount = translated,
                        statusNote = "已自动匹配 $matched 首 · 自动翻译 $translated 首"
                    )
                }
                // Gentle pacing so free online词库 stays fast and responsive
                delay(320L)
            }

            _autoBatchProgress.update {
                it.copy(
                    isRunning = false,
                    statusNote = "全库自动识词完成：匹配 $matched 首，翻译 $translated 首"
                )
            }
            if (matched > 0 || translated > 0) {
                _messages.tryEmit("自动识词完成：已匹配 $matched 首歌词，自动翻译 $translated 首外语歌曲")
            }
        }
    }

    private suspend fun autoProcessSingleTrackIfNeeded(track: MediaFile) {
        val cfg = preferences.translationConfig.first()
        if (!cfg.autoRecognizeAllAudio && !cfg.autoTranslateForeignLyrics) return
        if (track.uri in attemptedAutoUris) return

        var rawLrc = repository.getRawLyricsForTrack(track)
        var changed = false

        if (rawLrc.isNullOrBlank() && cfg.autoRecognizeAllAudio) {
            attemptedAutoUris.add(track.uri)
            val best = lyricsRecognition.findBestAutoMatch(track)
            if (best != null && best.bestLyrics.isNotBlank()) {
                rawLrc = best.bestLyrics
                changed = true
            }
        }

        if (!rawLrc.isNullOrBlank() && cfg.autoTranslateForeignLyrics) {
            val parsed = LrcParser.parse(rawLrc, 0L)
            if (lyricsTranslation.needsChineseTranslation(parsed)) {
                attemptedAutoUris.add(track.uri)
                val tr = lyricsTranslation.translateLyricsToBilingualLrc(
                    rawLrc = rawLrc,
                    config = cfg,
                    track = track
                ).getOrNull()
                if (tr != null && !tr.alreadyChinese) {
                    rawLrc = tr.bilingualLrc
                    changed = true
                }
            }
        }

        if (changed && !rawLrc.isNullOrBlank()) {
            repository.saveManualLyrics(track.uri, rawLrc, 0L)
            if (coordinator.state.value.currentTrack?.uri == track.uri) {
                coordinator.loadLyricsForCurrentTrack()
            }
        }
    }

    fun autoMatchOnlineLyrics(track: MediaFile) {
        viewModelScope.launch {
            _lyricsRecognitionState.update {
                it.copy(
                    isRecognizing = true,
                    errorMessage = null,
                    statusText = "正在从在线词库匹配「${track.title}」的同步歌词…"
                )
            }
            val result = lyricsRecognition.matchOnlineLyrics(track)
            result.fold(
                onSuccess = { list ->
                    if (list.isEmpty()) {
                        _lyricsRecognitionState.update {
                            it.copy(
                                isRecognizing = false,
                                errorMessage = "未找到精确匹配结果，可尝试修改关键词搜索，或使用「自接 AI 语音 API」直接听歌识词"
                            )
                        }
                    } else {
                        _lyricsRecognitionState.update {
                            it.copy(
                                isRecognizing = false,
                                candidates = list,
                                statusText = "找到 ${list.size} 条匹配歌词"
                            )
                        }
                    }
                },
                onFailure = { e ->
                    _lyricsRecognitionState.update {
                        it.copy(
                            isRecognizing = false,
                            errorMessage = e.message ?: "在线歌词匹配失败，请检查网络连接"
                        )
                    }
                }
            )
        }
    }

    fun searchOnlineLyrics(query: String, track: MediaFile) {
        viewModelScope.launch {
            _lyricsRecognitionState.update {
                it.copy(
                    isRecognizing = true,
                    errorMessage = null,
                    statusText = "正在搜索「$query」…"
                )
            }
            val result = lyricsRecognition.searchOnlineLyrics(query, track.durationMs / 1000.0)
            result.fold(
                onSuccess = { list ->
                    if (list.isEmpty()) {
                        _lyricsRecognitionState.update {
                            it.copy(
                                isRecognizing = false,
                                errorMessage = "没有找到包含「$query」的歌词，建议简化歌名或去除括号后缀重试"
                            )
                        }
                    } else {
                        _lyricsRecognitionState.update {
                            it.copy(isRecognizing = false, candidates = list)
                        }
                    }
                },
                onFailure = { e ->
                    _lyricsRecognitionState.update {
                        it.copy(
                            isRecognizing = false,
                            errorMessage = e.message ?: "歌词搜索失败，请检查网络"
                        )
                    }
                }
            )
        }
    }

    fun applyLyricsCandidate(track: MediaFile, candidate: LyricsCandidate) {
        val raw = candidate.bestLyrics
        if (raw.isBlank()) return
        viewModelScope.launch {
            var finalLrc = raw
            var usedOnlineHumanTrans = candidate.hasChineseTranslation
            val tCfg = preferences.translationConfig.first()
            if (!usedOnlineHumanTrans && tCfg.autoTranslateForeignLyrics) {
                val parsed = LrcParser.parse(raw, 0L)
                if (lyricsTranslation.needsChineseTranslation(parsed)) {
                    _messages.tryEmit("检测到外语歌词，正在查找全网双语译文或自动翻译…")
                    val tr = lyricsTranslation.translateLyricsToBilingualLrc(
                        rawLrc = raw,
                        config = tCfg,
                        track = track
                    ).getOrNull()
                    if (tr != null && !tr.alreadyChinese) {
                        finalLrc = tr.bilingualLrc
                    }
                }
            }
            repository.saveManualLyrics(track.uri, finalLrc, 0L)
            if (coordinator.state.value.currentTrack?.uri == track.uri) {
                coordinator.loadLyricsForCurrentTrack()
            }
            _messages.tryEmit(
                when {
                    usedOnlineHumanTrans -> "已同步「${candidate.trackName}」官方/人工双语中文歌词"
                    finalLrc != raw -> "已匹配「${candidate.trackName}」并自动生成双语翻译"
                    candidate.hasSynced -> "已同步匹配「${candidate.trackName}」的滚动歌词"
                    else -> "已应用「${candidate.trackName}」纯文本歌词"
                }
            )
        }
    }

    fun translateTrackLyrics(
        track: MediaFile,
        configOverride: TranslationConfig? = null,
        forceReTranslate: Boolean = true
    ) {
        viewModelScope.launch {
            val cfg = configOverride ?: preferences.translationConfig.first()
            if (configOverride != null) {
                preferences.updateTranslationConfig { configOverride }
            }

            _lyricsRecognitionState.update {
                it.copy(
                    isTranslating = true,
                    errorMessage = null,
                    statusText = "正在读取「${track.title}」歌词准备获取中文译文…"
                )
            }

            var rawLrc = repository.getRawLyricsForTrack(track)
            if (rawLrc.isNullOrBlank()) {
                _lyricsRecognitionState.update { it.copy(statusText = "当前歌曲暂无歌词，正在先搜索全网双语词库…") }
                val matched = lyricsRecognition.findBestAutoMatch(track)
                if (matched != null && matched.bestLyrics.isNotBlank()) {
                    rawLrc = matched.bestLyrics
                    if (matched.hasChineseTranslation) {
                        repository.saveManualLyrics(track.uri, rawLrc, 0L)
                        if (coordinator.state.value.currentTrack?.uri == track.uri) {
                            coordinator.loadLyricsForCurrentTrack()
                        }
                        val msg = "已直接从全网双语词库获取「${matched.trackName}」的人工中文译文！"
                        _lyricsRecognitionState.update {
                            it.copy(
                                isTranslating = false,
                                statusText = msg,
                                lastRecognizedPreview = rawLrc.take(260)
                            )
                        }
                        _messages.tryEmit(msg)
                        return@launch
                    }
                }
            }

            if (rawLrc.isNullOrBlank()) {
                _lyricsRecognitionState.update {
                    it.copy(
                        isTranslating = false,
                        errorMessage = "未找到该歌曲的原文歌词，请先使用「全网双语词库」或「AI 语音识词」获取原文后再翻译"
                    )
                }
                return@launch
            }

            val result = lyricsTranslation.translateLyricsToBilingualLrc(
                rawLrc = rawLrc,
                config = cfg,
                track = track,
                forceEvenIfTranslated = forceReTranslate
            ) { progress ->
                _lyricsRecognitionState.update { it.copy(statusText = progress) }
            }

            result.fold(
                onSuccess = { outcome ->
                    repository.saveManualLyrics(track.uri, outcome.bilingualLrc, 0L)
                    if (coordinator.state.value.currentTrack?.uri == track.uri) {
                        coordinator.loadLyricsForCurrentTrack()
                    }
                    refreshDownloadedOfflineLanguages()
                    val msg = if (outcome.alreadyChinese) {
                        "该曲目已是中文歌词，无需翻译"
                    } else {
                        "双语翻译完成（引擎：${outcome.engineUsedLabel}）"
                    }
                    _lyricsRecognitionState.update {
                        it.copy(
                            isTranslating = false,
                            statusText = msg,
                            lastRecognizedPreview = outcome.bilingualLrc.take(260)
                        )
                    }
                    _messages.tryEmit(msg)
                },
                onFailure = { e ->
                    _lyricsRecognitionState.update {
                        it.copy(
                            isTranslating = false,
                            errorMessage = e.message ?: "歌词翻译失败，请检查离线包或 AI 接口配置"
                        )
                    }
                }
            )
        }
    }

    fun recognizeLyricsWithCustomApi(track: MediaFile, config: LyricsApiConfig) {
        viewModelScope.launch {
            _lyricsRecognitionState.update {
                it.copy(
                    isRecognizing = true,
                    errorMessage = null,
                    statusText = "正在准备上传音频到自定义识别接口…"
                )
            }
            val result = lyricsRecognition.transcribeAudioToLrc(track, config) { progress ->
                _lyricsRecognitionState.update { it.copy(statusText = progress) }
            }
            result.fold(
                onSuccess = { lrc ->
                    repository.saveManualLyrics(track.uri, lrc, 0L)
                    if (coordinator.state.value.currentTrack?.uri == track.uri) {
                        coordinator.loadLyricsForCurrentTrack()
                    }
                    _lyricsRecognitionState.update {
                        it.copy(
                            isRecognizing = false,
                            statusText = "AI 听歌识词完成并已同步！",
                            lastRecognizedPreview = lrc.take(200)
                        )
                    }
                    _messages.tryEmit("AI 听歌识词完成，已生成同步歌词")
                },
                onFailure = { e ->
                    _lyricsRecognitionState.update {
                        it.copy(
                            isRecognizing = false,
                            errorMessage = e.message ?: "API 识别失败，请检查接口地址、模型名与密钥"
                        )
                    }
                }
            )
        }
    }

    fun extractOfflineLyrics(track: MediaFile) {
        viewModelScope.launch {
            _lyricsRecognitionState.update {
                it.copy(
                    isRecognizing = true,
                    errorMessage = null,
                    statusText = "正在离线解析音频内嵌歌词标签…"
                )
            }
            val result = lyricsRecognition.extractOfflineLyrics(track)
            result.fold(
                onSuccess = { raw ->
                    repository.saveManualLyrics(track.uri, raw, 0L)
                    if (coordinator.state.value.currentTrack?.uri == track.uri) {
                        coordinator.loadLyricsForCurrentTrack()
                    }
                    _lyricsRecognitionState.update {
                        it.copy(isRecognizing = false, statusText = "离线提取成功并已同步！")
                    }
                    _messages.tryEmit("已成功提取本地内嵌歌词")
                },
                onFailure = { e ->
                    _lyricsRecognitionState.update {
                        it.copy(
                            isRecognizing = false,
                            errorMessage = e.message ?: "未找到内嵌歌词"
                        )
                    }
                }
            )
        }
    }

    fun setFilterShortAudio(enabled: Boolean) {
        viewModelScope.launch { preferences.setFilterShortAudio(enabled) }
    }

    // Custom Song Category Management
    fun createCustomCategory(name: String, description: String = "", colorIndex: Int = 0) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createCustomCategory(name, description, colorIndex)
            _messages.tryEmit("已新建歌曲分类「${name.trim()}」")
        }
    }

    fun updateCustomCategory(categoryId: Long, name: String, description: String, colorIndex: Int) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.updateCustomCategory(categoryId, name, description, colorIndex)
            _messages.tryEmit("已更新分类「${name.trim()}」")
        }
    }

    fun deleteCustomCategory(categoryId: Long) {
        viewModelScope.launch {
            repository.deleteCustomCategory(categoryId)
            if (_selectedMusicGroupKey.value == "custom_$categoryId") {
                _selectedMusicGroupKey.value = null
            }
            _messages.tryEmit("已删除自定义分类")
        }
    }

    fun setSongCategories(mediaUri: String, categoryIds: Set<Long>) {
        viewModelScope.launch {
            repository.setSongCategories(mediaUri, categoryIds)
            _messages.tryEmit(if (categoryIds.isEmpty()) "已移出自定义分类" else "已更新歌曲所属分类 (${categoryIds.size})")
        }
    }

    fun addSongsToCategory(categoryId: Long, mediaUris: List<String>, categoryName: String) {
        if (mediaUris.isEmpty()) return
        viewModelScope.launch {
            repository.addSongsToCategory(categoryId, mediaUris)
            _messages.tryEmit("已将 ${mediaUris.size} 首歌曲归入「$categoryName」")
        }
    }

    fun removeSongFromCategory(categoryId: Long, mediaUri: String) {
        viewModelScope.launch {
            repository.removeSongFromCategory(categoryId, mediaUri)
        }
    }

    // Scanning Actions
    fun scanDeviceLibrary(silent: Boolean = false) {
        if (_scanState.value.isScanning) return
        viewModelScope.launch {
            _scanState.update { it.copy(isScanning = true, statusText = "正在扫描设备媒体库…") }
            val filterShort = preferences.filterShortAudio.first()
            val result = repository.scanDeviceMediaStore(filterShort) { status ->
                _scanState.update { it.copy(statusText = status) }
            }
            val losslessCount = result.audioItems.count { it.isLossless }
            _scanState.value = ScanProgressState(
                isScanning = false,
                statusText = "扫描完成",
                audioCount = result.audioItems.size,
                losslessCount = losslessCount,
                videoCount = result.videoItems.size,
                lrcCount = result.lrcMatchedCount
            )
            if (!silent) {
                _messages.tryEmit(
                    "已扫描 ${result.audioItems.size} 首音乐（${losslessCount} 首无损）、${result.videoItems.size} 个视频"
                )
            }
            val tCfg = preferences.translationConfig.first()
            if (tCfg.autoRecognizeAllAudio && result.audioItems.isNotEmpty()) {
                val refreshed = repository.allAudio.first()
                startAutoRecognizeAllAudio(refreshed, forceRetry = false)
            }
        }
    }

    fun scanSafFolder(treeUri: Uri) {
        if (_scanState.value.isScanning) return
        viewModelScope.launch {
            _scanState.update { it.copy(isScanning = true, statusText = "正在深度扫描所选目录…") }
            val result = repository.scanSafFolder(treeUri) { status ->
                _scanState.update { it.copy(statusText = status) }
            }
            val losslessCount = result.audioItems.count { it.isLossless }
            _scanState.value = ScanProgressState(
                isScanning = false,
                statusText = "文件夹扫描完成",
                audioCount = result.audioItems.size,
                losslessCount = losslessCount,
                videoCount = result.videoItems.size,
                lrcCount = result.lrcMatchedCount
            )
            _messages.tryEmit(
                "目录新增 ${result.audioItems.size} 首音乐、${result.videoItems.size} 个视频、匹配 ${result.lrcMatchedCount} 份歌词"
            )
            val tCfg = preferences.translationConfig.first()
            if (tCfg.autoRecognizeAllAudio && result.audioItems.isNotEmpty()) {
                val refreshed = repository.allAudio.first()
                startAutoRecognizeAllAudio(refreshed, forceRetry = false)
            }
        }
    }

    fun importMediaFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _scanState.update { it.copy(isScanning = true, statusText = "正在解析导入文件…") }
            val result = repository.importFiles(uris)
            _scanState.value = ScanProgressState(
                isScanning = false,
                statusText = "导入完成",
                audioCount = result.audioItems.size,
                losslessCount = result.audioItems.count { it.isLossless },
                videoCount = result.videoItems.size,
                lrcCount = 0
            )
            _messages.tryEmit("已导入 ${result.audioItems.size} 首音乐与 ${result.videoItems.size} 个视频")
            val tCfg = preferences.translationConfig.first()
            if (tCfg.autoRecognizeAllAudio && result.audioItems.isNotEmpty()) {
                val refreshed = repository.allAudio.first()
                startAutoRecognizeAllAudio(refreshed, forceRetry = false)
            }
        }
    }

    // Playback helpers
    fun playAudioTrack(list: List<MediaFile>, index: Int) {
        coordinator.playQueue(list, index)
    }

    fun playAllAudioShuffled(list: List<MediaFile>) {
        if (list.isEmpty()) return
        if (!coordinator.state.value.shuffleEnabled) {
            coordinator.toggleShuffle()
        }
        coordinator.playQueue(list.shuffled(), 0)
    }

    fun playNextInQueue(track: MediaFile) {
        coordinator.playNextInQueue(track)
        _messages.tryEmit("已将「${track.title}」加入下一首播放")
    }

    fun saveVideoProgress(mediaUri: String, positionMs: Long) {
        viewModelScope.launch {
            repository.recordPlaybackProgress(mediaUri, positionMs)
        }
    }

    fun recordMediaStarted(mediaUri: String) {
        viewModelScope.launch {
            repository.recordPlayStarted(mediaUri)
        }
    }

    // Playlist Management
    fun observePlaylistItems(playlistId: Long): Flow<List<MediaFile>> =
        repository.observePlaylistItems(playlistId)

    fun createPlaylist(name: String, description: String = "") {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createPlaylist(name, description)
            _messages.tryEmit("已创建播放列表「${name.trim()}」")
        }
    }

    fun renamePlaylist(playlistId: Long, name: String, description: String = "") {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, name, description)
            _messages.tryEmit("已更新播放列表信息")
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            _messages.tryEmit("已删除播放列表")
        }
    }

    fun addMediaToPlaylist(playlistId: Long, mediaUris: List<String>, playlistName: String) {
        viewModelScope.launch {
            repository.addToPlaylist(playlistId, mediaUris)
            _messages.tryEmit("已添加到「$playlistName」")
        }
    }

    fun removeMediaFromPlaylist(playlistId: Long, mediaUri: String) {
        viewModelScope.launch {
            repository.removeFromPlaylist(playlistId, mediaUri)
        }
    }

    fun movePlaylistItem(playlistId: Long, items: List<MediaFile>, fromIdx: Int, toIdx: Int) {
        if (fromIdx !in items.indices || toIdx !in items.indices) return
        val mutable = items.map { it.uri }.toMutableList()
        val moved = mutable.removeAt(fromIdx)
        mutable.add(toIdx, moved)
        viewModelScope.launch {
            repository.reorderPlaylistItems(playlistId, mutable)
        }
    }

    fun toggleFavorite(mediaUri: String) {
        viewModelScope.launch {
            val isFav = repository.toggleFavorite(mediaUri)
            _messages.tryEmit(if (isFav) "已收藏到「我喜欢的音乐」" else "已取消收藏")
        }
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    private fun sortMediaList(list: List<MediaFile>, sortOrder: SortOrder): List<MediaFile> = when (sortOrder) {
        SortOrder.DATE_DESC -> list.sortedByDescending { it.dateAddedSec }
        SortOrder.NAME_ASC -> list.sortedBy { it.title.lowercase() }
        SortOrder.DURATION_DESC -> list.sortedByDescending { it.durationMs }
        SortOrder.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
        SortOrder.LOSSLESS_FIRST -> list.sortedWith(
            compareByDescending<MediaFile> { it.isLossless }
                .thenByDescending { maxOf(it.width, it.height) }
                .thenByDescending { it.bitrateKbps }
        )
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
