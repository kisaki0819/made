package com.example.data.scanner

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.ScannedMediaEntity
import com.example.model.MediaKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ScanBatchResult(
    val audioItems: List<ScannedMediaEntity>,
    val videoItems: List<ScannedMediaEntity>,
    val lrcMatchedCount: Int
)

class LocalMediaScanner(private val context: Context) {

    companion object {
        private val LOSSLESS_EXTENSIONS = setOf(
            "flac", "wav", "alac", "ape", "dsf", "dff", "aiff", "aif", "wv", "pcm", "tta"
        )
        private val AUDIO_EXTENSIONS = LOSSLESS_EXTENSIONS + setOf(
            "mp3", "m4a", "aac", "ogg", "opus", "wma", "amr", "mka"
        )
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "mov", "webm", "avi", "ts", "m2ts", "flv", "m4v", "3gp", "wmv"
        )

        fun isLosslessFormat(extension: String, mimeType: String, bitrateKbps: Int): Boolean {
            val ext = extension.lowercase()
            val mime = mimeType.lowercase()
            if (ext in LOSSLESS_EXTENSIONS) return true
            if (mime.contains("flac") || mime.contains("wav") || mime.contains("alac") ||
                mime.contains("ape") || mime.contains("dsd") || mime.contains("pcm") ||
                mime.contains("aiff")
            ) {
                return true
            }
            // ALAC stored inside .m4a container typically exceeds 650 kbps
            if (ext == "m4a" && bitrateKbps >= 650) return true
            return false
        }
    }

    suspend fun scanMediaStore(
        filterShortAudio: Boolean,
        onProgress: (String) -> Unit = {}
    ): ScanBatchResult = withContext(Dispatchers.IO) {
        onProgress("正在索引本地歌词文件…")
        val lrcMap = queryLrcFilesFromMediaStore()

        onProgress("正在扫描本地无损与高解析音频…")
        val audioList = queryAudioFromMediaStore(filterShortAudio, lrcMap)

        onProgress("正在扫描本地原画视频…")
        val videoList = queryVideoFromMediaStore()

        val lrcMatched = audioList.count { !it.lrcUri.isNullOrBlank() }
        ScanBatchResult(
            audioItems = audioList,
            videoItems = videoList,
            lrcMatchedCount = lrcMatched
        )
    }

    private fun queryLrcFilesFromMediaStore(): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME
        )
        val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%.lrc")
        runCatching {
            context.contentResolver.query(uri, projection, selection, args, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: continue
                    val stem = displayName.substringBeforeLast('.').lowercase().trim()
                    if (stem.isNotEmpty()) {
                        val contentUri = ContentUris.withAppendedId(uri, id).toString()
                        map[stem] = contentUri
                    }
                }
            }
        }
        return map
    }

    private fun queryAudioFromMediaStore(
        filterShortAudio: Boolean,
        lrcMap: Map<String, String>
    ): List<ScannedMediaEntity> {
        val results = mutableListOf<ScannedMediaEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
            projectionList.add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projectionList.add(MediaStore.Audio.Media.BITRATE)
        }

        val selection = if (filterShortAudio) {
            "${MediaStore.Audio.Media.DURATION} >= 10000"
        } else {
            null
        }

        runCatching {
            context.contentResolver.query(
                collection,
                projectionList.toTypedArray(),
                selection,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else -1
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1

                while (cursor.moveToNext()) {
                    if (idCol < 0) continue
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol).orEmpty() else ""
                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                    val title = rawTitle.ifBlank { displayName.substringBeforeLast('.').ifBlank { "未知曲目" } }
                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol).orEmpty() else ""
                    val artist = if (rawArtist.isBlank() || rawArtist.equals("<unknown>", true)) "未知歌手" else rawArtist
                    val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol).orEmpty() else ""
                    val album = if (rawAlbum.isBlank() || rawAlbum.equals("<unknown>", true)) "未知专辑" else rawAlbum
                    val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else -1L
                    val duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val dateAdded = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else "audio/*"

                    val ext = displayName.substringAfterLast('.', "").lowercase()
                        .ifBlank { mime.substringAfter('/', "").lowercase() }

                    val rawBitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0
                    val bitrateKbps = if (rawBitrate > 1000) rawBitrate / 1000 else {
                        if (duration > 0 && size > 0) ((size * 8) / duration).toInt() else 0
                    }

                    val bucket = if (bucketCol >= 0) cursor.getString(bucketCol).orEmpty() else ""
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""
                    val folder = bucket.ifBlank {
                        relPath.trimEnd('/').substringAfterLast('/').ifBlank { "设备音乐" }
                    }

                    val albumArtUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId
                        ).toString()
                    } else null

                    val stem = displayName.substringBeforeLast('.').lowercase().trim()
                    val matchedLrc = lrcMap[stem] ?: lrcMap[title.lowercase().trim()]

                    results.add(
                        ScannedMediaEntity(
                            uri = contentUri.toString(),
                            title = title,
                            artist = artist,
                            album = album,
                            folderName = folder,
                            durationMs = duration,
                            sizeBytes = size,
                            dateAddedSec = dateAdded,
                            mimeType = mime,
                            extension = ext,
                            isLossless = isLosslessFormat(ext, mime, bitrateKbps),
                            mediaType = MediaKind.AUDIO.name,
                            bitrateKbps = bitrateKbps,
                            albumArtUri = albumArtUri,
                            lrcUri = matchedLrc,
                            source = "MEDIASTORE"
                        )
                    )
                }
            }
        }
        return results
    }

    private fun queryVideoFromMediaStore(): List<ScannedMediaEntity> {
        val results = mutableListOf<ScannedMediaEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projectionList = mutableListOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.MIME_TYPE,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projectionList.add(MediaStore.Video.Media.BITRATE)
        }

        runCatching {
            context.contentResolver.query(
                collection,
                projectionList.toTypedArray(),
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndex(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Video.Media.TITLE)
                val durationCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val displayNameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Video.Media.BITRATE)
                } else -1

                while (cursor.moveToNext()) {
                    if (idCol < 0) continue
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol).orEmpty() else ""
                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else ""
                    val title = rawTitle.ifBlank { displayName.substringBeforeLast('.').ifBlank { "未知视频" } }
                    val duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val dateAdded = if (dateCol >= 0) cursor.getLong(dateCol) else 0L
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else "video/*"
                    val width = if (widthCol >= 0) cursor.getInt(widthCol) else 0
                    val height = if (heightCol >= 0) cursor.getInt(heightCol) else 0
                    val folder = if (bucketCol >= 0) {
                        cursor.getString(bucketCol).orEmpty().ifBlank { "本地视频" }
                    } else "本地视频"
                    val ext = displayName.substringAfterLast('.', "").lowercase()
                        .ifBlank { mime.substringAfter('/', "").lowercase() }
                    val rawBitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0
                    val bitrateKbps = if (rawBitrate > 1000) rawBitrate / 1000 else {
                        if (duration > 0 && size > 0) ((size * 8) / duration).toInt() else 0
                    }

                    results.add(
                        ScannedMediaEntity(
                            uri = contentUri.toString(),
                            title = title,
                            artist = folder,
                            album = folder,
                            folderName = folder,
                            durationMs = duration,
                            sizeBytes = size,
                            dateAddedSec = dateAdded,
                            mimeType = mime,
                            extension = ext,
                            isLossless = maxOf(width, height) >= 1920 || ext == "mkv" || ext == "mov",
                            mediaType = MediaKind.VIDEO.name,
                            width = width,
                            height = height,
                            bitrateKbps = bitrateKbps,
                            albumArtUri = contentUri.toString(),
                            source = "MEDIASTORE"
                        )
                    )
                }
            }
        }
        return results
    }

    suspend fun scanSafFolder(
        treeUri: Uri,
        onProgress: (String) -> Unit = {}
    ): ScanBatchResult = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext ScanBatchResult(emptyList(), emptyList(), 0)

        val audioFiles = mutableListOf<Pair<DocumentFile, String>>()
        val videoFiles = mutableListOf<Pair<DocumentFile, String>>()
        val lrcByStem = mutableMapOf<String, String>()

        fun walk(dir: DocumentFile, folderLabel: String, depth: Int) {
            if (depth > 6) return
            dir.listFiles().forEach { file ->
                if (file.isDirectory) {
                    walk(file, file.name ?: folderLabel, depth + 1)
                } else if (file.isFile) {
                    val name = file.name.orEmpty()
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val mime = file.type.orEmpty().lowercase()
                    when {
                        ext == "lrc" -> {
                            lrcByStem[name.substringBeforeLast('.').lowercase().trim()] = file.uri.toString()
                        }
                        ext in AUDIO_EXTENSIONS || mime.startsWith("audio/") -> {
                            audioFiles.add(file to folderLabel)
                        }
                        ext in VIDEO_EXTENSIONS || mime.startsWith("video/") -> {
                            videoFiles.add(file to folderLabel)
                        }
                    }
                }
            }
        }

        val rootLabel = root.name ?: "自定义目录"
        onProgress("正在深度遍历目录：$rootLabel…")
        walk(root, rootLabel, 0)

        val scannedAudio = audioFiles.mapIndexed { idx, (file, folder) ->
            if (idx % 5 == 0) onProgress("解析音频 (${idx + 1}/${audioFiles.size})…")
            extractEntityFromDocument(file, folder, MediaKind.AUDIO, lrcByStem)
        }
        val scannedVideo = videoFiles.mapIndexed { idx, (file, folder) ->
            if (idx % 3 == 0) onProgress("解析视频 (${idx + 1}/${videoFiles.size})…")
            extractEntityFromDocument(file, folder, MediaKind.VIDEO, emptyMap())
        }

        ScanBatchResult(
            audioItems = scannedAudio,
            videoItems = scannedVideo,
            lrcMatchedCount = scannedAudio.count { !it.lrcUri.isNullOrBlank() }
        )
    }

    suspend fun importFileUris(uris: List<Uri>): ScanBatchResult = withContext(Dispatchers.IO) {
        val audio = mutableListOf<ScannedMediaEntity>()
        val video = mutableListOf<ScannedMediaEntity>()
        for (uri in uris) {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val name = queryDisplayName(uri) ?: uri.lastPathSegment ?: "导入媒体"
            val ext = name.substringAfterLast('.', "").lowercase()
            val isVideo = mime.startsWith("video/") || ext in VIDEO_EXTENSIONS
            val isAudio = !isVideo && (mime.startsWith("audio/") || ext in AUDIO_EXTENSIONS)
            if (isVideo || isAudio) {
                val entity = extractEntityFromUri(
                    uri = uri,
                    displayName = name,
                    sizeBytes = querySize(uri),
                    mimeType = mime.ifBlank { if (isVideo) "video/*" else "audio/*" },
                    folderName = "手动导入",
                    kind = if (isVideo) MediaKind.VIDEO else MediaKind.AUDIO,
                    lrcUri = null
                )
                if (isVideo) video.add(entity) else audio.add(entity)
            }
        }
        ScanBatchResult(audio, video, 0)
    }

    suspend fun resolveExternalMedia(
        uri: Uri,
        explicitMimeType: String? = null
    ): com.example.model.MediaFile? = withContext(Dispatchers.IO) {
        val scheme = uri.scheme?.lowercase()
        if (scheme != "content" && scheme != "file") return@withContext null

        val resolvedMime = explicitMimeType?.takeIf { it.isNotBlank() && it != "*/*" }
            ?: runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
        val mime = resolvedMime.lowercase()
        val name = queryDisplayName(uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "外部媒体"
        val ext = name.substringAfterLast('.', "").lowercase()

        val isVideo = mime.startsWith("video/") || ext in VIDEO_EXTENSIONS
        val isAudio = !isVideo && (
            mime.startsWith("audio/") ||
                mime in setOf("application/ogg", "application/x-ogg", "application/flac") ||
                ext in AUDIO_EXTENSIONS
            )
        if (!isVideo && !isAudio) return@withContext null

        val kind = if (isVideo) MediaKind.VIDEO else MediaKind.AUDIO
        val entity = extractEntityFromUri(
            uri = uri,
            displayName = name,
            sizeBytes = querySize(uri),
            mimeType = mime.ifBlank { if (isVideo) "video/*" else "audio/*" },
            folderName = "外部打开",
            kind = kind,
            lrcUri = null
        ).copy(source = "EXTERNAL")
        entity.toDomain()
    }

    private fun extractEntityFromDocument(
        doc: DocumentFile,
        folderName: String,
        kind: MediaKind,
        lrcMap: Map<String, String>
    ): ScannedMediaEntity {
        val name = doc.name ?: "未知文件"
        val stem = name.substringBeforeLast('.').lowercase().trim()
        return extractEntityFromUri(
            uri = doc.uri,
            displayName = name,
            sizeBytes = doc.length(),
            mimeType = doc.type ?: if (kind == MediaKind.VIDEO) "video/*" else "audio/*",
            folderName = folderName,
            kind = kind,
            lrcUri = lrcMap[stem]
        )
    }

    private fun extractEntityFromUri(
        uri: Uri,
        displayName: String,
        sizeBytes: Long,
        mimeType: String,
        folderName: String,
        kind: MediaKind,
        lrcUri: String?
    ): ScannedMediaEntity {
        val ext = displayName.substringAfterLast('.', "").lowercase()
        var title = displayName.substringBeforeLast('.').ifBlank { displayName }
        var artist = if (kind == MediaKind.VIDEO) folderName else "未知歌手"
        var album = if (kind == MediaKind.VIDEO) folderName else "未知专辑"
        var durationMs = 0L
        var width = 0
        var height = 0
        var bitrateKbps = 0
        var sampleRateHz = 0

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it }
            if (kind == MediaKind.AUDIO) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() }?.let { album = it }
            }
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val rawBr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 0
            bitrateKbps = if (rawBr > 1000) rawBr / 1000 else rawBr
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull() ?: 0
            }
            if (kind == MediaKind.VIDEO) {
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
            }
        } catch (_: Exception) {
            // Fallback to displayName metadata
        } finally {
            runCatching { retriever.release() }
        }

        val isLossless = if (kind == MediaKind.AUDIO) {
            isLosslessFormat(ext, mimeType, bitrateKbps)
        } else {
            maxOf(width, height) >= 1920 || ext == "mkv" || ext == "mov"
        }

        return ScannedMediaEntity(
            uri = uri.toString(),
            title = title,
            artist = artist,
            album = album,
            folderName = folderName,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            mimeType = mimeType,
            extension = ext,
            isLossless = isLossless,
            mediaType = kind.name,
            width = width,
            height = height,
            bitrateKbps = bitrateKbps,
            sampleRateHz = sampleRateHz,
            albumArtUri = if (kind == MediaKind.VIDEO) uri.toString() else null,
            lrcUri = lrcUri,
            source = "SAF"
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
    }

    private fun querySize(uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
                if (it.moveToFirst()) it.getLong(0) else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }
}
