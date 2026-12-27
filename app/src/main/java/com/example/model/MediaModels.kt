package com.example.model

enum class MediaKind {
    AUDIO,
    VIDEO
}

enum class MusicCategory(val label: String) {
    ALL("全部歌曲"),
    CUSTOM("自定义分类"),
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

enum class MusicViewMode(val label: String, val desc: String) {
    LIST("经典列表", "封面、音质标签与歌手信息一目了然"),
    COMPACT("极简紧凑", "同屏展示更多歌曲，适合长歌单快速浏览"),
    GRID("封面网格", "双列专辑大图卡片，视觉感更强"),
    GALLERY("沉浸画廊", "宽幅大封面与参数卡片，黑胶典藏观感")
}

enum class VideoViewMode(val label: String, val desc: String) {
    GRID_2COL("双列网格", "经典双列 16:10 缩略图与原画角标"),
    LIST("详情列表", "左侧缩略图配右侧画质、大小与目录详情"),
    CINEMA_LARGE("影院大图", "全宽 16:9 宽幅海报卡，影院级浏览体验"),
    COMPACT_GRID("三列紧凑", "高密度三列缩略图，快速翻找海量视频")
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
    CYBER_CYAN("赛博冰青", "冷冽澄澈的冰蓝与霓虹青光影"),
    CRIMSON_STUDIO("绯红录音棚", "专业监听室般的深绯红与暖金"),
    FOREST_MOSS("松林墨绿", "静谧护眼的苔藓绿与大地暖色"),
    DYNAMIC_YOU("系统动态取色", "提取手机壁纸主题色 (Android 12+)"),
    CUSTOM_ACCENT("自定义主题色", "自由挑选任意专属主色调")
}

enum class AppFontStyle(val label: String, val desc: String, val sample: String) {
    NOTO_SANS_SC("思源黑体", "现代清晰、优雅均衡的中文无衬线体", "聆听无损之声 123"),
    NOTO_SERIF_SC("思源宋体", "温润雅致的书卷宋体，阅读歌词极佳", "声入人心，影动光年"),
    ZCOOL_XIAOWEI("站酷小薇体", "文艺纤细的中文定制衬线字体", "时光里的每一帧旋律"),
    MA_SHAN_ZHENG("马善政楷书", "挥毫洒脱的毛笔手写风，古风歌词绝配", "清风徐来，余音绕梁"),
    PLUS_JAKARTA("Plus Jakarta", "现代轻盈几何无衬线，数字英文精致", "Hi-Res Lossless 96kHz"),
    OUTFIT("Outfit 轻奢", "极简圆润几何线条，时尚现代观感", "Studio Master Audio"),
    PLAYFAIR("Playfair 古典", "高对比度杂志衬线，典雅高级质感", "Symphony & Cinema"),
    SPACE_GROTESK("Space Grotesk", "未来科技感专业音频器材字形", "FLAC 24-bit · 120Hz"),
    SYSTEM_DEFAULT("系统默认字体", "跟随手机当前系统全局字体设置", "跟随系统显示风格")
}

enum class PlayerBgStyle(val label: String, val desc: String) {
    AMBIENT_GRADIENT("封面动态光晕", "实时提取专辑封面主色调渲染氛围背景"),
    MESH_AURORA("双色极光流光", "融合封面色与主题色的层次感极光背景"),
    PURE_MINIMAL("极简纯黑/纯色", "纯净克制、零干扰的极简沉浸背景")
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

enum class VisualizerStyle(val label: String, val desc: String) {
    GLOW_BARS("120Hz 律动频谱条", "沉浸播放页底部实时呈现流光柱状频谱动画"),
    SMOOTH_WAVE("丝滑极光声波", "柔和起伏的多层半透流体音频声波"),
    PULSE_RING("唱片呼吸光环", "围绕专辑封面的柔和脉冲韵律光晕"),
    NONE("极简关闭", "不展示频谱动画，界面更克制省电")
}

enum class MiniPlayerStyle(val label: String, val desc: String) {
    FLOATING_GLASS("悬浮流光胶囊", "圆角悬浮质感条配渐变描边，现代精致"),
    VINYL_PILL("黑胶旋转迷你条", "迷你封面随音乐 120Hz 旋转，唱片感拉满"),
    MINIMAL_COMPACT("极简紧凑底栏", "贴合底栏的轻盈通透样式，占用空间更小")
}

enum class CardSurfaceStyle(val label: String, val desc: String) {
    SOLID_TONAL("经典质感卡片", "层次分明的柔和底色，阅读清晰舒适"),
    GLASS_BORDER("半透流光描边", "通透轻玻璃质感，搭配细腻亮边"),
    MINIMAL_FLAT("极简无框通透", "去掉多余边框与底色，聚焦封面与文字")
}

enum class LyricsHighlightPreset(val label: String, val desc: String, val argb: Long) {
    PURE_WHITE("纯净亮白", "经典高对比纯白高亮，清晰耐看", 0xFFFFFFFFL),
    FOLLOW_THEME("跟随主题色", "与当前主题主色调保持视觉统一", 0x00000000L),
    WARM_GOLD("曜金暖光", "黑胶剧院般的温暖金色高亮", 0xFFFFDF94L),
    ICE_CYAN("霓虹冰青", "冷冽通透的科技青蓝光泽", 0xFF7DD3FCL),
    SAKURA_PINK("樱花微醺", "浪漫柔和的浅樱花粉高亮", 0xFFFFB3C6L)
}

enum class AestheticPreset(
    val label: String,
    val subtitle: String,
    val previewColorArgb: Long,
    val buildConfig: (UiCustomizationConfig) -> UiCustomizationConfig
) {
    SAPPHIRE_STUDIO(
        "极夜蓝宝石",
        "深空暗黑 · 蓝宝石配色 · 旋转黑胶 · 律动频谱",
        0xFF6C8EFFL,
        { base ->
            base.copy(
                themeMode = ThemeMode.DARK,
                colorPalette = ColorPaletteStyle.SAPPHIRE,
                appFont = AppFontStyle.NOTO_SANS_SC,
                lyricsFont = AppFontStyle.NOTO_SERIF_SC,
                cornerStyle = CornerStyle.BALANCED,
                coverArtStyle = CoverArtStyle.VINYL_DISC,
                playerBgStyle = PlayerBgStyle.AMBIENT_GRADIENT,
                visualizerStyle = VisualizerStyle.GLOW_BARS,
                miniPlayerStyle = MiniPlayerStyle.FLOATING_GLASS,
                cardSurfaceStyle = CardSurfaceStyle.SOLID_TONAL,
                lyricsHighlightPreset = LyricsHighlightPreset.PURE_WHITE,
                coverBorderGlow = true
            )
        }
    ),
    VINYL_JAZZ_CLUB(
        "黑胶爵士馆",
        "暗黑琥珀金 · 思源宋体 · 唱片旋转 · 曜金歌词",
        0xFFFFCA61L,
        { base ->
            base.copy(
                themeMode = ThemeMode.DARK,
                colorPalette = ColorPaletteStyle.AMBER_VINYL,
                appFont = AppFontStyle.NOTO_SERIF_SC,
                lyricsFont = AppFontStyle.MA_SHAN_ZHENG,
                cornerStyle = CornerStyle.ROUNDED_LARGE,
                coverArtStyle = CoverArtStyle.VINYL_DISC,
                playerBgStyle = PlayerBgStyle.AMBIENT_GRADIENT,
                visualizerStyle = VisualizerStyle.PULSE_RING,
                miniPlayerStyle = MiniPlayerStyle.VINYL_PILL,
                cardSurfaceStyle = CardSurfaceStyle.GLASS_BORDER,
                lyricsHighlightPreset = LyricsHighlightPreset.WARM_GOLD,
                coverBorderGlow = true
            )
        }
    ),
    AMOLED_CYBER(
        "AMOLED 极客纯黑",
        "真纯黑省电 · 赛博冰青 · 利落微圆角 · 极光声波",
        0xFF38BDF8L,
        { base ->
            base.copy(
                themeMode = ThemeMode.AMOLED,
                colorPalette = ColorPaletteStyle.CYBER_CYAN,
                appFont = AppFontStyle.SPACE_GROTESK,
                lyricsFont = AppFontStyle.NOTO_SANS_SC,
                cornerStyle = CornerStyle.SHARP_MODERN,
                coverArtStyle = CoverArtStyle.ROUNDED_CARD,
                playerBgStyle = PlayerBgStyle.PURE_MINIMAL,
                visualizerStyle = VisualizerStyle.SMOOTH_WAVE,
                miniPlayerStyle = MiniPlayerStyle.FLOATING_GLASS,
                cardSurfaceStyle = CardSurfaceStyle.GLASS_BORDER,
                lyricsHighlightPreset = LyricsHighlightPreset.ICE_CYAN,
                coverBorderGlow = true
            )
        }
    ),
    SAKURA_POEM(
        "樱花和风物语",
        "浪漫玫瑰霞光 · 站酷小薇体 · 大圆角 · 樱花歌词",
        0xFFFF8FABL,
        { base ->
            base.copy(
                themeMode = ThemeMode.DARK,
                colorPalette = ColorPaletteStyle.ROSE_AURORA,
                appFont = AppFontStyle.ZCOOL_XIAOWEI,
                lyricsFont = AppFontStyle.ZCOOL_XIAOWEI,
                cornerStyle = CornerStyle.ROUNDED_LARGE,
                coverArtStyle = CoverArtStyle.IMMERSIVE_LARGE,
                playerBgStyle = PlayerBgStyle.MESH_AURORA,
                visualizerStyle = VisualizerStyle.SMOOTH_WAVE,
                miniPlayerStyle = MiniPlayerStyle.FLOATING_GLASS,
                cardSurfaceStyle = CardSurfaceStyle.GLASS_BORDER,
                lyricsHighlightPreset = LyricsHighlightPreset.SAKURA_PINK,
                coverBorderGlow = true
            )
        }
    ),
    EMERALD_LIGHT(
        "冰川森系浅色",
        "纯净日间浅色 · 翡翠青韵 · Outfit 轻奢 · 极简通透",
        0xFF38D9A9L,
        { base ->
            base.copy(
                themeMode = ThemeMode.LIGHT,
                colorPalette = ColorPaletteStyle.EMERALD,
                appFont = AppFontStyle.OUTFIT,
                lyricsFont = AppFontStyle.NOTO_SERIF_SC,
                cornerStyle = CornerStyle.ROUNDED_LARGE,
                coverArtStyle = CoverArtStyle.ROUNDED_CARD,
                playerBgStyle = PlayerBgStyle.MESH_AURORA,
                visualizerStyle = VisualizerStyle.GLOW_BARS,
                miniPlayerStyle = MiniPlayerStyle.MINIMAL_COMPACT,
                cardSurfaceStyle = CardSurfaceStyle.MINIMAL_FLAT,
                lyricsHighlightPreset = LyricsHighlightPreset.FOLLOW_THEME,
                coverBorderGlow = false
            )
        }
    ),
    VIOLET_DREAM(
        "星云流光梦境",
        "星云暮紫 · 双色极光背景 · 全景大封面 · 呼吸光环",
        0xFFC3A6FFL,
        { base ->
            base.copy(
                themeMode = ThemeMode.DARK,
                colorPalette = ColorPaletteStyle.VIOLET_NEBULA,
                appFont = AppFontStyle.PLUS_JAKARTA,
                lyricsFont = AppFontStyle.NOTO_SERIF_SC,
                cornerStyle = CornerStyle.ROUNDED_LARGE,
                coverArtStyle = CoverArtStyle.IMMERSIVE_LARGE,
                playerBgStyle = PlayerBgStyle.MESH_AURORA,
                visualizerStyle = VisualizerStyle.PULSE_RING,
                miniPlayerStyle = MiniPlayerStyle.VINYL_PILL,
                cardSurfaceStyle = CardSurfaceStyle.GLASS_BORDER,
                lyricsHighlightPreset = LyricsHighlightPreset.FOLLOW_THEME,
                coverBorderGlow = true
            )
        }
    )
}

data class UiCustomizationConfig(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val colorPalette: ColorPaletteStyle = ColorPaletteStyle.SAPPHIRE,
    val customAccentArgb: Long = 0xFF38BDF8L,
    val appFont: AppFontStyle = AppFontStyle.NOTO_SANS_SC,
    val lyricsFont: AppFontStyle = AppFontStyle.NOTO_SERIF_SC,
    val fontScale: Float = 1.0f,
    val cornerStyle: CornerStyle = CornerStyle.BALANCED,
    val listDensity: ListDensity = ListDensity.STANDARD,
    val coverArtStyle: CoverArtStyle = CoverArtStyle.VINYL_DISC,
    val playerBgStyle: PlayerBgStyle = PlayerBgStyle.AMBIENT_GRADIENT,
    val vinylSpinSpeed: Float = 1.0f,
    val refreshRateMode: RefreshRateMode = RefreshRateMode.HIGH_120HZ,
    val ambientGlowIntensity: Float = 0.85f,
    val lyricsFontSizeSp: Float = 21f,
    val lyricsLineSpacing: Float = 1.25f,
    val lyricsHighlightPreset: LyricsHighlightPreset = LyricsHighlightPreset.PURE_WHITE,
    val lyricsCenterAlign: Boolean = true,
    val showLyricsTranslation: Boolean = true,
    val showQualityBadges: Boolean = true,
    val showQuickShortcutDeck: Boolean = true,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.GLOW_BARS,
    val miniPlayerStyle: MiniPlayerStyle = MiniPlayerStyle.FLOATING_GLASS,
    val cardSurfaceStyle: CardSurfaceStyle = CardSurfaceStyle.SOLID_TONAL,
    val coverBorderGlow: Boolean = true
)

enum class EqualizerPreset(
    val label: String,
    val desc: String,
    val bandLevelsDb: List<Float>,
    val defaultBass: Int = 0,
    val defaultVirtualizer: Int = 0
) {
    FLAT("原声直出", "不加修饰的母带原音，忠实还原录音细节", listOf(0f, 0f, 0f, 0f, 0f), 0, 0),
    BASS_BOOST("澎湃重低音", "强化低频下潜与鼓点冲击力，适合流行与说唱", listOf(6f, 4f, 0f, 1f, 2f), 65, 20),
    VOCAL_CLEAR("人声清澈", "突出中频人声与气息细节，听情歌民谣更通透", listOf(-1f, 2f, 5f, 3f, 0f), 10, 15),
    LIVE_HALL("现场环绕", "开阔空间感与混响层次，宛如置身演唱会现场", listOf(3f, 1f, 2f, 4f, 4f), 30, 70),
    CLASSICAL("古典交响", "舒展弦乐高频与温润大提琴低频，层次分明", listOf(3f, 1f, -1f, 2f, 4f), 15, 45),
    ELECTRONIC("电音节奏", "凌厉高频合成器搭配紧致低频，律动感十足", listOf(5f, 2f, -1f, 3f, 6f), 55, 35),
    LATE_NIGHT("深夜轻柔", "柔化刺耳高频，小音量下依然温暖耐听", listOf(2f, 2f, 1f, -1f, -3f), 20, 10),
    CUSTOM("自定义调音", "按个人听感自由微调 5 段频响曲线", listOf(0f, 0f, 0f, 0f, 0f), 0, 0)
}

data class EqualizerConfig(
    val enabled: Boolean = false,
    val preset: EqualizerPreset = EqualizerPreset.FLAT,
    val bandLevelsDb: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0
)

enum class TranslationEngineMode(val label: String, val desc: String) {
    AUTO_SMART(
        "智能优选 · 网易云/QQ音乐优先 (推荐)",
        "优先直取网易云、QQ音乐、酷狗、酷我官方人工中文译文；未收录时自动调用云端 AI 接口精翻"
    ),
    ONLINE_BILINGUAL_FIRST(
        "仅用音乐平台人工译文 (极速)",
        "仅从网易云、QQ音乐、酷狗、酷我直取官方人工中文译文，1 秒出词，文笔地道自然"
    ),
    AI_API(
        "云端 AI 大模型精翻",
        "调用 DeepSeek、硅基流动、Kimi、通义千问等大模型接口精翻，几秒完成且贴合意境"
    )
}

enum class AiTranslationProvider(
    val label: String,
    val desc: String,
    val defaultBaseUrl: String,
    val defaultModel: String
) {
    DEEPSEEK(
        "DeepSeek",
        "性价比极高、中译极自然",
        "https://api.deepseek.com/v1",
        "deepseek-chat"
    ),
    SILICONFLOW(
        "硅基流动",
        "国内直连，支持 DeepSeek-V3 / Qwen",
        "https://api.siliconflow.cn/v1",
        "deepseek-ai/DeepSeek-V3"
    ),
    MOONSHOT(
        "月之暗面 Kimi",
        "中文语感细腻流畅",
        "https://api.moonshot.cn/v1",
        "moonshot-v1-8k"
    ),
    QWEN(
        "通义千问",
        "阿里云百炼兼容接口",
        "https://dashscope.aliyuncs.com/compatible-mode/v1",
        "qwen-plus"
    ),
    ZHIPU(
        "智谱 GLM",
        "GLM-4-Flash 极速低成本",
        "https://open.bigmodel.cn/api/paas/v4",
        "glm-4-flash"
    ),
    OPENAI(
        "OpenAI",
        "GPT-4o-mini 通用多语种翻译",
        "https://api.openai.com/v1",
        "gpt-4o-mini"
    ),
    CUSTOM(
        "自定义接口",
        "任意兼容 OpenAI /chat/completions 的 API",
        "https://api.deepseek.com/v1",
        "deepseek-chat"
    )
}

data class TranslationConfig(
    val engineMode: TranslationEngineMode = TranslationEngineMode.AUTO_SMART,
    val autoRecognizeAllAudio: Boolean = true,
    val autoTranslateForeignLyrics: Boolean = true,
    val provider: AiTranslationProvider = AiTranslationProvider.DEEPSEEK,
    val baseUrl: String = AiTranslationProvider.DEEPSEEK.defaultBaseUrl,
    val apiKey: String = "",
    val model: String = AiTranslationProvider.DEEPSEEK.defaultModel
)

data class AutoBatchLyricsProgress(
    val isRunning: Boolean = false,
    val currentTitle: String = "",
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val matchedCount: Int = 0,
    val translatedCount: Int = 0,
    val statusNote: String = ""
)

data class CustomSongCategory(
    val id: Long,
    val name: String,
    val description: String,
    val colorIndex: Int,
    val songCount: Int,
    val coverUri: String?,
    val createdAt: Long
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
    val plainLyrics: String?,
    val translatedLyrics: String? = null,
    val sourceLabel: String = "LRCLIB 词库"
) {
    val hasChineseTranslation: Boolean
        get() = !translatedLyrics.isNullOrBlank()
    val bestLyrics: String
        get() = syncedLyrics?.takeIf { it.isNotBlank() } ?: plainLyrics.orEmpty()
    val hasSynced: Boolean
        get() = !syncedLyrics.isNullOrBlank()
}

data class LyricsRecognitionUiState(
    val isRecognizing: Boolean = false,
    val isTranslating: Boolean = false,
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
    val colorPreset: Int = 0,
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
