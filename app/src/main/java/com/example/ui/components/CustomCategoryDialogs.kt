package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CustomSongCategory
import com.example.model.MediaFile

val CUSTOM_CATEGORY_COLORS = listOf(
    Color(0xFF38BDF8), // 晴空蓝
    Color(0xFF34D399), // 翡翠绿
    Color(0xFFFBBF24), // 琥珀金
    Color(0xFFF472B6), // 樱花粉
    Color(0xFFA78BFA), // 星云紫
    Color(0xFFFB7185)  // 绯红色
)

fun categoryAccentColor(index: Int): Color {
    return CUSTOM_CATEGORY_COLORS[index.coerceIn(0, CUSTOM_CATEGORY_COLORS.lastIndex)]
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomCategoryEditorDialog(
    dialogTitle: String,
    initialName: String = "",
    initialDescription: String = "",
    initialColorIndex: Int = 0,
    onConfirm: (name: String, description: String, colorIndex: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var desc by remember { mutableStateOf(initialDescription) }
    var colorIdx by remember { mutableIntStateOf(initialColorIndex.coerceIn(0, CUSTOM_CATEGORY_COLORS.lastIndex)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            HighRefreshRateModalEffect()
            Icon(Icons.Rounded.Category, contentDescription = null, tint = categoryAccentColor(colorIdx))
        },
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "自由创建曲风、场景或心情分类（如：日语动漫、健身节奏、工作专注）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("分类名称") },
                    placeholder = { Text("例如：日语动漫 / 深夜民谣") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("分类说明（可选）") },
                    placeholder = { Text("简单写下这个分类的听歌场景") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("标签颜色", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CUSTOM_CATEGORY_COLORS.forEachIndexed { idx, color ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (colorIdx == idx) 3.dp else 1.dp,
                                        color = if (colorIdx == idx) Color.White else Color.White.copy(alpha = 0.3f),
                                        shape = CircleShape
                                    )
                                    .clickable { colorIdx = idx },
                                contentAlignment = Alignment.Center
                            ) {
                                if (colorIdx == idx) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = "已选中颜色",
                                        tint = Color.Black,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim(), desc.trim(), colorIdx) },
                enabled = name.isNotBlank()
            ) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
fun AssignSongCategoriesDialog(
    track: MediaFile,
    categories: List<CustomSongCategory>,
    initialSelectedIds: Set<Long>,
    onConfirm: (Set<Long>) -> Unit,
    onCreateCategory: (name: String, desc: String, colorIdx: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val selectedIds = remember(track.uri, initialSelectedIds) {
        mutableStateListOf<Long>().apply { addAll(initialSelectedIds) }
    }
    var creatingNew by remember { mutableStateOf(false) }

    if (creatingNew) {
        CustomCategoryEditorDialog(
            dialogTitle = "新建歌曲分类",
            onConfirm = { name, desc, colorIdx ->
                onCreateCategory(name, desc, colorIdx)
                creatingNew = false
            },
            onDismiss = { creatingNew = false }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            HighRefreshRateModalEffect()
            Icon(Icons.Rounded.Label, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        title = { Text("设置歌曲分类") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "为「${track.title}」勾选所属自定义分类（可多选，方便按心情/曲风快速筛选）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item(key = "create_new_cat_row") {
                        Surface(
                            onClick = { creatingNew = true },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    "新建自定义分类…",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    items(categories, key = { it.id }) { cat ->
                        val checked = cat.id in selectedIds
                        ListItem(
                            headlineContent = { Text(cat.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = {
                                Text(
                                    cat.description.ifBlank { "${cat.songCount} 首歌曲" },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(categoryAccentColor(cat.colorIndex))
                                )
                            },
                            trailingContent = {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (checked) selectedIds.remove(cat.id) else selectedIds.add(cat.id)
                                    }
                                )
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (checked) selectedIds.remove(cat.id) else selectedIds.add(cat.id)
                                }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(selectedIds.toSet())
                onDismiss()
            }) { Text("保存分类") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
fun BatchAssignSongsToCategoryDialog(
    categoryName: String,
    allAudio: List<MediaFile>,
    alreadyAssignedUris: Set<String>,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val available = remember(allAudio, alreadyAssignedUris) {
        allAudio.filter { it.uri !in alreadyAssignedUris }
    }
    val selected = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            HighRefreshRateModalEffect()
            Text("添加歌曲到「$categoryName」(${selected.size})")
        },
        text = {
            if (available.isEmpty()) {
                Text("本地曲库中的所有歌曲都已经在该分类中了。")
            } else {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(available, key = { it.uri }) { song ->
                        val checked = song.uri in selected
                        ListItem(
                            headlineContent = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = {
                                Text("${song.artist} · ${song.audioQualityBadge}", maxLines = 1)
                            },
                            leadingContent = { Icon(Icons.Rounded.MusicNote, contentDescription = null) },
                            trailingContent = {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (checked) selected.remove(song.uri) else selected.add(song.uri)
                                    }
                                )
                            },
                            modifier = Modifier.clickable {
                                if (checked) selected.remove(song.uri) else selected.add(song.uri)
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
            ) { Text("归入分类 (${selected.size})") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
