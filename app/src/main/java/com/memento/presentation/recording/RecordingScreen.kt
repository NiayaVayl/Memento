package com.memento.presentation.recording

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChangedBy
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.Cassette
import com.memento.core.designsystem.component.deskSurface
import com.memento.core.designsystem.component.MementoPrimaryButton
import com.memento.core.designsystem.component.VoiceKey
import com.memento.core.designsystem.looseleaf.LL
import com.memento.core.designsystem.looseleaf.Paper
import com.memento.core.designsystem.looseleaf.RuleKind
import com.memento.core.designsystem.looseleaf.ShadowKind
import com.memento.core.designsystem.looseleaf.Stock
import com.memento.core.designsystem.looseleaf.TapePlacement
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.presentation.common.formatDuration
import com.memento.presentation.common.MementoTopBar
import com.memento.speech.audio.AudioPermission
import kotlinx.coroutines.delay

/**
 * Real recording screen. It requests/verifies RECORD_AUDIO, then drives the local AudioRecord ->
 * SenseVoice pipeline through [RecordingViewModel]. Confirmed text, partial text, timer and
 * waveform all come from real audio/engine updates; no placeholder transcript is ever inserted.
 */
@Composable
fun RecordingScreen(
    viewModel: RecordingViewModel,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // AudioRecord publishes from a worker. Keep snapshot writes on the Android UI thread.
    val displayUpdates = remember(viewModel) {
        // Group five 20 ms chunks per visual tick. Keep the complete RMS history
        // in the emitted state, and deliver text, warnings and phase changes immediately.
        viewModel.uiState.distinctUntilChangedBy { snapshot ->
            snapshot.copy(elapsedMs = snapshot.elapsedMs / 100L, waveform = emptyList())
        }
    }
    val live = displayUpdates.collectAsStateWithLifecycle(
        initialValue = remember(viewModel) { viewModel.uiState.value },
        context = Dispatchers.Main.immediate,
    )
    val state by remember(live) {
        derivedStateOf {
            val current = live.value
            current.copy(elapsedMs = current.elapsedMs / 1000L * 1000L, waveform = emptyList())
        }
    }
    var hasPermission by remember { mutableStateOf(AudioPermission.hasPermission(context)) }
    var requestAttempted by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        if (granted && viewModel.uiState.value.phase == RecordingPhase.Idle) {
            viewModel.startRecording()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = AudioPermission.hasPermission(context)
                hasPermission = granted
                if (granted && viewModel.uiState.value.phase == RecordingPhase.Idle) {
                    viewModel.startRecording()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        val granted = AudioPermission.hasPermission(context)
        hasPermission = granted
        if (granted && viewModel.uiState.value.phase == RecordingPhase.Idle) {
            viewModel.startRecording()
        }
    }

    LaunchedEffect(state.phase, state.savedNoteId) {
        val savedId = state.savedNoteId
        if (state.phase == RecordingPhase.Saved && savedId != null) {
            onSaved(savedId)
        }
    }

    fun handleBack() {
        when (state.phase) {
            RecordingPhase.Recording -> viewModel.stopRecording()
            RecordingPhase.Finishing -> Unit
            else -> onBack()
        }
    }

    val openSettings = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "package:${context.packageName}".toUri(),
        )
        context.startActivity(intent)
    }

    BackHandler { handleBack() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .deskSurface()
            .systemBarsPadding()
            .testTag(TestTags.RECORDING_SCREEN),
    ) {
        MementoTopBar(
            title = stringResource(R.string.recording_title),
            onBack = { handleBack() },
        )
        when {
            state.phase == RecordingPhase.Idle && !hasPermission -> PermissionContent(
                requestAttempted = requestAttempted,
                onRequestPermission = {
                    requestAttempted = true
                    permissionLauncher.launch(AudioPermission.RECORD_AUDIO)
                },
                onOpenSettings = openSettings,
            )

            state.phase == RecordingPhase.Error -> RecordingFailureContent(
                state = state,
                onRetrySave = { viewModel.retrySave() },
                onBack = onBack,
            )

            else -> {
                val effectivePhase = if (state.phase == RecordingPhase.Idle && hasPermission) {
                    RecordingPhase.Preparing
                } else {
                    state.phase
                }
                RecordingBody(
                    state = state,
                    live = live,
                    phase = effectivePhase,
                    onStop = { viewModel.stopRecording() },
                )
            }
        }
    }
}

@Composable
private fun RecordingBody(
    state: RecordingUiState,
    live: State<RecordingUiState>,
    phase: RecordingPhase,
    onStop: () -> Unit,
) {
    val recording = phase == RecordingPhase.Recording
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = MementoDimens.ScreenHorizontal)) {
        val compact = maxHeight < 385.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!compact) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Cassette(Modifier.weight(1f).height(78.dp), elapsedMs = { live.value.elapsedMs })
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(
                            formatDuration(state.elapsedMs), style = MementoTextStyles.Timer.copy(fontSize = 32.sp),
                            color = LL.Ink, modifier = Modifier.testTag(TestTags.RECORDING_TIMER),
                        )
                        Text(
                            statusLabel(phase), style = MementoTextStyles.PoeticBody, color = LL.InkSoft,
                            modifier = Modifier.testTag(TestTags.RECORDING_STATUS),
                        )
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(statusLabel(phase), Modifier.testTag(TestTags.RECORDING_STATUS), color = LL.Ink)
                    Text(formatDuration(state.elapsedMs), Modifier.testTag(TestTags.RECORDING_TIMER), color = LL.Ink)
                }
            }
            WaveformBars(
                levels = { live.value.waveform }, active = recording,
                modifier = Modifier.fillMaxWidth().height(if (compact) 28.dp else 52.dp)
                    .testTag(TestTags.RECORDING_WAVEFORM),
            )
            Spacer(Modifier.height(14.dp))
            TranscriptCard(state, phase, Modifier.weight(1f).fillMaxWidth())
            Spacer(Modifier.height(if (compact) 10.dp else 24.dp))
            if (recording) {
                VoiceKey(
                    stringResource(R.string.recording_hint_stop), "square", onStop,
                    Modifier.testTag(TestTags.RECORDING_MIC_BUTTON),
                )
            } else {
                Box(Modifier.height(50.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = MementoColors.AccentDeep, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp),
                    )
                }
            }
            Spacer(Modifier.height(if (compact) 10.dp else 24.dp))
        }
    }
}

@Composable
private fun WaveformBars(
    levels: () -> List<Float>,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.recording_waveform_description)
    Canvas(modifier.semantics { contentDescription = description }) {
        val amplitudes = levels()
        if (amplitudes.isEmpty()) return@Canvas
        val step = size.width / amplitudes.size
        val width = minOf(step * .58f, 5.dp.toPx())
        val range = (size.height - width).coerceAtLeast(0f) * .46f
        amplitudes.forEachIndexed { index, amplitude ->
            val level = amplitude.coerceIn(0f, 1f)
            val x = step * (index + .5f)
            val half = maxOf(.5f, range * level)
            drawLine(
                MementoColors.Marker.copy(alpha = if (active) .52f + .48f * level else .3f),
                Offset(x, center.y - half), Offset(x, center.y + half), width, StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun TranscriptCard(
    state: RecordingUiState,
    phase: RecordingPhase,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val display = remember(state.confirmedText, state.partialText) {
        buildRecordingDisplay(state.confirmedText, state.partialText)
    }
    LaunchedEffect(state.confirmedText, state.partialText) {
        delay(24)
        scrollState.animateScrollTo(Int.MAX_VALUE)
    }
    Paper(
        modifier = modifier.testTag(TestTags.RECORDING_TRANSCRIPT),
        stock = Stock.Slip,
        tape = TapePlacement.Top,
        rules = RuleKind.Pad,
        seed = "recording-transcript",
        tilt = 0f,
        shadow = ShadowKind.Pad,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = MementoDimens.Space20, vertical = MementoDimens.Space16),
        ) {
            if (display.isEmpty()) {
                Text(
                    text = if (phase == RecordingPhase.Recording) stringResource(R.string.recording_placeholder) else statusLabel(phase),
                    style = MementoTextStyles.PoeticBody,
                    color = MementoColors.SecondaryTextDeep,
                )
            } else {
                Text(
                    text = display,
                    style = MementoTextStyles.ReadingBody.copy(lineHeight = 30.sp),
                    color = MementoColors.PrimaryText,
                )
            }
            val warning = state.failure
            if (warning != null && state.errorDetail != null) {
                Spacer(Modifier.height(MementoDimens.Space16))
                Text(
                    text = warningMessage(warning) + " " + state.errorDetail.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MementoColors.Error,
                )
            }
            state.audioWarning?.let { detail ->
                Spacer(Modifier.height(MementoDimens.Space16))
                Text(
                    text = stringResource(R.string.recording_audio_warning, detail),
                    style = MaterialTheme.typography.bodySmall,
                    color = MementoColors.Error,
                    modifier = Modifier.testTag(TestTags.RECORDING_AUDIO_WARNING),
                )
            }
        }
    }
}

private fun buildRecordingDisplay(confirmed: String, partial: String): AnnotatedString {
    if (confirmed.isEmpty() && partial.isEmpty()) return AnnotatedString("")
    return buildAnnotatedString {
        append(confirmed)
        if (partial.isNotEmpty()) {
            if (confirmed.isNotEmpty() && confirmed.last().isAsciiWordChar() && partial.first().isAsciiWordChar()) {
                append(" ")
            }
            withStyle(SpanStyle(color = MementoColors.AccentDeep)) {
                append(partial)
            }
        }
    }
}

private fun Char.isAsciiWordChar(): Boolean =
    this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

@Composable
private fun PermissionContent(
    requestAttempted: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Paper(Modifier.fillMaxWidth(), stock = Stock.Slip, seed = "permission", tape = TapePlacement.Top) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Cassette(Modifier.fillMaxWidth().height(92.dp))
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.recording_permission_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MementoColors.PrimaryText,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(MementoDimens.Space12))
                Text(
                    text = stringResource(R.string.recording_permission_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MementoColors.SecondaryTextDeep,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(MementoDimens.Space24))
                VoiceKey(
                    icon = "mic",
                    label = stringResource(R.string.recording_permission_allow),
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.RECORDING_PERMISSION_GRANT),
                )
                if (requestAttempted) {
                    Spacer(Modifier.height(MementoDimens.Space16))
                    Text(
                        text = stringResource(R.string.recording_permission_denied_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MementoColors.SecondaryTextDeep,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(MementoDimens.Space4))
                    TextButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag(TestTags.RECORDING_OPEN_SETTINGS),
                    ) {
                        Text(
                            text = stringResource(R.string.common_open_system_settings),
                            color = MementoColors.AccentDeep,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordingFailureContent(
    state: RecordingUiState,
    onRetrySave: () -> Unit,
    onBack: () -> Unit,
) {
    val failure = state.failure ?: RecordingFailure.Processing
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = MementoDimens.ScreenHorizontal,
                end = MementoDimens.ScreenHorizontal,
                top = MementoDimens.Space8,
                bottom = MementoDimens.Space32,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(MementoDimens.Space24))
        if (state.confirmedText.isNotBlank() || state.partialText.isNotBlank()) {
            val shape = RoundedCornerShape(MementoDimens.CardCorner)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .clip(shape)
                    .background(MementoColors.Surface)
                    .border(1.dp, MementoColors.Divider, shape)
                    .verticalScroll(rememberScrollState())
                    .padding(MementoDimens.Space20),
            ) {
                Text(
                    text = buildRecordingDisplay(state.confirmedText, state.partialText),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MementoColors.PrimaryText,
                )
            }
            Spacer(Modifier.height(MementoDimens.Space24))
        }
        Text(
            text = failureTitle(failure),
            style = MaterialTheme.typography.headlineSmall,
            color = MementoColors.PrimaryText,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(MementoDimens.Space12))
        Text(
            text = failureMessage(failure),
            style = MaterialTheme.typography.bodyMedium,
            color = MementoColors.SecondaryTextDeep,
            textAlign = TextAlign.Center,
        )
        if (!state.errorDetail.isNullOrBlank()) {
            Spacer(Modifier.height(MementoDimens.Space8))
            Text(
                text = stringResource(R.string.recording_failure_detail, state.errorDetail),
                style = MaterialTheme.typography.bodySmall,
                color = MementoColors.SecondaryText,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(MementoDimens.Space24))
        if (state.canRetrySave) {
            MementoPrimaryButton(
                text = stringResource(R.string.recording_retry_save),
                onClick = onRetrySave,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.RECORDING_RETRY_SAVE),
            )
            Spacer(Modifier.height(MementoDimens.Space8))
            TextButton(onClick = onBack) {
                Text(
                    text = stringResource(R.string.common_back),
                    color = MementoColors.SecondaryTextDeep,
                )
            }
        } else {
            MementoPrimaryButton(
                text = stringResource(R.string.common_back),
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun statusLabel(phase: RecordingPhase): String = stringResource(
    when (phase) {
        RecordingPhase.Idle -> R.string.recording_status_idle
        RecordingPhase.Preparing -> R.string.recording_status_preparing
        RecordingPhase.Recording -> R.string.recording_status_listening
        RecordingPhase.Finishing -> R.string.recording_status_finishing
        RecordingPhase.Saved -> R.string.recording_status_saved
        RecordingPhase.Error -> R.string.recording_failure_processing_title
    },
)

@Composable
private fun failureTitle(failure: RecordingFailure): String = stringResource(
    when (failure) {
        RecordingFailure.ModelUnavailable -> R.string.recording_failure_model_title
        RecordingFailure.PermissionDenied -> R.string.recording_failure_permission_title
        RecordingFailure.SaveFailed -> R.string.recording_failure_save_title
        RecordingFailure.Processing -> R.string.recording_failure_processing_title
    },
)

@Composable
private fun failureMessage(failure: RecordingFailure): String = stringResource(
    when (failure) {
        RecordingFailure.ModelUnavailable -> R.string.recording_failure_model_message
        RecordingFailure.PermissionDenied -> R.string.recording_failure_permission_message
        RecordingFailure.SaveFailed -> R.string.recording_failure_save_message
        RecordingFailure.Processing -> R.string.recording_failure_processing_message
    },
)

@Composable
private fun warningMessage(failure: RecordingFailure): String = failureMessage(failure)
