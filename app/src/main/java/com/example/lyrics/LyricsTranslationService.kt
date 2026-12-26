package com.example.lyrics

import com.example.model.LyricLine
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

class LyricsTranslationService {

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
        // Japanese contains Kanji + Hiragana/Katakana — treat as foreign if noticeable Kana exists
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

        // Quick script fallback for Japanese/Korean in case ML Kit returns "und"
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
     * Lists currently downloaded on-device ML Kit offline translation language codes (e.g. "en", "ja", "ko", "zh").
     */
    suspend fun getDownloadedOfflineLanguages(): Set<String> = withContext(Dispatchers.IO) {
        runCatching {
            val manager = RemoteModelManager.getInstance()
            val models = manager.getDownloadedModels(TranslateRemoteModel::class.java).await()
            models.map { it.language }.toSet()
        }.getOrDefault(emptySet())
    }

    /**
     * Pre-downloads an offline translation model pair (sourceLang <-> Chinese) for fully offline use.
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
     * Main entry point: translates a raw LRC or plain lyrics string into a bilingual LRC
     * preserving original timestamps so LrcParser displays original + Chinese translation together.
     */
    suspend fun translateLyricsToBilingualLrc(
        rawLrc: String,
        config: TranslationConfig,
        forceEvenIfTranslated: Boolean = false,
        onProgress: (String) -> Unit = {}
    ): Result<LyricsTranslationOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val parsed = LrcParser.parse(rawLrc, 0L)
            require(parsed.lines.isNotEmpty()) { "当前歌曲暂无可翻译的歌词文本" }

            val cleanLines = parsed.lines.map { line ->
                // Strip any previous translation if force re-translating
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

            val useAiApi = when (config.engineMode) {
                TranslationEngineMode.AI_API -> true
                TranslationEngineMode.OFFLINE_MLKIT -> false
                TranslationEngineMode.AUTO_SMART -> config.apiKey.isNotBlank()
            }

            val translations: List<String>
            val engineLabel: String
            if (useAiApi) {
                require(config.apiKey.isNotBlank()) {
                    "当前选择 AI 大模型翻译，请先填写 ${config.provider.label} API Key，或切换为「本机离线翻译」"
                }
                translations = translateWithAiApi(cleanLines, detectedLang, config, onProgress)
                engineLabel = "${config.provider.label} (${config.model.ifBlank { config.provider.defaultModel }})"
            } else {
                translations = translateOfflineMlKit(cleanLines, detectedLang, onProgress)
                engineLabel = "本机离线翻译 (${languageDisplayName(detectedLang)} → 中文)"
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

    private suspend fun translateOfflineMlKit(
        lines: List<LyricLine>,
        detectedLang: String,
        onProgress: (String) -> Unit
    ): List<String> {
        val mlSource = TranslateLanguage.fromLanguageTag(detectedLang)
            ?: TranslateLanguage.ENGLISH

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(mlSource)
            .setTargetLanguage(TranslateLanguage.CHINESE)
            .build()

        val translator = Translation.getClient(options)
        try {
            onProgress("正在准备「${languageDisplayName(detectedLang)} → 中文」离线翻译模型（首次需下载约 30MB）…")
            val conditions = DownloadConditions.Builder().build()
            translator.downloadModelIfNeeded(conditions).await()

            val results = MutableList(lines.size) { "" }
            lines.forEachIndexed { idx, line ->
                if (idx % 6 == 0) {
                    onProgress("本机离线翻译中 (${idx + 1}/${lines.size})…")
                }
                val text = line.text.trim()
                if (text.isBlank() || isPredominantlyChinese(text)) {
                    results[idx] = ""
                } else {
                    val translated = runCatching { translator.translate(text).await().trim() }.getOrDefault("")
                    results[idx] = if (translated.equals(text, ignoreCase = true)) "" else translated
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

        // Translate in chunks of 30 lines for fast, accurate alignment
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

        // Fallback if model returned plain lines without numbers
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
