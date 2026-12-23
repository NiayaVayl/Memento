package com.memento.core.designsystem.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class ThemeTest {
    @Test
    fun onlySystemModeFollowsTheDevice() {
        for (night in listOf(true, false)) {
            assertEquals(night, ThemeMode.System.isDark(night))
            assertTrue(ThemeMode.Dark.isDark(night))
            assertFalse(ThemeMode.Light.isDark(night))
        }
    }

    @Test
    fun revealReachesExactlyTheFarthestCorner() {
        for ((w, h) in listOf(360f to 800f, 800f to 360f)) {
            val corners = listOf(Offset.Zero, Offset(w, 0f), Offset(0f, h), Offset(w, h))
            for (point in corners + listOf(Offset(12.7f, 217.8f), Offset(w / 2, h / 2))) {
                val expected = corners.maxOf { (it - point).getDistance() }
                assertEquals(expected, revealRadius(w, h, point), .001f)
            }
        }
    }

    @Test
    fun darkPaperAndVoiceKeyHaveReadableText() {
        fun contrast(a: Color, b: Color): Float {
            val x = a.luminance()
            val y = b.luminance()
            return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
        }
        with(NightPalette) {
            for (surface in listOf(DeskLight, Paper, Slip, Pad, Card, Photo)) {
                for (text in listOf(Ink, InkSoft, PencilText, MarkerText, Red, Green)) {
                    assertTrue("Low contrast for $text on $surface", contrast(text, surface) >= 4.5f)
                }
            }
            assertTrue(contrast(OnAccent, VoiceKey) >= 4.5f)
        }
    }
}
