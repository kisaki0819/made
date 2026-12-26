package com.example.lyrics

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.BuildConfig
import com.example.model.LyricLine
import com.example.model.LyricsApiConfig
import com.example.model.LyricsCandidate
import com.example.model.MediaFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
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

    // Fast client for parallel multi-platform music lyrics & translations
    private val fastClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // Longer-timeout client for audio file upload speech-to-text API
    private val uploadClient = OkHttpClient.Builder()
        .connectTimeout(18, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    /**
     * Mode 1: Parallel multi-platform synchronized & bilingual lyrics aggregation:
     * 1. 网易云音乐 (NetEase Cloud Music: POST cloudsearch/pc + song/lyric lv=-1&tv=-1 -> official human tlyric!)
     * 2. QQ 音乐 (QQ Music: musicu.fcg DoSearchForQQMusicDesktop + fcg_query_lyric_new.fcg -> official human trans!)
     * 3. 酷狗音乐 (KuGou Music: lyrics.kugou.com/search + download)
     * 4. 酷我音乐 (KuWo Music: songinfoandlrc)
     * 5. LRCLIB 国际词库 (exact + search)
     * Candidates with real human Simplified Chinese translations are ranked at the very top.
     */
    suspend fun matchOnlineLyrics(track: MediaFile): Result<List<LyricsCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val (cleanTitle, cleanArtist) = cleanTrackTitleAndArtist(track.title, track.artist)
            val cleanAlbum = if (track.album == "未知专辑") "" else track.album.trim()
            val targetDurationSec = track.durationMs / 1000.0
            val primaryQuery = listOf(cleanTitle, cleanArtist).filter { it.isNotBlank() }.joinToString(" ")
                .ifBlank { track.title.trim() }

            val allResults = coroutineScope {
                val netEaseJob = async {
                    runCatching {
                        val first = searchNetEaseBilingualInternal(primaryQuery, cleanTitle, targetDurationSec, maxFetch = 4)
                        if (first.any { it.hasChineseTranslation } || cleanTitle == primaryQuery) {
                            first
                        } else {
                            val titleOnly = searchNetEaseBilingualInternal(cleanTitle, cleanTitle, targetDurationSec, maxFetch = 3)
                            (first + titleOnly).distinctBy { it.id }
                        }
                    }.getOrDefault(emptyList())
                }

                val qqJob = async {
                    runCatching {
                        val first = searchQqMusicBilingualInternal(primaryQuery, cleanTitle, targetDurationSec, maxFetch = 4)
                        if (first.any { it.hasChineseTranslation } || cleanTitle == primaryQuery) {
                            first
                        } else {
                            val titleOnly = searchQqMusicBilingualInternal(cleanTitle, cleanTitle, targetDurationSec, maxFetch = 3)
                            (first + titleOnly).distinctBy { it.id }
                        }
                    }.getOrDefault(emptyList())
                }

                val kugouJob = async {
                    runCatching {
                        searchKugouLyricsInternal(primaryQuery, track.durationMs, maxFetch = 2)
                    }.getOrDefault(emptyList())
                }

                val kuwoJob = async {
                    runCatching {
                        searchKuwoLyricsInternal(primaryQuery, targetDurationSec, maxFetch = 2)
                    }.getOrDefault(emptyList())
                }

                val lrcLibJob = async {
                    runCatching {
                        val list = mutableListOf<LyricsCandidate>()
                        if (cleanArtist.isNotBlank()) {
                            fetchLrcLibExact(cleanTitle, cleanArtist, cleanAlbum, track.durationMs)?.let { list.add(it) }
                        }
                        searchLrcLibInternal(primaryQuery, targetDurationSec).forEach { item ->
                            if (list.none { it.id == item.id }) list.add(item)
                        }
                        list
                    }.getOrDefault(emptyList())
                }

                awaitAll(netEaseJob, qqJob, kugouJob, kuwoJob, lrcLibJob).flatten()
            }

            dedupeAndRankCandidates(allResults, cleanTitle, targetDurationSec)
        }
    }

    /**
     * Picks the single best online match for automatic background recognition.
     * Strongly prefers NetEase / QQ Music candidates that ALREADY include human-translated Chinese lyrics.
     */
    suspend fun findBestAutoMatch(track: MediaFile): LyricsCandidate? {
        val candidates = matchOnlineLyrics(track).getOrNull().orEmpty()
        if (candidates.isEmpty()) return null
        val trackSec = track.durationMs / 1000.0

        val closeBilingual = candidates.firstOrNull { cand ->
            cand.hasChineseTranslation && cand.hasSynced &&
                (trackSec <= 0.0 || cand.durationSec <= 0.0 || abs(cand.durationSec - trackSec) <= 12.0)
        }
        if (closeBilingual != null) return closeBilingual

        val anyBilingual = candidates.firstOrNull { it.hasChineseTranslation && it.hasSynced }
        if (anyBilingual != null) return anyBilingual

        val closeSynced = candidates.firstOrNull { cand ->
            cand.hasSynced && (trackSec <= 0.0 || cand.durationSec <= 0.0 || abs(cand.durationSec - trackSec) <= 8.0)
        }
        return closeSynced
            ?: candidates.firstOrNull { it.hasChineseTranslation }
            ?: candidates.firstOrNull { it.hasSynced }
            ?: candidates.firstOrNull { it.bestLyrics.isNotBlank() }
    }

    /**
     * Directly searches NetEase Cloud Music + QQ Music (+ KuGou/KuWo) in parallel for official/human
     * Simplified Chinese translations of a song. Fast (~0.8-1.5s) and far more natural than local LLM translation!
     */
    suspend fun findOnlineBilingualTranslation(
        track: MediaFile,
        existingRawLrc: String? = null
    ): OnlineBilingualMatch? = withContext(Dispatchers.IO) {
        val (cleanTitle, cleanArtist) = cleanTrackTitleAndArtist(track.title, track.artist)
        val targetSec = track.durationMs / 1000.0
        val queries = buildList {
            if (cleanArtist.isNotBlank()) add("$cleanTitle $cleanArtist")
            if (cleanTitle.isNotBlank()) add(cleanTitle)
            if (track.title.trim() != cleanTitle) add(track.title.trim())
        }.distinct()

        for (q in queries) {
            val found = coroutineScope {
                val ne = async {
                    runCatching {
                        searchNetEaseBilingualInternal(q, cleanTitle, targetSec, maxFetch = 5)
                    }.getOrDefault(emptyList())
                }
                val qq = async {
                    runCatching {
                        searchQqMusicBilingualInternal(q, cleanTitle, targetSec, maxFetch = 5)
                    }.getOrDefault(emptyList())
                }
                val kw = async {
                    runCatching {
                        searchKuwoLyricsInternal(q, targetSec, maxFetch = 2)
                    }.getOrDefault(emptyList())
                }
                awaitAll(ne, qq, kw).flatten()
            }

            val ranked = dedupeAndRankCandidates(found, cleanTitle, targetSec)
            val bestWithTrans = ranked.firstOrNull { cand ->
                cand.hasChineseTranslation &&
                    (targetSec <= 0.0 || cand.durationSec <= 0.0 || abs(cand.durationSec - targetSec) <= 15.0)
            } ?: ranked.firstOrNull { it.hasChineseTranslation }

            if (bestWithTrans != null && !bestWithTrans.translatedLyrics.isNullOrBlank()) {
                val mergedLrc = when {
                    !bestWithTrans.syncedLyrics.isNullOrBlank() -> bestWithTrans.syncedLyrics
                    !existingRawLrc.isNullOrBlank() -> mergeOriginalAndTranslatedLrc(existingRawLrc, bestWithTrans.translatedLyrics)
                    else -> bestWithTrans.translatedLyrics
                }
                return@withContext OnlineBilingualMatch(
                    bilingualLrc = mergedLrc,
                    originalLrc = existingRawLrc ?: bestWithTrans.bestLyrics,
                    translatedLrc = bestWithTrans.translatedLyrics,
                    trackTitle = bestWithTrans.trackName,
                    sourceLabel = bestWithTrans.sourceLabel
                )
            }
        }
        null
    }

    /**
     * Manual search across 网易云音乐 + QQ音乐 + 酷狗 + 酷我 + LRCLIB in parallel.
     * Also supports pasting a NetEase Cloud Music song link or numeric song ID directly!
     */
    suspend fun searchOnlineLyrics(query: String, targetDurationSec: Double = 0.0): Result<List<LyricsCandidate>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val q = query.trim()
                if (q.isBlank()) return@runCatching emptyList()

                // Power-user shortcut: direct NetEase song ID or link (e.g., music.163.com/#/song?id=1407551413)
                val directNetEaseId = extractNetEaseSongId(q)
                if (directNetEaseId != null) {
                    val direct = fetchNetEaseLyricById(
                        id = directNetEaseId,
                        trackName = "网易云单曲 #$directNetEaseId",
                        artistName = "网易云音乐",
                        albumName = "",
                        durationSec = targetDurationSec
                    )
                    if (direct != null) return@runCatching listOf(direct)
                }

                // Power-user shortcut: direct QQ Music songmid link (e.g., y.qq.com/n/ryqq/songDetail/003IPDsn4ZWb5H)
                val directQqMid = extractQqSongMid(q)
                if (directQqMid != null) {
                    val direct = fetchQqMusicLyricByMid(
                        songMid = directQqMid,
                        trackName = "QQ音乐单曲 $directQqMid",
                        artistName = "QQ音乐",
                        albumName = "",
                        durationSec = targetDurationSec
                    )
                    if (direct != null) return@runCatching listOf(direct)
                }

                val combined = coroutineScope {
                    val ne = async {
                        runCatching { searchNetEaseBilingualInternal(q, q, targetDurationSec, maxFetch = 5) }.getOrDefault(emptyList())
                    }
                    val qq = async {
                        runCatching { searchQqMusicBilingualInternal(q, q, targetDurationSec, maxFetch = 5) }.getOrDefault(emptyList())
                    }
                    val kg = async {
                        runCatching { searchKugouLyricsInternal(q, (targetDurationSec * 1000).toLong(), maxFetch = 2) }.getOrDefault(emptyList())
                    }
                    val kw = async {
                        runCatching { searchKuwoLyricsInternal(q, targetDurationSec, maxFetch = 2) }.getOrDefault(emptyList())
                    }
                    val lrclib = async {
                        runCatching { searchLrcLibInternal(q, targetDurationSec) }.getOrDefault(emptyList())
                    }
                    awaitAll(ne, qq, kg, kw, lrclib).flatten()
                }

                dedupeAndRankCandidates(combined, q, targetDurationSec)
            }
        }

    private fun dedupeAndRankCandidates(
        items: List<LyricsCandidate>,
        targetTitle: String,
        targetDurationSec: Double
    ): List<LyricsCandidate> {
        val normTarget = normalizeForMatch(targetTitle)
        return items
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<LyricsCandidate> { it.hasChineseTranslation && it.hasSynced }
                    .thenByDescending { it.hasChineseTranslation }
                    .thenByDescending { it.hasSynced }
                    .thenBy { cand ->
                        val normName = normalizeForMatch(cand.trackName)
                        val titlePenalty = when {
                            normTarget.isBlank() -> 0.0
                            normName == normTarget -> -12.0
                            normName.contains(normTarget) || normTarget.contains(normName) -> -6.0
                            else -> 6.0
                        }
                        val durPenalty = if (targetDurationSec > 0.0 && cand.durationSec > 0.0) {
                            abs(cand.durationSec - targetDurationSec)
                        } else 12.0
                        titlePenalty + durPenalty
                    }
            )
    }

    // =========================================================================
    // Platform 1: 网易云音乐 (NetEase Cloud Music — POST cloudsearch/pc + lv=-1&tv=-1)
    // =========================================================================

    private fun searchNetEaseBilingualInternal(
        query: String,
        targetTitle: String,
        targetDurationSec: Double,
        maxFetch: Int
    ): List<LyricsCandidate> {
        if (query.isBlank()) return emptyList()

        // Try POST /api/cloudsearch/pc first (desktop client API, far less blocked), then fallback to /api/search/get/web
        val songsJson = queryNetEaseSongs("https://music.163.com/api/cloudsearch/pc", query)
            ?: queryNetEaseSongs("https://music.163.com/api/search/get/web", query)
            ?: queryNetEaseSongs("https://interface.music.163.com/api/cloudsearch/pc", query)
            ?: return emptyList()

        data class NetEaseStub(
            val id: Long,
            val name: String,
            val artist: String,
            val album: String,
            val durationSec: Double,
            val score: Double
        )

        val normTarget = normalizeForMatch(targetTitle)
        val stubs = songsJson.mapNotNull { el ->
            runCatching {
                val obj = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (name.isBlank()) return@mapNotNull null

                // cloudsearch/pc uses "ar"/"al"/"dt"; search/get/web uses "artists"/"album"/"duration"
                val artistArray = obj["ar"]?.let { runCatching { it.jsonArray }.getOrNull() }
                    ?: obj["artists"]?.let { runCatching { it.jsonArray }.getOrNull() }
                val artists = artistArray?.mapNotNull {
                    it.jsonObject["name"]?.jsonPrimitive?.contentOrNull
                }?.joinToString(" / ").orEmpty().ifBlank { "未知歌手" }

                val albumObj = obj["al"]?.let { runCatching { it.jsonObject }.getOrNull() }
                    ?: obj["album"]?.let { runCatching { it.jsonObject }.getOrNull() }
                val album = albumObj?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()

                val durMs = obj["dt"]?.jsonPrimitive?.longOrNull
                    ?: obj["duration"]?.jsonPrimitive?.longOrNull
                    ?: 0L
                val durSec = durMs / 1000.0
                val durPenalty = if (targetDurationSec > 0.0 && durSec > 0.0) abs(durSec - targetDurationSec) else 0.0
                val normName = normalizeForMatch(name)
                val titleBonus = when {
                    normTarget.isBlank() -> 0.0
                    normName == normTarget -> -20.0
                    normName.contains(normTarget) || normTarget.contains(normName) -> -10.0
                    else -> 0.0
                }
                NetEaseStub(id, name, artists, album, durSec, durPenalty + titleBonus)
            }.getOrNull()
        }.sortedBy { it.score }.take(maxFetch)

        val out = mutableListOf<LyricsCandidate>()
        for (stub in stubs) {
            fetchNetEaseLyricById(
                id = stub.id,
                trackName = stub.name,
                artistName = stub.artist,
                albumName = stub.album,
                durationSec = stub.durationSec
            )?.let { out.add(it) }
        }
        return out
    }

    private fun queryNetEaseSongs(endpoint: String, query: String): JsonArray? {
        val formBody = FormBody.Builder()
            .add("s", query)
            .add("type", "1")
            .add("offset", "0")
            .add("limit", "10")
            .add("total", "true")
            .build()

        val req = Request.Builder()
            .url(endpoint)
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://music.163.com/")
            .header("Origin", "https://music.163.com")
            .header("Cookie", NETEASE_PC_COOKIE)
            .post(formBody)
            .build()

        return runCatching {
            fastClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val songs = root["result"]?.jsonObject?.get("songs")?.jsonArray
                songs?.takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }

    private fun fetchNetEaseLyricById(
        id: Long,
        trackName: String,
        artistName: String,
        albumName: String,
        durationSec: Double
    ): LyricsCandidate? {
        val hosts = listOf(
            "https://music.163.com/api/song/lyric",
            "https://interface.music.163.com/api/song/lyric"
        )
        for (host in hosts) {
            val lyricUrl = host.toHttpUrlOrNull()?.newBuilder()
                ?.addQueryParameter("id", id.toString())
                ?.addQueryParameter("os", "pc")
                ?.addQueryParameter("lv", "-1")
                ?.addQueryParameter("kv", "-1")
                ?.addQueryParameter("tv", "-1")
                ?.addQueryParameter("rv", "-1")
                ?.build() ?: continue

            val req = Request.Builder()
                .url(lyricUrl)
                .header("User-Agent", DESKTOP_UA)
                .header("Referer", "https://music.163.com/")
                .header("Cookie", NETEASE_PC_COOKIE)
                .get()
                .build()

            val parsed = runCatching {
                fastClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    val root = json.parseToJsonElement(body).jsonObject
                    val origLrc = root["lrc"]?.jsonObject?.get("lyric")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    val transLrc = root["tlyric"]?.jsonObject?.get("lyric")?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (origLrc.isBlank()) return@use null

                    val cleanOrig = decodeHtmlEntities(origLrc)
                    val cleanTrans = decodeHtmlEntities(transLrc)
                    val hasValidTrans = cleanTrans.isNotBlank() && containsChineseCharacters(cleanTrans)
                    val merged = if (hasValidTrans) {
                        mergeOriginalAndTranslatedLrc(cleanOrig, cleanTrans)
                    } else {
                        cleanOrig
                    }
                    LyricsCandidate(
                        id = 9_000_000_000_000L + id,
                        trackName = trackName,
                        artistName = artistName,
                        albumName = albumName,
                        durationSec = durationSec,
                        syncedLyrics = merged,
                        plainLyrics = null,
                        translatedLyrics = cleanTrans.takeIf { hasValidTrans },
                        sourceLabel = if (hasValidTrans) "网易云音乐 · 官方人工译文" else "网易云音乐"
                    )
                }
            }.getOrNull()

            if (parsed != null) return parsed
        }
        return null
    }

    // =========================================================================
    // Platform 2: QQ 音乐 (QQ Music — DoSearchForQQMusicDesktop + fcg_query_lyric_new.fcg)
    // =========================================================================

    private fun searchQqMusicBilingualInternal(
        query: String,
        targetTitle: String,
        targetDurationSec: Double,
        maxFetch: Int
    ): List<LyricsCandidate> {
        if (query.isBlank()) return emptyList()

        data class QqStub(
            val mid: String,
            val id: Long,
            val name: String,
            val artist: String,
            val album: String,
            val durationSec: Double,
            val score: Double
        )

        val payload = buildJsonObject {
            put("comm", buildJsonObject {
                put("ct", JsonPrimitive(19))
                put("cv", JsonPrimitive(1873))
                put("uin", JsonPrimitive("0"))
            })
            put("music.search.SearchCgiService", buildJsonObject {
                put("method", JsonPrimitive("DoSearchForQQMusicDesktop"))
                put("module", JsonPrimitive("music.search.SearchCgiService"))
                put("param", buildJsonObject {
                    put("query", JsonPrimitive(query))
                    put("search_type", JsonPrimitive(0))
                    put("page_num", JsonPrimitive(1))
                    put("num_per_page", JsonPrimitive(10))
                    put("grp", JsonPrimitive(1))
                })
            })
        }.toString()

        val searchReq = Request.Builder()
            .url("https://u.y.qq.com/cgi-bin/musicu.fcg")
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://y.qq.com/")
            .header("Origin", "https://y.qq.com")
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        val songList: JsonArray = runCatching {
            fastClient.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                root["music.search.SearchCgiService"]?.jsonObject
                    ?.get("data")?.jsonObject
                    ?.get("body")?.jsonObject
                    ?.get("song")?.jsonObject
                    ?.get("list")?.jsonArray
            }
        }.getOrNull() ?: return emptyList()

        val normTarget = normalizeForMatch(targetTitle)
        val stubs = songList.mapNotNull { el ->
            runCatching {
                val obj = el.jsonObject
                val mid = obj["mid"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (mid.isBlank()) return@mapNotNull null
                val id = obj["id"]?.jsonPrimitive?.longOrNull ?: mid.hashCode().toLong()
                val name = obj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (name.isBlank()) return@mapNotNull null
                val artists = obj["singer"]?.jsonArray?.mapNotNull {
                    it.jsonObject["name"]?.jsonPrimitive?.contentOrNull
                }?.joinToString(" / ").orEmpty().ifBlank { "未知歌手" }
                val album = obj["album"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty()
                val durSec = (obj["interval"]?.jsonPrimitive?.intOrNull ?: 0).toDouble()
                val durPenalty = if (targetDurationSec > 0.0 && durSec > 0.0) abs(durSec - targetDurationSec) else 0.0
                val normName = normalizeForMatch(name)
                val titleBonus = when {
                    normTarget.isBlank() -> 0.0
                    normName == normTarget -> -20.0
                    normName.contains(normTarget) || normTarget.contains(normName) -> -10.0
                    else -> 0.0
                }
                QqStub(mid, id, name, artists, album, durSec, durPenalty + titleBonus)
            }.getOrNull()
        }.sortedBy { it.score }.take(maxFetch)

        val out = mutableListOf<LyricsCandidate>()
        for (stub in stubs) {
            fetchQqMusicLyricByMid(
                songMid = stub.mid,
                trackName = stub.name,
                artistName = stub.artist,
                albumName = stub.album,
                durationSec = stub.durationSec,
                numericId = stub.id
            )?.let { out.add(it) }
        }
        return out
    }

    private fun fetchQqMusicLyricByMid(
        songMid: String,
        trackName: String,
        artistName: String,
        albumName: String,
        durationSec: Double,
        numericId: Long = songMid.hashCode().toLong()
    ): LyricsCandidate? {
        val url = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("songmid", songMid)
            ?.addQueryParameter("format", "json")
            ?.addQueryParameter("nobase64", "1")
            ?.addQueryParameter("g_tk", "5381")
            ?.addQueryParameter("inCharset", "utf8")
            ?.addQueryParameter("outCharset", "utf-8")
            ?.build() ?: return null

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_UA)
            .header("Referer", "https://y.qq.com/")
            .get()
            .build()

        return runCatching {
            fastClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val rawBody = resp.body?.string().orEmpty().trim()
                // Strip optional JSONP wrapper if returned
                val jsonText = if (rawBody.startsWith("MusicJsonCallback(") && rawBody.endsWith(")")) {
                    rawBody.removePrefix("MusicJsonCallback(").removeSuffix(")")
                } else rawBody
                val root = json.parseToJsonElement(jsonText).jsonObject
                val rawOrig = root["lyric"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val rawTrans = root["trans"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (rawOrig.isBlank()) return@use null

                val origLrc = decodeHtmlEntities(decodeMaybeBase64(rawOrig))
                val transLrc = decodeHtmlEntities(decodeMaybeBase64(rawTrans))
                if (origLrc.isBlank()) return@use null

                val hasValidTrans = transLrc.isNotBlank() && containsChineseCharacters(transLrc)
                val merged = if (hasValidTrans) {
                    mergeOriginalAndTranslatedLrc(origLrc, transLrc)
                } else {
                    origLrc
                }

                LyricsCandidate(
                    id = 8_000_000_000_000L + abs(numericId),
                    trackName = trackName,
                    artistName = artistName,
                    albumName = albumName,
                    durationSec = durationSec,
                    syncedLyrics = merged,
                    plainLyrics = null,
                    translatedLyrics = transLrc.takeIf { hasValidTrans },
                    sourceLabel = if (hasValidTrans) "QQ音乐 · 官方人工译文" else "QQ音乐"
                )
            }
        }.getOrNull()
    }

    // =========================================================================
    // Platform 3: 酷狗音乐 (KuGou Music public LRC endpoint)
    // =========================================================================

    private fun searchKugouLyricsInternal(
        query: String,
        durationMs: Long,
        maxFetch: Int
    ): List<LyricsCandidate> {
        if (query.isBlank()) return emptyList()
        val searchUrl = "https://lyrics.kugou.com/search".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("ver", "1")
            ?.addQueryParameter("man", "yes")
            ?.addQueryParameter("client", "pc")
            ?.addQueryParameter("keyword", query)
            ?.apply {
                if (durationMs > 0L) addQueryParameter("duration", durationMs.toString())
            }
            ?.build() ?: return emptyList()

        val searchReq = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", DESKTOP_UA)
            .get()
            .build()

        val candidatesArr = runCatching {
            fastClient.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                json.parseToJsonElement(body).jsonObject["candidates"]?.jsonArray
            }
        }.getOrNull() ?: return emptyList()

        val out = mutableListOf<LyricsCandidate>()
        candidatesArr.take(maxFetch).forEach { el ->
            runCatching {
                val obj = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val accessKey = obj["accesskey"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (id.isBlank() || accessKey.isBlank()) return@runCatching
                val songName = obj["song"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { query }
                val singer = obj["singer"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifBlank { "未知歌手" }
                val durSec = (obj["duration"]?.jsonPrimitive?.longOrNull ?: 0L) / 1000.0

                val dlUrl = "https://lyrics.kugou.com/download".toHttpUrlOrNull()?.newBuilder()
                    ?.addQueryParameter("ver", "1")
                    ?.addQueryParameter("client", "pc")
                    ?.addQueryParameter("id", id)
                    ?.addQueryParameter("accesskey", accessKey)
                    ?.addQueryParameter("fmt", "lrc")
                    ?.addQueryParameter("charset", "utf8")
                    ?.build() ?: return@runCatching

                val dlReq = Request.Builder().url(dlUrl).header("User-Agent", DESKTOP_UA).get().build()
                fastClient.newCall(dlReq).execute().use { dlResp ->
                    if (!dlResp.isSuccessful) return@use
                    val dlBody = dlResp.body?.string().orEmpty()
                    val contentB64 = json.parseToJsonElement(dlBody).jsonObject["content"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    if (contentB64.isBlank()) return@use
                    val decoded = decodeHtmlEntities(decodeMaybeBase64(contentB64)).trim()
                    if (decoded.isBlank()) return@use
                    val parsed = LrcParser.parse(decoded, 0L)
                    val hasEmbeddedTrans = parsed.lines.count { !it.translation.isNullOrBlank() && containsChineseCharacters(it.translation) } >= 3
                    out.add(
                        LyricsCandidate(
                            id = 7_000_000_000_000L + abs(id.hashCode().toLong()),
                            trackName = songName,
                            artistName = singer,
                            albumName = "",
                            durationSec = durSec,
                            syncedLyrics = decoded,
                            plainLyrics = null,
                            translatedLyrics = decoded.takeIf { hasEmbeddedTrans },
                            sourceLabel = if (hasEmbeddedTrans) "酷狗音乐 · 双语译文" else "酷狗音乐"
                        )
                    )
                }
            }
        }
        return out
    }

    // =========================================================================
    // Platform 4: 酷我音乐 (KuWo Music public LRC endpoint)
    // =========================================================================

    private fun searchKuwoLyricsInternal(
        query: String,
        targetDurationSec: Double,
        maxFetch: Int
    ): List<LyricsCandidate> {
        if (query.isBlank()) return emptyList()
        val searchUrl = "https://search.kuwo.cn/r.s".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("all", query)
            ?.addQueryParameter("ft", "music")
            ?.addQueryParameter("rformat", "json")
            ?.addQueryParameter("encoding", "utf8")
            ?.addQueryParameter("rn", "6")
            ?.addQueryParameter("pn", "0")
            ?.build() ?: return emptyList()

        val searchReq = Request.Builder()
            .url(searchUrl)
            .header("User-Agent", DESKTOP_UA)
            .get()
            .build()

        val absList = runCatching {
            fastClient.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                // KuWo r.s occasionally uses single quotes in JSON keys; normalize if needed
                val raw = resp.body?.string().orEmpty().trim()
                val normalized = if (raw.contains("'abslist'")) raw.replace('\'', '"') else raw
                json.parseToJsonElement(normalized).jsonObject["abslist"]?.jsonArray
            }
        }.getOrNull() ?: return emptyList()

        val out = mutableListOf<LyricsCandidate>()
        absList.take(maxFetch).forEach { el ->
            runCatching {
                val obj = el.jsonObject
                val musicRid = obj["MUSICRID"]?.jsonPrimitive?.contentOrNull?.removePrefix("MUSIC_").orEmpty()
                if (musicRid.isBlank()) return@runCatching
                val songName = decodeHtmlEntities(obj["SONGNAME"]?.jsonPrimitive?.contentOrNull.orEmpty()).ifBlank { query }
                val artist = decodeHtmlEntities(obj["ARTIST"]?.jsonPrimitive?.contentOrNull.orEmpty()).ifBlank { "未知歌手" }
                val album = decodeHtmlEntities(obj["ALBUM"]?.jsonPrimitive?.contentOrNull.orEmpty())
                val durSec = obj["DURATION"]?.jsonPrimitive?.doubleOrNull ?: targetDurationSec

                val lrcUrl = "https://m.kuwo.cn/newh5/singles/songinfoandlrc".toHttpUrlOrNull()?.newBuilder()
                    ?.addQueryParameter("musicId", musicRid)
                    ?.build() ?: return@runCatching

                val lrcReq = Request.Builder()
                    .url(lrcUrl)
                    .header("User-Agent", DESKTOP_UA)
                    .header("Referer", "https://m.kuwo.cn/")
                    .get()
                    .build()

                fastClient.newCall(lrcReq).execute().use { lrcResp ->
                    if (!lrcResp.isSuccessful) return@use
                    val body = lrcResp.body?.string().orEmpty()
                    val lrcList = json.parseToJsonElement(body).jsonObject["data"]?.jsonObject?.get("lrclist")?.jsonArray
                        ?: return@use
                    if (lrcList.isEmpty()) return@use
                    val sb = StringBuilder()
                    lrcList.forEach { lineEl ->
                        val lineObj = lineEl.jsonObject
                        val timeSec = lineObj["time"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: return@forEach
                        val text = decodeHtmlEntities(lineObj["lineLyric"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty())
                        if (text.isNotBlank()) {
                            sb.append(formatTimestamp((timeSec * 1000.0).toLong())).append(text).append('\n')
                        }
                    }
                    val built = sb.toString().trim()
                    if (built.isBlank()) return@use
                    val parsed = LrcParser.parse(built, 0L)
                    val hasBilingual = parsed.lines.count { !it.translation.isNullOrBlank() && containsChineseCharacters(it.translation) } >= 3
                    out.add(
                        LyricsCandidate(
                            id = 6_000_000_000_000L + (musicRid.toLongOrNull() ?: abs(musicRid.hashCode().toLong())),
                            trackName = songName,
                            artistName = artist,
                            albumName = album,
                            durationSec = durSec,
                            syncedLyrics = built,
                            plainLyrics = null,
                            translatedLyrics = built.takeIf { hasBilingual },
                            sourceLabel = if (hasBilingual) "酷我音乐 · 双语译文" else "酷我音乐"
                        )
                    )
                }
            }
        }
        return out
    }

    // =========================================================================
    // Platform 5: LRCLIB 国际开放词库
    // =========================================================================

    private fun fetchLrcLibExact(
        title: String,
        artist: String,
        album: String,
        durationMs: Long
    ): LyricsCandidate? {
        val exactUrl = "https://lrclib.net/api/get".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("track_name", title)
            ?.addQueryParameter("artist_name", artist)
            ?.apply {
                if (album.isNotBlank()) addQueryParameter("album_name", album)
                if (durationMs > 0L) addQueryParameter("duration", (durationMs / 1000L).toString())
            }
            ?.build() ?: return null

        val req = Request.Builder()
            .url(exactUrl)
            .header("User-Agent", "LingYingPlayer/${BuildConfig.VERSION_NAME} (Android)")
            .get()
            .build()

        return runCatching {
            fastClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                parseLrcLibObj(json.parseToJsonElement(body).jsonObject)
            }
        }.getOrNull()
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

        fastClient.newCall(req).execute().use { resp ->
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

    // =========================================================================
    // Smart Timestamp-Aligned Bilingual Merger & Helpers
    // =========================================================================

    /**
     * Merges an original synced LRC with an official/human-translated Chinese LRC (NetEase tlyric / QQ trans)
     * by timestamp alignment (within ±800ms tolerance), filtering out "//" instrumental placeholders.
     */
    fun mergeOriginalAndTranslatedLrc(origLrc: String, transLrc: String): String {
        val origParsed = LrcParser.parse(origLrc, 0L)
        val transParsed = LrcParser.parse(transLrc, 0L)

        if (origParsed.lines.isEmpty()) return transLrc
        if (transParsed.lines.isEmpty()) return origLrc

        val validTransLines: List<LyricLine> = transParsed.lines.filter { line ->
            val t = line.text.trim()
            t.isNotBlank() && t != "//" && t != "/" && t != "-" && t != "—"
        }
        if (validTransLines.isEmpty()) return origLrc

        if (!origParsed.isSynced) {
            val sb = StringBuilder()
            origParsed.lines.forEachIndexed { idx, line ->
                sb.append(line.text).append('\n')
                validTransLines.getOrNull(idx)?.text?.takeIf { it.isNotBlank() }?.let {
                    sb.append(it).append('\n')
                }
            }
            return sb.toString().trim()
        }

        val usedIndices = HashSet<Int>()
        val sb = StringBuilder()
        origParsed.lines.forEach { orig ->
            val tag = formatTimestamp(orig.timeMs)
            val origText = orig.text.trim()
            sb.append(tag).append(origText).append('\n')

            // Prefer closest unused translation within ±800ms, fallback to any within ±650ms
            var bestIdx = -1
            var bestDiff = Long.MAX_VALUE
            for (i in validTransLines.indices) {
                val diff = abs(validTransLines[i].timeMs - orig.timeMs)
                val limit = if (i !in usedIndices) 800L else 450L
                if (diff <= limit && diff < bestDiff) {
                    bestDiff = diff
                    bestIdx = i
                }
            }
            if (bestIdx >= 0) {
                usedIndices.add(bestIdx)
                val trText = validTransLines[bestIdx].text.trim()
                if (trText.isNotBlank() && !trText.equals(origText, ignoreCase = true)) {
                    sb.append(tag).append(trText).append('\n')
                }
            }
        }
        return sb.toString().trim()
    }

    /**
     * Cleans noisy local filenames (e.g. "01. YOASOBI - 夜に駆ける (Official Audio) [FLAC]")
     * into crisp song title + artist tokens for high-accuracy platform search.
     */
    private fun cleanTrackTitleAndArtist(rawTitle: String, rawArtist: String): Pair<String, String> {
        var title = rawTitle.trim()
        var artist = if (rawArtist == "未知歌手" || rawArtist.equals("<unknown>", ignoreCase = true)) "" else rawArtist.trim()

        // Strip leading track numbers like "01. ", "01 - ", "1、"
        title = title.replace(Regex("""^\s*\d{1,3}\s*[.\-_、]\s*"""), "")

        // Strip common audio/video quality & release suffixes in brackets
        val noisePatterns = listOf(
            Regex("""\[[^]]*(flac|wav|ape|alac|hi-?res|24bit|16bit|96khz|48khz|mp3|320k|mq|sq|hr|无损|母带|高品)[^]]*]""", RegexOption.IGNORE_CASE),
            Regex("""\([^)]*(official\s*(video|audio|mv|lyric)|lyric\s*video|remaster(ed)?|hi-?res|flac|24bit|无损|伴奏)[^)]*\)""", RegexOption.IGNORE_CASE),
            Regex("""【[^】]*(无损|母带|高品|官方|MV|纯音乐|Hi-?Res)[^】]*】""", RegexOption.IGNORE_CASE),
            Regex("""\s*\((feat\.?|ft\.?|with)\s+[^)]+\)""", RegexOption.IGNORE_CASE)
        )
        noisePatterns.forEach { regex -> title = title.replace(regex, "") }
        title = title.replace(Regex("""\s+"""), " ").trim()

        // If artist is missing and title follows "Artist - Song Title", split cleanly!
        if (artist.isBlank() && title.contains(" - ")) {
            val parts = title.split(" - ", limit = 2).map { it.trim() }
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                artist = parts[0]
                title = parts[1]
            }
        }
        return title.ifBlank { rawTitle.trim() } to artist
    }

    private fun extractNetEaseSongId(input: String): Long? {
        val trimmed = input.trim()
        // Pure numeric NetEase song ID (6-12 digits)
        if (trimmed.matches(Regex("""^\d{6,12}$"""))) return trimmed.toLongOrNull()
        // NetEase share URL: https://music.163.com/#/song?id=1407551413 or https://y.music.163.com/m/song?id=1407551413
        if (trimmed.contains("163.com")) {
            val match = Regex("""[?&]id=(\d{5,12})""").find(trimmed)
            if (match != null) return match.groupValues[1].toLongOrNull()
        }
        return null
    }

    private fun extractQqSongMid(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.contains("y.qq.com")) {
            val match = Regex("""songDetail/([A-Za-z0-9]{10,20})""").find(trimmed)
                ?: Regex("""songmid=([A-Za-z0-9]{10,20})""").find(trimmed)
            if (match != null) return match.groupValues[1]
        }
        return null
    }

    private fun decodeMaybeBase64(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        // Already plaintext LRC if it contains timestamps like [00:
        if (trimmed.contains("[0") || trimmed.contains("[1") || trimmed.contains("[ti:") || trimmed.contains("\n")) {
            return trimmed
        }
        return runCatching {
            val bytes = Base64.decode(trimmed, Base64.DEFAULT)
            val decoded = String(bytes, Charsets.UTF_8)
            if (decoded.contains("[") || containsChineseCharacters(decoded) || decoded.contains("\n")) {
                decoded
            } else trimmed
        }.getOrDefault(trimmed)
    }

    private fun decodeHtmlEntities(text: String): String {
        if (!text.contains('&')) return text
        return text
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&quot;", "\"")
            .replace("&#34;", "\"")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&#10;", "\n")
            .replace("&#13;", "")
            .replace("&nbsp;", " ")
    }

    private fun normalizeForMatch(s: String): String =
        s.lowercase().replace(Regex("""[\s\-_()（）\[\]【】'’"“”·.,!?！？]"""), "")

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
                    "该无损音频体积 (${track.sizeBytes / (1024 * 1024)}MB) 超过语音接口 24MB 上传限制，建议使用网易云 / QQ音乐双语词库匹配"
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
                            "该无损音频体积超过语音接口 24MB 上传限制，建议使用网易云 / QQ音乐双语词库匹配"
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

            uploadClient.newCall(request).execute().use { response ->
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
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        private const val NETEASE_PC_COOKIE =
            "os=pc; osver=Microsoft-Windows-10-Professional-build-10586-64bit; appver=3.0.18.203152; channel=netease;"
    }
}
