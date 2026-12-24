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
import kotlinx.coroutines.CompletableDeferred
import com.memento.domain.usecase.RecoverRecordings
import com.memento.speech.audio.RecordingDraft
import com.memento.speech.audio.PcmWavWriter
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
    private lateinit var testAudioDirectory: java.io.File
    private val stores = mutableListOf<ViewModelStore>()

    @Before
    fun setUp() {
        testAudioDirectory = java.io.File(
            targetContext.cacheDir,
            "phase10-audio-${System.nanoTime()}",
        )
        database = Room.inMemoryDatabaseBuilder(targetContext, AppDatabase::class.java).build()
        repository = NoteRepositoryImpl(database.noteDao(), audioDirectory = testAudioDirectory)
        preferences = RecognitionPreferences(targetContext).apply {
            setLanguage(RecognitionLanguage.AUTO)
            setSaveAudio(false)
        }
    }

    @After
    fun tearDown() {
        stores.forEach { it.clear() }
        stores.clear()
        database.close()
        testAudioDirectory.deleteRecursively()
        preferences.setSaveAudio(false)
    }

    @Test
    fun silentChineseRecording_hasNoPhantomTextAndKeepsOriginalAudio() = runBlocking {
        assumeTrue(SenseVoiceAndroidRuntime.isModelBundled(targetContext))
        preferences.setLanguage(RecognitionLanguage.ZH)
        preferences.setSaveAudio(true)
        val pcm = ShortArray(16_000 * 5 + 6_400)
        val vm = createViewModel(fixtureRecorderFactory(pcm))
        vm.startRecording()
        val recording = awaitPhase(vm, 180_000, RecordingPhase.Recording, RecordingPhase.Error)
        assertEquals(RecordingPhase.Recording, recording.phase)
        withTimeout(30_000) { vm.uiState.first { it.elapsedMs >= 5_400L } }
        val stop = System.nanoTime()
        vm.stopRecording()
        val finished = awaitPhase(vm, 60_000, RecordingPhase.Saved, RecordingPhase.Error)
        Log.i(tag, "silent stop-to-save ms=${(System.nanoTime() - stop) / 1_000_000}")
        assertEquals(RecordingPhase.Saved, finished.phase)
        assertEquals("", finished.confirmedText)
        assertEquals("", finished.partialText)
        val note = repository.getNote(finished.savedNoteId!!)!!
        assertEquals("", note.content)
        assertEquals(5_400L, note.durationMs)
        assertEquals(44L + pcm.size * 2L, java.io.File(note.audioPath!!).length())
    }

    @Test
    fun recordedChineseClip_runsThroughViewModelEngineAutoSaveAndRoomFlows() = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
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
        assertEquals(false, note.manual)

        // Verify the saved note flows into Home/History/Search exactly as the UI observes it.
        assertTrue(ObserveRecentNotesUseCase(repository)().first().any { it.id == noteId })
        assertTrue(ObserveHistoryUseCase(repository)().first().flatMap { it.notes }.any { it.id == noteId })
        val query = note.content.take(2)
        assertTrue("search by content ($query) did not return the note", SearchNotesUseCase(repository)(query).first().any { it.id == noteId })
    }

    @Test
    fun recordedEnglishClip_runsThroughProductionPipeline() = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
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
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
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
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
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

    @Test
    fun saveAudioEnabled_writesPlayableWavAndDeletingNoteRemovesIt() = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        preferences.setSaveAudio(true)
        val audio = readWav("phase3/cosyvoice_zh.wav")
        val durationMs = audio.size * 1_000L / SAMPLE_RATE
        val vm = createViewModel(fixtureRecorderFactory(audio))
        vm.startRecording()
        val recording = awaitPhase(vm, 300_000, RecordingPhase.Recording, RecordingPhase.Error)
        assertEquals("recording failed: ${recording.failure} ${recording.errorDetail}", RecordingPhase.Recording, recording.phase)
        withTimeout(30_000) { vm.uiState.first { it.elapsedMs >= durationMs } }
        vm.stopRecording()
        val finished = awaitPhase(vm, 300_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals("finalize failed: ${finished.failure} ${finished.errorDetail}", RecordingPhase.Saved, finished.phase)
        val note = repository.getNote(finished.savedNoteId!!)!!
        val audioPath = note.audioPath
        assertNotNull("audio path must be persisted with the note when save-audio is on", audioPath)
        val file = java.io.File(audioPath!!)
        assertTrue("saved WAV must exist", file.isFile)
        assertTrue("WAV header present", file.length() >= 44 + durationMs * 32)
        assertTrue("WAV must live under app-private test dir", file.canonicalPath.startsWith(testAudioDirectory.canonicalPath))
        val bytes = file.readBytes()
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        Log.i(tag, "save-audio path=$audioPath bytes=${bytes.size} text=${note.content}")

        // Deleting the note removes the managed WAV; unrelated notes remain.
        assertTrue(repository.deleteNote(note.id))
        assertFalse("deleting the note must clean up its WAV", file.exists())
        assertEquals(0, repository.observeNotes().first().size)
    }

    @Test
    fun saveAudioDisabled_createsNoWavAndStoresNoAudioPath() = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        preferences.setSaveAudio(false)
        val audio = readWav("phase3/cosyvoice_zh.wav")
        val durationMs = audio.size * 1_000L / SAMPLE_RATE
        val vm = createViewModel(fixtureRecorderFactory(audio))
        vm.startRecording()
        val recording = awaitPhase(vm, 300_000, RecordingPhase.Recording, RecordingPhase.Error)
        assertEquals(RecordingPhase.Recording, recording.phase)
        withTimeout(30_000) { vm.uiState.first { it.elapsedMs >= durationMs } }
        vm.stopRecording()
        val finished = awaitPhase(vm, 300_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals(RecordingPhase.Saved, finished.phase)
        val note = repository.getNote(finished.savedNoteId!!)!!
        assertEquals(null, note.audioPath)
        assertTrue(testAudioDirectory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun saveAudioEnabled_interruptionRecoveryKeepsTextAndAudio_andLeavesUnmarkedFilesAlone() = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        preferences.setSaveAudio(true)
        testAudioDirectory.mkdirs()
        val orphanFromKilledSession = java.io.File(testAudioDirectory, "recording_orphan_left.wav")
        orphanFromKilledSession.writeBytes(ByteArray(64))

        val audio = readWav("phase3/cosyvoice_zh.wav")
        val expected = expectations().getJSONObject("cosyvoice_zh").getString("reference")
        val vm = createViewModel(fixtureRecorderFactory(audio, failAfterEnd = true))
        vm.startRecording()
        val finished = awaitPhase(vm, 300_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals(
            "interrupted recording with confirmed text should still save: ${finished.failure} ${finished.errorDetail}",
            RecordingPhase.Saved,
            finished.phase,
        )
        assertTrue("unmarked audio should not be deleted", orphanFromKilledSession.exists())
        val note = repository.getNote(finished.savedNoteId!!)!!
        val savedAudio = java.io.File(note.audioPath!!)
        assertTrue("recovered note should keep its WAV", savedAudio.isFile)
        assertTrue("recovered WAV has PCM data", savedAudio.length() > 44)
        val cer = characterErrorRate(normalizeCjk(expected), normalizeCjk(note.content))
        assertTrue("recovered text CER=$cer", cer <= MAX_CJK_CER)

        // Deleting the note cleans up the audio file; note content is removed from Room.
        assertTrue(repository.deleteNote(note.id))
        assertFalse(savedAudio.exists())
        assertEquals(0, repository.observeNotes().first().size)
    }

    @Test
    fun interruptionWithoutConfirmedText_preservesOptInAudio() = runBlocking {
        val engine = FailingEngine(failImmediately = true)
        preferences.setSaveAudio(true)
        val shortAudio = FloatArray(3_200) { 0.1f } // 100 ms of real-ish input before failure
        val vm = createViewModel(
            recorderFactory = fixtureRecorderFactory(shortPcm16(shortAudio)),
            engineFactory = { _, _ -> Result.success(engine) },
        )
        vm.startRecording()
        val failed = awaitPhase(vm, 60_000, RecordingPhase.Error, RecordingPhase.Saved)
        assertEquals(RecordingPhase.Saved, failed.phase)
        assertTrue(failed.interrupted)
        val note = repository.observeNotes().first().single()
        assertEquals("", note.content)
        assertEquals(RecoverRecordings.RECOVERED_TITLE, note.title)
        assertTrue(java.io.File(note.audioPath!!).length() > 44)
        assertTrue(testAudioDirectory.listFiles().orEmpty().none { it.name.endsWith(".pending") })
    }

    @Test
    fun interruptionWithoutAudioOptIn_doesNotWriteFilesOrEmptyNote() = runBlocking {
        val vm = createViewModel(
            fixtureRecorderFactory(ShortArray(3_200)),
            engineFactory = { _, _ -> Result.success(FailingEngine(failImmediately = true)) },
        )
        vm.startRecording()
        val result = awaitPhase(vm, 30_000, RecordingPhase.Error, RecordingPhase.Saved)
        assertEquals(RecordingPhase.Error, result.phase)
        assertTrue(repository.observeNotes().first().isEmpty())
        assertTrue(testAudioDirectory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun stopDuringModelLoading_preservesFirstWordAndDrainsQueue() = runBlocking {
        assumeTrue(SenseVoiceAndroidRuntime.isModelBundled(targetContext))
        val gate = CompletableDeferred<Unit>()
        val pcm = readWav("phase3/cosyvoice_zh.wav")
        val duration = pcm.size * 1_000L / SAMPLE_RATE
        val vm = createViewModel(fixtureRecorderFactory(pcm), engineFactory = { context, config ->
            gate.await()
            SenseVoiceAndroidRuntime.createEngine(context, config)
        })
        vm.startRecording()
        val capturing = withTimeout(10_000) {
            vm.uiState.first { it.phase == RecordingPhase.Recording && it.elapsedMs >= duration }
        }
        assertTrue(capturing.preparingTranscript)
        vm.stopRecording()
        awaitPhase(vm, 5_000, RecordingPhase.Finishing)
        gate.complete(Unit)
        val done = awaitPhase(vm, 90_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals(RecordingPhase.Saved, done.phase)
        val note = repository.observeNotes().first().single()
        assertTrue(note.content, note.content.startsWith("希望"))
        assertEquals(duration, note.durationMs)
        assertTrue(testAudioDirectory.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun alignedPreviewIsVisibleButNeverSavedAsDraftOrFinalText() = runBlocking {
        val delegate = FailingEngine(failurePoint = FailurePoint.Resume)
        val engine = object : AsrEngine by delegate {
            override suspend fun acceptAudio(samples: FloatArray): RecognitionResult =
                delegate.acceptAudio(samples).copy(partialText = "原始片段", alignedPreview = "预览片段")
        }
        val vm = createViewModel(
            fixtureRecorderFactory(ShortArray(3_200) { 1000 }),
            engineFactory = { _, config ->
                check(config.alignPreview)
                Result.success(engine)
            },
        )
        vm.startRecording()
        val live = withTimeout(10_000) { vm.uiState.first { it.partialText.isNotEmpty() } }
        assertEquals("已确认的恢复文字预览片段", live.displayText)
        val draft = withTimeout(10_000) { repository.observeNotes().first { it.isNotEmpty() }.single() }
        assertEquals("已确认的恢复文字", draft.content)
        vm.stopRecording()
        val done = awaitPhase(vm, 10_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals(RecordingPhase.Saved, done.phase)
        assertEquals("", done.partialText)
        assertEquals(draft.content, repository.observeNotes().first().single().content)
        assertEquals(draft.id, done.savedNoteId)
    }

    @Test
    fun pauseFinalizationFailure_savesConfirmedTextOnce() = runBlocking {
        val engine = FailingEngine(failurePoint = FailurePoint.Finish)
        val vm = createViewModel(
            fixtureRecorderFactory(ShortArray(3_200) { 1000 }),
            engineFactory = { _, _ -> Result.success(engine) },
        )
        vm.startRecording()
        withTimeout(10_000) {
            vm.uiState.first { it.elapsedMs == 200L && it.confirmedText.isNotBlank() }
        }
        vm.togglePause()
        val result = awaitPhase(vm, 10_000, RecordingPhase.Error, RecordingPhase.Saved)
        assertEquals(RecordingPhase.Saved, result.phase)
        assertTrue(result.interrupted)
        assertEquals("已确认的恢复文字", repository.observeNotes().first().single().content)
        assertEquals(1, engine.finishCalls)
    }

    @Test
    fun pauseCheckpointsDraftAndResumeFailureDoesNotDuplicateIt() = runBlocking {
        val engine = FailingEngine(failurePoint = FailurePoint.Resume)
        val vm = createViewModel(
            fixtureRecorderFactory(ShortArray(3_200) { 1000 }),
            engineFactory = { _, config ->
                assertEquals(AsrEngineConfig.SPEECH_PREVIEW_MS, config.earlyFirstWindowMs)
                Result.success(engine)
            },
        )
        vm.startRecording()
        withTimeout(10_000) { vm.uiState.first { it.elapsedMs == 200L && it.confirmedText.isNotBlank() } }
        vm.togglePause()
        val draft = withTimeout(10_000) { repository.observeNotes().first { it.isNotEmpty() }.single() }
        assertEquals(200L, draft.durationMs)
        assertEquals("已确认的恢复文字", draft.content)
        assertEquals(1, engine.startCalls)
        withTimeout(10_000) { vm.uiState.first { it.paused && !it.changingCapture } }
        vm.togglePause()
        val result = awaitPhase(vm, 10_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertTrue(result.interrupted)
        assertEquals(draft.id, result.savedNoteId)
        assertEquals(draft.content, repository.observeNotes().first().single().content)
        assertEquals(1, engine.finishCalls)
        assertEquals(2, engine.startCalls)
    }

    @Test
    fun pausedDraftRetriesFailedInsertAndFinalizesSameNoteWithAudio() = runBlocking {
        preferences.setSaveAudio(true)
        val engine = FailingEngine(failurePoint = FailurePoint.Resume)
        val vm = createViewModel(
            fixtureRecorderFactory(ShortArray(3_200) { 1000 }),
            engineFactory = { _, _ -> Result.success(engine) },
            repositoryOverride = FailingOnceRepository(repository),
        )
        vm.startRecording()
        withTimeout(10_000) { vm.uiState.first { it.elapsedMs == 200L && it.confirmedText.isNotBlank() } }
        vm.togglePause()
        withTimeout(10_000) { vm.uiState.first { it.paused && it.failure == RecordingFailure.SaveFailed } }
        val draft = withTimeout(10_000) { repository.observeNotes().first { it.isNotEmpty() }.single() }
        withTimeout(10_000) { vm.uiState.first { it.paused && it.failure == null } }
        assertEquals("已确认的恢复文字", draft.content)
        assertEquals(44L + 6_400L, java.io.File(draft.audioPath!!).length())
        vm.stopRecording()
        val saved = awaitPhase(vm, 10_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals(RecordingPhase.Saved, saved.phase)
        assertEquals(draft.id, saved.savedNoteId)
        assertEquals(draft.audioPath, repository.observeNotes().first().single().audioPath)
        assertEquals(1, engine.finishCalls)
    }

    @Test
    fun pauseDuringModelLoading_thenStopNeverOpensAnEmptySegment() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val engine = FailingEngine(failurePoint = FailurePoint.Resume)
        val vm = createViewModel(
            fixtureRecorderFactory(ShortArray(3_200) { 1000 }),
            engineFactory = { _, _ ->
                gate.await()
                Result.success(engine)
            },
        )
        vm.startRecording()
        withTimeout(10_000) { vm.uiState.first { it.phase == RecordingPhase.Recording && it.elapsedMs == 200L } }
        vm.togglePause()
        withTimeout(10_000) { vm.uiState.first { it.paused } }
        vm.stopRecording()
        awaitPhase(vm, 10_000, RecordingPhase.Finishing)
        gate.complete(Unit)
        val result = awaitPhase(vm, 10_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals(RecordingPhase.Saved, result.phase)
        assertFalse(result.interrupted)
        assertEquals(1, engine.startCalls)
        assertEquals(1, engine.finishCalls)
        assertEquals("已确认的恢复文字", repository.observeNotes().first().single().content)
    }

    @Test
    fun pauseAndResume_preserveTwoSegmentsInOneNoteWithoutDeadAir() = runBlocking {
        assumeTrue(SenseVoiceAndroidRuntime.isModelBundled(targetContext))
        preferences.setSaveAudio(true)
        preferences.setLanguage(RecognitionLanguage.ZH)
        val pcm = readWav("phase3/cosyvoice_zh.wav")
        // The factory returns a new source on resume, so the same clip is spoken twice.
        val vm = createViewModel(fixtureRecorderFactory(pcm))
        val duration = pcm.size * 1_000L / SAMPLE_RATE
        vm.startRecording()
        withTimeout(30_000) { vm.uiState.first { it.phase == RecordingPhase.Recording && it.elapsedMs >= duration } }
        vm.togglePause()
        val first = withTimeout(90_000) { vm.uiState.first { it.paused && it.confirmedText.isNotBlank() } }
        assertEquals(duration, first.elapsedMs)
        assertTrue(first.confirmedText.startsWith("希望"))
        vm.togglePause()
        withTimeout(30_000) { vm.uiState.first { !it.paused && it.elapsedMs >= duration * 2 } }
        vm.togglePause()
        withTimeout(30_000) { vm.uiState.first { it.paused } }
        vm.stopRecording()
        val saved = awaitPhase(vm, 90_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals(RecordingPhase.Saved, saved.phase)
        assertFalse(saved.interrupted)
        val note = repository.observeNotes().first().single()
        assertEquals(listOf(first.confirmedText, first.confirmedText), note.content.lines())
        assertEquals(duration * 2, note.durationMs)
        assertEquals(44L + 4L * pcm.size, java.io.File(note.audioPath!!).length())
    }

    @Test
    fun boundedBacklog_stopsAndKeepsAudioWhenModelIsBlocked() = runBlocking {
        preferences.setSaveAudio(true)
        val gate = CompletableDeferred<Unit>()
        val vm = createViewModel(fixtureRecorderFactory(ShortArray(32 * SAMPLE_RATE)), engineFactory = { _, _ ->
            gate.await()
            Result.failure(ModelUnavailableException("blocked model"))
        })
        vm.startRecording()
        awaitPhase(vm, 20_000, RecordingPhase.Finishing)
        gate.complete(Unit)
        val done = awaitPhase(vm, 30_000, RecordingPhase.Saved, RecordingPhase.Error)
        assertEquals(RecordingPhase.Saved, done.phase)
        assertTrue(done.interrupted)
        val note = repository.observeNotes().first().single()
        assertTrue(note.durationMs in 30_000L..32_000L)
        assertEquals(44L + note.durationMs * 32, java.io.File(note.audioPath!!).length())
    }

    @Test
    fun restartRestoresRoomDraftAndRepairsUnflushedTailOnlyOnce() = runBlocking {
        val pending = RecordingDraft.begin(testAudioDirectory, "zh")
        val writer = PcmWavWriter(pending.file)
        writer.open()
        writer.write(FloatArray(16_000))
        writer.finish()
        val id = repository.insertNote(
            Note(title = "手动标题", content = "已保存文字", audioPath = writer.path,
                createdAt = 100L, updatedAt = 200L, durationMs = 1000),
        )
        pending.file.appendBytes(ByteArray(16000))
        pending.release()
        val recover = RecoverRecordings(repository, testAudioDirectory)
        assertEquals(id, recover().latestId)
        assertEquals(null, recover().latestId)
        val note = repository.observeNotes().first().single()
        assertEquals(1500L, note.durationMs)
        assertEquals("手动标题", note.title)
        assertEquals("已保存文字", note.content)
        assertEquals(48000, ByteBuffer.wrap(pending.file.readBytes()).order(ByteOrder.LITTLE_ENDIAN).getInt(40))
        assertTrue(repository.deleteNote(id))
        assertFalse(pending.file.exists())
    }

    @Test
    fun saveFailure_retryKeepsSameAudioPathAndSavedWav() = runBlocking {
        assumeTrue(
            "SenseVoice model assets are not bundled; run scripts/fetch_models.py and rebuild",
            SenseVoiceAndroidRuntime.isModelBundled(targetContext),
        )
        preferences.setSaveAudio(true)
        val failing = FailingOnceRepository(repository)
        val audio = readWav("phase3/cosyvoice_zh.wav")
        val durationMs = audio.size * 1_000L / SAMPLE_RATE
        val vm = createViewModel(fixtureRecorderFactory(audio), repositoryOverride = failing)
        vm.startRecording()
        val recording = awaitPhase(vm, 300_000, RecordingPhase.Recording, RecordingPhase.Error)
        assertEquals(RecordingPhase.Recording, recording.phase)
        withTimeout(30_000) { vm.uiState.first { it.elapsedMs >= durationMs } }
        vm.stopRecording()
        val failed = awaitPhase(vm, 300_000, RecordingPhase.Error, RecordingPhase.Saved)
        assertEquals(RecordingPhase.Error, failed.phase)
        assertEquals(RecordingFailure.SaveFailed, failed.failure)
        assertTrue("save failure must offer retry", failed.canRetrySave)
        val beforeRetry = testAudioDirectory.listFiles().orEmpty().filter { it.isFile && it.extension == "wav" }
        assertEquals("WAV must be retained for retry save", 1, beforeRetry.size)
        val wavSize = beforeRetry.single().length()

        vm.retrySave()
        // retrySave launches asynchronously; wait for the actual Saved result instead of
        // re-reading the pre-retry Error snapshot.
        val saved = withTimeout(60_000) { vm.uiState.first { it.phase == RecordingPhase.Saved } }
        val note = repository.getNote(saved.savedNoteId!!)!!
        assertEquals(beforeRetry.single().absolutePath, note.audioPath)
        assertEquals(wavSize, java.io.File(note.audioPath!!).length())
        assertEquals(1, repository.observeNotes().first().size)
    }

    private class FailingOnceRepository(
        private val delegate: NoteRepository,
    ) : NoteRepository by delegate {
        private var failNextInsert = true

        override suspend fun insertNote(note: Note): Long {
            if (failNextInsert) {
                failNextInsert = false
                throw IllegalStateException("simulated disk full")
            }
            return delegate.insertNote(note)
        }
    }

    private fun shortPcm16(samples: FloatArray): ShortArray =
        ShortArray(samples.size) { index -> (samples[index] * 32_768f).toInt().toShort() }

    private fun createViewModel(
        recorderFactory: (Context, (AudioChunk) -> Unit) -> AudioRecorder,
        engineFactory: (suspend (Context, AsrEngineConfig) -> Result<AsrEngine>)? = null,
        repositoryOverride: NoteRepository? = null,
    ): RecordingViewModel {
        val store = ViewModelStore()
        stores.add(store)
        val activeRepository = repositoryOverride ?: repository
        val factory = viewModelFactory {
            initializer {
                if (engineFactory == null) {
                    RecordingViewModel(
                        application = targetApplication,
                        repository = activeRepository,
                        preferences = preferences,
                        recorderFactory = recorderFactory,
                        audioDirectory = testAudioDirectory,
                    )
                } else {
                    RecordingViewModel(
                        application = targetApplication,
                        repository = activeRepository,
                        preferences = preferences,
                        engineFactory = engineFactory,
                        recorderFactory = recorderFactory,
                        audioDirectory = testAudioDirectory,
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

    private enum class FailurePoint { Accept, Finish, Resume }

    /** Retains the last confirmed result after a failure, like the production engine. */
    private class FailingEngine(
        private val failImmediately: Boolean = false,
        private val failurePoint: FailurePoint = FailurePoint.Accept,
    ) : AsrEngine {
        private val mutableState = MutableStateFlow<AsrEngineState>(AsrEngineState.Uninitialized)
        override val state: StateFlow<AsrEngineState> = mutableState.asStateFlow()

        private val mutableResults = MutableStateFlow(RecognitionResult())
        override val results: StateFlow<RecognitionResult> = mutableResults.asStateFlow()

        private val mutablePerformance = MutableStateFlow(AsrPerformanceStats())
        override val performance: StateFlow<AsrPerformanceStats> = mutablePerformance.asStateFlow()

        var finishCalls: Int = 0
            private set
        var startCalls: Int = 0
            private set

        override suspend fun initialize(): Result<Unit> {
            mutableState.value = AsrEngineState.Ready
            return Result.success(Unit)
        }

        override suspend fun startSession(): Result<Unit> {
            startCalls++
            if (startCalls > 1 && failurePoint == FailurePoint.Resume) {
                return Result.failure(IllegalStateException("simulated resume failure"))
            }
            mutableState.value = AsrEngineState.Listening
            mutableResults.value = RecognitionResult()
            return Result.success(Unit)
        }

        override suspend fun acceptAudio(samples: FloatArray): RecognitionResult {
            val result = if (failImmediately) {
                RecognitionResult(confirmedText = "", partialText = "")
            } else {
                RecognitionResult(confirmedText = "已确认的恢复文字", partialText = "")
            }
            mutableResults.value = result
            if (failurePoint == FailurePoint.Accept) {
                mutableState.value = AsrEngineState.Error(AsrEngineError.INFERENCE_FAILED, "simulated engine failure")
            }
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
            mutableState.value = if (failurePoint == FailurePoint.Finish) {
                AsrEngineState.Error(AsrEngineError.INFERENCE_FAILED, "simulated final window failure")
            } else AsrEngineState.Ready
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
