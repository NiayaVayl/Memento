package com.memento.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private fun MementoPalette.scheme() = (if (dark) darkColorScheme() else lightColorScheme()).copy(
    primary = if (dark) Accent else AccentDeep,
    onPrimary = if (dark) OnAccent else Paper,
    primaryContainer = WarmContainer,
    onPrimaryContainer = Ink,
    secondary = MarkerText,
    onSecondary = Paper,
    secondaryContainer = Kraft,
    onSecondaryContainer = Ink,
    background = Desk,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = PaperShade,
    onSurfaceVariant = InkSoft,
    outline = PencilMark,
    outlineVariant = PaperShade,
    error = Red,
    onError = Paper,
)

private val dayScheme = DayPalette.scheme()
private val nightScheme = NightPalette.scheme()

@Composable
fun MementoTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides if (dark) NightPalette else DayPalette) {
        MaterialTheme(
            colorScheme = if (dark) nightScheme else dayScheme,
            typography = MementoTypography,
            shapes = MementoShapes,
            content = content,
        )
    }
}
