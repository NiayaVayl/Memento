package com.memento.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.memento.core.common.TestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end navigation smoke tests running against the real MainActivity on a device/emulator.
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
            expectedTitle = R.string.placeholder_recording_title,
        )
    }

    @Test
    fun searchButtonOpensSearchAndBackReturnsHome() {
        openAndReturn(
            actionTag = TestTags.SEARCH_BUTTON,
            expectedTitle = R.string.placeholder_search_title,
        )
    }

    @Test
    fun historyButtonOpensHistoryAndBackReturnsHome() {
        openAndReturn(
            actionTag = TestTags.HISTORY_BUTTON,
            expectedTitle = R.string.placeholder_history_title,
        )
    }

    @Test
    fun settingsButtonOpensSettingsAndBackReturnsHome() {
        openAndReturn(
            actionTag = TestTags.SETTINGS_BUTTON,
            expectedTitle = R.string.placeholder_settings_title,
        )
    }

    @Test
    fun everyPrimaryDestinationCanBeOpenedSequentially() {
        val destinations = listOf(
            TestTags.MIC_BUTTON to R.string.placeholder_recording_title,
            TestTags.SEARCH_BUTTON to R.string.placeholder_search_title,
            TestTags.HISTORY_BUTTON to R.string.placeholder_history_title,
            TestTags.SETTINGS_BUTTON to R.string.placeholder_settings_title,
        )

        destinations.forEach { (actionTag, titleRes) ->
            openAndReturn(actionTag = actionTag, expectedTitle = titleRes)
        }
    }

    private fun openAndReturn(actionTag: String, expectedTitle: Int) {
        val expected = composeRule.activity.getString(expectedTitle)

        composeRule.onNodeWithTag(actionTag).performClick()
        composeRule.onNodeWithTag(TestTags.PLACEHOLDER_TITLE).assertIsDisplayed().assertTextEquals(expected)

        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()
        composeRule.onNodeWithTag(TestTags.HOME_SCREEN).assertIsDisplayed()
    }
}
