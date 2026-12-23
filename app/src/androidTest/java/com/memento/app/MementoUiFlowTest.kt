package com.memento.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.memento.core.common.TestTags
import com.memento.data.database.AppDatabase
import com.memento.data.title.KeywordIndexer
import com.memento.data.repository.NoteRepositoryImpl
import com.memento.domain.model.Note
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun saveAudioTogglePersists_andDetailShowsPlayableAudioForSavedNotes(): Unit = runBlocking {
        val audioDirectory = java.io.File(context.filesDir, "audio").apply { mkdirs() }
        val audioFile = java.io.File(audioDirectory, "ui-flow-test.wav").apply { delete() }
        writeValidWav(audioFile)
        val audioId = seed(
            Note(
                title = "带录音的便签",
                content = "含原始录音的正文",
                audioPath = audioFile.absolutePath,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                durationMs = 2_000L,
            ),
        ).single()
        try {
            launch()
            composeRule.onNodeWithTag(TestTags.SETTINGS_BUTTON).performClick()
            waitForTag(TestTags.SETTINGS_SCREEN)
            composeRule.onNodeWithTag(TestTags.SETTINGS_SAVE_AUDIO_ROW).performScrollTo().assertIsDisplayed().performClick()
            waitForText("已开启")
            assertEquals(
                true,
                context.getSharedPreferences("memento_settings", 0).getBoolean("save_audio", false),
            )
            composeRule.onNodeWithTag(TestTags.SETTINGS_SAVE_AUDIO_ROW).performScrollTo().performClick()
            waitForText("已关闭")
            assertEquals(
                false,
                context.getSharedPreferences("memento_settings", 0).getBoolean("save_audio", true),
            )

            composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()
            waitForTag(TestTags.HOME_SCREEN)
            composeRule.onNodeWithTag(TestTags.noteItem(audioId)).performClick()
            waitForTag(TestTags.NOTE_CONTENT_FIELD)
            waitForTag(TestTags.NOTE_AUDIO_ROW)
            composeRule.onNodeWithTag(TestTags.NOTE_AUDIO_ROW).assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.NOTE_AUDIO_BUTTON).assertIsDisplayed().performClick()
            waitForText("停止播放")
            composeRule.onNodeWithTag(TestTags.NOTE_AUDIO_BUTTON).performClick()
            waitForText("播放录音")

            // Deleting the note through the real UI also removes its managed WAV.
            composeRule.onNodeWithTag(TestTags.NOTE_DELETE_BUTTON).performClick()
            waitForTag(TestTags.NOTE_DELETE_CONFIRM)
            composeRule.onNodeWithTag(TestTags.NOTE_DELETE_CONFIRM).performClick()
            waitForTag(TestTags.HOME_SCREEN)
            assertEquals(0, countRows())
            assertEquals(false, audioFile.exists())
        } finally {
            audioFile.delete()
        }
    }

    private fun writeValidWav(file: java.io.File) {
        val samples = 3_200 // 0.2 s at 16 kHz
        val dataBytes = samples * 2
        val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataBytes)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1)
        header.putShort(1)
        header.putInt(16_000)
        header.putInt(32_000)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataBytes)
        val silence = ByteArray(dataBytes)
        file.outputStream().use { out ->
            out.write(header.array())
            out.write(silence)
        }
    }

    @Test
    fun interruptedAudioAppearsOnHomeAndOpensPlayableNote() {
        val draft = com.memento.speech.audio.RecordingDraft.begin(java.io.File(context.filesDir, "audio"), "zh")
        try {
            writeValidWav(draft.file)
            draft.release()
            launch()
            val label = context.getString(R.string.home_recovered_audio)
            waitForText(label, 30)
            val action = composeRule.onNodeWithText(label).assertIsDisplayed()
            val header = composeRule.onNodeWithTag(TestTags.SETTINGS_BUTTON).getUnclippedBoundsInRoot()
            assertTrue(action.getUnclippedBoundsInRoot().top >= header.bottom)
            action.performClick()
            waitForTag(TestTags.NOTE_AUDIO_BUTTON, 20)
            composeRule.onNodeWithTag(TestTags.NOTE_AUDIO_BUTTON).assertIsDisplayed()
            assertEquals(1, countRows())
        } finally {
            draft.complete()
            draft.file.delete()
        }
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
        waitForTag(TestTags.NOTE_CONTENT_FIELD)
        composeRule.onNodeWithTag(TestTags.NOTE_TITLE_FIELD).assertTextContains("Meeting Notes")
        composeRule.onNodeWithTag(TestTags.NOTE_CONTENT_FIELD).assertTextContains("Discuss the API design")
    }

    private fun screenshot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("screenshots") != "true") return
        composeRule.waitForIdle()
        android.os.SystemClock.sleep(650)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        java.io.File(context.filesDir, "$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test
    fun indexedNotesFilterAndOpenRelated() {
        val now = System.currentTimeMillis()
        val (id, other) = seed(
            note("", "今天试了两种语音识别的解码策略。就立刻输出速度快，但容易漏字。明天再比较速度和准确率，选一个适合离线语音识别的方案。", now),
            note("通勤录音实测", "地铁里的语音识别容易漏掉第一个字。下次带上麦克风，分别在站台和车厢里试试语音识别。", now - 3600000),
            note("", "语音识别的短便签，只能从正文搜到。", now - 7200000),
        )
        launch()
        waitForTag(TestTags.noteItem(id), 25)
        composeRule.onNodeWithTag(TestTags.noteItem(id)).performClick()
        waitForTag("related-$other", 90)
        composeRule.onNodeWithTag(TestTags.NOTE_TITLE_FIELD).assertDoesNotExist()
        screenshot("keywords-detail")
        composeRule.onNodeWithTag("keyword-语音识别").assertTextEquals("语音识别").performClick()
        waitForTag(TestTags.searchResult(id))
        waitForTag(TestTags.searchResult(other))
        composeRule.onNodeWithTag(TestTags.SEARCH_FIELD).assertTextEquals("语音识别")
        waitForText(context.getString(R.string.keyword_result_count, 2))
        screenshot("keywords-filter")
        composeRule.onNodeWithTag(TestTags.SEARCH_FIELD).performTextReplacement("语音识")
        waitForText(context.getString(R.string.search_result_count, 3))
        composeRule.onNodeWithTag(TestTags.SEARCH_FIELD).performTextReplacement("#语音识别")
        waitForText(context.getString(R.string.keyword_result_count, 2))
        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()
        waitForTag("related-$other")
        composeRule.onNodeWithTag("related-$other").performScrollTo().performClick()
        waitForTag(TestTags.NOTE_TITLE_FIELD)
        composeRule.onNodeWithTag(TestTags.NOTE_TITLE_FIELD).assertTextContains("通勤录音实测")
    }

    @Test
    fun manualTitleSurvivesReindex() {
        val body = "明天讨论语音识别的解码策略，记录识别过程中的首字延迟，再对比速度和准确率。"
        val id = seed(note("", body)).single()
        launch()
        waitForTag(TestTags.noteItem(id), 25)
        composeRule.onNodeWithTag(TestTags.noteItem(id)).performClick()
        waitForText(context.getString(R.string.add_title))
        composeRule.onNodeWithText(context.getString(R.string.add_title)).performClick()
        composeRule.onNodeWithTag(TestTags.NOTE_TITLE_FIELD).performTextReplacement("手动笔记")
        composeRule.onNodeWithTag(TestTags.NOTE_CONTENT_FIELD).performTextReplacement(body + "下周再验证。")
        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()
        waitForTag(TestTags.noteItem(id))
        val db = AppDatabase.create(context).also { verifier = it }
        composeRule.waitUntil(60_000) { runBlocking { db.noteDao().getById(id)?.keywordVersion == KeywordIndexer.VERSION } }
        val saved = runBlocking { db.noteDao().getById(id)!! }
        assertEquals("手动笔记", saved.title)
        assertEquals(true, saved.manual)
        assertEquals(body + "下周再验证。", saved.content)
    }

    @Test
    fun keywordsFollowBodyLengthAcrossEdits() {
        val short = "下班路上买一束向日葵。"
        val long = "嗯，关于周末露营计划，周六早上八点在公园门口集合。记得带上帐篷和野餐垫，回程顺路去看日落。"
        val now = System.currentTimeMillis()
        val (id, longId) = seed(
            note(short.dropLast(1), short, createdAt = now, durationMs = 5000),
            note(long.substringBefore("。"), long, createdAt = now - 60000),
        )
        launch()
        waitForTag(TestTags.noteItem(id))
        composeRule.onNodeWithText(short.dropLast(1)).assertDoesNotExist()
        composeRule.onNodeWithTag(TestTags.noteItem(id)).assertTextContains(short).performClick()
        waitForTag(TestTags.NOTE_CONTENT_FIELD)
        val title = composeRule.onNodeWithTag(TestTags.NOTE_TITLE_FIELD)
        val body = composeRule.onNodeWithTag(TestTags.NOTE_CONTENT_FIELD)
        title.assertDoesNotExist()
        screenshot("keywords-short")
        body.assertTextContains(short).performTextReplacement(long)
        title.assertDoesNotExist()
        val db = AppDatabase.create(context).also { verifier = it }
        composeRule.waitUntil(60_000) { runBlocking { db.noteDao().indexed(id)!!.tags.isNotEmpty() } }
        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()

        waitForTag(TestTags.noteItem(id))
        composeRule.onNodeWithTag(TestTags.noteItem(id)).assertTextContains(long).performClick()
        waitForTag(TestTags.NOTE_CONTENT_FIELD)
        body.performTextReplacement(short)
        title.assertDoesNotExist()
        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()
        waitForTag(TestTags.HISTORY_BUTTON)
        openHistory()
        waitForTag(TestTags.historyNoteItem(longId))
        composeRule.onNodeWithTag(TestTags.historyNoteItem(id)).assertTextContains(short)
        composeRule.onNodeWithTag(TestTags.historyNoteItem(longId)).assertTextContains(long)
        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()
        waitForTag(TestTags.SEARCH_BUTTON)
        composeRule.onNodeWithTag(TestTags.SEARCH_BUTTON).performClick()
        waitForTag(TestTags.SEARCH_FIELD)
        composeRule.onNodeWithTag(TestTags.SEARCH_FIELD).performTextInput("向日葵")
        waitForTag(TestTags.searchResult(id))
        composeRule.onNodeWithText(short.dropLast(1)).assertDoesNotExist()
        composeRule.onNodeWithTag(TestTags.searchResult(id)).assertTextContains(short)
    }

    @Test
    fun detailPaperFitsShortNotesAndScrollsForLongNotes() {
        val title = "把今天散步时想到的几个小点子记下来"
        val now = System.currentTimeMillis()
        val (id, longId) = seed(
            note(title, "明早再看。", createdAt = now),
            note("长便签", "这是一条较长的便签。\n".repeat(60), createdAt = now - 1000L),
        )
        launch()
        waitForTag(TestTags.noteItem(id))
        composeRule.onNodeWithTag(TestTags.noteItem(id)).performClick()
        waitForTag(TestTags.NOTE_CONTENT_FIELD)

        val paper = composeRule.onNodeWithTag(TestTags.NOTE_PAPER)
        val body = composeRule.onNodeWithTag(TestTags.NOTE_CONTENT_FIELD)
        val status = composeRule.onNodeWithTag(TestTags.NOTE_SAVE_STATUS)
        val shortPaper = paper.getUnclippedBoundsInRoot()
        val shortBody = body.getUnclippedBoundsInRoot()
        assertTrue("One sentence should not reserve a whole page", shortBody.bottom - shortBody.top < 140.dp)
        assertTrue(
            "Paper should end just below the save status",
            shortPaper.bottom - status.getUnclippedBoundsInRoot().bottom <= 24.dp,
        )

        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()
        waitForTag(TestTags.HISTORY_BUTTON)
        openHistory()
        waitForTag(TestTags.historyNoteItem(longId))
        composeRule.onNodeWithTag(TestTags.historyNoteItem(longId)).performScrollTo().performClick()
        waitForTag(TestTags.NOTE_CONTENT_FIELD)
        val longPaper = paper.getUnclippedBoundsInRoot()
        assertTrue(longPaper.bottom - longPaper.top > shortPaper.bottom - shortPaper.top)
        status.performScrollTo().assertIsDisplayed()
    }

    @Test
    fun editAutoSavesAndDeleteRemovesTheNote() {
        val id = seed(note("原始标题", "原始正文。")).single()
        launch()
        waitForTag(TestTags.noteItem(id))
        composeRule.onNodeWithTag(TestTags.noteItem(id)).performClick()
        waitForTag(TestTags.NOTE_CONTENT_FIELD)

        composeRule.onNodeWithTag(TestTags.NOTE_TITLE_FIELD).performTextReplacement("编辑后的标题")
        composeRule.onNodeWithTag(TestTags.NOTE_CONTENT_FIELD).performTextReplacement("编辑后的正文内容。")
        composeRule.onNodeWithTag(TestTags.BACK_BUTTON).performClick()

        waitForTag(TestTags.HOME_SCREEN)
        waitForText("编辑后的标题", timeoutSeconds = 10)
        composeRule.onNodeWithText("编辑后的标题").assertIsDisplayed()

        // The edited note is still one real row and can be reopened.
        composeRule.onNodeWithTag(TestTags.noteItem(id)).performClick()
        waitForTag(TestTags.NOTE_CONTENT_FIELD)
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

        composeRule.onNodeWithTag(TestTags.SETTINGS_DELETE_ALL_ROW).performScrollTo().performClick()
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
