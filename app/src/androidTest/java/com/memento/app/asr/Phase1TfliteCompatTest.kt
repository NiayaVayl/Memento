package com.memento.app.asr

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.system.measureTimeMillis

/**
 * Phase 1 (ASR model validation) — Android compatibility harness.
 *
 * These tests load real TFLite models with the LiteRT Android Interpreter and compare token
 * output against the desktop LiteRT Python reference for identical precomputed inputs. Model
 * files are too large to bundle in the APK; push them to the target app's external files dir
 * with `benchmarks/android/push_vectors.sh` before running this class. When files are missing the
 * tests are skipped (AssumptionViolated) so the normal Phase 0 navigation suite is unaffected.
 *
 * This test is validation tooling only: it does not add ASR behaviour to the product UI.
 */
@RunWith(AndroidJUnit4::class)
class Phase1TfliteCompatTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val phaseDir: File
        get() = context.getExternalFilesDir(null)
            ?: error("external files directory is unavailable")
    private val tag = "Phase1TfliteCompat"

    private fun readFloats(file: File): FloatArray {
        val bytes = file.readBytes()
        require(bytes.size % 4 == 0) { "bad float file size: ${bytes.size}" }
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return FloatArray(buffer.remaining()).also { buffer.get(it) }
    }

    @Test
    fun senseVoiceSmallQ8_runsOnAndroidLiteRtInterpreter() {
        val dir = phaseDir
        val modelFile = File(dir, "sensevoice_small_q8.tflite")
        val featuresFile = File(dir, "sensevoice_sv63_features.bin")
        val metaFile = File(dir, "sensevoice_meta.json")
        assumeTrue(
            "SenseVoice files not pushed; run benchmarks/android/push_vectors.sh",
            modelFile.exists() && featuresFile.exists() && metaFile.exists(),
        )

        val meta = JSONObject(metaFile.readText())
        val signature = meta.getString("signature")
        val frames = meta.getInt("lfr_frames")
        val bucket = signature.removePrefix("sv_").toInt()
        val expected = meta.getJSONArray("expected_token_ids").let { arr ->
            IntArray(arr.length()) { arr.getInt(it) }
        }
        val flat = readFloats(featuresFile)
        assertEquals(bucket * 560, flat.size)
        val features = Array(1) { Array(bucket) { FloatArray(560) } }
        var cursor = 0
        for (t in 0 until bucket) {
            for (d in 0 until 560) {
                features[0][t][d] = flat[cursor++]
            }
        }
        val logits = Array(1) { Array(bucket + 4) { FloatArray(25055) } }
        val inputs = mapOf(
            "args_0" to features,
            "args_1" to intArrayOf(frames),
            "args_2" to intArrayOf(meta.getInt("language_id")),
            "args_3" to intArrayOf(meta.getInt("textnorm_id")),
        )
        val outputs = mapOf("output_0" to logits)

        val loadStart = System.nanoTime()
        val interpreter = Interpreter(modelFile, Interpreter.Options().setNumThreads(4))
        val loadMs = (System.nanoTime() - loadStart) / 1_000_000.0
        try {
            val runMs = measureTimeMillis {
                interpreter.runSignature(inputs, outputs, signature)
            }
            // CTC greedy: collapse consecutive duplicates, then drop blank id 0.
            val validRows = frames + 4
            val tokenIds = ArrayList<Int>()
            var previous = -1
            for (row in 0 until validRows) {
                val rowLogits = logits[0][row]
                var best = 0
                var bestValue = rowLogits[0]
                for (c in 1 until rowLogits.size) {
                    if (rowLogits[c] > bestValue) {
                        bestValue = rowLogits[c]
                        best = c
                    }
                }
                if (best != previous) {
                    if (best != 0) tokenIds.add(best)
                    previous = best
                }
            }
            Log.i(
                tag,
                "SenseVoice verified: signature=$signature loadMs=$loadMs runMs=$runMs tokens=${tokenIds.size} first=${tokenIds.take(8)}",
            )
            assertEquals(expected.toList(), tokenIds)
        } finally {
            interpreter.close()
        }
    }

    @Test
    fun whisperTinyInt8_runsOnAndroidLiteRtInterpreter() {
        val dir = phaseDir
        val modelFile = File(dir, "whisper_tiny_30s_i8.tflite")
        val melFile = File(dir, "whisper_tiny_mel.bin")
        val metaFile = File(dir, "whisper_meta.json")
        assumeTrue(
            "Whisper Tiny files not pushed; run benchmarks/android/push_vectors.sh",
            modelFile.exists() && melFile.exists() && metaFile.exists(),
        )

        val meta = JSONObject(metaFile.readText())
        val prefix = meta.getJSONArray("prefix").let { arr -> IntArray(arr.length()) { arr.getInt(it) } }
        val expected = meta.getJSONArray("expected_generated_token_ids").let { arr ->
            IntArray(arr.length()) { arr.getInt(it) }
        }
        val eos = meta.getInt("eos_token")
        val contextTokens = meta.getInt("context_tokens")

        val mel = readFloats(melFile)
        assertEquals(80 * 3000, mel.size)
        val inputFeatures = Array(1) { Array(80) { FloatArray(3000) } }
        var cursor = 0
        for (m in 0 until 80) {
            for (t in 0 until 3000) {
                inputFeatures[0][m][t] = mel[cursor++]
            }
        }

        val loadStart = System.nanoTime()
        val interpreter = Interpreter(modelFile, Interpreter.Options().setNumThreads(4))
        val loadMs = (System.nanoTime() - loadStart) / 1_000_000.0
        try {
            val encoderHidden = Array(1) { Array(1500) { FloatArray(384) } }
            val encodeMs = measureTimeMillis {
                interpreter.runSignature(
                    mapOf("args_0" to inputFeatures),
                    mapOf("output_0" to encoderHidden),
                    "encode",
                )
            }

            val neg = -0.7f * Float.MAX_VALUE
            val mask = Array(1) { Array(1) { Array(contextTokens) { FloatArray(contextTokens) } } }
            for (r in 0 until contextTokens) {
                for (c in 0 until contextTokens) {
                    mask[0][0][r][c] = if (c <= r) 0f else neg
                }
            }
            val tokens = IntArray(contextTokens)
            for (i in prefix.indices) tokens[i] = prefix[i]
            val logits = Array(1) { Array(contextTokens) { FloatArray(51865) } }
            val generated = ArrayList<Int>()
            val decodeMs = measureTimeMillis {
                for (position in (prefix.size - 1) until (contextTokens - 1)) {
                    interpreter.runSignature(
                        mapOf("args_0" to encoderHidden, "args_1" to tokens, "args_2" to mask),
                        mapOf("output_0" to logits),
                        "decode",
                    )
                    val row = logits[0][position]
                    var best = 0
                    var bestValue = row[0]
                    for (c in 1 until row.size) {
                        if (row[c] > bestValue) {
                            bestValue = row[c]
                            best = c
                        }
                    }
                    if (best == eos) break
                    generated.add(best)
                    tokens[position + 1] = best
                }
            }
            Log.i(
                tag,
                "Whisper Tiny verified: loadMs=$loadMs encodeMs=$encodeMs decodeMs=$decodeMs tokens=${generated.size}",
            )
            assertEquals(expected.toList(), generated)
        } finally {
            interpreter.close()
        }
    }

    @Test
    fun senseVoiceFilesArePresentWhenPushed() {
        // Informational guard used while collecting evidence; skipped unless vectors are pushed.
        val modelFile = File(phaseDir, "sensevoice_small_q8.tflite")
        assumeTrue("model not pushed", modelFile.exists())
        assertTrue("model looks truncated", modelFile.length() > 200_000_000L)
    }
}
