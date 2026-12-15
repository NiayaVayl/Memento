package com.memento.speech.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder

/**
 * Android-framework-free seam around AudioRecord so [AudioRecorder] lifecycle, chunking, volume,
 * permission failure and release behaviour can be verified with JVM unit tests.
 */
interface AudioInput {
    fun start()

    /** Reads up to [size] shorts. Returns the count read (0 is not an error) or a negative error. */
    fun read(buffer: ShortArray, offset: Int, size: Int): Int

    fun stop()

    fun release()
}

fun interface AudioInputFactory {
    fun create(config: AudioConfig): AudioInput
}

internal object AndroidAudioInputFactory : AudioInputFactory {
    override fun create(config: AudioConfig): AudioInput = AndroidAudioInput(config)
}

private class AndroidAudioInput(private val config: AudioConfig) : AudioInput {
    private val lock = Any()
    private var record: AudioRecord? = null

    @SuppressLint("MissingPermission") // AudioRecorder checks RECORD_AUDIO before start().
    override fun start() {
        synchronized(lock) {
            check(record == null) { "AudioInput has already been started" }
            val minBufferSize = AudioRecord.getMinBufferSize(
                config.sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBufferSize <= 0) {
                throw AudioRecorderException(
                    AudioRecorderError.INITIALIZATION_FAILED,
                    "AudioRecord.getMinBufferSize returned $minBufferSize",
                )
            }
            val bufferSizeBytes = maxOf(
                minBufferSize,
                config.chunkSizeSamples * BYTES_PER_SAMPLE * 4,
            )
            val audioSource = when (config.source) {
                AudioSource.MIC -> MediaRecorder.AudioSource.MIC
                AudioSource.VOICE_RECOGNITION -> MediaRecorder.AudioSource.VOICE_RECOGNITION
            }
            val created = try {
                AudioRecord(
                    audioSource,
                    config.sampleRateHz,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeBytes,
                )
            } catch (error: IllegalArgumentException) {
                throw AudioRecorderException(
                    AudioRecorderError.INITIALIZATION_FAILED,
                    "AudioRecord creation failed",
                    error,
                )
            }
            if (created.state != AudioRecord.STATE_INITIALIZED) {
                created.release()
                throw AudioRecorderException(
                    AudioRecorderError.INITIALIZATION_FAILED,
                    "AudioRecord was not initialized",
                )
            }
            try {
                created.startRecording()
            } catch (error: SecurityException) {
                created.release()
                throw error
            } catch (error: IllegalStateException) {
                created.release()
                throw AudioRecorderException(
                    AudioRecorderError.INITIALIZATION_FAILED,
                    "AudioRecord.startRecording failed",
                    error,
                )
            }
            if (created.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                created.release()
                throw AudioRecorderException(
                    AudioRecorderError.INITIALIZATION_FAILED,
                    "AudioRecord did not enter the recording state",
                )
            }
            record = created
        }
    }

    override fun read(buffer: ShortArray, offset: Int, size: Int): Int {
        val current = synchronized(lock) { record }
            ?: throw AudioRecorderException(AudioRecorderError.RECORDING_ERROR, "AudioInput is not started")
        return current.read(buffer, offset, size)
    }

    override fun stop() {
        synchronized(lock) {
            val current = record ?: return
            runCatching {
                if (current.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    current.stop()
                }
            }
        }
    }

    override fun release() {
        synchronized(lock) {
            val current = record ?: return
            record = null
            runCatching { current.release() }
        }
    }

    private companion object {
        const val BYTES_PER_SAMPLE = 2
    }
}
