package com.example.lyrics

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.example.model.LyricLine
import com.example.model.LyricsApiConfig
import com.example.model.LyricsCandidate
import com.example.model.MediaFile
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class OnlineBilingualMatch(
    val bilingualLrc: String,
    val originalLrc: String,
    val translatedLrc: String,
    val trackTitle: String,
    val sourceLabel: String
)

class LyricsRecognitionService(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(18, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    /**
     * Mode 1: Dual-source online synchronized & bilingual lyrics matching:
     * 1. NetEase Cloud Music public bilingual lyrics (original synced LRC + human-translated Chinese tlyric!)
     * 2. LRCLIB open-source synced lyrics library
     * Results with real human Chinese translations are ranked at the top!
     */
    suspend fun matchOnlineLyrics(track: MediaFile): Result<List<LyricsCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val candidates = mutableListOf<LyricsCandidate>()
            val cleanArtist = if (track.artist == "未知歌手") "" else track.artist
            val cleanAlbum = if (track.album == "未知专辑") "" else track.album
            val targetDurationSec = track.durationMs / 1000.0
            val query = listOf(track.title, cleanArtist).filter { it.isNotBlank() }.joinToString(" ")

            // 1. Search NetEase Cloud Music bilingual lyrics (provides human-translated Chinese tlyric!)
            runCatching {
                val netEaseResults = searchNetEaseBilingualInternal(
                    query = query,
                    targetTitle = track.title,
                    targetDurationSec = targetDurationSec,
                    maxFetch = 3
                )
                candidates.addAll(netEaseResults)
            }

            // 2. Try exact metadata match on LRCLIB
            if (cleanArtist.isNotBlank()) {
                val exactUrl = "https://lrclib.net/api/get".toHttpUrlOrNull()?.newBuilder()
                    ?.addQueryParameter("track_name", track.title)
                    ?.addQueryParameter("artist_name", cleanArtist)
                    ?.apply {
                        if (cleanAlbum.isNotBlank()) addQueryParameter("album_name", cleanAlbum)
                        if (track.durationMs > 0L) addQueryParameter("duration", (track.durationMs / 1000L).toString())
                    }
                    ?.build()

                if (exactUrl != null) {
                    val req = Request.Builder()
                        .url(exactUrl)
                        .header("User-Agent", "LingYingPlayer/${BuildConfig.VERSION_NAME} (Android)")
                        .get()
                        .build()
                    runCatching {
                        client.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                val body = resp.body?.string().orEmpty()
                                parseLrcLibObj(json.parseToJsonElement(body).jsonObject)?.let { item ->
                                    if (candidates.none { it.id == item.id }) candidates.add(item)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Also search LRCLIB by keywords for additional synced options
            runCatching {
                val lrcLibResults = searchLrcLibInternal(query, targetDurationSec)
                lrcLibResults.forEach { item ->
                    if (candidates.none { it.id == item.id }) {
                        candidates.add(item)
                    }
                }
            }

            // Rank: human Chinese translation + synced first, then synced, then closest duration
            candidates.sortedWith(
                compareByDescending<LyricsCandidate> { it.hasChineseTranslation && it.hasSynced }
                    .thenByDescending { it.hasSynced }
                    .thenBy {
                        if (targetDurationSec > 0.0 && it.durationSec > 0.0) abs(it.durationSec - targetDurationSec)
                        else 15.0
                    }
            )
        }
    }

    /**
     * Picks the single best online match for automatic background recognition.
     * Strongly prefers candidates that ALREADY include human-translated Chinese lyrics (tlyric).
     */
    suspend fun findBestAutoMatch(track: MediaFile): LyricsCandidate? {
        val candidates = matchOnlineLyrics(track).getOrNull().orEmpty()
        if (candidates.isEmpty()) return null
        val trackSec = track.durationMs / 1000.0

        // 1st choice: synced bilingual candidate with human Chinese translation within 10s duration
        val closeBilingual = candidates.firstOrNull { cand ->
            cand.hasChineseTranslation && cand.hasSynced &&
                (trackSec <= 0.0 || cand.durationSec <= 0.0 || abs(cand.durationSec - trackSec) <= 10.0)
        }
        if (closeBilingual != null) return closeBilingual

        // 2nd choice: synced candidate within 8s duration
        val closeSynced = candidates.firstOrNull { cand ->
            cand.hasSynced && (trackSec <= 0.0 || cand.durationSec <= 0.0 || abs(cand.durationSec - trackSec) <= 8.0)
        }
        return closeSynced
            ?: candidates.firstOrNull { it.hasChineseTranslation }
            ?: candidates.firstOrNull { it.hasSynced }
            ?: candidates.firstOrNull { it.bestLyrics.isNotBlank() }
    }

    /**
     * Directly searches online bilingual lyrics databases for human-translated Simplified Chinese lyrics
     * of a given song. If [existingRawLrc] is provided, attempts to pair the online Chinese translations
     * onto existing timestamps when durations match, or returns the full online bilingual synced LRC.
     */
    suspend fun findOnlineBilingualTranslation(
        track: MediaFile,
        existingRawLrc: String? = null
    ): OnlineBilingualMatch? = withContext(Dispatchers.IO) {
        val cleanArtist = if (track.artist == "未知歌手") "" else track.artist
        val targetSec = track.durationMs / 1000.0
        val queries = buildList {
            if (cleanArtist.isNotBlank()) add("${track.title} $cleanArtist")
            add(track.title)
        }.distinct()

        for (q in queries) {
            val found = runCatching {
                searchNetEaseBilingualInternal(
                    query = q,
                    targetTitle = track.title,
                    targetDurationSec = targetSec,
                    maxFetch = 4
                )
            }.getOrDefault(emptyList())

            val bestWithTrans = found.firstOrNull { cand ->
                cand.hasChineseTranslation &&
                    (targetSec <= 0.0 || cand.durationSec <= 0.0 || abs(cand.durationSec - targetSec) <= 12.0)
            } ?: found.firstOrNull { it.hasChineseTranslation }

            if (bestWithTrans != null && !bestWithTrans.translatedLyrics.isNullOrBlank()) {
                val mergedLrc = if (!bestWithTrans.syncedLyrics.isNullOrBlank()) {
                    bestWithTrans.syncedLyrics
                } else if (!existingRawLrc.isNullOrBlank()) {
                    mergeOriginalAndTranslatedLrc(existingRawLrc, bestWithTrans.translatedLyrics)
                } else {
                    bestWithTrans.translatedLyrics
                }
                return@withContext OnlineBilingualMatch(
                    bilingualLrc = mergedLrc,
                    originalLrc = existingRawLrc ?: bestWithTrans.bestLyrics,
                    translatedLrc = bestWithTrans.translatedLyrics,
                    trackTitle = bestWithTrans.trackName,
                    sourceLabel = "全网双语词库 · 人工中文译文"
                )
            }
        }
        null
    }

    suspend fun searchOnlineLyrics(query: String, targetDurationSec: Double = 0.0): Result<List<LyricsCandidate>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val q = query.trim()
                if (q.isBlank()) return@runCatching emptyList()
                val combined = mutableListOf<LyricsCandidate>()
                runCatching {
                    combined.addAll(searchNetEaseBilingualInternal(q, q, targetDurationSec, maxFetch = 4))
                }
                runCatching {
                    searchLrcLibInternal(q, targetDurationSec).forEach { item ->
                        if (combined.none { it.id == item.id }) combined.add(item)
                    }
                }
                combined.sortedWith(
                    compareByDescending<LyricsCandidate> { it.hasChineseTranslation && it.hasSynced }
                        .thenByDescending { it.hasSynced }
                        .thenBy {
                            if (targetDurationSec > 0.0 && it.durationSec > 0.0) abs(it.durationSec - targetDurationSec)
                            else 15.0
                        }
                )
            }
        }

    /**
     * Searches NetEase Cloud Music public web endpoints for original synced LRC + human Chinese tlyric.
     */
    private fun searchNetEaseBilingualInternal(
        query: String,
        targetTitle: String,
        targetDurationSec: Double,
        maxFetch: Int
    ): List<LyricsCandidate> {
        if (query.isBlank()) return emptyList()
        val searchUrl = "https://music.163.com/api/search/get/web".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("s", query)
            ?.addQueryParameter("type", "1")
            ?.addQueryParameter("offset", "0")
            ?.addQueryParameter("limit", "8")
            ?.build() ?: return emptyList()

        val searchReq = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", BROWSER_UA)
            .header("Referer", "https://music.163.com/")
            .get()
            .build()

        val songsJson = client.newCall(searchReq).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string().orEmpty()
            val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return emptyList()
            root["result"]?.jsonObject?.get("songs")?.jsonArray ?: return emptyList()
        }

        data class SongStub(
            val id: Long,
            val name: String,
            val artist: String,
            val album: String,
            val durationSec: Double,
            val score: Double
        )

        val normTarget = targetTitle.lowercase().replace(Regex("\\s+"), "")
        val stubs = songsJson.mapNotNull { el ->
            runCatching {
                val obj = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (name.isBlank()) return@mapNotNull null
                val artists = obj["artists"]?.jsonArray?.mapNotNull {
                    it.jsonObject["name"]?.jsonPrimitive?.contentOrNull
                }?.joinToString(" / ").orEmpty().ifBlank { "未知歌手" }
                val album = obj["album"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
                val durMs = obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
                val durSec = durMs / 1000.0
                val durPenalty = if (targetDurationSec > 0.0 && durSec > 0.0) abs(durSec - targetDurationSec) else 0.0
                val normName = name.lowercase().replace(Regex("\\s+"), "")
                val titleBonus = when {
                    normName == normTarget -> -20.0
                    normName.contains(normTarget) || normTarget.contains(normName) -> -10.0
                    else -> 0.0
                }
                SongStub(id, name, artists, album, durSec, durPenalty + titleBonus)
            }.getOrNull()
        }.sortedBy { it.score }.take(maxFetch)

        val out = mutableListOf<LyricsCandidate>()
        for (stub in stubs) {
            val lyricUrl = "https://music.163.com/api/song/lyric".toHttpUrlOrNull()?.newBuilder()
                ?.addQueryParameter("id", stub.id.toString())
                ?.addQueryParameter("lv", "1")
                ?.addQueryParameter("tv", "1")
                ?.addQueryParameter("rv", "1")
                ?.build() ?: continue

            val lyricReq = Request.Builder()
                .url(lyricUrl)
                .header("User-Agent", BROWSER_UA)
                .header("Referer", "https://music.163.com/")
                .get()
                .build()

            runCatching {
                client.newCall(lyricReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string().orEmpty()
                    val root = json.parseToJsonElement(body).jsonObject
                    val origLrc = root["lrc"]?.jsonObject?.get("lyric")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val transLrc = root["tlyric"]?.jsonObject?.get("lyric")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (origLrc.isBlank()) return@use

                    val hasValidTrans = transLrc.isNotBlank() && containsChineseCharacters(transLrc)
                    val merged = if (hasValidTrans) {
                        mergeOriginalAndTranslatedLrc(origLrc, transLrc)
                    } else {
                        origLrc
                    }
                    out.add(
                        LyricsCandidate(
                            id = 9_000_000_000_000L + stub.id,
                            trackName = stub.name,
                            artistName = stub.artist,
                            albumName = stub.album,
                            durationSec = stub.durationSec,
                            syncedLyrics = merged,
                            plainLyrics = null,
                            translatedLyrics = transLrc.takeIf { hasValidTrans },
                            sourceLabel = if (hasValidTrans) "网易双语词库 · 含人工译文" else "网易云词库"
                        )
                    )
                }
            }
        }
        return out
    }

    /**
     * Merges an original synced LRC with a human-translated Chinese tlyric LRC by timestamp alignment
     * (within ±650ms tolerance) so LrcParser natively displays bilingual original + Chinese subtitles.
     */
    fun mergeOriginalAndTranslatedLrc(origLrc: String, transLrc: String): String {
        val origParsed = LrcParser.parse(origLrc, 0L)
        val transParsed = LrcParser.parse(transLrc, 0L)

        if (origParsed.lines.isEmpty()) return transLrc
        if (transParsed.lines.isEmpty()) return origLrc

        if (!origParsed.isSynced) {
            // Plain text fallback
            val sb = StringBuilder()
            origParsed.lines.forEachIndexed { idx, line ->
                sb.append(line.text).append('\n')
                transParsed.lines.getOrNull(idx)?.text?.takeIf { it.isNotBlank() }?.let {
                    sb.append(it).append('\n')
                }
            }
            return sb.toString().trim()
        }

        val transLines: List<LyricLine> = transParsed.lines
        val sb = StringBuilder()
        origParsed.lines.forEach { orig ->
            val tag = formatTimestamp(orig.timeMs)
            sb.append(tag).append(orig.text.trim()).append('\n')
            // Find closest translated line within ±650ms
            val bestTrans = transLines
                .asSequence()
                .filter { it.text.isNotBlank() && abs(it.timeMs - orig.timeMs) <= 650L }
                .minByOrNull { abs(it.timeMs - orig.timeMs) }
            if (bestTrans != null && !bestTrans.text.trim().equals(orig.text.trim(), ignoreCase = true)) {
                sb.append(tag).append(bestTrans.text.trim()).append('\n')
            }
        }
        return sb.toString().trim()
    }

    private fun searchLrcLibInternal(query: String, targetDurationSec: Double): List<LyricsCandidate> {
        if (query.isBlank()) return emptyList()
        val url = "https://lrclib.net/api/search".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("q", query)
            ?.build() ?: return emptyList()

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "LingYingPlayer/${BuildConfig.VERSION_NAME} (Android)")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("在线词库服务响应异常 (HTTP ${resp.code})")
            }
            val body = resp.body?.string().orEmpty()
            val arr = json.parseToJsonElement(body).jsonArray
            return arr.mapNotNull { el ->
                runCatching { parseLrcLibObj(el.jsonObject) }.getOrNull()
            }.filter { it.bestLyrics.isNotBlank() }
                .sortedWith(
                    compareByDescending<LyricsCandidate> { it.hasSynced }
                        .thenBy {
                            if (targetDurationSec > 0.0) abs(it.durationSec - targetDurationSec) else 0.0
                        }
                )
        }
    }

    private fun parseLrcLibObj(obj: JsonObject): LyricsCandidate? {
        val synced = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull
        val plain = obj["plainLyrics"]?.jsonPrimitive?.contentOrNull
        if (synced.isNullOrBlank() && plain.isNullOrBlank()) return null
        return LyricsCandidate(
            id = obj["id"]?.jsonPrimitive?.longOrNull ?: System.nanoTime(),
            trackName = obj["trackName"]?.jsonPrimitive?.contentOrNull ?: "未知曲目",
            artistName = obj["artistName"]?.jsonPrimitive?.contentOrNull ?: "未知歌手",
            albumName = obj["albumName"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            durationSec = obj["duration"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
            syncedLyrics = synced,
            plainLyrics = plain,
            translatedLyrics = null,
            sourceLabel = "LRCLIB 国际词库"
        )
    }

    private fun containsChineseCharacters(text: String): Boolean {
        var count = 0
        text.forEach { ch ->
            if (ch.code in 0x4E00..0x9FFF) {
                count++
                if (count >= 4) return true
            }
        }
        return false
    }

    private fun formatTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val min = safe / 60_000L
        val sec = (safe % 60_000L) / 1000L
        val centis = (safe % 1000L) / 10L
        return String.format("[%02d:%02d.%02d]", min, sec, centis)
    }

    /**
     * Mode 2: User-configured OpenAI-compatible Speech-to-Text / Lyrics Transcription API
     * (works with OpenAI Whisper, Groq Whisper v3, SiliconFlow SenseVoice, or self-hosted Whisper servers).
     */
    suspend fun transcribeAudioToLrc(
        track: MediaFile,
        apiConfig: LyricsApiConfig,
        onProgress: (String) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = apiConfig.baseUrl.trim().trimEnd('/')
            require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
                "API 地址格式无效，请以 https:// 开头"
            }
            require(apiConfig.apiKey.isNotBlank()) {
                "请先在下方填写您的 API Key"
            }

            onProgress("正在读取本地音频文件…")
            val uri = Uri.parse(track.uri)
            val maxBytes = 24 * 1024 * 1024
            if (track.sizeBytes > maxBytes.toLong()) {
                throw IllegalArgumentException(
                    "该无损音频体积 (${track.sizeBytes / (1024 * 1024)}MB) 超过语音接口 24MB 上传限制，建议使用免费在线双语词库匹配"
                )
            }
            val audioBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(32 * 1024)
                var total = 0
                while (true) {
                    val n = stream.read(buf)
                    if (n == -1) break
                    total += n
                    if (total > maxBytes) {
                        throw IllegalArgumentException(
                            "该无损音频体积超过语音接口 24MB 上传限制，建议使用免费在线双语词库匹配"
                        )
                    }
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: throw IOException("无法读取本地音频文件流")

            val ext = track.extension.lowercase().ifBlank { "mp3" }
            val safeFileName = "audio.$ext"
            val mediaType = (track.mimeType.ifBlank { "audio/$ext" }).toMediaTypeOrNull()

            val endpoint = if (baseUrl.endsWith("/audio/transcriptions")) {
                baseUrl
            } else {
                "$baseUrl/audio/transcriptions"
            }

            val multipartBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", safeFileName, audioBytes.toRequestBody(mediaType))
                .addFormDataPart("model", apiConfig.model.ifBlank { "whisper-1" })
                .addFormDataPart("response_format", "verbose_json")
                .addFormDataPart("timestamp_granularities[]", "segment")

            val lang = apiConfig.language.trim()
            if (lang.isNotBlank() && !lang.equals("auto", ignoreCase = true)) {
                multipartBuilder.addFormDataPart("language", lang)
            }

            onProgress("正在通过 ${apiConfig.model.ifBlank { "Whisper" }} 识别人声与时间轴…")
            val request = Request.Builder()
                .url(endpoint)
                .header("Authorization", "Bearer ${apiConfig.apiKey.trim()}")
                .post(multipartBuilder.build())
                .build()

            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("识别接口返回错误 (HTTP ${response.code}): ${bodyStr.take(180)}")
                }
                onProgress("正在生成标准 LRC 时间轴歌词…")
                convertTranscriptionJsonToLrc(bodyStr)
            }
        }
    }

    private fun convertTranscriptionJsonToLrc(jsonString: String): String {
        val root = runCatching { json.parseToJsonElement(jsonString).jsonObject }.getOrNull()
            ?: return jsonString.trim()

        val segments: JsonArray? = root["segments"]?.let { runCatching { it.jsonArray }.getOrNull() }
        if (segments != null && segments.isNotEmpty()) {
            val sb = StringBuilder()
            segments.forEach { segEl ->
                val seg = runCatching { segEl.jsonObject }.getOrNull() ?: return@forEach
                val startSec = seg["start"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                val text = seg["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    val totalMs = (startSec * 1000.0).toLong().coerceAtLeast(0L)
                    sb.append(formatTimestamp(totalMs)).append(text).append('\n')
                }
            }
            val built = sb.toString().trim()
            if (built.isNotBlank()) return built
        }

        val plainText = root["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (plainText.isNotBlank()) return plainText
        throw IOException("接口未返回有效歌词文本")
    }

    /**
     * Mode 3: Offline deep embedded lyrics extraction (FLAC Vorbis / MP3 ID3v2 / M4A atoms / sibling LRC).
     */
    suspend fun extractOfflineLyrics(track: MediaFile): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!track.lrcUri.isNullOrBlank()) {
                val fromLrc = LrcParser.readLrcFromUri(context, track.lrcUri)
                if (!fromLrc.isNullOrBlank()) return@runCatching fromLrc
            }
            val embedded = LrcParser.extractEmbeddedLyrics(context, track.uri)
            if (!embedded.isNullOrBlank()) return@runCatching embedded
            throw IOException("本地音频内未检测到内嵌歌词标签或同名 .lrc 文件")
        }
    }

    companion object {
        private const val BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
