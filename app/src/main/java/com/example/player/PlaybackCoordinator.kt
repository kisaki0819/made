package com.example.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.MediaRepository
import com.example.lyrics.LrcParser
import com.example.model.EqualizerConfig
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
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val streamDetails: MediaStreamDetails = MediaStreamDetails(),
    val equalizerConfig: EqualizerConfig = EqualizerConfig()
) {
    val currentTrack: MediaFile?
        get() = queue.getOrNull(currentIndex)

    val currentLyricText: String
        get() = lyrics.lines.getOrNull(activeLyricIndex)?.text.orEmpty()

    val currentLyricTranslation: String?
        get() = lyrics.lines.getOrNull(activeLyricIndex)?.translation
}

@OptIn(UnstableApi::class)
class PlaybackCoordinator(
    private val context: Context,
    private val repository: MediaRepository,
    private val preferences: UserPreferencesRepository,
    private val audioEffectsController: AudioEffectsController
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(AudioPlaybackUiState())
    val state: StateFlow<AudioPlaybackUiState> = _state.asStateFlow()

    private val _floatingConfig = MutableStateFlow(FloatingLyricsConfig())
    val floatingConfig: StateFlow<FloatingLyricsConfig> = _floatingConfig.asStateFlow()

    private var mediaController: MediaController? = null
    private var isConnecting: Boolean = false
    private var pendingPlayRequest: Pair<List<MediaFile>, Int>? = null
    private var sleepTimerJob: Job? = null
    private var positionTickerJob: Job? = null
    private var lyricsLoadJob: Job? = null
    private var onExternalVideoSleepStop: (() -> Unit)? = null

    init {
        scope.launch {
            preferences.floatingLyricsConfig.collect { cfg ->
                _floatingConfig.value = cfg
                syncDesktopOverlayService(cfg)
            }
        }
        scope.launch {
            preferences.equalizerConfig.collect { eqCfg ->
                _state.update { it.copy(equalizerConfig = eqCfg) }
                audioEffectsController.applyConfig(eqCfg)
            }
        }
        startPositionTicker()
    }

    fun ensureConnected() {
        if (mediaController != null || isConnecting) return
        isConnecting = true
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        future.addListener(
            {
                isConnecting = false
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    attachPlayerListener(controller)
                    syncFromController(controller)
                    pendingPlayRequest?.let { (list, idx) ->
                        pendingPlayRequest = null
                        playQueue(list, idx)
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun registerVideoSleepStopCallback(callback: (() -> Unit)?) {
        onExternalVideoSleepStop = callback
    }

    fun updateEqualizerConfig(transform: (EqualizerConfig) -> EqualizerConfig) {
        scope.launch {
            preferences.updateEqualizerConfig(transform)
        }
    }

    fun playQueue(tracks: List<MediaFile>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        _state.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIdx,
                positionMs = 0L,
                durationMs = tracks[safeIdx].durationMs
            )
        }
        loadLyricsForCurrentTrack()

        val controller = mediaController
        if (controller == null) {
            pendingPlayRequest = tracks to safeIdx
            ensureConnected()
            return
        }

        val mediaItems = tracks.map { it.toMediaItem() }
        controller.setMediaItems(mediaItems, safeIdx, 0L)
        controller.prepare()
        controller.play()

        if (tracks[safeIdx].source != "EXTERNAL") {
            scope.launch(Dispatchers.IO) {
                repository.recordPlayStarted(tracks[safeIdx].uri)
            }
        }
    }

    fun playNextInQueue(track: MediaFile) {
        val currentQueue = _state.value.queue.toMutableList()
        val currentIndex = _state.value.currentIndex
        if (currentQueue.isEmpty() || currentIndex !in currentQueue.indices) {
            playQueue(listOf(track), 0)
            return
        }
        val insertIdx = (currentIndex + 1).coerceAtMost(currentQueue.size)
        currentQueue.add(insertIdx, track)
        _state.update { it.copy(queue = currentQueue) }
        mediaController?.addMediaItem(insertIdx, track.toMediaItem())
    }

    fun removeFromQueue(index: Int) {
        val currentQueue = _state.value.queue.toMutableList()
        if (index !in currentQueue.indices) return
        val wasCurrent = index == _state.value.currentIndex
        currentQueue.removeAt(index)

        if (currentQueue.isEmpty()) {
            mediaController?.stop()
            mediaController?.clearMediaItems()
            _state.update {
                it.copy(
                    queue = emptyList(),
                    currentIndex = -1,
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    lyrics = ParsedLyrics(),
                    activeLyricIndex = -1
                )
            }
            return
        }

        val nextIndex = when {
            index < _state.value.currentIndex -> (_state.value.currentIndex - 1).coerceIn(0, currentQueue.lastIndex)
            wasCurrent -> index.coerceIn(0, currentQueue.lastIndex)
            else -> _state.value.currentIndex.coerceIn(0, currentQueue.lastIndex)
        }
        _state.update {
            it.copy(
                queue = currentQueue,
                currentIndex = nextIndex,
                positionMs = if (wasCurrent) 0L else it.positionMs,
                durationMs = if (wasCurrent) currentQueue[nextIndex].durationMs else it.durationMs
            )
        }
        mediaController?.let { controller ->
            if (index < controller.mediaItemCount) {
                controller.removeMediaItem(index)
            }
        }
        if (wasCurrent) {
            loadLyricsForCurrentTrack()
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
                controller.seekTo(0L)
            }
            controller.play()
        }
    }

    fun pauseForVideo() {
        mediaController?.pause()
    }

    fun seekTo(positionMs: Long) {
        val safePos = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(safePos)
        updatePositionAndLyric(safePos)
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(0, 0L)
        }
        controller.play()
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 4000L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(controller.mediaItemCount - 1, 0L)
        }
        controller.play()
    }

    fun skipToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        val queue = _state.value.queue
        if (index !in queue.indices) return
        controller.seekTo(index, 0L)
        controller.play()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 3.0f)
        mediaController?.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
            RepeatMode.OFF -> RepeatMode.ALL
        }
        mediaController?.repeatMode = when (next) {
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        }
        _state.update { it.copy(repeatMode = next) }
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffleEnabled
        mediaController?.shuffleModeEnabled = next
        _state.update { it.copy(shuffleEnabled = next) }
    }

    fun startSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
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
                _state.update { current ->
                    current.copy(sleepTimer = current.sleepTimer.copy(remainingMs = remaining))
                }
            }
            if (isActive) {
                triggerSleepTimerStop()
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
                    totalMinutesSelected = 0
                )
            )
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _state.update { it.copy(sleepTimer = SleepTimerState()) }
    }

    private fun triggerSleepTimerStop() {
        mediaController?.pause()
        onExternalVideoSleepStop?.invoke()
        _state.update { it.copy(sleepTimer = SleepTimerState()) }
    }

    fun loadLyricsForCurrentTrack() {
        val track = _state.value.currentTrack ?: run {
            lyricsLoadJob?.cancel()
            _state.update { it.copy(lyrics = ParsedLyrics(), activeLyricIndex = -1) }
            return
        }
        val expectedUri = track.uri
        lyricsLoadJob?.cancel()
        lyricsLoadJob = scope.launch {
            val parsed = repository.loadLyricsForTrack(track)
            // Prevent stale disk load from overwriting a newer skipped track's lyrics
            if (_state.value.currentTrack?.uri != expectedUri) return@launch
            val activeIdx = LrcParser.findActiveIndex(parsed.lines, _state.value.positionMs, parsed.offsetMs)
            _state.update { it.copy(lyrics = parsed, activeLyricIndex = activeIdx) }
        }
    }

    fun importLrcForCurrentTrack(lrcUri: Uri) {
        val track = _state.value.currentTrack ?: return
        scope.launch {
            val parsed = repository.importLrcFileForTrack(track.uri, lrcUri)
            if (_state.value.currentTrack?.uri != track.uri) return@launch
            val activeIdx = LrcParser.findActiveIndex(parsed.lines, _state.value.positionMs, parsed.offsetMs)
            _state.update { it.copy(lyrics = parsed, activeLyricIndex = activeIdx) }
        }
    }

    fun saveManualLyricsForCurrentTrack(rawText: String) {
        val track = _state.value.currentTrack ?: return
        val offset = _state.value.lyrics.offsetMs
        scope.launch {
            val parsed = repository.saveManualLyrics(track.uri, rawText, offset)
            if (_state.value.currentTrack?.uri != track.uri) return@launch
            val activeIdx = LrcParser.findActiveIndex(parsed.lines, _state.value.positionMs, parsed.offsetMs)
            _state.update { it.copy(lyrics = parsed, activeLyricIndex = activeIdx) }
        }
    }

    fun adjustLyricsOffset(deltaMs: Long) {
        val track = _state.value.currentTrack ?: return
        val currentLyrics = _state.value.lyrics
        val newOffset = (currentLyrics.offsetMs + deltaMs).coerceIn(-15_000L, 15_000L)
        val updated = currentLyrics.copy(offsetMs = newOffset)
        val activeIdx = LrcParser.findActiveIndex(updated.lines, _state.value.positionMs, updated.offsetMs)
        _state.update { it.copy(lyrics = updated, activeLyricIndex = activeIdx) }
        scope.launch {
            repository.updateLyricsOffset(track.uri, newOffset, updated.rawText)
        }
    }

    fun setDesktopFloatingLyrics(enabled: Boolean): Boolean {
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            return false
        }
        scope.launch {
            preferences.updateFloatingLyricsConfig { it.copy(desktopEnabled = enabled) }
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

    private fun syncDesktopOverlayService(cfg: FloatingLyricsConfig) {
        val canDraw = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
        val intent = Intent(context, FloatingLyricsService::class.java)
        if (cfg.desktopEnabled && canDraw) {
            runCatching { context.startService(intent) }
        } else {
            runCatching { context.stopService(intent) }
        }
    }

    private fun attachPlayerListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val sleep = _state.value.sleepTimer
                if (sleep.isActive && sleep.stopAfterCurrentTrack &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                ) {
                    controller.pause()
                    _state.update { it.copy(sleepTimer = SleepTimerState()) }
                }
                val newIdx = controller.currentMediaItemIndex
                val queue = _state.value.queue
                if (newIdx in queue.indices) {
                    _state.update {
                        it.copy(
                            currentIndex = newIdx,
                            positionMs = 0L,
                            durationMs = controller.duration.takeIf { d -> d > 0 } ?: queue[newIdx].durationMs
                        )
                    }
                    loadLyricsForCurrentTrack()
                    scope.launch(Dispatchers.IO) {
                        repository.recordPlayStarted(queue[newIdx].uri)
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val dur = controller.duration.takeIf { it > 0 }
                    if (dur != null) {
                        _state.update { it.copy(durationMs = dur) }
                    }
                    extractAudioStreamDetails(controller)
                } else if (playbackState == Player.STATE_ENDED) {
                    if (_state.value.sleepTimer.isActive && _state.value.sleepTimer.stopAfterCurrentTrack) {
                        _state.update { it.copy(sleepTimer = SleepTimerState()) }
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                extractAudioStreamDetails(controller)
            }
        })
    }

    private fun syncFromController(controller: MediaController) {
        val repeat = when (controller.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_OFF -> RepeatMode.OFF
            else -> RepeatMode.ALL
        }
        _state.update {
            it.copy(
                isPlaying = controller.isPlaying,
                playbackSpeed = controller.playbackParameters.speed,
                repeatMode = repeat,
                shuffleEnabled = controller.shuffleModeEnabled,
                durationMs = controller.duration.takeIf { d -> d > 0 } ?: it.durationMs
            )
        }
    }

    private fun extractAudioStreamDetails(controller: MediaController) {
        val audioGroup = controller.currentTracks.groups.firstOrNull {
            it.type == C.TRACK_TYPE_AUDIO && it.isSelected
        } ?: return
        val format = (0 until audioGroup.length)
            .firstOrNull { audioGroup.isTrackSelected(it) }
            ?.let { audioGroup.getTrackFormat(it) }
            ?: return

        val codec = format.sampleMimeType?.substringAfter('/')?.uppercase()
            ?: format.codecs?.uppercase()
            ?: ""
        val sampleRate = if (format.sampleRate > 0) {
            String.format("%.1f kHz", format.sampleRate / 1000f)
        } else ""
        val channels = when (format.channelCount) {
            1 -> "单声道"
            2 -> "立体声 (2.0)"
            6 -> "5.1 环绕声"
            8 -> "7.1 环绕声"
            else -> if (format.channelCount > 0) "${format.channelCount} 声道" else ""
        }
        val bitrate = if (format.bitrate > 0) "${format.bitrate / 1000} kbps" else ""
        val bitDepth = when (format.pcmEncoding) {
            C.ENCODING_PCM_16BIT -> "16-bit"
            C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> "24-bit"
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> "32-bit"
            else -> ""
        }

        _state.update {
            it.copy(
                streamDetails = MediaStreamDetails(
                    audioCodec = codec,
                    audioChannels = channels,
                    audioSampleRate = sampleRate,
                    audioBitrate = bitrate,
                    audioBitDepth = bitDepth
                )
            )
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0 }
                    updatePositionAndLyric(pos, dur)
                }
                delay(if (mediaController?.isPlaying == true) 50L else 350L)
            }
        }
    }

    private fun updatePositionAndLyric(posMs: Long, durationOverride: Long? = null) {
        _state.update { current ->
            val activeIdx = LrcParser.findActiveIndex(current.lyrics.lines, posMs, current.lyrics.offsetMs)
            current.copy(
                positionMs = posMs,
                durationMs = durationOverride ?: current.durationMs,
                activeLyricIndex = activeIdx
            )
        }
    }

    private fun MediaFile.toMediaItem(): MediaItem {
        val meta = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .apply {
                if (!albumArtUri.isNullOrBlank()) {
                    setArtworkUri(Uri.parse(albumArtUri))
                }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(uri)
            .setUri(Uri.parse(uri))
            .setMediaMetadata(meta)
            .build()
    }
}
