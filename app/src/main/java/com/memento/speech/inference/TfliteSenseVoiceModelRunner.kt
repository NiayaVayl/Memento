package com.memento.speech.inference

import org.tensorflow.lite.Interpreter
import java.io.File

/**
 * Production LiteRT Interpreter implementation for the converted SenseVoice-Small Q8 model.
 *
 * Signatures `sv_63` / `sv_125` / `sv_250` / `sv_500` are selected by the smallest bucket that
 * fits the real LFR frame count. The streaming engine's 3.7 s window needs at most 62 LFR frames,
 * so the common path uses `sv_63`; larger buckets are supported for direct/final use.
 *
 * The interpreter, input arrays and output arrays are reused across calls to avoid per-window
 * allocations. Calls are serialized by the streaming engine (the interpreter is not thread-safe).
 */
class TfliteSenseVoiceModelRunner(
    modelFile: File,
    numThreads: Int = 4,
) : SenseVoiceModelRunner {
    private val interpreter: Interpreter
    private val inputByBucket = HashMap<Int, Array<Array<FloatArray>>>()
    private val outputByBucket = HashMap<Int, Array<Array<FloatArray>>>()
    private var closed = false

    init {
        require(modelFile.isFile) { "SenseVoice model file does not exist: $modelFile" }
        interpreter = try {
            Interpreter(
                modelFile,
                Interpreter.Options().setNumThreads(numThreads.coerceAtLeast(1)),
            ).also { it.allocateTensors() }
        } catch (error: Exception) {
            throw ModelUnavailableException("Failed to open SenseVoice TFLite model: ${error.message}", error)
        }
    }

    override fun infer(
        features: FloatArray,
        frameCount: Int,
        languageId: Int,
        textnormId: Int,
    ): IntArray {
        check(!closed) { "SenseVoice model runner is closed" }
        require(frameCount >= 0) { "frameCount must be non-negative" }
        require(features.size >= frameCount * FEATURE_DIM) {
            "features size ${features.size} is smaller than $frameCount x $FEATURE_DIM"
        }
        val bucket = BUCKETS.firstOrNull { frameCount <= it }
            ?: throw IllegalArgumentException("$frameCount LFR frames exceed the largest SenseVoice bucket (500)")
        val input = inputByBucket.getOrPut(bucket) {
            Array(1) { Array(bucket) { FloatArray(FEATURE_DIM) } }
        }
        val output = outputByBucket.getOrPut(bucket) {
            Array(1) { Array(bucket + PROMPT_ROWS) { FloatArray(NUM_CLASSES) } }
        }

        // Zero-pad unused rows. The export masks them via args_1, but clearing keeps stale values
        // from previous windows out of the activation buffers.
        for (frame in 0 until bucket) {
            val row = input[0][frame]
            if (frame < frameCount) {
                val base = frame * FEATURE_DIM
                for (dim in 0 until FEATURE_DIM) row[dim] = features[base + dim]
            } else {
                row.fill(0f)
            }
        }
        val inputs = mapOf(
            "args_0" to input,
            "args_1" to intArrayOf(frameCount),
            "args_2" to intArrayOf(languageId),
            "args_3" to intArrayOf(textnormId),
        )
        val outputs = mapOf("output_0" to output)
        interpreter.runSignature(inputs, outputs, "sv_$bucket")

        val validRows = frameCount + PROMPT_ROWS
        val argmax = IntArray(validRows)
        for (row in 0 until validRows) {
            val logits = output[0][row]
            var best = 0
            var bestValue = logits[0]
            for (cls in 1 until logits.size) {
                val value = logits[cls]
                if (value > bestValue) {
                    bestValue = value
                    best = cls
                }
            }
            argmax[row] = best
        }
        return argmax
    }

    override fun close() {
        if (closed) return
        closed = true
        interpreter.close()
        inputByBucket.clear()
        outputByBucket.clear()
    }

    private companion object {
        const val FEATURE_DIM = 560
        const val NUM_CLASSES = 25_055
        const val PROMPT_ROWS = 4
        val BUCKETS = intArrayOf(63, 125, 250, 500)
    }
}
