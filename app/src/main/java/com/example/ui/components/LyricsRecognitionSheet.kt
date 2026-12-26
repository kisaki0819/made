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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Search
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
import com.example.model.LyricsApiConfig
import com.example.model.LyricsCandidate
import com.example.model.LyricsRecognitionUiState
import com.example.model.MediaFile
import com.example.model.formatDuration

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LyricsRecognitionSheet(
    track: MediaFile,
    recognitionState: LyricsRecognitionUiState,
    apiConfig: LyricsApiConfig,
    onAutoMatchOnline: () -> Unit,
    onSearchOnline: (String) -> Unit,
    onApplyCandidate: (LyricsCandidate) -> Unit,
    onSaveApiConfig: (LyricsApiConfig) -> Unit,
    onRecognizeWithCustomApi: (LyricsApiConfig) -> Unit,
    onExtractOfflineEmbedded: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=在线词库, 1=AI听歌识词API, 2=离线提取
    var searchKeyword by remember(track.uri) {
        mutableStateOf(
            listOf(track.title, track.artist.takeIf { it != "未知歌手" }.orEmpty())
                .filter { it.isNotBlank() }
                .joinToString(" ")
        )
    }

    var baseUrl by remember(apiConfig.baseUrl) { mutableStateOf(apiConfig.baseUrl) }
    var apiKey by remember(apiConfig.apiKey) { mutableStateOf(apiConfig.apiKey) }
    var model by remember(apiConfig.model) { mutableStateOf(apiConfig.model) }
    var language by remember(apiConfig.language) { mutableStateOf(apiConfig.language) }
    var showKey by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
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
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "智能歌词识别",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("歌词智能识别", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "当前曲目：${track.title} · 支持免密钥云端匹配、自接 AI 语音听词与离线标签提取",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Three Mode Selector Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("免费在线词库") },
                    leadingIcon = { Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("lyrics_rec_tab_online")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("自接 AI 语音 API") },
                    leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("lyrics_rec_tab_api")
                )
                FilterChip(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    label = { Text("离线内嵌提取") },
                    leadingIcon = { Icon(Icons.Rounded.OfflineBolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("lyrics_rec_tab_offline")
                )
            }

            // Progress / Error feedback banner
            if (recognitionState.isRecognizing) {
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
                            recognitionState.statusText.ifBlank { "正在识别歌词…" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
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
                    Text(
                        text = "无需配置密钥：自动根据歌名、歌手与音频时长从开源 LRCLIB 词库匹配带时间轴的同步歌词。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = onAutoMatchOnline,
                        enabled = !recognitionState.isRecognizing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("lyrics_auto_match_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("一键智能匹配当前歌曲")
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
                            onClick = { onSearchOnline(searchKeyword) },
                            enabled = !recognitionState.isRecognizing && searchKeyword.isNotBlank(),
                            modifier = Modifier.height(54.dp)
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "搜索词库")
                        }
                    }

                    if (recognitionState.candidates.isNotEmpty()) {
                        Text(
                            text = "找到 ${recognitionState.candidates.size} 条匹配结果（点击即可同步应用）",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            recognitionState.candidates.take(8).forEach { cand ->
                                Surface(
                                    onClick = {
                                        onApplyCandidate(cand)
                                        onDismiss()
                                    },
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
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
                                            Text(
                                                text = "${cand.artistName} · ${formatDuration((cand.durationSec * 1000).toLong())}",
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

                1 -> {
                    Text(
                        text = "直接将本地音频上传至您自己的语音识别 API（兼容 OpenAI Whisper / Groq / 硅基流动等接口），由 AI 听写人声并自动生成逐句时间轴 LRC 歌词。密钥仅保存在本机隐私存储中。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Quick Provider Presets
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = baseUrl.contains("openai.com"),
                            onClick = {
                                baseUrl = "https://api.openai.com/v1"
                                model = "whisper-1"
                            },
                            label = { Text("OpenAI Whisper") }
                        )
                        FilterChip(
                            selected = baseUrl.contains("groq.com"),
                            onClick = {
                                baseUrl = "https://api.groq.com/openai/v1"
                                model = "whisper-large-v3-turbo"
                            },
                            label = { Text("Groq 极速 Whisper") }
                        )
                        FilterChip(
                            selected = baseUrl.contains("siliconflow"),
                            onClick = {
                                baseUrl = "https://api.siliconflow.cn/v1"
                                model = "FunAudioLLM/SenseVoiceSmall"
                            },
                            label = { Text("硅基流动 SenseVoice") }
                        )
                    }

                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("API 接口地址 (Base URL)") },
                        supportingText = { Text("将自动请求 /audio/transcriptions 端点") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key 密钥") },
                        supportingText = { Text("仅存于本地 DataStore，不上传任何第三方服务器") },
                        leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "显示或隐藏密钥"
                                )
                            }
                        },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = model,
                            onValueChange = { model = it },
                            label = { Text("识别模型名称") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = language,
                            onValueChange = { language = it },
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
                                onSaveApiConfig(LyricsApiConfig(baseUrl, apiKey, model, language))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("保存配置")
                        }
                        Button(
                            onClick = {
                                val cfg = LyricsApiConfig(baseUrl, apiKey, model, language)
                                onSaveApiConfig(cfg)
                                onRecognizeWithCustomApi(cfg)
                            },
                            enabled = !recognitionState.isRecognizing && apiKey.isNotBlank(),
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

                else -> {
                    Text(
                        text = "完全离线运行：深度解析当前 FLAC / MP3 / M4A 文件内部嵌入的 Vorbis、ID3v2 USLT 或 ©lyr 歌词元数据，以及同目录下的同名 .lrc 歌词文件。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            onExtractOfflineEmbedded()
                        },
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
                text = "提示：识别成功后将自动保存至本地数据库，下次离线播放该曲目也会即时同步滚动。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
