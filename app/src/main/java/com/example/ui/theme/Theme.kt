package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val labelAr: String) {
    SYSTEM("النظام"),
    LIGHT("فاتح"),
    DARK("ليلي")
}

private val LightColorScheme = lightColorScheme(
    primary = MintLightPrimary,
    onPrimary = MintLightOnPrimary,
    primaryContainer = MintLightPrimaryContainer,
    onPrimaryContainer = MintLightOnPrimaryContainer,
    secondary = MintLightSecondary,
    onSecondary = MintLightOnSecondary,
    secondaryContainer = MintLightSecondaryContainer,
    onSecondaryContainer = MintLightOnSecondaryContainer,
    tertiary = MintLightTertiary,
    onTertiary = MintLightOnTertiary,
    tertiaryContainer = MintLightTertiaryContainer,
    onTertiaryContainer = MintLightOnTertiaryContainer,
    background = MintLightBackground,
    onBackground = MintLightOnBackground,
    surface = MintLightSurface,
    onSurface = MintLightOnSurface,
    surfaceVariant = MintLightSurfaceVariant,
    onSurfaceVariant = MintLightOnSurfaceVariant,
    surfaceContainerLow = MintLightSurfaceContainerLow,
    surfaceContainer = MintLightSurfaceContainer,
    outline = MintLightOutline,
    outlineVariant = MintLightOutlineVariant,
    error = MintLightError,
    errorContainer = MintLightErrorContainer,
    onErrorContainer = MintLightOnErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = MintDarkPrimary,
    onPrimary = MintDarkOnPrimary,
    primaryContainer = MintDarkPrimaryContainer,
    onPrimaryContainer = MintDarkOnPrimaryContainer,
    secondary = MintDarkSecondary,
    onSecondary = MintDarkOnSecondary,
    secondaryContainer = MintDarkSecondaryContainer,
    onSecondaryContainer = MintDarkOnSecondaryContainer,
    tertiary = MintDarkTertiary,
    onTertiary = MintDarkOnTertiary,
    tertiaryContainer = MintDarkTertiaryContainer,
    onTertiaryContainer = MintDarkOnTertiaryContainer,
    background = MintDarkBackground,
    onBackground = MintDarkOnBackground,
    surface = MintDarkSurface,
    onSurface = MintDarkOnSurface,
    surfaceVariant = MintDarkSurfaceVariant,
    onSurfaceVariant = MintDarkOnSurfaceVariant,
    surfaceContainerLow = MintDarkSurfaceContainerLow,
    surfaceContainer = MintDarkSurfaceContainer,
    outline = MintDarkOutline,
    outlineVariant = MintDarkOutlineVariant,
    error = MintDarkError,
    errorContainer = MintDarkErrorContainer,
    onErrorContainer = MintDarkOnErrorContainer
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun StickerMakerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDarkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDarkTheme
                    isAppearanceLightNavigationBars = !isDarkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
