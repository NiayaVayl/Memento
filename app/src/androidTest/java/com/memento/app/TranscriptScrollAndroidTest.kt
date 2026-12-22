package com.memento.app

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.memento.core.common.TestTags
import com.memento.core.designsystem.theme.MementoTheme
import com.memento.presentation.recording.RecordingPhase
import com.memento.presentation.recording.RecordingUiState
import com.memento.presentation.recording.TranscriptCard
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TranscriptScrollAndroidTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun readingEarlierLinesStopsFollowingUntilTheUserReturns() {
        val content = mutableStateOf((1..22).joinToString("\n") { "第${it}行，慢慢说。" })
        compose.setContent {
            MementoTheme {
                TranscriptCard(
                    RecordingUiState(confirmedText = content.value, partialText = "接下来"),
                    RecordingPhase.Recording,
                    Modifier.size(310.dp, 225.dp),
                )
            }
        }
        val paper = compose.onNodeWithTag(TestTags.RECORDING_TRANSCRIPT)
        val latest = compose.onNodeWithTag(TestTags.RECORDING_LATEST)
        val scrolling = compose.onNode(hasScrollAction())
        fun distance(): Float {
            val range = scrolling.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
            return range.maxValue() - range.value()
        }
        compose.waitForIdle()
        assertTrue(distance() < 2f)
        paper.performTouchInput { swipeDown(durationMillis = 650) }
        latest.assertIsDisplayed()
        compose.runOnIdle { content.value += "\n新录入的一行。\n还有一行。" }
        compose.waitForIdle()
        assertTrue(distance() > 20f)
        latest.performClick()
        compose.waitForIdle()
        assertTrue(distance() < 2f)
        latest.assertDoesNotExist()
    }
}
