package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val VerityDarkColorScheme = darkColorScheme(
    primary = MoodFriendlyCyan,
    onPrimary = ObsidianBg,
    primaryContainer = ObsidianElevated,
    onPrimaryContainer = TextPrimary,
    secondary = MoodHappyEmerald,
    onSecondary = ObsidianBg,
    secondaryContainer = ObsidianCard,
    onSecondaryContainer = TextPrimary,
    tertiary = SimpleAiIndigo,
    onTertiary = Color.White,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    outline = ObsidianOutline,
    error = MoodAngryCrimson,
    onError = Color.White
)

@Composable
fun VerityTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VerityDarkColorScheme,
        typography = VerityTypography,
        content = content
    )
}
