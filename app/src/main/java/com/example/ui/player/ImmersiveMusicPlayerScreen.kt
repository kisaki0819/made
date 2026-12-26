package com.example.ui.player

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import com.example.R
import com.example.model.MediaFile
import com.example.model.RepeatMode
import com.example.model.formatDuration
import com.example.player.AudioPlaybackUiState
import com.example.ui.theme.TechMonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImmersiveMusicPlayerScreen(
    playbackState: AudioPlaybackUiState,
    isFavorite: Boolean,
    desktopLyricsActive: Boolean,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSkipToQueueIndex: (Int) -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenSleepTimerSheet: () -> Unit,
    onOpenFloatingLyricsSheet: () -> Unit,
    onImportLrcFile: () -> Unit,
    onSaveManualLyrics: (String) -> Unit,
    onAdjustLyricsOffset: (Long) -> Unit,
    onShowMediaSpecs: (MediaFile) -> Unit
) {
    BackHandler { onDismiss() }

    val track = playbackState.currentTrack
    val context = LocalContext.current

    var showFullLyrics by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showLyricsEditor by remember { mutableStateOf(false) }

    // Dynamic ambient color extracted from album artwork
    var ambientSeed by remember { mutableStateOf(Color(0xFF1A3A7A)) }
    LaunchedEffect(track?.albumArtUri) {
        val artUri = track?.albumArtUri
        ambientSeed = if (artUri != null) {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(artUri))?.use { stream ->
                        val bmp = BitmapFactory.decodeStream(stream)
                        if (bmp != null) {
                            val palette = Palette.from(bmp).generate()
                            val swatch = palette.darkVibrantSwatch
                                ?: palette.vibrantSwatch
                                ?: palette.darkMutedSwatch
                            swatch?.rgb?.let { Color(it) }
                        } else null
                    }
                }.getOrNull() ?: Color(0xFF1A3A7A)
            }
        } else {
            Color(0xFF1A3A7A)
        }
    }

    val animatedAmbient by animateColorAsState(targetValue = ambientSeed, label = "ambient_color")
    val artScale by animateFloatAsState(
        targetValue = if (playbackState.isPlaying) 1.0f else 0.93f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "art_scale"
    )
    val playBtnCorner by animateDpAsState(
        targetValue = if (playbackState.isPlaying) 22.dp else 36.dp,
        label = "play_corner"
    )

    val durationMs = playbackState.durationMs.coerceAtLeast(1L)
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val displayPosMs = if (isDraggingSlider) {
        (dragFraction * durationMs).toLong()
    } else {
        playbackState.positionMs.coerceIn(0L, durationMs)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        animatedAmbient.copy(alpha = 0.85f),
                        Color(0xFF0E1422),
                        Color(0xFF090D16)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("player_dismiss_button")
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "收起播放器",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Quality / Lossless Status Pill
                Surface(
                    onClick = { track?.let(onShowMediaSpecs) },
                    color = if (track?.isLossless == true) Color(0xFFFFCA61).copy(alpha = 0.2f)
                    else Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("player_quality_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (track?.isLossless == true) Color(0xFFFFCA61) else Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        val specLabel = buildString {
                            append(track?.audioQualityBadge ?: "无损播放")
                            val sr = playbackState.streamDetails.audioSampleRate
                            val depth = playbackState.streamDetails.audioBitDepth
                            if (sr.isNotBlank()) append(" · $sr")
                            if (depth.isNotBlank()) append(" · $depth")
                        }
                        Text(
                            text = specLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (track?.isLossless == true) Color(0xFFFFDF94) else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = { track?.let(onShowMediaSpecs) }
                ) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = "音频参数详情",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Main Stage: Artwork OR Fullscreen Synced Lyrics
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = showFullLyrics,
                    label = "player_stage_toggle"
                ) { lyricsMode ->
                    if (lyricsMode) {
                        FullLyricsStage(
                            playbackState = playbackState,
                            onSeekTo = onSeekTo,
                            onImportLrc = onImportLrcFile,
                            onOpenEditor = { showLyricsEditor = true },
                            onAdjustOffset = onAdjustLyricsOffset,
                            onTapBackground = { showFullLyrics = false }
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.84f)
                                    .aspectRatio(1f)
                                    .scale(artScale)
                                    .shadow(24.dp, RoundedCornerShape(28.dp))
                                    .clip(RoundedCornerShape(28.dp))
                                    .clickable { showFullLyrics = true }
                                    .testTag("player_artwork_box")
                            ) {
                                AsyncImage(
                                    model = track?.albumArtUri ?: R.drawable.img_default_album_art_1798315194686,
                                    contentDescription = "专辑封面，点击查看同步歌词",
                                    placeholder = painterResource(R.drawable.img_default_album_art_1798315194686),
                                    error = painterResource(R.drawable.img_default_album_art_1798315194686),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Spacer(Modifier.height(22.dp))

                            // Live 2-line synced lyrics preview
                            Surface(
                                onClick = { showFullLyrics = true },
                                color = Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_lyrics_preview")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    val currentLine = playbackState.currentLyricText
                                    if (currentLine.isNotBlank()) {
                                        Text(
                                            text = currentLine,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = playbackState.currentLyricTranslation
                                            ?: playbackState.lyrics.lines.getOrNull(playbackState.activeLyricIndex + 1)?.text
                                        if (!sub.isNullOrBlank()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.65f),
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "点击展开歌词 · 支持 .lrc 导入与时间轴同步",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.65f),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Track Info & Favorite Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: "未选择曲目",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track?.let { "${it.artist} · ${it.album}" } ?: "聆影无损音频引擎",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("player_favorite_button")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "收藏歌曲",
                        tint = if (isFavorite) Color(0xFFFF6B81) else Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            // Progress Slider + Mono Timecodes
            Slider(
                value = if (isDraggingSlider) dragFraction
                else (displayPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                onValueChange = {
                    isDraggingSlider = true
                    dragFraction = it
                },
                onValueChangeFinished = {
                    isDraggingSlider = false
                    onSeekTo((dragFraction * durationMs).toLong())
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_seek_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDuration(displayPosMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
                if (playbackState.sleepTimer.isActive) {
                    Text(
                        text = if (playbackState.sleepTimer.stopAfterCurrentTrack) "播完本曲关闭"
                        else "定时 ${formatDuration(playbackState.sleepTimer.remainingMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFFCA61)
                    )
                } else if (playbackState.playbackSpeed != 1.0f) {
                    Text(
                        text = String.format("%.2fx 倍速", playbackState.playbackSpeed),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Text(
                    text = formatDuration(playbackState.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }

            Spacer(Modifier.height(10.dp))

            // Primary Transport Deck
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.testTag("player_shuffle_button")
                ) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        contentDescription = "随机播放",
                        tint = if (playbackState.shuffleEnabled) MaterialTheme.colorScheme.primary
                        else Color.White.copy(alpha = 0.65f)
                    )
                }
                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.testTag("player_prev_button")
                ) {
                    Icon(
                        Icons.Rounded.SkipPrevious,
                        contentDescription = "上一首",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Surface(
                    onClick = onTogglePlayPause,
                    shape = RoundedCornerShape(playBtnCorner),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(72.dp)
                        .testTag("player_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "播放或暂停",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.testTag("player_next_button")
                ) {
                    Icon(
                        Icons.Rounded.SkipNext,
                        contentDescription = "下一首",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }
                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.testTag("player_repeat_button")
                ) {
                    Icon(
                        imageVector = when (playbackState.repeatMode) {
                            RepeatMode.ONE -> Icons.Rounded.RepeatOne
                            else -> Icons.Rounded.Repeat
                        },
                        contentDescription = "切换循环模式：${playbackState.repeatMode.label}",
                        tint = if (playbackState.repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary
                        else Color.White.copy(alpha = 0.65f)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Secondary Controls Row: Speed, Sleep Timer, Lyrics, Desktop Lyrics, Queue
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onOpenSpeedSheet,
                    modifier = Modifier.testTag("player_speed_button")
                ) {
                    Icon(
                        Icons.Rounded.Speed,
                        contentDescription = "倍速播放",
                        tint = if (playbackState.playbackSpeed != 1.0f) MaterialTheme.colorScheme.secondary
                        else Color.White.copy(alpha = 0.8f)
                    )
                }
                IconButton(
                    onClick = onOpenSleepTimerSheet,
                    modifier = Modifier.testTag("player_sleep_timer_button")
                ) {
                    Icon(
                        Icons.Rounded.Timer,
                        contentDescription = "定时关闭",
                        tint = if (playbackState.sleepTimer.isActive) Color(0xFFFFCA61)
                        else Color.White.copy(alpha = 0.8f)
                    )
                }
                IconButton(
                    onClick = { showFullLyrics = !showFullLyrics },
                    modifier = Modifier.testTag("player_toggle_lyrics_button")
                ) {
                    Icon(
                        Icons.Rounded.Lyrics,
                        contentDescription = "切换同步歌词",
                        tint = if (showFullLyrics) MaterialTheme.colorScheme.primary
                        else Color.White.copy(alpha = 0.8f)
                    )
                }
                IconButton(
                    onClick = onOpenFloatingLyricsSheet,
                    modifier = Modifier.testTag("player_desktop_lyrics_button")
                ) {
                    Icon(
                        Icons.Rounded.Subtitles,
                        contentDescription = "桌面悬浮歌词",
                        tint = if (desktopLyricsActive) MaterialTheme.colorScheme.secondary
                        else Color.White.copy(alpha = 0.8f)
                    )
                }
                IconButton(
                    onClick = { showQueueSheet = true },
                    modifier = Modifier.testTag("player_queue_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "当前播放队列",
                        tint = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "当前播放队列 (${playbackState.queue.size})",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(playbackState.queue, key = { idx, it -> "${idx}_${it.uri}" }) { idx, item ->
                        val active = idx == playbackState.currentIndex
                        Surface(
                            onClick = {
                                onSkipToQueueIndex(idx)
                                showQueueSheet = false
                            },
                            color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else Color.Transparent,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.artist} · ${item.audioQualityBadge}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = formatDuration(item.durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLyricsEditor) {
        LyricsEditorDialog(
            initialText = playbackState.lyrics.rawText,
            onSave = { raw ->
                onSaveManualLyrics(raw)
                showLyricsEditor = false
            },
            onDismiss = { showLyricsEditor = false }
        )
    }
}

@Composable
private fun FullLyricsStage(
    playbackState: AudioPlaybackUiState,
    onSeekTo: (Long) -> Unit,
    onImportLrc: () -> Unit,
    onOpenEditor: () -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onTapBackground: () -> Unit
) {
    val lines = playbackState.lyrics.lines
    val activeIdx = playbackState.activeLyricIndex
    val listState = rememberLazyListState()

    LaunchedEffect(activeIdx, lines.size) {
        if (activeIdx in lines.indices) {
            val target = (activeIdx - 2).coerceAtLeast(0)
            runCatching { listState.animateScrollToItem(target) }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (lines.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable { onTapBackground() },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(52.dp)
                    )
                    Text(
                        text = "暂无同步歌词",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = "可导入本地 .lrc 歌词文件，或粘贴标准 LRC 时间轴歌词实时同步",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = onImportLrc,
                            modifier = Modifier.testTag("lyrics_import_button")
                        ) {
                            Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("导入 .lrc")
                        }
                        OutlinedButton(
                            onClick = onOpenEditor,
                            modifier = Modifier.testTag("lyrics_edit_button")
                        ) {
                            Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("编辑歌词", color = Color.White)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 84.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                itemsIndexed(lines, key = { idx, line -> "${idx}_${line.timeMs}" }) { index, line ->
                    val isActive = index == activeIdx && playbackState.lyrics.isSynced
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (playbackState.lyrics.isSynced) {
                                    onSeekTo((line.timeMs - playbackState.lyrics.offsetMs).coerceAtLeast(0L))
                                } else {
                                    onTapBackground()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = line.text,
                            fontSize = if (isActive) 21.sp else 16.sp,
                            lineHeight = if (isActive) 30.sp else 24.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color = if (isActive) Color.White else Color.White.copy(alpha = 0.45f),
                            textAlign = TextAlign.Center
                        )
                        if (!line.translation.isNullOrBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = line.translation,
                                fontSize = if (isActive) 15.sp else 13.sp,
                                color = if (isActive) Color(0xFFFFDF94) else Color.White.copy(alpha = 0.35f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Lyrics Calibration & Import Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onAdjustOffset(-500L) }) {
                        Text("-0.5s", color = Color.White.copy(alpha = 0.85f), fontFamily = TechMonoFontFamily)
                    }
                    TextButton(onClick = { onAdjustOffset(500L) }) {
                        Text("+0.5s", color = Color.White.copy(alpha = 0.85f), fontFamily = TechMonoFontFamily)
                    }
                }
                Text(
                    text = "偏移 ${String.format("%.1fs", playbackState.lyrics.offsetMs / 1000f)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.6f)
                )
                Row {
                    IconButton(onClick = onImportLrc) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = "导入 LRC 文件", tint = Color.White)
                    }
                    IconButton(onClick = onOpenEditor) {
                        Icon(Icons.Rounded.EditNote, contentDescription = "编辑歌词文本", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsEditorDialog(
    initialText: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var content by remember { mutableStateOf(initialText) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑 / 粘贴 LRC 同步歌词") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "支持标准时间轴格式，例如：\n[00:12.50]第一句歌词\n[00:12.50]可选双语翻译行",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = { Text("[00:00.00]粘贴或输入歌词…") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(content) }) { Text("保存同步") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
