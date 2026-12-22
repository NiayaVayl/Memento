package com.memento.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.ObserveRecentNotesUseCase
import com.memento.domain.usecase.RecoverRecordings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** Home observes the latest notes from Room; the repository is the single source of truth. */
class HomeViewModel(repository: NoteRepository, audioDirectory: File) : ViewModel() {
    private val recover = RecoverRecordings(repository, audioDirectory)
    private val _recovery = MutableStateFlow(RecoverRecordings.Result())
    val recovery: StateFlow<RecoverRecordings.Result> = _recovery

    fun checkForDrafts() {
        viewModelScope.launch {
            try {
                _recovery.value = recover()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _recovery.value = RecoverRecordings.Result(failed = true)
            }
        }
    }

    fun dismissRecovery() {
        _recovery.value = RecoverRecordings.Result()
    }

    val recentNotes: StateFlow<List<Note>> = ObserveRecentNotesUseCase(repository)()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )
}
