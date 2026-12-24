package com.memento.presentation.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.ButtonSize
import com.memento.core.designsystem.component.ButtonVariant
import com.memento.core.designsystem.component.GlassButton
import com.memento.core.designsystem.component.GlassInputGroup
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.presentation.common.EmptyState
import com.memento.presentation.common.MementoTopBar
import com.memento.presentation.common.NoteCard
import com.memento.presentation.common.noteMotion

@Composable
fun SearchScreen(
    query: SearchQuery,
    onKeyword: (String) -> Unit,
    results: SearchResults?,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onNoteClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasQuery = query.text.trim().isNotEmpty()
    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .testTag(TestTags.SEARCH_SCREEN),
    ) {
        MementoTopBar(title = stringResource(R.string.search_title), onBack = onBack)
        SearchField(
            query = query.text,
            onQueryChange = onQueryChange,
            onClearQuery = onClearQuery,
            modifier = Modifier.padding(horizontal = MementoDimens.ScreenHorizontal),
        )
        Spacer(Modifier.height(MementoDimens.Space24))
        when {
            !hasQuery -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MementoDimens.ScreenHorizontal),
            ) {
                EmptyState(
                    title = stringResource(R.string.search_prompt_title),
                    description = stringResource(R.string.search_prompt_desc),
                    modifier = Modifier.testTag(TestTags.SEARCH_PROMPT),
                )
            }

            // No empty-state flash while the first query is in flight. Keep populated
            // rows mounted during edits so changing a chip never clears the whole list.
            results == null || (results.notes.isEmpty() && results.query != query) -> Unit

            results.notes.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MementoDimens.ScreenHorizontal),
            ) {
                EmptyState(
                    title = stringResource(R.string.search_empty_title),
                    description = stringResource(R.string.search_empty_desc),
                    modifier = Modifier.testTag(TestTags.SEARCH_EMPTY),
                )
            }

            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(TestTags.SEARCH_RESULTS),
                contentPadding = PaddingValues(
                    start = MementoDimens.ScreenHorizontal,
                    end = MementoDimens.ScreenHorizontal,
                    bottom = MementoDimens.Space32,
                ),
                verticalArrangement = Arrangement.spacedBy(MementoDimens.Space12),
            ) {
                item(key = "count") {
                    Row(
                        modifier = Modifier.padding(bottom = MementoDimens.Space4),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                if (results.query.keyword != null) R.string.keyword_result_count else R.string.search_result_count,
                                results.notes.size,
                            ),
                            style = MementoTextStyles.DateLabel,
                            color = MementoColors.InkSoft,
                        )
                        Spacer(Modifier.width(MementoDimens.Space12))
                        Spacer(Modifier.width(24.dp).height(2.dp).background(MementoColors.Marker))
                    }
                }
                items(items = results.notes, key = { note -> note.id }) { note ->
                    NoteCard(
                        note = note,
                        onClick = { onNoteClick(note.id) },
                        testTag = TestTags.searchResult(note.id),
                        query = results.query.keyword ?: results.query.text,
                        modifier = Modifier.noteMotion(this),
                        onKeyword = onKeyword,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hint = stringResource(R.string.search_hint)
    GlassInputGroup(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag(TestTags.SEARCH_FIELD)
            .semantics { contentDescription = hint },
        placeholder = hint,
        textStyle = MementoTextStyles.ReadingBody,
        leadingIcon = R.drawable.ic_search,
        height = 50.dp,
        trailing = {
            if (query.isNotEmpty()) {
                val clearDescription = stringResource(R.string.common_clear)
                GlassButton(
                    text = "",
                    onClick = onClearQuery,
                    variant = ButtonVariant.Ghost,
                    size = ButtonSize.IconSm,
                    icon = R.drawable.ic_close,
                    contentColor = MementoColors.InkSoft,
                    modifier = Modifier
                        .semantics { contentDescription = clearDescription }
                        .testTag(TestTags.SEARCH_CLEAR),
                )
            }
        },
    )
}
