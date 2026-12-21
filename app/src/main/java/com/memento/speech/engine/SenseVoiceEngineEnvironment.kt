package com.memento.speech.engine

import com.memento.speech.decoder.SenseVoiceDecoder
import com.memento.speech.inference.SenseVoiceModelRunnerFactory
import com.memento.speech.preprocessing.SenseVoiceFrontend

/**
 * Dependencies needed by [SenseVoiceStreamingEngine]. Production builds this from the bundled
 * Android assets in [com.memento.speech.model.SenseVoiceAndroidRuntime]; tests build it with
 * fixture data or a fake model factory.
 */
data class SenseVoiceEngineEnvironment(
    val modelFactory: SenseVoiceModelRunnerFactory,
    val frontend: SenseVoiceFrontend,
    val decoder: SenseVoiceDecoder,
    val detectorFactory: (() -> VoiceDetector?)? = null,
)
