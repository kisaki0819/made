package com.example.lyrics

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.BuildConfig
import com.example.model.LyricLine
import com.example.model.OfflineLlmModelPreset
import com.example.model.OfflineLlmStatus
import com.example.model.OfflineModelMirror
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Manages opt-in, user-downloaded on-device large language models (Qwen2.5-0.5B / 1.5B .task)
 * powered by MediaPipe GenAI LlmInference.
 *
 * Strictly opt-in: NEVER auto-downloads any model unless the user explicitly clicks download or imports a file.
 */
class LocalOfflineLlmManager(private val context: Context) {

    private val modelsDir: File = File(context.filesDir, "offline_llm").apply { mkdirs() }

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val _status = MutableStateFlow(OfflineLlmStatus())
    val status: StateFlow<OfflineLlmStatus> = _status.asStateFlow()

    private val inferenceMutex = Mutex()
    private var loadedModelPath: String? = null
    private var llmInstance: LlmInference? = null
    private var activeDownloadJob: Job? = null

    init {
        refreshInstalledModels()
    }

    fun refreshInstalledModels() {
        val installedPresets = OfflineLlmModelPreset.entries
            .filter { presetFile(it).let { f -> f.exists() && f.length() > 10_000_000L } }
            .map { it.id }
            .toSet()

        val customFile = modelsDir.listFiles()?.firstOrNull { file ->
            file.isFile &&
                (file.name.endsWith(".task", ignoreCase = true) || file.name.endsWith(".litertlm", ignoreCase = true)) &&
                OfflineLlmModelPreset.entries.none { it.fileName == file.name } &&
                file.length() > 10_000_000L
        }

        // Prefer larger installed preset (1.5B > 0.5B) or custom imported model
        val chosenPreset = listOf(OfflineLlmModelPreset.QWEN_2_5_1_5B, OfflineLlmModelPreset.QWEN_2_5_0_5B)
            .firstOrNull { it.id in installedPresets }

        val activeFile: File?
        val activeName: String?
        if (chosenPreset != null) {
            activeFile = presetFile(chosenPreset)
            activeName = chosenPreset.displayName
        } else if (customFile != null) {
            activeFile = customFile
            activeName = "自定义本地模型 (${customFile.name.removeSuffix(".task").removeSuffix(".litertlm")})"
        } else {
            activeFile = null
            activeName = null
        }

        _status.update {
            it.copy(
                activeModelName = activeName,
                activeModelPath = activeFile?.absolutePath,
                activeModelSizeBytes = activeFile?.length() ?: 0L,
                installedPresetIds = installedPresets,
                customImportedName = customFile?.name
            )
        }
    }

    fun hasReadyModel(): Boolean {
        refreshInstalledModels()
        return _status.value.hasInstalledModel
    }

    fun getActiveModelDisplayName(): String {
        return _status.value.activeModelName ?: "端侧离线大模型"
    }

    private fun presetFile(preset: OfflineLlmModelPreset): File = File(modelsDir, preset.fileName)

    /**
     * Explicitly downloads the chosen on-device LLM preset from either ModelScope (CN mirror) or HuggingFace.
     */
    suspend fun downloadPresetModel(
        preset: OfflineLlmModelPreset,
        mirror: OfflineModelMirror
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (_status.value.isDownloading) {
            return@withContext Result.failure(IllegalStateException("当前已有离线大模型正在下载中"))
        }

        val url = when (mirror) {
            OfflineModelMirror.MODELSCOPE -> preset.modelScopeUrl
            OfflineModelMirror.HUGGINGFACE -> preset.huggingFaceUrl
        }
        val targetFile = presetFile(preset)
        val partFile = File(modelsDir, "${preset.fileName}.part")

        _status.update {
            it.copy(
                isDownloading = true,
                downloadingPresetId = preset.id,
                downloadProgress = 0f,
                downloadedBytes = 0L,
                totalBytes = 0L,
                statusMessage = "正在连接 ${mirror.label} 准备下载 ${preset.displayName}…"
            )
        }

        try {
            coroutineScope {
                activeDownloadJob = coroutineContext[Job]
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "LingYingPlayer/${BuildConfig.VERSION_NAME} (Android)")
                    .get()
                    .build()

                downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("模型源返回 HTTP ${response.code}，建议切换国内魔搭/国际下载源重试")
                    }
                    val body = response.body ?: throw IOException("模型下载流为空")
                    val total = body.contentLength().coerceAtLeast(0L)
                    var downloaded = 0L
                    var lastEmitMs = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                if (!isActive) throw CancellationException("用户已取消下载")
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 250L) {
                                    lastEmitMs = now
                                    val progress = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                    _status.update {
                                        it.copy(
                                            downloadProgress = progress,
                                            downloadedBytes = downloaded,
                                            totalBytes = total,
                                            statusMessage = "正在下载 ${preset.displayName}…"
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    if (downloaded < 10_000_000L) {
                        partFile.delete()
                        throw IOException("下载文件不完整或镜像重定向异常，请切换下载源或手动导入 .task 模型文件")
                    }
                    if (targetFile.exists()) targetFile.delete()
                    if (!partFile.renameTo(targetFile)) {
                        partFile.copyTo(targetFile, overwrite = true)
                        partFile.delete()
                    }
                }
            }

            releaseInferenceEngine()
            refreshInstalledModels()
            _status.update {
                it.copy(
                    isDownloading = false,
                    downloadingPresetId = null,
                    downloadProgress = 1f,
                    statusMessage = "${preset.displayName} 下载完成，断网也可高精度翻译歌词！"
                )
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            partFile.delete()
            _status.update {
                it.copy(
                    isDownloading = false,
                    downloadingPresetId = null,
                    downloadProgress = 0f,
                    statusMessage = "已取消离线大模型下载"
                )
            }
            Result.failure(ce)
        } catch (t: Throwable) {
            partFile.delete()
            _status.update {
                it.copy(
                    isDownloading = false,
                    downloadingPresetId = null,
                    downloadProgress = 0f,
                    statusMessage = t.message ?: "下载失败，请检查网络或切换下载源"
                )
            }
            Result.failure(t)
        } finally {
            activeDownloadJob = null
        }
    }

    fun cancelDownload() {
        activeDownloadJob?.cancel()
    }

    /**
     * Allows users to import their own local MediaPipe .task / .litertlm model file from device storage.
     */
    suspend fun importLocalModelFile(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveFileName(uri) ?: "custom_offline_llm.task"
            require(
                displayName.endsWith(".task", ignoreCase = true) ||
                    displayName.endsWith(".litertlm", ignoreCase = true)
            ) {
                "请选择 MediaPipe / LiteRT 格式的 .task 或 .litertlm 端侧大模型文件"
            }

            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val target = File(modelsDir, safeName)
            val part = File(modelsDir, "$safeName.part")

            _status.update {
                it.copy(
                    isDownloading = true,
                    downloadingPresetId = "custom_import",
                    downloadProgress = 0f,
                    statusMessage = "正在导入本地离线大模型 $displayName …"
                )
            }

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(part).use { output ->
                    val buf = ByteArray(128 * 1024)
                    var copied = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n == -1) break
                        output.write(buf, 0, n)
                        copied += n
                    }
                    output.flush()
                    if (copied < 10_000_000L) {
                        part.delete()
                        throw IOException("所选模型文件过小，可能不是完整的离线大模型文件")
                    }
                }
            } ?: throw IOException("无法读取所选模型文件")

            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }

            releaseInferenceEngine()
            refreshInstalledModels()
            _status.update {
                it.copy(
                    isDownloading = false,
                    downloadingPresetId = null,
                    downloadProgress = 1f,
                    statusMessage = "已成功导入本地大模型：$displayName"
                )
            }
            displayName
        }.onFailure { e ->
            _status.update {
                it.copy(
                    isDownloading = false,
                    downloadingPresetId = null,
                    statusMessage = e.message ?: "导入本地模型失败"
                )
            }
        }
    }

    suspend fun deletePresetModel(preset: OfflineLlmModelPreset) = withContext(Dispatchers.IO) {
        releaseInferenceEngine()
        presetFile(preset).delete()
        File(modelsDir, "${preset.fileName}.part").delete()
        refreshInstalledModels()
        _status.update { it.copy(statusMessage = "已删除 ${preset.displayName}，已释放手机存储空间") }
    }

    suspend fun deleteCustomImportedModel() = withContext(Dispatchers.IO) {
        releaseInferenceEngine()
        modelsDir.listFiles()?.forEach { file ->
            if (file.isFile && OfflineLlmModelPreset.entries.none { it.fileName == file.name }) {
                file.delete()
            }
        }
        refreshInstalledModels()
        _status.update { it.copy(statusMessage = "已移除自定义本地大模型") }
    }

    suspend fun releaseInferenceEngine() {
        inferenceMutex.withLock {
            runCatching { llmInstance?.close() }
            llmInstance = null
            loadedModelPath = null
        }
    }

    /**
     * Translates a list of lyric lines using the user's downloaded on-device Qwen2.5 LLM.
     * Chunks lines into 8-line stanzas to keep context coherent within the 1280-token on-device window.
     */
    suspend fun translateLyricsOfflineLlm(
        lines: List<LyricLine>,
        sourceLangName: String,
        onProgress: (String) -> Unit
    ): List<String> = withContext(Dispatchers.Default) {
        refreshInstalledModels()
        val modelPath = _status.value.activeModelPath
            ?: throw IllegalStateException("尚未下载端侧离线大模型，请先在下方自主选择下载或导入 .task 模型文件")
        val modelName = _status.value.activeModelName ?: "端侧离线大模型"

        inferenceMutex.withLock {
            val engine = getOrCreateEngineLocked(modelPath, modelName, onProgress)
            val results = MutableList(lines.size) { "" }
            val chunkSize = 8
            val chunks = lines.indices.chunked(chunkSize)

            chunks.forEachIndexed { chunkIdx, indices ->
                onProgress("$modelName 离线精翻中 (${chunkIdx + 1}/${chunks.size})…")
                val inputBlock = buildString {
                    indices.forEachIndexed { localIdx, globalIdx ->
                        append("${localIdx + 1}|${lines[globalIdx].text.trim()}\n")
                    }
                }
                val prompt = buildString {
                    append("<|im_start|>system\n")
                    append("你是专业歌词翻译家。把以下${sourceLangName}歌词逐行译成优美自然的简体中文。")
                    append("严格按「行号|中文译文」格式输出，不要解释或多余文字。\n")
                    append("<|im_end|>\n")
                    append("<|im_start|>user\n")
                    append(inputBlock)
                    append("<|im_end|>\n")
                    append("<|im_start|>assistant\n")
                }

                val rawOutput = runCatching { engine.generateResponse(prompt) }
                    .getOrElse { err ->
                        throw IOException("端侧大模型推理中断：${err.message ?: "设备内存不足，可换用 0.5B 模型或全网双语直搜"}")
                    }

                val parsed = parseNumberedLines(rawOutput, indices.size)
                indices.forEachIndexed { localIdx, globalIdx ->
                    val tr = parsed[localIdx + 1].orEmpty().trim()
                    if (tr.isNotBlank() && !tr.equals(lines[globalIdx].text.trim(), ignoreCase = true)) {
                        results[globalIdx] = tr
                    }
                }
            }
            results
        }
    }

    private fun getOrCreateEngineLocked(
        modelPath: String,
        modelName: String,
        onProgress: (String) -> Unit
    ): LlmInference {
        val current = llmInstance
        if (current != null && loadedModelPath == modelPath) return current

        runCatching { current?.close() }
        llmInstance = null
        loadedModelPath = null

        onProgress("正在将 $modelName 加载到本机内存…")
        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(modelPath)
            .setMaxTokens(1024)
            .build()

        val created = LlmInference.createFromOptions(context, options)
        llmInstance = created
        loadedModelPath = modelPath
        return created
    }

    private fun parseNumberedLines(output: String, expectedCount: Int): Map<Int, String> {
        val map = mutableMapOf<Int, String>()
        val cleaned = output
            .replace("<|im_end|>", "")
            .replace("```", "")
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val regex = Regex("""^(\d+)\s*[|｜:：.\-]\s*(.*)$""")
        cleaned.forEach { line ->
            val m = regex.find(line)
            if (m != null) {
                val idx = m.groupValues[1].toIntOrNull()
                val text = m.groupValues[2].trim()
                if (idx != null && idx in 1..expectedCount) {
                    map[idx] = text
                }
            }
        }
        if (map.isEmpty() && cleaned.isNotEmpty()) {
            cleaned.take(expectedCount).forEachIndexed { i, s -> map[i + 1] = s }
        }
        return map
    }

    private fun resolveFileName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }
}
