package com.memento.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.memento.core.common.TestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end navigation smoke tests running against the real MainActivity on a device/emulator.
 * Each destination is backed by its real screen; titles are asserted through the shared top bar.
 *
 * Recording is tested from its permission screen when RECORD_AUDIO is not granted; if permission
 * is already granted the screen immediately prepares local recognition, which still shows the
 * same title and can be exited back to Home.
 */
@RunWith(AndroidJUnit4::class)
class MementoNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeIsTheStartDestination() {
        composeRule.onNodeWithTag(TestTags.HOME_SCREEN).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.MIC_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.SEARCH_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.HISTORY_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.SETTINGS_BUTTON).assertIsDisplayed()
    }

    @Test
    fun microphoneButtonOpensRecordingAndBackReturnsHome() {
        openAndReturn(
            actionTag = TestTags.MIC_BUTTON,
            expectedTitle = R.string.recording_title,
        )
    }

    @Test
    fun searchButtonOpensSearchAndBackReturnsHome() {
        openAndReturn(
            actionTag = TestTags.SEARCH_BUTTON,
            expectedTitle = R.string.search_title,
        )
    }

    @Test
    fun historyButtonOpensHistoryAndBackReturnsHome() {
        openAndReturn(
            actionTag = TestTags.HISTORY_BUTTON,
            expectedTitle = R.string.history_title,
        )
    }

    @Test
    fun settingsButtonOpensSettingsAndBackReturnsHome() {
        openAndReturn(
            actionTag = TestTags.SETTINGS_BUTTON,
            expectedTitle = R.string.settings_title,
        )
    }

    @Test
    fun everyPrimaryDestinationCanBeOpenedSequentially() {
        val destinations = listOf(
            TestTags.MIC_BUTTON to R.string.recording_title,
            TestTags.SEARCH_BUTTON to R.string.search_title,
            TestTags.HISTORY_BUTTON to R.string.history_title,
            TestTags.SETTINGS_BUTTON to R.string.settings_title,
        )

        destinations.forEach { (actionTag, titleRes) ->
            openAndReturn(actionTag = actionTag, expectedTitle = titleRes)
        }
    }

    private fun openAndReturn(actionTag: String, expectedTitle: Int) {
        val expected = composeRule.activity.getString(expectedTitle)

        composeRule.onNodeWithTag(actionTag).performClick()
        composeRule.onNodeWithTag(TestTags.TOP_BAR_TITLE)
            .assertIsDisplayed()
            .assertTextEquals(expected)

        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()
        if (actionTag == TestTags.MIC_BUTTON) {
            // A live microphone first drains pending speech and saves in Room before popping.
            composeRule.waitUntil(60_000) {
                composeRule.onAllNodesWithTag(TestTags.HOME_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
        }
        composeRule.onNodeWithTag(TestTags.HOME_SCREEN).assertIsDisplayed()
    }
}
