package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.model.MediaFile
import com.example.model.MediaStreamDetails
import com.example.model.SleepTimerState
import com.example.model.TrackOption
import com.example.model.VideoResizeMode
import com.example.model.formatDuration
import com.example.ui.components.HighRefreshRateModalEffect
import com.example.ui.components.MediaSpecsDialog
import com.example.ui.components.Smooth120HzSlider
import com.example.ui.components.PlaybackSpeedSheet
import com.example.ui.theme.TechMonoFontFamily
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoPlayerScreen(
    videos: List<MediaFile>,
    startIndex: Int,
    sleepTimer: SleepTimerState,
    onRegisterSleepCallback: ((() -> Unit)?) -> Unit,
    onOpenSleepTimerSheet: () -> Unit,
    onSaveProgress: (String, Long) -> Unit,
    onRecordStarted: (String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var currentIndex by remember { mutableIntStateOf(startIndex.coerceIn(0, (videos.lastIndex).coerceAtLeast(0))) }
    val currentVideo = videos.getOrNull(currentIndex)

    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(currentVideo?.durationMs ?: 0L) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var resizeMode by remember { mutableStateOf(VideoResizeMode.FIT) }
    var isLandscape by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var hudVisible by remember { mutableStateOf(true) }
    var hudInteractionTick by remember { mutableIntStateOf(0) }

    var isLongPressFastForward by remember { mutableStateOf(false) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showTracksSheet by remember { mutableStateOf(false) }
    var showSpecsDialog by remember { mutableStateOf(false) }

    var streamDetails by remember { mutableStateOf(MediaStreamDetails()) }
    var availableTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }

    val exoPlayer = remember(context) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build().apply {
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                videoChangeFrameRateStrategy = C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF
                val mediaItems = videos.map { v ->
                    MediaItem.Builder()
                        .setMediaId(v.uri)
                        .setUri(Uri.parse(v.uri))
                        .build()
                }
                val initialVideo = videos.getOrNull(currentIndex)
                val startPos = initialVideo?.lastPositionMs ?: 0L
                val resumePos = if (startPos > 5000L && startPos < (initialVideo?.durationMs ?: 0L) - 5000L) {
                    startPos
                } else 0L
                setMediaItems(mediaItems, currentIndex, resumePos)
                prepare()
                playWhenReady = true
            }
    }

    val latestVideo by rememberUpdatedState(currentVideo)
    var savedOnExit by remember { mutableStateOf(false) }

    fun saveCurrentVideoProgressOnce() {
        if (!savedOnExit) {
            savedOnExit = true
            val activeVid = videos.getOrNull(exoPlayer.currentMediaItemIndex) ?: latestVideo
            if (activeVid != null && activeVid.source != "EXTERNAL") {
                onSaveProgress(activeVid.uri, exoPlayer.currentPosition.coerceAtLeast(0L))
            }
        }
    }

    fun exitPlayer() {
        saveCurrentVideoProgressOnce()
        onClose()
    }

    BackHandler { exitPlayer() }

    // Hide system bars for true immersive original-quality viewing & restore brightness on exit
    DisposableEffect(activity, view) {
        val window = activity?.window
        val initialBrightness = window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        controller?.apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onRegisterSleepCallback { exoPlayer.pause() }

        onDispose {
            onRegisterSleepCallback(null)
            saveCurrentVideoProgressOnce()
            exoPlayer.release()
            window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = initialBrightness
                win.attributes = lp
            }
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // Listen to ExoPlayer events & extract real original stream quality + audio/subtitle tracks
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val idx = exoPlayer.currentMediaItemIndex
                if (idx in videos.indices) {
                    currentIndex = idx
                    val vid = videos[idx]
                    if (vid.source != "EXTERNAL") {
                        onRecordStarted(vid.uri)
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                streamDetails = extractStreamDetails(exoPlayer)
                availableTracks = extractTrackOptions(tracks)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    streamDetails = extractStreamDetails(exoPlayer)
                    availableTracks = extractTrackOptions(exoPlayer.currentTracks)
                }
            }
        }
        exoPlayer.addListener(listener)
        currentVideo?.let { onRecordStarted(it.uri) }
        onDispose { exoPlayer.removeListener(listener) }
    }

    // Progress & periodic resume-position persistence
    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.duration > 0L) durationMs = exoPlayer.duration
            tick++
            if (tick % 10 == 0 && isPlaying) {
                videos.getOrNull(currentIndex)?.let { onSaveProgress(it.uri, positionMs) }
            }
            delay(300L)
        }
    }

    // Auto-hide HUD after 4s of inactivity while playing
    LaunchedEffect(hudVisible, hudInteractionTick, isPlaying, isLocked) {
        if (hudVisible && isPlaying) {
            delay(4000L)
            hudVisible = false
        }
    }

    var isDraggingSeek by remember { mutableStateOf(false) }
    var dragSeekFraction by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isLocked) {
                detectTapGestures(
                    onTap = {
                        hudVisible = !hudVisible
                        hudInteractionTick++
                    },
                    onDoubleTap = { offset ->
                        if (isLocked) return@detectTapGestures
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        when {
                            offset.x < w * 0.3f -> {
                                val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                                exoPlayer.seekTo(target)
                                gestureHudText = "快退 10 秒"
                            }
                            offset.x > w * 0.7f -> {
                                val target = (exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs)
                                exoPlayer.seekTo(target)
                                gestureHudText = "快进 10 秒"
                            }
                            else -> {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            }
                        }
                        hudInteractionTick++
                    },
                    onLongPress = {
                        if (!isLocked) {
                            isLongPressFastForward = true
                            exoPlayer.setPlaybackSpeed(2.0f)
                        }
                    },
                    onPress = {
                        tryAwaitRelease()
                        if (isLongPressFastForward) {
                            isLongPressFastForward = false
                            exoPlayer.setPlaybackSpeed(playbackSpeed)
                        }
                    }
                )
            }
            .pointerInput(isLocked) {
                var dragMode = 0 // 0=none, 1=seek, 2=brightness, 3=volume
                var startX = 0f
                var startPosMs = 0L
                var seekTargetMs = 0L
                var startBrightness = 0.5f
                var startVolume = 0
                var volumeAccum = 0f
                val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

                detectDragGestures(
                    onDragStart = { offset ->
                        if (isLocked) return@detectDragGestures
                        dragMode = 0
                        startX = offset.x
                        startPosMs = exoPlayer.currentPosition
                        seekTargetMs = startPosMs
                        val attrs = activity?.window?.attributes
                        startBrightness = (attrs?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f)
                        startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        volumeAccum = startVolume.toFloat()
                    },
                    onDragEnd = {
                        if (dragMode == 1 && !isLocked) {
                            exoPlayer.seekTo(seekTargetMs)
                        }
                        dragMode = 0
                        gestureHudText = null
                    },
                    onDragCancel = {
                        dragMode = 0
                        gestureHudText = null
                    },
                    onDrag = { change, dragAmount ->
                        if (isLocked) return@detectDragGestures
                        change.consume()
                        if (dragMode == 0) {
                            dragMode = if (abs(dragAmount.x) > abs(dragAmount.y)) {
                                1
                            } else if (startX < size.width / 2f) {
                                2
                            } else {
                                3
                            }
                        }
                        when (dragMode) {
                            1 -> {
                                val deltaMs = (dragAmount.x / size.width.coerceAtLeast(1) * 90_000f).toLong()
                                seekTargetMs = (seekTargetMs + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(1L))
                                gestureHudText = "${formatDuration(seekTargetMs)} / ${formatDuration(durationMs)}"
                            }
                            2 -> {
                                val delta = -dragAmount.y / (size.height.coerceAtLeast(1) * 0.7f)
                                startBrightness = (startBrightness + delta).coerceIn(0.05f, 1.0f)
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    lp.screenBrightness = startBrightness
                                    win.attributes = lp
                                }
                                gestureHudText = "亮度 ${(startBrightness * 100).roundToInt()}%"
                            }
                            3 -> {
                                val delta = -dragAmount.y / (size.height.coerceAtLeast(1) * 0.7f) * maxVolume
                                volumeAccum = (volumeAccum + delta).coerceIn(0f, maxVolume.toFloat())
                                val newVol = volumeAccum.roundToInt().coerceIn(0, maxVolume)
                                if (newVol != startVolume) {
                                    startVolume = newVol
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
                                }
                                gestureHudText = "音量 ${(newVol * 100 / maxVolume)}%"
                            }
                        }
                    }
                )
            }
    ) {
        // Original-Quality Hardware Surface via Media3 PlayerView
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { playerView ->
                playerView.resizeMode = when (resizeMode) {
                    VideoResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    VideoResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    VideoResizeMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Gesture / 2.0x Fast-Forward Feedback Pill
        val activeToast = if (isLongPressFastForward) "2.0x 快进播放中" else gestureHudText
        LaunchedEffect(gestureHudText) {
            val text = gestureHudText
            if (text != null && (text.startsWith("快") || text.startsWith("画面"))) {
                delay(1000L)
                gestureHudText = null
            }
        }
        AnimatedVisibility(
            visible = activeToast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val icon = when {
                        activeToast?.startsWith("亮度") == true -> Icons.Rounded.BrightnessHigh
                        activeToast?.startsWith("音量") == true -> Icons.AutoMirrored.Rounded.VolumeUp
                        else -> Icons.Rounded.FastForward
                    }
                    Icon(icon, contentDescription = null, tint = Color(0xFFFFCA61), modifier = Modifier.size(18.dp))
                    Text(
                        text = activeToast.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = TechMonoFontFamily)
                    )
                }
            }
        }

        // Screen Lock Overlay Button
        AnimatedVisibility(
            visible = hudVisible && isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 24.dp)
        ) {
            Surface(
                onClick = {
                    isLocked = false
                    hudInteractionTick++
                },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.7f),
                modifier = Modifier.testTag("video_unlock_button")
            ) {
                Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Lock, contentDescription = "解锁屏幕", tint = Color(0xFFFFCA61))
                }
            }
        }

        // Immersive Material 3 Video Controls Overlay
        AnimatedVisibility(
            visible = hudVisible && !isLocked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Gradient Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent))
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { exitPlayer() },
                        modifier = Modifier.testTag("video_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "退出播放", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentVideo?.title ?: "本地原画视频",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = Color(0xFFFFCA61).copy(alpha = 0.25f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = streamDetails.videoResolution.ifBlank { currentVideo?.resolutionBadge ?: "原画" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFDF94),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            if (streamDetails.videoCodec.isNotBlank()) {
                                Text(
                                    text = "${streamDetails.videoCodec} ${streamDetails.videoFrameRate}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                    VideoHudIconLabelButton(
                        icon = Icons.Rounded.Subtitles,
                        label = "音轨字幕",
                        onClick = { showTracksSheet = true }
                    )
                    VideoHudIconLabelButton(
                        icon = Icons.Rounded.Timer,
                        label = if (sleepTimer.isActive) "计时中" else "定时",
                        tint = if (sleepTimer.isActive) Color(0xFFFFCA61) else Color.White,
                        onClick = onOpenSleepTimerSheet
                    )
                    VideoHudIconLabelButton(
                        icon = Icons.Rounded.Info,
                        label = "原画参数",
                        onClick = { showSpecsDialog = true }
                    )
                    VideoHudIconLabelButton(
                        icon = Icons.Rounded.LockOpen,
                        label = "锁屏",
                        onClick = { isLocked = true },
                        modifier = Modifier.testTag("video_lock_button")
                    )
                }

                // Bottom Gradient Control Deck
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)))
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .align(Alignment.BottomCenter)
                ) {
                    Text(
                        text = "手势提示：左滑调亮度 · 右滑调音量 · 横滑快进退 · 长按 2.0x 加速",
                        fontSize = 10.5.sp,
                        color = Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.padding(bottom = 2.dp)
                    )

                    val safeDuration = durationMs.coerceAtLeast(1L)
                    val shownPos = if (isDraggingSeek) (dragSeekFraction * safeDuration).toLong() else positionMs

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = formatDuration(shownPos),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        Smooth120HzSlider(
                            value = if (isDraggingSeek) dragSeekFraction
                            else (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f),
                            valueRange = 0f..1f,
                            onValueChangePreview = {
                                isDraggingSeek = true
                                dragSeekFraction = it
                                hudInteractionTick++
                            },
                            onValueChangeFinished = { finalFrac ->
                                isDraggingSeek = false
                                dragSeekFraction = finalFrac
                                exoPlayer.seekTo((finalFrac * safeDuration).toLong())
                            },
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                            thumbColor = Color.White,
                            thumbInnerDotColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("video_seek_slider")
                        )
                        Text(
                            text = formatDuration(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Playback Buttons
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (exoPlayer.hasPreviousMediaItem()) exoPlayer.seekToPreviousMediaItem()
                                    hudInteractionTick++
                                },
                                enabled = videos.size > 1
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一个视频", tint = Color.White)
                            }
                            IconButton(
                                onClick = {
                                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                    hudInteractionTick++
                                }
                            ) {
                                Icon(Icons.Rounded.Replay10, contentDescription = "快退 10 秒", tint = Color.White)
                            }
                            Surface(
                                onClick = {
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                    hudInteractionTick++
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(50.dp)
                                    .testTag("video_play_pause_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "播放或暂停",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(safeDuration))
                                    hudInteractionTick++
                                }
                            ) {
                                Icon(Icons.Rounded.Forward10, contentDescription = "快进 10 秒", tint = Color.White)
                            }
                            IconButton(
                                onClick = {
                                    if (exoPlayer.hasNextMediaItem()) exoPlayer.seekToNextMediaItem()
                                    hudInteractionTick++
                                },
                                enabled = videos.size > 1
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "下一个视频", tint = Color.White)
                            }
                        }

                        // Right Utility Pills with clear labels
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            VideoHudIconLabelButton(
                                icon = Icons.Rounded.Speed,
                                label = "${playbackSpeed}x倍速",
                                onClick = { showSpeedSheet = true },
                                modifier = Modifier.testTag("video_speed_button")
                            )
                            VideoHudIconLabelButton(
                                icon = Icons.Rounded.AspectRatio,
                                label = resizeMode.label,
                                onClick = {
                                    resizeMode = when (resizeMode) {
                                        VideoResizeMode.FIT -> VideoResizeMode.ZOOM
                                        VideoResizeMode.ZOOM -> VideoResizeMode.FILL
                                        VideoResizeMode.FILL -> VideoResizeMode.FIT
                                    }
                                    gestureHudText = "画面：${resizeMode.label}"
                                    hudInteractionTick++
                                },
                                modifier = Modifier.testTag("video_aspect_button")
                            )
                            VideoHudIconLabelButton(
                                icon = Icons.Rounded.ScreenRotation,
                                label = if (isLandscape) "竖屏" else "横屏",
                                onClick = {
                                    isLandscape = !isLandscape
                                    activity?.requestedOrientation = if (isLandscape) {
                                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                    } else {
                                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                    }
                                    hudInteractionTick++
                                },
                                modifier = Modifier.testTag("video_rotate_button")
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSpeedSheet) {
        PlaybackSpeedSheet(
            currentSpeed = playbackSpeed,
            onSelectSpeed = { spd ->
                playbackSpeed = spd
                exoPlayer.setPlaybackSpeed(spd)
            },
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showTracksSheet) {
        ModalBottomSheet(onDismissRequest = { showTracksSheet = false }) {
            HighRefreshRateModalEffect()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text("音轨与内嵌字幕", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                if (availableTracks.isEmpty()) {
                    Text(
                        "当前视频仅包含默认单轨或无内嵌字幕",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp)) {
                        items(availableTracks) { option ->
                            ListItem(
                                headlineContent = { Text(option.label) },
                                supportingContent = {
                                    Text(if (option.isAudio) "音轨 · ${option.language}" else "字幕 · ${option.language}")
                                },
                                leadingContent = {
                                    Icon(
                                        imageVector = if (option.isAudio) Icons.Rounded.Audiotrack else Icons.Rounded.Subtitles,
                                        contentDescription = null
                                    )
                                },
                                trailingContent = {
                                    RadioButton(
                                        selected = option.isSelected,
                                        onClick = {
                                            val group = exoPlayer.currentTracks.groups.getOrNull(option.groupIndex)
                                            if (group != null) {
                                                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                                    .buildUpon()
                                                    .setOverrideForType(
                                                        TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex))
                                                    )
                                                    .build()
                                            }
                                            showTracksSheet = false
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSpecsDialog && currentVideo != null) {
        MediaSpecsDialog(
            media = currentVideo,
            streamDetails = streamDetails,
            onDismiss = { showSpecsDialog = false }
        )
    }
}

@Composable
private fun VideoHudIconLabelButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                color = tint.copy(alpha = 0.88f),
                maxLines = 1
            )
        }
    }
}

@OptIn(UnstableApi::class)
private fun extractStreamDetails(player: ExoPlayer): MediaStreamDetails {
    val vf = player.videoFormat
    val af = player.audioFormat
    return MediaStreamDetails(
        videoCodec = vf?.sampleMimeType?.substringAfter('/')?.uppercase().orEmpty(),
        videoResolution = if (vf != null && vf.width > 0 && vf.height > 0) "${vf.width}×${vf.height}" else "",
        videoFrameRate = if (vf != null && vf.frameRate > 0f) "${vf.frameRate.roundToInt()}fps" else "",
        videoBitrate = if (vf != null && vf.bitrate != Format.NO_VALUE) "${vf.bitrate / 1000} kbps" else "",
        audioCodec = af?.sampleMimeType?.substringAfter('/')?.uppercase().orEmpty(),
        audioChannels = if (af != null && af.channelCount > 0) "${af.channelCount} 声道" else "",
        audioSampleRate = if (af != null && af.sampleRate != Format.NO_VALUE) "${af.sampleRate} Hz" else "",
        audioBitrate = if (af != null && af.bitrate != Format.NO_VALUE) "${af.bitrate / 1000} kbps" else ""
    )
}

@OptIn(UnstableApi::class)
private fun extractTrackOptions(tracks: Tracks): List<TrackOption> {
    val result = mutableListOf<TrackOption>()
    tracks.groups.forEachIndexed { groupIdx, group ->
        val type = group.type
        if (type == C.TRACK_TYPE_AUDIO || type == C.TRACK_TYPE_TEXT) {
            for (i in 0 until group.length) {
                val fmt = group.getTrackFormat(i)
                val lang = fmt.language?.uppercase() ?: "默认"
                val label = fmt.label ?: if (type == C.TRACK_TYPE_AUDIO) {
                    "音轨 ${i + 1} (${fmt.sampleMimeType?.substringAfter('/')?.uppercase() ?: "AUDIO"})"
                } else {
                    "字幕 ${i + 1}"
                }
                result.add(
                    TrackOption(
                        groupIndex = groupIdx,
                        trackIndex = i,
                        label = label,
                        language = lang,
                        isSelected = group.isTrackSelected(i),
                        isAudio = type == C.TRACK_TYPE_AUDIO
                    )
                )
            }
        }
    }
    return result
}
