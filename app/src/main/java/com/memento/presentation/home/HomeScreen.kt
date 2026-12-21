package com.memento.presentation.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.*
import com.memento.core.designsystem.looseleaf.*
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.domain.model.Note
import com.memento.presentation.common.NoteCard
import java.time.LocalDate

@Composable
fun HomeScreen(
    onStartRecording: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    recentNotes: List<Note> = emptyList(),
    onOpenNote: (Long) -> Unit = {},
) {
    BoxWithConstraints(
        modifier.fillMaxSize().deskSurface().systemBarsPadding().testTag(TestTags.HOME_SCREEN),
        contentAlignment = Alignment.TopCenter,
    ) {
        val artHeight = (maxHeight * .19f).coerceIn(84.dp, 150.dp)
        val list = rememberLazyListState()
        val threshold = with(LocalDensity.current) { 54.dp.roundToPx() }
        val showShortcut by remember(list, threshold) {
            derivedStateOf {
                val first = list.layoutInfo.visibleItemsInfo.firstOrNull()
                first != null && (first.index > 0 || first.offset + first.size <= threshold)
            }
        }
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp).heightIn(min = 66.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(showShortcut, label = "notebook_to_mic") { compact ->
                    if (compact) {
                        MementoIconButton(
                            R.drawable.ic_mic, stringResource(R.string.action_start_recording), onStartRecording,
                            variant = ButtonVariant.Default,
                        )
                    } else Notebook(Modifier.size(36.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.app_name), Modifier.weight(1f),
                    style = MementoTextStyles.Wordmark, color = LL.Ink, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                MementoIconButton(
                    R.drawable.ic_search, stringResource(R.string.action_search), onOpenSearch,
                    Modifier.testTag(TestTags.SEARCH_BUTTON),
                )
                MementoIconButton(
                    R.drawable.ic_settings, stringResource(R.string.action_settings), onOpenSettings,
                    Modifier.testTag(TestTags.SETTINGS_BUTTON),
                )
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
            ) {
                item(key = "capture") { CapturePage(artHeight, onStartRecording) }
                item(key = "recent") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MarkerHeading(stringResource(R.string.home_recent_title))
                        Spacer(Modifier.weight(1f))
                        Row(
                            Modifier.heightIn(min = 48.dp).testTag(TestTags.HISTORY_BUTTON)
                                .clickable(role = Role.Button, onClick = onOpenHistory),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.action_history), style = MementoTextStyles.HeroSubtitle, color = LL.Ink)
                            Spacer(Modifier.width(4.dp))
                            LooseleafIcon("arrow-left", Modifier.graphicsLayer { rotationZ = 180f }, size = 18.dp)
                        }
                    }
                }
                if (recentNotes.isEmpty()) {
                    item(key = "empty") {
                        Paper(Modifier.fillMaxWidth(), stock = Stock.Pad, seed = "first-note", tilt = .7f) {
                            Row(
                                Modifier.padding(horizontal = 18.dp, vertical = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LooseleafIcon("sparkles", size = 26.dp, tint = MementoColors.MarkerText)
                                Spacer(Modifier.width(12.dp))
                                Text(stringResource(R.string.home_empty_recent), style = MementoTextStyles.PoeticBody, color = LL.InkSoft)
                            }
                        }
                    }
                }
                items(recentNotes, key = { it.id }) { note ->
                    NoteCard(
                        note, { onOpenNote(note.id) }, Modifier.animateItem().padding(bottom = 16.dp),
                        testTag = TestTags.noteItem(note.id),
                    )
                }
            }
        }
    }
}

@Composable
private fun CapturePage(artHeight: Dp, onStartRecording: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val today = LocalDate.now()
    val weekday = stringArrayResource(R.array.weekdays)[today.dayOfWeek.value - 1]
    Paper(
        Modifier.fillMaxWidth(), stock = Stock.Slip, rules = RuleKind.Graph,
        tilt = -.9f, seed = "capture", tape = TapePlacement.Top,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.home_date_format, today.monthValue, today.dayOfMonth, weekday),
                style = MementoTextStyles.DateLabel, color = LL.PencilText,
            )
            Spacer(Modifier.height(6.dp))
            Cassette(Modifier.fillMaxWidth().height(artHeight), pressed = pressed)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.home_greeting), style = MementoTextStyles.Greeting,
                color = LL.Ink, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            VoiceKey(
                stringResource(R.string.action_start_recording), "mic", onStartRecording,
                Modifier.testTag(TestTags.MIC_BUTTON), interactions,
            )
        }
    }
}
