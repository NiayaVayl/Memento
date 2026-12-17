package com.memento.presentation.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.domain.model.HistoryGroup
import com.memento.domain.model.HistorySection
import com.memento.presentation.common.EmptyState
import com.memento.presentation.common.MementoTopBar
import com.memento.presentation.common.NoteCard

@Composable
fun HistoryScreen(
    groups: List<HistoryGroup>,
    onNoteClick: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MementoColors.Background)
            .systemBarsPadding()
            .testTag(TestTags.HISTORY_SCREEN),
    ) {
        MementoTopBar(title = stringResource(R.string.history_title), onBack = onBack)
        if (groups.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MementoDimens.ScreenHorizontal, vertical = MementoDimens.Space24),
            ) {
                EmptyState(
                    title = stringResource(R.string.history_empty_title),
                    description = stringResource(R.string.history_empty_desc),
                    modifier = Modifier.testTag(TestTags.HISTORY_EMPTY),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(TestTags.HISTORY_LIST),
                contentPadding = PaddingValues(
                    start = MementoDimens.ScreenHorizontal,
                    end = MementoDimens.ScreenHorizontal,
                    top = MementoDimens.Space8,
                    bottom = MementoDimens.Space32,
                ),
                verticalArrangement = Arrangement.spacedBy(MementoDimens.Space12),
            ) {
                groups.forEach { group ->
                    item(key = "header-${group.section.name}") {
                        Text(
                            text = stringResource(sectionLabelRes(group.section)),
                            style = MementoTextStyles.SectionTitle,
                            color = MementoColors.PrimaryText,
                            modifier = Modifier
                                .padding(top = MementoDimens.Space12, bottom = MementoDimens.Space4)
                                .testTag(sectionTag(group.section)),
                        )
                    }
                    items(items = group.notes, key = { note -> "note-${note.id}" }) { note ->
                        NoteCard(
                            note = note,
                            onClick = { onNoteClick(note.id) },
                            testTag = TestTags.historyNoteItem(note.id),
                            timestampMs = note.createdAt,
                        )
                    }
                }
                item { Spacer(Modifier.height(MementoDimens.Space8)) }
            }
        }
    }
}

private fun sectionLabelRes(section: HistorySection): Int = when (section) {
    HistorySection.TODAY -> R.string.history_today
    HistorySection.YESTERDAY -> R.string.history_yesterday
    HistorySection.EARLIER -> R.string.history_earlier
}

private fun sectionTag(section: HistorySection): String = when (section) {
    HistorySection.TODAY -> TestTags.HISTORY_SECTION_TODAY
    HistorySection.YESTERDAY -> TestTags.HISTORY_SECTION_YESTERDAY
    HistorySection.EARLIER -> TestTags.HISTORY_SECTION_EARLIER
}
