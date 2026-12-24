package com.memento.presentation.search

import androidx.lifecycle.viewModelScope
import com.memento.domain.FakeNoteRepository
import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @Test
    fun chipQueriesStartImmediatelyAndWaitForRealRowsBeforeShowingEmpty() = runTest {
        val first = MutableSharedFlow<List<Note>>()
        val second = MutableSharedFlow<List<Note>>()
        val store = object : NoteRepository by FakeNoteRepository() {
            override fun observeKeyword(term: String) = if (term == "语音") first else second
        }
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val model = SearchViewModel(store, "语音")
        try {
            model.results.launchIn(backgroundScope)
            runCurrent()
            assertEquals(1, first.subscriptionCount.value)
            assertNull(model.results.value)
            val rows = listOf(Note(title = "", content = "语音记录", createdAt = 1, updatedAt = 1, durationMs = 0))
            first.emit(rows)
            runCurrent()
            model.filterKeyword("解码")
            runCurrent()
            assertEquals(0, first.subscriptionCount.value)
            assertEquals(1, second.subscriptionCount.value)
            assertEquals(SearchResults(SearchQuery("语音", fromChip = true), rows), model.results.value)
            second.emit(emptyList())
            runCurrent()
            assertEquals(SearchResults(SearchQuery("解码", fromChip = true), emptyList()), model.results.value)
            model.onQueryChange("笔记")
            advanceTimeBy(119)
            assertEquals(1, second.subscriptionCount.value)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(SearchQuery("笔记"), model.results.value?.query)
        } finally {
            model.viewModelScope.coroutineContext.job.cancelAndJoin()
            Dispatchers.resetMain()
        }
    }
}
