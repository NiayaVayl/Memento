package com.memento.presentation.note

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect

import android.content.ClipboardManager
import android.content.ClipData
import android.media.MediaPlayer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.deskSurface
import com.memento.core.designsystem.component.MementoIconButton
import com.memento.core.designsystem.looseleaf.LL
import com.memento.core.designsystem.looseleaf.LLAlertDialog
import com.memento.core.designsystem.looseleaf.LLSeparator
import com.memento.core.designsystem.looseleaf.LooseleafIcon
import com.memento.core.designsystem.looseleaf.Paper
import com.memento.core.designsystem.looseleaf.ShadowKind
import com.memento.core.designsystem.looseleaf.Stock
import com.memento.core.designsystem.looseleaf.TapePlacement
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.domain.usecase.NoteTitleGenerator
import com.memento.presentation.common.EmptyState
import com.memento.presentation.common.formatDuration
import com.memento.presentation.common.formatFullDateTime
import com.memento.presentation.common.MementoTopBar
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NoteDetailScreen(
    viewModel: NoteDetailViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    paperMotion: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val heading = remember(state.manualTitle, state.aiTitle, state.content) {
        state.manualTitle ?: state.aiTitle ?: NoteTitleGenerator.automaticHeading(state.content)
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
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

    fun handleBack() {
        scope.launch {
            viewModel.flushPendingSave()
            withContext(Dispatchers.Main.immediate) { onBack() }
        }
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

    BackHandler { handleBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .deskSurface()
            .systemBarsPadding()
            .imePadding()
            .testTag(TestTags.NOTE_DETAIL_SCREEN),
    ) {
        MementoTopBar(
            title = stringResource(R.string.note_detail_title),
            onBack = { handleBack() },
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
                        onClick = { showDeleteDialog = true },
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

            else -> Paper(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MementoDimens.ScreenHorizontal, vertical = MementoDimens.Space8)
                    .then(paperMotion)
                    .testTag(TestTags.NOTE_PAPER),
                stock = Stock.Paper,
                seed = "note-detail",
                layTape = true,
                tilt = 0f,
                shadow = ShadowKind.Paper,
                tape = TapePlacement.Top,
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
                    return@Paper
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                ) {
                    Text(
                        text = buildString {
                            append(formatFullDateTime(state.createdAt))
                            append(" · ")
                            append(stringResource(R.string.note_duration_format, formatDuration(state.durationMs)))
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MementoColors.SecondaryText,
                        modifier = Modifier.padding(top = MementoDimens.Space4, bottom = MementoDimens.Space8),
                    )

                    state.audioPath?.takeIf { File(it).isFile }?.let { path ->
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
                                    ) { toggleAudio(path) }
                                    .padding(horizontal = MementoDimens.Space12, vertical = MementoDimens.Space8)
                                    .testTag(TestTags.NOTE_AUDIO_BUTTON),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LooseleafIcon(
                                    if (playingAudio) "square" else "play", size = 18.dp, tint = LL.OrangeText,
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
                    if (heading != null) {
                        PageField(
                            heading, viewModel::onTitleChange, stringResource(R.string.note_title_hint),
                            MementoTextStyles.NoteTitle, Modifier.testTag(TestTags.NOTE_TITLE_FIELD), title = true,
                        )
                        LLSeparator(alpha = .5f)
                    }
                    PageField(
                        state.content, viewModel::onContentChange, stringResource(R.string.note_content_hint),
                        MementoTextStyles.ReadingBody, Modifier.testTag(TestTags.NOTE_CONTENT_FIELD),
                    )
                    Row(
                        Modifier.padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!state.isSaving && state.saveError == null) {
                            val check = remember { Animatable(0f) }
                            androidx.compose.runtime.LaunchedEffect(Unit) {
                                check.animateTo(1f, tween(230, delayMillis = 300))
                            }
                            LooseleafIcon(
                                "check", size = 17.dp, tint = LL.Green,
                                modifier = Modifier.drawWithContent {
                                    clipRect(right = size.width * check.value) { this@drawWithContent.drawContent() }
                                },
                            )
                            Spacer(Modifier.size(6.dp))
                        }
                        Text(
                            text = when {
                                state.isSaving -> stringResource(R.string.note_saving)
                                state.saveError != null -> stringResource(R.string.note_save_error, state.saveError.orEmpty())
                                else -> stringResource(R.string.note_saved)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.saveError != null) LL.Red else LL.PencilText,
                            modifier = Modifier.testTag(TestTags.NOTE_SAVE_STATUS),
                        )
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        LLAlertDialog(
            title = stringResource(R.string.note_delete_title),
            message = stringResource(R.string.note_delete_message),
            confirmText = stringResource(R.string.note_delete_confirm),
            dismissText = stringResource(R.string.common_cancel),
            onConfirm = {
                showDeleteDialog = false
                scope.launch {
                    val result = viewModel.deleteNote()
                    withContext(Dispatchers.Main.immediate) {
                        result.fold(
                            onSuccess = { deleted ->
                                if (deleted) {
                                    onBack()
                                } else {
                                    Toast.makeText(context, R.string.common_error_generic, Toast.LENGTH_SHORT).show()
                                }
                            },
                            onFailure = {
                                Toast.makeText(context, R.string.common_error_generic, Toast.LENGTH_SHORT).show()
                            },
                        )
                    }
                }
            },
            onDismiss = { showDeleteDialog = false },
            danger = true,
            confirmTestTag = TestTags.NOTE_DELETE_CONFIRM,
            seed = "note-delete-dialog",
        )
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
    val rules = LL.RuleBlue
    BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = style.copy(color = LL.Ink),
        cursorBrush = SolidColor(LL.Focus),
        minLines = if (title) 1 else 2,
        keyboardOptions = if (title) KeyboardOptions(imeAction = ImeAction.Next) else KeyboardOptions.Default,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
            .drawBehind {
                if (!title) {
                    val pitch = style.lineHeight.toPx()
                    var y = 10.dp.toPx() + pitch
                    while (y < size.height) {
                        drawLine(rules.copy(alpha = .52f), Offset(0f, y), Offset(size.width, y), 1f)
                        y += pitch
                    }
                }
            }.padding(vertical = 10.dp),
        decorationBox = { editor ->
            Box {
                if (value.isEmpty()) Text(hint, style = style, color = LL.PencilText)
                editor()
            }
        },
    )
}
