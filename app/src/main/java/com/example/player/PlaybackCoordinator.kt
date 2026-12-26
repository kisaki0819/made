package com.example.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.MediaRepository
import com.example.lyrics.LrcParser
import com.example.model.FloatingLyricsConfig
import com.example.model.MediaFile
import com.example.model.MediaStreamDetails
import com.example.model.ParsedLyrics
import com.example.model.RepeatMode
import com.example.model.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioPlaybackUiState(
    val currentTrack: MediaFile? = null,
    val queue: List<MediaFile> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val shuffleEnabled: Boolean = false,
    val lyrics: ParsedLyrics = ParsedLyrics(),
    val activeLyricIndex: Int = -1,
    val streamDetails: MediaStreamDetails = MediaStreamDetails(),
    val sleepTimer: SleepTimerState = SleepTimerState()
) {
    val currentLyricText: String
        get() = lyrics.lines.getOrNull(activeLyricIndex)?.text.orEmpty()

    val currentLyricTranslation: String?
        get() = lyrics.lines.getOrNull(activeLyricIndex)?.translation
}

class PlaybackCoordinator(
    private val context: Context,
    private val repository: MediaRepository,
    private val preferences: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(AudioPlaybackUiState())
    val state: StateFlow<AudioPlaybackUiState> = _state.asStateFlow()

    private val _floatingConfig = MutableStateFlow(FloatingLyricsConfig())
    val floatingConfig: StateFlow<FloatingLyricsConfig> = _floatingConfig.asStateFlow()

    private var mediaController: MediaController? = null
    private var isConnecting = false
    private var pendingQueue: Pair<List<MediaFile>, Int>? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var onExternalVideoSleepStop: (() -> Unit)? = null

    init {
        scope.launch {
            preferences.floatingLyricsConfig.collect { cfg ->
                _floatingConfig.value = cfg
            }
        }
    }

    fun ensureConnected() {
        if (mediaController != null || isConnecting) return
        isConnecting = true
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                isConnecting = false
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    attachListener(controller)
                    syncFromController(controller)
                    pendingQueue?.let { (tracks, index) ->
                        pendingQueue = null
                        playQueueInternal(controller, tracks, index)
                    }
                    startProgressTicker()
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun attachListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) {
                    startProgressTicker()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                syncFromController(controller)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val timer = _state.value.sleepTimer
                if (timer.isActive && timer.stopAfterCurrentTrack &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                ) {
                    controller.pause()
                    cancelSleepTimer()
                }
                syncFromController(controller)
                loadLyricsForCurrentTrack()
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                _state.update { it.copy(repeatMode = fromExoRepeat(repeatMode)) }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                _state.update { it.copy(playbackSpeed = playbackParameters.speed) }
            }
        })
    }

    fun playQueue(tracks: List<MediaFile>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        _state.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIndex,
                currentTrack = tracks[safeIndex]
            )
        }
        val controller = mediaController
        if (controller != null) {
            playQueueInternal(controller, tracks, safeIndex)
        } else {
            pendingQueue = tracks to safeIndex
            ensureConnected()
        }
    }

    private fun playQueueInternal(controller: MediaController, tracks: List<MediaFile>, startIndex: Int) {
        val mediaItems = tracks.map { track ->
            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
            track.albumArtUri?.let { metadataBuilder.setArtworkUri(Uri.parse(it)) }
            MediaItem.Builder()
                .setMediaId(track.uri)
                .setUri(Uri.parse(track.uri))
                .setMediaMetadata(metadataBuilder.build())
                .build()
        }
        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.repeatMode = toExoRepeat(_state.value.repeatMode)
        controller.setPlaybackSpeed(_state.value.playbackSpeed)
        controller.prepare()
        controller.play()
        loadLyricsForCurrentTrack()
        tracks.getOrNull(startIndex)?.let { track ->
            scope.launch { repository.recordPlayStarted(track.uri) }
        }
    }

    fun playNextInQueue(track: MediaFile) {
        val currentQueue = _state.value.queue.toMutableList()
        val controller = mediaController
        if (currentQueue.isEmpty() || controller == null) {
            playQueue(listOf(track), 0)
            return
        }
        val insertIdx = (_state.value.currentIndex + 1).coerceIn(0, currentQueue.size)
        currentQueue.add(insertIdx, track)
        _state.update { it.copy(queue = currentQueue) }

        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
        track.albumArtUri?.let { metadataBuilder.setArtworkUri(Uri.parse(it)) }
        val item = MediaItem.Builder()
            .setMediaId(track.uri)
            .setUri(Uri.parse(track.uri))
            .setMediaMetadata(metadataBuilder.build())
            .build()
        controller.addMediaItem(insertIdx, item)
    }

    fun skipToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekToDefaultPosition(index)
            controller.play()
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: run {
            ensureConnected()
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekToDefaultPosition(0)
            }
            controller.play()
        }
    }

    fun pauseForVideo() {
        mediaController?.let {
            if (it.isPlaying) it.pause()
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(clamped)
        updatePositionAndLyric(clamped)
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
            controller.play()
        } else if (controller.mediaItemCount > 0) {
            controller.seekToDefaultPosition(0)
            controller.play()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
            controller.play()
        } else if (controller.mediaItemCount > 0) {
            controller.seekToDefaultPosition(controller.mediaItemCount - 1)
            controller.play()
        }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
            RepeatMode.OFF -> RepeatMode.ALL
        }
        _state.update { it.copy(repeatMode = next) }
        mediaController?.repeatMode = toExoRepeat(next)
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffleEnabled
        _state.update { it.copy(shuffleEnabled = next) }
        mediaController?.shuffleModeEnabled = next
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        _state.update { it.copy(playbackSpeed = clamped) }
        mediaController?.setPlaybackSpeed(clamped)
    }

    fun updateLiveStreamDetails(details: MediaStreamDetails) {
        _state.update { it.copy(streamDetails = details) }
        val track = _state.value.currentTrack ?: return
        val sr = details.audioSampleRate.filter { it.isDigit() }.toIntOrNull() ?: 0
        val br = details.audioBitrate.filter { it.isDigit() }.toIntOrNull() ?: 0
        if (sr > 0 || br > 0) {
            scope.launch { repository.updateAudioSpecs(track.uri, br, sr) }
        }
    }

    fun loadLyricsForCurrentTrack() {
        val track = _state.value.currentTrack ?: return
        scope.launch {
            val parsed = repository.loadLyricsForTrack(track)
            val idx = LrcParser.findActiveIndex(parsed.lines, _state.value.positionMs, parsed.offsetMs)
            _state.update {
                it.copy(
                    lyrics = parsed,
                    activeLyricIndex = idx
                )
            }
        }
    }

    fun importLrcForCurrentTrack(lrcUri: Uri) {
        val track = _state.value.currentTrack ?: return
        scope.launch {
            val parsed = repository.importLrcFileForTrack(track.uri, lrcUri)
            val idx = LrcParser.findActiveIndex(parsed.lines, _state.value.positionMs, parsed.offsetMs)
            _state.update { it.copy(lyrics = parsed, activeLyricIndex = idx) }
        }
    }

    fun saveManualLyricsForCurrentTrack(rawText: String) {
        val track = _state.value.currentTrack ?: return
        val currentOffset = _state.value.lyrics.offsetMs
        scope.launch {
            val parsed = repository.saveManualLyrics(track.uri, rawText, currentOffset)
            val idx = LrcParser.findActiveIndex(parsed.lines, _state.value.positionMs, parsed.offsetMs)
            _state.update { it.copy(lyrics = parsed, activeLyricIndex = idx) }
        }
    }

    fun adjustLyricsOffset(deltaMs: Long) {
        val track = _state.value.currentTrack ?: return
        val newOffset = (_state.value.lyrics.offsetMs + deltaMs).coerceIn(-15_000L, 15_000L)
        val updatedLyrics = _state.value.lyrics.copy(offsetMs = newOffset)
        val idx = LrcParser.findActiveIndex(updatedLyrics.lines, _state.value.positionMs, newOffset)
        _state.update { it.copy(lyrics = updatedLyrics, activeLyricIndex = idx) }
        scope.launch { repository.updateLyricsOffset(track.uri, newOffset, updatedLyrics.rawText) }
    }

    // Sleep Timer (定时关闭)
    fun registerVideoSleepStopCallback(callback: (() -> Unit)?) {
        onExternalVideoSleepStop = callback
    }

    fun startSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        val totalMs = minutes * 60_000L
        _state.update {
            it.copy(
                sleepTimer = SleepTimerState(
                    isActive = true,
                    remainingMs = totalMs,
                    stopAfterCurrentTrack = false,
                    totalMinutesSelected = minutes
                )
            )
        }
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (isActive && remaining > 0L) {
                delay(1000L)
                remaining = (remaining - 1000L).coerceAtLeast(0L)
                _state.update { st ->
                    st.copy(sleepTimer = st.sleepTimer.copy(remainingMs = remaining))
                }
            }
            if (isActive) {
                // Smooth brief fade out before pausing, always restoring original volume even if cancelled mid-fade
                val ctrl = mediaController
                if (ctrl != null && ctrl.isPlaying) {
                    val originalVol = ctrl.volume
                    try {
                        for (step in 5 downTo 1) {
                            ctrl.volume = originalVol * (step / 5f)
                            delay(200L)
                        }
                        ctrl.pause()
                    } finally {
                        ctrl.volume = originalVol
                    }
                }
                onExternalVideoSleepStop?.invoke()
                cancelSleepTimer()
            }
        }
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        _state.update {
            it.copy(
                sleepTimer = SleepTimerState(
                    isActive = true,
                    remainingMs = 0L,
                    stopAfterCurrentTrack = true,
                    totalMinutesSelected = -1
                )
            )
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _state.update { it.copy(sleepTimer = SleepTimerState()) }
    }

    // Desktop Floating Lyrics control
    fun setDesktopFloatingLyrics(enabled: Boolean): Boolean {
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            return false
        }
        scope.launch {
            preferences.updateFloatingLyricsConfig { it.copy(desktopEnabled = enabled) }
        }
        val intent = Intent(context, FloatingLyricsService::class.java)
        if (enabled) {
            runCatching { context.startService(intent) }
        } else {
            runCatching { context.stopService(intent) }
        }
        return true
    }

    fun setInAppFloatingLyrics(enabled: Boolean) {
        scope.launch {
            preferences.updateFloatingLyricsConfig { it.copy(inAppEnabled = enabled) }
        }
    }

    fun updateFloatingLyricsStyle(transform: (FloatingLyricsConfig) -> FloatingLyricsConfig) {
        scope.launch {
            preferences.updateFloatingLyricsConfig(transform)
        }
    }

    private fun syncFromController(controller: MediaController) {
        val currentIdx = controller.currentMediaItemIndex
        val currentMediaId = controller.currentMediaItem?.mediaId
        var queue = _state.value.queue
        if (queue.isEmpty() && controller.mediaItemCount > 0) {
            queue = (0 until controller.mediaItemCount).map { idx ->
                val item = controller.getMediaItemAt(idx)
                val meta = item.mediaMetadata
                MediaFile(
                    uri = item.mediaId.ifBlank { item.localConfiguration?.uri?.toString().orEmpty() },
                    title = meta.title?.toString()?.ifBlank { "未知曲目" } ?: "未知曲目",
                    artist = meta.artist?.toString()?.ifBlank { "未知歌手" } ?: "未知歌手",
                    album = meta.albumTitle?.toString()?.ifBlank { "未知专辑" } ?: "未知专辑",
                    folderName = "本地音乐",
                    durationMs = if (idx == currentIdx) controller.duration.coerceAtLeast(0L) else 0L,
                    sizeBytes = 0L,
                    dateAddedSec = 0L,
                    mimeType = "audio/*",
                    extension = "",
                    isLossless = false,
                    kind = com.example.model.MediaKind.AUDIO,
                    albumArtUri = meta.artworkUri?.toString()
                )
            }
        }
        val matchedTrack = queue.getOrNull(currentIdx)
            ?: queue.firstOrNull { it.uri == currentMediaId }
            ?: _state.value.currentTrack
        val duration = controller.duration.takeIf { it > 0L } ?: matchedTrack?.durationMs ?: 0L
        val position = controller.currentPosition.coerceAtLeast(0L)
        val prevUri = _state.value.currentTrack?.uri

        _state.update { st ->
            st.copy(
                queue = queue,
                currentIndex = currentIdx,
                currentTrack = matchedTrack,
                isPlaying = controller.isPlaying,
                durationMs = duration,
                positionMs = position,
                repeatMode = fromExoRepeat(controller.repeatMode),
                shuffleEnabled = controller.shuffleModeEnabled,
                playbackSpeed = controller.playbackParameters.speed
            )
        }
        if (matchedTrack != null && matchedTrack.uri != prevUri) {
            scope.launch { repository.recordPlayStarted(matchedTrack.uri) }
            loadLyricsForCurrentTrack()
        }
        updatePositionAndLyric(position)
    }

    private fun startProgressTicker() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                val ctrl = mediaController
                if (ctrl != null) {
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    updatePositionAndLyric(pos, dur)
                    delay(if (ctrl.isPlaying) 80L else 300L)
                } else {
                    delay(300L)
                }
            }
        }
    }

    private fun updatePositionAndLyric(positionMs: Long, durationMs: Long = _state.value.durationMs) {
        val current = _state.value
        val newIdx = if (current.lyrics.isSynced) {
            LrcParser.findActiveIndex(current.lyrics.lines, positionMs, current.lyrics.offsetMs)
        } else {
            current.activeLyricIndex
        }
        if (current.positionMs != positionMs || current.activeLyricIndex != newIdx || current.durationMs != durationMs) {
            _state.update {
                it.copy(
                    positionMs = positionMs,
                    durationMs = durationMs,
                    activeLyricIndex = newIdx
                )
            }
        }
    }

    private fun toExoRepeat(mode: RepeatMode): Int = when (mode) {
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    }

    private fun fromExoRepeat(exoMode: Int): RepeatMode = when (exoMode) {
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        Player.REPEAT_MODE_OFF -> RepeatMode.OFF
        else -> RepeatMode.ALL
    }
}
