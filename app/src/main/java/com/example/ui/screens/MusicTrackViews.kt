package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CardSurfaceStyle
import com.example.model.CustomSongCategory
import com.example.model.MediaFile
import com.example.model.UiCustomizationConfig
import com.example.model.formatDuration
import com.example.ui.components.categoryAccentColor
import com.example.ui.theme.TechMonoFontFamily

@Composable
internal fun AudioTrackOverflowMenuButton(
    isFavorite: Boolean,
    activeCustomCategoryId: Long?,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAssignCustomCategory: () -> Unit,
    onRemoveFromActiveCategory: () -> Unit,
    onRecognizeLyrics: () -> Unit,
    onShowDetails: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuExpanded = true }) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = "歌曲更多操作",
                tint = tint
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = {
                    Column {
                        Text("归入自定义分类")
                        Text(
                            "按心情、语种或曲风自由归类",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                leadingIcon = { Icon(Icons.Rounded.Category, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                onClick = {
                    menuExpanded = false
                    onAssignCustomCategory()
                }
            )
            if (activeCustomCategoryId != null) {
                DropdownMenuItem(
                    text = { Text("从此分类移出", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    onClick = {
                        menuExpanded = false
                        onRemoveFromActiveCategory()
                    }
                )
            }
            DropdownMenuItem(
                text = {
                    Column {
                        Text("智能识词与外语翻译")
                        Text(
                            "网易云 / QQ 双语直译 · 云端 AI",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                leadingIcon = { Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
                onClick = {
                    menuExpanded = false
                    onRecognizeLyrics()
                }
            )
            DropdownMenuItem(
                text = {
                    Column {
                        Text("下一首播放")
                        Text(
                            "插队到当前歌曲之后",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onPlayNext()
                }
            )
            DropdownMenuItem(
                text = { Text(if (isFavorite) "取消收藏" else "收藏到我喜欢") },
                leadingIcon = {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                },
                onClick = {
                    menuExpanded = false
                    onToggleFavorite()
                }
            )
            DropdownMenuItem(
                text = { Text("添加到播放列表") },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onAddToPlaylist()
                }
            )
            DropdownMenuItem(
                text = {
                    Column {
                        Text("音质与文件详情")
                        Text(
                            "查看码率、采样率与格式",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onShowDetails()
                }
            )
        }
    }
}

@Composable
private fun TrackBadgesRow(
    track: MediaFile,
    showQualityBadges: Boolean,
    hasLyrics: Boolean,
    assignedCategories: List<CustomSongCategory>,
    trailingText: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showQualityBadges) {
            if (track.isLossless) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = track.audioQualityBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            } else if (track.extension.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = track.extension.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
        if (hasLyrics) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = "词",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        assignedCategories.take(1).forEach { cat ->
            Surface(
                color = categoryAccentColor(cat.colorIndex).copy(alpha = 0.22f),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = cat.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = categoryAccentColor(cat.colorIndex),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
        Text(
            text = trailingText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

/** 1. 经典列表视图 */
@Composable
fun AudioTrackRow(
    track: MediaFile,
    customization: UiCustomizationConfig,
    hasLyrics: Boolean,
    assignedCategories: List<CustomSongCategory>,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    activeCustomCategoryId: Long?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAssignCustomCategory: () -> Unit,
    onRemoveFromActiveCategory: () -> Unit,
    onRecognizeLyrics: () -> Unit,
    onShowDetails: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_default_album_art_1798315194686)
    } else null
    val thumbSize = customization.listDensity.thumbDp.dp
    val vPad = customization.listDensity.verticalPadDp.dp

    val trackRowColor = when {
        isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        customization.cardSurfaceStyle == CardSurfaceStyle.GLASS_BORDER ->
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.42f)
        else -> Color.Transparent
    }
    val trackRowBorder = when {
        isCurrent && customization.cardSurfaceStyle == CardSurfaceStyle.GLASS_BORDER ->
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.48f))
        customization.cardSurfaceStyle == CardSurfaceStyle.GLASS_BORDER ->
            BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f))
        else -> null
    }

    Surface(
        onClick = onClick,
        color = trackRowColor,
        border = trackRowBorder,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = vPad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(thumbSize)
                    .clip(RoundedCornerShape((customization.cornerStyle.cardDp / 1.5f).dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = track.albumArtUri ?: R.drawable.img_default_album_art_1798315194686,
                    contentDescription = "专辑封面",
                    placeholder = previewPainter ?: painterResource(R.drawable.img_default_album_art_1798315194686),
                    error = painterResource(R.drawable.img_default_album_art_1798315194686),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(thumbSize)
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                            contentDescription = "当前播放",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TrackBadgesRow(
                    track = track,
                    showQualityBadges = customization.showQualityBadges,
                    hasLyrics = hasLyrics,
                    assignedCategories = assignedCategories,
                    trailingText = "${track.artist} · ${track.album}"
                )
            }

            Text(
                text = formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = TechMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AudioTrackOverflowMenuButton(
                isFavorite = isFavorite,
                activeCustomCategoryId = activeCustomCategoryId,
                onToggleFavorite = onToggleFavorite,
                onPlayNext = onPlayNext,
                onAddToPlaylist = onAddToPlaylist,
                onAssignCustomCategory = onAssignCustomCategory,
                onRemoveFromActiveCategory = onRemoveFromActiveCategory,
                onRecognizeLyrics = onRecognizeLyrics,
                onShowDetails = onShowDetails
            )
        }
    }
}

/** 2. 极简紧凑视图（序号 + 高信息密度） */
@Composable
fun AudioCompactRow(
    index: Int,
    track: MediaFile,
    customization: UiCustomizationConfig,
    hasLyrics: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    activeCustomCategoryId: Long?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAssignCustomCategory: () -> Unit,
    onRemoveFromActiveCategory: () -> Unit,
    onRecognizeLyrics: () -> Unit,
    onShowDetails: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f) else Color.Transparent,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.width(28.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isCurrent) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                        contentDescription = "当前播放",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = String.format("%02d", index + 1),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = TechMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TrackBadgesRow(
                    track = track,
                    showQualityBadges = customization.showQualityBadges,
                    hasLyrics = hasLyrics,
                    assignedCategories = emptyList(),
                    trailingText = track.artist
                )
            }

            Text(
                text = formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = TechMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AudioTrackOverflowMenuButton(
                isFavorite = isFavorite,
                activeCustomCategoryId = activeCustomCategoryId,
                onToggleFavorite = onToggleFavorite,
                onPlayNext = onPlayNext,
                onAddToPlaylist = onAddToPlaylist,
                onAssignCustomCategory = onAssignCustomCategory,
                onRemoveFromActiveCategory = onRemoveFromActiveCategory,
                onRecognizeLyrics = onRecognizeLyrics,
                onShowDetails = onShowDetails
            )
        }
    }
}

/** 3. 双列封面网格视图 */
@Composable
fun AudioGridCard(
    track: MediaFile,
    customization: UiCustomizationConfig,
    hasLyrics: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    activeCustomCategoryId: Long?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAssignCustomCategory: () -> Unit,
    onRemoveFromActiveCategory: () -> Unit,
    onRecognizeLyrics: () -> Unit,
    onShowDetails: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        else styledCardColor(customization.cardSurfaceStyle),
        border = if (isCurrent) BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
        else styledCardBorder(customization.cardSurfaceStyle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                AsyncImage(
                    model = track.albumArtUri ?: R.drawable.img_default_album_art_1798315194686,
                    contentDescription = track.title,
                    placeholder = painterResource(R.drawable.img_default_album_art_1798315194686),
                    error = painterResource(R.drawable.img_default_album_art_1798315194686),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )
                if (customization.showQualityBadges && (track.isLossless || track.extension.isNotBlank())) {
                    Surface(
                        color = if (track.isLossless) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f)
                        else Color.Black.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = if (track.isLossless) track.audioQualityBadge else track.extension.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (track.isLossless) MaterialTheme.colorScheme.onTertiaryContainer else Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (hasLyrics) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "词",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                Surface(
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.65f),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isCurrent && isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (isCurrent) MaterialTheme.colorScheme.onPrimary else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Text(
                    text = formatDuration(track.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = TechMonoFontFamily),
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AudioTrackOverflowMenuButton(
                    isFavorite = isFavorite,
                    activeCustomCategoryId = activeCustomCategoryId,
                    onToggleFavorite = onToggleFavorite,
                    onPlayNext = onPlayNext,
                    onAddToPlaylist = onAddToPlaylist,
                    onAssignCustomCategory = onAssignCustomCategory,
                    onRemoveFromActiveCategory = onRemoveFromActiveCategory,
                    onRecognizeLyrics = onRecognizeLyrics,
                    onShowDetails = onShowDetails
                )
            }
        }
    }
}

/** 4. 沉浸大图画廊视图 */
@Composable
fun AudioGalleryCard(
    track: MediaFile,
    customization: UiCustomizationConfig,
    hasLyrics: Boolean,
    assignedCategories: List<CustomSongCategory>,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    activeCustomCategoryId: Long?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAssignCustomCategory: () -> Unit,
    onRemoveFromActiveCategory: () -> Unit,
    onRecognizeLyrics: () -> Unit,
    onShowDetails: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
        else styledCardColor(customization.cardSurfaceStyle),
        border = if (isCurrent) BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
        else styledCardBorder(customization.cardSurfaceStyle),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = track.albumArtUri ?: R.drawable.img_default_album_art_1798315194686,
                    contentDescription = track.title,
                    placeholder = painterResource(R.drawable.img_default_album_art_1798315194686),
                    error = painterResource(R.drawable.img_default_album_art_1798315194686),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                            contentDescription = "正在播放",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} · ${track.album}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val specSummary = buildString {
                    append(formatDuration(track.durationMs))
                    if (track.bitrateKbps > 0) append(" · ${track.bitrateKbps} kbps")
                    if (track.sampleRateHz > 0) append(" · ${track.sampleRateHz / 1000}kHz")
                }
                TrackBadgesRow(
                    track = track,
                    showQualityBadges = customization.showQualityBadges,
                    hasLyrics = hasLyrics,
                    assignedCategories = assignedCategories,
                    trailingText = specSummary
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorite) "取消收藏" else "收藏歌曲",
                        tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AudioTrackOverflowMenuButton(
                    isFavorite = isFavorite,
                    activeCustomCategoryId = activeCustomCategoryId,
                    onToggleFavorite = onToggleFavorite,
                    onPlayNext = onPlayNext,
                    onAddToPlaylist = onAddToPlaylist,
                    onAssignCustomCategory = onAssignCustomCategory,
                    onRemoveFromActiveCategory = onRemoveFromActiveCategory,
                    onRecognizeLyrics = onRecognizeLyrics,
                    onShowDetails = onShowDetails
                )
            }
        }
    }
}
