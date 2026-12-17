package com.memento.presentation.recording

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.memento.data.preferences.RecognitionLanguage
import com.memento.data.preferences.RecognitionPreferences
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.NoteAutoSaver
import com.memento.speech.audio.AudioChunk
import com.memento.speech.audio.AudioConfig
import com.memento.speech.audio.AudioRecorder
import com.memento.speech.audio.AudioRecorderError
import com.memento.speech.audio.AudioRecorderException
import com.memento.speech.audio.AudioRecorderState
import com.memento.speech.audio.android
import com.memento.speech.engine.AsrEngine
import com.memento.speech.engine.AsrEngineConfig
import com.memento.speech.engine.AsrEngineError
import com.memento.speech.engine.AsrEngineException
import com.memento.speech.engine.AsrEngineState
import com.memento.speech.inference.ModelUnavailableException
import com.memento.speech.model.SenseVoiceAndroidRuntime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RecordingPhase {
    Idle,
    Preparing,
    Recording,
    Finishing,
    Saved,
    Error,
}

enum class RecordingFailure {
    ModelUnavailable,
    PermissionDenied,
    SaveFailed,
    Processing,
}

data class RecordingUiState(
    val phase: RecordingPhase = RecordingPhase.Idle,
    val elapsedMs: Long = 0L,
    val confirmedText: String = "",
    val partialText: String = "",
    val waveform: List<Float> = List(RECORDING_WAVEFORM_BARS) { 0f },
    val failure: RecordingFailure? = null,
    val errorDetail: String? = null,
    val savedNoteId: Long? = null,
    val canRetrySave: Boolean = false,
) {
    val displayText: String get() = (confirmedText + partialText).trim()
}

const val RECORDING_WAVEFORM_BARS = 36
private const val SAMPLE_RATE = 16_000
private const val AUTO_SAVE_INTERVAL_MS = 1_500L

/**
 * Drives one real recording session: AudioRecord (16 kHz PCM16, 20 ms chunks) -> a lossless
 * unbounded queue -> sequential SenseVoice window inference -> confirmed/partial text. The
 * per-chunk callback from AudioRecorder feeds the queue so audio is not dropped while a window
 * is being inferred; stopping closes the queue, drains all buffered chunks, finalizes the engine
 * and persists the confirmed text through [NoteAutoSaver] (one note per session).
 *
 * The ViewModel never fabricates text: the only transcript source is the local SenseVoice engine.
 * The waveform is driven by real chunk RMS values from AudioRecord.
 */
class RecordingViewModel(
    application: Application,
    repository: NoteRepository,
    private val preferences: RecognitionPreferences,
    /**
     * Production defaults create the real bundled SenseVoice engine and real AudioRecord.
     * Android instrumentation tests inject providers to feed recorded WAV fixtures through the
     * same ViewModel/auto-save/engine code path (no fake transcription logic lives here).
     */
    private val engineFactory: suspend (Context, AsrEngineConfig) -> Result<AsrEngine> =
        { context, config -> SenseVoiceAndroidRuntime.createEngine(context, config) },
    private val recorderFactory: (Context, (AudioChunk) -> Unit) -> AudioRecorder =
        { context, onChunk -> AudioRecorder.android(context, AudioConfig.Default, onChunk) },
) : AndroidViewModel(application) {
    private val autoSaver = NoteAutoSaver(repository)
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(RecordingUiState())
    val uiState: StateFlow<RecordingUiState> = _uiState.asStateFlow()

    private var setupJob: Job? = null
    private var processorJob: Job? = null
    private var autosaveJob: Job? = null
    private var recorderStateJob: Job? = null
    private var stopJob: Job? = null
    private var engine: AsrEngine? = null
    private var recorder: AudioRecorder? = null
    private var audioQueue: Channel<AudioChunk>? = null

    @Volatile
    private var recordedSamples = 0L
    private var recordingLanguage: RecognitionLanguage = RecognitionLanguage.AUTO

    /** Starts a fresh session. Only valid from Idle; the UI calls this after permission is granted. */
    fun startRecording() {
        if (_uiState.value.phase != RecordingPhase.Idle) return
        _uiState.value = RecordingUiState(phase = RecordingPhase.Preparing)
        setupJob = viewModelScope.launch { prepareAndStart() }
    }

    /** Ends the active session, drains audio, finalizes ASR and auto-saves the note. */
    fun stopRecording() = requestStop()

    /**
     * Starts the single stop path. [interruptionFailure] is non-null when AudioRecord or the
     * engine failed mid-session: confirmed text is still saved, but an empty interrupted session
     * is reported as an error instead of creating an empty note.
     */
    private fun requestStop(
        interruptionFailure: RecordingFailure? = null,
        interruptionDetail: String? = null,
    ) {
        if (_uiState.value.phase != RecordingPhase.Recording) return
        if (stopJob?.isActive == true) return
        stopJob = viewModelScope.launch {
            performStop(interruptionFailure, interruptionDetail)
        }
    }

    /** Retries only the final database write after a save failure; text is preserved in UI state. */
    fun retrySave() {
        val snapshot = _uiState.value
        if (snapshot.phase != RecordingPhase.Error || !snapshot.canRetrySave) return
        if (stopJob?.isActive == true) return
        stopJob = viewModelScope.launch {
            _uiState.update {
                it.copy(phase = RecordingPhase.Finishing, failure = null, errorDetail = null)
            }
            val result = autoSaver.finish(
                content = snapshot.confirmedText,
                durationMs = snapshot.elapsedMs,
                language = recordingLanguage.storageValue,
            )
            result.fold(
                onSuccess = { id ->
                    _uiState.update {
                        it.copy(
                            phase = RecordingPhase.Saved,
                            savedNoteId = id,
                            failure = null,
                            errorDetail = null,
                            canRetrySave = false,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            phase = RecordingPhase.Error,
                            failure = RecordingFailure.SaveFailed,
                            errorDetail = error.message,
                            canRetrySave = true,
                        )
                    }
                },
            )
        }
    }

    private suspend fun prepareAndStart() {
        val app = getApplication<Application>()
        try {
            recordingLanguage = preferences.getLanguage()
            val newEngine = engineFactory(
                app,
                AsrEngineConfig(languageId = recordingLanguage.engineId),
            ).getOrElse { error -> throw error }
            engine = newEngine
            newEngine.initialize().getOrElse { error -> throw error }

            autoSaver.startNewSession()
            newEngine.startSession().getOrElse { error -> throw error }

            recordedSamples = 0L
            val queue = Channel<AudioChunk>(Channel.UNLIMITED)
            audioQueue = queue
            processorJob = viewModelScope.launch(Dispatchers.Default) {
                processAudio(queue, newEngine)
            }

            val newRecorder = recorderFactory(app) { chunk -> onAudioChunk(chunk, queue) }
            recorder = newRecorder
            recorderStateJob = viewModelScope.launch {
                newRecorder.state.collect { recorderState -> handleRecorderState(recorderState) }
            }
            newRecorder.start().getOrElse { error -> throw error }

            _uiState.update { it.copy(phase = RecordingPhase.Recording) }
            autosaveJob = viewModelScope.launch { autosaveLoop() }
            // AudioRecord can fail between start() returning and this phase update; the collector
            // may have observed that Error while still Preparing, so re-check the current state.
            handleRecorderState(newRecorder.state.value)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            cleanupSession(closeEngine = true)
            _uiState.update {
                it.copy(
                    phase = RecordingPhase.Error,
                    failure = classify(error),
                    errorDetail = error.message,
                    canRetrySave = false,
                )
            }
        }
    }

    /** Handles AudioRecord failure after capture has started; confirmed text is still finalized. */
    private fun handleRecorderState(recorderState: AudioRecorderState) {
        if (recorderState !is AudioRecorderState.Error) return
        if (_uiState.value.phase != RecordingPhase.Recording) return
        val failure = if (recorderState.error == AudioRecorderError.PERMISSION_DENIED) {
            RecordingFailure.PermissionDenied
        } else {
            RecordingFailure.Processing
        }
        val detail = recorderState.message ?: recorderState.error.name
        _uiState.update { it.copy(failure = failure, errorDetail = detail) }
        requestStop(failure, detail)
    }

    /**
     * Periodically saves confirmed text while recording so an app crash/process death does not
     * lose the whole session. NoteAutoSaver keeps all saves on the same note id; finish() later
     * updates that draft. A blank confirmed prefix is skipped.
     */
    private suspend fun autosaveLoop() {
        while (true) {
            delay(AUTO_SAVE_INTERVAL_MS)
            if (_uiState.value.phase != RecordingPhase.Recording) return
            val snapshot = _uiState.value
            if (snapshot.confirmedText.isBlank()) continue
            val durationMs = recordedSamples * 1_000L / SAMPLE_RATE
            val result = autoSaver.saveProgress(
                content = snapshot.confirmedText,
                durationMs = durationMs,
                language = recordingLanguage.storageValue,
            )
            result.onFailure { error ->
                _uiState.update { current ->
                    if (current.phase == RecordingPhase.Recording) {
                        current.copy(
                            failure = RecordingFailure.SaveFailed,
                            errorDetail = error.message,
                        )
                    } else {
                        current
                    }
                }
            }.onSuccess {
                _uiState.update { current ->
                    if (current.failure == RecordingFailure.SaveFailed) {
                        current.copy(failure = null, errorDetail = null)
                    } else {
                        current
                    }
                }
            }
        }
    }

    private suspend fun processAudio(queue: Channel<AudioChunk>, activeEngine: AsrEngine) {
        try {
            for (chunk in queue) {
                val result = activeEngine.acceptAudio(chunk.samples)
                val engineError = activeEngine.state.value as? AsrEngineState.Error
                _uiState.update { current ->
                    current.copy(
                        confirmedText = result.confirmedText,
                        partialText = result.partialText,
                        failure = if (engineError != null) RecordingFailure.Processing else current.failure,
                        errorDetail = engineError?.message ?: current.errorDetail,
                    )
                }
                if (engineError != null) {
                    requestStop(
                        interruptionFailure = RecordingFailure.Processing,
                        interruptionDetail = engineError.message ?: engineError.code.name,
                    )
                    break
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val failure = classify(error)
            _uiState.update {
                it.copy(
                    failure = failure,
                    errorDetail = error.message,
                )
            }
            requestStop(failure, error.message)
        }
    }

    private fun onAudioChunk(chunk: AudioChunk, queue: Channel<AudioChunk>) {
        queue.trySend(chunk)
        recordedSamples += chunk.samples.size
        val level = ((chunk.rmsDb + 70f) / 60f).coerceIn(0f, 1f)
        _uiState.update { current ->
            if (current.phase == RecordingPhase.Preparing || current.phase == RecordingPhase.Recording) {
                current.copy(
                    elapsedMs = recordedSamples * 1_000L / SAMPLE_RATE,
                    waveform = current.waveform.drop(1) + level,
                )
            } else {
                current
            }
        }
    }

    private suspend fun performStop(
        interruptionFailure: RecordingFailure? = null,
        interruptionDetail: String? = null,
    ) {
        if (_uiState.value.phase != RecordingPhase.Recording) return
        _uiState.update { it.copy(phase = RecordingPhase.Finishing) }
        try {
            val activeRecorder = recorder
            activeRecorder?.stop()
            audioQueue?.close()
            processorJob?.join()
            // Let an in-flight periodic save finish (the loop exits after seeing Finishing), then
            // finalize the same draft through NoteAutoSaver's mutex.
            autosaveJob?.join()
            autosaveJob = null

            val activeEngine = engine ?: throw IllegalStateException("ASR engine is not available")
            val finalResult = activeEngine.finishSession()
            val durationMs = recordedSamples * 1_000L / SAMPLE_RATE
            val finalText = finalResult.text
            _uiState.update {
                it.copy(
                    elapsedMs = durationMs,
                    confirmedText = finalResult.confirmedText,
                    partialText = finalResult.partialText,
                )
            }
            if (interruptionFailure != null && finalText.isBlank()) {
                // Nothing was confirmed before the interruption; do not fabricate an empty note.
                _uiState.update {
                    it.copy(
                        phase = RecordingPhase.Error,
                        failure = interruptionFailure,
                        errorDetail = interruptionDetail ?: it.errorDetail,
                        canRetrySave = false,
                    )
                }
                return
            }
            val saved = autoSaver.finish(
                content = finalText,
                durationMs = durationMs,
                language = recordingLanguage.storageValue,
            )
            saved.fold(
                onSuccess = { id ->
                    _uiState.update {
                        it.copy(
                            phase = RecordingPhase.Saved,
                            savedNoteId = id,
                            confirmedText = finalText,
                            partialText = "",
                            elapsedMs = durationMs,
                            failure = null,
                            errorDetail = null,
                            canRetrySave = false,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            phase = RecordingPhase.Error,
                            failure = RecordingFailure.SaveFailed,
                            errorDetail = error.message,
                            confirmedText = finalText,
                            partialText = "",
                            canRetrySave = true,
                        )
                    }
                },
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            _uiState.update {
                it.copy(
                    phase = RecordingPhase.Error,
                    failure = classify(error),
                    errorDetail = error.message,
                    canRetrySave = false,
                )
            }
        } finally {
            releaseRecorderAndQueue()
        }
    }

    private suspend fun releaseRecorderAndQueue() {
        val activeRecorder = recorder
        recorder = null
        val queue = audioQueue
        audioQueue = null
        val processor = processorJob
        processorJob = null
        val autosave = autosaveJob
        autosaveJob = null
        val recorderObserver = recorderStateJob
        recorderStateJob = null
        queue?.close()
        processor?.cancel()
        autosave?.cancel()
        recorderObserver?.cancel()
        runCatching { activeRecorder?.release() }
    }

    private suspend fun cleanupSession(closeEngine: Boolean) {
        releaseRecorderAndQueue()
        if (closeEngine) {
            val activeEngine = engine
            engine = null
            runCatching { activeEngine?.close() }
        }
    }

    private fun classify(error: Throwable): RecordingFailure {
        val chain = generateSequence(error) { it.cause }.toList()
        if (chain.any { it is ModelUnavailableException } ||
            chain.any { it is AsrEngineException && it.code == AsrEngineError.MODEL_UNAVAILABLE }
        ) {
            return RecordingFailure.ModelUnavailable
        }
        if (chain.any { it is AudioRecorderException && it.error == AudioRecorderError.PERMISSION_DENIED } ||
            chain.any { it is SecurityException }
        ) {
            return RecordingFailure.PermissionDenied
        }
        return RecordingFailure.Processing
    }

    override fun onCleared() {
        setupJob?.cancel()
        processorJob?.cancel()
        autosaveJob?.cancel()
        recorderStateJob?.cancel()
        stopJob?.cancel()
        audioQueue?.close()
        val activeRecorder = recorder
        val activeEngine = engine
        audioQueue = null
        recorder = null
        engine = null
        setupJob = null
        processorJob = null
        autosaveJob = null
        recorderStateJob = null
        stopJob = null
        cleanupScope.launch {
            runCatching { activeRecorder?.release() }
            runCatching { activeEngine?.close() }
        }
        super.onCleared()
    }
}
