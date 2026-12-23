package com.memento.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.SearchNotesUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/**
 * Real-time title, content and keyword search backed by Room. A blank query intentionally returns no
 * results so the screen can show the "search your notes" prompt; the short debounce avoids a
 * database query on every keystroke.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(repository: NoteRepository, initialKeyword: String? = null) : ViewModel() {
    private val searchNotes = SearchNotesUseCase(repository)
    private val _query = MutableStateFlow(initialKeyword?.let { "#$it" }.orEmpty())
    val query: StateFlow<String> = _query.asStateFlow()

    val results: StateFlow<List<Note>> = _query
        .debounce(120L)
        .flatMapLatest { raw ->
            val trimmed = raw.trim()
            when {
                trimmed.isEmpty() -> flowOf(emptyList())
                trimmed.startsWith("#") && trimmed.length > 1 -> repository.observeKeyword(trimmed.drop(1))
                else -> searchNotes(trimmed)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun clearQuery() {
        _query.value = ""
    }
}
