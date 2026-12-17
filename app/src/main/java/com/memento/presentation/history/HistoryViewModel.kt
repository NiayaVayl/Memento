package com.memento.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memento.domain.model.HistoryGroup
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.ObserveHistoryUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class HistoryViewModel(repository: NoteRepository) : ViewModel() {
    val groups: StateFlow<List<HistoryGroup>> = ObserveHistoryUseCase(repository)()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )
}
