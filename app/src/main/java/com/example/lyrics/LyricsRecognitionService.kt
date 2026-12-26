package com.example.lyrics

import android.content.Context
import android.net.Uri
import com.example.model.LyricsApiConfig
import com.example.model.LyricsCandidate
import com.example.model.MediaFile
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

class LyricsRecognitionService(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    /**
     * Mode 1: Free online synchronized LRC matching via LRCLIB public API (no API key needed).
     */
    suspend fun matchOnlineLyrics(track: MediaFile): Result<List<LyricsCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val candidates = mutableListOf<LyricsCandidate>()
            val cleanArtist = if (track.artist == "未知歌手") "" else track.artist
            val cleanAlbum = if (track.album == "未知专辑") "" else track.album

            // 1. Try exact metadata match first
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
                        .header("User-Agent", "LingYingPlayer/3.0 (Android)")
                        .get()
                        .build()
                    runCatching {
                        client.newCall(req).execute().use { resp ->
                            if (resp.isSuccessful) {
                                val body = resp.body?.string().orEmpty()
                                parseCandidateObj(json.parseToJsonElement(body).jsonObject)?.let {
                                    candidates.add(it)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Also search by keywords to provide alternative synced candidates
            val query = listOf(track.title, cleanArtist).filter { it.isNotBlank() }.joinToString(" ")
            val searchResults = searchOnlineLyricsInternal(query, track.durationMs / 1000.0)
            searchResults.forEach { item ->
                if (candidates.none { it.id == item.id }) {
                    candidates.add(item)
                }
            }
            candidates
        }
    }

    /**
     * Picks the single best online match for automatic background recognition.
     * Prefers synced LRC whose duration is within 8 seconds of the local track.
     */
    suspend fun findBestAutoMatch(track: MediaFile): LyricsCandidate? {
        val candidates = matchOnlineLyrics(track).getOrNull().orEmpty()
        if (candidates.isEmpty()) return null
        val trackSec = track.durationMs / 1000.0
        val closeSynced = candidates.firstOrNull { cand ->
            cand.hasSynced && (trackSec <= 0.0 || cand.durationSec <= 0.0 || abs(cand.durationSec - trackSec) <= 8.0)
        }
        return closeSynced
            ?: candidates.firstOrNull { it.hasSynced }
            ?: candidates.firstOrNull { it.bestLyrics.isNotBlank() }
    }

    suspend fun searchOnlineLyrics(query: String, targetDurationSec: Double = 0.0): Result<List<LyricsCandidate>> =
        withContext(Dispatchers.IO) {
            runCatching { searchOnlineLyricsInternal(query.trim(), targetDurationSec) }
        }

    private fun searchOnlineLyricsInternal(query: String, targetDurationSec: Double): List<LyricsCandidate> {
        if (query.isBlank()) return emptyList()
        val url = "https://lrclib.net/api/search".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("q", query)
            ?.build() ?: return emptyList()

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "LingYingPlayer/3.0 (Android)")
            .get()
            .build()

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("在线词库服务响应异常 (HTTP ${resp.code})")
            }
            val body = resp.body?.string().orEmpty()
            val arr = json.parseToJsonElement(body).jsonArray
            return arr.mapNotNull { el ->
                runCatching { parseCandidateObj(el.jsonObject) }.getOrNull()
            }.filter { it.bestLyrics.isNotBlank() }
                .sortedWith(
                    compareByDescending<LyricsCandidate> { it.hasSynced }
                        .thenBy {
                            if (targetDurationSec > 0.0) abs(it.durationSec - targetDurationSec) else 0.0
                        }
                )
        }
    }

    private fun parseCandidateObj(obj: JsonObject): LyricsCandidate? {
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
            plainLyrics = plain
        )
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
            val maxBytes = 24 * 1024 * 1024 // 24MB standard transcription API limit
            val audioBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val data = stream.readBytes()
                if (data.size > maxBytes) {
                    throw IllegalArgumentException(
                        "该无损音频体积 (${data.size / (1024 * 1024)}MB) 超过语音接口 24MB 上传限制，建议使用上方免费在线词库匹配"
                    )
                }
                data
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
                .addFormDataPart(
                    "file",
                    safeFileName,
                    audioBytes.toRequestBody(mediaType)
                )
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
                    val min = totalMs / 60_000L
                    val sec = (totalMs % 60_000L) / 1000L
                    val centis = (totalMs % 1000L) / 10L
                    sb.append(String.format("[%02d:%02d.%02d]%s\n", min, sec, centis, text))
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
}
