package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class NexoraColors(
    val cardBorder: Color,
    val cardBorderSubtle: Color,
    val accentBlue: Color,
    val accentViolet: Color,
    val accentCyan: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val glassSurface: Color,
    val isDark: Boolean,
)

val LocalNexoraColors = staticCompositionLocalOf {
    NexoraColors(
        cardBorder = GraphiteBorder,
        cardBorderSubtle = GraphiteBorderSubtle,
        accentBlue = ElectricBlueSoft,
        accentViolet = SoftVioletLight,
        accentCyan = CyanSpark,
        success = EmeraldStatus,
        warning = AmberNotice,
        danger = RoseError,
        textSecondary = SlateSecondary,
        textMuted = SlateMuted,
        glassSurface = GraphiteSurfaceElevated.copy(alpha = 0.82f),
        isDark = true,
    )
}

private val DarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = ElectricBlueDim,
    onPrimaryContainer = Color(0xFFBFDBFE),
    secondary = SoftViolet,
    onSecondary = Color.White,
    secondaryContainer = SoftVioletDim,
    onSecondaryContainer = Color(0xFFDDD6FE),
    tertiary = CyanSpark,
    onTertiary = Color(0xFF042F2E),
    background = ObsidianBg,
    onBackground = SilverWhite,
    surface = GraphiteSurface,
    onSurface = SilverWhite,
    surfaceVariant = GraphiteSurfaceElevated,
    onSurfaceVariant = SlateSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = GraphiteSurfaceElevated,
    surfaceContainerHigh = GraphiteSurfaceHighest,
    surfaceContainerHighest = Color(0xFF252D40),
    outline = GraphiteBorder,
    outlineVariant = GraphiteBorderSubtle,
    error = RoseError,
    onError = Color(0xFF450A0A),
)

private val LightColorScheme = lightColorScheme(
    primary = ElectricBlueLightMode,
    onPrimary = Color.White,
    primaryContainer = ElectricBlueLightContainer,
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = SoftVioletLightMode,
    onSecondary = Color.White,
    secondaryContainer = SoftVioletLightContainer,
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = CyanLightMode,
    onTertiary = Color.White,
    background = CloudBg,
    onBackground = InkPrimary,
    surface = CloudSurface,
    onSurface = InkPrimary,
    surfaceVariant = CloudSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = CloudSurface,
    surfaceContainerLow = Color(0xFFF8FAFD),
    surfaceContainer = CloudSurfaceElevated,
    surfaceContainerHigh = CloudSurfaceHighest,
    surfaceContainerHighest = Color(0xFFD9E0EC),
    outline = CloudBorder,
    outlineVariant = CloudBorderSubtle,
    error = Color(0xFFDC2626),
    onError = Color.White,
)

private val NexoraShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun NexoraTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extras = if (darkTheme) {
        NexoraColors(
            cardBorder = GraphiteBorder,
            cardBorderSubtle = GraphiteBorderSubtle,
            accentBlue = ElectricBlueSoft,
            accentViolet = SoftVioletLight,
            accentCyan = CyanSpark,
            success = EmeraldStatus,
            warning = AmberNotice,
            danger = RoseError,
            textSecondary = SlateSecondary,
            textMuted = SlateMuted,
            glassSurface = GraphiteSurface.copy(alpha = 0.88f),
            isDark = true,
        )
    } else {
        NexoraColors(
            cardBorder = CloudBorder,
            cardBorderSubtle = CloudBorderSubtle,
            accentBlue = ElectricBlueLightMode,
            accentViolet = SoftVioletLightMode,
            accentCyan = CyanLightMode,
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            textSecondary = InkSecondary,
            textMuted = InkMuted,
            glassSurface = CloudSurface.copy(alpha = 0.92f),
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalNexoraColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexoraTypography,
            shapes = NexoraShapes,
            content = content
        )
    }
}

object NexoraThemeExtras {
    val colors: NexoraColors
        @Composable
        get() = LocalNexoraColors.current
}
