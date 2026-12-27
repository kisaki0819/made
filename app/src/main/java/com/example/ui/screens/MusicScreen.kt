package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AppSettingsAlt
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.model.AutoBatchLyricsProgress
import com.example.model.CardSurfaceStyle
import com.example.model.CustomSongCategory
import com.example.model.MediaFile
import com.example.model.MusicCategory
import com.example.model.MusicViewMode
import com.example.model.SleepTimerState
import com.example.model.SortOrder
import com.example.model.UiCustomizationConfig
import com.example.ui.components.categoryAccentColor
import com.example.viewmodel.MediaGroup

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicScreen(
    audioList: List<MediaFile>,
    groups: List<MediaGroup>,
    customCategories: List<CustomSongCategory>,
    songCategoryIdsMap: Map<String, Set<Long>>,
    savedLyricsUris: Set<String>,
    autoBatchProgress: AutoBatchLyricsProgress,
    selectedCategory: MusicCategory,
    selectedGroupKey: String?,
    searchQuery: String,
    sortOrder: SortOrder,
    viewMode: MusicViewMode,
    customization: UiCustomizationConfig,
    currentPlayingUri: String?,
    isPlaying: Boolean,
    favoriteUris: Set<String>,
    sleepTimer: SleepTimerState,
    hasMediaPermission: Boolean,
    onRequestPermission: () -> Unit,
    onSelectCategory: (MusicCategory) -> Unit,
    onSelectGroup: (String?) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onViewModeChange: (MusicViewMode) -> Unit,
    onPlayTrack: (List<MediaFile>, Int) -> Unit,
    onShufflePlay: (List<MediaFile>) -> Unit,
    onPlayNext: (MediaFile) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (MediaFile) -> Unit,
    onAssignCustomCategory: (MediaFile) -> Unit,
    onCreateCustomCategoryClick: () -> Unit,
    onEditCustomCategoryClick: (CustomSongCategory) -> Unit,
    onDeleteCustomCategory: (Long) -> Unit,
    onBatchAddSongsToCategory: (CustomSongCategory) -> Unit,
    onRemoveSongFromCategory: (Long, String) -> Unit,
    onRecognizeLyrics: (MediaFile) -> Unit,
    onOpenGlobalAutoLyricsCenter: () -> Unit,
    onCancelAutoBatchLyrics: () -> Unit,
    onShowDetails: (MediaFile) -> Unit,
    onOpenScanSheet: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenFloatingLyrics: () -> Unit,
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
    val activeCustomCategory = remember(customCategories, activeGroup) {
        activeGroup?.customCategoryId?.let { id -> customCategories.firstOrNull { it.id == id } }
    }
    val categoryById = remember(customCategories) { customCategories.associateBy { it.id } }

    BackHandler(enabled = activeGroup != null) {
        onSelectGroup(null)
    }

    val displayedTracks = activeGroup?.items ?: audioList
    val losslessCount = remember(audioList) { audioList.count { it.isLossless } }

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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("音乐库", style = MaterialTheme.typography.headlineSmall)
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = if (audioList.isEmpty()) "无损本地音乐 · 自动识词与双语翻译"
                            else "共 ${audioList.size} 首 · ${losslessCount} 首无损 · 已配词 ${savedLyricsUris.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            navigationIcon = {
                if (activeGroup != null) {
                    IconButton(onClick = { onSelectGroup(null) }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回分类")
                    }
                }
            },
            actions = {
                IconButton(
                    onClick = {
                        showSearch = !showSearch
                        if (!showSearch) onSearchChange("")
                    },
                    modifier = Modifier.testTag("music_search_toggle")
                ) {
                    Icon(
                        imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "搜索音乐"
                    )
                }
                Box {
                    IconButton(
                        onClick = { showViewMenu = true },
                        modifier = Modifier.testTag("music_view_mode_button")
                    ) {
                        Icon(
                            imageVector = musicViewModeIcon(viewMode),
                            contentDescription = "切换音频视图"
                        )
                    }
                    DropdownMenu(
                        expanded = showViewMenu,
                        onDismissRequest = { showViewMenu = false }
                    ) {
                        MusicViewMode.entries.forEach { mode ->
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
                                        imageVector = musicViewModeIcon(mode),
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
                    modifier = Modifier.testTag("music_scan_button")
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = "本地媒体扫描")
                }
                Box {
                    IconButton(onClick = { showSortMenu = true }) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "排序与设置")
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
                            text = { Text("自动识词与外语翻译") },
                            leadingIcon = { Icon(Icons.Rounded.Translate, contentDescription = null) },
                            onClick = {
                                showSortMenu = false
                                onOpenGlobalAutoLyricsCenter()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("音效均衡器") },
                            leadingIcon = { Icon(Icons.Rounded.Equalizer, contentDescription = null) },
                            onClick = {
                                showSortMenu = false
                                onOpenEqualizer()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("桌面悬浮歌词") },
                            leadingIcon = { Icon(Icons.Rounded.Subtitles, contentDescription = null) },
                            onClick = {
                                showSortMenu = false
                                onOpenFloatingLyrics()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (sleepTimer.isActive) "定时关闭 (已开启)" else "定时关闭") },
                            leadingIcon = { Icon(Icons.Rounded.Timer, contentDescription = null) },
                            onClick = {
                                showSortMenu = false
                                onOpenSleepTimer()
                            }
                        )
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
                placeholder = { Text("搜索歌曲、歌手、专辑、FLAC…") },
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
                    .testTag("music_search_input")
            )
        }

        // Live Background Auto-Recognition & Foreign Translation Banner
        AnimatedVisibility(visible = autoBatchProgress.isRunning) {
            Surface(
                onClick = onOpenGlobalAutoLyricsCenter,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "自动识别与翻译全库 (${autoBatchProgress.processedCount}/${autoBatchProgress.totalCount}) · ${autoBatchProgress.currentTitle}",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = autoBatchProgress.statusNote.ifBlank { "正在自动匹配同步歌词并翻译外语歌曲…" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onCancelAutoBatchLyrics) {
                            Icon(
                                Icons.Rounded.StopCircle,
                                contentDescription = "暂停自动识别",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = {
                            if (autoBatchProgress.totalCount > 0)
                                autoBatchProgress.processedCount.toFloat() / autoBatchProgress.totalCount
                            else 0f
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // Category Filter Bar + Quick Feature Helper Deck
        if (activeGroup == null) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(MusicCategory.entries, key = { it.name }) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { onSelectCategory(category) },
                        label = { Text(category.label) },
                        leadingIcon = when (category) {
                            MusicCategory.CUSTOM -> {
                                {
                                    Icon(
                                        Icons.Rounded.Category,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            MusicCategory.LOSSLESS -> {
                                {
                                    Icon(
                                        Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            else -> null
                        },
                        modifier = Modifier.testTag("music_cat_${category.name.lowercase()}")
                    )
                }
            }

            if (customization.showQuickShortcutDeck) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "quick_auto_translate") {
                        FeatureShortcutPill(
                            icon = Icons.Rounded.Translate,
                            title = "自动识词/译文",
                            caption = "网易云/QQ双语直译",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = onOpenGlobalAutoLyricsCenter
                        )
                    }
                    item(key = "quick_equalizer") {
                        FeatureShortcutPill(
                            icon = Icons.Rounded.Equalizer,
                            title = "音效均衡器",
                            caption = "重低音·3D环绕·5段EQ",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = onOpenEqualizer
                        )
                    }
                    item(key = "quick_custom_cat") {
                        FeatureShortcutPill(
                            icon = Icons.Rounded.Category,
                            title = "自定义分类",
                            caption = "按心情/曲风归类",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = { onSelectCategory(MusicCategory.CUSTOM) }
                        )
                    }
                    item(key = "quick_appearance") {
                        FeatureShortcutPill(
                            icon = Icons.Rounded.Palette,
                            title = "外观工坊",
                            caption = "套装·频谱·120Hz",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = onOpenSettings
                        )
                    }
                    item(key = "quick_scan") {
                        FeatureShortcutPill(
                            icon = Icons.Rounded.Radar,
                            title = "本地扫描",
                            caption = "全机/自定义目录",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = onOpenScanSheet
                        )
                    }
                    item(key = "quick_floating_lyrics") {
                        FeatureShortcutPill(
                            icon = Icons.Rounded.Subtitles,
                            title = "桌面歌词",
                            caption = "跨应用悬浮同步",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = onOpenFloatingLyrics
                        )
                    }
                    item(key = "quick_view_mode") {
                        FeatureShortcutPill(
                            icon = musicViewModeIcon(viewMode),
                            title = viewMode.label,
                            caption = "点击切换 4 种视图",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = {
                                val all = MusicViewMode.entries
                                onViewModeChange(all[(all.indexOf(viewMode) + 1) % all.size])
                            }
                        )
                    }
                    item(key = "quick_default_app") {
                        FeatureShortcutPill(
                            icon = Icons.Rounded.AppSettingsAlt,
                            title = "默认播放器",
                            caption = "设为系统默认应用",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = onOpenDefaultAppSettings
                        )
                    }
                    item(key = "quick_sleep") {
                        FeatureShortcutPill(
                            icon = Icons.Rounded.Timer,
                            title = "定时关闭",
                            caption = if (sleepTimer.isActive) "计时已开启" else "到点渐弱暂停",
                            cardStyle = customization.cardSurfaceStyle,
                            onClick = onOpenSleepTimer
                        )
                    }
                }
            }
        }

        // Main Content
        if (selectedCategory == MusicCategory.CUSTOM && activeGroup == null) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "create_custom_category_header", contentType = "cat_header") {
                    Surface(
                        onClick = onCreateCustomCategoryClick,
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_custom_category_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("新建歌曲自定义分类", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "按曲风、语种、心情或使用场景自由分组管理您的音乐",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                items(groups, key = { it.key }, contentType = { "custom_category_card" }) { group ->
                    val catObj = group.customCategoryId?.let { categoryById[it] }
                    CustomCategoryCardRow(
                        group = group,
                        cardStyle = customization.cardSurfaceStyle,
                        onClick = { onSelectGroup(group.key) },
                        onEdit = { catObj?.let(onEditCustomCategoryClick) },
                        onBatchAdd = { catObj?.let(onBatchAddSongsToCategory) },
                        onDelete = { catObj?.let { onDeleteCustomCategory(it.id) } }
                    )
                }
            }
        } else if (!hasMediaPermission && audioList.isEmpty()) {
            PermissionAndScanCard(
                title = "授权访问本地音乐库",
                description = "授权后即刻展示设备中所有 FLAC / WAV / ALAC / MP3 音乐，自动识别同步歌词并支持外语翻译。",
                onRequestPermission = onRequestPermission,
                onOpenScan = onOpenScanSheet,
                isVideo = false
            )
        } else if (audioList.isEmpty()) {
            EmptyLibraryCard(
                title = "暂无本地音乐",
                description = "点击下方「扫描本地媒体」索引设备歌曲，或选择存放无损音乐与 .lrc 歌词的目录。",
                onOpenScan = onOpenScanSheet,
                isVideo = false
            )
        } else {
            val isGroupOverview = activeGroup == null &&
                (selectedCategory == MusicCategory.ARTIST ||
                    selectedCategory == MusicCategory.ALBUM ||
                    selectedCategory == MusicCategory.FOLDER)

            if (isGroupOverview) {
                if (selectedCategory == MusicCategory.ALBUM) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 156.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(groups, key = { it.key }, contentType = { "album_card" }) { group ->
                            AlbumGroupCard(
                                group = group,
                                cardStyle = customization.cardSurfaceStyle,
                                onClick = { onSelectGroup(group.key) }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(groups, key = { it.key }, contentType = { "music_group" }) { group ->
                            MusicGroupRow(
                                group = group,
                                isFolder = selectedCategory == MusicCategory.FOLDER,
                                cardStyle = customization.cardSurfaceStyle,
                                onClick = { onSelectGroup(group.key) }
                            )
                        }
                    }
                }
            } else if (viewMode == MusicViewMode.GRID) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 108.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(
                        key = "music_action_header_grid",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "action_header"
                    ) {
                        MusicActionHeaderRow(
                            trackCount = displayedTracks.size,
                            activeCustomCategory = activeCustomCategory,
                            onPlayAll = { onPlayTrack(displayedTracks, 0) },
                            onShufflePlay = { onShufflePlay(displayedTracks) },
                            onBatchAdd = { activeCustomCategory?.let(onBatchAddSongsToCategory) },
                            horizontalPadding = 0.dp
                        )
                    }

                    if (displayedTracks.isEmpty() && activeCustomCategory != null) {
                        item(key = "empty_custom_category_grid", span = { GridItemSpan(maxLineSpan) }) {
                            EmptyCustomCategoryPlaceholder()
                        }
                    }

                    itemsIndexed(
                        items = displayedTracks,
                        key = { _, item -> item.uri },
                        contentType = { _, _ -> "audio_grid" }
                    ) { index, track ->
                        AudioGridCard(
                            track = track,
                            customization = customization,
                            hasLyrics = track.uri in savedLyricsUris || !track.lrcUri.isNullOrBlank(),
                            isCurrent = track.uri == currentPlayingUri,
                            isPlaying = isPlaying && track.uri == currentPlayingUri,
                            isFavorite = track.uri in favoriteUris,
                            activeCustomCategoryId = activeCustomCategory?.id,
                            onClick = { onPlayTrack(displayedTracks, index) },
                            onToggleFavorite = { onToggleFavorite(track.uri) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onAssignCustomCategory = { onAssignCustomCategory(track) },
                            onRemoveFromActiveCategory = {
                                activeCustomCategory?.let { onRemoveSongFromCategory(it.id, track.uri) }
                            },
                            onRecognizeLyrics = { onRecognizeLyrics(track) },
                            onShowDetails = { onShowDetails(track) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 108.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "music_action_header", contentType = "action_header") {
                        MusicActionHeaderRow(
                            trackCount = displayedTracks.size,
                            activeCustomCategory = activeCustomCategory,
                            onPlayAll = { onPlayTrack(displayedTracks, 0) },
                            onShufflePlay = { onShufflePlay(displayedTracks) },
                            onBatchAdd = { activeCustomCategory?.let(onBatchAddSongsToCategory) }
                        )
                    }

                    if (displayedTracks.isEmpty() && activeCustomCategory != null) {
                        item(key = "empty_custom_category") {
                            EmptyCustomCategoryPlaceholder()
                        }
                    }

                    itemsIndexed(
                        items = displayedTracks,
                        key = { _, item -> item.uri },
                        contentType = { _, _ -> viewMode.name }
                    ) { index, track ->
                        val hasLyrics = track.uri in savedLyricsUris || !track.lrcUri.isNullOrBlank()
                        val assignedCategories = (songCategoryIdsMap[track.uri] ?: emptySet())
                            .mapNotNull { categoryById[it] }
                        val isCurrent = track.uri == currentPlayingUri
                        val isTrackPlaying = isPlaying && isCurrent
                        val isFav = track.uri in favoriteUris

                        when (viewMode) {
                            MusicViewMode.COMPACT -> AudioCompactRow(
                                index = index,
                                track = track,
                                customization = customization,
                                hasLyrics = hasLyrics,
                                isCurrent = isCurrent,
                                isPlaying = isTrackPlaying,
                                isFavorite = isFav,
                                activeCustomCategoryId = activeCustomCategory?.id,
                                onClick = { onPlayTrack(displayedTracks, index) },
                                onToggleFavorite = { onToggleFavorite(track.uri) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onAssignCustomCategory = { onAssignCustomCategory(track) },
                                onRemoveFromActiveCategory = {
                                    activeCustomCategory?.let { onRemoveSongFromCategory(it.id, track.uri) }
                                },
                                onRecognizeLyrics = { onRecognizeLyrics(track) },
                                onShowDetails = { onShowDetails(track) }
                            )
                            MusicViewMode.GALLERY -> AudioGalleryCard(
                                track = track,
                                customization = customization,
                                hasLyrics = hasLyrics,
                                assignedCategories = assignedCategories,
                                isCurrent = isCurrent,
                                isPlaying = isTrackPlaying,
                                isFavorite = isFav,
                                activeCustomCategoryId = activeCustomCategory?.id,
                                onClick = { onPlayTrack(displayedTracks, index) },
                                onToggleFavorite = { onToggleFavorite(track.uri) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onAssignCustomCategory = { onAssignCustomCategory(track) },
                                onRemoveFromActiveCategory = {
                                    activeCustomCategory?.let { onRemoveSongFromCategory(it.id, track.uri) }
                                },
                                onRecognizeLyrics = { onRecognizeLyrics(track) },
                                onShowDetails = { onShowDetails(track) }
                            )
                            else -> AudioTrackRow(
                                track = track,
                                customization = customization,
                                hasLyrics = hasLyrics,
                                assignedCategories = assignedCategories,
                                isCurrent = isCurrent,
                                isPlaying = isTrackPlaying,
                                isFavorite = isFav,
                                activeCustomCategoryId = activeCustomCategory?.id,
                                onClick = { onPlayTrack(displayedTracks, index) },
                                onToggleFavorite = { onToggleFavorite(track.uri) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) },
                                onAssignCustomCategory = { onAssignCustomCategory(track) },
                                onRemoveFromActiveCategory = {
                                    activeCustomCategory?.let { onRemoveSongFromCategory(it.id, track.uri) }
                                },
                                onRecognizeLyrics = { onRecognizeLyrics(track) },
                                onShowDetails = { onShowDetails(track) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun musicViewModeIcon(mode: MusicViewMode) = when (mode) {
    MusicViewMode.LIST -> Icons.AutoMirrored.Rounded.ViewList
    MusicViewMode.COMPACT -> Icons.Rounded.ViewHeadline
    MusicViewMode.GRID -> Icons.Rounded.GridView
    MusicViewMode.GALLERY -> Icons.Rounded.ViewAgenda
}

@Composable
private fun MusicActionHeaderRow(
    trackCount: Int,
    activeCustomCategory: CustomSongCategory?,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onBatchAdd: () -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onPlayAll,
            enabled = trackCount > 0,
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("music_play_all_button")
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("全部播放 ($trackCount)")
        }
        if (activeCustomCategory != null) {
            FilledTonalButton(
                onClick = onBatchAdd,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("添加歌曲")
            }
        } else {
            FilledTonalButton(
                onClick = onShufflePlay,
                enabled = trackCount > 0,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("music_shuffle_button")
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("随机")
            }
        }
    }
}

@Composable
private fun EmptyCustomCategoryPlaceholder() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            Icons.Rounded.Category,
            contentDescription = null,
            modifier = Modifier.size(44.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text("该分类下暂无歌曲", style = MaterialTheme.typography.titleMedium)
        Text(
            "点击上方「添加歌曲」，或在任意歌曲的右侧菜单中选择「归入自定义分类」",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun styledCardColor(style: CardSurfaceStyle): Color = when (style) {
    CardSurfaceStyle.SOLID_TONAL -> MaterialTheme.colorScheme.surfaceContainer
    CardSurfaceStyle.GLASS_BORDER -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.56f)
    CardSurfaceStyle.MINIMAL_FLAT -> Color.Transparent
}

@Composable
internal fun styledCardBorder(style: CardSurfaceStyle): BorderStroke? = when (style) {
    CardSurfaceStyle.SOLID_TONAL -> null
    CardSurfaceStyle.GLASS_BORDER -> BorderStroke(
        width = 1.dp,
        brush = Brush.linearGradient(
            listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.36f),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
            )
        )
    )
    CardSurfaceStyle.MINIMAL_FLAT -> BorderStroke(
        width = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)
    )
}

@Composable
private fun CustomCategoryCardRow(
    group: MediaGroup,
    cardStyle: CardSurfaceStyle,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onBatchAdd: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val accent = categoryAccentColor(group.colorIndex)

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
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                if (group.coverUri != null) {
                    AsyncImage(
                        model = group.coverUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Rounded.Label,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = group.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "分类操作")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("批量添加歌曲") },
                        leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onBatchAdd()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("编辑名称与颜色") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("删除分类", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun FeatureShortcutPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    caption: String,
    cardStyle: CardSurfaceStyle = CardSurfaceStyle.SOLID_TONAL,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = styledCardColor(cardStyle),
        border = styledCardBorder(cardStyle),
        tonalElevation = if (cardStyle == CardSurfaceStyle.SOLID_TONAL) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = CircleShape,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}


@Composable
private fun AlbumGroupCard(group: MediaGroup, cardStyle: CardSurfaceStyle, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = styledCardColor(cardStyle),
        border = styledCardBorder(cardStyle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            AsyncImage(
                model = group.coverUri ?: R.drawable.img_default_album_art_1798315194686,
                contentDescription = group.title,
                placeholder = painterResource(R.drawable.img_default_album_art_1798315194686),
                error = painterResource(R.drawable.img_default_album_art_1798315194686),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = group.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MusicGroupRow(
    group: MediaGroup,
    isFolder: Boolean,
    cardStyle: CardSurfaceStyle,
    onClick: () -> Unit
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
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = if (isFolder) RoundedCornerShape(14.dp) else CircleShape,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isFolder) Icons.Rounded.Folder else Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = group.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "进入分类",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun PermissionAndScanCard(
    title: String,
    description: String,
    onRequestPermission: () -> Unit,
    onOpenScan: () -> Unit,
    isVideo: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .clip(MaterialTheme.shapes.medium)
                ) {
                    AsyncImage(
                        model = if (isVideo) R.drawable.img_default_video_banner_1798315194362
                        else R.drawable.img_default_album_art_1798315194686,
                        contentDescription = null,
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
                }
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("request_media_permission_button")
                ) {
                    Text("立即授权并扫描媒体库")
                }
                FilledTonalButton(
                    onClick = onOpenScan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("选择文件夹或导入文件")
                }
            }
        }
    }
}

@Composable
fun EmptyLibraryCard(
    title: String,
    description: String,
    onOpenScan: () -> Unit,
    isVideo: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AsyncImage(
                    model = if (isVideo) R.drawable.img_default_video_banner_1798315194362
                    else R.drawable.img_default_album_art_1798315194686,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onOpenScan,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_scan_button")
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("扫描本地媒体")
                }
            }
        }
    }
}
