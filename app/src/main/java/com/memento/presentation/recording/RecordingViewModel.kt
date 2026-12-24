package com.memento.presentation.recording

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.memento.data.preferences.RecognitionLanguage
import com.memento.data.preferences.RecognitionPreferences
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.RecoverRecordings
import com.memento.speech.audio.RecordingDraft
import com.memento.domain.usecase.NoteAutoSaver
import com.memento.speech.audio.AudioChunk
import com.memento.speech.audio.AudioConfig
import com.memento.speech.audio.AudioRecorder
import com.memento.speech.audio.AudioRecorderError
import com.memento.speech.audio.AudioRecorderException
import com.memento.speech.audio.AudioRecorderState
import com.memento.speech.audio.PcmWavWriter
import com.memento.speech.audio.android
import com.memento.speech.engine.AsrEngine
import com.memento.speech.engine.AsrEngineConfig
import com.memento.speech.engine.AsrEngineError
import com.memento.speech.engine.AsrEngineException
import com.memento.speech.engine.AsrEngineState
import com.memento.speech.engine.RecognitionResult
import com.memento.speech.inference.ModelUnavailableException
import com.memento.speech.model.SenseVoiceAndroidRuntime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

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
    val preparingTranscript: Boolean = false,
    val interrupted: Boolean = false,
    val paused: Boolean = false,
    val changingCapture: Boolean = false,
    val speechDetected: Boolean = false,
    val canRetrySave: Boolean = false,
    val audioWarning: String? = null,
) {
    val displayText: String get() = (confirmedText + partialText).trim()
}

const val RECORDING_WAVEFORM_BARS = 36
private const val SAMPLE_RATE = 16_000
private const val AUTO_SAVE_INTERVAL_MS = 1_500L

/**
 * Start capture while the model loads. The queue holds up to 30 seconds at 20 ms/chunk.
 * On overload, stop explicitly and drain the buffered audio instead of silently dropping chunks.
 * The ViewModel never fabricates text: the only transcript source is the local SenseVoice engine.
 * The waveform is driven by real chunk RMS values from AudioRecord.
 */
class RecordingViewModel(
    application: Application,
    private val repository: NoteRepository,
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
    /** App-private directory for opt-in original-audio WAV files (same directory the repository owns). */
    private val audioDirectory: File = File(application.filesDir, AUDIO_DIRECTORY_NAME),
) : AndroidViewModel(application) {
    // A restored navigation entry must not silently open a new microphone after process death.
    internal val sessionKey = java.util.UUID.randomUUID().toString()
    private val autoSaver = NoteAutoSaver(repository)
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(RecordingUiState())
    val uiState: StateFlow<RecordingUiState> = _uiState.asStateFlow()

    private var setupJob: Job? = null
    private var processorJob: Job? = null
    private var autosaveJob: Job? = null
    private var recorderStateJob: Job? = null
    private var stopJob: Job? = null
    private var pauseJob: Job? = null
    // Owned by the audio processor until performStop joins it.
    private var completedSegments = ""
    private var segmentOpen = false
    private val saveRequests = Channel<Unit>(Channel.CONFLATED)
    private var engine: AsrEngine? = null
    private var recorder: AudioRecorder? = null
    private var audioQueue: Channel<AudioChunk?>? = null

    private var draft: RecordingDraft? = null
    @Volatile private var overflowed = false
    @Volatile private var audioWriter: PcmWavWriter? = null
    private var recordingAudioPath: String? = null

    @Volatile
    private var recordedSamples = 0L
    private var recordingLanguage: RecognitionLanguage = RecognitionLanguage.AUTO

    /** Starts a fresh session. Only valid from Idle; the UI calls this after permission is granted. */
    fun startRecording() {
        if (_uiState.value.phase != RecordingPhase.Idle) return
        _uiState.value = RecordingUiState(phase = RecordingPhase.Preparing)
        setupJob = viewModelScope.launch { prepareAndStart() }
    }

    /** Stop AudioRecord itself. A null queue item closes the current ASR window after its tail. */
    fun togglePause() {
        viewModelScope.launch {
            val before = uiState.value
            if (before.phase != RecordingPhase.Recording || before.changingCapture) return@launch
            val source = recorder ?: return@launch
            pauseJob = coroutineContext[Job]
            _uiState.update { it.copy(changingCapture = true) }
            try {
                if (before.paused) {
                    source.start().getOrThrow()
                } else {
                    source.stop()
                    if (audioQueue?.trySend(null)?.isSuccess != true) {
                        requestStop(RecordingFailure.Processing)
                        return@launch
                    }
                }
                _uiState.update {
                    it.copy(paused = !before.paused, speechDetected = false,
                        waveform = List(RECORDING_WAVEFORM_BARS) { 0f })
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                requestStop(classify(error), error.message)
            } finally {
                _uiState.update { it.copy(changingCapture = false) }
            }
        }
    }

    private fun withCompleted(text: String): String = when {
        completedSegments.isEmpty() -> text
        text.isBlank() -> completedSegments
        else -> completedSegments + "\n" + text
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
        // Recorder and recognizer callbacks can request a stop concurrently. Serialize on Main.
        viewModelScope.launch {
            if (_uiState.value.phase != RecordingPhase.Recording || stopJob?.isActive == true) return@launch
            stopJob = coroutineContext[Job]
            performStop(interruptionFailure, interruptionDetail)
        }
    }

    /** Retries only the final database write after a save failure; text is preserved in UI state. */
    fun retrySave() {
        val snapshot = _uiState.value
        if (snapshot.phase != RecordingPhase.Error || !snapshot.canRetrySave) return
        val previousStop = stopJob
        _uiState.update {
            it.copy(phase = RecordingPhase.Finishing, failure = null, errorDetail = null)
        }
        stopJob = viewModelScope.launch {
            // The stop coroutine may still be finishing its cleanup (releasing AudioRecord)
            // when the user taps retry; wait for it so the WAV cleanup decision is settled.
            previousStop?.join()
            val result = autoSaver.finish(
                content = snapshot.confirmedText,
                durationMs = snapshot.elapsedMs,
                language = recordingLanguage.storageValue,
                audioPath = recordingAudioPath,
                titleOverride = recoveredTitle(snapshot.confirmedText),
            )
            if (result.isSuccess) completeDraft()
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
            autoSaver.startNewSession()
            val queue = Channel<AudioChunk?>(30_000 / AudioConfig.Default.chunkDurationMs)
            audioQueue = queue
            // Production factory dispatches file I/O to IO. An immediately unavailable model
            // can still fail before requesting the microphone.
            val preparing = viewModelScope.async(start = CoroutineStart.UNDISPATCHED) {
                try {
                    val config = AsrEngineConfig(
                        languageId = recordingLanguage.engineId,
                        earlyFirstWindowMs = AsrEngineConfig.SPEECH_PREVIEW_MS,
                        alignPreview = true,
                    )
                    val created = engineFactory(app, config).getOrThrow()
                    engine = created
                    created.initialize().getOrThrow()
                    created.startSession().getOrThrow()
                    Result.success(created)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Throwable) {
                    Result.failure(failure)
                }
            }
            processorJob = preparing
            if (preparing.isCompleted) preparing.await().getOrThrow()
            if (preferences.getSaveAudio()) withContext(Dispatchers.IO) { openAudioWriter() }
            val newRecorder = recorderFactory(app) { chunk -> onAudioChunk(chunk, queue) }
            recorder = newRecorder
            recorderStateJob = viewModelScope.launch {
                newRecorder.state.collect { recorderState -> handleRecorderState(recorderState) }
            }
            newRecorder.start().getOrElse { error -> throw error }

            _uiState.update { it.copy(phase = RecordingPhase.Recording, preparingTranscript = true) }
            processorJob = viewModelScope.launch(Dispatchers.Default) {
                val ready = preparing.await()
                ready.onSuccess { active ->
                    segmentOpen = true
                    _uiState.update { it.copy(preparingTranscript = false) }
                    processAudio(queue, active)
                }.onFailure { error ->
                    val failure = classify(error)
                    _uiState.update { it.copy(failure = failure, errorDetail = error.message) }
                    requestStop(failure, error.message)
                }
            }
            autosaveJob = viewModelScope.launch { autosaveLoop() }
            // AudioRecord can fail between start() returning and this phase update; the collector
            // may have observed that Error while still Preparing, so re-check the current state.
            handleRecorderState(newRecorder.state.value)
            if (overflowed) requestStop(RecordingFailure.Processing)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            cleanupSession()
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
        var savedSamples = -1L
        var savedText = ""
        while (true) {
            // Pause requests an immediate checkpoint. Closing wakes the timer without
            // cancelling a Room insert that already owns this draft.
            withTimeoutOrNull(AUTO_SAVE_INTERVAL_MS) { saveRequests.receiveCatching() }
            val snapshot = _uiState.value
            if (snapshot.phase != RecordingPhase.Recording) return
            val samples = recordedSamples
            if (samples == savedSamples && snapshot.confirmedText == savedText) continue
            audioWriter?.let { writer -> withContext(Dispatchers.IO) { writer.flushHeader() } }
            if (snapshot.confirmedText.isBlank()) {
                savedSamples = samples
                continue
            }
            val result = autoSaver.saveProgress(
                content = snapshot.confirmedText,
                durationMs = samples * 1_000L / SAMPLE_RATE,
                language = recordingLanguage.storageValue,
                audioPath = liveAudioPath(),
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
                savedSamples = samples
                savedText = snapshot.confirmedText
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

    // Only the audio consumer and, after it joins, performStop can finalize a segment.
    // Even a failed finish can leave the previous result in the engine.
    private suspend fun finishSegment(activeEngine: AsrEngine) {
        if (!segmentOpen) return
        segmentOpen = false
        val result = activeEngine.finishSession()
        val error = activeEngine.state.value as? AsrEngineState.Error
        val text = if (error == null) result.text else result.confirmedText
        completedSegments = if (text.isBlank()) uiState.value.confirmedText else withCompleted(text)
        _uiState.update {
            it.copy(confirmedText = completedSegments, partialText = "", speechDetected = false)
        }
        if (error != null) throw AsrEngineException(error.code, error.message ?: error.code.name)
    }

    private suspend fun processAudio(queue: Channel<AudioChunk?>, activeEngine: AsrEngine) {
        try {
            var lastResult: RecognitionResult? = null
            var lastSpeech = false
            for (chunk in queue) {
                if (chunk == null) {
                    finishSegment(activeEngine)
                    saveRequests.trySend(Unit)
                    lastResult = null
                    continue
                }
                if (!segmentOpen) {
                    activeEngine.startSession().getOrThrow()
                    segmentOpen = true
                }
                val result = activeEngine.acceptAudio(chunk.samples)
                val engineError = activeEngine.state.value as? AsrEngineState.Error
                val detected = activeEngine.performance.value.speechDetected
                // ASR usually returns the same object for 50 ticks. Don't copy long text per PCM chunk.
                if (engineError == null && lastResult === result && lastSpeech == detected) continue
                lastResult = result
                lastSpeech = detected
                val preview = result.previewSuffix
                _uiState.update { current ->
                    current.copy(
                        confirmedText = withCompleted(result.confirmedText),
                        partialText = if (completedSegments.isNotEmpty() && result.confirmedText.isEmpty() &&
                            preview.isNotEmpty()
                        ) "\n" + preview else preview,
                        speechDetected = !current.paused && detected,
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

    private fun onAudioChunk(chunk: AudioChunk, queue: Channel<AudioChunk?>) {
        if (!overflowed && queue.trySend(chunk).isFailure) {
            overflowed = true
            requestStop(RecordingFailure.Processing)
        }
        val writer = audioWriter
        if (writer != null) {
            writer.write(chunk.samples)
            if (writer.failure != null && uiState.value.audioWarning == null) {
                val message = writer.failure?.message ?: "audio write failed"
                _uiState.update { it.copy(audioWarning = message) }
            }
        }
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
        saveRequests.close()
        try {
            pauseJob?.join()
            val activeRecorder = recorder
            activeRecorder?.stop()
            audioQueue?.close()
            processorJob?.join()
            // Let an in-flight periodic save finish (the loop exits after seeing Finishing), then
            // finalize the same draft through NoteAutoSaver's mutex.
            autosaveJob?.join()
            autosaveJob = null

            try {
                engine?.let { finishSegment(it) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(failure = classify(error), errorDetail = error.message) }
            }
            val failure = interruptionFailure ?: _uiState.value.failure?.takeUnless { it == RecordingFailure.SaveFailed }
                ?: if (overflowed || engine?.state?.value is AsrEngineState.Error) RecordingFailure.Processing else null
            val durationMs = recordedSamples * 1_000L / SAMPLE_RATE
            val finalText = _uiState.value.confirmedText
            _uiState.update {
                it.copy(
                    elapsedMs = durationMs,
                    confirmedText = finalText,
                    partialText = "",
                    interrupted = failure != null,
                )
            }
            val finalizedAudioPath = withContext(Dispatchers.IO) { finalizeAudio() }
            if (failure != null && finalText.isBlank() && finalizedAudioPath == null) {
                _uiState.update {
                    it.copy(
                        phase = RecordingPhase.Error,
                        failure = failure,
                        errorDetail = interruptionDetail ?: it.errorDetail,
                        canRetrySave = false,
                    )
                }
                return
            }
            recordingAudioPath = finalizedAudioPath
            val saved = autoSaver.finish(
                content = finalText,
                durationMs = durationMs,
                language = recordingLanguage.storageValue,
                audioPath = finalizedAudioPath,
                titleOverride = recoveredTitle(finalText),
            )
            if (saved.isSuccess) completeDraft()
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
            withContext(NonCancellable) {
                releaseRecorderAndQueue()
                if (!_uiState.value.canRetrySave) preservePendingAudio()
                // A retry only needs the text and finalized path, not the inference model.
                releaseEngine()
            }
        }
    }

    private fun recoveredTitle(text: String): String? =
        if (uiState.value.interrupted && text.isBlank()) RecoverRecordings.RECOVERED_TITLE else null

    private fun openAudioWriter() {
        try {
            val pending = RecordingDraft.begin(audioDirectory, recordingLanguage.storageValue)
            draft = pending
            val writer = PcmWavWriter(pending.file)
            writer.open()
            audioWriter = writer
            recordingAudioPath = writer.path
        } catch (error: Exception) {
            draft?.complete()
            draft = null
            _uiState.update { it.copy(audioWarning = error.message ?: "cannot create audio file") }
        }
    }

    /** The in-progress WAV path, once it has at least one flushed header (non-empty draft). */
    private fun liveAudioPath(): String? {
        val writer = audioWriter ?: return null
        return if (writer.failure == null && writer.dataBytesWritten > 0L) recordingAudioPath else null
    }

    /** Closes/patches the WAV before DB save; deletes it when no audio was captured. */
    private fun finalizeAudio(): String? {
        val writer = audioWriter ?: return recordingAudioPath
        audioWriter = null
        if (writer.finish()) return writer.path
        if (writer.file.length() > PcmWavWriter.HEADER_BYTES) {
            return runCatching { writer.repairDurationMs(); writer.path }.getOrNull()
        }
        return null
    }

    private suspend fun completeDraft() = withContext(Dispatchers.IO) {
        val pending = draft ?: return@withContext
        if (recordingAudioPath != null || pending.file.length() <= PcmWavWriter.HEADER_BYTES) {
            pending.complete()
        } else {
            pending.release()
        }
        draft = null
    }

    private suspend fun preservePendingAudio() = withContext(Dispatchers.IO) {
        audioWriter?.finish()
        audioWriter = null
        draft?.release()
        draft = null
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
        processor?.join()
        autosave?.cancel()
        autosave?.join()
        recorderObserver?.cancel()
        runCatching { activeRecorder?.release() }
    }

    private suspend fun cleanupSession() = withContext(NonCancellable) {
        releaseRecorderAndQueue()
        preservePendingAudio()
        releaseEngine()
    }

    private suspend fun releaseEngine() {
        val activeEngine = engine
        engine = null
        runCatching { activeEngine?.close() }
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
        cleanupScope.launch {
            setupJob?.join()
            pauseJob?.join()
            stopJob?.join()
            runCatching { recorder?.release() }
            processorJob?.join()
            autosaveJob?.join()
            preservePendingAudio()
            releaseEngine()
        }
        super.onCleared()
    }

    private companion object {
        const val AUDIO_DIRECTORY_NAME = "audio"
    }
}
