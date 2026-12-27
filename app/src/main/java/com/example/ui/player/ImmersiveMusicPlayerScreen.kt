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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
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
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.model.CoverArtStyle
import com.example.model.LyricsHighlightPreset
import com.example.model.MediaFile
import com.example.model.PlayerBgStyle
import com.example.model.RepeatMode
import com.example.model.UiCustomizationConfig
import com.example.model.VisualizerStyle
import com.example.model.formatDuration
import com.example.player.AudioPlaybackUiState
import com.example.ui.components.HighRefreshRateModalEffect
import com.example.ui.components.Smooth120HzSlider
import com.example.ui.theme.TechMonoFontFamily
import com.example.ui.theme.fontFamilyFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImmersiveMusicPlayerScreen(
    playbackState: AudioPlaybackUiState,
    customization: UiCustomizationConfig,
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
    onRemoveQueueIndex: (Int) -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenEqualizerSheet: () -> Unit,
    onOpenSleepTimerSheet: () -> Unit,
    onOpenFloatingLyricsSheet: () -> Unit,
    onOpenLyricsRecognition: (MediaFile) -> Unit,
    onQuickTranslateLyrics: (MediaFile) -> Unit,
    onAssignCustomCategory: (MediaFile) -> Unit,
    onOpenAppearanceSettings: () -> Unit,
    onImportLrcFile: () -> Unit,
    onSaveManualLyrics: (String) -> Unit,
    onCopyLyrics: (String) -> Unit,
    onAdjustLyricsOffset: (Long) -> Unit,
    onShowMediaSpecs: (MediaFile) -> Unit
) {
    BackHandler { onDismiss() }

    val track = playbackState.currentTrack
    val context = LocalContext.current

    var showFullLyrics by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showLyricsEditor by remember { mutableStateOf(false) }

    // Continuous 120Hz GPU-accelerated vinyl rotation & audio visualizer phase
    var vinylRotationDeg by remember { mutableFloatStateOf(0f) }
    var visualizerPhase by remember { mutableFloatStateOf(0f) }
    val spinSpeedMultiplier = customization.vinylSpinSpeed.coerceIn(0.4f, 2.5f)
    val needsVisualizerClock = customization.visualizerStyle != VisualizerStyle.NONE
    val needsVinylClock = customization.coverArtStyle == CoverArtStyle.VINYL_DISC
    LaunchedEffect(playbackState.isPlaying, needsVinylClock, needsVisualizerClock, spinSpeedMultiplier) {
        if (playbackState.isPlaying && (needsVinylClock || needsVisualizerClock)) {
            var lastFrameNs = 0L
            while (isActive) {
                withFrameNanos { frameTimeNs ->
                    if (lastFrameNs != 0L) {
                        val deltaSec = ((frameTimeNs - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                        if (needsVinylClock) {
                            vinylRotationDeg = (vinylRotationDeg + deltaSec * 18f * spinSpeedMultiplier) % 360f
                        }
                        if (needsVisualizerClock) {
                            visualizerPhase = (visualizerPhase + deltaSec * 4.2f) % (2f * PI.toFloat() * 100f)
                        }
                    }
                    lastFrameNs = frameTimeNs
                }
            }
        }
    }

    // Dynamic ambient color extracted from downsampled album artwork (avoids full-res Bitmap allocation)
    var ambientSeed by remember { mutableStateOf(Color(0xFF1A3A7A)) }
    LaunchedEffect(track?.albumArtUri) {
        val artUri = track?.albumArtUri
        ambientSeed = if (artUri != null) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    context.contentResolver.openInputStream(Uri.parse(artUri))?.use { stream ->
                        val bmp = BitmapFactory.decodeStream(stream, null, opts)
                        if (bmp != null) {
                            try {
                                val palette = Palette.from(bmp).maximumColorCount(12).generate()
                                val swatch = palette.darkVibrantSwatch
                                    ?: palette.vibrantSwatch
                                    ?: palette.darkMutedSwatch
                                swatch?.rgb?.let { Color(it) }
                            } finally {
                                bmp.recycle()
                            }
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
        targetValue = if (playbackState.isPlaying) 1.0f else 0.94f,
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

    val glowAlpha = customization.ambientGlowIntensity.coerceIn(0.2f, 1.0f)
    val accentPrimary = MaterialTheme.colorScheme.primary
    val activeLyricColor = if (customization.lyricsHighlightPreset == LyricsHighlightPreset.FOLLOW_THEME) {
        accentPrimary
    } else {
        Color(customization.lyricsHighlightPreset.argb)
    }
    val lyricsFontFamily = remember(customization.lyricsFont) {
        fontFamilyFor(customization.lyricsFont)
    }

    val backgroundBrush = when (customization.playerBgStyle) {
        PlayerBgStyle.AMBIENT_GRADIENT -> Brush.verticalGradient(
            colors = listOf(
                animatedAmbient.copy(alpha = glowAlpha),
                Color(0xFF0E1422),
                Color(0xFF070A12)
            )
        )
        PlayerBgStyle.MESH_AURORA -> Brush.linearGradient(
            colors = listOf(
                animatedAmbient.copy(alpha = glowAlpha),
                accentPrimary.copy(alpha = (glowAlpha * 0.46f).coerceIn(0.12f, 0.52f)),
                Color(0xFF10182C),
                Color(0xFF060913)
            )
        )
        PlayerBgStyle.PURE_MINIMAL -> Brush.verticalGradient(
            colors = listOf(Color(0xFF070910), Color(0xFF05070C))
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 18.dp, vertical = 6.dp),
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
                    color = if (track?.isLossless == true) Color(0xFFFFCA61).copy(alpha = 0.22f)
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

                Row {
                    IconButton(
                        onClick = onOpenEqualizerSheet,
                        modifier = Modifier.testTag("player_equalizer_button")
                    ) {
                        Icon(
                            Icons.Rounded.Equalizer,
                            contentDescription = "音效均衡器",
                            tint = if (playbackState.equalizerConfig.enabled) Color(0xFFFFCA61)
                            else Color.White.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(onClick = onOpenAppearanceSettings) {
                        Icon(
                            Icons.Rounded.Palette,
                            contentDescription = "外观与唱片样式定制",
                            tint = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(onClick = { track?.let(onShowMediaSpecs) }) {
                        Icon(
                            Icons.Rounded.Info,
                            contentDescription = "音频参数详情",
                            tint = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Main Stage: Artwork/Vinyl OR Fullscreen Synced Lyrics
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
                            customization = customization,
                            onSeekTo = onSeekTo,
                            onOpenRecognize = { track?.let(onOpenLyricsRecognition) },
                            onQuickTranslate = { track?.let(onQuickTranslateLyrics) },
                            onImportLrc = onImportLrcFile,
                            onOpenEditor = { showLyricsEditor = true },
                            onCopyLyrics = {
                                val plain = playbackState.lyrics.lines.joinToString("\n") { line ->
                                    if (!line.translation.isNullOrBlank()) "${line.text}\n${line.translation}" else line.text
                                }
                                if (plain.isNotBlank()) onCopyLyrics(plain)
                            },
                            onAdjustOffset = onAdjustLyricsOffset,
                            onTapBackground = { showFullLyrics = false }
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            val coverGlowBrush = Brush.linearGradient(
                                listOf(
                                    accentPrimary.copy(alpha = 0.78f),
                                    Color.White.copy(alpha = 0.32f),
                                    animatedAmbient.copy(alpha = 0.85f)
                                )
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (customization.visualizerStyle == VisualizerStyle.PULSE_RING) {
                                    PulseRingVisualizerOverlay(
                                        phase = visualizerPhase,
                                        isPlaying = playbackState.isPlaying,
                                        accentColor = accentPrimary,
                                        modifier = Modifier
                                            .fillMaxWidth(0.92f)
                                            .aspectRatio(1f)
                                    )
                                }
                                when (customization.coverArtStyle) {
                                    CoverArtStyle.VINYL_DISC -> {
                                        VinylArtworkStage(
                                            artUri = track?.albumArtUri,
                                            rotationDeg = vinylRotationDeg,
                                            scale = artScale,
                                            showBorderGlow = customization.coverBorderGlow,
                                            glowColor = accentPrimary,
                                            onClick = { showFullLyrics = true }
                                        )
                                    }
                                    CoverArtStyle.IMMERSIVE_LARGE -> {
                                        val shape = RoundedCornerShape(24.dp)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.9f)
                                                .aspectRatio(1f)
                                                .scale(artScale)
                                                .shadow(28.dp, shape)
                                                .clip(shape)
                                                .then(
                                                    if (customization.coverBorderGlow) Modifier.border(2.dp, coverGlowBrush, shape)
                                                    else Modifier
                                                )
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
                                    }
                                    CoverArtStyle.ROUNDED_CARD -> {
                                        val shape = RoundedCornerShape(customization.cornerStyle.cardDp.dp)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.78f)
                                                .aspectRatio(1f)
                                                .scale(artScale)
                                                .shadow(24.dp, shape)
                                                .clip(shape)
                                                .then(
                                                    if (customization.coverBorderGlow) Modifier.border(2.dp, coverGlowBrush, shape)
                                                    else Modifier
                                                )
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
                                    }
                                }
                            }

                            if (customization.visualizerStyle == VisualizerStyle.GLOW_BARS ||
                                customization.visualizerStyle == VisualizerStyle.SMOOTH_WAVE
                            ) {
                                Spacer(Modifier.height(10.dp))
                                AudioVisualizerStrip(
                                    style = customization.visualizerStyle,
                                    phase = visualizerPhase,
                                    isPlaying = playbackState.isPlaying,
                                    accentColor = accentPrimary,
                                    secondaryColor = animatedAmbient,
                                    modifier = Modifier
                                        .fillMaxWidth(0.92f)
                                        .height(34.dp)
                                )
                            } else {
                                Spacer(Modifier.height(16.dp))
                            }

                            Spacer(Modifier.height(6.dp))

                            // Live synced lyrics preview with quick recognize shortcut
                            Surface(
                                onClick = { showFullLyrics = true },
                                color = Color.White.copy(alpha = 0.09f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_lyrics_preview")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    val currentLine = playbackState.currentLyricText
                                    if (currentLine.isNotBlank()) {
                                        Text(
                                            text = currentLine,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = lyricsFontFamily
                                            ),
                                            color = activeLyricColor,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = (if (customization.showLyricsTranslation) playbackState.currentLyricTranslation else null)
                                            ?: playbackState.lyrics.lines.getOrNull(playbackState.activeLyricIndex + 1)?.text
                                        if (!sub.isNullOrBlank()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = lyricsFontFamily),
                                                color = if (customization.showLyricsTranslation && !playbackState.currentLyricTranslation.isNullOrBlank()) {
                                                    Color(0xFFFFDF94).copy(alpha = 0.88f)
                                                } else {
                                                    Color.White.copy(alpha = 0.65f)
                                                },
                                                textAlign = TextAlign.Center,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "点击展开全屏歌词 · 支持网易云 / QQ音乐双语译文",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.72f),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Track Info & Category / Lyrics / Favorite Row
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
                    onClick = { track?.let(onAssignCustomCategory) },
                    modifier = Modifier.testTag("player_assign_category_button")
                ) {
                    Icon(
                        Icons.Rounded.Category,
                        contentDescription = "设置歌曲自定义分类",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
                IconButton(
                    onClick = { showFullLyrics = !showFullLyrics },
                    modifier = Modifier.testTag("player_toggle_lyrics_button")
                ) {
                    Icon(
                        Icons.Rounded.Lyrics,
                        contentDescription = "切换全屏同步歌词",
                        tint = if (showFullLyrics) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f)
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

            // 120Hz GPU-accelerated Progress Slider + Mono Timecodes
            Smooth120HzSlider(
                value = if (isDraggingSlider) dragFraction
                else (displayPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                valueRange = 0f..1f,
                onValueChangePreview = {
                    isDraggingSlider = true
                    dragFraction = it
                },
                onValueChangeFinished = { finalFrac ->
                    isDraggingSlider = false
                    dragFraction = finalFrac
                    onSeekTo((finalFrac * durationMs).toLong())
                },
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = Color.White.copy(alpha = 0.22f),
                thumbColor = Color.White,
                thumbInnerDotColor = MaterialTheme.colorScheme.primary,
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
                    color = Color.White.copy(alpha = 0.75f)
                )
                Text(
                    text = when {
                        playbackState.sleepTimer.isActive && playbackState.sleepTimer.stopAfterCurrentTrack -> "定时：播完本曲停止"
                        playbackState.sleepTimer.isActive -> "定时关闭：${formatDuration(playbackState.sleepTimer.remainingMs)}"
                        playbackState.playbackSpeed != 1.0f -> String.format("当前倍速：%.2fx", playbackState.playbackSpeed)
                        else -> "轻点封面可切换全屏同步歌词"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (playbackState.sleepTimer.isActive) Color(0xFFFFCA61)
                    else Color.White.copy(alpha = 0.58f)
                )
                Text(
                    text = formatDuration(playbackState.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.75f)
                )
            }

            Spacer(Modifier.height(6.dp))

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
                        .size(68.dp)
                        .testTag("player_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "播放或暂停",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(36.dp)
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

            // Secondary Controls Row WITH clear labels + descriptive small captions!
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerActionTile(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "识词",
                    caption = "自动/译词",
                    highlighted = false,
                    onClick = { track?.let(onOpenLyricsRecognition) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_recognize_lyrics_button")
                )
                PlayerActionTile(
                    icon = Icons.Rounded.Speed,
                    title = "倍速",
                    caption = "${playbackState.playbackSpeed}x调速",
                    highlighted = playbackState.playbackSpeed != 1.0f,
                    onClick = onOpenSpeedSheet,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_speed_button")
                )
                PlayerActionTile(
                    icon = Icons.Rounded.Timer,
                    title = "定时",
                    caption = if (playbackState.sleepTimer.isActive) "计时中" else "到点停播",
                    highlighted = playbackState.sleepTimer.isActive,
                    onClick = onOpenSleepTimerSheet,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_sleep_timer_button")
                )
                PlayerActionTile(
                    icon = Icons.Rounded.Subtitles,
                    title = "悬浮词",
                    caption = if (desktopLyricsActive) "已开启" else "桌面显示",
                    highlighted = desktopLyricsActive,
                    onClick = onOpenFloatingLyricsSheet,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_desktop_lyrics_button")
                )
                PlayerActionTile(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = "队列",
                    caption = "${playbackState.queue.size}首待播",
                    highlighted = false,
                    onClick = { showQueueSheet = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_queue_button")
                )
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(onDismissRequest = { showQueueSheet = false }) {
            HighRefreshRateModalEffect()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "当前播放队列 (${playbackState.queue.size})",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "点击任意曲目立即切歌，支持后台自动连续播放下一首",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                IconButton(
                                    onClick = { onRemoveQueueIndex(idx) },
                                    modifier = Modifier.testTag("queue_remove_$idx")
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "从队列移除",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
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
private fun VinylArtworkStage(
    artUri: String?,
    rotationDeg: Float,
    scale: Float,
    showBorderGlow: Boolean,
    glowColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.75f)
            .aspectRatio(1f)
            .scale(scale)
            .graphicsLayer { rotationZ = rotationDeg }
            .shadow(28.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF282D3B),
                        Color(0xFF10131C),
                        Color(0xFF1E2433),
                        Color(0xFF0A0D14)
                    )
                )
            )
            .border(
                width = if (showBorderGlow) 2.5.dp else 3.dp,
                brush = if (showBorderGlow) {
                    Brush.sweepGradient(
                        listOf(
                            glowColor.copy(alpha = 0.85f),
                            Color.White.copy(alpha = 0.25f),
                            glowColor.copy(alpha = 0.35f),
                            glowColor.copy(alpha = 0.85f)
                        )
                    )
                } else {
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.14f)))
                },
                shape = CircleShape
            )
            .clickable { onClick() }
            .testTag("player_artwork_box"),
        contentAlignment = Alignment.Center
    ) {
        // Subtle vinyl outer groove ring
        Box(
            modifier = Modifier
                .fillMaxSize(0.86f)
                .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
        )
        AsyncImage(
            model = artUri ?: R.drawable.img_default_album_art_1798315194686,
            contentDescription = "旋转黑胶专辑封面，点击展开同步歌词",
            placeholder = painterResource(R.drawable.img_default_album_art_1798315194686),
            error = painterResource(R.drawable.img_default_album_art_1798315194686),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize(0.68f)
                .clip(CircleShape)
                .border(2.dp, Color(0xFFFFCA61).copy(alpha = 0.45f), CircleShape)
        )
        // Vinyl spindle center dot
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(Color(0xFF0B0E17))
                .border(2.dp, Color.White.copy(alpha = 0.4f), CircleShape)
        )
    }
}

@Composable
private fun PulseRingVisualizerOverlay(
    phase: Float,
    isPlaying: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.38f
        val maxExtra = size.minDimension * 0.12f
        val ringCount = 3
        for (i in 0 until ringCount) {
            val offset = (phase * 0.35f + i / ringCount.toFloat()) % 1f
            val pulse = if (isPlaying) offset else 0.25f + i * 0.22f
            val radius = baseRadius + pulse * maxExtra
            val alpha = ((1f - pulse) * (if (isPlaying) 0.42f else 0.16f)).coerceIn(0f, 0.45f)
            drawCircle(
                color = accentColor.copy(alpha = alpha),
                radius = radius,
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )
        }
    }
}

@Composable
private fun AudioVisualizerStrip(
    style: VisualizerStyle,
    phase: Float,
    isPlaying: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        when (style) {
            VisualizerStyle.GLOW_BARS -> {
                val barCount = 28
                val gap = w / (barCount * 2.1f)
                val barWidth = ((w - gap * (barCount - 1)) / barCount).coerceAtLeast(2.dp.toPx())
                val brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor,
                        Color.White.copy(alpha = 0.82f),
                        secondaryColor.copy(alpha = 0.75f)
                    )
                )
                for (i in 0 until barCount) {
                    val normCenter = 1f - kotlin.math.abs((i - (barCount - 1) / 2f) / (barCount / 2f))
                    val wave1 = sin(phase * 1.15f + i * 0.58f)
                    val wave2 = sin(phase * 1.85f - i * 0.37f)
                    val amplitude = if (isPlaying) {
                        ((wave1 * 0.5f + wave2 * 0.5f) * 0.5f + 0.5f) * (0.32f + 0.68f * normCenter)
                    } else {
                        0.12f + 0.14f * normCenter
                    }
                    val barHeight = (h * amplitude).coerceIn(4.dp.toPx(), h)
                    val left = i * (barWidth + gap)
                    val top = (h - barHeight) / 2f
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                        alpha = if (isPlaying) 0.9f else 0.35f
                    )
                }
            }
            VisualizerStyle.SMOOTH_WAVE -> {
                val steps = 48
                val midY = h / 2f
                val path1 = Path()
                val path2 = Path()
                for (s in 0..steps) {
                    val t = s / steps.toFloat()
                    val x = t * w
                    val envelope = sin(t * PI).toFloat()
                    val amp1 = if (isPlaying) h * 0.42f * envelope else h * 0.08f * envelope
                    val amp2 = if (isPlaying) h * 0.32f * envelope else h * 0.05f * envelope
                    val y1 = midY + sin(t * 10f + phase * 1.2f) * amp1
                    val y2 = midY + sin(t * 7.5f - phase * 1.55f) * amp2
                    if (s == 0) {
                        path1.moveTo(x, y1)
                        path2.moveTo(x, y2)
                    } else {
                        path1.lineTo(x, y1)
                        path2.lineTo(x, y2)
                    }
                }
                drawPath(
                    path = path2,
                    color = secondaryColor.copy(alpha = if (isPlaying) 0.58f else 0.22f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawPath(
                    path = path1,
                    brush = Brush.horizontalGradient(
                        listOf(
                            accentColor.copy(alpha = 0.2f),
                            accentColor,
                            Color.White.copy(alpha = 0.9f),
                            accentColor,
                            accentColor.copy(alpha = 0.2f)
                        )
                    ),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            else -> Unit
        }
    }
}

@Composable
private fun PlayerActionTile(
    icon: ImageVector,
    title: String,
    caption: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        else Color.White.copy(alpha = 0.07f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "$title，$caption",
                tint = if (highlighted) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = caption,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                color = if (highlighted) Color(0xFFFFDF94) else Color.White.copy(alpha = 0.56f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FullLyricsStage(
    playbackState: AudioPlaybackUiState,
    customization: UiCustomizationConfig,
    onSeekTo: (Long) -> Unit,
    onOpenRecognize: () -> Unit,
    onQuickTranslate: () -> Unit,
    onImportLrc: () -> Unit,
    onOpenEditor: () -> Unit,
    onCopyLyrics: () -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onTapBackground: () -> Unit
) {
    val lines = playbackState.lyrics.lines
    val activeIdx = playbackState.activeLyricIndex
    val listState = rememberLazyListState()
    val textAlign = if (customization.lyricsCenterAlign) TextAlign.Center else TextAlign.Start
    val hAlign = if (customization.lyricsCenterAlign) Alignment.CenterHorizontally else Alignment.Start
    val lyricsFontFamily = remember(customization.lyricsFont) {
        fontFamilyFor(customization.lyricsFont)
    }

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
                    modifier = Modifier.padding(20.dp)
                ) {
                    Icon(
                        Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(50.dp)
                    )
                    Text(
                        text = "暂无同步歌词",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = "支持全库自动配词、网易云 / QQ音乐双语译文直取，或导入本地 .lrc 歌词文件",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onOpenRecognize,
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .height(48.dp)
                            .testTag("lyrics_empty_recognize_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("智能识词与外语双语翻译")
                    }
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
                            Text("手动编辑", color = Color.White)
                        }
                    }
                }
            }
        } else {
            val lineSpacingFactor = customization.lyricsLineSpacing.coerceIn(1.0f, 1.8f)
            val highlightColor = if (customization.lyricsHighlightPreset == LyricsHighlightPreset.FOLLOW_THEME) {
                MaterialTheme.colorScheme.primary
            } else {
                Color(customization.lyricsHighlightPreset.argb)
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 80.dp),
                verticalArrangement = Arrangement.spacedBy((15f * lineSpacingFactor).dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                itemsIndexed(lines, key = { idx, line -> "${idx}_${line.timeMs}" }) { index, line ->
                    val isActive = index == activeIdx && playbackState.lyrics.isSynced
                    val activeSp = customization.lyricsFontSizeSp.coerceIn(16f, 28f)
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
                        horizontalAlignment = hAlign
                    ) {
                        Text(
                            text = line.text,
                            fontFamily = lyricsFontFamily,
                            fontSize = if (isActive) activeSp.sp else (activeSp - 4.5f).coerceAtLeast(13f).sp,
                            lineHeight = if (isActive) (activeSp * (lineSpacingFactor + 0.16f)).sp
                            else ((activeSp - 4.5f).coerceAtLeast(13f) * (lineSpacingFactor + 0.12f)).sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color = if (isActive) highlightColor else Color.White.copy(alpha = 0.45f),
                            textAlign = textAlign
                        )
                        if (customization.showLyricsTranslation && !line.translation.isNullOrBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = line.translation,
                                fontFamily = lyricsFontFamily,
                                fontSize = if (isActive) 15.sp else 13.sp,
                                color = if (isActive) Color(0xFFFFDF94) else Color.White.copy(alpha = 0.35f),
                                textAlign = textAlign
                            )
                        }
                    }
                }
            }

            // Lyrics Calibration, Translation & Recognition Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onAdjustOffset(-500L) }) {
                        Text("-0.5s", color = Color.White.copy(alpha = 0.9f), fontFamily = TechMonoFontFamily, fontSize = 12.sp)
                    }
                    Text(
                        text = String.format("%.1fs", playbackState.lyrics.offsetMs / 1000f),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    TextButton(onClick = { onAdjustOffset(500L) }) {
                        Text("+0.5s", color = Color.White.copy(alpha = 0.9f), fontFamily = TechMonoFontFamily, fontSize = 12.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = onQuickTranslate,
                        modifier = Modifier.testTag("lyrics_stage_translate_button")
                    ) {
                        Icon(Icons.Rounded.Translate, contentDescription = null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("译词", color = Color(0xFFBAE6FD), fontSize = 13.sp)
                    }
                    TextButton(onClick = onOpenRecognize) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFFFFCA61), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("识词", color = Color(0xFFFFDF94), fontSize = 13.sp)
                    }
                    IconButton(
                        onClick = onCopyLyrics,
                        modifier = Modifier.testTag("lyrics_copy_button")
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "复制完整歌词", tint = Color.White)
                    }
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
        title = {
            HighRefreshRateModalEffect()
            Text("编辑 / 粘贴 LRC 同步歌词")
        },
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
