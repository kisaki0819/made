package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AppSettingsAlt
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.CardSurfaceStyle
import com.example.model.MediaFile
import com.example.model.SortOrder
import com.example.model.UiCustomizationConfig
import com.example.model.VideoCategory
import com.example.model.VideoViewMode
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.ui.theme.TechMonoFontFamily
import com.example.viewmodel.MediaGroup

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoScreen(
    videoList: List<MediaFile>,
    groups: List<MediaGroup>,
    selectedCategory: VideoCategory,
    selectedGroupKey: String?,
    searchQuery: String,
    sortOrder: SortOrder,
    viewMode: VideoViewMode,
    customization: UiCustomizationConfig = UiCustomizationConfig(),
    hasMediaPermission: Boolean,
    onRequestPermission: () -> Unit,
    onSelectCategory: (VideoCategory) -> Unit,
    onSelectGroup: (String?) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onViewModeChange: (VideoViewMode) -> Unit,
    onPlayVideo: (List<MediaFile>, Int) -> Unit,
    onAddToPlaylist: (MediaFile) -> Unit,
    onShowDetails: (MediaFile) -> Unit,
    onOpenScanSheet: () -> Unit,
    onOpenDefaultAppSettings: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showViewMenu by remember { mutableStateOf(false) }

    val activeGroup = remember(groups, selectedGroupKey) {
        if (selectedGroupKey == null) null else groups.firstOrNull { it.key == selectedGroupKey }
    }

    BackHandler(enabled = activeGroup != null) {
        onSelectGroup(null)
    }

    val displayedVideos = activeGroup?.items ?: videoList

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                if (activeGroup != null) {
                    Column {
                        Text(
                            text = activeGroup.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = activeGroup.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column {
                        Text("视频库", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = if (videoList.isEmpty()) "原画硬解 · 无损影音"
                            else "共 ${videoList.size} 个本地原画视频",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            navigationIcon = {
                if (activeGroup != null) {
                    IconButton(onClick = { onSelectGroup(null) }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回视频分类")
                    }
                }
            },
            actions = {
                IconButton(
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) onSearchChange("")
                    },
                    modifier = Modifier.testTag("video_search_toggle")
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "搜索视频"
                    )
                }
                Box {
                    IconButton(
                        onClick = { showViewMenu = true },
                        modifier = Modifier.testTag("video_layout_toggle")
                    ) {
                        Icon(
                            imageVector = videoViewModeIcon(viewMode),
                            contentDescription = "切换视频视图"
                        )
                    }
                    DropdownMenu(
                        expanded = showViewMenu,
                        onDismissRequest = { showViewMenu = false }
                    ) {
                        VideoViewMode.entries.forEach { mode ->
                            val selected = mode == viewMode
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = mode.label,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                        Text(
                                            text = mode.desc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = videoViewModeIcon(mode),
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailingIcon = if (selected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = "已选中", tint = MaterialTheme.colorScheme.primary) }
                                } else null,
                                onClick = {
                                    onViewModeChange(mode)
                                    showViewMenu = false
                                }
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onOpenScanSheet,
                    modifier = Modifier.testTag("video_scan_button")
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = "扫描本地视频")
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "视频排序与设置")
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        SortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = order.label,
                                        color = if (order == sortOrder) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    onSortChange(order)
                                    showSortMenu = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("设为默认播放器") },
                            leadingIcon = { Icon(Icons.Rounded.AppSettingsAlt, contentDescription = null) },
                            onClick = {
                                showSortMenu = false
                                onOpenDefaultAppSettings()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("外观工坊与 120Hz") },
                            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                            onClick = {
                                showSortMenu = false
                                onOpenSettings()
                            }
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        AnimatedVisibility(visible = showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("搜索视频名称、文件夹、4K/1080P…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清空搜索")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("video_search_input")
            )
        }

        if (activeGroup == null) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(VideoCategory.entries, key = { it.name }) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { onSelectCategory(category) },
                        label = { Text(category.label) },
                        leadingIcon = if (category == VideoCategory.RESOLUTION) {
                            {
                                Icon(
                                    Icons.Rounded.HighQuality,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        } else null,
                        modifier = Modifier.testTag("video_cat_${category.name.lowercase()}")
                    )
                }
            }

            if (customization.showQuickShortcutDeck) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "vid_quick_layout") {
                        FeatureShortcutPill(
                            icon = videoViewModeIcon(viewMode),
                            title = viewMode.label,
                            caption = "点击切换 4 种视图",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = {
                                val all = VideoViewMode.entries
                                onViewModeChange(all[(all.indexOf(viewMode) + 1) % all.size])
                            }
                        )
                    }
                    item(key = "vid_quick_default") {
                        FeatureShortcutPill(
                            icon = Icons.Rounded.AppSettingsAlt,
                            title = "默认播放器",
                            caption = "设为系统默认视频",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = onOpenDefaultAppSettings
                        )
                    }
                    item(key = "vid_quick_scan") {
                        FeatureShortcutPill(
                            icon = Icons.Rounded.Radar,
                            title = "扫描视频",
                            caption = "索引本地 4K 原画",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = onOpenScanSheet
                        )
                    }
                    item(key = "vid_quick_theme") {
                        FeatureShortcutPill(
                            icon = Icons.Rounded.Palette,
                            title = "外观工坊",
                            caption = "套装·材质·120Hz",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = onOpenSettings
                        )
                    }
                }
            }
        }

        if (!hasMediaPermission && videoList.isEmpty()) {
            PermissionAndScanCard(
                title = "授权访问本地视频库",
                description = "授权后即刻展示设备中的所有 MP4 / MKV / MOV 原画视频，支持硬解直出与多音轨字幕。",
                onRequestPermission = onRequestPermission,
                onOpenScan = onOpenScanSheet,
                isVideo = true
            )
        } else if (videoList.isEmpty()) {
            EmptyLibraryCard(
                title = "暂无本地视频",
                description = "点击下方「扫描本地媒体」索引设备视频，或选择存放影片的本地文件夹。",
                onOpenScan = onOpenScanSheet,
                isVideo = true
            )
        } else {
            val isGroupOverview = activeGroup == null &&
                (selectedCategory == VideoCategory.FOLDER ||
                    selectedCategory == VideoCategory.RESOLUTION ||
                    selectedCategory == VideoCategory.DURATION)

            if (isGroupOverview) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(groups, key = { it.key }) { group ->
                        VideoGroupCard(
                            group = group,
                            category = selectedCategory,
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = { onSelectGroup(group.key) }
                        )
                    }
                }
            } else {
                when (viewMode) {
                    VideoViewMode.GRID_2COL -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 172.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = displayedVideos,
                            key = { _, item -> item.uri },
                            contentType = { _, _ -> "video_grid_2col" }
                        ) { index, video ->
                            VideoGridCard(
                                video = video,
                                cardStyle = customization.cardSurfaceStyle,
                                showQualityBadges = customization.showQualityBadges,
                                onClick = { onPlayVideo(displayedVideos, index) },
                                onAddToPlaylist = { onAddToPlaylist(video) },
                                onShowDetails = { onShowDetails(video) }
                            )
                        }
                    }

                    VideoViewMode.COMPACT_GRID -> LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 108.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = displayedVideos,
                            key = { _, item -> item.uri },
                            contentType = { _, _ -> "video_compact_grid" }
                        ) { index, video ->
                            VideoCompactGridTile(
                                video = video,
                                cardStyle = customization.cardSurfaceStyle,
                                showQualityBadges = customization.showQualityBadges,
                                onClick = { onPlayVideo(displayedVideos, index) }
                            )
                        }
                    }

                    VideoViewMode.CINEMA_LARGE -> LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = displayedVideos,
                            key = { _, item -> item.uri },
                            contentType = { _, _ -> "video_cinema" }
                        ) { index, video ->
                            VideoCinemaCard(
                                video = video,
                                cardStyle = customization.cardSurfaceStyle,
                                showQualityBadges = customization.showQualityBadges,
                                onClick = { onPlayVideo(displayedVideos, index) },
                                onAddToPlaylist = { onAddToPlaylist(video) },
                                onShowDetails = { onShowDetails(video) }
                            )
                        }
                    }

                    VideoViewMode.LIST -> LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = displayedVideos,
                            key = { _, item -> item.uri },
                            contentType = { _, _ -> "video_list" }
                        ) { index, video ->
                            VideoListRow(
                                video = video,
                                cardStyle = customization.cardSurfaceStyle,
                                showQualityBadges = customization.showQualityBadges,
                                onClick = { onPlayVideo(displayedVideos, index) },
                                onAddToPlaylist = { onAddToPlaylist(video) },
                                onShowDetails = { onShowDetails(video) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun videoViewModeIcon(mode: VideoViewMode) = when (mode) {
    VideoViewMode.GRID_2COL -> Icons.Rounded.GridView
    VideoViewMode.LIST -> Icons.AutoMirrored.Rounded.ViewList
    VideoViewMode.CINEMA_LARGE -> Icons.Rounded.ViewAgenda
    VideoViewMode.COMPACT_GRID -> Icons.Rounded.Apps
}

@Composable
private fun VideoItemMenuButton(
    onAddToPlaylist: () -> Unit,
    onShowDetails: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuExpanded = true }) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = "视频更多选项",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("添加到播放列表") },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                onClick = {
                    menuExpanded = false
                    onAddToPlaylist()
                }
            )
            DropdownMenuItem(
                text = { Text("原画规格与详情") },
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
private fun VideoThumbnailBox(
    video: MediaFile,
    aspectRatio: Float,
    showQualityBadges: Boolean,
    showCenterPlayBadge: Boolean = false,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val progress = if (video.durationMs > 0L && video.lastPositionMs > 0L) {
        (video.lastPositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        AsyncImage(
            model = video.uri,
            contentDescription = video.title,
            placeholder = painterResource(R.drawable.img_default_video_banner_1798315194362),
            error = painterResource(R.drawable.img_default_video_banner_1798315194362),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                    )
                )
        )
        if (showCenterPlayBadge) {
            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
        if (showQualityBadges) {
            val isHighRes = video.resolutionBadge.startsWith("4K") || video.resolutionBadge.startsWith("2K")
            Surface(
                color = if (isHighRes) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f)
                else Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(if (compact) 4.dp else 6.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(if (compact) 5.dp else 8.dp)
            ) {
                Text(
                    text = video.resolutionBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isHighRes) MaterialTheme.colorScheme.onTertiaryContainer else Color.White,
                    modifier = Modifier.padding(horizontal = if (compact) 4.dp else 6.dp, vertical = if (compact) 1.dp else 2.dp)
                )
            }
        }
        Surface(
            color = Color.Black.copy(alpha = 0.72f),
            shape = RoundedCornerShape(if (compact) 4.dp else 6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(if (compact) 5.dp else 8.dp)
        ) {
            Text(
                text = formatDuration(video.durationMs),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = TechMonoFontFamily),
                color = Color.White,
                modifier = Modifier.padding(horizontal = if (compact) 4.dp else 6.dp, vertical = if (compact) 1.dp else 2.dp)
            )
        }
        if (progress > 0.02f) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun VideoGridCard(
    video: MediaFile,
    cardStyle: CardSurfaceStyle,
    showQualityBadges: Boolean,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowDetails: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = styledCardColor(cardStyle),
        border = styledCardBorder(cardStyle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            VideoThumbnailBox(
                video = video,
                aspectRatio = 16f / 10f,
                showQualityBadges = showQualityBadges,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${video.folderName} · ${formatFileSize(video.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                VideoItemMenuButton(
                    onAddToPlaylist = onAddToPlaylist,
                    onShowDetails = onShowDetails
                )
            }
        }
    }
}

@Composable
private fun VideoCompactGridTile(
    video: MediaFile,
    cardStyle: CardSurfaceStyle,
    showQualityBadges: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = styledCardColor(cardStyle),
        border = styledCardBorder(cardStyle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            VideoThumbnailBox(
                video = video,
                aspectRatio = 1f,
                showQualityBadges = showQualityBadges,
                compact = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = video.title,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun VideoCinemaCard(
    video: MediaFile,
    cardStyle: CardSurfaceStyle,
    showQualityBadges: Boolean,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowDetails: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = styledCardColor(cardStyle),
        border = styledCardBorder(cardStyle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            VideoThumbnailBox(
                video = video,
                aspectRatio = 16f / 9f,
                showQualityBadges = showQualityBadges,
                showCenterPlayBadge = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = video.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(video.folderName)
                            append(" · ")
                            append(formatFileSize(video.sizeBytes))
                            if (video.width > 0 && video.height > 0) {
                                append(" · ${video.width}×${video.height}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                VideoItemMenuButton(
                    onAddToPlaylist = onAddToPlaylist,
                    onShowDetails = onShowDetails
                )
            }
        }
    }
}

@Composable
private fun VideoListRow(
    video: MediaFile,
    cardStyle: CardSurfaceStyle,
    showQualityBadges: Boolean,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowDetails: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = styledCardColor(cardStyle),
        border = styledCardBorder(cardStyle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VideoThumbnailBox(
                video = video,
                aspectRatio = 16f / 10f,
                showQualityBadges = false,
                compact = true,
                modifier = Modifier
                    .width(124.dp)
                    .clip(RoundedCornerShape(10.dp))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (showQualityBadges) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = video.resolutionBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = formatFileSize(video.sizeBytes),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = TechMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = video.folderName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            VideoItemMenuButton(
                onAddToPlaylist = onAddToPlaylist,
                onShowDetails = onShowDetails
            )
        }
    }
}

@Composable
private fun VideoGroupCard(
    group: MediaGroup,
    category: VideoCategory,
    cardStyle: CardSurfaceStyle,
    onClick: () -> Unit
) {
    val icon = when (category) {
        VideoCategory.FOLDER -> Icons.Rounded.Folder
        VideoCategory.RESOLUTION -> Icons.Rounded.HighQuality
        else -> Icons.Rounded.Schedule
    }
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = styledCardColor(cardStyle),
        border = styledCardBorder(cardStyle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (group.coverUri != null) {
                    AsyncImage(
                        model = group.coverUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = Color.White)
                    }
                } else {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(group.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    group.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Rounded.PlayArrow, contentDescription = "打开分类", tint = MaterialTheme.colorScheme.primary)
        }
    }
}
