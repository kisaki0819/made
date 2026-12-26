package com.example.model

enum class MediaKind {
    AUDIO,
    VIDEO
}

enum class MusicCategory(val label: String) {
    ALL("全部歌曲"),
    LOSSLESS("无损音质"),
    ARTIST("歌手"),
    ALBUM("专辑"),
    FOLDER("文件夹"),
    RECENT("最近添加")
}

enum class VideoCategory(val label: String) {
    ALL("全部视频"),
    FOLDER("文件夹"),
    RESOLUTION("原画画质"),
    DURATION("时长分类"),
    RECENT("最近观看")
}

enum class SortOrder(val label: String) {
    DATE_DESC("按添加时间"),
    NAME_ASC("按名称排序"),
    DURATION_DESC("按时长排序"),
    SIZE_DESC("按大小排序"),
    LOSSLESS_FIRST("无损/高清优先")
}

enum class RepeatMode(val label: String) {
    ALL("列表循环"),
    ONE("单曲循环"),
    OFF("顺序播放")
}

enum class VideoResizeMode(val label: String) {
    FIT("原画比例"),
    ZOOM("全屏裁剪"),
    FILL("拉伸铺满")
}

enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    DARK("深邃暗黑"),
    LIGHT("纯净浅色")
}

data class MediaFile(
    val uri: String,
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
    val kind: MediaKind,
    val width: Int = 0,
    val height: Int = 0,
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val albumArtUri: String? = null,
    val lrcUri: String? = null,
    val source: String = "MEDIASTORE",
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L
) {
    val resolutionBadge: String
        get() {
            val maxDim = maxOf(width, height)
            val minDim = minOf(width, height)
            return when {
                maxDim >= 3800 || minDim >= 2100 -> "4K 原画"
                maxDim >= 2500 || minDim >= 1400 -> "2K 原画"
                maxDim >= 1900 || minDim >= 1000 -> "1080P"
                maxDim >= 1200 || minDim >= 700 -> "720P"
                width > 0 && height > 0 -> "${minDim}P"
                else -> extension.uppercase().ifBlank { "原画" }
            }
        }

    val audioQualityBadge: String
        get() {
            val ext = extension.uppercase()
            return when {
                sampleRateHz >= 88200 && isLossless -> "Hi-Res · $ext"
                isLossless -> "无损 · $ext"
                bitrateKbps >= 300 -> "HQ · $ext"
                ext.isNotBlank() -> ext
                else -> "音频"
            }
        }

    val isHiRes: Boolean
        get() = isLossless && (sampleRateHz >= 88200 || bitrateKbps >= 1500)
}

data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String? = null
)

data class ParsedLyrics(
    val lines: List<LyricLine> = emptyList(),
    val offsetMs: Long = 0L,
    val isSynced: Boolean = false,
    val rawText: String = ""
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val description: String,
    val itemCount: Int,
    val coverUri: String?,
    val isBuiltInFavorite: Boolean,
    val createdAt: Long
)

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L,
    val stopAfterCurrentTrack: Boolean = false,
    val totalMinutesSelected: Int = 0
)

data class FloatingLyricsConfig(
    val desktopEnabled: Boolean = false,
    val inAppEnabled: Boolean = false,
    val fontSizeSp: Float = 16f,
    val bgAlpha: Float = 0.72f,
    val colorPreset: Int = 0, // 0=冰川白, 1=曜金琥珀, 2=蔚蓝光影, 3=薄荷青
    val locked: Boolean = false
)

data class MediaStreamDetails(
    val videoCodec: String = "",
    val videoResolution: String = "",
    val videoFrameRate: String = "",
    val videoBitrate: String = "",
    val audioCodec: String = "",
    val audioChannels: String = "",
    val audioSampleRate: String = "",
    val audioBitrate: String = "",
    val audioBitDepth: String = ""
)

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val isSelected: Boolean,
    val isAudio: Boolean
)

data class ScanProgressState(
    val isScanning: Boolean = false,
    val statusText: String = "",
    val audioCount: Int = 0,
    val losslessCount: Int = 0,
    val videoCount: Int = 0,
    val lrcCount: Int = 0
)

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%02d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "--"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format("%.2f GB", gb)
        mb >= 1.0 -> String.format("%.1f MB", mb)
        else -> String.format("%.0f KB", kb)
    }
}
