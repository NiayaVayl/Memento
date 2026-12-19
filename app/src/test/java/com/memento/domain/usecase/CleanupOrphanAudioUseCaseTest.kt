package com.memento.domain.usecase

import com.memento.domain.FakeNoteRepository
import com.memento.domain.model.Note
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class CleanupOrphanAudioUseCaseTest {
    private val repository = FakeNoteRepository()
    private val audioDirectory: File = Files.createTempDirectory("memento-orphan-test").toFile()

    private fun note(audioPath: String?) = Note(
        title = "note",
        content = "content",
        audioPath = audioPath,
        createdAt = 1_000L,
        updatedAt = 1_000L,
        durationMs = 1_000L,
    )

    @Test
    fun invoke_removesUnreferencedFilesInAudioDirectoryOnly(): Unit = runBlocking {
        val referenced = File(audioDirectory, "referenced.wav").apply { writeText("wav") }
        val orphan = File(audioDirectory, "orphan.wav").apply { writeText("wav") }
        val outsideDirectory = Files.createTempDirectory("memento-outside-test").toFile()
        val outside = File(outsideDirectory, "outside.wav").apply { writeText("outside") }
        repository.insertNote(note(referenced.absolutePath))
        repository.insertNote(note(outside.absolutePath))

        val result = CleanupOrphanAudioUseCase(repository, audioDirectory)().getOrThrow()
        assertEquals(1, result)
        assertTrue(referenced.exists())
        assertFalse(orphan.exists())
        assertTrue(outside.exists())

        referenced.delete()
        outsideDirectory.deleteRecursively()
        audioDirectory.deleteRecursively()
    }

    @Test
    fun invoke_missingDirectoryAndEmptyNotesSucceed(): Unit = runBlocking {
        val missing = File(audioDirectory, "missing-dir")
        assertEquals(0, CleanupOrphanAudioUseCase(repository, missing)().getOrThrow())

        val orphan = File(audioDirectory, "orphan.wav").apply { writeText("wav") }
        assertEquals(1, CleanupOrphanAudioUseCase(repository, audioDirectory)().getOrThrow())
        assertFalse(orphan.exists())
        audioDirectory.deleteRecursively()
    }

    @Test
    fun invoke_ignoresSubdirectoriesAndUnreferencableOutsidePaths(): Unit = runBlocking {
        val nested = File(audioDirectory, "nested").apply { mkdirs() }
        val nestedFile = File(nested, "child.wav").apply { writeText("child") }
        // A note whose audioPath points outside the managed directory must not protect
        // or delete anything in the managed directory.
        val outside = File(nested.parentFile, "outside.wav")
        outside.writeText("outside")
        repository.insertNote(note(outside.absolutePath))

        val orphan = File(audioDirectory, "orphan.wav").apply { writeText("wav") }
        val result = CleanupOrphanAudioUseCase(repository, audioDirectory)().getOrThrow()
        assertEquals(1, result)
        assertFalse(orphan.exists())
        assertTrue(nestedFile.exists())
        assertTrue(outside.exists())
        audioDirectory.deleteRecursively()
    }
}
