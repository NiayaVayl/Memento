package com.memento.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.memento.data.database.AppDatabase
import com.memento.data.repository.NoteRepositoryImpl
import com.memento.data.title.KeywordIndexer
import com.memento.domain.usecase.KeywordExtractor
import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.NoteAutoSaver
import com.memento.domain.usecase.ObserveHistoryUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * Phase 4: real Room/SQLite integration tests. Uses in-memory databases for CRUD/Flow/search and
 * a file-backed database for "survives restart" verification. Every test asserts real rows are
 * written and read back (no fake persistence).
 */
@RunWith(AndroidJUnit4::class)
class NoteDatabaseAndroidTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: AppDatabase
    private lateinit var repository: NoteRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = NoteRepositoryImpl(database.noteDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun versionOneNotesSurviveMigration() = verifyMigration(1)

    @Test
    fun versionTwoNotesSurviveMigration() = verifyMigration(2)

    private fun verifyMigration(version: Int) = runBlocking {
        val name = "summary-migration-" + System.nanoTime() + ".db"
        try {
            context.openOrCreateDatabase(name, 0, null).use { db ->
                db.execSQL("""CREATE TABLE notes (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    title TEXT NOT NULL, content TEXT NOT NULL, audioPath TEXT, createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL, duration INTEGER NOT NULL, language TEXT NOT NULL)""")
                db.execSQL("CREATE INDEX index_notes_createdAt ON notes (createdAt)")
                db.execSQL("CREATE INDEX index_notes_updatedAt ON notes (updatedAt)")
                db.execSQL("INSERT INTO notes VALUES (1, '旧标题', '旧正文', 'voice.wav', 10, 20, 30, 'zh')")
                if (version == 2) {
                    db.execSQL("ALTER TABLE notes ADD COLUMN aiTitle TEXT")
                    db.execSQL("UPDATE notes SET aiTitle = '历史摘要'")
                }
                db.version = version
            }
            val migrated = AppDatabase.create(context, name)
            try {
                val row = migrated.noteDao().getById(1)!!
                assertEquals("旧标题", row.title)
                assertEquals("旧正文", row.content)
                assertEquals("voice.wav", row.audioPath)
                assertEquals(if (version == 2) "历史摘要" else null, row.aiTitle)
                assertEquals(20L, row.updatedAt)
                assertEquals(30L, row.duration)
                assertEquals(null, row.keywordVersion)
                assertEquals(null, row.manual)
                assertTrue(migrated.noteDao().indexed(1)!!.tags.isEmpty())
            } finally {
                migrated.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun staleIndexCannotOverwriteDraftOrRepopulateDeletedKeywords() = runBlocking {
        val dao = database.noteDao()
        val id = repository.insertNote(note("手写", "较长的原文".repeat(10), 1))
        val old = dao.getById(id)!!
        val edited = old.copy(title = "新的标题", manual = true)
        dao.update(edited)
        assertFalse(dao.attachKeywords(old, listOf("过期"), 1))
        val draft = edited.copy(content = "另一段正文".repeat(10))
        dao.update(draft)
        assertFalse(dao.attachKeywords(edited, listOf("过期"), 1))
        assertTrue(dao.attachKeywords(draft, listOf("测试主题", "语音识别"), 1))
        assertFalse(dao.attachKeywords(draft, listOf("重复任务"), 1))
        assertEquals(draft.copy(keywordVersion = 1), dao.getById(id))
        val other = repository.insertNote(note("B", "另一条长便签".repeat(8), 2))
        dao.attachKeywords(dao.getById(other)!!, listOf("测试主题"), 1)
        assertEquals(listOf(other), dao.relatedIds(id).first())
        assertEquals(listOf(other, id), repository.observeKeyword("测试主题").first().map { it.id })
        assertEquals(2, repository.observeNotesMatching("试主").first().size)
        assertTrue(repository.observeKeyword("试主").first().isEmpty())
        dao.update(draft.copy(content = "变短"))
        assertTrue(dao.indexed(id)!!.tags.isEmpty())
        assertEquals(null, dao.getById(id)!!.keywordVersion)
        dao.deleteById(other)
        assertTrue(repository.observeKeyword("测试主题").first().isEmpty())
        assertFalse(dao.attachKeywords(draft, listOf("旧结果"), 1))
    }

    @Test
    fun modelFailureYieldsSearchableFallbackAndAllowsRetry() = runBlocking {
        val dao = database.noteDao()
        val id = repository.insertNote(note("手写", "语音识别的解码策略需要比较速度和准确率。".repeat(3), 1))
        val worker = KeywordIndexer(dao, context.assets)
        val row = dao.getById(id)!!
        assertFalse(worker.index(row, KeywordExtractor { error("missing model") }))
        assertEquals(row.copy(keywordVersion = 0), dao.nextFallback(0))
        assertEquals(id, repository.observeKeyword("速度与准确率").first().single().id)
        assertTrue(worker.index(dao.getById(id)!!, KeywordExtractor { floatArrayOf(1f) }))
        assertEquals(row.copy(keywordVersion = KeywordIndexer.VERSION), dao.getById(id))
    }

    @Test
    fun refreshOldIndexOnceWithoutChangingManualFieldsOrOverwritingEdits() = runBlocking {
        val dao = database.noteDao()
        val text = "语音识别速度和准确率的平衡，核心在于解码策略。结合上下文才能理解说话人的意思。"
        val id = repository.insertNote(note("我的标题", text, 1, audioPath = "voice.wav").copy(manual = true))
        val original = dao.getById(id)!!
        dao.attachKeywords(original, listOf("于解码策略", "整句话"), 1)
        val pending = dao.nextPending(id, KeywordIndexer.VERSION)
        val snapshot = pending.first()!!
        val worker = KeywordIndexer(dao, context.assets)
        worker.index(snapshot, KeywordExtractor())
        assertEquals(original.copy(keywordVersion = KeywordIndexer.VERSION), dao.getById(id))
        assertEquals(null, pending.first())
        assertTrue(repository.observeKeyword("整句话").first().isEmpty())
        assertEquals(id, repository.observeKeyword("解码策略").first().single().id)
        assertFalse(dao.attachKeywords(snapshot, listOf("旧标签"), 1))
        dao.update(original.copy(content = "新正文"))
        worker.index(snapshot, KeywordExtractor())
        assertEquals("新正文", dao.getById(id)!!.content)
        assertTrue(dao.indexed(id)!!.tags.isEmpty())
    }

    @Test
    fun oldFallbackTagsRefreshEvenWhileModelIsUnavailable() = runBlocking {
        val dao = database.noteDao()
        val id = repository.insertNote(note("手写", "传统asR难以处理的上下文需要语言模型。".repeat(3), 1))
        dao.attachKeywords(dao.getById(id)!!, listOf("难以处理", "asR"), 0)
        val worker = KeywordIndexer(dao, context.assets)
        val row = dao.nextFallback(0)!!
        assertFalse(worker.index(row, KeywordExtractor { error("missing") }))
        assertEquals(0, dao.getById(id)!!.keywordVersion)
        assertTrue(repository.observeKeyword("难以处理").first().isEmpty())
        assertEquals("ASR", repository.observeKeyword("asr").first().single().keywords.single { it == "ASR" })
    }

    private fun note(
        title: String,
        content: String,
        createdAt: Long,
        updatedAt: Long = createdAt,
        durationMs: Long = 1_000L,
        audioPath: String? = null,
        language: String = "auto",
    ) = Note(
        title = title,
        content = content,
        audioPath = audioPath,
        createdAt = createdAt,
        updatedAt = updatedAt,
        durationMs = durationMs,
        language = language,
    )

    @Test
    fun crud_roundTripsAllFieldsThroughRealDatabase() = runBlocking {
        val insertedId = repository.insertNote(
            note(
                title = "标题",
                content = "第一句。第二句",
                createdAt = 1_000L,
                updatedAt = 1_100L,
                durationMs = 2_500L,
                audioPath = "/data/audio/a.m4a",
                language = "zh",
            ),
        )
        assertTrue(insertedId > 0L)
        val fetched = repository.getNote(insertedId)
        assertNotNull(fetched)
        fetched!!.let {
            assertEquals(insertedId, it.id)
            assertEquals("标题", it.title)
            assertEquals("第一句。第二句", it.content)
            assertEquals("/data/audio/a.m4a", it.audioPath)
            assertEquals(1_000L, it.createdAt)
            assertEquals(1_100L, it.updatedAt)
            assertEquals(2_500L, it.durationMs)
            assertEquals("zh", it.language)
        }
        assertEquals(fetched, repository.observeNote(insertedId).first())

        val changed = fetched.copy(title = "修改后的标题", content = "编辑内容", updatedAt = 2_000L, durationMs = 2_900L)
        assertTrue(repository.updateNote(changed))
        assertEquals(changed, repository.getNote(insertedId))
        assertFalse(repository.updateNote(changed.copy(id = 99_999L)))

        assertTrue(repository.deleteNote(insertedId))
        assertTrue(repository.getNote(insertedId) == null)
        assertFalse(repository.deleteNote(insertedId))
    }

    @Test
    fun observeNotes_orderingRecentAndFlowReactivity() = runBlocking {
        // createdAt order: A newest (3000), B (2000), C oldest (1000)
        // updatedAt order: B newest (5000), A (3000), C (1000)
        val a = repository.insertNote(note("A", "content a", createdAt = 3_000L, updatedAt = 3_000L))
        val b = repository.insertNote(note("B", "content b", createdAt = 2_000L, updatedAt = 5_000L))
        val c = repository.insertNote(note("C", "content c", createdAt = 1_000L, updatedAt = 1_000L))

        val historyOrder = repository.observeNotes().first()
        assertEquals(listOf(a, b, c), historyOrder.map { it.id })
        val recent = repository.observeRecentNotes(limit = 2).first()
        assertEquals(listOf(b, a), recent.map { it.id })
        assertEquals(3, repository.observeRecentNotes(limit = 10).first().size)

        // Room invalidation tracker must emit after a real insert.
        val flow = repository.observeNotes()
        val before = flow.first().size
        val d = repository.insertNote(note("D", "content d", createdAt = 4_000L, updatedAt = 4_000L))
        val after = withTimeout(5_000) { flow.first { it.size == before + 1 } }
        assertTrue(after.any { it.id == d })
        assertEquals(4, after.size)
    }

    @Test
    fun search_matchesTitleAndContent_isCaseInsensitiveAndLiteral() = runBlocking {
        val project = repository.insertNote(note("项目计划", "完成 Room 数据库", 1_000L))
        val meeting = repository.insertNote(note("Meeting Notes", "Discuss the API design", 2_000L))
        val discount = repository.insertNote(note("折扣", "节省 50% 费用", 3_000L))
        val sample = repository.insertNote(note("sample", "under_score", 4_000L))
        val plain = repository.insertNote(note("plain", "ordinary text", 5_000L))

        assertEquals(listOf(project), repository.observeNotesMatching("项目").first().map { it.id })
        assertEquals(listOf(meeting), repository.observeNotesMatching("API").first().map { it.id })
        assertEquals(listOf(meeting), repository.observeNotesMatching("meeting").first().map { it.id })
        // % and _ must be literal characters, not SQL LIKE wildcards.
        assertEquals(listOf(discount), repository.observeNotesMatching("%").first().map { it.id })
        assertEquals(listOf(sample), repository.observeNotesMatching("_").first().map { it.id })
        assertTrue(repository.observeNotesMatching("does-not-exist").first().isEmpty())
        // Blank query returns all notes, newest-modified first.
        assertEquals(
            listOf(plain, sample, discount, meeting, project),
            repository.observeNotesMatching("   ").first().map { it.id },
        )
    }

    @Test
    fun updateExistingNote_changesContentAndUpdatedAtButKeepsCreatedAt() = runBlocking {
        val id = repository.insertNote(note("标题", "原始正文", createdAt = 1_000L))
        val original = repository.getNote(id)!!
        val edited = original.copy(title = "新标题", content = "编辑后的正文", updatedAt = 4_000L)
        assertTrue(repository.updateNote(edited))
        val stored = repository.getNote(id)!!
        assertEquals("新标题", stored.title)
        assertEquals("编辑后的正文", stored.content)
        assertEquals(1_000L, stored.createdAt)
        assertEquals(4_000L, stored.updatedAt)
        assertEquals(1, repository.observeNotes().first().size)
    }

    @Test
    fun autoSaver_writesSameRowAndFinalizesDurationInRealDatabase() = runBlocking {
        var now = 10_000L
        val saver = NoteAutoSaver(repository, now = { now })
        val firstId = saver.saveProgress("第一条录音。继续说", durationMs = 800L).getOrThrow()!!
        now = 11_000L
        val secondId = saver.saveProgress("第一条录音。继续说下去", durationMs = 1_800L).getOrThrow()!!
        assertEquals(firstId, secondId)
        assertEquals(1, repository.observeNotes().first().size)
        now = 12_000L
        val finalId = saver.finish("第一条录音。继续说下去！", durationMs = 2_400L).getOrThrow()
        assertEquals(firstId, finalId)
        val rows = repository.observeNotes().first()
        assertEquals(1, rows.size)
        rows.single().let { stored ->
            assertEquals("第一条录音", stored.title)
            assertEquals("第一条录音。继续说下去！", stored.content)
            assertEquals(2_400L, stored.durationMs)
            assertEquals(10_000L, stored.createdAt)
            assertEquals(12_000L, stored.updatedAt)
        }

        saver.startNewSession()
        now = 13_000L
        val newId = saver.saveProgress("第二段录音", durationMs = 400L).getOrThrow()!!
        assertNotEquals(firstId, newId)
        assertEquals(2, repository.observeNotes().first().size)
    }

    @Test
    fun historyUseCase_groupsRealRowsByCreationDate() = runBlocking {
        val zone = ZoneId.of("Asia/Shanghai")
        val today = Instant.parse("2026-12-17T04:00:00Z") // 2026-12-17 12:00 +08:00
        val clock = Clock.fixed(today, zone)
        val todayStart = Instant.parse("2026-12-17T00:30:00Z").toEpochMilli() // 08:30 +08:00
        val yesterday = Instant.parse("2026-12-16T15:00:00Z").toEpochMilli() // 23:00 +08:00
        val earlier = Instant.parse("2026-12-15T02:00:00Z").toEpochMilli()

        repository.insertNote(note("今天", "today", createdAt = todayStart))
        repository.insertNote(note("昨天", "yesterday", createdAt = yesterday))
        repository.insertNote(note("更早", "earlier", createdAt = earlier))

        val groups = ObserveHistoryUseCase(repository, clock)().first()
        assertEquals(listOf("今天"), groups[0].notes.map { it.title })
        assertEquals(listOf("昨天"), groups[1].notes.map { it.title })
        assertEquals(listOf("更早"), groups[2].notes.map { it.title })
        assertEquals(3, groups.sumOf { it.notes.size })
    }

    @Test
    fun deleteNote_removesOwnedAudioFileButNotOutsideFiles() = runBlocking {
        val audioDirectory = File(context.cacheDir, "phase4-audio-test-${System.nanoTime()}").apply { mkdirs() }
        val outsideFile = File(context.cacheDir, "phase4-outside-audio-${System.nanoTime()}.wav")
        val ownedFile = File(audioDirectory, "owned.wav")
        ownedFile.writeText("owned-audio")
        outsideFile.writeText("outside-audio")
        try {
            val audioRepository = NoteRepositoryImpl(database.noteDao(), audioDirectory = audioDirectory)
            val ownedId = audioRepository.insertNote(note("owned", "audio", 1_000L, audioPath = ownedFile.absolutePath))
            val outsideId = audioRepository.insertNote(note("outside", "audio", 2_000L, audioPath = outsideFile.absolutePath))

            assertTrue(audioRepository.deleteNote(ownedId))
            assertFalse(ownedFile.exists())
            assertTrue(audioRepository.deleteNote(outsideId))
            assertTrue(outsideFile.exists())
        } finally {
            audioDirectory.deleteRecursively()
            outsideFile.delete()
        }
    }

    @Test
    fun concurrentInserts_allPersistWithUniqueIds() = runBlocking {
        val ids = (1..24).map { index ->
            async(Dispatchers.Default) {
                repository.insertNote(note("标题$index", "内容$index", createdAt = 1_000L + index))
            }
        }.awaitAll()
        assertEquals(24, ids.toSet().size)
        assertEquals(24, repository.observeNotes().first().size)
        assertTrue(ids.all { it > 0L })
    }

    @Test
    fun notes_surviveClosingAndReopeningTheFileDatabase() = runBlocking {
        val databaseName = "phase4-persistence-${System.nanoTime()}.db"
        context.deleteDatabase(databaseName)
        try {
            var fileDatabase = AppDatabase.create(context, databaseName)
            var fileRepository = NoteRepositoryImpl(fileDatabase.noteDao())
            val created = fileRepository.insertNote(
                note(
                    title = "持久化测试",
                    content = "重启后仍然存在。",
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                    durationMs = 1_900L,
                    language = "zh",
                ),
            )
            fileDatabase.close()
            assertTrue(context.getDatabasePath(databaseName).isFile)

            fileDatabase = AppDatabase.create(context, databaseName)
            fileRepository = NoteRepositoryImpl(fileDatabase.noteDao())
            val reopened = fileRepository.getNote(created)
            assertNotNull(reopened)
            assertEquals("持久化测试", reopened!!.title)
            assertEquals("重启后仍然存在。", reopened.content)
            assertEquals(1_900L, reopened.durationMs)
            assertEquals(1, fileRepository.observeNotes().first().size)

            assertTrue(fileRepository.updateNote(reopened.copy(content = "重启后编辑", updatedAt = 2_000L)))
            fileDatabase.close()

            fileDatabase = AppDatabase.create(context, databaseName)
            fileRepository = NoteRepositoryImpl(fileDatabase.noteDao())
            val doublyReopened = fileRepository.getNote(created)
            assertNotNull(doublyReopened)
            assertEquals("重启后编辑", doublyReopened!!.content)
            assertEquals(2_000L, doublyReopened.updatedAt)
            assertEquals(1, fileRepository.observeNotes().first().size)
            fileDatabase.close()
        } finally {
            context.deleteDatabase(databaseName)
        }
    }
}
