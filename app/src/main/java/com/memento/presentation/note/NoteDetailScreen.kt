package com.memento.presentation.note

import android.content.ClipData
import android.content.ClipboardManager
import android.media.MediaPlayer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.GlassAlertDialog
import com.memento.core.designsystem.component.GlassPanel
import com.memento.core.designsystem.component.GlassSeparator
import com.memento.core.designsystem.component.MementoIcon
import com.memento.core.designsystem.component.MementoIconButton
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.domain.usecase.NoteTitleGenerator
import com.memento.presentation.common.KeywordChips
import com.memento.presentation.common.EmptyState
import com.memento.presentation.common.MementoTopBar
import com.memento.presentation.common.formatDuration
import com.memento.presentation.common.formatFullDateTime
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun NoteDetailScreen(
    onKeyword: (String) -> Unit,
    viewModel: NoteDetailViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    paperMotion: Modifier = Modifier,
) {
    val live by viewModel.uiState.collectAsStateWithLifecycle()
    // Keep the outgoing page intact while Room emits the deletion and the panel folds away.
    var deleting by remember { mutableStateOf<NoteDetailUiState?>(null) }
    val removal = remember { Animatable(0f) }
    val state = deleting ?: live
    val heading = state.manualTitle
    val originalScroll = rememberScrollState()
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var playingAudio by remember { mutableStateOf(false) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    val clipboard = remember(context) { context.getSystemService(ClipboardManager::class.java) }

    fun stopAudio() {
        mediaPlayer?.let { player ->
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.release() }
        }
        mediaPlayer = null
        playingAudio = false
    }

    fun toggleAudio(path: String) {
        if (playingAudio) {
            stopAudio()
            return
        }
        val file = File(path)
        if (!file.isFile) {
            Toast.makeText(context, R.string.note_audio_play_failed, Toast.LENGTH_SHORT).show()
            return
        }
        val player = MediaPlayer()
        try {
            player.setDataSource(file.absolutePath)
            player.setOnCompletionListener { stopAudio() }
            player.setOnErrorListener { _, _, _ ->
                stopAudio()
                Toast.makeText(context, R.string.note_audio_play_failed, Toast.LENGTH_SHORT).show()
                true
            }
            player.prepare()
            player.start()
            mediaPlayer = player
            playingAudio = true
        } catch (error: Exception) {
            runCatching { player.release() }
            mediaPlayer = null
            playingAudio = false
            Toast.makeText(context, R.string.note_audio_play_failed, Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopAudio() }
    }

    // A quick back gesture can resume this entry before its exit animation disposes it.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { leaving = false }

    fun leaveAfterSave(navigate: suspend () -> Unit) {
        if (leaving || deleting != null) return
        leaving = true
        focus.clearFocus()
        // Keep navigation on the main thread after Room suspends the save.
        scope.launch(Dispatchers.Main.immediate) {
            if (viewModel.flushPendingSave()) {
                navigate()
            } else {
                leaving = false
                // A newer edit may also have arrived while the write was in flight.
                showDiscardDialog = viewModel.uiState.value.saveError != null
            }
        }
    }

    suspend fun turnTo(id: Long, discard: Boolean = false) {
        if (viewModel.openRelated(id, discard)) {
            stopAudio()
        } else {
            Toast.makeText(context, R.string.common_error_generic, Toast.LENGTH_SHORT).show()
        }
        leaving = false
    }

    suspend fun returnFromNote(discard: Boolean = false) {
        if (state.noteId == viewModel.originId) onBack() else turnTo(viewModel.originId, discard)
    }

    fun copyNote() {
        val text = buildString {
            if (!heading.isNullOrBlank()) {
                append(heading.trim())
                append("\n\n")
            }
            append(state.content)
        }
        clipboard?.setPrimaryClip(ClipData.newPlainText("Memento note", text))
        Toast.makeText(context, R.string.note_copy_done, Toast.LENGTH_SHORT).show()
    }

    BackHandler { leaveAfterSave { returnFromNote() } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .testTag(TestTags.NOTE_DETAIL_SCREEN),
    ) {
        MementoTopBar(
            title = stringResource(R.string.note_detail_title),
            onBack = { leaveAfterSave { returnFromNote() } },
            actions = {
                if (!state.isLoading && !state.notFound) {
                    MementoIconButton(
                        iconRes = R.drawable.ic_copy,
                        contentDescription = stringResource(R.string.note_copy_description),
                        onClick = { copyNote() },
                        modifier = Modifier.testTag(TestTags.NOTE_COPY_BUTTON),
                    )
                    MementoIconButton(
                        iconRes = R.drawable.ic_delete,
                        contentDescription = stringResource(R.string.note_delete_description),
                        onClick = { if (!leaving && deleting == null) showDeleteDialog = true },
                        modifier = Modifier.testTag(TestTags.NOTE_DELETE_BUTTON),
                        tint = MementoColors.Error,
                    )
                }
            },
        )
        when {
            state.notFound && !state.isLoading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MementoDimens.ScreenHorizontal, vertical = MementoDimens.Space24),
            ) {
                EmptyState(
                    title = stringResource(R.string.note_not_found),
                    description = stringResource(R.string.note_detail_title),
                    modifier = Modifier.testTag(TestTags.NOTE_NOT_FOUND),
                )
            }

            else -> GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MementoDimens.ScreenHorizontal, vertical = MementoDimens.Space8)
                    .graphicsLayer {
                        val progress = removal.value
                        alpha = 1f - progress
                        scaleX = 1f - progress * .08f
                        scaleY = 1f - progress * .18f
                        translationY = progress * 12.dp.toPx()
                    }
                    .then(paperMotion)
                    .testTag(TestTags.NOTE_PAPER),
            ) {
                // Keep the destination sheet mounted from the first transition frame, even
                // while Room is opening. Quick reads should never flash a loading spinner.
                if (state.isLoading) {
                    var slow by remember { mutableStateOf(false) }
                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        kotlinx.coroutines.delay(500)
                        slow = true
                    }
                    Box(Modifier.fillMaxWidth().height(162.dp), contentAlignment = Alignment.Center) {
                        if (slow) CircularProgressIndicator(color = MementoColors.AccentDeep)
                    }
                    return@GlassPanel
                }
                NotePages(state, viewModel.originId, originalScroll) { page, scroll ->
                    // Outgoing text fields can still deliver IME callbacks during the overlap.
                    val pageTransition = transition
                    fun active() = deleting == null && page.noteId == viewModel.uiState.value.noteId
                    var titleFocused by remember { mutableStateOf(false) }
                    var bodyFocused by remember { mutableStateOf(false) }
                    var editingTitle by rememberSaveable { mutableStateOf(false) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(scroll)
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                    ) {
                        Text(
                            text = buildString {
                                append(formatFullDateTime(page.createdAt))
                                append(" · ")
                                append(stringResource(R.string.note_duration_format, formatDuration(page.durationMs)))
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MementoColors.SecondaryText,
                            modifier = Modifier.padding(top = MementoDimens.Space4, bottom = MementoDimens.Space8),
                        )

                        page.audioPath?.takeIf { File(it).isFile }?.let { path ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = MementoDimens.Space12)
                                    .border(1.dp, MementoColors.Divider, RoundedCornerShape(MementoDimens.PillCorner))
                                    .testTag(TestTags.NOTE_AUDIO_ROW),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = MementoDimens.Space16, top = 12.dp, bottom = 12.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.note_audio_title),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MementoColors.PrimaryText,
                                    )
                                    Text(
                                        text = stringResource(R.string.note_audio_wav),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MementoColors.SecondaryTextDeep,
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .padding(end = MementoDimens.Space12)
                                        .border(1.dp, MementoColors.Divider, RoundedCornerShape(MementoDimens.PillCorner))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            role = Role.Button,
                                        ) { if (active()) toggleAudio(path) }
                                        .padding(horizontal = MementoDimens.Space12, vertical = MementoDimens.Space8)
                                        .testTag(TestTags.NOTE_AUDIO_BUTTON),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    MementoIcon(
                                        if (playingAudio) R.drawable.ic_stop else R.drawable.ic_play, size = 18.dp, tint = MementoColors.OrangeText,
                                    )
                                    Spacer(Modifier.size(MementoDimens.Space8))
                                    Text(
                                        text = stringResource(
                                            if (playingAudio) R.string.note_audio_stop else R.string.note_audio_play,
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MementoColors.AccentDeep,
                                    )
                                }
                            }
                        }
                        KeywordChips(
                            page.keywords,
                            autoScroll = !titleFocused && !bodyFocused && !leaving && deleting == null,
                        ) { term ->
                            if (active()) leaveAfterSave { onKeyword(term) }
                        }
                        if (page.manualTitle != null || editingTitle) {
                            PageField(
                                page.manualTitle.orEmpty(),
                                {
                                    editingTitle = true
                                    if (active()) viewModel.onTitleChange(it)
                                },
                                stringResource(R.string.note_title_hint),
                                MementoTextStyles.NoteTitle,
                                Modifier.testTag(TestTags.NOTE_TITLE_FIELD).onFocusChanged { titleFocused = it.isFocused },
                                title = true,
                            )
                            GlassSeparator(alpha = .5f)
                        } else if (NoteTitleGenerator.isLong(page.content)) {
                            Text(
                                stringResource(R.string.add_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = MementoColors.PencilText,
                                modifier = Modifier.clickable { editingTitle = true }.padding(vertical = 10.dp),
                            )
                        }
                        PageField(
                            page.content,
                            { if (active()) viewModel.onContentChange(it) },
                            stringResource(R.string.note_content_hint),
                            MementoTextStyles.ReadingBody,
                            Modifier.testTag(TestTags.NOTE_CONTENT_FIELD).onFocusChanged { bodyFocused = it.isFocused },
                        )
                        Row(
                            Modifier.padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!page.isSaving && page.saveError == null) {
                                val check = remember { Animatable(0f) }
                                androidx.compose.runtime.LaunchedEffect(Unit) {
                                    check.animateTo(1f, tween(230, delayMillis = 300))
                                }
                                MementoIcon(
                                    R.drawable.ic_check, size = 17.dp, tint = MementoColors.Green,
                                    modifier = Modifier.drawWithContent {
                                        clipRect(right = size.width * check.value) { this@drawWithContent.drawContent() }
                                    },
                                )
                                Spacer(Modifier.size(6.dp))
                            }
                            Text(
                                text = when {
                                    page.isSaving -> stringResource(R.string.note_saving)
                                    page.saveError != null -> stringResource(R.string.note_save_error, page.saveError.orEmpty())
                                    else -> stringResource(R.string.note_saved)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (page.saveError != null) MementoColors.Red else MementoColors.PencilText,
                                modifier = Modifier.testTag(TestTags.NOTE_SAVE_STATUS),
                            )
                        }
                        if (page.keywords.isNotEmpty() && page.related.isNotEmpty()) {
                            Spacer(Modifier.size(16.dp))
                            GlassSeparator(alpha = .5f)
                            Text(stringResource(R.string.related_notes), style = MaterialTheme.typography.labelMedium,
                                color = MementoColors.PencilText, modifier = Modifier.padding(top = 14.dp))
                            for (note in page.related) {
                                Text(
                                    NoteTitleGenerator.visibleTitle(note) ?: note.content,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    color = MementoColors.AccentDeep,
                                    modifier = Modifier.fillMaxWidth().testTag("related-" + note.id).clickable {
                                        if (active() && pageTransition.currentState == EnterExitState.Visible) {
                                            leaveAfterSave { turnTo(note.id) }
                                        }
                                    }.padding(vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDiscardDialog && state.saveError != null) {
        GlassAlertDialog(
            title = stringResource(R.string.note_unsaved_title),
            message = stringResource(R.string.note_unsaved_message),
            confirmText = stringResource(R.string.note_discard),
            dismissText = stringResource(R.string.note_keep_editing),
            onConfirm = {
                showDiscardDialog = false
                scope.launch { returnFromNote(discard = true) }
            },
            onDismiss = { showDiscardDialog = false },
            danger = true,
        )
    }

    if (showDeleteDialog) {
        GlassAlertDialog(
            title = stringResource(R.string.note_delete_title),
            message = stringResource(R.string.note_delete_message),
            confirmText = stringResource(R.string.note_delete_confirm),
            dismissText = stringResource(R.string.common_cancel),
            onConfirm = {
                showDeleteDialog = false
                deleting = state
                focus.clearFocus()
                stopAudio()
                scope.launch {
                    if (!viewModel.deleteNote().getOrDefault(false)) {
                        deleting = null
                        Toast.makeText(context, R.string.common_error_generic, Toast.LENGTH_SHORT).show()
                    } else if (state.noteId == viewModel.originId) {
                        removal.animateTo(1f, tween(160, easing = MementoMotion.Standard))
                        onBack()
                    } else {
                        // Related notes already have their own reverse in-panel transition.
                        if (viewModel.openRelated(viewModel.originId)) deleting = null else onBack()
                    }
                }
            },
            onDismiss = { showDeleteDialog = false },
            danger = true,
            confirmTestTag = TestTags.NOTE_DELETE_CONFIRM,
        )
    }
}

/** Keep the glass and toolbar mounted. Only a different id turns the page, never an edit. */
@Composable
private fun NotePages(
    state: NoteDetailUiState,
    originId: Long,
    originalScroll: ScrollState,
    content: @Composable AnimatedContentScope.(NoteDetailUiState, ScrollState) -> Unit,
) {
    val shift = with(LocalDensity.current) { MementoMotion.NOTE_SHIFT_DP.dp.roundToPx() }
    AnimatedContent(
        targetState = state,
        contentKey = { it.noteId },
        contentAlignment = Alignment.TopStart,
        label = "related note",
        transitionSpec = {
            val distance = if (targetState.noteId == originId) -shift else shift
            val duration = MementoMotion.NOTE_TURN_MS
            val enter = fadeIn(tween(210, delayMillis = 65)) +
                slideInHorizontally(tween(duration, easing = MementoMotion.Emphasized)) { distance }
            val exit = fadeOut(tween(160)) +
                slideOutHorizontally(tween(190, easing = MementoMotion.Standard)) { -distance }
            (enter togetherWith exit).using(SizeTransform { _, _ ->
                tween(duration, easing = MementoMotion.Standard)
            })
        },
    ) { page ->
        val scroll = if (page.noteId == originId) originalScroll else rememberScrollState()
        content(page, scroll)
    }
}

@Composable
private fun PageField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    style: TextStyle,
    modifier: Modifier,
    title: Boolean = false,
) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = style.copy(color = MementoColors.Ink),
        cursorBrush = SolidColor(MementoColors.Focus),
        minLines = if (title) 1 else 2,
        keyboardOptions = if (title) KeyboardOptions(imeAction = ImeAction.Next) else KeyboardOptions.Default,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
            .padding(vertical = 10.dp),
        decorationBox = { editor ->
            Box {
                if (value.isEmpty()) Text(hint, style = style, color = MementoColors.PencilText)
                editor()
            }
        },
    )
}
