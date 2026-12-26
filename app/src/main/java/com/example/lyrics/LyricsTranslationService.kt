package com.example.lyrics

import com.example.model.LyricLine
import com.example.model.MediaFile
import com.example.model.ParsedLyrics
import com.example.model.TranslationConfig
import com.example.model.TranslationEngineMode
import kotlinx.coroutines.Dispatchers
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
     * Fast zero-dependency check: returns true if the lyrics are already Simplified/Traditional Chinese
     * (and not Japanese with Kana or Korean with Hangul).
     */
    fun isPredominantlyChinese(text: String): Boolean {
        var cjkHan = 0
        var jpKana = 0
        var krHangul = 0
        var otherLetters = 0

        text.forEach { ch ->
            when (ch.code) {
                in 0x4E00..0x9FFF, in 0x3400..0x4DBF -> cjkHan++
                in 0x3040..0x30FF, in 0x31F0..0x31FF -> jpKana++
                in 0xAC00..0xD7AF, in 0x1100..0x11FF -> krHangul++
                else -> if (ch.isLetter()) otherLetters++
            }
        }
        val total = cjkHan + jpKana + krHangul + otherLetters
        if (total == 0) return true
        if (jpKana >= 6 && jpKana.toFloat() / total >= 0.06f) return false
        if (krHangul >= 6 && krHangul.toFloat() / total >= 0.08f) return false
        return cjkHan.toFloat() / total >= 0.35f
    }

    /**
     * Lightweight, zero-overhead pure-Kotlin language detector (replaced 67MB ML Kit native libs).
     * Accurately identifies zh / ja / ko / ru / th / fr / es / de / en for lyric translation prompts.
     */
    fun detectLanguageCode(text: String): String {
        val sample = text.lines()
            .map { it.trim() }
            .filter { it.length >= 2 }
            .take(18)
            .joinToString("\n")
            .take(800)

        if (sample.isBlank()) return "und"
        if (isPredominantlyChinese(sample)) return "zh"

        var kana = 0
        var hangul = 0
        var cyrillic = 0
        var thai = 0
        sample.forEach { ch ->
            when (ch.code) {
                in 0x3040..0x30FF, in 0x31F0..0x31FF -> kana++
                in 0xAC00..0xD7AF, in 0x1100..0x11FF -> hangul++
                in 0x0400..0x04FF -> cyrillic++
                in 0x0E00..0x0E7F -> thai++
            }
        }
        return when {
            kana >= 4 -> "ja"
            hangul >= 4 -> "ko"
            cyrillic >= 6 -> "ru"
            thai >= 6 -> "th"
            else -> detectLatinLanguage(sample)
        }
    }

    private fun detectLatinLanguage(sample: String): String {
        val lower = sample.lowercase()
        val words = lower.split(Regex("[^a-zà-öø-ÿ]+")).filter { it.length >= 2 }
        if (words.isEmpty()) return "en"
        val wordSet = words.toSet()
        val frScore = listOf("je", "tu", "nous", "vous", "dans", "pour", "avec", "tout", "mais", "une", "est", "pas").count { it in wordSet }
        val esScore = listOf("que", "para", "como", "pero", "todo", "esta", "cuando", "amor", "eres", "mi", "con", "por").count { it in wordSet }
        val deScore = listOf("ich", "und", "nicht", "das", "ein", "eine", "wir", "mich", "dich", "auf", "mit", "ist").count { it in wordSet }
        return when {
            frScore >= 3 && frScore >= esScore && frScore >= deScore -> "fr"
            esScore >= 3 && esScore >= deScore -> "es"
            deScore >= 3 -> "de"
            else -> "en"
        }
    }

    /**
     * Main entry point for v5.0 translation (streamlined, zero-bloat):
     * 1. Direct online human-translated bilingual lyrics search (NetEase tlyric)!
     * 2. User-downloaded on-device Qwen2.5 large offline LLM (MediaPipe tasks-genai)!
     * 3. Cloud AI APIs (DeepSeek, SiliconFlow, Kimi, Qwen, GLM, OpenAI, Custom)!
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

            // Step 1: Online human-translated bilingual lyrics search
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

                TranslationEngineMode.AUTO_SMART, TranslationEngineMode.ONLINE_BILINGUAL_FIRST -> {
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
                        else -> {
                            throw IOException(
                                "全网双语词库暂未收录该曲人工译文，且本机尚未安装离线大模型。请在下方自主选择下载「Qwen2.5 端侧离线大模型」或配置 DeepSeek 等 AI 接口"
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
