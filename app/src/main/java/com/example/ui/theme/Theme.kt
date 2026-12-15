package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val Chai65DarkColorScheme = darkColorScheme(
    primary = NeonPink,
    onPrimary = TextMain,
    primaryContainer = NeonPink.copy(alpha = 0.18f),
    onPrimaryContainer = NeonPinkSoft,
    secondary = NeonCyan,
    onSecondary = BgDark,
    secondaryContainer = NeonCyanDark.copy(alpha = 0.25f),
    onSecondaryContainer = NeonCyanSoft,
    tertiary = NeonPurple,
    onTertiary = TextMain,
    tertiaryContainer = NeonPurple.copy(alpha = 0.22f),
    onTertiaryContainer = NeonPurpleSoft,
    background = BgDark,
    onBackground = TextMain,
    surface = CardSolid,
    onSurface = TextMain,
    surfaceVariant = CardGlass,
    onSurfaceVariant = TextMuted,
    outline = SurfaceBorder,
    error = StatusError,
    onError = TextMain,
)

@Composable
fun Chai65Theme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = Chai65DarkColorScheme,
        typography = AppTypography,
        content = content,
    )
}
