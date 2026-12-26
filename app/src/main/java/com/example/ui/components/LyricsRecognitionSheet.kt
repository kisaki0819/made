package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.lyrics.LyricsTranslationService
import com.example.model.AiTranslationProvider
import com.example.model.AutoBatchLyricsProgress
import com.example.model.LyricsApiConfig
import com.example.model.LyricsCandidate
import com.example.model.LyricsRecognitionUiState
import com.example.model.MediaFile
import com.example.model.OfflineLlmModelPreset
import com.example.model.OfflineLlmStatus
import com.example.model.OfflineModelMirror
import com.example.model.TranslationConfig
import com.example.model.TranslationEngineMode
import com.example.model.formatDuration
import com.example.model.formatFileSize

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LyricsRecognitionSheet(
    track: MediaFile?,
    initialTab: Int = 0,
    recognitionState: LyricsRecognitionUiState,
    autoBatchProgress: AutoBatchLyricsProgress,
    apiConfig: LyricsApiConfig,
    translationConfig: TranslationConfig,
    offlineLlmStatus: OfflineLlmStatus,
    onAutoMatchOnline: (MediaFile) -> Unit,
    onSearchOnline: (String, MediaFile) -> Unit,
    onApplyCandidate: (MediaFile, LyricsCandidate) -> Unit,
    onSaveApiConfig: (LyricsApiConfig) -> Unit,
    onRecognizeWithCustomApi: (MediaFile, LyricsApiConfig) -> Unit,
    onExtractOfflineEmbedded: (MediaFile) -> Unit,
    onUpdateTranslationConfig: ((TranslationConfig) -> TranslationConfig) -> Unit,
    onSaveTranslationConfig: (TranslationConfig) -> Unit,
    onTranslateTrack: (MediaFile, TranslationConfig) -> Unit,
    onDownloadOfflinePack: (String) -> Unit,
    onDeleteOfflinePack: (String) -> Unit,
    onDownloadOfflineLlm: (OfflineLlmModelPreset, OfflineModelMirror) -> Unit,
    onCancelOfflineLlmDownload: () -> Unit,
    onDeleteOfflineLlm: (OfflineLlmModelPreset) -> Unit,
    onImportLocalOfflineLlm: () -> Unit,
    onDeleteCustomOfflineLlm: () -> Unit,
    onStartAutoRecognizeAll: () -> Unit,
    onCancelAutoRecognizeAll: () -> Unit,
    onDismiss: () -> Unit
) {
    // 0 = 自动识词与外语翻译(双语直搜+离线大模型+多AI), 1 = 全网双语词库直搜, 2 = AI语音识词API, 3 = 离线内嵌提取
    var selectedTab by remember(initialTab, track?.uri) {
        mutableIntStateOf(if (track == null) 0 else initialTab.coerceIn(0, 3))
    }

    var searchKeyword by remember(track?.uri) {
        mutableStateOf(
            if (track != null) {
                listOf(track.title, track.artist.takeIf { it != "未知歌手" }.orEmpty())
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
            } else ""
        )
    }

    // Speech-to-text API fields
    var sttBaseUrl by remember(apiConfig.baseUrl) { mutableStateOf(apiConfig.baseUrl) }
    var sttApiKey by remember(apiConfig.apiKey) { mutableStateOf(apiConfig.apiKey) }
    var sttModel by remember(apiConfig.model) { mutableStateOf(apiConfig.model) }
    var sttLanguage by remember(apiConfig.language) { mutableStateOf(apiConfig.language) }
    var showSttKey by remember { mutableStateOf(false) }

    // Translation AI API fields (DeepSeek, SiliconFlow, Kimi, Qwen, GLM, OpenAI, Custom)
    var trProvider by remember(translationConfig.provider) { mutableStateOf(translationConfig.provider) }
    var trBaseUrl by remember(translationConfig.baseUrl) { mutableStateOf(translationConfig.baseUrl) }
    var trApiKey by remember(translationConfig.apiKey) { mutableStateOf(translationConfig.apiKey) }
    var trModel by remember(translationConfig.model) { mutableStateOf(translationConfig.model) }
    var showTrKey by remember { mutableStateOf(false) }

    fun buildLiveTranslationConfig(): TranslationConfig = translationConfig.copy(
        provider = trProvider,
        baseUrl = trBaseUrl.trim(),
        apiKey = trApiKey.trim(),
        model = trModel.trim()
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        HighRefreshRateModalEffect()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = "自动识词与外语翻译中心",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (track != null) "智能识词与双语译文" else "全库自动识词与双语中心",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = if (track != null)
                            "当前曲目：${track.title} · 支持全网人工译文直搜、自主下载 Qwen2.5 离线大模型及 DeepSeek 等 API"
                        else
                            "优先直搜全网官方/人工双语中文译文，也支持您自主下载 Qwen2.5 端侧离线大模型或接入 DeepSeek 等 API",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 4 Mode Selector Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("双语翻译与离线大模型") },
                    leadingIcon = { Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("lyrics_rec_tab_translate")
                )
                if (track != null) {
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("全网双语词库") },
                        leadingIcon = { Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("lyrics_rec_tab_online")
                    )
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = { Text("AI 语音识词 API") },
                        leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("lyrics_rec_tab_api")
                    )
                    FilterChip(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        label = { Text("离线内嵌提取") },
                        leadingIcon = { Icon(Icons.Rounded.OfflineBolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("lyrics_rec_tab_offline")
                    )
                }
            }

            // Busy / Progress feedback banner
            if (recognitionState.isRecognizing || recognitionState.isTranslating) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            recognitionState.statusText.ifBlank { "正在处理歌词…" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            } else if (recognitionState.statusText.isNotBlank() && recognitionState.errorMessage == null && recognitionState.candidates.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = recognitionState.statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            recognitionState.errorMessage?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    // --- TAB 0: Auto Full-Library Recognition + Offline & Multi-AI Translation ---
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text("全库自动识别歌词", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "扫描或打开音乐库时，自动为每首缺词音频匹配同步歌词，无需手动逐首点击",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = translationConfig.autoRecognizeAllAudio,
                                    onCheckedChange = { enabled ->
                                        onUpdateTranslationConfig { it.copy(autoRecognizeAllAudio = enabled) }
                                    }
                                )
                            }

                            HorizontalDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text("外语歌曲自动生成中文双语翻译", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "自动识别英/日/韩等外语歌词并翻译为双语，中文歌曲自动跳过",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = translationConfig.autoTranslateForeignLyrics,
                                    onCheckedChange = { enabled ->
                                        onUpdateTranslationConfig { it.copy(autoTranslateForeignLyrics = enabled) }
                                    }
                                )
                            }

                            if (autoBatchProgress.isRunning) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "后台自动处理中 (${autoBatchProgress.processedCount}/${autoBatchProgress.totalCount})：${autoBatchProgress.currentTitle}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    LinearProgressIndicator(
                                        progress = {
                                            if (autoBatchProgress.totalCount > 0)
                                                autoBatchProgress.processedCount.toFloat() / autoBatchProgress.totalCount
                                            else 0f
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedButton(
                                        onClick = onCancelAutoRecognizeAll,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("暂停后台自动识词")
                                    }
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = onStartAutoRecognizeAll,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("batch_auto_recognize_all_button")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("立即自动扫描识别全库所有音频")
                                }
                            }
                        }
                    }

                    // Immediate Translate Button for Current Track
                    if (track != null) {
                        Button(
                            onClick = {
                                val cfg = buildLiveTranslationConfig()
                                onTranslateTrack(track, cfg)
                            },
                            enabled = !recognitionState.isTranslating && !recognitionState.isRecognizing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("translate_current_track_button")
                        ) {
                            Icon(Icons.Rounded.Translate, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("立即为「${track.title.take(14)}」生成中文双语译文")
                        }
                    }

                    // Translation Engine Strategy Selector
                    Text("翻译引擎选择", style = MaterialTheme.typography.titleMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TranslationEngineMode.entries.forEach { mode ->
                            val selected = translationConfig.engineMode == mode
                            Surface(
                                onClick = { onUpdateTranslationConfig { it.copy(engineMode = mode) } },
                                shape = MaterialTheme.shapes.medium,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mode.label, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            mode.desc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    // Opt-in On-Device Large Offline LLM Center (Qwen2.5-0.5B / 1.5B + Local Import)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("端侧离线大模型中心 (自主选择下载)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "相比传统小词典，Qwen2.5 端侧大模型懂上下文与歌词意境。绝不自动下载，完全由您决定是否安装。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (offlineLlmStatus.hasInstalledModel) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "当前就绪：${offlineLlmStatus.activeModelName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        Text(
                                            text = "已占空间 ${formatFileSize(offlineLlmStatus.activeModelSizeBytes)} · 完全断网可用",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                    if (!offlineLlmStatus.customImportedName.isNullOrBlank()) {
                                        IconButton(onClick = onDeleteCustomOfflineLlm) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "删除自定义模型",
                                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Download mirror selector (ModelScope CN vs HuggingFace Global)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OfflineModelMirror.entries.forEach { mirror ->
                                FilterChip(
                                    selected = translationConfig.offlineModelMirror == mirror,
                                    onClick = { onUpdateTranslationConfig { it.copy(offlineModelMirror = mirror) } },
                                    label = { Text(mirror.label) }
                                )
                            }
                        }

                        if (offlineLlmStatus.isDownloading) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = offlineLlmStatus.statusMessage.ifBlank { "正在下载端侧离线大模型…" },
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    val pct = (offlineLlmStatus.downloadProgress * 100).toInt()
                                    val bytesInfo = if (offlineLlmStatus.totalBytes > 0L) {
                                        "${formatFileSize(offlineLlmStatus.downloadedBytes)} / ${formatFileSize(offlineLlmStatus.totalBytes)} ($pct%)"
                                    } else {
                                        "已下载 ${formatFileSize(offlineLlmStatus.downloadedBytes)}"
                                    }
                                    Text(
                                        text = bytesInfo,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (offlineLlmStatus.totalBytes > 0L) {
                                        LinearProgressIndicator(
                                            progress = { offlineLlmStatus.downloadProgress },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                    OutlinedButton(
                                        onClick = onCancelOfflineLlmDownload,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("取消下载")
                                    }
                                }
                            }
                        } else if (offlineLlmStatus.statusMessage.isNotBlank()) {
                            Text(
                                text = offlineLlmStatus.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Preset Qwen2.5-0.5B & Qwen2.5-1.5B cards
                        OfflineLlmModelPreset.entries.forEach { preset ->
                            val installed = preset.id in offlineLlmStatus.installedPresetIds
                            Surface(
                                color = if (installed) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(preset.displayName, style = MaterialTheme.typography.titleSmall)
                                            Surface(
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = preset.sizeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = preset.desc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (installed) {
                                        IconButton(onClick = { onDeleteOfflineLlm(preset) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "删除 ${preset.displayName}",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    } else {
                                        FilledTonalButton(
                                            onClick = { onDownloadOfflineLlm(preset, translationConfig.offlineModelMirror) },
                                            enabled = !offlineLlmStatus.isDownloading,
                                            modifier = Modifier.testTag("download_llm_${preset.id}")
                                        ) {
                                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("下载")
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onImportLocalOfflineLlm,
                            enabled = !offlineLlmStatus.isDownloading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("import_local_llm_button")
                        ) {
                            Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("从手机本地导入 .task / .litertlm 离线大模型")
                        }
                    }

                    HorizontalDivider()

                    // Lightweight ML Kit Offline Translation Packs (Strictly Opt-in + Context-Enhanced)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("轻量离线翻译包 (约 30MB · 语境增强 · 自主下载)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "如果设备空间有限，也可按需手动下载单语种轻量包（已升级 4 句上下文合并翻译，绝不擅自自动下载）。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LyricsTranslationService.COMMON_OFFLINE_LANGUAGES.forEach { (code, name) ->
                                val downloaded = code in recognitionState.downloadedOfflineLanguages
                                Surface(
                                    onClick = {
                                        if (downloaded) onDeleteOfflinePack(code)
                                        else onDownloadOfflinePack(code)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (downloaded) MaterialTheme.colorScheme.tertiaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (downloaded) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                                            contentDescription = null,
                                            tint = if (downloaded) MaterialTheme.colorScheme.onTertiaryContainer
                                            else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (downloaded) "$name (已离线)" else "下载$name",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (downloaded) MaterialTheme.colorScheme.onTertiaryContainer
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (downloaded) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "移除离线包",
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    // Multi-AI Provider Translation API Configuration (DeepSeek, SiliconFlow, Kimi, Qwen, GLM, OpenAI, Custom)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("AI 大模型 API 精翻配置 (支持 DeepSeek 等)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "如需更具文学意境的双语译文，可接入以下任意大模型 API；点击厂商即可自动填充接口地址与推荐模型。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AiTranslationProvider.entries.forEach { provider ->
                                FilterChip(
                                    selected = trProvider == provider,
                                    onClick = {
                                        trProvider = provider
                                        if (provider != AiTranslationProvider.CUSTOM) {
                                            trBaseUrl = provider.defaultBaseUrl
                                            trModel = provider.defaultModel
                                        }
                                    },
                                    label = { Text(provider.label) },
                                    modifier = Modifier.testTag("tr_provider_${provider.name.lowercase()}")
                                )
                            }
                        }

                        Text(
                            text = "${trProvider.label}：${trProvider.desc}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        OutlinedTextField(
                            value = trBaseUrl,
                            onValueChange = { trBaseUrl = it },
                            label = { Text("大模型接口地址 (Base URL)") },
                            supportingText = { Text("将请求 OpenAI 兼容的 /chat/completions 接口") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = trApiKey,
                            onValueChange = { trApiKey = it },
                            label = { Text("${trProvider.label} API Key 密钥") },
                            supportingText = { Text("密钥仅保存在本机隐私存储，绝不上传至第三方") },
                            leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { showTrKey = !showTrKey }) {
                                    Icon(
                                        if (showTrKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "显示或隐藏密钥"
                                    )
                                }
                            },
                            visualTransformation = if (showTrKey) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = trModel,
                            onValueChange = { trModel = it },
                            label = { Text("模型名称 (如 deepseek-chat / qwen-plus)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedButton(
                            onClick = { onSaveTranslationConfig(buildLiveTranslationConfig()) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_translation_api_button")
                        ) {
                            Text("保存 AI 翻译 API 配置")
                        }
                    }
                }

                1 -> if (track != null) {
                    Text(
                        text = "无需任何密钥或下载模型：同时检索网易云双语词库（含人工中文译文）与 LRCLIB 国际词库，优先展示带官方/人工中文译文的同步双语歌词。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { onAutoMatchOnline(track) },
                        enabled = !recognitionState.isRecognizing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("lyrics_auto_match_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("一键直搜全网双语原文 + 中文译文")
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchKeyword,
                            onValueChange = { searchKeyword = it },
                            label = { Text("自定义搜索歌名 / 歌手") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { onSearchOnline(searchKeyword, track) },
                            enabled = !recognitionState.isRecognizing && searchKeyword.isNotBlank(),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "搜索词库")
                        }
                    }

                    if (recognitionState.candidates.isNotEmpty()) {
                        Text(
                            text = "找到 ${recognitionState.candidates.size} 条匹配结果（带「含人工中文译文」的将直接双语同步）",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recognitionState.candidates.take(10).forEach { cand ->
                                Surface(
                                    onClick = {
                                        onApplyCandidate(track, cand)
                                        onDismiss()
                                    },
                                    color = if (cand.hasChineseTranslation)
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = cand.trackName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (cand.hasChineseTranslation) {
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.tertiary,
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            text = "含人工中文译文",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onTertiary,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                } else {
                                                    Surface(
                                                        color = if (cand.hasSynced) MaterialTheme.colorScheme.tertiaryContainer
                                                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text(
                                                            text = if (cand.hasSynced) "精准滚动" else "纯文本",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (cand.hasSynced) MaterialTheme.colorScheme.onTertiaryContainer
                                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "${cand.artistName} · ${formatDuration((cand.durationSec * 1000).toLong())} · ${cand.sourceLabel}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "应用该歌词",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> if (track != null) {
                    Text(
                        text = "直接将本地音频上传至您的语音识别 API（兼容 OpenAI Whisper / Groq / 硅基流动 SenseVoice 等），由 AI 听写人声并生成逐句时间轴 LRC 歌词。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = sttBaseUrl.contains("openai.com"),
                            onClick = {
                                sttBaseUrl = "https://api.openai.com/v1"
                                sttModel = "whisper-1"
                            },
                            label = { Text("OpenAI Whisper") }
                        )
                        FilterChip(
                            selected = sttBaseUrl.contains("groq.com"),
                            onClick = {
                                sttBaseUrl = "https://api.groq.com/openai/v1"
                                sttModel = "whisper-large-v3-turbo"
                            },
                            label = { Text("Groq 极速 Whisper") }
                        )
                        FilterChip(
                            selected = sttBaseUrl.contains("siliconflow"),
                            onClick = {
                                sttBaseUrl = "https://api.siliconflow.cn/v1"
                                sttModel = "FunAudioLLM/SenseVoiceSmall"
                            },
                            label = { Text("硅基流动 SenseVoice") }
                        )
                    }

                    OutlinedTextField(
                        value = sttBaseUrl,
                        onValueChange = { sttBaseUrl = it },
                        label = { Text("语音 API 接口地址 (Base URL)") },
                        supportingText = { Text("将自动请求 /audio/transcriptions 端点") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = sttApiKey,
                        onValueChange = { sttApiKey = it },
                        label = { Text("API Key 密钥") },
                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showSttKey = !showSttKey }) {
                                Icon(
                                    if (showSttKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "显示或隐藏密钥"
                                )
                            }
                        },
                        visualTransformation = if (showSttKey) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = sttModel,
                            onValueChange = { sttModel = it },
                            label = { Text("识别模型名称") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = sttLanguage,
                            onValueChange = { sttLanguage = it },
                            label = { Text("语种 (zh/en/auto)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onSaveApiConfig(LyricsApiConfig(sttBaseUrl, sttApiKey, sttModel, sttLanguage))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("保存配置")
                        }
                        Button(
                            onClick = {
                                val cfg = LyricsApiConfig(sttBaseUrl, sttApiKey, sttModel, sttLanguage)
                                onSaveApiConfig(cfg)
                                onRecognizeWithCustomApi(track, cfg)
                            },
                            enabled = !recognitionState.isRecognizing && sttApiKey.isNotBlank(),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("lyrics_api_transcribe_button")
                        ) {
                            Icon(Icons.Rounded.GraphicEq, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("开始听歌识词")
                        }
                    }
                }

                else -> if (track != null) {
                    Text(
                        text = "完全离线运行：深度解析当前 FLAC / MP3 / M4A 文件内部嵌入的 Vorbis、ID3v2 USLT 或 ©lyr 歌词元数据，以及同目录下的同名 .lrc 歌词文件。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { onExtractOfflineEmbedded(track) },
                        enabled = !recognitionState.isRecognizing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("lyrics_offline_extract_button")
                    ) {
                        Icon(Icons.Rounded.OfflineBolt, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("立即深度提取本地内嵌歌词")
                    }
                }
            }

            HorizontalDivider()
            Text(
                text = "提示：所有识别与双语翻译结果均会自动持久保存在本地数据库，下次断网播放同样实时同步显示。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
