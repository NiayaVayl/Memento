package com.memento.presentation.note

import android.content.ClipData
import android.content.ClipboardManager
import android.media.MediaPlayer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.MementoIconButton
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.presentation.common.EmptyState
import com.memento.presentation.common.MementoTopBar
import com.memento.presentation.common.formatDuration
import com.memento.presentation.common.formatFullDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun NoteDetailScreen(
    viewModel: NoteDetailViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
            if (state.title.isNotBlank()) {
                append(state.title.trim())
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
            .background(MementoColors.Background)
            .systemBarsPadding()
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
                        containerColor = MementoColors.Transparent,
                    )
                    MementoIconButton(
                        iconRes = R.drawable.ic_delete,
                        contentDescription = stringResource(R.string.note_delete_description),
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.testTag(TestTags.NOTE_DELETE_BUTTON),
                        tint = MementoColors.Error,
                        containerColor = MementoColors.Transparent,
                    )
                }
            },
        )
        when {
            state.isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MementoColors.AccentDeep)
            }

            state.notFound -> Box(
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

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = MementoDimens.ScreenHorizontal),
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
                Text(
                    text = when {
                        state.isSaving -> stringResource(R.string.note_saving)
                        state.saveError != null -> stringResource(R.string.note_save_error, state.saveError.orEmpty())
                        else -> stringResource(R.string.note_saved)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.saveError != null) MementoColors.Error else MementoColors.SecondaryTextDeep,
                    modifier = Modifier
                        .padding(bottom = MementoDimens.Space8)
                        .testTag(TestTags.NOTE_SAVE_STATUS),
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
                            Icon(
                                painter = painterResource(id = android.R.drawable.ic_media_play),
                                contentDescription = null,
                                tint = MementoColors.AccentDeep,
                                modifier = Modifier.size(18.dp),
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
                TextField(
                    value = state.title,
                    onValueChange = viewModel::onTitleChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.NOTE_TITLE_FIELD),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        lineHeight = 30.sp,
                    ),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.note_title_hint),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 22.sp),
                            color = MementoColors.SecondaryText.copy(alpha = 0.7f),
                        )
                    },
                    colors = noteTextFieldColors(),
                )
                TextField(
                    value = state.content,
                    onValueChange = viewModel::onContentChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag(TestTags.NOTE_CONTENT_FIELD),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 17.sp,
                        lineHeight = 28.sp,
                    ),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.note_content_hint),
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                            color = MementoColors.SecondaryText.copy(alpha = 0.7f),
                        )
                    },
                    colors = noteTextFieldColors(),
                )
                Spacer(Modifier.height(MementoDimens.Space8))
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MementoColors.Surface,
            title = {
                Text(
                    text = stringResource(R.string.note_delete_title),
                    style = MementoTextStyles.SectionTitle,
                    color = MementoColors.PrimaryText,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.note_delete_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MementoColors.SecondaryTextDeep,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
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
                    colors = ButtonDefaults.textButtonColors(contentColor = MementoColors.Error),
                    modifier = Modifier.testTag(TestTags.NOTE_DELETE_CONFIRM),
                ) {
                    Text(text = stringResource(R.string.note_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(text = stringResource(R.string.common_cancel), color = MementoColors.SecondaryTextDeep)
                }
            },
        )
    }
}

@Composable
private fun noteTextFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    focusedTextColor = MementoColors.PrimaryText,
    unfocusedTextColor = MementoColors.PrimaryText,
    disabledTextColor = MementoColors.SecondaryTextDeep,
    cursorColor = MementoColors.AccentDeep,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
    focusedPlaceholderColor = MementoColors.SecondaryText,
    unfocusedPlaceholderColor = MementoColors.SecondaryText,
)
