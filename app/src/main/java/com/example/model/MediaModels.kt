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

enum class ThemeMode(val label: String, val desc: String) {
    SYSTEM("跟随系统", "自动随手机昼夜模式切换"),
    DARK("深邃暗黑", "低眩光深空灰蓝护眼背景"),
    AMOLED("AMOLED 纯黑", "纯黑像素省电、高对比质感"),
    LIGHT("纯净浅色", "通透明亮日间视觉体验")
}

enum class ColorPaletteStyle(val label: String, val desc: String) {
    SAPPHIRE("蓝宝石声学", "沉稳现代的电光蓝与琥珀金点缀"),
    EMERALD("翡翠青韵", "清爽通透的森系青绿声场配色"),
    AMBER_VINYL("琥珀黑胶", "复古温暖的暖金与焦糖黑胶氛围"),
    ROSE_AURORA("玫瑰霞光", "柔和浪漫的霞红与暮紫渐变主题"),
    VIOLET_NEBULA("星云暮紫", "深邃梦幻的紫罗兰与青蓝光影"),
    DYNAMIC_YOU("系统动态取色", "提取手机壁纸主题色 (Android 12+)")
}

enum class CornerStyle(val label: String, val desc: String, val cardDp: Int) {
    ROUNDED_LARGE("灵动大圆角", "柔和圆润的卡片与按钮轮廓", 24),
    BALANCED("经典适中", "Material 3 标准平衡圆角比例", 16),
    SHARP_MODERN("利落微圆角", "干练精致的专业器材线条感", 8)
}

enum class ListDensity(val label: String, val desc: String, val thumbDp: Int, val verticalPadDp: Int) {
    COMFORTABLE("舒展留白", "更大封面与宽松间距，浏览更轻松", 58, 10),
    STANDARD("标准均衡", "兼顾信息密度与美观的默认排版", 52, 8),
    COMPACT("紧凑高效", "同屏展示更多歌曲，快速定位长歌单", 44, 5)
}

enum class CoverArtStyle(val label: String, val desc: String) {
    VINYL_DISC("旋转黑胶唱片", "播放时黑胶碟片以 120Hz 丝滑旋转"),
    ROUNDED_CARD("圆角质感封面", "经典大圆角阴影卡片展示专辑图"),
    IMMERSIVE_LARGE("全景沉浸封面", "更大画面占比呈现专辑视觉细节")
}

enum class RefreshRateMode(val label: String, val desc: String) {
    HIGH_120HZ("120Hz 高刷优先", "锁定屏幕最高刷新率，列表滑动与动画更丝滑"),
    AUTO_ADAPTIVE("系统智能自适应", "交由系统动态调度刷新率以平衡续航")
}

data class UiCustomizationConfig(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val colorPalette: ColorPaletteStyle = ColorPaletteStyle.SAPPHIRE,
    val cornerStyle: CornerStyle = CornerStyle.BALANCED,
    val listDensity: ListDensity = ListDensity.STANDARD,
    val coverArtStyle: CoverArtStyle = CoverArtStyle.VINYL_DISC,
    val refreshRateMode: RefreshRateMode = RefreshRateMode.HIGH_120HZ,
    val ambientGlowIntensity: Float = 0.85f,
    val lyricsFontSizeSp: Float = 21f,
    val lyricsCenterAlign: Boolean = true
)

data class LyricsApiConfig(
    val baseUrl: String = "https://api.openai.com/v1",
    val apiKey: String = "",
    val model: String = "whisper-1",
    val language: String = "zh"
)

data class LyricsCandidate(
    val id: Long,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val durationSec: Double,
    val syncedLyrics: String?,
    val plainLyrics: String?
) {
    val bestLyrics: String
        get() = syncedLyrics?.takeIf { it.isNotBlank() } ?: plainLyrics.orEmpty()
    val hasSynced: Boolean
        get() = !syncedLyrics.isNullOrBlank()
}

data class LyricsRecognitionUiState(
    val isRecognizing: Boolean = false,
    val statusText: String = "",
    val errorMessage: String? = null,
    val candidates: List<LyricsCandidate> = emptyList(),
    val lastRecognizedPreview: String? = null
)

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
