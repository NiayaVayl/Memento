package com.memento.presentation.note

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.DeleteNoteUseCase
import com.memento.domain.usecase.EditNoteUseCase
import com.memento.domain.usecase.NoteTitleGenerator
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
    val manualTitle: String? = null,
    val keywords: List<String> = emptyList(),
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

    val related = repository.observeRelated(noteId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var loaded = false
    private var lastPersistedTitle: String? = null
    private var lastPersistedContent = ""
    private var persistedKeywords = emptyList<String>()
    private var debounceJob: Job? = null
    private val saveMutex = Mutex()

    init {
        viewModelScope.launch {
            repository.observeNote(noteId).collect { note ->
                if (note == null) {
                    debounceJob?.cancel()
                    loaded = false
                    _uiState.update {
                        it.copy(isLoading = false, notFound = true, isSaving = false)
                    }
                    return@collect
                }
                persistedKeywords = note.keywords
                // Room can emit new keywords even after a failed write. Keep the local draft.
                val currentlyPending = _uiState.value.isSaving || hasChanges()
                if (!loaded || !currentlyPending) {
                    loaded = true
                    lastPersistedTitle = NoteTitleGenerator.visibleTitle(note)
                    lastPersistedContent = note.content
                    _uiState.value = NoteDetailUiState(
                        isLoading = false,
                        manualTitle = lastPersistedTitle,
                        keywords = note.keywords,
                        content = note.content,
                        createdAt = note.createdAt,
                        updatedAt = note.updatedAt,
                        durationMs = note.durationMs,
                        audioPath = note.audioPath,
                    )
                } else {
                    _uiState.update {
                        it.copy(
                            keywords = if (note.content == it.content) note.keywords else emptyList(),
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
        _uiState.update { it.copy(manualTitle = value, saveError = null) }
        scheduleSave()
    }

    fun onContentChange(value: String) {
        if (!canEdit()) return
        _uiState.update {
            it.copy(
                content = value,
                keywords = if (value == lastPersistedContent) persistedKeywords else emptyList(),
                saveError = null,
            )
        }
        scheduleSave()
    }

    private fun canEdit(): Boolean = loaded && !_uiState.value.notFound

    private fun hasChanges(state: NoteDetailUiState = _uiState.value): Boolean =
        state.manualTitle != lastPersistedTitle || state.content != lastPersistedContent

    private fun scheduleSave() {
        _uiState.update { it.copy(isSaving = true) }
        debounceJob?.cancel()
        debounceJob = viewModelScope.launch {
            delay(AUTO_SAVE_DEBOUNCE_MS)
            // Only the delay is cancellable by a later edit. Serialize writes once started.
            debounceJob = null
            saveIfDirty()
        }
    }

    private suspend fun saveIfDirty() {
        saveMutex.withLock {
            if (!canEdit()) return@withLock
            val snapshot = _uiState.value
            if (!hasChanges(snapshot)) {
                _uiState.update { it.copy(isSaving = false, saveError = null) }
                return@withLock
            }
            _uiState.update { it.copy(isSaving = true) }
            val result = editNoteUseCase.updateNote(
                noteId = noteId,
                content = snapshot.content,
                title = snapshot.manualTitle,
            )
            result.fold(
                onSuccess = { saved ->
                    lastPersistedTitle = NoteTitleGenerator.visibleTitle(saved)
                    lastPersistedContent = saved.content
                    _uiState.update { current ->
                        val next = current.copy(
                            saveError = null,
                            updatedAt = saved.updatedAt,
                            manualTitle = if (current.manualTitle == snapshot.manualTitle) {
                                lastPersistedTitle
                            } else current.manualTitle,
                        )
                        next.copy(isSaving = hasChanges(next))
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        if (it.content != snapshot.content || it.manualTitle != snapshot.manualTitle) it
                        else it.copy(isSaving = false, saveError = error.message ?: "save failed")
                    }
                },
            )
        }
    }

    /** Only leave when the latest draft is persisted or the note no longer exists. */
    suspend fun flushPendingSave(): Boolean {
        debounceJob?.cancel()
        debounceJob = null
        saveIfDirty()
        return !canEdit() || !hasChanges()
    }

    suspend fun deleteNote(): Result<Boolean> = saveMutex.withLock {
        val result = deleteNoteUseCase(noteId)
        if (result.getOrDefault(false)) {
            loaded = false
            debounceJob?.cancel()
        }
        result
    }

    private companion object {
        const val AUTO_SAVE_DEBOUNCE_MS = 450L
    }
}
