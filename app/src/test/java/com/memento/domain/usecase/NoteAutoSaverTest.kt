package com.memento.domain.usecase

import com.memento.domain.FakeNoteRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteAutoSaverTest {
    private val repository = FakeNoteRepository()
    private var now = 1_000L
    private val saver = NoteAutoSaver(repository = repository, now = { now })

    @Test
    fun progressAndFinish_updateTheSameRowWithoutDuplicates() = runBlocking {
        val first = saver.saveProgress("第一条想法。后面还有", durationMs = 500)
        assertTrue(first.isSuccess)
        val id = first.getOrNull()!!
        assertEquals(1, repository.allNotes.size)
        assertEquals("第一条想法", repository.getNote(id)!!.title)
        assertEquals(1_000L, repository.getNote(id)!!.createdAt)
        assertEquals("auto", repository.getNote(id)!!.language)

        now = 2_000L
        val second = saver.saveProgress("第一条想法。后面还有更多内容", durationMs = 1_500)
        assertEquals(id, second.getOrNull())
        assertEquals(1, repository.allNotes.size)
        repository.getNote(id)!!.let { note ->
            assertEquals("第一条想法", note.title)
            assertEquals("第一条想法。后面还有更多内容", note.content)
            assertEquals(1_000L, note.createdAt)
            assertEquals(2_000L, note.updatedAt)
            assertEquals(1_500L, note.durationMs)
        }

        now = 3_000L
        val finished = saver.finish("第一条想法。后面还有更多内容！", durationMs = 2_000)
        assertEquals(id, finished.getOrNull())
        assertEquals(1, repository.allNotes.size)
        repository.getNote(id)!!.let { note ->
            assertEquals("第一条想法", note.title)
            assertEquals("第一条想法。后面还有更多内容！", note.content)
            assertEquals(2_000L, note.durationMs)
            assertEquals(3_000L, note.updatedAt)
        }
    }

    @Test
    fun blankProgress_neitherCreatesNorOverwritesDraft() = runBlocking {
        assertTrue(saver.saveProgress("   ", 100).getOrNull() == null)
        assertEquals(0, repository.allNotes.size)

        val id = saver.saveProgress("已经确认的文字", durationMs = 500).getOrNull()!!
        val unchanged = saver.saveProgress("", durationMs = 1_500)
        assertEquals(id, unchanged.getOrNull())
        repository.getNote(id)!!.let { note ->
            assertEquals("已经确认的文字", note.content)
            assertEquals(500L, note.durationMs)
            assertEquals(1_000L, note.updatedAt)
        }

        now = 2_000L
        val final = saver.finish("", durationMs = 2_000)
        assertEquals(id, final.getOrNull())
        repository.getNote(id)!!.let { note ->
            assertEquals("已经确认的文字", note.content)
            assertEquals(2_000L, note.durationMs)
            assertEquals(2_000L, note.updatedAt)
        }
    }

    @Test
    fun finishOfEmptyNewSession_createsSingleDefaultNote() = runBlocking {
        val first = saver.finish("", durationMs = 0)
        assertTrue(first.isSuccess)
        val id = first.getOrNull()!!
        assertEquals(1, repository.allNotes.size)
        repository.getNote(id)!!.let { note ->
            assertEquals(NoteTitleGenerator.DEFAULT_TITLE, note.title)
            assertEquals("", note.content)
            assertEquals(0L, note.durationMs)
        }

        assertTrue(saver.finish("", durationMs = 0).isSuccess)
        assertEquals(1, repository.allNotes.size)
    }

    @Test
    fun startNewSession_allocatesANewNote() = runBlocking {
        val firstId = saver.saveProgress("第一段录音", durationMs = 500).getOrNull()!!
        assertTrue(saver.finish("第一段录音。结束", durationMs = 800).isSuccess)

        saver.startNewSession()
        val secondId = saver.saveProgress("第二段录音", durationMs = 400).getOrNull()!!
        assertNotEquals(firstId, secondId)
        assertEquals(2, repository.allNotes.size)
        assertEquals("第一段录音", repository.getNote(firstId)!!.title)
        assertEquals("第二段录音", repository.getNote(secondId)!!.title)
    }

    @Test
    fun insertFailure_isReturnedAndRetryCreatesTheNote() = runBlocking {
        repository.failNextInsert = IllegalStateException("disk full")
        val failed = saver.saveProgress("内容", durationMs = 100)
        assertTrue(failed.isFailure)
        assertEquals(0, repository.allNotes.size)

        val retried = saver.saveProgress("内容", durationMs = 200)
        assertTrue(retried.isSuccess)
        assertEquals(1, repository.allNotes.size)
        assertEquals(200L, repository.getNote(retried.getOrNull()!!)!!.durationMs)
    }

    @Test
    fun updateFailure_keepsDraftAndRetryUpdatesSameRow() = runBlocking {
        val id = saver.saveProgress("内容", durationMs = 100).getOrNull()!!
        repository.failNextUpdate = IllegalStateException("database busy")
        val failed = saver.saveProgress("内容更长", durationMs = 200)
        assertTrue(failed.isFailure)
        assertEquals(1, repository.allNotes.size)
        repository.getNote(id)!!.let { note ->
            assertEquals("内容", note.content)
            assertEquals(100L, note.durationMs)
        }

        val retried = saver.saveProgress("内容更长", durationMs = 300)
        assertEquals(id, retried.getOrNull())
        assertEquals(1, repository.allNotes.size)
        assertEquals("内容更长", repository.getNote(id)!!.content)
        assertEquals(300L, repository.getNote(id)!!.durationMs)
    }

    @Test
    fun titleOverrideAndLanguageAudioPath_areAppliedOnFinish() = runBlocking {
        val id = saver.finish(
            content = "原始内容。",
            durationMs = 2_600,
            language = "zh",
            audioPath = "/app/audio/note.m4a",
            titleOverride = "  手动标题  ",
        ).getOrNull()!!
        repository.getNote(id)!!.let { note ->
            assertEquals("手动标题", note.title)
            assertEquals("zh", note.language)
            assertEquals("/app/audio/note.m4a", note.audioPath)
            assertEquals(2_600L, note.durationMs)
        }
    }

    @Test
    fun progressPreservesExistingAudioPathWhenNotSupplied() = runBlocking {
        val id = saver.saveProgress("内容", durationMs = 100, audioPath = "/app/audio/a.wav").getOrNull()!!
        val next = saver.saveProgress("内容更多", durationMs = 200, audioPath = null).getOrNull()!!
        assertEquals(id, next)
        assertEquals("/app/audio/a.wav", repository.getNote(id)!!.audioPath)
    }
}
