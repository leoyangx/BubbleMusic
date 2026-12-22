package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val QipaoDarkScheme = darkColorScheme(
    primary = SodaCyan,
    onPrimary = ObsidianBase,
    primaryContainer = Color(0xFF123638),
    onPrimaryContainer = SodaMint,
    secondary = SodaViolet,
    onSecondary = InkPrimary,
    secondaryContainer = Color(0xFF231D3C),
    onSecondaryContainer = Color(0xFFD9CEFF),
    tertiary = SodaCoral,
    onTertiary = InkPrimary,
    background = ObsidianBase,
    onBackground = InkPrimary,
    surface = ObsidianSurface,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = InkSecondary,
    outline = GlassWhite24,
    outlineVariant = GlassWhite10
)

@Composable
fun QipaoMusicTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = QipaoDarkScheme,
        typography = QipaoTypography,
        content = content
    )
}
