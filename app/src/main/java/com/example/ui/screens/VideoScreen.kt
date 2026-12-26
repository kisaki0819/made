package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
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
    isGridMode: Boolean,
    customization: UiCustomizationConfig = UiCustomizationConfig(),
    hasMediaPermission: Boolean,
    onRequestPermission: () -> Unit,
    onSelectCategory: (VideoCategory) -> Unit,
    onSelectGroup: (String?) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onToggleGridMode: () -> Unit,
    onPlayVideo: (List<MediaFile>, Int) -> Unit,
    onAddToPlaylist: (MediaFile) -> Unit,
    onShowDetails: (MediaFile) -> Unit,
    onOpenScanSheet: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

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
                IconButton(
                    onClick = onToggleGridMode,
                    modifier = Modifier.testTag("video_layout_toggle")
                ) {
                    Icon(
                        imageVector = if (isGridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = "切换网格或列表视图"
                    )
                }
                IconButton(
                    onClick = onOpenScanSheet,
                    modifier = Modifier.testTag("video_scan_button")
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = "扫描本地视频")
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "视频排序")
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
                            text = { Text("外观与偏好设置") },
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

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "vid_quick_scan") {
                    FeatureShortcutPill(
                        icon = Icons.Rounded.Radar,
                        title = "扫描视频",
                        caption = "索引本地4K原画",
                        cardStyle = customization.cardSurfaceStyle,
                        onClick = onOpenScanSheet
                    )
                }
                item(key = "vid_quick_layout") {
                    FeatureShortcutPill(
                        icon = if (isGridMode) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        title = if (isGridMode) "列表视图" else "网格视图",
                        caption = "切换视频排版样式",
                        cardStyle = customization.cardSurfaceStyle,
                        onClick = onToggleGridMode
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
            } else if (isGridMode) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 172.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = displayedVideos,
                        key = { _, item -> item.uri },
                        contentType = { _, _ -> "video_grid" }
                    ) { index, video ->
                        VideoGridCard(
                            video = video,
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = { onPlayVideo(displayedVideos, index) },
                            onAddToPlaylist = { onAddToPlaylist(video) },
                            onShowDetails = { onShowDetails(video) }
                        )
                    }
                }
            } else {
                LazyColumn(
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

@Composable
private fun VideoGridCard(
    video: MediaFile,
    cardStyle: CardSurfaceStyle,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowDetails: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val progress = if (video.durationMs > 0L && video.lastPositionMs > 0L) {
        (video.lastPositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = styledCardColor(cardStyle),
        border = styledCardBorder(cardStyle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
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
                // Resolution badge
                Surface(
                    color = if (video.resolutionBadge.startsWith("4K") || video.resolutionBadge.startsWith("2K"))
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f)
                    else Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = video.resolutionBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (video.resolutionBadge.startsWith("4K") || video.resolutionBadge.startsWith("2K"))
                            MaterialTheme.colorScheme.onTertiaryContainer
                        else Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                // Duration badge
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = formatDuration(video.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
        }
    }
}

@Composable
private fun VideoListRow(
    video: MediaFile,
    cardStyle: CardSurfaceStyle,
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowDetails: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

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
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(10.dp))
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
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                ) {
                    Text(
                        text = formatDuration(video.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }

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

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "更多选项")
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
