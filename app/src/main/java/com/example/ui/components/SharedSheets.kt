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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.FloatingLyricsConfig
import com.example.model.MediaFile
import com.example.model.MediaKind
import com.example.model.MediaStreamDetails
import com.example.model.PlaylistSummary
import com.example.model.ScanProgressState
import com.example.model.SleepTimerState
import com.example.model.ThemeMode
import com.example.model.formatDuration
import com.example.model.formatFileSize
import com.example.ui.theme.TechMonoFontFamily
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    state: SleepTimerState,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    var customMinutes by remember { mutableStateOf("") }
    val presets = listOf(10, 15, 30, 45, 60, 90)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = "定时关闭",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("定时关闭", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = when {
                            state.isActive && state.stopAfterCurrentTrack -> "将在当前曲目播放完成后自动停止"
                            state.isActive -> "剩余 ${formatDuration(state.remainingMs)} 后渐弱暂停"
                            else -> "到点自动淡出音量并暂停播放"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.isActive) {
                    TextButton(
                        onClick = {
                            onCancelTimer()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("sleep_timer_cancel_button")
                    ) {
                        Text("关闭定时")
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { min ->
                    val selected = state.isActive && !state.stopAfterCurrentTrack && state.totalMinutesSelected == min
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onSelectMinutes(min)
                            onDismiss()
                        },
                        label = { Text("${min} 分钟") },
                        modifier = Modifier.testTag("sleep_timer_${min}m")
                    )
                }
                FilterChip(
                    selected = state.isActive && state.stopAfterCurrentTrack,
                    onClick = {
                        onSelectEndOfTrack()
                        onDismiss()
                    },
                    label = { Text("播完当前曲目") },
                    modifier = Modifier.testTag("sleep_timer_end_track")
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = customMinutes,
                    onValueChange = { input -> customMinutes = input.filter { it.isDigit() }.take(3) },
                    label = { Text("自定义分钟 (1-240)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        val m = customMinutes.toIntOrNull()?.coerceIn(1, 240)
                        if (m != null) {
                            onSelectMinutes(m)
                            onDismiss()
                        }
                    },
                    enabled = customMinutes.isNotBlank()
                ) {
                    Text("启动")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaybackSpeedSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val presets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = "倍速播放",
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("倍速播放", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text(
                    text = String.format("%.2fx", currentSpeed),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = TechMonoFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { spd ->
                    FilterChip(
                        selected = kotlin.math.abs(currentSpeed - spd) < 0.03f,
                        onClick = { onSelectSpeed(spd) },
                        label = { Text("${spd}x") },
                        modifier = Modifier.testTag("speed_chip_${spd}")
                    )
                }
            }

            Column {
                Text(
                    text = "精细微调 (0.5x ~ 2.5x)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = currentSpeed.coerceIn(0.5f, 2.5f),
                    onValueChange = { raw ->
                        val snapped = (raw * 20f).roundToInt() / 20f
                        onSelectSpeed(snapped)
                    },
                    valueRange = 0.5f..2.5f
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalScanSheet(
    scanState: ScanProgressState,
    filterShortAudio: Boolean,
    onToggleFilterShort: (Boolean) -> Unit,
    onScanDeviceMediaStore: () -> Unit,
    onPickSafFolder: () -> Unit,
    onImportFiles: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Radar,
                    contentDescription = "本地媒体扫描",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text("本地媒体扫描", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "支持 FLAC / WAV / ALAC / APE 无损音频、4K 原画视频与 .lrc 歌词自动匹配",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (scanState.isScanning) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(scanState.statusText, style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            } else if (scanState.statusText.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("音乐 ${scanState.audioCount}", style = MaterialTheme.typography.labelLarge)
                        Text("无损 ${scanState.losslessCount}", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelLarge)
                        Text("视频 ${scanState.videoCount}", style = MaterialTheme.typography.labelLarge)
                        Text("歌词 ${scanState.lrcCount}", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Button(
                onClick = onScanDeviceMediaStore,
                enabled = !scanState.isScanning,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("scan_device_library_button")
            ) {
                Icon(Icons.Rounded.PhoneAndroid, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("扫描全机媒体库 (推荐)")
            }

            FilledTonalButton(
                onClick = onPickSafFolder,
                enabled = !scanState.isScanning,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("scan_custom_folder_button")
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("选择指定文件夹深度扫描 (含 .lrc)")
            }

            OutlinedButton(
                onClick = onImportFiles,
                enabled = !scanState.isScanning,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("import_files_button")
            ) {
                Icon(Icons.Rounded.InsertDriveFile, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("手动导入本地音视频文件")
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("过滤短音频", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "自动忽略小于 10 秒的提示音与铃声",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = filterShortAudio,
                    onCheckedChange = onToggleFilterShort
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingLyricsSettingsSheet(
    config: FloatingLyricsConfig,
    hasOverlayPermission: Boolean,
    onToggleDesktop: (Boolean) -> Unit,
    onToggleInApp: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onUpdateConfig: ((FloatingLyricsConfig) -> FloatingLyricsConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val swatches = listOf(
        Color(0xFFF8FAFF) to "冰川白",
        Color(0xFFFFD166) to "曜金琥珀",
        Color(0xFF74C0FC) to "蔚蓝光影",
        Color(0xFF63E6BE) to "薄荷青"
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Subtitles,
                    contentDescription = "桌面悬浮歌词",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text("桌面歌词与悬浮窗", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "支持在桌面及其他应用上方实时同步显示歌词，可拖动与锁定防误触",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("系统桌面悬浮歌词", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (hasOverlayPermission) "悬浮窗权限已就绪" else "需要授予系统「显示在其他应用上层」权限",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (hasOverlayPermission) {
                            Switch(
                                checked = config.desktopEnabled,
                                onCheckedChange = onToggleDesktop,
                                modifier = Modifier.testTag("desktop_lyrics_switch")
                            )
                        } else {
                            FilledTonalButton(
                                onClick = onRequestOverlayPermission,
                                modifier = Modifier.testTag("grant_overlay_permission_button")
                            ) {
                                Text("去授权")
                            }
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("应用内悬浮歌词条", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "无需特殊权限，浏览曲库时保持顶部歌词浮窗",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config.inAppEnabled,
                            onCheckedChange = onToggleInApp,
                            modifier = Modifier.testTag("inapp_lyrics_switch")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (config.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text("锁定悬浮窗位置（穿透点击）", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "开启后触摸直接穿透至下层应用，可在此随时解锁",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = config.locked,
                    onCheckedChange = { locked -> onUpdateConfig { it.copy(locked = locked) } }
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("歌词字号", style = MaterialTheme.typography.labelLarge)
                    Text("${config.fontSizeSp.roundToInt()} sp", fontFamily = TechMonoFontFamily)
                }
                Slider(
                    value = config.fontSizeSp,
                    onValueChange = { sz -> onUpdateConfig { it.copy(fontSizeSp = sz) } },
                    valueRange = 13f..24f
                )
            }

            Column {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("背景不透明度", style = MaterialTheme.typography.labelLarge)
                    Text("${(config.bgAlpha * 100).roundToInt()}%", fontFamily = TechMonoFontFamily)
                }
                Slider(
                    value = config.bgAlpha,
                    onValueChange = { alpha -> onUpdateConfig { it.copy(bgAlpha = alpha) } },
                    valueRange = 0.2f..0.95f
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("字体配色", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    swatches.forEachIndexed { index, (color, name) ->
                        val selected = config.colorPreset == index
                        Surface(
                            onClick = { onUpdateConfig { it.copy(colorPreset = index) } },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
                                )
                                Text(name, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSettingsSheet(
    currentTheme: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
    onOpenFloatingLyrics: () -> Unit,
    onOpenScan: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("外观与播放偏好", style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val selected = currentTheme == mode
                    val icon = when (mode) {
                        ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                    }
                    Surface(
                        onClick = { onSelectTheme(mode) },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.label,
                                tint = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(mode.label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            HorizontalDivider()

            ListItem(
                headlineContent = { Text("桌面歌词悬浮窗") },
                supportingContent = { Text("自定义悬浮歌词开关、配色与穿透锁定") },
                leadingContent = { Icon(Icons.Rounded.Subtitles, contentDescription = null) },
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        onDismiss()
                        onOpenFloatingLyrics()
                    }
            )
            ListItem(
                headlineContent = { Text("本地媒体扫描") },
                supportingContent = { Text("重新扫描全机媒体库或指定无损目录") },
                leadingContent = { Icon(Icons.Rounded.Radar, contentDescription = null) },
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        onDismiss()
                        onOpenScan()
                    }
            )
        }
    }
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<PlaylistSummary>,
    onSelectPlaylist: (PlaylistSummary) -> Unit,
    onCreateNew: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (creating) "新建播放列表" else "添加到播放列表") },
        text = {
            if (creating) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("播放列表名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        ListItem(
                            headlineContent = { Text("新建播放列表", color = MaterialTheme.colorScheme.primary) },
                            leadingContent = {
                                Icon(
                                    Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable { creating = true }
                        )
                    }
                    items(playlists, key = { it.id }) { pl ->
                        ListItem(
                            headlineContent = { Text(pl.name) },
                            supportingContent = { Text("${pl.itemCount} 项媒体") },
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable {
                                    onSelectPlaylist(pl)
                                    onDismiss()
                                }
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (creating) {
                TextButton(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onCreateNew(newName.trim())
                            creating = false
                            newName = ""
                        }
                    }
                ) { Text("创建") }
            }
        },
        dismissButton = {
            TextButton(onClick = {
                if (creating) creating = false else onDismiss()
            }) {
                Text(if (creating) "返回" else "取消")
            }
        }
    )
}

@Composable
fun MediaSpecsDialog(
    media: MediaFile,
    streamDetails: MediaStreamDetails? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (media.kind == MediaKind.VIDEO) Icons.Rounded.HighQuality else Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary
            )
        },
        title = { Text("原画 / 无损规格详情") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SpecRow("标题", media.title)
                if (media.kind == MediaKind.AUDIO) {
                    SpecRow("歌手 / 专辑", "${media.artist} · ${media.album}")
                }
                SpecRow("格式容器", media.extension.uppercase().ifBlank { media.mimeType })
                SpecRow("时长", formatDuration(media.durationMs))
                SpecRow("文件大小", formatFileSize(media.sizeBytes))
                SpecRow("所在目录", media.folderName)
                if (media.kind == MediaKind.VIDEO && media.width > 0 && media.height > 0) {
                    SpecRow("原始分辨率", "${media.width} × ${media.height} (${media.resolutionBadge})")
                }
                if (media.bitrateKbps > 0) {
                    SpecRow("码率", "${media.bitrateKbps} kbps")
                }
                if (media.sampleRateHz > 0) {
                    SpecRow("采样率", "${media.sampleRateHz} Hz")
                }
                streamDetails?.let { d ->
                    if (d.videoCodec.isNotBlank()) SpecRow("视频解码", d.videoCodec)
                    if (d.videoFrameRate.isNotBlank()) SpecRow("帧率", d.videoFrameRate)
                    if (d.audioCodec.isNotBlank()) SpecRow("音频解码", d.audioCodec)
                    if (d.audioBitDepth.isNotBlank()) SpecRow("位深", d.audioBitDepth)
                    if (d.audioSampleRate.isNotBlank()) SpecRow("输出采样率", d.audioSampleRate)
                    if (d.audioChannels.isNotBlank()) SpecRow("声道布局", d.audioChannels)
                }
                if (media.isLossless) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (media.kind == MediaKind.VIDEO)
                                    "已启用 Media3 原画硬解直出，无二次压缩"
                                else "已启用无损原码音频直出播放引擎",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("知道了") }
        }
    )
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(88.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
