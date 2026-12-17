package com.memento.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.ObserveRecentNotesUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** Home observes the latest notes from Room; the repository is the single source of truth. */
class HomeViewModel(repository: NoteRepository) : ViewModel() {
    val recentNotes: StateFlow<List<Note>> = ObserveRecentNotesUseCase(repository)()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )
}
