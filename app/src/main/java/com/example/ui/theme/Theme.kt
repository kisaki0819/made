package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.model.ColorPaletteStyle
import com.example.model.CornerStyle
import com.example.model.ThemeMode
import com.example.model.UiCustomizationConfig

private fun buildDarkScheme(palette: ColorPaletteStyle, amoled: Boolean): ColorScheme {
    val bg = if (amoled) Color(0xFF000000) else ObsidianBg
    val surfLow = if (amoled) Color(0xFF0A0A0D) else ObsidianSurfaceContainerLow
    val surf = if (amoled) Color(0xFF111217) else ObsidianSurfaceContainer
    val surfHigh = if (amoled) Color(0xFF181A22) else ObsidianSurfaceContainerHigh
    val surfHighest = if (amoled) Color(0xFF222530) else ObsidianSurfaceContainerHighest

    val (primary, onPrimary, primaryContainer, onPrimaryContainer, secondary, tertiary) = when (palette) {
        ColorPaletteStyle.EMERALD -> PaletteTuple(
            Color(0xFF5EEAD4), Color(0xFF003731), Color(0xFF005048), Color(0xFF99F6E4),
            Color(0xFF8AB0FF), Color(0xFFFFCA61)
        )
        ColorPaletteStyle.AMBER_VINYL -> PaletteTuple(
            Color(0xFFFFCA61), Color(0xFF422C00), Color(0xFF5E4000), Color(0xFFFFE5A8),
            Color(0xFFFF9E7D), Color(0xFF74C0FC)
        )
        ColorPaletteStyle.ROSE_AURORA -> PaletteTuple(
            Color(0xFFFF8FAB), Color(0xFF5A0B24), Color(0xFF7A1737), Color(0xFFFFD6E0),
            Color(0xFFC3A6FF), Color(0xFFFFCA61)
        )
        ColorPaletteStyle.VIOLET_NEBULA -> PaletteTuple(
            Color(0xFFC3A6FF), Color(0xFF2E1065), Color(0xFF47218C), Color(0xFFE9DDFF),
            Color(0xFF5EEAD4), Color(0xFFFFCA61)
        )
        else -> PaletteTuple(
            SapphirePrimaryDark, SapphireOnPrimaryDark, SapphirePrimaryContainerDark, SapphireOnPrimaryContainerDark,
            AcousticTealDark, HiResGoldDark
        )
    }

    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = AcousticOnSecondaryDark,
        secondaryContainer = AcousticSecondaryContainerDark,
        onSecondaryContainer = AcousticOnSecondaryContainerDark,
        tertiary = tertiary,
        onTertiary = HiResOnTertiaryDark,
        tertiaryContainer = HiResTertiaryContainerDark,
        onTertiaryContainer = HiResOnTertiaryContainerDark,
        background = bg,
        onBackground = ObsidianOnSurface,
        surface = bg,
        onSurface = ObsidianOnSurface,
        surfaceVariant = surfHigh,
        onSurfaceVariant = ObsidianOnSurfaceVariant,
        surfaceContainerLowest = bg,
        surfaceContainerLow = surfLow,
        surfaceContainer = surf,
        surfaceContainerHigh = surfHigh,
        surfaceContainerHighest = surfHighest,
        outline = ObsidianOutline,
        outlineVariant = ObsidianOutlineVariant
    )
}

private fun buildLightScheme(palette: ColorPaletteStyle): ColorScheme {
    val (primary, onPrimary, primaryContainer, onPrimaryContainer, secondary, tertiary) = when (palette) {
        ColorPaletteStyle.EMERALD -> PaletteTuple(
            Color(0xFF006B5E), Color.White, Color(0xFFA6F2E4), Color(0xFF00201C),
            Color(0xFF2B59C3), Color(0xFF9A5B00)
        )
        ColorPaletteStyle.AMBER_VINYL -> PaletteTuple(
            Color(0xFF9A5B00), Color.White, Color(0xFFFFE0B2), Color(0xFF331B00),
            Color(0xFFB45309), Color(0xFF2B59C3)
        )
        ColorPaletteStyle.ROSE_AURORA -> PaletteTuple(
            Color(0xFFB91C57), Color.White, Color(0xFFFFD8E4), Color(0xFF3E001D),
            Color(0xFF6D28D9), Color(0xFF9A5B00)
        )
        ColorPaletteStyle.VIOLET_NEBULA -> PaletteTuple(
            Color(0xFF673AB7), Color.White, Color(0xFFEADDFF), Color(0xFF21005D),
            Color(0xFF006B5E), Color(0xFF9A5B00)
        )
        else -> PaletteTuple(
            SapphirePrimaryLight, SapphireOnPrimaryLight, SapphirePrimaryContainerLight, SapphireOnPrimaryContainerLight,
            AcousticTealLight, HiResGoldLight
        )
    }

    return lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = AcousticOnSecondaryLight,
        secondaryContainer = AcousticSecondaryContainerLight,
        onSecondaryContainer = AcousticOnSecondaryContainerLight,
        tertiary = tertiary,
        onTertiary = HiResOnTertiaryLight,
        tertiaryContainer = HiResTertiaryContainerLight,
        onTertiaryContainer = HiResOnTertiaryContainerLight,
        background = AlabasterBg,
        onBackground = AlabasterOnSurface,
        surface = AlabasterSurface,
        onSurface = AlabasterOnSurface,
        surfaceVariant = AlabasterSurfaceContainerHigh,
        onSurfaceVariant = AlabasterOnSurfaceVariant,
        surfaceContainerLowest = AlabasterBg,
        surfaceContainerLow = AlabasterSurfaceContainerLow,
        surfaceContainer = AlabasterSurfaceContainer,
        surfaceContainerHigh = AlabasterSurfaceContainerHigh,
        surfaceContainerHighest = AlabasterSurfaceContainerHighest,
        outline = AlabasterOutline,
        outlineVariant = AlabasterOutlineVariant
    )
}

private data class PaletteTuple(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val tertiary: Color
)

private fun shapesFor(style: CornerStyle): Shapes = when (style) {
    CornerStyle.ROUNDED_LARGE -> Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(16.dp),
        medium = RoundedCornerShape(22.dp),
        large = RoundedCornerShape(30.dp),
        extraLarge = RoundedCornerShape(36.dp)
    )
    CornerStyle.SHARP_MODERN -> Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(6.dp),
        medium = RoundedCornerShape(10.dp),
        large = RoundedCornerShape(14.dp),
        extraLarge = RoundedCornerShape(18.dp)
    )
    CornerStyle.BALANCED -> Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(32.dp)
    )
}

@Composable
fun LingYingTheme(
    customization: UiCustomizationConfig = UiCustomizationConfig(),
    content: @Composable () -> Unit
) {
    val isDark = when (customization.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
    }
    val isAmoled = customization.themeMode == ThemeMode.AMOLED
    val context = LocalContext.current

    val colorScheme = when {
        customization.colorPalette == ColorPaletteStyle.DYNAMIC_YOU &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val base = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isAmoled) {
                base.copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceContainerLowest = Color.Black,
                    surfaceContainerLow = Color(0xFF0A0A0D),
                    surfaceContainer = Color(0xFF121216)
                )
            } else base
        }
        isDark -> buildDarkScheme(customization.colorPalette, isAmoled)
        else -> buildLightScheme(customization.colorPalette)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = shapesFor(customization.cornerStyle),
        content = content
    )
}
