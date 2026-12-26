package com.example.ui.components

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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ColorPaletteStyle
import com.example.model.CornerStyle
import com.example.model.CoverArtStyle
import com.example.model.ListDensity
import com.example.model.RefreshRateMode
import com.example.model.ThemeMode
import com.example.model.UiCustomizationConfig
import com.example.ui.theme.TechMonoFontFamily
import kotlin.math.roundToInt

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
        ColorPaletteStyle.DYNAMIC_YOU to MaterialTheme.colorScheme.primary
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
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = "外观与界面自定义",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text("外观定制与 120Hz 流畅度", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "自由调节配色、圆角、黑胶样式、排版密度与高刷体验，所有改动实时生效",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                    val selected = config.refreshRateMode == mode
                    OptionCard(
                        title = mode.label,
                        subtitle = mode.desc,
                        selected = selected,
                        onClick = { onUpdateConfig { it.copy(refreshRateMode = mode) } },
                        modifier = Modifier.testTag("refresh_mode_${mode.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider()

            // 2. Theme Brightness Mode (including AMOLED Pure Black)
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
                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                        ThemeMode.AMOLED -> Icons.Rounded.DarkMode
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

            // 3. 6 Color Palettes
            SectionHeader(
                icon = Icons.Rounded.Palette,
                title = "主题色板",
                subtitle = "精选 5 套声学配色与 Android 12+ 系统壁纸动态取色"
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
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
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

            HorizontalDivider()

            // 4. Player Cover Art Style (Vinyl Disc / Rounded Card / Immersive Large)
            SectionHeader(
                icon = Icons.Rounded.Album,
                title = "播放器封面呈现",
                subtitle = "自定义音乐沉浸播放页的唱片/封面视觉形态"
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

            // Ambient Glow Intensity & Lyrics Style Sliders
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

            // 5. Corner Radius Style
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

            HorizontalDivider()

            // 6. List Density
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
