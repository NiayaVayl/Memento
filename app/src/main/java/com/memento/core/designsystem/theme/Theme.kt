package com.memento.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * Memento ships a single, fixed "sketchbook" light theme: sage desk, paper sheets, ink text and
 * marker accents. Dynamic color is disabled so the hand-drawn identity stays consistent.
 */
private val MementoSketchColorScheme = lightColorScheme(
    primary = MementoColors.Accent,
    onPrimary = MementoColors.OnAccent,
    primaryContainer = MementoColors.StickyOrange,
    onPrimaryContainer = MementoColors.Ink,
    secondary = MementoColors.MarkerText,
    onSecondary = MementoColors.Paper,
    secondaryContainer = MementoColors.Kraft,
    onSecondaryContainer = MementoColors.Ink,
    background = MementoColors.Desk,
    onBackground = MementoColors.Ink,
    surface = MementoColors.Paper,
    onSurface = MementoColors.Ink,
    surfaceVariant = MementoColors.PaperShade,
    onSurfaceVariant = MementoColors.InkSoft,
    outline = MementoColors.PencilMark,
    outlineVariant = MementoColors.PaperShade,
    error = MementoColors.Red,
    onError = MementoColors.Paper,
)

@Composable
fun MementoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MementoSketchColorScheme,
        typography = MementoTypography,
        shapes = MementoShapes,
        content = content,
    )
}
