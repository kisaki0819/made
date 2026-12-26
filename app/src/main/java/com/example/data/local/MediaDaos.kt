package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ScannedMediaDao {
    @Query("SELECT * FROM scanned_media WHERE mediaType = 'AUDIO' ORDER BY dateAddedSec DESC")
    fun observeAllAudio(): Flow<List<ScannedMediaEntity>>

    @Query("SELECT * FROM scanned_media WHERE mediaType = 'VIDEO' ORDER BY dateAddedSec DESC")
    fun observeAllVideos(): Flow<List<ScannedMediaEntity>>

    @Query("SELECT * FROM scanned_media")
    fun observeAllMedia(): Flow<List<ScannedMediaEntity>>

    @Query("SELECT * FROM scanned_media WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): ScannedMediaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ScannedMediaEntity>)

    @Query("DELETE FROM scanned_media WHERE source = 'MEDIASTORE' AND mediaType = :mediaType")
    suspend fun clearMediaStoreByType(mediaType: String)

    @Transaction
    suspend fun replaceMediaStoreItems(mediaType: String, items: List<ScannedMediaEntity>) {
        clearMediaStoreByType(mediaType)
        if (items.isNotEmpty()) {
            upsertAll(items)
        }
    }

    @Query("UPDATE scanned_media SET lrcUri = :lrcUri WHERE uri = :mediaUri")
    suspend fun updateLrcUri(mediaUri: String, lrcUri: String?)

    @Query("UPDATE scanned_media SET bitrateKbps = :bitrateKbps, sampleRateHz = :sampleRateHz WHERE uri = :mediaUri")
    suspend fun updateAudioSpecs(mediaUri: String, bitrateKbps: Int, sampleRateHz: Int)
}

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.id, p.name, p.description, p.isBuiltInFavorite, p.createdAt,
               COUNT(pi.mediaUri) AS itemCount,
               (SELECT sm.albumArtUri FROM playlist_items pi2
                INNER JOIN scanned_media sm ON sm.uri = pi2.mediaUri
                WHERE pi2.playlistId = p.id AND sm.albumArtUri IS NOT NULL
                ORDER BY pi2.sortOrder ASC LIMIT 1) AS coverUri
        FROM playlists p
        LEFT JOIN playlist_items pi ON p.id = pi.playlistId
        GROUP BY p.id
        ORDER BY p.isBuiltInFavorite DESC, p.createdAt DESC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistSummaryRow>>

    @Query("SELECT * FROM playlists WHERE isBuiltInFavorite = 1 LIMIT 1")
    suspend fun getFavoritePlaylist(): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, description = :description WHERE id = :playlistId")
    suspend fun updatePlaylist(playlistId: Long, name: String, description: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId AND isBuiltInFavorite = 0")
    suspend fun deletePlaylist(playlistId: Long)

    @Query(
        """
        SELECT sm.* FROM scanned_media sm
        INNER JOIN playlist_items pi ON sm.uri = pi.mediaUri
        WHERE pi.playlistId = :playlistId
        ORDER BY pi.sortOrder ASC, pi.addedAt DESC
        """
    )
    fun observePlaylistMedia(playlistId: Long): Flow<List<ScannedMediaEntity>>

    @Query(
        """
        SELECT pi.mediaUri FROM playlist_items pi
        INNER JOIN playlists p ON p.id = pi.playlistId
        WHERE p.isBuiltInFavorite = 1
        """
    )
    fun observeFavoriteUris(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM playlist_items WHERE playlistId = :playlistId AND mediaUri = :mediaUri)")
    suspend fun isInPlaylist(playlistId: Long, mediaUri: String): Boolean

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun getMaxSortOrder(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistItem(item: PlaylistItemEntity)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaUri = :mediaUri")
    suspend fun removePlaylistItem(playlistId: Long, mediaUri: String)

    @Query("UPDATE playlist_items SET sortOrder = :sortOrder WHERE playlistId = :playlistId AND mediaUri = :mediaUri")
    suspend fun updateItemOrder(playlistId: Long, mediaUri: String, sortOrder: Int)
}

@Dao
interface TrackLyricsDao {
    @Query("SELECT * FROM track_lyrics WHERE mediaUri = :mediaUri LIMIT 1")
    fun observeLyrics(mediaUri: String): Flow<TrackLyricsEntity?>

    @Query("SELECT * FROM track_lyrics WHERE mediaUri = :mediaUri LIMIT 1")
    suspend fun getLyrics(mediaUri: String): TrackLyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLyrics(entity: TrackLyricsEntity)

    @Query("UPDATE track_lyrics SET offsetMs = :offsetMs, updatedAt = :updatedAt WHERE mediaUri = :mediaUri")
    suspend fun updateOffset(mediaUri: String, offsetMs: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM track_lyrics WHERE mediaUri = :mediaUri")
    suspend fun deleteLyrics(mediaUri: String)
}

@Dao
interface PlayHistoryDao {
    @Query("SELECT * FROM play_history ORDER BY lastPlayedAt DESC")
    fun observeHistory(): Flow<List<PlayHistoryEntity>>

    @Query("SELECT * FROM play_history WHERE mediaUri = :mediaUri LIMIT 1")
    suspend fun getHistory(mediaUri: String): PlayHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entity: PlayHistoryEntity)
}
