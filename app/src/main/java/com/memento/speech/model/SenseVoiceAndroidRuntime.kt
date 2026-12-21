package com.memento.speech.model

import android.content.Context
import com.memento.speech.decoder.SenseVoiceDecoder
import com.memento.speech.decoder.SenseVoiceTokens
import com.memento.speech.engine.AsrEngineConfig
import com.memento.speech.engine.SenseVoiceEngineEnvironment
import com.memento.speech.engine.SenseVoiceStreamingEngine
import com.memento.speech.inference.ModelUnavailableException
import com.memento.speech.inference.SenseVoiceModelRunnerFactory
import com.memento.speech.inference.TfliteSenseVoiceModelRunner
import com.memento.speech.inference.SileroVoiceDetector
import com.memento.speech.preprocessing.CmvnJsonParser
import com.memento.speech.preprocessing.SenseVoiceFrontend
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Production loader for the bundled SenseVoice assets.
 *
 * The 257 MB `.tflite` is copied once from APK assets into app-internal storage (file-backed
 * Interpreter avoids keeping a second compressed copy in memory and works with the legacy
 * Interpreter constructor). `tokens.txt` and `cmvn.json` are small and read directly from
 * assets. A missing bundled model produces [ModelUnavailableException] so callers can show a
 * truthful "model unavailable" state instead of failing silently or faking recognition.
 */
object SenseVoiceAndroidRuntime {
    const val ASSET_DIR = "asr"
    const val MODEL_FILE_NAME = "sensevoice_small_q8.tflite"
    const val VAD_FILE_NAME = "silero_vad_16k_op15.onnx"
    const val TOKENS_FILE_NAME = "tokens.txt"
    const val CMVN_FILE_NAME = "cmvn.json"
    private const val MODEL_VERSION = "sensevoice-small-q8-v1"
    private const val MODEL_VERSION_MARKER = "model.version"
    private const val COPY_BUFFER_BYTES = 1 shl 20

    fun isModelBundled(context: Context): Boolean {
        val assets = context.applicationContext.assets
        return runCatching {
            assets.list(ASSET_DIR)?.contains(MODEL_FILE_NAME) == true
        }.getOrDefault(false)
    }

    /**
     * Loads model/token/CMVN resources on [ioDispatcher] and returns an engine that still needs
     * `initialize()` (which opens the TFLite Interpreter on the engine's inference dispatcher).
     */
    suspend fun createEngine(
        context: Context,
        config: AsrEngineConfig = AsrEngineConfig(),
        numThreads: Int = 4,
        dispatcher: CoroutineDispatcher = Dispatchers.Default,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): Result<SenseVoiceStreamingEngine> {
        val prepared = prepare(context, numThreads, ioDispatcher)
        return prepared.map { environment ->
            SenseVoiceStreamingEngine(environment, config, dispatcher)
        }
    }

    /**
     * @param context application/target context (used for default asset and storage locations).
     * @param assetContext context whose APK assets contain the `asr/` files; defaults to [context]. Tests
     *   may pass the target context while writing the copied model into the test APK's storage
     *   directory because the instrumentation process has a different UID.
     * @param storageDir directory where the 257 MB model is copied; defaults to
     *   `context.filesDir/asr`.
     */
    suspend fun prepare(
        context: Context,
        numThreads: Int = 4,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        assetContext: Context = context.applicationContext,
        storageDir: File = File(context.applicationContext.filesDir, ASSET_DIR),
    ): Result<SenseVoiceEngineEnvironment> = withContext(ioDispatcher) {
        runCatching {
            val installer = ModelInstaller(assetContext.applicationContext, storageDir)
            val modelFile = installer.ensureModelFile()
            val tokens = SenseVoiceTokens.parse(installer.readAssetText(TOKENS_FILE_NAME))
            val cmvn = CmvnJsonParser.parse(installer.readAssetText(CMVN_FILE_NAME))
            SenseVoiceEngineEnvironment(
                modelFactory = SenseVoiceModelRunnerFactory {
                    TfliteSenseVoiceModelRunner(modelFile, numThreads)
                },
                frontend = SenseVoiceFrontend(cmvn),
                decoder = SenseVoiceDecoder(tokens),
                detectorFactory = {
                    try {
                        val bytes = assetContext.assets.open("$ASSET_DIR/$VAD_FILE_NAME").use { it.readBytes() }
                        SileroVoiceDetector(bytes)
                    } catch (_: Exception) {
                        null // Missing/incompatible optional asset: the engine still checks signal level.
                    } catch (_: LinkageError) {
                        null
                    }
                },
            )
        }
    }

    private class ModelInstaller(
        private val assetContext: Context,
        private val storageDir: File,
    ) {
        private val assets = assetContext.assets

        fun ensureModelFile(): File {
            if (!isModelBundled(assetContext)) {
                throw ModelUnavailableException(
                    "SenseVoice model assets are not bundled. Run `python scripts/fetch_models.py` " +
                        "and rebuild the app (expected asset: $ASSET_DIR/$MODEL_FILE_NAME).",
                )
            }
            val directory = storageDir
            if (!directory.isDirectory && !directory.mkdirs()) {
                throw IOException("Cannot create model directory $directory")
            }
            val modelFile = File(directory, MODEL_FILE_NAME)
            val marker = File(directory, MODEL_VERSION_MARKER)
            val alreadyCopied = modelFile.isFile &&
                modelFile.length() > 0 &&
                runCatching { marker.readText().trim() == MODEL_VERSION }.getOrDefault(false)
            if (alreadyCopied) return modelFile

            val part = File(directory, "$MODEL_FILE_NAME.part")
            try {
                assets.open("$ASSET_DIR/$MODEL_FILE_NAME").use { input ->
                    part.outputStream().use { output ->
                        input.copyTo(output, COPY_BUFFER_BYTES)
                    }
                }
                if (modelFile.exists() && !modelFile.delete()) {
                    throw IOException("Cannot replace old model file $modelFile")
                }
                if (!part.renameTo(modelFile)) {
                    part.copyTo(modelFile, overwrite = true)
                    part.delete()
                }
                marker.writeText(MODEL_VERSION)
                return modelFile
            } catch (missing: FileNotFoundException) {
                throw ModelUnavailableException("Bundled model asset is missing", missing)
            } finally {
                if (part.exists()) part.delete()
            }
        }

        fun readAssetText(name: String): String {
            return try {
                assets.open("$ASSET_DIR/$name").bufferedReader(Charsets.UTF_8).use { it.readText() }
            } catch (missing: FileNotFoundException) {
                throw ModelUnavailableException("Bundled asset $ASSET_DIR/$name is missing", missing)
            }
        }
    }
}
