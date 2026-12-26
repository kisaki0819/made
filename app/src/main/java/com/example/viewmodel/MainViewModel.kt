package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.model.FloatingLyricsConfig
import com.example.model.LyricsApiConfig
import com.example.model.LyricsCandidate
import com.example.model.LyricsRecognitionUiState
import com.example.model.MediaFile
import com.example.model.MusicCategory
import com.example.model.PlaylistSummary
import com.example.model.ScanProgressState
import com.example.model.SortOrder
import com.example.model.ThemeMode
import com.example.model.UiCustomizationConfig
import com.example.model.VideoCategory
import com.example.player.AudioPlaybackUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MediaGroup(
    val key: String,
    val title: String,
    val subtitle: String,
    val coverUri: String?,
    val items: List<MediaFile>
)

class MainViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.repository
    private val preferences = container.preferences
    private val lyricsRecognition = container.lyricsRecognitionService
    val coordinator = container.playbackCoordinator

    val playbackState: StateFlow<AudioPlaybackUiState> = coordinator.state
    val floatingConfig: StateFlow<FloatingLyricsConfig> = coordinator.floatingConfig

    val uiCustomization: StateFlow<UiCustomizationConfig> = preferences.uiCustomization
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiCustomizationConfig())

    val lyricsApiConfig: StateFlow<LyricsApiConfig> = preferences.lyricsApiConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LyricsApiConfig())

    private val _lyricsRecognitionState = MutableStateFlow(LyricsRecognitionUiState())
    val lyricsRecognitionState: StateFlow<LyricsRecognitionUiState> = _lyricsRecognitionState.asStateFlow()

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

    val favoriteUris: StateFlow<Set<String>> = repository.favoriteUris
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
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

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

    // Grouped audio (for Artist / Album / Folder categories)
    val musicGroups: StateFlow<List<MediaGroup>> = combine(
        filteredAudio,
        musicCategory
    ) { list, category ->
        when (category) {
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

    fun resetLyricsRecognitionState() {
        _lyricsRecognitionState.value = LyricsRecognitionUiState()
    }

    fun autoMatchOnlineLyrics(track: MediaFile) {
        viewModelScope.launch {
            _lyricsRecognitionState.value = LyricsRecognitionUiState(
                isRecognizing = true,
                statusText = "正在从在线词库匹配「${track.title}」的同步歌词…"
            )
            val result = lyricsRecognition.matchOnlineLyrics(track)
            result.fold(
                onSuccess = { list ->
                    if (list.isEmpty()) {
                        _lyricsRecognitionState.value = LyricsRecognitionUiState(
                            errorMessage = "未找到精确匹配结果，可尝试修改关键词搜索，或使用「自接 AI 语音 API」直接听歌识词"
                        )
                    } else {
                        _lyricsRecognitionState.value = LyricsRecognitionUiState(
                            candidates = list,
                            statusText = "找到 ${list.size} 条匹配歌词"
                        )
                    }
                },
                onFailure = { e ->
                    _lyricsRecognitionState.value = LyricsRecognitionUiState(
                        errorMessage = e.message ?: "在线歌词匹配失败，请检查网络连接"
                    )
                }
            )
        }
    }

    fun searchOnlineLyrics(query: String, track: MediaFile) {
        viewModelScope.launch {
            _lyricsRecognitionState.value = LyricsRecognitionUiState(
                isRecognizing = true,
                statusText = "正在搜索「$query」…"
            )
            val result = lyricsRecognition.searchOnlineLyrics(query, track.durationMs / 1000.0)
            result.fold(
                onSuccess = { list ->
                    if (list.isEmpty()) {
                        _lyricsRecognitionState.value = LyricsRecognitionUiState(
                            errorMessage = "没有找到包含「$query」的歌词，建议简化歌名或去除括号后缀重试"
                        )
                    } else {
                        _lyricsRecognitionState.value = LyricsRecognitionUiState(candidates = list)
                    }
                },
                onFailure = { e ->
                    _lyricsRecognitionState.value = LyricsRecognitionUiState(
                        errorMessage = e.message ?: "歌词搜索失败，请检查网络"
                    )
                }
            )
        }
    }

    fun applyLyricsCandidate(track: MediaFile, candidate: LyricsCandidate) {
        val raw = candidate.bestLyrics
        if (raw.isBlank()) return
        viewModelScope.launch {
            repository.saveManualLyrics(track.uri, raw, 0L)
            if (coordinator.state.value.currentTrack?.uri == track.uri) {
                coordinator.loadLyricsForCurrentTrack()
            }
            _messages.tryEmit(
                if (candidate.hasSynced) "已同步匹配「${candidate.trackName}」的滚动歌词"
                else "已应用「${candidate.trackName}」纯文本歌词"
            )
        }
    }

    fun recognizeLyricsWithCustomApi(track: MediaFile, config: LyricsApiConfig) {
        viewModelScope.launch {
            _lyricsRecognitionState.value = LyricsRecognitionUiState(
                isRecognizing = true,
                statusText = "正在准备上传音频到自定义识别接口…"
            )
            val result = lyricsRecognition.transcribeAudioToLrc(track, config) { progress ->
                _lyricsRecognitionState.update { it.copy(statusText = progress) }
            }
            result.fold(
                onSuccess = { lrc ->
                    repository.saveManualLyrics(track.uri, lrc, 0L)
                    if (coordinator.state.value.currentTrack?.uri == track.uri) {
                        coordinator.loadLyricsForCurrentTrack()
                    }
                    _lyricsRecognitionState.value = LyricsRecognitionUiState(
                        statusText = "AI 听歌识词完成并已同步！",
                        lastRecognizedPreview = lrc.take(200)
                    )
                    _messages.tryEmit("AI 听歌识词完成，已生成同步歌词")
                },
                onFailure = { e ->
                    _lyricsRecognitionState.value = LyricsRecognitionUiState(
                        errorMessage = e.message ?: "API 识别失败，请检查接口地址、模型名与密钥"
                    )
                }
            )
        }
    }

    fun extractOfflineLyrics(track: MediaFile) {
        viewModelScope.launch {
            _lyricsRecognitionState.value = LyricsRecognitionUiState(
                isRecognizing = true,
                statusText = "正在离线解析音频内嵌歌词标签…"
            )
            val result = lyricsRecognition.extractOfflineLyrics(track)
            result.fold(
                onSuccess = { raw ->
                    repository.saveManualLyrics(track.uri, raw, 0L)
                    if (coordinator.state.value.currentTrack?.uri == track.uri) {
                        coordinator.loadLyricsForCurrentTrack()
                    }
                    _lyricsRecognitionState.value = LyricsRecognitionUiState(
                        statusText = "离线提取成功并已同步！"
                    )
                    _messages.tryEmit("已成功提取本地内嵌歌词")
                },
                onFailure = { e ->
                    _lyricsRecognitionState.value = LyricsRecognitionUiState(
                        errorMessage = e.message ?: "未找到内嵌歌词"
                    )
                }
            )
        }
    }

    fun setFilterShortAudio(enabled: Boolean) {
        viewModelScope.launch { preferences.setFilterShortAudio(enabled) }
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
