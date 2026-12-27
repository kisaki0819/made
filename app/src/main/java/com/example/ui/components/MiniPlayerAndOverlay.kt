package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.FloatingLyricsConfig
import com.example.model.MiniPlayerStyle
import com.example.model.UiCustomizationConfig
import com.example.player.AudioPlaybackUiState
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

@Composable
fun MiniMusicPlayerBar(
    playbackState: AudioPlaybackUiState,
    customization: UiCustomizationConfig = UiCustomizationConfig(),
    onOpenFullPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack
    val style = customization.miniPlayerStyle

    // 120Hz smooth spinning vinyl angle for VINYL_PILL mini player style
    var miniVinylDeg by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playbackState.isPlaying, style, track?.uri) {
        if (playbackState.isPlaying && style == MiniPlayerStyle.VINYL_PILL && track != null) {
            var lastNs = 0L
            while (isActive) {
                withFrameNanos { frameNs ->
                    if (lastNs != 0L) {
                        val deltaSec = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
                        miniVinylDeg = (miniVinylDeg + deltaSec * 28f) % 360f
                    }
                    lastNs = frameNs
                }
            }
        }
    }

    AnimatedVisibility(
        visible = track != null,
        enter = slideInVertically(initialOffsetY = { it }),
        exit = slideOutVertically(targetOffsetY = { it }),
        modifier = modifier
    ) {
        if (track != null) {
            val progress = if (playbackState.durationMs > 0L) {
                (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f

            val containerShape = when (style) {
                MiniPlayerStyle.FLOATING_GLASS -> RoundedCornerShape(22.dp)
                MiniPlayerStyle.VINYL_PILL -> RoundedCornerShape(30.dp)
                MiniPlayerStyle.MINIMAL_COMPACT -> RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
            }
            val containerColor = when (style) {
                MiniPlayerStyle.FLOATING_GLASS -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
                MiniPlayerStyle.VINYL_PILL -> MaterialTheme.colorScheme.surfaceContainerHigh
                MiniPlayerStyle.MINIMAL_COMPACT -> MaterialTheme.colorScheme.surfaceContainer
            }
            val borderStroke = when (style) {
                MiniPlayerStyle.FLOATING_GLASS -> BorderStroke(
                    width = 1.dp,
                    brush = Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.42f)
                        )
                    )
                )
                MiniPlayerStyle.VINYL_PILL -> BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                )
                MiniPlayerStyle.MINIMAL_COMPACT -> null
            }
            val outerPaddingModifier = when (style) {
                MiniPlayerStyle.MINIMAL_COMPACT -> Modifier.fillMaxWidth()
                else -> Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            }

            Surface(
                onClick = onOpenFullPlayer,
                shape = containerShape,
                color = containerColor,
                border = borderStroke,
                tonalElevation = if (style == MiniPlayerStyle.MINIMAL_COMPACT) 2.dp else 6.dp,
                shadowElevation = if (style == MiniPlayerStyle.MINIMAL_COMPACT) 2.dp else 8.dp,
                modifier = outerPaddingModifier.testTag("mini_player_bar")
            ) {
                Column {
                    if (style == MiniPlayerStyle.MINIMAL_COMPACT) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (style == MiniPlayerStyle.VINYL_PILL) 8.dp else 10.dp,
                                end = 6.dp,
                                top = if (style == MiniPlayerStyle.MINIMAL_COMPACT) 6.dp else 8.dp,
                                bottom = if (style == MiniPlayerStyle.MINIMAL_COMPACT) 6.dp else 6.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (style == MiniPlayerStyle.VINYL_PILL) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .graphicsLayer { rotationZ = miniVinylDeg }
                                    .clip(CircleShape)
                                    .background(Color(0xFF121622))
                                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = track.albumArtUri ?: R.drawable.img_default_album_art_1798315194686,
                                    contentDescription = "旋转黑胶封面",
                                    placeholder = painterResource(R.drawable.img_default_album_art_1798315194686),
                                    error = painterResource(R.drawable.img_default_album_art_1798315194686),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF0A0D14))
                                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                )
                            }
                        } else {
                            AsyncImage(
                                model = track.albumArtUri ?: R.drawable.img_default_album_art_1798315194686,
                                contentDescription = "当前专辑封面",
                                placeholder = painterResource(R.drawable.img_default_album_art_1798315194686),
                                error = painterResource(R.drawable.img_default_album_art_1798315194686),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(if (style == MiniPlayerStyle.MINIMAL_COMPACT) 38.dp else 44.dp)
                                    .clip(RoundedCornerShape(if (style == MiniPlayerStyle.MINIMAL_COMPACT) 8.dp else 12.dp))
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (track.isLossless && customization.showQualityBadges) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "无损",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = playbackState.currentLyricText.ifBlank { "${track.artist} · ${track.album}" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (playbackState.currentLyricText.isNotBlank()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.testTag("mini_player_play_pause")
                        ) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "播放或暂停",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onSkipNext,
                            modifier = Modifier.testTag("mini_player_next")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "下一首",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (style != MiniPlayerStyle.MINIMAL_COMPACT) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InAppFloatingLyricsOverlay(
    playbackState: AudioPlaybackUiState,
    config: FloatingLyricsConfig,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!config.inAppEnabled || playbackState.currentTrack == null) return

    var offsetY by remember { mutableFloatStateOf(160f) }
    val presetColors = listOf(
        Color(0xFFF8FAFF),
        Color(0xFFFFD166),
        Color(0xFF74C0FC),
        Color(0xFF63E6BE)
    )
    val textColor = presetColors[config.colorPreset.coerceIn(0, presetColors.lastIndex)]

    Box(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(0, offsetY.roundToInt()) }
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Color(0xFF101624).copy(alpha = config.bgAlpha.coerceIn(0.25f, 0.95f)),
            shape = RoundedCornerShape(18.dp),
            shadowElevation = 10.dp,
            modifier = Modifier
                .pointerInput(config.locked) {
                    if (!config.locked) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetY = (offsetY + dragAmount.y).coerceIn(40f, 1400f)
                        }
                    }
                }
                .testTag("inapp_floating_lyrics_pill")
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = playbackState.currentLyricText.ifBlank {
                            playbackState.currentTrack?.title.orEmpty()
                        },
                        color = textColor,
                        fontSize = config.fontSizeSp.coerceIn(13f, 22f).sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    playbackState.currentLyricTranslation?.let { trans ->
                        Text(
                            text = trans,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!config.locked) {
                    IconButton(onClick = onClose) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "关闭应用内悬浮歌词",
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
