package com.memento.data.title

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.res.AssetManager
import java.io.Closeable
import java.io.DataInputStream
import java.nio.LongBuffer
import java.text.Normalizer
import java.util.Locale
import kotlin.math.sqrt

/** CPU-only, quantized BGE-small-zh-v1.5. One session per indexing batch, off the UI thread. */
internal class BgeEncoder(assets: AssetManager) : Closeable {
    private val vocab = assets.open("title/vocab.txt").bufferedReader().useLines { lines ->
        lines.withIndex().associate { it.value to it.index.toLong() }
    }
    private val env = OrtEnvironment.getEnvironment()
    private val session = OrtSession.SessionOptions().use { options ->
        options.setIntraOpNumThreads(2)
        options.setInterOpNumThreads(1)
        val weights = DataInputStream(assets.open("title/model_quantized.onnx")).use { stream ->
            // Fixed size of the pinned revision, avoiding extra copies on low-memory devices.
            ByteArray(24_010_842).also { stream.readFully(it) }
        }
        env.createSession(weights, options)
    }

    // BERT BasicTokenizer splits Chinese characters and punctuation before greedy WordPiece.
    private val units = Regex("\\p{IsHan}|[a-z0-9]+|[^\\s]")
    private val accents = Regex("\\p{Mn}+")

    private fun tokenize(text: String): LongArray {
        val normalized = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(accents, "")
        val ids = mutableListOf(vocab.getValue("[CLS]"))
        for (match in units.findAll(normalized)) {
            val word = match.value
            val before = ids.size
            var start = 0
            while (start < word.length) {
                var end = word.length
                var id: Long? = null
                while (end > start && word.length <= 100) {
                    val piece = word.substring(start, end)
                    id = vocab[if (start == 0) piece else "##$piece"]
                    if (id != null) break
                    end--
                }
                if (id == null) {
                    ids.subList(before, ids.size).clear()
                    ids.add(vocab.getValue("[UNK]"))
                    break
                }
                ids.add(id)
                start = end
            }
        }
        ids.add(vocab.getValue("[SEP]"))
        require(ids.size <= 512)
        return ids.toLongArray()
    }

    fun encode(text: String): FloatArray {
        val ids = tokenize(text)
        val shape = longArrayOf(1, ids.size.toLong())
        fun tensor(values: LongArray) = OnnxTensor.createTensor(env, LongBuffer.wrap(values), shape)
        tensor(ids).use { tokens ->
            tensor(LongArray(ids.size) { 1L }).use { mask ->
                tensor(LongArray(ids.size)).use { types ->
                    val inputs = mapOf("input_ids" to tokens, "attention_mask" to mask, "token_type_ids" to types)
                    session.run(inputs).use { output ->
                        // Only the first token (CLS) represents the whole span.
                        val vector = FloatArray(512)
                        (output[0] as OnnxTensor).floatBuffer.get(vector)
                        val norm = sqrt(vector.sumOf { (it * it).toDouble() }).toFloat()
                        require(norm.isFinite() && norm > 0f)
                        for (i in vector.indices) vector[i] /= norm
                        return vector
                    }
                }
            }
        }
    }

    override fun close() = session.close()
}
