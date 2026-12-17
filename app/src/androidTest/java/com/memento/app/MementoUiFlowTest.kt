package com.memento.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.memento.core.common.TestTags
import com.memento.data.database.AppDatabase
import com.memento.data.repository.NoteRepositoryImpl
import com.memento.domain.model.Note
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

/**
 * Phase 5 real UI flow tests: real MainActivity + real Room database seeded through the
 * production AppDatabase, then assertions against the actual Compose screens.
 */
@RunWith(AndroidJUnit4::class)
class MementoUiFlowTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var scenario: ActivityScenario<MainActivity>? = null
    private var verifier: AppDatabase? = null

    @Before
    fun setUp() {
        val database = AppDatabase.create(context)
        runBlocking { database.noteDao().deleteAll() }
        database.close()
        context.getSharedPreferences("memento_settings", 0).edit().clear().commit()
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
        verifier?.close()
        verifier = null
    }

    private fun seed(vararg notes: Note): List<Long> = runBlocking {
        val database = AppDatabase.create(context)
        try {
            val repository = NoteRepositoryImpl(database.noteDao())
            notes.map { repository.insertNote(it) }
        } finally {
            database.close()
        }
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForTag(tag: String, timeoutSeconds: Long = 8) {
        composeRule.waitUntil(TimeUnit.SECONDS.toMillis(timeoutSeconds)) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForText(text: String, timeoutSeconds: Long = 8) {
        composeRule.waitUntil(TimeUnit.SECONDS.toMillis(timeoutSeconds)) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun note(
        title: String,
        content: String,
        createdAt: Long = System.currentTimeMillis(),
        durationMs: Long = 42_000L,
    ) = Note(
        title = title,
        content = content,
        createdAt = createdAt,
        updatedAt = createdAt,
        durationMs = durationMs,
    )

    private fun openHistory() {
        composeRule.onNodeWithTag(TestTags.HISTORY_BUTTON).performClick()
        waitForTag(TestTags.HISTORY_SCREEN)
    }

    @Test
    fun homeHistoryAndSearchShowRealRows_andOpenDetail() {
        val now = System.currentTimeMillis()
        val (projectId, meetingId, oldId) = seed(
            note("项目计划", "完成 Room 数据库与界面接线", createdAt = now),
            note("Meeting Notes", "Discuss the API design", createdAt = now - TimeUnit.DAYS.toMillis(1)),
            note("旧想法", "更早的一条记录", createdAt = now - TimeUnit.DAYS.toMillis(3)),
        )
        launch()

        waitForTag(TestTags.noteItem(projectId))
        composeRule.onNodeWithTag(TestTags.noteItem(projectId)).assertIsDisplayed()

        // History groups real rows by creation date.
        openHistory()
        composeRule.onNodeWithTag(TestTags.HISTORY_SECTION_TODAY).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.HISTORY_SECTION_YESTERDAY).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.HISTORY_SECTION_EARLIER).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.historyNoteItem(projectId)).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.historyNoteItem(meetingId)).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.historyNoteItem(oldId)).assertIsDisplayed()
        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()
        waitForTag(TestTags.HOME_SCREEN)

        // Search title/content and open the detail screen from the result.
        composeRule.onNodeWithTag(TestTags.SEARCH_BUTTON).performClick()
        waitForTag(TestTags.SEARCH_SCREEN)
        composeRule.onNodeWithTag(TestTags.SEARCH_FIELD).performTextInput("api")
        waitForTag(TestTags.searchResult(meetingId))
        composeRule.onNodeWithTag(TestTags.searchResult(meetingId)).assertIsDisplayed().performClick()
        waitForTag(TestTags.NOTE_DETAIL_SCREEN)
        composeRule.onNodeWithTag(TestTags.NOTE_TITLE_FIELD).assertTextContains("Meeting Notes")
        composeRule.onNodeWithTag(TestTags.NOTE_CONTENT_FIELD).assertTextContains("Discuss the API design")
    }

    @Test
    fun editAutoSavesAndDeleteRemovesTheNote() {
        val id = seed(note("原始标题", "原始正文。")).single()
        launch()
        waitForTag(TestTags.noteItem(id))
        composeRule.onNodeWithTag(TestTags.noteItem(id)).performClick()
        waitForTag(TestTags.NOTE_DETAIL_SCREEN)

        composeRule.onNodeWithTag(TestTags.NOTE_TITLE_FIELD).performTextReplacement("编辑后的标题")
        composeRule.onNodeWithTag(TestTags.NOTE_CONTENT_FIELD).performTextReplacement("编辑后的正文内容。")
        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()

        waitForTag(TestTags.HOME_SCREEN)
        waitForText("编辑后的标题", timeoutSeconds = 10)
        composeRule.onNodeWithText("编辑后的标题").assertIsDisplayed()

        // The edited note is still one real row and can be reopened.
        composeRule.onNodeWithTag(TestTags.noteItem(id)).performClick()
        waitForTag(TestTags.NOTE_DETAIL_SCREEN)
        composeRule.onNodeWithTag(TestTags.NOTE_TITLE_FIELD).assertTextContains("编辑后的标题")
        composeRule.onNodeWithTag(TestTags.NOTE_CONTENT_FIELD).assertTextContains("编辑后的正文内容。")

        composeRule.onNodeWithTag(TestTags.NOTE_DELETE_BUTTON).performClick()
        waitForTag(TestTags.NOTE_DELETE_CONFIRM)
        composeRule.onNodeWithTag(TestTags.NOTE_DELETE_CONFIRM).performClick()
        waitForTag(TestTags.HOME_SCREEN)
        waitForText("你的灵感将从这里开始。")
        assertEquals(0, countRows())
    }

    @Test
    fun settingsLanguagePersists_andDeleteAllClearsNotes() {
        seed(note("将被删除", "删除全部测试"))
        launch()
        composeRule.onNodeWithTag(TestTags.SETTINGS_BUTTON).performClick()
        waitForTag(TestTags.SETTINGS_SCREEN)

        composeRule.onNodeWithTag(TestTags.SETTINGS_LANGUAGE_ROW).performClick()
        waitForTag(TestTags.SETTINGS_LANGUAGE_DIALOG)
        composeRule.onNodeWithTag(TestTags.settingsLanguageOption("zh")).performClick()
        waitForText("中文普通话")
        assertEquals(
            "zh",
            context.getSharedPreferences("memento_settings", 0).getString("recognition_language", null),
        )

        composeRule.onNodeWithTag(TestTags.SETTINGS_DELETE_ALL_ROW).performClick()
        waitForTag(TestTags.SETTINGS_DELETE_DIALOG)
        composeRule.onNodeWithTag(TestTags.SETTINGS_DELETE_CONFIRM).performClick()
        composeRule.waitUntil(TimeUnit.SECONDS.toMillis(8)) { countRows() == 0 }

        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()
        waitForTag(TestTags.HOME_SCREEN)
        waitForText("你的灵感将从这里开始。")
    }

    private fun countRows(): Int {
        val database = verifier ?: AppDatabase.create(context).also { verifier = it }
        return runBlocking { database.noteDao().count() }
    }
}
