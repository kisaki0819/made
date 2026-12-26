package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppFontStyle
import com.example.model.ColorPaletteStyle
import com.example.model.CornerStyle
import com.example.model.CoverArtStyle
import com.example.model.ListDensity
import com.example.model.PlayerBgStyle
import com.example.model.RefreshRateMode
import com.example.model.ThemeMode
import com.example.model.UiCustomizationConfig
import com.example.ui.theme.TechMonoFontFamily
import com.example.ui.theme.fontFamilyFor
import kotlin.math.roundToInt

private val CUSTOM_ACCENT_SWATCHES = listOf(
    0xFF38BDF8L to "晴空蓝",
    0xFF6366F1L to "电光靛",
    0xFFEC4899L to "樱花粉",
    0xFFF43F5EL to "绯红",
    0xFFF97316L to "日落橙",
    0xFFEAB308L to "鎏金黄",
    0xFF10B981L to "翡翠绿",
    0xFF14B8A6L to "松石青",
    0xFFA855F7L to "星云紫",
    0xFF94A3B8L to "冷银灰"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceCustomizationSheet(
    config: UiCustomizationConfig,
    maxSupportedRefreshRateHz: Int,
    onUpdateConfig: ((UiCustomizationConfig) -> UiCustomizationConfig) -> Unit,
    onOpenFloatingLyrics: () -> Unit,
    onOpenScan: () -> Unit,
    onDismiss: () -> Unit
) {
    val paletteColors = mapOf(
        ColorPaletteStyle.SAPPHIRE to Color(0xFF6C8EFF),
        ColorPaletteStyle.EMERALD to Color(0xFF38D9A9),
        ColorPaletteStyle.AMBER_VINYL to Color(0xFFFFCA61),
        ColorPaletteStyle.ROSE_AURORA to Color(0xFFFF8FAB),
        ColorPaletteStyle.VIOLET_NEBULA to Color(0xFFC3A6FF),
        ColorPaletteStyle.CYBER_CYAN to Color(0xFF38BDF8),
        ColorPaletteStyle.CRIMSON_STUDIO to Color(0xFFFB7185),
        ColorPaletteStyle.FOREST_MOSS to Color(0xFF86EFAC),
        ColorPaletteStyle.DYNAMIC_YOU to MaterialTheme.colorScheme.primary,
        ColorPaletteStyle.CUSTOM_ACCENT to Color(config.customAccentArgb)
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Version & Brand Identity Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.app_icon_minimal_v3_1798321217886),
                        contentDescription = "聆影应用图标",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("聆影外观工坊", style = MaterialTheme.typography.titleLarge)
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "版本 ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · 支持多款中英文字体、自定义配色、黑胶与 120Hz",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1. 120Hz High Refresh Rate Card
            SectionHeader(
                icon = Icons.Rounded.Bolt,
                title = "高刷新率与 120Hz 滑动流畅度",
                subtitle = "检测到当前屏幕最高支持 ${maxSupportedRefreshRateHz}Hz 刷新率"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RefreshRateMode.entries.forEach { mode ->
                    OptionCard(
                        title = mode.label,
                        subtitle = mode.desc,
                        selected = config.refreshRateMode == mode,
                        onClick = { onUpdateConfig { it.copy(refreshRateMode = mode) } },
                        modifier = Modifier.testTag("refresh_mode_${mode.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider()

            // 2. Global App Fonts (9 Curated Fonts!)
            SectionHeader(
                icon = Icons.Rounded.FontDownload,
                title = "全应用字体风格 (${AppFontStyle.entries.size} 款)",
                subtitle = "包含思源黑体/宋体、站酷小薇、马善政楷书与多款国际设计师字体"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppFontStyle.entries.forEach { font ->
                    val selected = config.appFont == font
                    Surface(
                        onClick = { onUpdateConfig { it.copy(appFont = font) } },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_font_${font.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = font.label,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = fontFamilyFor(font),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Text(
                                    text = "${font.sample} · ${font.desc}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = fontFamilyFor(font)
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = "已选中", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            // Dedicated Lyrics Font Picker
            SectionHeader(
                icon = Icons.Rounded.AutoAwesome,
                title = "全屏歌词专属字体",
                subtitle = "可为歌词单独设置宋体或毛笔楷书，打造唱片级阅读仪式感"
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AppFontStyle.entries.forEach { font ->
                    val selected = config.lyricsFont == font
                    Surface(
                        onClick = { onUpdateConfig { it.copy(lyricsFont = font) } },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.testTag("lyrics_font_${font.name.lowercase()}")
                    ) {
                        Text(
                            text = font.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = fontFamilyFor(font)),
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Global Font Scale Slider
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("全局界面字号缩放", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "自由放大或精简全应用文字大小 (85% ~ 125%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "${(config.fontScale * 100).roundToInt()}%",
                        fontFamily = TechMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = config.fontScale,
                    onValueChange = { v -> onUpdateConfig { it.copy(fontScale = v) } },
                    valueRange = 0.85f..1.25f
                )
            }

            HorizontalDivider()

            // 3. Theme Brightness Mode (including AMOLED Pure Black)
            SectionHeader(
                icon = Icons.Rounded.DarkMode,
                title = "明暗背景风格",
                subtitle = "支持深空暗黑、AMOLED 纯黑省电与日间纯净浅色"
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ThemeMode.entries.forEach { mode ->
                    val selected = config.themeMode == mode
                    val icon = when (mode) {
                        ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                        ThemeMode.DARK, ThemeMode.AMOLED -> Icons.Rounded.DarkMode
                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                    }
                    Surface(
                        onClick = { onUpdateConfig { it.copy(themeMode = mode) } },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth(0.48f)
                            .testTag("theme_mode_${mode.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                mode.desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            // 4. 10 Color Palettes + Custom Accent Picker
            SectionHeader(
                icon = Icons.Rounded.Palette,
                title = "主题色板 (${ColorPaletteStyle.entries.size} 种方案)",
                subtitle = "含 8 套声学配色、系统壁纸动态取色与完全自定义主色"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorPaletteStyle.entries.forEach { style ->
                    val selected = config.colorPalette == style
                    val swatch = paletteColors[style] ?: MaterialTheme.colorScheme.primary
                    Surface(
                        onClick = { onUpdateConfig { it.copy(colorPalette = style) } },
                        shape = MaterialTheme.shapes.medium,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("palette_${style.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(2.dp, Color.White.copy(alpha = 0.45f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(style.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    style.desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (config.colorPalette == ColorPaletteStyle.CUSTOM_ACCENT) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "挑选您的专属主题色",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CUSTOM_ACCENT_SWATCHES.forEach { (argb, name) ->
                            val active = config.customAccentArgb == argb
                            Surface(
                                onClick = { onUpdateConfig { it.copy(customAccentArgb = argb) } },
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                    )
                                    Text(name, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            // 5. Player Stage & Background Customization
            SectionHeader(
                icon = Icons.Rounded.Album,
                title = "沉浸播放器唱片与背景",
                subtitle = "自由定制唱片样式、旋转转速与动态光晕背景形态"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CoverArtStyle.entries.forEach { style ->
                    OptionCard(
                        title = style.label,
                        subtitle = style.desc,
                        selected = config.coverArtStyle == style,
                        onClick = { onUpdateConfig { it.copy(coverArtStyle = style) } },
                        modifier = Modifier.testTag("cover_style_${style.name.lowercase()}")
                    )
                }
            }

            SectionHeader(
                icon = Icons.Rounded.Wallpaper,
                title = "播放页背景渲染风格",
                subtitle = "选择封面取色渐变、双色极光或极简纯黑背景"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlayerBgStyle.entries.forEach { bg ->
                    OptionCard(
                        title = bg.label,
                        subtitle = bg.desc,
                        selected = config.playerBgStyle == bg,
                        onClick = { onUpdateConfig { it.copy(playerBgStyle = bg) } }
                    )
                }
            }

            if (config.coverArtStyle == CoverArtStyle.VINYL_DISC) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("黑胶唱片旋转速度", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "以 120Hz GPU 帧率平滑驱动黑胶碟片转速",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            String.format("%.1fx", config.vinylSpinSpeed),
                            fontFamily = TechMonoFontFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = config.vinylSpinSpeed,
                        onValueChange = { v -> onUpdateConfig { it.copy(vinylSpinSpeed = v) } },
                        valueRange = 0.4f..2.0f
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("封面氛围光晕强度", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "调节沉浸播放页动态提取封面的背景光晕浓淡",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "${(config.ambientGlowIntensity * 100).roundToInt()}%",
                        fontFamily = TechMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = config.ambientGlowIntensity,
                    onValueChange = { v -> onUpdateConfig { it.copy(ambientGlowIntensity = v) } },
                    valueRange = 0.2f..1.0f
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("全屏歌词高亮字号", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "调节同步歌词当前高亮句的阅读大小",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "${config.lyricsFontSizeSp.roundToInt()} sp",
                        fontFamily = TechMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = config.lyricsFontSizeSp,
                    onValueChange = { v -> onUpdateConfig { it.copy(lyricsFontSizeSp = v) } },
                    valueRange = 16f..28f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = { onUpdateConfig { it.copy(lyricsCenterAlign = true) } },
                        color = if (config.lyricsCenterAlign) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.FormatAlignCenter, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("歌词居中对齐", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Surface(
                        onClick = { onUpdateConfig { it.copy(lyricsCenterAlign = false) } },
                        color = if (!config.lyricsCenterAlign) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.FormatAlignLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("歌词左对齐阅读", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            HorizontalDivider()

            // 6. Corner Radius & List Density
            SectionHeader(
                icon = Icons.Rounded.RoundedCorner,
                title = "界面圆角风格",
                subtitle = "统一改变全应用卡片、按钮与弹窗的圆角弧度"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CornerStyle.entries.forEach { style ->
                    OptionCard(
                        title = style.label,
                        subtitle = style.desc,
                        selected = config.cornerStyle == style,
                        onClick = { onUpdateConfig { it.copy(cornerStyle = style) } },
                        modifier = Modifier.testTag("corner_style_${style.name.lowercase()}")
                    )
                }
            }

            SectionHeader(
                icon = Icons.Rounded.ViewAgenda,
                title = "列表排版密度",
                subtitle = "调节歌曲与视频列表的行间距与封面尺寸"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ListDensity.entries.forEach { density ->
                    OptionCard(
                        title = density.label,
                        subtitle = density.desc,
                        selected = config.listDensity == density,
                        onClick = { onUpdateConfig { it.copy(listDensity = density) } },
                        modifier = Modifier.testTag("density_${density.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider()

            // 7. Granular Display Switches
            SectionHeader(
                icon = Icons.Rounded.Tune,
                title = "细节显示开关",
                subtitle = "按个人喜好精简或丰富列表与播放器的信息元素"
            )
            TogglePreferenceRow(
                title = "双语歌词译文显示",
                subtitle = "外语歌曲翻译后，在原文下方同步展示中文译文",
                checked = config.showLyricsTranslation,
                onCheckedChange = { v -> onUpdateConfig { it.copy(showLyricsTranslation = v) } }
            )
            TogglePreferenceRow(
                title = "列表显示无损/格式角标",
                subtitle = "在歌曲标题下方展示 Hi-Res / FLAC / MP3 音质标签",
                checked = config.showQualityBadges,
                onCheckedChange = { v -> onUpdateConfig { it.copy(showQualityBadges = v) } }
            )
            TogglePreferenceRow(
                title = "音乐库顶部快捷功能栏",
                subtitle = "在音乐页保留扫描、自动识词、分类与定制的快捷入口",
                checked = config.showQuickShortcutDeck,
                onCheckedChange = { v -> onUpdateConfig { it.copy(showQuickShortcutDeck = v) } }
            )

            HorizontalDivider()

            // Quick shortcuts
            ListItem(
                headlineContent = { Text("桌面歌词悬浮窗设置") },
                supportingContent = { Text("自定义悬浮窗开关、字号、透明度、配色与穿透锁定") },
                leadingContent = { Icon(Icons.Rounded.Subtitles, contentDescription = null) },
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        onDismiss()
                        onOpenFloatingLyrics()
                    }
            )
            ListItem(
                headlineContent = { Text("本地媒体扫描与过滤") },
                supportingContent = { Text("全机扫描无损音乐与原画视频，或导入指定文件夹") },
                leadingContent = { Icon(Icons.Rounded.Radar, contentDescription = null) },
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable {
                        onDismiss()
                        onOpenScan()
                    }
            )
        }
    }
}

@Composable
private fun TogglePreferenceRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = "已选中",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
