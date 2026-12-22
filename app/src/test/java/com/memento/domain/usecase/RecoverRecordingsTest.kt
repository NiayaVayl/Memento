package com.memento.domain.usecase

import com.memento.domain.FakeNoteRepository
import com.memento.speech.audio.PcmWavWriter
import com.memento.speech.audio.RecordingDraft
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class RecoverRecordingsTest {
    @get:Rule val folder = TemporaryFolder()
    private val repository = FakeNoteRepository()
    private val directory get() = folder.root
    private suspend fun recover() = RecoverRecordings(repository, directory)()

    private fun interrupted(): RecordingDraft {
        val draft = RecordingDraft.begin(directory, "zh")
        val writer = PcmWavWriter(draft.file)
        writer.open()
        writer.write(FloatArray(1600) { 0.25f })
        writer.finish()
        draft.release()
        return draft
    }

    @Test
    fun beforeFirstAutosave_reconstructsHeaderFromWholeSamplesOnce() = runBlocking {
        val draft = interrupted()
        draft.file.appendBytes(ByteArray(3201))
        val id = recover().latestId
        val note = repository.allNotes.single()
        assertEquals(note.id, id)
        assertEquals("zh", note.language)
        assertEquals("", note.content)
        assertEquals(200L, note.durationMs)
        val bytes = ByteBuffer.wrap(draft.file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(6444, bytes.capacity())
        assertEquals(6436, bytes.getInt(4))
        assertEquals(6400, bytes.getInt(40))
        assertEquals(8192, bytes.getShort(44).toInt())
        assertNull(recover().latestId)
        assertEquals(1, repository.allNotes.size)
    }

    @Test
    fun ignoresLiveUnmarkedAndNestedFiles() = runBlocking {
        val active = RecordingDraft.begin(directory, "auto")
        val other = File(directory, "recording_other.wav").apply { writeText("unchanged") }
        val nested = File(folder.newFolder(), "file.wav").apply { writeText("nested") }
        assertNull(recover().latestId)
        assertEquals("unchanged", other.readText())
        assertEquals("nested", nested.readText())
        active.release()
        assertEquals(1, RecordingDraft.pending(directory).size)
        assertNull(recover().latestId)
        assertTrue(RecordingDraft.pending(directory).isEmpty())
    }

    @Test
    fun emptyFileCreatesNoNote() = runBlocking {
        val draft = RecordingDraft.begin(directory, "en")
        draft.file.writeBytes(ByteArray(44))
        draft.release()
        assertNull(recover().latestId)
        assertFalse(draft.file.exists())
        assertTrue(repository.allNotes.isEmpty())
    }

    @Test
    fun interruptedDatabaseWrite_keepsMarkerForRetry() = runBlocking {
        val draft = interrupted()
        repository.failNextInsert = IllegalStateException("disk full")
        assertTrue(recover().failed)
        assertTrue(draft.file.isFile)
        assertEquals(1, RecordingDraft.pending(directory).size)
        assertNotNull(recover().latestId)
        assertEquals(1, repository.allNotes.size)
        assertTrue(RecordingDraft.pending(directory).isEmpty())
    }

    @Test
    fun corruptDraftIsPreservedAndDoesNotBlockOtherDrafts() = runBlocking {
        val bad = interrupted()
        bad.file.writeBytes(ByteArray(63))
        val good = interrupted()
        val result = recover()
        assertTrue(result.failed)
        assertEquals(good.file.absolutePath, repository.allNotes.single().audioPath)
        assertEquals(63L, bad.file.length())
        assertEquals(bad.file, RecordingDraft.pending(directory).single().file)
    }
}
