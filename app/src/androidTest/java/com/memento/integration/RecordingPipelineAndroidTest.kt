package com.memento.integration

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.memento.data.database.AppDatabase
import com.memento.data.preferences.RecognitionLanguage
import com.memento.data.preferences.RecognitionPreferences
import com.memento.data.repository.NoteRepositoryImpl
import com.memento.domain.model.Note
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.ObserveHistoryUseCase
import com.memento.domain.usecase.ObserveRecentNotesUseCase
import com.memento.domain.usecase.SearchNotesUseCase
import com.memento.presentation.recording.RecordingFailure
import com.memento.presentation.recording.RecordingPhase
import com.memento.presentation.recording.RecordingUiState
import com.memento.presentation.recording.RecordingViewModel
import com.memento.speech.audio.AudioChunk
import com.memento.speech.audio.AudioConfig
import com.memento.speech.audio.AudioInput
import com.memento.speech.audio.AudioInputFactory
import com.memento.speech.audio.AudioRecorder
import com.memento.speech.audio.android
import com.memento.speech.engine.AsrEngine
import com.memento.speech.engine.AsrEngineConfig
import com.memento.speech.engine.AsrEngineError
import com.memento.speech.engine.AsrEngineState
import com.memento.speech.engine.AsrPerformanceStats
import com.memento.speech.engine.RecognitionResult
import com.memento.speech.inference.ModelUnavailableException
import com.memento.speech.model.SenseVoiceAndroidRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Phase 6 integration tests for the real recording pipeline:
 *
 *   RecordingViewModel (production logic)
 *   -> AudioRecorder (production lifecycle/chunking/RMS; test AudioInput feeds recorded PCM16)
 *   -> SenseVoice local model (real LiteRT engine, no fake transcription)
 *   -> NoteAutoSaver -> Room NoteRepository
 *   -> recent/history/search use cases.
 *
 * The only test seam is the AudioInput/WAV adapter standing in for AudioRecord. This isolates the
 * UI/wiring while still exercising the exact production ViewModel, engine, chunk callback,
 * auto-save and Room code. Real Android AudioRecord is covered separately by
 * AudioRecorderAndroidTest and the manual on-device recording smoke.
 */
@RunWith(AndroidJUnit4::class)
class RecordingPipelineAndroidTest {
    private val tag = "Phase6Pipeline"
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext
    private val testContext = instrumentation.context
    private val targetApplication = targetContext.applicationContext as Application

    private lateinit var database: AppDatabase
    private lateinit var repository: NoteRepository
    private lateinit var preferences: RecognitionPreferences
    private val stores = mutableListOf<ViewModelStore>()

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(targetContext, AppDatabase::class.java).build()
        repository = NoteRepositoryImpl(database.noteDao())
        preferences = RecognitionPreferences(targetContext).apply {
            setLanguage(RecognitionLanguage.AUTO)
        }
    }

    @After
    fun tearDown() {
        stores.forEach { it.clear() }
        stores.clear()
        database.close()
    }

    @Test
    fun recordedChineseClip_runsThroughViewModelEngineAutoSaveAndRoomFlows() = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run phase1/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val audio = readWav("phase3/cosyvoice_zh.wav")
        val expected = expectations().getJSONObject("cosyvoice_zh").getString("reference")
        val durationMs = audio.size * 1_000L / SAMPLE_RATE

        val vm = createViewModel(fixtureRecorderFactory(audio))
        vm.startRecording()
        val recording = awaitPhase(vm, 300_000, RecordingPhase.Recording, RecordingPhase.Error)
        assertEquals("recording failed: ${recording.failure} ${recording.errorDetail}", RecordingPhase.Recording, recording.phase)
        withTimeout(30_000) {
            vm.uiState.first { it.elapsedMs >= durationMs }
        }
        vm.stopRecording()
        val finished = awaitPhase(vm, 300_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals("finalize failed: ${finished.failure} ${finished.errorDetail}", RecordingPhase.Saved, finished.phase)
        val noteId = finished.savedNoteId
        assertNotNull(noteId)

        val note = repository.getNote(noteId!!)
        assertNotNull(note)
        note!!
        val normalizedReference = normalizeCjk(expected)
        val normalizedActual = normalizeCjk(note.content)
        val cer = characterErrorRate(normalizedReference, normalizedActual)
        Log.i(tag, "zh noteId=$noteId duration=${note.durationMs} cer=$cer title=${note.title} text=${note.content}")
        assertTrue("Chinese transcript is empty", normalizedActual.isNotEmpty())
        assertTrue("Chinese CER $cer too high; reference=$normalizedReference actual=$normalizedActual", cer <= MAX_CJK_CER)
        assertEquals("recorded duration should match the fixture", durationMs, note.durationMs)
        assertEquals("recording must create exactly one note (no duplicate draft)", 1, repository.observeNotes().first().size)
        assertEquals("auto", note.language)
        assertTrue("title should be generated", note.title.isNotBlank())

        // Verify the saved note flows into Home/History/Search exactly as the UI observes it.
        assertTrue(ObserveRecentNotesUseCase(repository)().first().any { it.id == noteId })
        assertTrue(ObserveHistoryUseCase(repository)().first().flatMap { it.notes }.any { it.id == noteId })
        val query = note.title.take(2)
        assertTrue("search by generated title ($query) did not return the note", SearchNotesUseCase(repository)(query).first().any { it.id == noteId })
    }

    @Test
    fun recordedEnglishClip_runsThroughProductionPipeline() = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run phase1/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val audio = readWav("phase6/fleurs_en_01.wav")
        val expected = expectations().getJSONObject("fleurs_en_01").getString("reference")
        val durationMs = audio.size * 1_000L / SAMPLE_RATE

        val vm = createViewModel(fixtureRecorderFactory(audio))
        vm.startRecording()
        val recording = awaitPhase(vm, 300_000, RecordingPhase.Recording, RecordingPhase.Error)
        assertEquals("recording failed: ${recording.failure} ${recording.errorDetail}", RecordingPhase.Recording, recording.phase)
        withTimeout(30_000) {
            vm.uiState.first { it.elapsedMs >= durationMs }
        }
        vm.stopRecording()
        val finished = awaitPhase(vm, 300_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals("finalize failed: ${finished.failure} ${finished.errorDetail}", RecordingPhase.Saved, finished.phase)
        val note = repository.getNote(finished.savedNoteId!!)!!
        val wer = wordErrorRate(englishWords(expected), englishWords(note.content))
        Log.i(tag, "en noteId=${note.id} duration=${note.durationMs} wer=$wer title=${note.title} text=${note.content}")
        assertTrue("English transcript is empty", englishWords(note.content).isNotEmpty())
        assertTrue("English WER $wer too high; reference=$expected actual=${note.content}", wer <= MAX_ENGLISH_WER)
        assertEquals("recording must create exactly one note (no duplicate draft)", 1, repository.observeNotes().first().size)
    }

    @Test
    fun audioReadFailure_recoversConfirmedTextIntoNoteInsteadOfLosingIt() = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run phase1/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        val audio = readWav("phase3/cosyvoice_zh.wav")
        val expected = expectations().getJSONObject("cosyvoice_zh").getString("reference")
        val vm = createViewModel(fixtureRecorderFactory(audio, failAfterEnd = true))

        vm.startRecording()
        // Capture fails after the fixture ends; the ViewModel must auto-finalize and save the
        // confirmed transcript without waiting for another user action.
        val finished = awaitPhase(vm, 300_000, RecordingPhase.Saved, RecordingPhase.Error)
        Log.i(tag, "read-failure recovery phase=${finished.phase} failure=${finished.failure} detail=${finished.errorDetail} text=${finished.confirmedText}")
        assertEquals(
            "read failure should still end in a saved note when text was confirmed: ${finished.failure} ${finished.errorDetail}",
            RecordingPhase.Saved,
            finished.phase,
        )
        val note = repository.getNote(finished.savedNoteId!!)
        assertNotNull(note)
        val cer = characterErrorRate(normalizeCjk(expected), normalizeCjk(note!!.content))
        assertTrue("recovered note should contain the confirmed transcript; CER=$cer text=${note.content}", cer <= MAX_CJK_CER)
        assertEquals(1, repository.observeNotes().first().size)
    }

    @Test
    fun engineFailure_midSession_finalizesConfirmedTextAndDoesNotLoseIt() = runBlocking {
        val engine = FailingEngine()
        val vm = createViewModel(
            recorderFactory = fixtureRecorderFactory(ShortArray(16_000)),
            engineFactory = { _, _ -> Result.success(engine) },
        )
        vm.startRecording()
        val finished = awaitPhase(vm, 60_000, RecordingPhase.Saved, RecordingPhase.Error)
        Log.i(tag, "engine-failure recovery phase=${finished.phase} failure=${finished.failure} text=${finished.confirmedText}")
        assertEquals(
            "engine failure should recover confirmed text: ${finished.failure} ${finished.errorDetail}",
            RecordingPhase.Saved,
            finished.phase,
        )
        val note = repository.getNote(finished.savedNoteId!!)
        assertNotNull(note)
        assertEquals("已确认的恢复文字", note!!.content)
        assertTrue("finishSession must be called to commit confirmed text", engine.finishCalls >= 1)
        assertEquals(1, repository.observeNotes().first().size)
    }

    @Test
    fun modelUnavailable_isReportedWithoutCreatingANote() = runBlocking {
        var recorderRequested = false
        val engineFactory: suspend (Context, AsrEngineConfig) -> Result<AsrEngine> = { _, _ ->
            Result.failure(ModelUnavailableException("model missing in integration test"))
        }
        val vm = createViewModel(
            recorderFactory = { _, _ ->
                recorderRequested = true
                throw AssertionError("recorder must not be created when the engine cannot be prepared")
            },
            engineFactory = engineFactory,
        )
        vm.startRecording()
        val failed = awaitPhase(vm, 20_000, RecordingPhase.Error, RecordingPhase.Saved)
        assertEquals(RecordingPhase.Error, failed.phase)
        assertEquals(RecordingFailure.ModelUnavailable, failed.failure)
        assertFalse(failed.canRetrySave)
        assertFalse(recorderRequested)
        assertEquals(0, repository.observeNotes().first().size)
    }

    @Test
    fun realAudioRecord_productionRecorderPathRecordsAndSavesNote(): Unit = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run phase1/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        instrumentation.uiAutomation.grantRuntimePermission(
            targetContext.packageName,
            Manifest.permission.RECORD_AUDIO,
        )
        val productionRecorderFactory: (Context, (AudioChunk) -> Unit) -> AudioRecorder = { context, onChunk ->
            AudioRecorder.android(context, AudioConfig.Default, onChunk)
        }
        val vm = createViewModel(productionRecorderFactory)
        vm.startRecording()
        val recording = awaitPhase(vm, 300_000, RecordingPhase.Recording, RecordingPhase.Error)
        assertEquals(
            "real AudioRecord path failed: ${recording.failure} ${recording.errorDetail}",
            RecordingPhase.Recording,
            recording.phase,
        )
        withTimeout(30_000) {
            vm.uiState.first { it.elapsedMs >= 3_000L }
        }
        vm.stopRecording()
        val finished = awaitPhase(vm, 300_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals(
            "real AudioRecord finalization failed: ${finished.failure} ${finished.errorDetail}",
            RecordingPhase.Saved,
            finished.phase,
        )
        val note = repository.getNote(finished.savedNoteId!!)
        assertNotNull(note)
        assertTrue("real recording duration should cover at least 3 seconds", note!!.durationMs >= 3_000L)
        assertEquals(1, repository.observeNotes().first().size)
        Log.i(tag, "real AudioRecord saved note=${note.id} duration=${note.durationMs} text=${note.content}")
    }

    @Test
    fun appDoesNotRequestInternetPermission_offlineByConstruction() {
        @Suppress("DEPRECATION")
        val packageInfo = targetContext.packageManager.getPackageInfo(
            targetContext.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val requested = packageInfo.requestedPermissions?.toSet().orEmpty()
        Log.i(tag, "requested permissions=$requested")
        assertFalse("Memento must not request INTERNET", Manifest.permission.INTERNET in requested)
        assertTrue("Memento needs RECORD_AUDIO", Manifest.permission.RECORD_AUDIO in requested)
    }

    private fun createViewModel(
        recorderFactory: (Context, (AudioChunk) -> Unit) -> AudioRecorder,
        engineFactory: (suspend (Context, AsrEngineConfig) -> Result<AsrEngine>)? = null,
    ): RecordingViewModel {
        val store = ViewModelStore()
        stores.add(store)
        val factory = viewModelFactory {
            initializer {
                if (engineFactory == null) {
                    RecordingViewModel(
                        application = targetApplication,
                        repository = repository,
                        preferences = preferences,
                        recorderFactory = recorderFactory,
                    )
                } else {
                    RecordingViewModel(
                        application = targetApplication,
                        repository = repository,
                        preferences = preferences,
                        engineFactory = engineFactory,
                        recorderFactory = recorderFactory,
                    )
                }
            }
        }
        return ViewModelProvider(store, factory)[RecordingViewModel::class.java]
    }

    private fun fixtureRecorderFactory(
        samples: ShortArray,
        failAfterEnd: Boolean = false,
    ): (Context, (AudioChunk) -> Unit) -> AudioRecorder = { _, onChunk ->
        AudioRecorder(
            factory = AudioInputFactory { FixtureAudioInput(samples, failAfterEnd) },
            config = AudioConfig.Default,
            dispatcher = Dispatchers.Default,
            onChunk = onChunk,
        )
    }

    private suspend fun awaitPhase(
        vm: RecordingViewModel,
        timeoutMs: Long,
        vararg phases: RecordingPhase,
    ): RecordingUiState = withTimeout(timeoutMs) {
        vm.uiState.first { it.phase in phases }
    }

    /** Test-only engine that reports a mid-session inference failure after confirming text. */
    private class FailingEngine : AsrEngine {
        private val mutableState = MutableStateFlow<AsrEngineState>(AsrEngineState.Uninitialized)
        override val state: StateFlow<AsrEngineState> = mutableState.asStateFlow()

        private val mutableResults = MutableStateFlow(RecognitionResult())
        override val results: StateFlow<RecognitionResult> = mutableResults.asStateFlow()

        private val mutablePerformance = MutableStateFlow(AsrPerformanceStats())
        override val performance: StateFlow<AsrPerformanceStats> = mutablePerformance.asStateFlow()

        var finishCalls: Int = 0
            private set

        override suspend fun initialize(): Result<Unit> {
            mutableState.value = AsrEngineState.Ready
            return Result.success(Unit)
        }

        override suspend fun startSession(): Result<Unit> {
            mutableState.value = AsrEngineState.Listening
            mutableResults.value = RecognitionResult()
            return Result.success(Unit)
        }

        override suspend fun acceptAudio(samples: FloatArray): RecognitionResult {
            val result = RecognitionResult(confirmedText = "已确认的恢复文字", partialText = "")
            mutableResults.value = result
            mutableState.value = AsrEngineState.Error(AsrEngineError.INFERENCE_FAILED, "simulated engine failure")
            return result
        }

        override suspend fun finishSession(): RecognitionResult {
            finishCalls++
            val result = RecognitionResult(
                confirmedText = mutableResults.value.confirmedText,
                partialText = "",
                isFinal = true,
            )
            mutableResults.value = result
            mutableState.value = AsrEngineState.Ready
            return result
        }

        override suspend fun close() {
            mutableState.value = AsrEngineState.Released
        }
    }

    /** Test-only PCM source: mirrors AudioRecord's 16 kHz PCM16 stream from a recorded WAV asset. */
    private class FixtureAudioInput(
        private val samples: ShortArray,
        private val failAfterEnd: Boolean,
    ) : AudioInput {
        private var readOffset = 0
        @Volatile
        private var released = false

        override fun start() = Unit

        override fun read(buffer: ShortArray, offset: Int, size: Int): Int {
            if (released) return -1
            val remaining = samples.size - readOffset
            if (remaining <= 0) {
                if (failAfterEnd) return -1
                Thread.sleep(2)
                return 0
            }
            val count = minOf(size, remaining)
            samples.copyInto(buffer, offset, readOffset, readOffset + count)
            readOffset += count
            return count
        }

        override fun stop() = Unit

        override fun release() {
            released = true
        }
    }

    private fun expectations(): JSONObject =
        JSONObject(testContext.assets.open("phase6/expectations.json").bufferedReader().use { it.readText() })

    /** Reads a 16 kHz mono PCM16 WAV asset and returns signed 16-bit samples. */
    private fun readWav(path: String): ShortArray {
        val bytes = testContext.assets.open(path).use { it.readBytes() }
        require(String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF") { "$path is not RIFF" }
        require(String(bytes, 8, 4, Charsets.US_ASCII) == "WAVE") { "$path is not WAVE" }
        var offset = 12
        var pcmOffset = -1
        var pcmLength = 0
        var audioFormat = 0
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = buffer.getInt(offset + 4)
            val chunkData = offset + 8
            when (chunkId) {
                "fmt " -> {
                    audioFormat = buffer.getShort(chunkData).toInt() and 0xffff
                    channels = buffer.getShort(chunkData + 2).toInt() and 0xffff
                    sampleRate = buffer.getInt(chunkData + 4)
                    bitsPerSample = buffer.getShort(chunkData + 14).toInt() and 0xffff
                }
                "data" -> {
                    pcmOffset = chunkData
                    pcmLength = chunkSize
                    break
                }
            }
            offset = chunkData + chunkSize + (chunkSize and 1)
        }
        require(audioFormat == 1 && channels == 1 && sampleRate == SAMPLE_RATE && bitsPerSample == 16) {
            "$path: unexpected WAV format fmt=$audioFormat ch=$channels rate=$sampleRate bits=$bitsPerSample"
        }
        require(pcmOffset >= 0 && pcmLength > 0) { "$path has no PCM data" }
        return ShortArray(pcmLength / 2) { index ->
            buffer.getShort(pcmOffset + index * 2)
        }
    }

    private fun normalizeCjk(text: String): String = text.filter { it.isLetterOrDigit() }.lowercase()

    private fun characterErrorRate(reference: String, hypothesis: String): Double {
        if (reference.isEmpty()) return if (hypothesis.isEmpty()) 0.0 else Double.POSITIVE_INFINITY
        var previous = IntArray(hypothesis.length + 1) { it }
        for (i in 1..reference.length) {
            val current = IntArray(hypothesis.length + 1)
            current[0] = i
            for (j in 1..hypothesis.length) {
                val substitution = previous[j - 1] + if (reference[i - 1] == hypothesis[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, substitution)
            }
            previous = current
        }
        return previous[hypothesis.length].toDouble() / reference.length
    }

    private fun englishWords(text: String): List<String> =
        text.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }

    private fun wordErrorRate(reference: List<String>, hypothesis: List<String>): Double {
        if (reference.isEmpty()) return if (hypothesis.isEmpty()) 0.0 else 1.0
        var previous = IntArray(hypothesis.size + 1) { it }
        for (i in 1..reference.size) {
            val current = IntArray(hypothesis.size + 1)
            current[0] = i
            for (j in 1..hypothesis.size) {
                val substitution = previous[j - 1] + if (reference[i - 1] == hypothesis[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, substitution)
            }
            previous = current
        }
        return previous[hypothesis.size].toDouble() / reference.size
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val MAX_CJK_CER = 0.20
        const val MAX_ENGLISH_WER = 0.30
    }
}
