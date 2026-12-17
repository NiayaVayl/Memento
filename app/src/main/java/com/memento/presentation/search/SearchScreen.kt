package com.memento.presentation.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.domain.model.Note
import com.memento.presentation.common.EmptyState
import com.memento.presentation.common.MementoTopBar
import com.memento.presentation.common.NoteCard

@Composable
fun SearchScreen(
    query: String,
    results: List<Note>,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onNoteClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasQuery = query.trim().isNotEmpty()
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MementoColors.Background)
            .systemBarsPadding()
            .testTag(TestTags.SEARCH_SCREEN),
    ) {
        MementoTopBar(title = stringResource(R.string.search_title), onBack = onBack)
        SearchField(
            query = query,
            onQueryChange = onQueryChange,
            onClearQuery = onClearQuery,
            modifier = Modifier.padding(horizontal = MementoDimens.ScreenHorizontal),
        )
        Spacer(Modifier.height(MementoDimens.Space16))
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

            results.isEmpty() -> Box(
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
                    Text(
                        text = stringResource(R.string.search_result_count, results.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MementoColors.SecondaryTextDeep,
                        modifier = Modifier.padding(bottom = MementoDimens.Space4),
                    )
                }
                items(items = results, key = { note -> note.id }) { note ->
                    NoteCard(
                        note = note,
                        onClick = { onNoteClick(note.id) },
                        testTag = TestTags.searchResult(note.id),
                        query = query,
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
    val shape = RoundedCornerShape(MementoDimens.PillCorner)
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MementoColors.PrimaryText),
        cursorBrush = SolidColor(MementoColors.AccentDeep),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier
            .fillMaxWidth()
            .testTag(TestTags.SEARCH_FIELD),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(shape)
                    .background(MementoColors.Surface)
                    .border(1.dp, MementoColors.Divider, shape)
                    .padding(start = MementoDimens.Space16, end = MementoDimens.Space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_search),
                    contentDescription = null,
                    tint = MementoColors.SecondaryText,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(MementoDimens.Space12))
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MementoColors.SecondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    val clearDescription = stringResource(R.string.common_clear)
                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Button,
                                onClick = onClearQuery,
                            )
                            .semantics { contentDescription = clearDescription }
                            .testTag(TestTags.SEARCH_CLEAR),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_close),
                            contentDescription = null,
                            tint = MementoColors.SecondaryTextDeep,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
            }
        },
    )
}
