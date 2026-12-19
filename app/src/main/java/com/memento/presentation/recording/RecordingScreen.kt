package com.memento.presentation.recording

import android.content.Intent
import android.provider.Settings
import androidx.core.net.toUri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.MementoPrimaryButton
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.presentation.common.MementoTopBar
import com.memento.presentation.common.formatDuration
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
    val state by viewModel.uiState.collectAsStateWithLifecycle()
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
            .background(MementoColors.Background)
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
    phase: RecordingPhase,
    onStop: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = MementoDimens.ScreenHorizontal),
    ) {
        Spacer(Modifier.height(MementoDimens.Space8))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = statusLabel(phase),
                style = MementoTextStyles.SectionTitle,
                color = MementoColors.PrimaryText,
                modifier = Modifier.testTag(TestTags.RECORDING_STATUS),
            )
            Text(
                text = formatDuration(state.elapsedMs),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.Normal,
                    fontSize = 34.sp,
                    lineHeight = 40.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = MementoColors.PrimaryText,
                modifier = Modifier.testTag(TestTags.RECORDING_TIMER),
            )
        }
        Spacer(Modifier.height(MementoDimens.Space12))
        WaveformBars(
            levels = state.waveform,
            active = phase == RecordingPhase.Recording || phase == RecordingPhase.Preparing,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.RECORDING_WAVEFORM),
        )
        Spacer(Modifier.height(MementoDimens.Space20))
        TranscriptCard(
            state = state,
            phase = phase,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        Spacer(Modifier.height(MementoDimens.Space20))
        RecordingControl(phase = phase, onStop = onStop)
        if (phase == RecordingPhase.Recording) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.recording_hint_stop),
                style = MaterialTheme.typography.labelMedium,
                color = MementoColors.SecondaryTextDeep,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(MementoDimens.Space16))
    }
}

@Composable
private fun WaveformBars(
    levels: List<Float>,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.recording_waveform_description)
    Row(
        modifier = modifier
            .height(56.dp)
            .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        levels.forEachIndexed { index, level ->
            val clamped = level.coerceIn(0f, 1f)
            val barHeight by animateDpAsState(
                targetValue = 4.dp + 44.dp * clamped,
                animationSpec = tween(durationMillis = 90, easing = MementoMotion.Standard),
                label = "recording_wave_$index",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(barHeight)
                    .clip(RoundedCornerShape(50))
                    .background(
                        MementoColors.Accent.copy(
                            alpha = if (active) 0.35f + 0.55f * clamped else 0.25f,
                        ),
                    ),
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
    val shape = RoundedCornerShape(MementoDimens.CardCorner)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MementoColors.Surface)
            .border(1.dp, MementoColors.Divider, shape)
            .verticalScroll(scrollState)
            .padding(MementoDimens.Space20)
            .testTag(TestTags.RECORDING_TRANSCRIPT),
    ) {
        if (display.isEmpty()) {
            Text(
                text = stringResource(R.string.recording_placeholder),
                style = MementoTextStyles.PoeticBody,
                color = MementoColors.SecondaryTextDeep,
            )
        } else {
            Text(
                text = display,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 28.sp),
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
private fun RecordingControl(
    phase: RecordingPhase,
    onStop: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        when (phase) {
            RecordingPhase.Recording -> {
                val haptic = LocalHapticFeedback.current
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.94f else 1f,
                    animationSpec = MementoMotion.PressSpring,
                    label = "recording_stop_scale",
                )
                val stopDescription = stringResource(R.string.recording_hint_stop)
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .scale(scale)
                        .shadow(
                            elevation = 12.dp,
                            shape = CircleShape,
                            clip = false,
                            ambientColor = MementoColors.AccentShade.copy(alpha = 0.3f),
                            spotColor = MementoColors.AccentShade.copy(alpha = 0.4f),
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MementoColors.AccentLight,
                                    MementoColors.AccentDeep,
                                    MementoColors.AccentShade,
                                ),
                            ),
                        )
                        .border(1.dp, MementoColors.RimLight, CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onStop()
                            },
                        )
                        .semantics { contentDescription = stopDescription }
                        .testTag(TestTags.RECORDING_MIC_BUTTON),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(MementoColors.OnAccent),
                    )
                }
            }

            RecordingPhase.Preparing,
            RecordingPhase.Finishing -> Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(MementoColors.Beige.copy(alpha = 0.55f))
                    .border(1.dp, MementoColors.Divider, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = MementoColors.AccentDeep,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp),
                )
            }

            else -> Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(MementoColors.Beige.copy(alpha = 0.55f))
                    .border(1.dp, MementoColors.Divider, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_mic),
                    contentDescription = null,
                    tint = MementoColors.SecondaryText,
                    modifier = Modifier.size(30.dp),
                )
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = MementoDimens.ScreenHorizontal,
                end = MementoDimens.ScreenHorizontal,
                bottom = MementoDimens.Space32,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(MementoColors.Beige.copy(alpha = 0.55f))
                .border(1.dp, MementoColors.Divider, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_mic),
                contentDescription = null,
                tint = MementoColors.AccentDeep,
                modifier = Modifier.size(36.dp),
            )
        }
        Spacer(Modifier.height(MementoDimens.Space24))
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
        MementoPrimaryButton(
            text = stringResource(R.string.recording_permission_allow),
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
