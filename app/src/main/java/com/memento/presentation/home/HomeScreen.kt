package com.memento.presentation.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.*
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.core.designsystem.theme.ThemeMode
import com.memento.core.designsystem.theme.themeChoice
import com.memento.domain.model.Note
import com.memento.presentation.common.NoteCard
import com.memento.presentation.common.noteMotion
import java.time.LocalDate

@Composable
fun HomeScreen(
    onKeyword: (String) -> Unit,
    onStartRecording: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    recoveredNoteId: Long? = null,
    recoveryFailed: Boolean = false,
    onDismissRecovery: () -> Unit = {},
    recentNotes: List<Note> = emptyList(),
    onOpenNote: (Long) -> Unit = {},
) {
    BoxWithConstraints(
        modifier.fillMaxSize().systemBarsPadding().testTag(TestTags.HOME_SCREEN),
        contentAlignment = Alignment.TopCenter,
    ) {
        val artHeight = portraitHeight(maxHeight, maxWidth)
        val scene = LocalScene.current
        val list = scene.list
        // LazyColumn otherwise keeps "capture" anchored and inserts the recovery notice offscreen.
        LaunchedEffect(recoveredNoteId, recoveryFailed) {
            if (recoveredNoteId != null || recoveryFailed) list.scrollToItem(0)
        }
        val compact by remember(list) {
            derivedStateOf { list.firstVisibleItemIndex > 0 && list.layoutInfo.visibleItemsInfo.none { it.key == "capture" } }
        }
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 17.dp, end = 10.dp).heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (compact) {
                    MementoIconButton(
                        R.drawable.ic_mic, stringResource(R.string.action_start_recording), onStartRecording,
                        variant = ButtonVariant.Default,
                    )
                } else SignalMark(Modifier.size(29.dp))
                Text(
                    "MEMENTO", Modifier.weight(1f).padding(start = 6.dp),
                    style = MementoTextStyles.Wordmark.copy(fontSize = 19.sp, letterSpacing = (-.8).sp,
                        fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic),
                    color = MementoColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val night = MementoColors.dark
                val action = stringResource(if (night) R.string.theme_switch_light else R.string.theme_switch_dark)
                Box(
                    Modifier.size(48.dp).testTag(TestTags.THEME_BUTTON).semantics { contentDescription = action }
                        .themeChoice(if (night) ThemeMode.Light else ThemeMode.Dark, action),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(38.dp).glass(20.dp, true), contentAlignment = Alignment.Center) {
                        DayStamp(night = !night)
                    }
                }
                MementoIconButton(
                    R.drawable.ic_search, stringResource(R.string.action_search), onOpenSearch,
                    Modifier.testTag(TestTags.SEARCH_BUTTON),
                )
                MementoIconButton(
                    R.drawable.ic_settings, stringResource(R.string.action_settings), onOpenSettings,
                    Modifier.testTag(TestTags.SETTINGS_BUTTON),
                )
            }
            LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 16.dp)) {
                if (recoveredNoteId != null || recoveryFailed) {
                    item(key = "recovery") {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp).glass().padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                if (recoveredNoteId != null) {
                                    Text(
                                        stringResource(R.string.home_recovered_audio),
                                        Modifier.clickable(role = Role.Button) {
                                            onDismissRecovery()
                                            onOpenNote(recoveredNoteId)
                                        }.heightIn(min = 48.dp).padding(vertical = 10.dp),
                                        style = MementoTextStyles.HeroSubtitle, color = MementoColors.Ink,
                                    )
                                }
                                if (recoveryFailed) {
                                    Text(stringResource(R.string.home_recovery_failed), color = MementoColors.Ink)
                                }
                            }
                            androidx.compose.material3.TextButton(onClick = onDismissRecovery) {
                                Text(stringResource(R.string.home_recovery_dismiss), color = MementoColors.InkSoft)
                            }
                        }
                    }
                }
                item(key = "capture") {
                    CapturePage(artHeight, onStartRecording)
                }
                item(key = "recent") {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 18.dp, top = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MarkerHeading(stringResource(R.string.home_recent_title))
                        Spacer(Modifier.weight(1f))
                        Row(
                            Modifier.heightIn(min = 48.dp).testTag(TestTags.HISTORY_BUTTON)
                                .clickable(role = Role.Button, onClick = onOpenHistory),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(R.string.action_history), style = MementoTextStyles.HeroSubtitle, color = MementoColors.Ink)
                            Spacer(Modifier.width(4.dp))
                            MementoIcon(R.drawable.ic_arrow_back, Modifier.graphicsLayer { rotationZ = 180f }, size = 18.dp)
                        }
                    }
                }
                if (recentNotes.isEmpty()) {
                    item(key = "empty") {
                        GlassPanel(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            Row(
                                Modifier.padding(horizontal = 17.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SignalMark(Modifier.size(23.dp), MementoColors.MarkerText)
                                Spacer(Modifier.width(12.dp))
                                Text(stringResource(R.string.home_empty_recent), style = MementoTextStyles.PoeticBody, color = MementoColors.InkSoft)
                            }
                        }
                    }
                }
                items(recentNotes, key = { it.id }) { note ->
                    NoteCard(
                        note, { onOpenNote(note.id) },
                        Modifier.noteMotion(this).padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                            .newRecording(scene, note.id),
                        onKeyword = onKeyword,
                        testTag = TestTags.noteItem(note.id),
                    )
                }
            }
        }
    }
}

/** Follow just the newly saved recording across the trip through detail. */
@Composable
private fun Modifier.newRecording(scene: CompanionSceneState, id: Long): Modifier {
    if (scene.newNoteId != id) return this
    val arrival = remember(id) { Animatable(0f) }
    val edge = MementoColors.AccentDeep
    LaunchedEffect(id) {
        arrival.animateTo(1f, tween(680, easing = androidx.compose.animation.core.LinearEasing))
        if (scene.newNoteId == id) scene.newNoteId = null
    }
    return graphicsLayer {
        val remaining = 1f - MementoMotion.Emphasized.transform((arrival.value * 2f).coerceAtMost(1f))
        translationY = 14.dp.toPx() * remaining
        scaleX = 1f - .025f * remaining
        scaleY = scaleX
    }.drawWithContent {
        drawContent()
        val shine = kotlin.math.sin(arrival.value * 3.1415927f).coerceAtLeast(0f)
        drawRoundRect(edge.copy(.48f * shine), cornerRadius = CornerRadius(22.dp.toPx()),
            style = Stroke(1.5.dp.toPx()))
    }
}

@Composable
private fun CapturePage(
    artHeight: Dp,
    onStartRecording: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = MementoColors.dark
    val today = LocalDate.now()
    val weekday = stringArrayResource(R.array.weekdays)[today.dayOfWeek.value - 1]
    val lines = stringArrayResource(if (dark) R.array.jinni_lines else R.array.fairy_lines)
    val scene = LocalScene.current
    var greeting by remember(dark) { mutableIntStateOf(0) }
    Column(modifier.fillMaxWidth()) {
        Spacer(Modifier.fillMaxWidth().height(artHeight).clickable(
            role = Role.Button, onClickLabel = stringResource(R.string.change_line),
            interactionSource = null, indication = null,
        ) {
            greeting = (greeting + 1) % lines.size
            scene.greetingTick++
        })
        val shape = RoundedCornerShape(25.dp)
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .shadow(12.dp, shape, ambientColor = MementoColors.DeskDeep, spotColor = MementoColors.MarkerText.copy(.4f))
                .clip(shape),
        ) {
            // Frosted reflection behind the dialogue.
            Box(Modifier.matchParentSize().wrapContentHeight(Alignment.Top, unbounded = true)) {
                val height = artHeight + 116.dp
                CompanionPortrait(
                    Modifier.fillMaxWidth().height(height).offset(y = -artHeight).blur(16.dp),
                    visibleFraction = artHeight / height,
                )
            }
            Column(Modifier.fillMaxWidth().glass(25.dp, dialogue = true).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 15.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SpeakerTag()
                    Spacer(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.home_date_format, today.monthValue, today.dayOfMonth, weekday),
                        style = MementoTextStyles.DateLabel.copy(fontSize = 12.sp),
                        color = MementoColors.InkSoft,
                    )
                }
                AnimatedContent(lines[greeting], label = "greeting", modifier = Modifier.padding(vertical = 10.dp)) { line ->
                    Text(line, color = MementoColors.Ink, fontSize = 18.sp, lineHeight = 26.sp,
                        fontWeight = FontWeight.Bold)
                }
                VoiceKey(
                    stringResource(R.string.action_start_recording), VoiceIcon.Mic, onStartRecording,
                    Modifier.fillMaxWidth().testTag(TestTags.MIC_BUTTON),
                )
            }
        }
    }
}
