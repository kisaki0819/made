package com.example.lyrics

import com.example.model.LyricLine
import com.example.model.MediaFile
import com.example.model.ParsedLyrics
import com.example.model.TranslationConfig
import com.example.model.TranslationEngineMode
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

data class LyricsTranslationOutcome(
    val bilingualLrc: String,
    val detectedLanguage: String,
    val engineUsedLabel: String,
    val alreadyChinese: Boolean = false
)

class LyricsTranslationService(
    private val recognitionService: LyricsRecognitionService,
    private val offlineLlmManager: LocalOfflineLlmManager
) {

    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    /**
     * Checks whether parsed lyrics are predominantly foreign (non-Chinese) and lack Chinese translations.
     */
    fun needsChineseTranslation(parsed: ParsedLyrics): Boolean {
        if (parsed.lines.isEmpty()) return false
        val alreadyHasTranslations = parsed.lines.count { !it.translation.isNullOrBlank() } >= (parsed.lines.size / 3).coerceAtLeast(2)
        if (alreadyHasTranslations) return false

        val sampleText = parsed.lines.joinToString("\n") { it.text }
        return !isPredominantlyChinese(sampleText)
    }

    /**
     * Heuristic check: returns true if the lyrics are already Simplified/Traditional Chinese
     * (and not Japanese with Kana or Korean with Hangul).
     */
    fun isPredominantlyChinese(text: String): Boolean {
        var cjkHan = 0
        var jpKana = 0
        var krHangul = 0
        var latinOrOtherLetters = 0

        text.forEach { ch ->
            when (ch.code) {
                in 0x4E00..0x9FFF, in 0x3400..0x4DBF -> cjkHan++
                in 0x3040..0x30FF, in 0x31F0..0x31FF -> jpKana++
                in 0xAC00..0xD7AF, in 0x1100..0x11FF -> krHangul++
                else -> if (ch.isLetter()) latinOrOtherLetters++
            }
        }
        val total = cjkHan + jpKana + krHangul + latinOrOtherLetters
        if (total == 0) return true
        if (jpKana >= 6 && jpKana.toFloat() / total >= 0.06f) return false
        if (krHangul >= 6 && krHangul.toFloat() / total >= 0.08f) return false
        return cjkHan.toFloat() / total >= 0.35f
    }

    /**
     * Detects dominant language BCP-47 tag (e.g. "en", "ja", "ko", "fr", "es", "zh") on-device via ML Kit.
     */
    suspend fun detectLanguageCode(text: String): String = withContext(Dispatchers.Default) {
        val sample = text.lines()
            .map { it.trim() }
            .filter { it.length >= 2 }
            .take(18)
            .joinToString("\n")
            .take(800)

        if (sample.isBlank()) return@withContext "und"
        if (isPredominantlyChinese(sample)) return@withContext "zh"

        val hasKana = sample.any { it.code in 0x3040..0x30FF }
        val hasHangul = sample.any { it.code in 0xAC00..0xD7AF }

        val identified = runCatching {
            val identifier = LanguageIdentification.getClient()
            try {
                identifier.identifyLanguage(sample).await()
            } finally {
                identifier.close()
            }
        }.getOrDefault("und")

        when {
            identified != "und" && identified.isNotBlank() -> identified.substringBefore("-")
            hasKana -> "ja"
            hasHangul -> "ko"
            else -> "en"
        }
    }

    /**
     * Lists currently downloaded on-device ML Kit offline translation language codes.
     */
    suspend fun getDownloadedOfflineLanguages(): Set<String> = withContext(Dispatchers.IO) {
        runCatching {
            val manager = RemoteModelManager.getInstance()
            val models = manager.getDownloadedModels(TranslateRemoteModel::class.java).await()
            models.map { it.language }.toSet()
        }.getOrDefault(emptySet())
    }

    /**
     * Explicitly downloads an ML Kit lightweight offline pack ONLY when requested by the user.
     */
    suspend fun downloadOfflineLanguagePack(sourceLangTag: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val mlSource = TranslateLanguage.fromLanguageTag(sourceLangTag)
                ?: throw IllegalArgumentException("暂不支持离线语种：$sourceLangTag")
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(mlSource)
                .setTargetLanguage(TranslateLanguage.CHINESE)
                .build()
            val translator = Translation.getClient(options)
            try {
                val conditions = DownloadConditions.Builder().build()
                translator.downloadModelIfNeeded(conditions).await()
            } finally {
                translator.close()
            }
            Unit
        }
    }

    suspend fun deleteOfflineLanguagePack(langTag: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val mlLang = TranslateLanguage.fromLanguageTag(langTag) ?: return@runCatching Unit
            val model = TranslateRemoteModel.Builder(mlLang).build()
            RemoteModelManager.getInstance().deleteDownloadedModel(model).await()
            Unit
        }
    }

    /**
     * Main entry point for v4.0 translation:
     * 1. Supports direct online human-translated bilingual lyrics search (NetEase tlyric)!
     * 2. Supports user-downloaded on-device Qwen2.5 large offline LLM (MediaPipe tasks-genai)!
     * 3. Supports cloud AI APIs (DeepSeek, SiliconFlow, Kimi, Qwen, GLM, OpenAI, Custom)!
     * 4. Supports context-chunked ML Kit offline packs — strictly opt-in (NEVER silently downloads!).
     */
    suspend fun translateLyricsToBilingualLrc(
        rawLrc: String,
        config: TranslationConfig,
        track: MediaFile? = null,
        forceEvenIfTranslated: Boolean = false,
        onProgress: (String) -> Unit = {}
    ): Result<LyricsTranslationOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = LrcParser.parse(rawLrc, 0L)
            require(parsed.lines.isNotEmpty()) { "当前歌曲暂无可翻译的歌词文本" }

            val cleanLines = parsed.lines.map { line ->
                if (forceEvenIfTranslated) line.copy(translation = null) else line
            }

            if (!forceEvenIfTranslated && !needsChineseTranslation(parsed)) {
                return@runCatching LyricsTranslationOutcome(
                    bilingualLrc = rawLrc,
                    detectedLanguage = "zh",
                    engineUsedLabel = "已是中文或双语歌词",
                    alreadyChinese = true
                )
            }

            onProgress("正在识别歌词语种…")
            val sampleText = cleanLines.joinToString("\n") { it.text }
            val detectedLang = detectLanguageCode(sampleText)
            if (detectedLang == "zh" && !forceEvenIfTranslated) {
                return@runCatching LyricsTranslationOutcome(
                    bilingualLrc = rawLrc,
                    detectedLanguage = "zh",
                    engineUsedLabel = "已是中文歌词",
                    alreadyChinese = true
                )
            }

            // Step 1: Online human-translated bilingual lyrics search (when mode allows and track is known)
            if (track != null && (config.engineMode == TranslationEngineMode.AUTO_SMART || config.engineMode == TranslationEngineMode.ONLINE_BILINGUAL_FIRST)) {
                onProgress("正在全网双语词库直搜「${track.title}」的官方/人工中文译文…")
                val onlineMatch = recognitionService.findOnlineBilingualTranslation(track, rawLrc)
                if (onlineMatch != null && onlineMatch.bilingualLrc.isNotBlank()) {
                    return@runCatching LyricsTranslationOutcome(
                        bilingualLrc = onlineMatch.bilingualLrc,
                        detectedLanguage = detectedLang,
                        engineUsedLabel = onlineMatch.sourceLabel,
                        alreadyChinese = false
                    )
                }
                if (config.engineMode == TranslationEngineMode.ONLINE_BILINGUAL_FIRST) {
                    // If user chose Online Bilingual First and no human tlyric was found, gracefully check installed offline LLM or AI API
                    if (offlineLlmManager.hasReadyModel()) {
                        onProgress("该曲暂未收录人工译文，自动切换至已下载的端侧离线大模型精翻…")
                        val tr = offlineLlmManager.translateLyricsOfflineLlm(
                            cleanLines,
                            languageDisplayName(detectedLang),
                            onProgress
                        )
                        return@runCatching LyricsTranslationOutcome(
                            bilingualLrc = buildBilingualLrc(cleanLines, tr, parsed.isSynced),
                            detectedLanguage = detectedLang,
                            engineUsedLabel = offlineLlmManager.getActiveModelDisplayName(),
                            alreadyChinese = false
                        )
                    } else if (config.apiKey.isNotBlank()) {
                        onProgress("该曲暂未收录人工译文，自动切换至 ${config.provider.label} 精翻…")
                        val tr = translateWithAiApi(cleanLines, detectedLang, config, onProgress)
                        return@runCatching LyricsTranslationOutcome(
                            bilingualLrc = buildBilingualLrc(cleanLines, tr, parsed.isSynced),
                            detectedLanguage = detectedLang,
                            engineUsedLabel = "${config.provider.label} (${config.model.ifBlank { config.provider.defaultModel }})",
                            alreadyChinese = false
                        )
                    } else {
                        throw IOException("全网双语词库暂未收录该歌曲的人工中文译文；您可在下方自主下载「Qwen2.5 端侧离线大模型」或填写 DeepSeek 等 AI 接口作为兜底翻译")
                    }
                }
            }

            // Step 2: Dispatch based on selected mode (NEVER silently downloads offline models!)
            val translations: List<String>
            val engineLabel: String

            when (config.engineMode) {
                TranslationEngineMode.OFFLINE_LLM -> {
                    require(offlineLlmManager.hasReadyModel()) {
                        "尚未下载端侧离线大模型，请先在「端侧离线大模型中心」自主选择下载 Qwen2.5 或导入本地 .task 模型"
                    }
                    translations = offlineLlmManager.translateLyricsOfflineLlm(
                        cleanLines,
                        languageDisplayName(detectedLang),
                        onProgress
                    )
                    engineLabel = offlineLlmManager.getActiveModelDisplayName()
                }

                TranslationEngineMode.AI_API -> {
                    require(config.apiKey.isNotBlank()) {
                        "当前选择 AI 大模型 API 精翻，请先填写 ${config.provider.label} API Key"
                    }
                    translations = translateWithAiApi(cleanLines, detectedLang, config, onProgress)
                    engineLabel = "${config.provider.label} (${config.model.ifBlank { config.provider.defaultModel }})"
                }

                TranslationEngineMode.OFFLINE_MLKIT -> {
                    translations = translateOfflineMlKitContextAware(cleanLines, detectedLang, onProgress)
                    engineLabel = "语境增强离线包 (${languageDisplayName(detectedLang)} → 中文)"
                }

                TranslationEngineMode.AUTO_SMART, TranslationEngineMode.ONLINE_BILINGUAL_FIRST -> {
                    // Cascade after online bilingual search didn't find human tlyric:
                    // 1) User-downloaded on-device Qwen2.5 LLM -> 2) Configured Cloud AI API -> 3) User-downloaded ML Kit pack
                    val mlSource = TranslateLanguage.fromLanguageTag(detectedLang) ?: TranslateLanguage.ENGLISH
                    val downloadedPacks = getDownloadedOfflineLanguages()
                    val mlPackReady = mlSource in downloadedPacks && TranslateLanguage.CHINESE in downloadedPacks

                    when {
                        offlineLlmManager.hasReadyModel() -> {
                            translations = offlineLlmManager.translateLyricsOfflineLlm(
                                cleanLines,
                                languageDisplayName(detectedLang),
                                onProgress
                            )
                            engineLabel = offlineLlmManager.getActiveModelDisplayName()
                        }
                        config.apiKey.isNotBlank() -> {
                            translations = translateWithAiApi(cleanLines, detectedLang, config, onProgress)
                            engineLabel = "${config.provider.label} (${config.model.ifBlank { config.provider.defaultModel }})"
                        }
                        mlPackReady -> {
                            translations = translateOfflineMlKitContextAware(cleanLines, detectedLang, onProgress)
                            engineLabel = "语境增强离线包 (${languageDisplayName(detectedLang)} → 中文)"
                        }
                        else -> {
                            throw IOException(
                                "全网双语词库暂未收录该曲人工译文，且本机尚未安装离线模型。请在下方自主选择下载「Qwen2.5 端侧离线大模型」、配置 DeepSeek 接口，或下载「${languageDisplayName(detectedLang)}」离线包"
                            )
                        }
                    }
                }
            }

            val bilingual = buildBilingualLrc(cleanLines, translations, parsed.isSynced)
            LyricsTranslationOutcome(
                bilingualLrc = bilingual,
                detectedLanguage = detectedLang,
                engineUsedLabel = engineLabel,
                alreadyChinese = false
            )
        }
    }

    /**
     * Context-enhanced ML Kit offline translation:
     * 1. Strictly opt-in: verifies user already downloaded the pack; NEVER silently downloads.
     * 2. Translates in 4-line context stanzas separated by newlines so sentence grammar & clauses
     *    are preserved instead of mangling short 2-word lyric fragments.
     */
    private suspend fun translateOfflineMlKitContextAware(
        lines: List<LyricLine>,
        detectedLang: String,
        onProgress: (String) -> Unit
    ): List<String> {
        val mlSource = TranslateLanguage.fromLanguageTag(detectedLang) ?: TranslateLanguage.ENGLISH
        val downloaded = getDownloadedOfflineLanguages()
        if (mlSource !in downloaded || TranslateLanguage.CHINESE !in downloaded) {
            throw IOException(
                "尚未下载「${languageDisplayName(detectedLang)}」离线翻译包（本机不会自动偷跑流量下载），请在下方手动点击下载对应语种包，或改用更强的 Qwen2.5 端侧大模型"
            )
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(mlSource)
            .setTargetLanguage(TranslateLanguage.CHINESE)
            .build()

        val translator = Translation.getClient(options)
        try {
            val results = MutableList(lines.size) { "" }
            val stanzaSize = 4
            val chunks = lines.indices.chunked(stanzaSize)

            chunks.forEachIndexed { chunkIdx, indices ->
                onProgress("语境增强离线翻译中 (${chunkIdx + 1}/${chunks.size})…")
                val nonEmptyIndices = indices.filter { idx ->
                    val t = lines[idx].text.trim()
                    t.isNotBlank() && !isPredominantlyChinese(t)
                }
                if (nonEmptyIndices.isEmpty()) return@forEachIndexed

                // Group lines into a coherent stanza with newline markers so ML Kit preserves cross-line context
                val combined = nonEmptyIndices.joinToString("\n") { lines[it].text.trim() }
                val translatedBlock = runCatching { translator.translate(combined).await().trim() }.getOrDefault("")
                val splitLines = translatedBlock.lines().map { it.trim() }.filter { it.isNotBlank() }

                if (splitLines.size == nonEmptyIndices.size) {
                    nonEmptyIndices.forEachIndexed { localIdx, globalIdx ->
                        val tr = splitLines[localIdx]
                        if (!tr.equals(lines[globalIdx].text.trim(), ignoreCase = true)) {
                            results[globalIdx] = tr
                        }
                    }
                } else {
                    // Fallback line-by-line only when newline count diverged
                    nonEmptyIndices.forEach { globalIdx ->
                        val orig = lines[globalIdx].text.trim()
                        val tr = runCatching { translator.translate(orig).await().trim() }.getOrDefault("")
                        results[globalIdx] = if (tr.equals(orig, ignoreCase = true)) "" else tr
                    }
                }
            }
            return results
        } finally {
            translator.close()
        }
    }

    private suspend fun translateWithAiApi(
        lines: List<LyricLine>,
        detectedLang: String,
        config: TranslationConfig,
        onProgress: (String) -> Unit
    ): List<String> {
        val baseUrl = config.baseUrl.trim().trimEnd('/')
        require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
            "AI 接口地址格式不正确，请以 https:// 开头"
        }
        val endpoint = if (baseUrl.endsWith("/chat/completions")) {
            baseUrl
        } else {
            "$baseUrl/chat/completions"
        }
        val modelName = config.model.trim().ifBlank { config.provider.defaultModel }
        val results = MutableList(lines.size) { "" }

        val chunkSize = 30
        val chunks = lines.indices.chunked(chunkSize)
        chunks.forEachIndexed { chunkIdx, indices ->
            onProgress("正在通过 ${config.provider.label} 精翻歌词 (${chunkIdx + 1}/${chunks.size})…")
            val numberedInput = buildString {
                indices.forEachIndexed { localIdx, globalIdx ->
                    append("${localIdx + 1}|${lines[globalIdx].text.trim()}\n")
                }
            }

            val systemPrompt = "你是一位精通音乐文学的双语歌词翻译专家。请将用户输入的外语歌词逐行翻译成优美、自然、贴合歌曲意境的简体中文。" +
                "严格遵守输出格式：每一行必须以「行号|中文译文」的格式返回，行数和行号与输入完全一一对应，不要输出任何额外解释、Markdown 代码块或多余文字。" +
                "如果某一行已经是中文、拟声词或纯符号，保留空译文（仅输出「行号|」）。"

            val userPrompt = "源语种参考：${languageDisplayName(detectedLang)}。请逐行翻译以下歌词：\n$numberedInput"

            val payload = buildJsonObject {
                put("model", JsonPrimitive(modelName))
                put("temperature", JsonPrimitive(0.3))
                put(
                    "messages",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("role", JsonPrimitive("system"))
                                put("content", JsonPrimitive(systemPrompt))
                            }
                        )
                        add(
                            buildJsonObject {
                                put("role", JsonPrimitive("user"))
                                put("content", JsonPrimitive(userPrompt))
                            }
                        )
                    }
                )
            }.toString()

            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer ${config.apiKey.trim()}")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IOException("${config.provider.label} 接口返回异常 (HTTP ${resp.code}): ${bodyStr.take(180)}")
                }
                val content = extractChatCompletionContent(bodyStr)
                val parsedMap = parseNumberedTranslations(content, indices.size)
                indices.forEachIndexed { localIdx, globalIdx ->
                    val tr = parsedMap[localIdx + 1].orEmpty().trim()
                    if (tr.isNotBlank() && !tr.equals(lines[globalIdx].text.trim(), ignoreCase = true)) {
                        results[globalIdx] = tr
                    }
                }
            }
        }
        return results
    }

    private fun extractChatCompletionContent(jsonStr: String): String {
        val root: JsonObject = json.parseToJsonElement(jsonStr).jsonObject
        val choices: JsonArray = root["choices"]?.jsonArray
            ?: throw IOException("AI 接口未返回 choices 字段")
        val first = choices.firstOrNull()?.jsonObject
            ?: throw IOException("AI 接口返回空结果")
        return first["message"]?.jsonObject?.get("content")?.jsonPrimitive?.contentOrNull
            ?: throw IOException("AI 接口未返回有效译文内容")
    }

    private fun parseNumberedTranslations(content: String, expectedCount: Int): Map<Int, String> {
        val map = mutableMapOf<Int, String>()
        val cleaned = content
            .replace("```", "")
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val lineRegex = Regex("""^(\d+)\s*[|｜:：.\-]\s*(.*)$""")
        cleaned.forEach { rawLine ->
            val m = lineRegex.find(rawLine)
            if (m != null) {
                val num = m.groupValues[1].toIntOrNull()
                val text = m.groupValues[2].trim()
                if (num != null && num in 1..expectedCount) {
                    map[num] = text
                }
            }
        }

        if (map.isEmpty() && cleaned.isNotEmpty()) {
            cleaned.take(expectedCount).forEachIndexed { idx, s ->
                map[idx + 1] = s
            }
        }
        return map
    }

    private fun buildBilingualLrc(
        lines: List<LyricLine>,
        translations: List<String>,
        isSynced: Boolean
    ): String {
        val sb = StringBuilder()
        lines.forEachIndexed { idx, line ->
            val orig = line.text.trim()
            if (orig.isEmpty()) return@forEachIndexed
            val tr = translations.getOrNull(idx)?.trim().orEmpty()
            if (isSynced) {
                val tag = formatLrcTimestamp(line.timeMs)
                sb.append(tag).append(orig).append('\n')
                if (tr.isNotBlank()) {
                    sb.append(tag).append(tr).append('\n')
                }
            } else {
                sb.append(orig).append('\n')
                if (tr.isNotBlank()) {
                    sb.append(tr).append('\n')
                }
            }
        }
        return sb.toString().trim()
    }

    private fun formatLrcTimestamp(timeMs: Long): String {
        val safe = timeMs.coerceAtLeast(0L)
        val min = safe / 60_000L
        val sec = (safe % 60_000L) / 1000L
        val centis = (safe % 1000L) / 10L
        return String.format("[%02d:%02d.%02d]", min, sec, centis)
    }

    companion object {
        val COMMON_OFFLINE_LANGUAGES: List<Pair<String, String>> = listOf(
            "en" to "英语",
            "ja" to "日语",
            "ko" to "韩语",
            "fr" to "法语",
            "es" to "西班牙语",
            "de" to "德语",
            "ru" to "俄语"
        )

        fun languageDisplayName(code: String): String = when (code.lowercase()) {
            "en" -> "英语"
            "ja" -> "日语"
            "ko" -> "韩语"
            "fr" -> "法语"
            "es" -> "西班牙语"
            "de" -> "德语"
            "ru" -> "俄语"
            "it" -> "意大利语"
            "pt" -> "葡萄牙语"
            "th" -> "泰语"
            "vi" -> "越南语"
            "zh" -> "中文"
            else -> code.uppercase().ifBlank { "外语" }
        }
    }
}
