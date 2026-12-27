package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.model.MediaFile
import com.example.model.MediaKind
import com.example.model.PlaylistSummary
import com.example.model.formatDuration
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistSummary>,
    recentMedia: List<MediaFile>,
    allAudio: List<MediaFile>,
    allVideos: List<MediaFile>,
    observePlaylistItems: (Long) -> Flow<List<MediaFile>>,
    onCreatePlaylist: (String, String) -> Unit,
    onRenamePlaylist: (Long, String, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddItemsToPlaylist: (Long, List<String>, String) -> Unit,
    onRemoveItemFromPlaylist: (Long, String) -> Unit,
    onMovePlaylistItem: (Long, List<MediaFile>, Int, Int) -> Unit,
    onPlayAudioList: (List<MediaFile>, Int) -> Unit,
    onPlayVideoList: (List<MediaFile>, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
    var showRecentDetail by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<PlaylistSummary?>(null) }
    var showAddMediaPickerFor by remember { mutableStateOf<PlaylistSummary?>(null) }

    val selectedPlaylist = remember(playlists, selectedPlaylistId) {
        selectedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
    }

    BackHandler(enabled = selectedPlaylist != null || showRecentDetail) {
        selectedPlaylistId = null
        showRecentDetail = false
    }

    if (showRecentDetail) {
        PlaylistItemsDetailView(
            title = "最近播放",
            subtitle = "共 ${recentMedia.size} 项历史记录",
            items = recentMedia,
            canEdit = false,
            onBack = { showRecentDetail = false },
            onAddMediaClick = {},
            onRemoveItem = {},
            onMoveItem = { _, _ -> },
            onPlayItem = { list, idx ->
                val clicked = list[idx]
                if (clicked.kind == MediaKind.VIDEO) {
                    val vids = list.filter { it.kind == MediaKind.VIDEO }
                    onPlayVideoList(vids, vids.indexOfFirst { it.uri == clicked.uri }.coerceAtLeast(0))
                } else {
                    val auds = list.filter { it.kind == MediaKind.AUDIO }
                    onPlayAudioList(auds, auds.indexOfFirst { it.uri == clicked.uri }.coerceAtLeast(0))
                }
            },
            modifier = modifier
        )
        return
    }

    val currentDetail = selectedPlaylist
    if (currentDetail != null) {
        val items by remember(currentDetail.id) { observePlaylistItems(currentDetail.id) }
            .collectAsStateWithLifecycle(initialValue = emptyList())

        PlaylistItemsDetailView(
            title = currentDetail.name,
            subtitle = currentDetail.description.ifBlank { "共 ${items.size} 项媒体" },
            items = items,
            canEdit = true,
            onBack = { selectedPlaylistId = null },
            onAddMediaClick = { showAddMediaPickerFor = currentDetail },
            onRemoveItem = { media -> onRemoveItemFromPlaylist(currentDetail.id, media.uri) },
            onMoveItem = { from, to -> onMovePlaylistItem(currentDetail.id, items, from, to) },
            onPlayItem = { list, idx ->
                val clicked = list[idx]
                if (clicked.kind == MediaKind.VIDEO) {
                    val vids = list.filter { it.kind == MediaKind.VIDEO }
                    onPlayVideoList(vids, vids.indexOfFirst { it.uri == clicked.uri }.coerceAtLeast(0))
                } else {
                    val auds = list.filter { it.kind == MediaKind.AUDIO }
                    onPlayAudioList(auds, auds.indexOfFirst { it.uri == clicked.uri }.coerceAtLeast(0))
                }
            },
            modifier = modifier
        )
    } else {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("播放列表", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "管理自定义歌单、影单与收藏夹",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { showCreateDialog = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("新建列表") },
                    modifier = Modifier
                        .padding(bottom = 68.dp)
                        .testTag("create_playlist_fab")
                )
            }
        ) { innerPadding ->
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = 140.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // Quick Recently Played Hero Card
                item(key = "recent_played_card", contentType = "recent_hero") {
                    Surface(
                        onClick = { showRecentDetail = true },
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                            MaterialTheme.colorScheme.surfaceContainer
                                        )
                                    )
                                )
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("最近播放", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "已记录 ${recentMedia.size} 个近期音视频 · 点击快速续播",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = "查看最近播放",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                items(playlists, key = { it.id }, contentType = { "playlist_card" }) { playlist ->
                    PlaylistCardRow(
                        playlist = playlist,
                        onClick = { selectedPlaylistId = playlist.id },
                        onRename = { editingPlaylist = playlist },
                        onDelete = { onDeletePlaylist(playlist.id) }
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        PlaylistEditDialog(
            initialName = "",
            initialDesc = "",
            title = "新建播放列表",
            onConfirm = { name, desc ->
                onCreatePlaylist(name, desc)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    editingPlaylist?.let { target ->
        PlaylistEditDialog(
            initialName = target.name,
            initialDesc = target.description,
            title = "编辑播放列表",
            onConfirm = { name, desc ->
                onRenamePlaylist(target.id, name, desc)
                editingPlaylist = null
            },
            onDismiss = { editingPlaylist = null }
        )
    }

    showAddMediaPickerFor?.let { target ->
        BatchAddMediaDialog(
            allMedia = allAudio + allVideos,
            onConfirm = { uris ->
                onAddItemsToPlaylist(target.id, uris, target.name)
                showAddMediaPickerFor = null
            },
            onDismiss = { showAddMediaPickerFor = null }
        )
    }
}

@Composable
private fun PlaylistCardRow(
    playlist: PlaylistSummary,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (playlist.isBuiltInFavorite) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (playlist.coverUri != null) {
                    AsyncImage(
                        model = playlist.coverUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (playlist.isBuiltInFavorite) Icons.Rounded.Favorite
                        else Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = if (playlist.isBuiltInFavorite) MaterialTheme.colorScheme.onErrorContainer
                        else MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${playlist.itemCount} 项媒体" +
                        if (playlist.description.isNotBlank()) " · ${playlist.description}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!playlist.isBuiltInFavorite) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "播放列表选项")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("重命名 / 编辑") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("删除列表", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistItemsDetailView(
    title: String,
    subtitle: String,
    items: List<MediaFile>,
    canEdit: Boolean,
    onBack: () -> Unit,
    onAddMediaClick: () -> Unit,
    onRemoveItem: (MediaFile) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onPlayItem: (List<MediaFile>, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回列表")
                }
            },
            actions = {
                if (canEdit) {
                    IconButton(onClick = onAddMediaClick) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加曲目或视频")
                    }
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { if (items.isNotEmpty()) onPlayItem(items, 0) },
                enabled = items.isNotEmpty(),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("全部播放 (${items.size})")
            }
            if (canEdit) {
                FilledTonalButton(
                    onClick = onAddMediaClick,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("添加媒体")
                }
            }
        }

        if (items.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("列表为空", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "点击右上角「+」从本地音乐或视频中添加",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items = items,
                    key = { _, it -> it.uri },
                    contentType = { _, _ -> "playlist_media_item" }
                ) { index, media ->
                    Surface(
                        onClick = { onPlayItem(items, index) },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AsyncImage(
                                model = media.albumArtUri ?: if (media.kind == MediaKind.VIDEO) media.uri
                                else R.drawable.img_default_album_art_1798315194686,
                                contentDescription = null,
                                placeholder = painterResource(R.drawable.img_default_album_art_1798315194686),
                                error = painterResource(R.drawable.img_default_album_art_1798315194686),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    media.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = (if (media.kind == MediaKind.VIDEO) "视频 · ${media.resolutionBadge}"
                                    else "${media.artist} · ${media.audioQualityBadge}") +
                                        " · ${formatDuration(media.durationMs)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (canEdit) {
                                if (index > 0) {
                                    IconButton(onClick = { onMoveItem(index, index - 1) }) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "上移")
                                    }
                                }
                                if (index < items.lastIndex) {
                                    IconButton(onClick = { onMoveItem(index, index + 1) }) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "下移")
                                    }
                                }
                                IconButton(onClick = { onRemoveItem(media) }) {
                                    Icon(
                                        Icons.Rounded.RemoveCircleOutline,
                                        contentDescription = "从列表移除",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistEditDialog(
    initialName: String,
    initialDesc: String,
    title: String,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var desc by remember { mutableStateOf(initialDesc) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            com.example.ui.components.HighRefreshRateModalEffect()
            Text(title)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("列表名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("简介（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name, desc) },
                enabled = name.isNotBlank()
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun BatchAddMediaDialog(
    allMedia: List<MediaFile>,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val selected = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            com.example.ui.components.HighRefreshRateModalEffect()
            Text("选择要添加的音视频 (${selected.size})")
        },
        text = {
            if (allMedia.isEmpty()) {
                Text("本地媒体库暂无文件，请先扫描本地媒体。")
            } else {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(allMedia, key = { it.uri }) { media ->
                        val checked = media.uri in selected
                        ListItem(
                            headlineContent = {
                                Text(media.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            supportingContent = {
                                Text(
                                    if (media.kind == MediaKind.VIDEO) "视频 · ${media.resolutionBadge}"
                                    else "${media.artist} · ${media.audioQualityBadge}",
                                    maxLines = 1
                                )
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = if (media.kind == MediaKind.VIDEO) Icons.Rounded.Videocam
                                    else Icons.Rounded.MusicNote,
                                    contentDescription = null
                                )
                            },
                            trailingContent = {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (checked) selected.remove(media.uri) else selected.add(media.uri)
                                    }
                                )
                            },
                            modifier = Modifier.clickable {
                                if (checked) selected.remove(media.uri) else selected.add(media.uri)
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selected.toList()) },
                enabled = selected.isNotEmpty()
            ) { Text("添加 (${selected.size})") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
