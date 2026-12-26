package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.model.MediaFile
import com.example.model.MediaKind

@Entity(tableName = "scanned_media")
data class ScannedMediaEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val mimeType: String,
    val extension: String,
    val isLossless: Boolean,
    val mediaType: String, // "AUDIO" or "VIDEO"
    val width: Int = 0,
    val height: Int = 0,
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val albumArtUri: String? = null,
    val lrcUri: String? = null,
    val source: String = "MEDIASTORE"
) {
    fun toDomain(lastPositionMs: Long = 0L, lastPlayedAt: Long = 0L): MediaFile = MediaFile(
        uri = uri,
        title = title,
        artist = artist,
        album = album,
        folderName = folderName,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        dateAddedSec = dateAddedSec,
        mimeType = mimeType,
        extension = extension,
        isLossless = isLossless,
        kind = if (mediaType == MediaKind.VIDEO.name) MediaKind.VIDEO else MediaKind.AUDIO,
        width = width,
        height = height,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        albumArtUri = albumArtUri,
        lrcUri = lrcUri,
        source = source,
        lastPositionMs = lastPositionMs,
        lastPlayedAt = lastPlayedAt
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val isBuiltInFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "mediaUri"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("mediaUri")]
)
data class PlaylistItemEntity(
    val playlistId: Long,
    val mediaUri: String,
    val sortOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_categories")
data class CustomCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val colorIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "custom_category_songs",
    primaryKeys = ["categoryId", "mediaUri"],
    foreignKeys = [
        ForeignKey(
            entity = CustomCategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("categoryId"), Index("mediaUri")]
)
data class CustomCategorySongEntity(
    val categoryId: Long,
    val mediaUri: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "track_lyrics")
data class TrackLyricsEntity(
    @PrimaryKey val mediaUri: String,
    val lrcContent: String,
    val offsetMs: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey val mediaUri: String,
    val lastPositionMs: Long = 0L,
    val playCount: Int = 1,
    val lastPlayedAt: Long = System.currentTimeMillis()
)

data class PlaylistSummaryRow(
    val id: Long,
    val name: String,
    val description: String,
    val isBuiltInFavorite: Boolean,
    val createdAt: Long,
    val itemCount: Int,
    val coverUri: String?
)

data class CustomCategorySummaryRow(
    val id: Long,
    val name: String,
    val description: String,
    val colorIndex: Int,
    val createdAt: Long,
    val songCount: Int,
    val coverUri: String?
)
