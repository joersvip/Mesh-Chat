package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryCyan,
    secondary = SecondaryTeal,
    tertiary = AccentGreen,
    background = DarkBg,
    surface = ObsidianSurface,
    surfaceVariant = SlateVariant,
    onPrimary = OnPrimaryBlack,
    onSecondary = TextWhite,
    onBackground = TextWhite,
    onSurface = TextWhite,
    onSurfaceVariant = TextSecondaryDim,
    error = AlertOrange
)

// Extra light-specific helper declared before usage
private val ColorPrimaryBgLight = androidx.compose.ui.graphics.Color(0xFFE0F7FA)

// Clean minimalist light theme in case the system explicitly requests light mode
private val LightColorScheme = lightColorScheme(
    primary = SecondaryTeal,
    secondary = PrimaryCyan,
    tertiary = AccentGreen,
    background = TextWhite,
    surface = TextWhite,
    surfaceVariant = ColorPrimaryBgLight,
    onPrimary = TextWhite,
    onSecondary = OnPrimaryBlack,
    onBackground = OnPrimaryBlack,
    onSurface = OnPrimaryBlack,
    onSurfaceVariant = TextMuted,
    error = AlertOrange
)

@Composable
fun MeshTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else DarkColorScheme // Force dark-mode by default as requested

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
