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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class SearchQuery(val text: String, val fromChip: Boolean = false) {
    val keyword: String? get() = when {
        fromChip -> text
        else -> text.trim().takeIf { it.startsWith("#") && it.length > 1 }?.drop(1)
    }
}

/** Keep the query paired with its rows until the next Room result replaces them. */
data class SearchResults(val query: SearchQuery, val notes: List<Note>)

/**
 * Real-time title, content and keyword search backed by Room. A blank query intentionally returns no
 * results so the screen can show the "search your notes" prompt; the short debounce avoids a
 * database query on every keystroke.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(repository: NoteRepository, initialKeyword: String? = null) : ViewModel() {
    private val searchNotes = SearchNotesUseCase(repository)
    private val _query = MutableStateFlow(SearchQuery(initialKeyword.orEmpty(), fromChip = initialKeyword != null))
    val query: StateFlow<SearchQuery> = _query.asStateFlow()

    val results: StateFlow<SearchResults?> = _query
        .debounce { if (it.fromChip || it.text.isBlank()) 0L else 120L }
        .flatMapLatest { raw ->
            val trimmed = raw.text.trim()
            val keyword = raw.keyword
            when {
                trimmed.isEmpty() -> flowOf(emptyList())
                keyword != null -> repository.observeKeyword(keyword)
                else -> searchNotes(trimmed)
            }.map { SearchResults(raw, it) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    fun onQueryChange(value: String) {
        _query.value = SearchQuery(value)
    }

    fun filterKeyword(term: String) {
        _query.value = SearchQuery(term, fromChip = true)
    }

    fun clearQuery() {
        _query.value = SearchQuery("")
    }
}
