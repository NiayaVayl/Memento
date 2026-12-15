package com.memento.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * Memento currently ships a single, fixed warm-light theme. Dynamic color is intentionally
 * disabled so the product identity stays consistent across devices.
 */
private val MementoLightColorScheme = lightColorScheme(
    primary = MementoColors.AccentDeep,
    onPrimary = MementoColors.OnAccent,
    primaryContainer = MementoColors.Beige,
    onPrimaryContainer = MementoColors.PrimaryText,
    secondary = MementoColors.Accent,
    onSecondary = MementoColors.PrimaryText,
    secondaryContainer = MementoColors.Beige,
    onSecondaryContainer = MementoColors.PrimaryText,
    background = MementoColors.Background,
    onBackground = MementoColors.PrimaryText,
    surface = MementoColors.Surface,
    onSurface = MementoColors.PrimaryText,
    surfaceVariant = MementoColors.Beige,
    onSurfaceVariant = MementoColors.SecondaryTextDeep,
    outline = MementoColors.Divider,
    outlineVariant = MementoColors.Divider,
    error = MementoColors.Error,
)

@Composable
fun MementoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MementoLightColorScheme,
        typography = MementoTypography,
        shapes = MementoShapes,
        content = content,
    )
}
