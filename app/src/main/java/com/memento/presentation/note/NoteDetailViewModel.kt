package com.memento.presentation.note

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.DeleteNoteUseCase
import com.memento.domain.usecase.EditNoteUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class NoteDetailUiState(
    val isLoading: Boolean = true,
    val notFound: Boolean = false,
    val title: String = "",
    val content: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val durationMs: Long = 0L,
    val audioPath: String? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null,
)

/**
 * Note detail/editor ViewModel.
 *
 * - Loads the note from Room and keeps the editable title/body in [NoteDetailUiState].
 * - Edits are automatically persisted after a 450 ms debounce using [EditNoteUseCase] (same
 *   behavior as the product's "编辑自动保存" requirement).
 * - [flushPendingSave] must be awaited before leaving the screen so the latest keystrokes are not
 *   dropped by navigation.
 * - Deletion is a real repository deletion; the caller navigates after success.
 */
class NoteDetailViewModel(
    private val noteId: Long,
    private val repository: NoteRepository,
    private val editNoteUseCase: EditNoteUseCase,
    private val deleteNoteUseCase: DeleteNoteUseCase,
) : ViewModel() {
    private val _uiState = MutableStateFlow(NoteDetailUiState())
    val uiState: StateFlow<NoteDetailUiState> = _uiState.asStateFlow()

    private var loaded = false
    private var lastPersistedTitle = ""
    private var lastPersistedContent = ""
    private var pendingSaveJob: Job? = null
    private val saveMutex = Mutex()

    init {
        viewModelScope.launch {
            repository.observeNote(noteId).collect { note ->
                if (note == null) {
                    pendingSaveJob?.cancel()
                    loaded = false
                    _uiState.update {
                        it.copy(isLoading = false, notFound = true, isSaving = false)
                    }
                    return@collect
                }
                val currentlyPending = pendingSaveJob?.isActive == true || _uiState.value.isSaving
                if (!loaded) {
                    loaded = true
                    lastPersistedTitle = note.title
                    lastPersistedContent = note.content
                    _uiState.value = NoteDetailUiState(
                        isLoading = false,
                        notFound = false,
                        title = note.title,
                        content = note.content,
                        createdAt = note.createdAt,
                        updatedAt = note.updatedAt,
                        durationMs = note.durationMs,
                        audioPath = note.audioPath,
                    )
                } else if (!currentlyPending) {
                    lastPersistedTitle = note.title
                    lastPersistedContent = note.content
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            notFound = false,
                            title = note.title,
                            content = note.content,
                            createdAt = note.createdAt,
                            updatedAt = note.updatedAt,
                            durationMs = note.durationMs,
                            audioPath = note.audioPath,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            createdAt = note.createdAt,
                            updatedAt = note.updatedAt,
                            durationMs = note.durationMs,
                            audioPath = note.audioPath,
                        )
                    }
                }
            }
        }
    }

    fun onTitleChange(value: String) {
        if (!canEdit()) return
        _uiState.update { it.copy(title = value, saveError = null) }
        scheduleSave()
    }

    fun onContentChange(value: String) {
        if (!canEdit()) return
        _uiState.update { it.copy(content = value, saveError = null) }
        scheduleSave()
    }

    private fun canEdit(): Boolean = loaded && !_uiState.value.notFound

    private fun scheduleSave() {
        pendingSaveJob?.cancel()
        pendingSaveJob = viewModelScope.launch {
            delay(AUTO_SAVE_DEBOUNCE_MS)
            saveIfDirty()
        }
    }

    private suspend fun saveIfDirty() {
        saveMutex.withLock {
            if (!canEdit()) return@withLock
            val snapshot = _uiState.value
            if (snapshot.title == lastPersistedTitle && snapshot.content == lastPersistedContent) {
                return@withLock
            }
            _uiState.update { it.copy(isSaving = true) }
            val result = editNoteUseCase.updateNote(
                noteId = noteId,
                content = snapshot.content,
                title = snapshot.title.takeIf { it.isNotBlank() },
            )
            result.fold(
                onSuccess = { saved ->
                    lastPersistedTitle = saved.title
                    lastPersistedContent = saved.content
                    _uiState.update { current ->
                        current.copy(
                            isSaving = false,
                            saveError = null,
                            updatedAt = saved.updatedAt,
                            title = if (current.title.isBlank()) saved.title else current.title,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(isSaving = false, saveError = error.message ?: "save failed")
                    }
                },
            )
        }
    }

    /** Persists un-debounced edits immediately; await this before popping the screen. */
    suspend fun flushPendingSave() {
        pendingSaveJob?.cancel()
        saveIfDirty()
    }

    /** Cancels pending edits and deletes the note from Room. */
    suspend fun deleteNote(): Result<Boolean> {
        pendingSaveJob?.cancel()
        return deleteNoteUseCase(noteId)
    }

    private companion object {
        const val AUTO_SAVE_DEBOUNCE_MS = 450L
    }
}
