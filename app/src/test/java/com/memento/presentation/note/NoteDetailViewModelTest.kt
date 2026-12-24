package com.memento.presentation.note

import androidx.lifecycle.viewModelScope
import com.memento.domain.FakeNoteRepository
import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.DeleteNoteUseCase
import com.memento.domain.usecase.EditNoteUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NoteDetailViewModelTest {
    private val repo = FakeNoteRepository()

    private fun editorTest(
        store: NoteRepository = repo,
        block: suspend TestScope.(NoteDetailViewModel) -> Unit,
    ) = runTest {
        val id = repo.insertNote(Note(title = "原文", content = "原文", createdAt = 1, updatedAt = 1, durationMs = 0))
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val editor = NoteDetailViewModel(id, store, EditNoteUseCase(store), DeleteNoteUseCase(store))
        try {
            runCurrent()
            block(editor)
        } finally {
            editor.viewModelScope.coroutineContext.job.cancelAndJoin()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failedBackKeepsDraftAcrossSummaryUpdateAndAllowsRetry() = editorTest { editor ->
        editor.onContentChange("本地草稿")
        editor.onTitleChange("手动标题")
        repo.failNextUpdate = IllegalStateException("disk full")
        assertFalse(editor.flushPendingSave())
        assertEquals("disk full", editor.uiState.value.saveError)
        repo.updateNote(repo.allNotes.single().copy(keywords = listOf("迟到的索引")))
        runCurrent()
        assertEquals("本地草稿", editor.uiState.value.content)
        assertEquals("手动标题", editor.uiState.value.manualTitle)
        assertTrue(editor.flushPendingSave())
        assertNull(editor.uiState.value.saveError)
        assertEquals("本地草稿", repo.allNotes.single().content)
        assertEquals("手动标题", repo.allNotes.single().title)
    }

    @Test
    fun failedAutoSaveIsRetriedOnBack() = editorTest { editor ->
        repo.failNextGet = IllegalStateException("busy")
        editor.onContentChange("稍后重试")
        advanceUntilIdle()
        assertFalse(editor.uiState.value.isSaving)
        assertEquals("busy", editor.uiState.value.saveError)
        assertTrue(editor.flushPendingSave())
        assertEquals("稍后重试", repo.allNotes.single().content)
    }

    @Test
    fun relatedEditsStayWithTheirNoteAndMissingTargetsKeepTheCurrentPage() = editorTest { editor ->
        val other = repo.insertNote(Note(title = "", content = "相关正文", createdAt = 2, updatedAt = 2, durationMs = 0))
        assertTrue(editor.openRelated(other))
        editor.onContentChange("修改后的相关正文")
        assertFalse(editor.openRelated(editor.originId))
        assertTrue(editor.flushPendingSave())
        assertFalse(editor.openRelated(999L))
        assertEquals(other, editor.uiState.value.noteId)
        assertEquals("修改后的相关正文", editor.uiState.value.content)
        assertTrue(editor.openRelated(editor.originId))
        assertEquals("原文", editor.uiState.value.content)
        assertEquals("修改后的相关正文", repo.getNote(other)?.content)
    }

    @Test
    fun undoBeforeDebounceDoesNotRewriteNote() = editorTest { editor ->
        editor.onContentChange("修改")
        assertTrue(editor.uiState.value.isSaving)
        editor.onContentChange("原文")
        advanceUntilIdle()
        assertFalse(editor.uiState.value.isSaving)
        assertEquals(1L, repo.allNotes.single().updatedAt)
        assertTrue(editor.flushPendingSave())
    }

    private inner class SlowStore : NoteRepository by repo {
        val release = CompletableDeferred<Unit>()
        val writes = mutableListOf<String>()

        override suspend fun updateNote(note: Note): Boolean {
            release.await()
            writes += note.content
            return repo.updateNote(note)
        }
    }

    @Test
    fun backWaitsForAutoSaveAndPersistsLatestText() {
        val slow = SlowStore()
        editorTest(slow) { editor ->
            editor.onContentChange("第一次")
            advanceUntilIdle()
            editor.onContentChange("最新")
            val leaving = async { editor.flushPendingSave() }
            runCurrent()
            assertFalse(leaving.isCompleted)
            slow.release.complete(Unit)
            assertTrue(leaving.await())
            assertEquals(listOf("第一次", "最新"), slow.writes)
            assertEquals("最新", repo.allNotes.single().content)
        }
    }

    @Test
    fun typingDuringBackKeepsEditorOpenUntilNewTextIsSaved() {
        val slow = SlowStore()
        editorTest(slow) { editor ->
            editor.onContentChange("返回前")
            val leaving = async { editor.flushPendingSave() }
            runCurrent()
            editor.onContentChange("返回时又补了一句")
            slow.release.complete(Unit)
            assertFalse(leaving.await())
            assertNull(editor.uiState.value.saveError)
            assertTrue(editor.uiState.value.isSaving)
            advanceUntilIdle()
            assertTrue(editor.flushPendingSave())
            assertEquals("返回时又补了一句", repo.allNotes.single().content)
        }
    }

    @Test
    fun deleteFailureKeepsPendingAutoSave() = editorTest { editor ->
        editor.onContentChange("保留修改")
        repo.failNextDelete = IllegalStateException("busy")
        assertTrue(editor.deleteNote().isFailure)
        advanceUntilIdle()
        assertEquals("保留修改", repo.allNotes.single().content)
    }

    @Test
    fun deletedNoteCannotBeRestoredByDelayedSave() = editorTest { editor ->
        editor.onContentChange("即将删除")
        assertTrue(editor.deleteNote().getOrThrow())
        advanceUntilIdle()
        assertTrue(repo.allNotes.isEmpty())
        assertTrue(editor.uiState.value.notFound)
        assertTrue(editor.flushPendingSave())
    }
}
