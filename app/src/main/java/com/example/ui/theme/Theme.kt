package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ObsidianDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF04131B),
    primaryContainer = SoftCyanContainer,
    onPrimaryContainer = ElectricCyan,
    secondary = ElectricBlue,
    onSecondary = TextPrimary,
    secondaryContainer = Color(0xFF172554),
    onSecondaryContainer = Color(0xFFBFDBFE),
    tertiary = NeonPurple,
    onTertiary = TextPrimary,
    tertiaryContainer = Color(0xFF2E1065),
    onTertiaryContainer = Color(0xFFDDD6FE),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CharcoalSurface,
    onSurface = TextPrimary,
    surfaceVariant = CharcoalCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = CharcoalCard,
    surfaceContainerHigh = CharcoalCardElevated,
    surfaceContainerHighest = Color(0xFF222E4B),
    outline = HairlineBorder,
    outlineVariant = Color(0xFF19233A),
    error = StatusError,
    onError = TextPrimary
)

private val FlipaclipLightColorScheme = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightCard,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    error = StatusError,
    onError = Color.White
)

val FlipaclipShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object FlipaclipBrushes {
    val BrandGradient = Brush.linearGradient(
        colors = listOf(ElectricCyan, ElectricBlue, NeonPurple)
    )
    val HeroBannerGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF0E3A7A), Color(0xFF1D4ED8), Color(0xFF5B21B6))
    )
    val PrimaryCtaGradient = Brush.horizontalGradient(
        colors = listOf(ElectricCyan, ElectricBlue)
    )
    val MyAiCtaGradient = Brush.horizontalGradient(
        colors = listOf(ElectricCyan, ElectricBlue, NeonPurple)
    )
    val SubtleGlowCard = Brush.verticalGradient(
        colors = listOf(Color(0xFF16213B), Color(0xFF0F1627))
    )
}

@Composable
fun FlipaclipAiTheme(
    themeMode: String = "DARK",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }
    MaterialTheme(
        colorScheme = if (darkTheme) ObsidianDarkColorScheme else FlipaclipLightColorScheme,
        typography = FlipaclipTypography,
        shapes = FlipaclipShapes,
        content = content
    )
}
