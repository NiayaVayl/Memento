package com.memento.presentation.recording

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.GlassPanel
import com.memento.core.designsystem.component.GlassAlertDialog
import com.memento.core.designsystem.component.LocalScene
import com.memento.core.designsystem.component.MementoPrimaryButton
import com.memento.core.designsystem.component.SpeakerTag
import com.memento.core.designsystem.component.VoiceIcon
import com.memento.core.designsystem.component.VoiceKey
import com.memento.core.designsystem.component.glass
import com.memento.core.designsystem.component.portraitHeight
import com.memento.core.designsystem.component.skyline
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.presentation.common.MementoTopBar
import com.memento.presentation.common.formatDuration
import com.memento.speech.audio.AudioPermission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChangedBy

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
    paperMotion: Modifier = Modifier,
) {
    val context = LocalContext.current
    val originalSession = rememberSaveable { viewModel.sessionKey }
    if (originalSession != viewModel.sessionKey) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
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

    val haptic = LocalHapticFeedback.current
    val scene = LocalScene.current
    var lastPaused by rememberSaveable { mutableStateOf(state.paused) }
    LaunchedEffect(state.phase, state.paused) {
        if (state.phase == RecordingPhase.Recording && lastPaused != state.paused) {
            lastPaused = state.paused
            haptic.performHapticFeedback(if (state.paused) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        }
    }
    var returnHome by rememberSaveable { mutableStateOf(false) }
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.phase, state.savedNoteId) {
        val savedId = state.savedNoteId
        if (state.phase == RecordingPhase.Saved && savedId != null) {
            scene.newNoteId = savedId
            if (state.interrupted) {
                android.widget.Toast.makeText(context, R.string.recording_interrupted_saved, android.widget.Toast.LENGTH_LONG).show()
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            }
            if (returnHome) onBack() else onSaved(savedId)
        }
    }

    fun handleBack() {
        when (state.phase) {
            RecordingPhase.Recording -> {
                returnHome = true
                viewModel.stopRecording()
            }
            RecordingPhase.Finishing -> Unit
            RecordingPhase.Error -> if (state.canRetrySave) confirmLeave = true else onBack()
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
    if (confirmLeave && state.canRetrySave) {
        GlassAlertDialog(
            title = stringResource(R.string.recording_unsaved_title),
            message = stringResource(R.string.recording_unsaved_message),
            confirmText = stringResource(R.string.recording_leave),
            dismissText = stringResource(R.string.common_cancel),
            onDismiss = { confirmLeave = false },
            onConfirm = {
                confirmLeave = false
                onBack()
            },
            danger = true,
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(if (state.phase == RecordingPhase.Error) Modifier.skyline() else Modifier)
            .systemBarsPadding()
            .testTag(TestTags.RECORDING_SCREEN),
    ) {
        MementoTopBar(
            title = stringResource(R.string.recording_title),
            modifier = Modifier.height(56.dp),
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
                onBack = { handleBack() },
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
                    onPause = viewModel::togglePause,
                    paperMotion = paperMotion,
                )
            }
        }
    }
}

/** Smooth the most recent 100 ms of actual microphone levels without recomposing the page. */
@Composable
private fun RecordingLight(live: State<RecordingUiState>, speaking: Boolean) {
    val scene = LocalScene.current
    val target = if (speaking) live.value.waveform.takeLast(5).maxOrNull() ?: 0f else 0f
    val energy = animateFloatAsState(target, tween(if (speaking) 135 else 320), label = "voice glow")
    DisposableEffect(scene, energy) {
        scene.level = { energy.value }
        onDispose { scene.level = { 0f } }
    }
}

@Composable
private fun RecordingBody(
    state: RecordingUiState,
    live: State<RecordingUiState>,
    phase: RecordingPhase,
    onStop: () -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier,
    paperMotion: Modifier = Modifier,
) {
    val recording = phase == RecordingPhase.Recording
    val active = recording && !state.paused
    RecordingLight(live, active && state.speechDetected)
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(590, easing = LinearEasing)) }
    fun Modifier.arrive(start: Float, distance: Int) = graphicsLayer {
        val progress = FastOutSlowInEasing.transform(((enter.value - start) / .62f).coerceIn(0f, 1f))
        alpha = progress
        translationY = (1f - progress) * distance.dp.toPx()
    }
    val status = when {
        !recording -> statusLabel(phase)
        state.paused -> stringResource(R.string.recording_status_paused)
        state.preparingTranscript -> stringResource(R.string.recording_buffering)
        state.speechDetected -> stringResource(R.string.recording_status_speech)
        else -> statusLabel(phase)
    }
    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 20.dp), contentAlignment = Alignment.TopCenter) {
        val compact = maxHeight < 380.dp
        val art = portraitHeight(maxHeight + 56.dp, maxWidth + 40.dp)
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!compact) {
                Box(Modifier.fillMaxWidth().height(art - 20.dp)) {
                    Box(Modifier.align(Alignment.BottomStart).padding(bottom = 8.dp, start = 4.dp)) {
                        SpeakerTag()
                    }
                }
            }
            Column(Modifier.fillMaxWidth().arrive(.05f, 20).glass(20.dp).padding(horizontal = 17.dp, vertical = 7.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StatusLight(active)
                    Spacer(Modifier.width(7.dp))
                    Text(status, style = MementoTextStyles.HeroSubtitle, color = MementoColors.InkSoft,
                        modifier = Modifier.weight(1f).testTag(TestTags.RECORDING_STATUS))
                    Text(
                        formatDuration(state.elapsedMs),
                        style = MementoTextStyles.Timer.copy(
                            fontSize = if (compact) 19.sp else 24.sp, lineHeight = 30.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        ),
                        color = MementoColors.Ink, maxLines = 1, modifier = Modifier.testTag(TestTags.RECORDING_TIMER),
                    )
                }
                WaveformBars(
                    levels = { live.value.waveform }, active = active,
                    modifier = Modifier.fillMaxWidth().height(if (compact) 16.dp else 29.dp)
                        .testTag(TestTags.RECORDING_WAVEFORM),
                )
            }
            Spacer(Modifier.height(8.dp))
            TranscriptCard(state, phase, Modifier.weight(1f).fillMaxWidth().arrive(.20f, 32).then(paperMotion))
            Spacer(Modifier.height(if (compact) 10.dp else 15.dp))
            if (recording) {
                Row(
                    Modifier.fillMaxWidth().arrive(.38f, 44).height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(13.dp),
                ) {
                    VoiceKey(
                        stringResource(if (state.paused) R.string.recording_continue else R.string.recording_pause),
                        if (state.paused) VoiceIcon.Play else VoiceIcon.Pause, onPause,
                        Modifier.weight(1f).fillMaxHeight().testTag(TestTags.RECORDING_PAUSE),
                        secondary = true, enabled = !state.changingCapture,
                    )
                    VoiceKey(
                        stringResource(R.string.recording_hint_stop), VoiceIcon.Stop, onStop,
                        Modifier.weight(1.55f).fillMaxHeight().testTag(TestTags.RECORDING_MIC_BUTTON),
                    )
                }
            } else {
                Box(Modifier.height(52.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = MementoColors.AccentDeep, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp),
                    )
                }
            }
            Spacer(Modifier.height(if (compact) 12.dp else 20.dp))
        }
    }
}

@Composable
private fun StatusLight(active: Boolean) {
    val beat = rememberInfiniteTransition(label = "record_light").animateFloat(
        0f, 1f, infiniteRepeatable(tween(920), RepeatMode.Reverse), label = "pulse",
    )
    val color = if (active) Color(0xFFE25439) else MementoColors.PencilText
    Canvas(Modifier.size(12.dp)) {
        if (active) drawCircle(color.copy(.22f * beat.value), size.width * .50f)
        drawCircle(color, size.width * .29f)
    }
}

@Composable
private fun WaveformBars(
    levels: () -> List<Float>,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.recording_waveform_description)
    val phase = rememberInfiniteTransition(label = "listening").animateFloat(
        0f, 6.2831855f, infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "baseline",
    )
    // Interpolate consecutive 100 ms UI samples in the draw pass. Height always comes from PCM.
    val blend = remember { Animatable(1f) }
    val current = levels()
    var previous by remember { mutableStateOf(current) }
    var target by remember { mutableStateOf(current) }
    LaunchedEffect(current) {
        previous = target
        target = current
        blend.snapTo(0f)
        blend.animateTo(1f, tween(95, easing = LinearEasing))
    }
    val ink = if (active) MementoColors.Wave else MementoColors.PencilText
    Canvas(modifier.semantics { contentDescription = description }) {
        if (target.isEmpty()) return@Canvas
        val step = size.width / target.size
        val nib = minOf(step * .52f, 4.dp.toPx())
        val range = (size.height - nib) * .45f
        val pulse = if (active) phase.value else 0f
        target.forEachIndexed { index, amplitude ->
            val prior = previous.getOrNull(index) ?: amplitude
            val level = (prior + (amplitude - prior) * blend.value).coerceIn(0f, 1f)
            val x = step * (index + .5f)
            val half = maxOf(.3f, range * level)
            val shimmer = if (active) .13f * kotlin.math.cos(pulse - index * .26f) else 0f
            val tint = androidx.compose.ui.graphics.lerp(ink, Color(0xFFE2603B), level)
            drawLine(
                tint.copy(alpha = (.56f + shimmer + level * .55f).coerceIn(0f, 1f)),
                Offset(x, center.y - half), Offset(x, center.y + half), nib, StrokeCap.Round,
            )
        }
    }
}

@Composable
internal fun TranscriptCard(
    state: RecordingUiState,
    phase: RecordingPhase,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val accent = MementoColors.AccentDeep
    val display = remember(state.confirmedText, state.partialText, accent) {
        buildRecordingDisplay(state.confirmedText, state.partialText, accent)
    }
    val ink = remember { Animatable(0f) }
    var previousCount by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var inkFrom by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(state.confirmedText) {
        val count = state.confirmedText.length
        inkFrom = previousCount.coerceAtMost(count)
        previousCount = count
        if (count > inkFrom) {
            ink.snapTo(1f)
            ink.animateTo(0f, tween(640))
        }
    }
    val dragging by scrollState.interactionSource.collectIsDraggedAsState()
    var following by remember { mutableStateOf(true) }
    LaunchedEffect(dragging, scrollState.canScrollForward) {
        if (dragging) following = false
        else if (!scrollState.canScrollForward) following = true
    }
    LaunchedEffect(scrollState.maxValue, following) {
        if (following && !dragging && scrollState.maxValue != Int.MAX_VALUE) {
            scrollState.animateScrollTo(scrollState.maxValue, tween(210))
        }
    }
    GlassPanel(
        modifier = modifier.testTag(TestTags.RECORDING_TRANSCRIPT),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp, vertical = 14.dp),
        ) {
            if (display.isEmpty()) {
                Text(
                    text = when {
                        state.paused -> stringResource(R.string.recording_paused_hint)
                        phase == RecordingPhase.Recording -> stringResource(R.string.recording_placeholder)
                        else -> statusLabel(phase)
                    },
                    style = MementoTextStyles.PoeticBody.copy(lineHeight = 30.sp),
                    color = MementoColors.SecondaryTextDeep,
                )
            } else {
                var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
                val pulse = rememberInfiniteTransition(label = "writing").animateFloat(
                    .24f, 1f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "ink",
                )
                Text(
                    text = display,
                    onTextLayout = { layout = it },
                    modifier = Modifier.drawBehind {
                        val text = layout
                        val confirmed = state.confirmedText.length
                        if (ink.value > 0f && text != null && confirmed > inkFrom &&
                            text.layoutInput.text.length >= confirmed
                        ) {
                            drawPath(text.getPathForRange(inkFrom, confirmed), accent.copy(.29f * ink.value))
                        }
                        if (!state.paused && phase == RecordingPhase.Recording && text != null) {
                            val end = text.getCursorRect(text.layoutInput.text.length)
                            val x = end.left + 2.dp.toPx()
                            drawLine(accent.copy(alpha = pulse.value),
                                Offset(x, end.top + end.height * .22f),
                                Offset(x, end.bottom - end.height * .22f), 2.dp.toPx(), StrokeCap.Round)
                        }
                    },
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
        if (!following && scrollState.canScrollForward) {
            TextButton(
                onClick = { following = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    .background(MementoColors.VoiceKey, RoundedCornerShape(20.dp))
                    .testTag(TestTags.RECORDING_LATEST),
            ) {
                Text(stringResource(R.string.recording_latest), color = MementoColors.OnAccent, style = MementoTextStyles.ButtonLabel)
            }
        }
    }
}

private fun buildRecordingDisplay(confirmed: String, partial: String, accent: Color): AnnotatedString {
    if (confirmed.isEmpty() && partial.isEmpty()) return AnnotatedString("")
    return buildAnnotatedString {
        append(confirmed)
        if (partial.isNotEmpty()) {
            withStyle(SpanStyle(color = accent)) {
                append(partial)
            }
        }
    }
}

@Composable
private fun PermissionContent(
    requestAttempted: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val topSpace = if (maxHeight < 380.dp) 12.dp else portraitHeight(maxHeight + 56.dp, maxWidth) - 20.dp
        Column(Modifier.widthIn(max = 600.dp).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(topSpace))
            GlassPanel(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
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
                        icon = VoiceIcon.Mic,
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
            Spacer(Modifier.height(16.dp))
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
                    text = buildRecordingDisplay(state.confirmedText, state.partialText, MementoColors.AccentDeep),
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
            if (state.confirmedText.isNotBlank()) {
                val context = LocalContext.current
                TextButton(onClick = {
                    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Memento", state.confirmedText))
                    if (android.os.Build.VERSION.SDK_INT < 33) {
                        android.widget.Toast.makeText(context, R.string.note_copy_done, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text(stringResource(R.string.recording_copy_text))
                }
            }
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
private fun warningMessage(failure: RecordingFailure): String =
    if (failure == RecordingFailure.SaveFailed) stringResource(R.string.recording_draft_retry)
    else failureMessage(failure)
