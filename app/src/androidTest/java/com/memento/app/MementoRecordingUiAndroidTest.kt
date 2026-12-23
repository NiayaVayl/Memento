package com.memento.app

import android.Manifest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.memento.core.common.TestTags
import com.memento.speech.model.SenseVoiceAndroidRuntime
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Phase 6 top-level integration smoke: real MainActivity + RecordingScreen + production
 * RecordingViewModel (real AudioRecord + real bundled SenseVoice + Room auto-save) → NoteDetail.
 *
 * The emulator has no host microphone input, so the recorded text can be empty/one short token;
 * this test asserts the wiring and lifecycle (permission → listening → real timer → stop →
 * save → detail), not recognition quality. Recognition quality is covered by
 * RecordingPipelineAndroidTest and SenseVoiceEngineAndroidTest using recorded WAV fixtures.
 */
@RunWith(AndroidJUnit4::class)
class MementoRecordingUiAndroidTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext

    @Before
    fun setUp() {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        instrumentation.uiAutomation.grantRuntimePermission(
            targetContext.packageName,
            Manifest.permission.RECORD_AUDIO,
        )
    }

    @Test
    fun microphoneToDetail_usesRealRecorderEngineAndAutoSave() {
        val listening = targetContext.getString(R.string.recording_status_listening)
        composeRule.waitUntil(60_000) {
            composeRule.onAllNodesWithTag(TestTags.HOME_SCREEN).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(TestTags.MIC_BUTTON).performClick()
        composeRule.waitUntil(60_000) {
            composeRule.onAllNodesWithTag(TestTags.RECORDING_SCREEN).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(240_000) {
            composeRule.onAllNodesWithText(listening).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitUntil(30_000) {
            val timer = runCatching {
                composeRule.onNodeWithTag(TestTags.RECORDING_TIMER)
                    .fetchSemanticsNode()
                    .config[SemanticsProperties.Text]
                    .joinToString("") { it.text }
            }.getOrNull()
            val seconds = timer?.split(":")?.lastOrNull()?.toIntOrNull() ?: 0
            seconds >= 2
        }
        composeRule.onNodeWithTag(TestTags.RECORDING_PAUSE).assertIsDisplayed().performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText(targetContext.getString(R.string.recording_status_paused))
                .fetchSemanticsNodes().isNotEmpty()
        }
        fun timerText() = composeRule.onNodeWithTag(TestTags.RECORDING_TIMER)
            .fetchSemanticsNode().config[SemanticsProperties.Text].first().text
        val pausedAt = timerText()
        Thread.sleep(1150)
        org.junit.Assert.assertEquals(pausedAt, timerText())
        composeRule.onNodeWithTag(TestTags.RECORDING_PAUSE).performClick()
        composeRule.waitUntil(10_000) { timerText() != pausedAt }
        composeRule.onNodeWithTag(TestTags.RECORDING_MIC_BUTTON).assertIsDisplayed().performClick()
        composeRule.waitUntil(180_000) {
            composeRule.onAllNodesWithTag(TestTags.NOTE_CONTENT_FIELD).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(TestTags.NOTE_CONTENT_FIELD).assertIsDisplayed()
    }
}
