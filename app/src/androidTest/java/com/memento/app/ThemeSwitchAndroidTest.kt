package com.memento.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.memento.core.designsystem.theme.LocalChangeTheme
import com.memento.core.designsystem.theme.ThemeMode
import com.memento.core.designsystem.theme.themeChoice
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ThemeSwitchAndroidTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun pointerUsesItsOwnOriginAndAccessibleClickFallsBackToCenter() {
        val clicks = mutableListOf<Offset?>()
        compose.setContent {
            CompositionLocalProvider(LocalChangeTheme provides { _, origin -> clicks.add(origin) }) {
                Box(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.offset(24.dp, 40.dp).size(120.dp, 48.dp)
                            .testTag("theme").themeChoice(ThemeMode.Dark, "Dark"),
                    )
                }
            }
        }
        val button = compose.onNodeWithTag("theme")
        val bounds = button.fetchSemanticsNode().boundsInRoot
        val touch = Offset(14f, 22f)
        val mouse = Offset(bounds.width - 15f, 30f)
        button.performTouchInput { click(touch) }
        button.performMouseInput { click(mouse) }
        button.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.runOnIdle {
            assertEquals(listOf(bounds.topLeft + touch, bounds.topLeft + mouse, bounds.center), clicks)
        }
    }
}
