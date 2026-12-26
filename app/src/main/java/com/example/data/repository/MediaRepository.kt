package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.local.CustomCategoryEntity
import com.example.data.local.CustomCategorySongEntity
import com.example.data.local.PlayHistoryEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistItemEntity
import com.example.data.local.TrackLyricsEntity
import com.example.data.scanner.LocalMediaScanner
import com.example.data.scanner.ScanBatchResult
import com.example.lyrics.LrcParser
import com.example.model.CustomSongCategory
import com.example.model.MediaFile
import com.example.model.MediaKind
import com.example.model.ParsedLyrics
import com.example.model.PlaylistSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MediaRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val scanner: LocalMediaScanner
) {
    private val mediaDao = database.scannedMediaDao()
    private val playlistDao = database.playlistDao()
    private val customCategoryDao = database.customCategoryDao()
    private val lyricsDao = database.trackLyricsDao()
    private val historyDao = database.playHistoryDao()

    val allAudio: Flow<List<MediaFile>> = combine(
        mediaDao.observeAllAudio(),
        historyDao.observeHistory()
    ) { items, history ->
        val historyMap = history.associateBy { it.mediaUri }
        items.map { entity ->
            val h = historyMap[entity.uri]
            entity.toDomain(
                lastPositionMs = h?.lastPositionMs ?: 0L,
                lastPlayedAt = h?.lastPlayedAt ?: 0L
            )
        }
    }

    val allVideos: Flow<List<MediaFile>> = combine(
        mediaDao.observeAllVideos(),
        historyDao.observeHistory()
    ) { items, history ->
        val historyMap = history.associateBy { it.mediaUri }
        items.map { entity ->
            val h = historyMap[entity.uri]
            entity.toDomain(
                lastPositionMs = h?.lastPositionMs ?: 0L,
                lastPlayedAt = h?.lastPlayedAt ?: 0L
            )
        }
    }

    val allMedia: Flow<List<MediaFile>> = combine(
        mediaDao.observeAllMedia(),
        historyDao.observeHistory()
    ) { items, history ->
        val historyMap = history.associateBy { it.mediaUri }
        items.map { entity ->
            val h = historyMap[entity.uri]
            entity.toDomain(
                lastPositionMs = h?.lastPositionMs ?: 0L,
                lastPlayedAt = h?.lastPlayedAt ?: 0L
            )
        }
    }

    val playlists: Flow<List<PlaylistSummary>> = playlistDao.observePlaylists().map { rows ->
        rows.map { row ->
            PlaylistSummary(
                id = row.id,
                name = row.name,
                description = row.description,
                itemCount = row.itemCount,
                coverUri = row.coverUri,
                isBuiltInFavorite = row.isBuiltInFavorite,
                createdAt = row.createdAt
            )
        }
    }

    val favoriteUris: Flow<Set<String>> = playlistDao.observeFavoriteUris().map { it.toSet() }

    val savedLyricsUris: Flow<Set<String>> = lyricsDao.observeSavedLyricsUris().map { it.toSet() }

    val customCategories: Flow<List<CustomSongCategory>> = customCategoryDao.observeCategories().map { rows ->
        rows.map { row ->
            CustomSongCategory(
                id = row.id,
                name = row.name,
                description = row.description,
                colorIndex = row.colorIndex,
                songCount = row.songCount,
                coverUri = row.coverUri,
                createdAt = row.createdAt
            )
        }
    }

    /** Maps mediaUri -> Set of customCategoryIds assigned to that song */
    val songCategoryIdsMap: Flow<Map<String, Set<Long>>> = customCategoryDao.observeAllCategoryLinks().map { links ->
        links.groupBy({ it.mediaUri }, { it.categoryId }).mapValues { it.value.toSet() }
    }

    fun observePlaylistItems(playlistId: Long): Flow<List<MediaFile>> = combine(
        playlistDao.observePlaylistMedia(playlistId),
        historyDao.observeHistory()
    ) { items, history ->
        val historyMap = history.associateBy { it.mediaUri }
        items.map { entity ->
            val h = historyMap[entity.uri]
            entity.toDomain(
                lastPositionMs = h?.lastPositionMs ?: 0L,
                lastPlayedAt = h?.lastPlayedAt ?: 0L
            )
        }
    }

    suspend fun ensureBuiltInPlaylists() = withContext(Dispatchers.IO) {
        if (playlistDao.getFavoritePlaylist() == null) {
            playlistDao.insertPlaylist(
                PlaylistEntity(
                    name = "我喜欢的音乐",
                    description = "收藏的无损佳作与心爱曲目",
                    isBuiltInFavorite = true
                )
            )
        }
        if (customCategoryDao.countCategories() == 0) {
            val defaults = listOf(
                CustomCategoryEntity(name = "外语精选", description = "英/日/韩等外语佳作与双语歌词曲目", colorIndex = 0),
                CustomCategoryEntity(name = "深夜助眠", description = "舒缓轻柔、适合睡前聆听的氛围音乐", colorIndex = 4),
                CustomCategoryEntity(name = "通勤活力", description = "节奏明快、提神醒脑的随行歌单", colorIndex = 1),
                CustomCategoryEntity(name = "纯音器乐", description = "影视原声、钢琴与无损发烧器乐", colorIndex = 2)
            )
            defaults.forEach { customCategoryDao.insertCategory(it) }
        }
    }

    // Custom Song Category CRUD
    suspend fun createCustomCategory(name: String, description: String = "", colorIndex: Int = 0): Long =
        withContext(Dispatchers.IO) {
            customCategoryDao.insertCategory(
                CustomCategoryEntity(
                    name = name.trim(),
                    description = description.trim(),
                    colorIndex = colorIndex
                )
            )
        }

    suspend fun updateCustomCategory(categoryId: Long, name: String, description: String, colorIndex: Int) =
        withContext(Dispatchers.IO) {
            customCategoryDao.updateCategory(categoryId, name.trim(), description.trim(), colorIndex)
        }

    suspend fun deleteCustomCategory(categoryId: Long) = withContext(Dispatchers.IO) {
        customCategoryDao.deleteCategory(categoryId)
    }

    suspend fun setSongCategories(mediaUri: String, categoryIds: Set<Long>) = withContext(Dispatchers.IO) {
        customCategoryDao.replaceSongCategories(mediaUri, categoryIds)
    }

    suspend fun addSongsToCategory(categoryId: Long, mediaUris: List<String>) = withContext(Dispatchers.IO) {
        mediaUris.forEach { uri ->
            customCategoryDao.insertSongLink(CustomCategorySongEntity(categoryId = categoryId, mediaUri = uri))
        }
    }

    suspend fun removeSongFromCategory(categoryId: Long, mediaUri: String) = withContext(Dispatchers.IO) {
        customCategoryDao.removeSongLink(categoryId, mediaUri)
    }

    suspend fun scanDeviceMediaStore(
        filterShortAudio: Boolean,
        onProgress: (String) -> Unit = {}
    ): ScanBatchResult = withContext(Dispatchers.IO) {
        val result = scanner.scanMediaStore(filterShortAudio, onProgress)
        mediaDao.replaceMediaStoreItems(MediaKind.AUDIO.name, result.audioItems)
        mediaDao.replaceMediaStoreItems(MediaKind.VIDEO.name, result.videoItems)
        result
    }

    suspend fun scanSafFolder(
        treeUri: Uri,
        onProgress: (String) -> Unit = {}
    ): ScanBatchResult = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val result = scanner.scanSafFolder(treeUri, onProgress)
        if (result.audioItems.isNotEmpty()) mediaDao.upsertAll(result.audioItems)
        if (result.videoItems.isNotEmpty()) mediaDao.upsertAll(result.videoItems)
        result
    }

    suspend fun importFiles(uris: List<Uri>): ScanBatchResult = withContext(Dispatchers.IO) {
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        val result = scanner.importFileUris(uris)
        if (result.audioItems.isNotEmpty()) mediaDao.upsertAll(result.audioItems)
        if (result.videoItems.isNotEmpty()) mediaDao.upsertAll(result.videoItems)
        result
    }

    // Playlist Management
    suspend fun createPlaylist(name: String, description: String = ""): Long = withContext(Dispatchers.IO) {
        playlistDao.insertPlaylist(
            PlaylistEntity(name = name.trim(), description = description.trim())
        )
    }

    suspend fun renamePlaylist(playlistId: Long, name: String, description: String = "") = withContext(Dispatchers.IO) {
        playlistDao.updatePlaylist(playlistId, name.trim(), description.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addToPlaylist(playlistId: Long, mediaUris: List<String>) = withContext(Dispatchers.IO) {
        var order = playlistDao.getMaxSortOrder(playlistId) + 1
        mediaUris.forEach { uri ->
            playlistDao.insertPlaylistItem(
                PlaylistItemEntity(
                    playlistId = playlistId,
                    mediaUri = uri,
                    sortOrder = order++
                )
            )
        }
    }

    suspend fun removeFromPlaylist(playlistId: Long, mediaUri: String) = withContext(Dispatchers.IO) {
        playlistDao.removePlaylistItem(playlistId, mediaUri)
    }

    suspend fun reorderPlaylistItems(playlistId: Long, orderedUris: List<String>) = withContext(Dispatchers.IO) {
        orderedUris.forEachIndexed { index, uri ->
            playlistDao.updateItemOrder(playlistId, uri, index)
        }
    }

    suspend fun toggleFavorite(mediaUri: String): Boolean = withContext(Dispatchers.IO) {
        ensureBuiltInPlaylists()
        val favPlaylist = playlistDao.getFavoritePlaylist() ?: return@withContext false
        val exists = playlistDao.isInPlaylist(favPlaylist.id, mediaUri)
        if (exists) {
            playlistDao.removePlaylistItem(favPlaylist.id, mediaUri)
            false
        } else {
            val nextOrder = playlistDao.getMaxSortOrder(favPlaylist.id) + 1
            playlistDao.insertPlaylistItem(
                PlaylistItemEntity(favPlaylist.id, mediaUri, nextOrder)
            )
            true
        }
    }

    // Playback History & Resume Position
    suspend fun recordPlaybackProgress(mediaUri: String, positionMs: Long) = withContext(Dispatchers.IO) {
        val existing = historyDao.getHistory(mediaUri)
        historyDao.upsertHistory(
            PlayHistoryEntity(
                mediaUri = mediaUri,
                lastPositionMs = positionMs.coerceAtLeast(0L),
                playCount = (existing?.playCount ?: 0) + if (existing == null) 1 else 0,
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordPlayStarted(mediaUri: String) = withContext(Dispatchers.IO) {
        val existing = historyDao.getHistory(mediaUri)
        historyDao.upsertHistory(
            PlayHistoryEntity(
                mediaUri = mediaUri,
                lastPositionMs = existing?.lastPositionMs ?: 0L,
                playCount = (existing?.playCount ?: 0) + 1,
                lastPlayedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateAudioSpecs(mediaUri: String, bitrateKbps: Int, sampleRateHz: Int) = withContext(Dispatchers.IO) {
        if (bitrateKbps > 0 || sampleRateHz > 0) {
            mediaDao.updateAudioSpecs(mediaUri, bitrateKbps, sampleRateHz)
        }
    }

    // Lyrics Loading & Persistence
    suspend fun getSavedLyricsUris(): Set<String> = withContext(Dispatchers.IO) {
        lyricsDao.getSavedLyricsUris().toSet()
    }

    suspend fun getRawLyricsForTrack(mediaFile: MediaFile): String? = withContext(Dispatchers.IO) {
        val saved = lyricsDao.getLyrics(mediaFile.uri)
        if (saved != null && saved.lrcContent.isNotBlank()) return@withContext saved.lrcContent

        val lrcUri = mediaFile.lrcUri
        if (!lrcUri.isNullOrBlank()) {
            val raw = LrcParser.readLrcFromUri(context, lrcUri)
            if (!raw.isNullOrBlank()) return@withContext raw
        }

        val embedded = LrcParser.extractEmbeddedLyrics(context, mediaFile.uri)
        if (!embedded.isNullOrBlank()) return@withContext embedded

        null
    }

    suspend fun loadLyricsForTrack(mediaFile: MediaFile): ParsedLyrics = withContext(Dispatchers.IO) {
        val saved = lyricsDao.getLyrics(mediaFile.uri)
        if (saved != null && saved.lrcContent.isNotBlank()) {
            return@withContext LrcParser.parse(saved.lrcContent, saved.offsetMs)
        }

        val lrcUri = mediaFile.lrcUri
        if (!lrcUri.isNullOrBlank()) {
            val raw = LrcParser.readLrcFromUri(context, lrcUri)
            if (!raw.isNullOrBlank()) {
                return@withContext LrcParser.parse(raw, 0L)
            }
        }

        val embedded = LrcParser.extractEmbeddedLyrics(context, mediaFile.uri)
        if (!embedded.isNullOrBlank()) {
            return@withContext LrcParser.parse(embedded, 0L)
        }

        ParsedLyrics()
    }

    suspend fun importLrcFileForTrack(mediaUri: String, lrcFileUri: Uri): ParsedLyrics = withContext(Dispatchers.IO) {
        val raw = LrcParser.readLrcFromUri(context, lrcFileUri.toString()).orEmpty()
        if (raw.isNotBlank()) {
            val existingOffset = lyricsDao.getLyrics(mediaUri)?.offsetMs ?: 0L
            lyricsDao.saveLyrics(
                TrackLyricsEntity(
                    mediaUri = mediaUri,
                    lrcContent = raw,
                    offsetMs = existingOffset
                )
            )
            mediaDao.updateLrcUri(mediaUri, lrcFileUri.toString())
            LrcParser.parse(raw, existingOffset)
        } else {
            ParsedLyrics()
        }
    }

    suspend fun saveManualLyrics(mediaUri: String, rawLrc: String, offsetMs: Long): ParsedLyrics = withContext(Dispatchers.IO) {
        lyricsDao.saveLyrics(
            TrackLyricsEntity(
                mediaUri = mediaUri,
                lrcContent = rawLrc,
                offsetMs = offsetMs
            )
        )
        LrcParser.parse(rawLrc, offsetMs)
    }

    suspend fun updateLyricsOffset(mediaUri: String, offsetMs: Long, rawTextFallback: String = "") = withContext(Dispatchers.IO) {
        val existing = lyricsDao.getLyrics(mediaUri)
        if (existing != null) {
            lyricsDao.updateOffset(mediaUri, offsetMs)
        } else if (rawTextFallback.isNotBlank()) {
            lyricsDao.saveLyrics(
                TrackLyricsEntity(
                    mediaUri = mediaUri,
                    lrcContent = rawTextFallback,
                    offsetMs = offsetMs
                )
            )
        }
    }
}
