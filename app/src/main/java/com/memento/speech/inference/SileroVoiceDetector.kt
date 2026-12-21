package com.memento.speech.inference

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.memento.speech.engine.SpeechGate
import com.memento.speech.engine.VoiceDetector
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer

/** Silero v6.2 16 kHz streaming ONNX contract. Called serially by the engine. */
internal class SileroVoiceDetector(weights: ByteArray) : VoiceDetector {
    private val env = OrtEnvironment.getEnvironment()
    private val session = OrtSession.SessionOptions().use { options ->
        options.setIntraOpNumThreads(1)
        options.setInterOpNumThreads(1)
        env.createSession(weights, options)
    }

    // Direct buffers back the reusable ORT tensors, including the recurrent state.
    private val input = floats(CONTEXT + SpeechGate.FRAME_SIZE)
    private val state = floats(2 * 128)
    private val inputs = mapOf(
        "input" to OnnxTensor.createTensor(env, input, longArrayOf(1, input.capacity().toLong())),
        "state" to OnnxTensor.createTensor(env, state, longArrayOf(2, 1, 128)),
        "sr" to OnnxTensor.createTensor(env, LongBuffer.wrap(longArrayOf(16_000)), longArrayOf()),
    )

    override fun probability(frame: FloatArray): Float {
        input.position(CONTEXT)
        input.put(frame)
        input.rewind()
        val score = session.run(inputs).use { outputs ->
            state.rewind()
            state.put((outputs[1] as OnnxTensor).floatBuffer)
            state.rewind()
            (outputs[0] as OnnxTensor).floatBuffer.get(0)
        }
        input.put(frame, frame.size - CONTEXT, CONTEXT)
        input.rewind()
        return score
    }

    override fun reset() {
        for (i in 0 until CONTEXT) input.put(i, 0f)
        for (i in 0 until state.capacity()) state.put(i, 0f)
    }

    override fun close() {
        inputs.values.forEach { it.close() }
        session.close()
    }

    private companion object {
        const val CONTEXT = 64

        fun floats(size: Int): FloatBuffer =
            ByteBuffer.allocateDirect(size * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()
    }
}
