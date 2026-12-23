package com.memento.speech.audio

import java.io.File
import java.io.RandomAccessFile
import kotlin.math.roundToInt

/**
 * Incrementally writes a standard 44-byte-header PCM16 mono WAV file to app-private storage.
 *
 * The writer is used from the audio capture callback and from the ViewModel stop/save path;
 * public methods are synchronized so header flushes and finalization cannot interleave with a
 * chunk write. [flushHeader] re-writes the RIFF/data sizes so an interrupted draft remains a
 * playable WAV up to the last flushed chunk. [abort] deletes the partial file.
 *
 * No Android framework types are used here, so the writer is covered by JVM unit tests.
 */
class PcmWavWriter(
    val file: File,
    private val sampleRateHz: Int = DEFAULT_SAMPLE_RATE,
    private val channels: Int = DEFAULT_CHANNELS,
    private val bitsPerSample: Int = DEFAULT_BITS_PER_SAMPLE,
) {
    init {
        require(sampleRateHz > 0) { "sampleRateHz must be positive" }
        require(channels == 1) { "Memento WAV output is mono only" }
        require(bitsPerSample == 16) { "Memento WAV output is PCM16 only" }
    }

    private var output: RandomAccessFile? = null
    private var dataBytes: Long = 0L
    private var pcmBuffer = ByteArray(0)
    private var closed = false
    private var failed: Throwable? = null

    /** Bytes of PCM data written so far (excluding the 44-byte header). */
    val dataBytesWritten: Long get() = synchronized(this) { dataBytes }

    /** Last write/flush failure, if any; recording continues without an audio file. */
    val failure: Throwable? get() = synchronized(this) { failed }

    val path: String get() = file.absolutePath

    @Synchronized
    fun open() {
        check(!closed) { "writer is already closed" }
        check(output == null) { "writer is already open" }
        try {
            file.parentFile?.let { parent -> if (!parent.isDirectory) parent.mkdirs() }
            val handle = RandomAccessFile(file, "rw")
            output = handle
            handle.setLength(0L)
            handle.write(buildHeader(dataBytes = 0L))
        } catch (error: Throwable) {
            failed = error
            runCatching { output?.close() }
            output = null
            throw error
        }
    }

    /** Appends normalized float samples, converted back to PCM16 (exact for AudioChunk data). */
    @Synchronized
    fun write(samples: FloatArray, count: Int = samples.size) {
        val handle = output ?: return
        if (closed || failed != null || count <= 0) return
        require(count <= samples.size)
        val byteCount = count * BYTES_PER_SAMPLE
        if (pcmBuffer.size < byteCount) pcmBuffer = ByteArray(byteCount)
        val bytes = pcmBuffer
        for (index in 0 until count) {
            val pcm = (samples[index] * PCM16_SCALE).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            bytes[index * 2] = (pcm and 0xff).toByte()
            bytes[index * 2 + 1] = ((pcm shr 8) and 0xff).toByte()
        }
        try {
            handle.write(bytes, 0, byteCount)
            dataBytes += byteCount
        } catch (error: Throwable) {
            markFailed(error)
        }
    }

    /** Flushes the current PCM data and patches the RIFF/data sizes in the header. */
    @Synchronized
    fun flushHeader() {
        val handle = output ?: return
        if (closed || failed != null) return
        try {
            patchHeader(handle, dataBytes)
            // Restore the append position once per checkpoint, not for every 20 ms chunk.
            handle.seek(HEADER_BYTES + dataBytes)
        } catch (error: Throwable) {
            markFailed(error)
        }
    }

    /**
     * Finalizes the file. Returns true when a non-empty WAV was written; empty/aborted output is
     * deleted. Keep partial PCM on I/O failure so a pending recording can be recovered.
     */
    @Synchronized
    fun finish(): Boolean {
        if (closed) return false
        val handle = output
        output = null
        closed = true
        if (handle == null) return false
        return try {
            if (failed != null || dataBytes <= 0L) {
                runCatching { handle.close() }
                runCatching { file.delete() }
                false
            } else {
                patchHeader(handle, dataBytes)
                handle.close()
                file.isFile && file.length() >= HEADER_BYTES + dataBytes
            }
        } catch (error: Throwable) {
            failed = error
            runCatching { handle.close() }
            false
        }
    }

    /** Closes and deletes any partial file immediately. */
    @Synchronized
    fun abort() {
        val handle = output
        output = null
        closed = true
        if (handle != null) runCatching { handle.close() }
        runCatching { if (file.exists()) file.delete() }
    }

    private fun markFailed(error: Throwable) {
        failed = error
        val handle = output
        output = null
        closed = true
        runCatching { handle?.close() }
    }

    private fun patchHeader(handle: RandomAccessFile, dataSize: Long) {
        val riffSize = (HEADER_BYTES - 8L + dataSize).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val dataSizeInt = dataSize.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        handle.seek(4L)
        handle.write(intToLittleEndian(riffSize))
        handle.seek(40L)
        handle.write(intToLittleEndian(dataSizeInt))
    }

    private fun buildHeader(dataBytes: Long): ByteArray {
        val header = ByteArray(HEADER_BYTES)
        val blockAlign = channels * bitsPerSample / 8
        val byteRate = sampleRateHz * blockAlign
        writeAscii(header, 0, "RIFF")
        writeInt(header, 4, (36 + dataBytes.coerceAtMost(Int.MAX_VALUE.toLong())).toInt())
        writeAscii(header, 8, "WAVE")
        writeAscii(header, 12, "fmt ")
        writeInt(header, 16, 16)
        writeShort(header, 20, 1) // PCM
        writeShort(header, 22, channels)
        writeInt(header, 24, sampleRateHz)
        writeInt(header, 28, byteRate)
        writeShort(header, 32, blockAlign)
        writeShort(header, 34, bitsPerSample)
        writeAscii(header, 36, "data")
        writeInt(header, 40, dataBytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        return header
    }

    private fun writeAscii(target: ByteArray, offset: Int, text: String) {
        for (index in text.indices) target[offset + index] = text[index].code.toByte()
    }

    private fun writeInt(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value and 0xff).toByte()
        target[offset + 1] = ((value shr 8) and 0xff).toByte()
        target[offset + 2] = ((value shr 16) and 0xff).toByte()
        target[offset + 3] = ((value shr 24) and 0xff).toByte()
    }

    private fun writeShort(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value and 0xff).toByte()
        target[offset + 1] = ((value shr 8) and 0xff).toByte()
    }

    private fun intToLittleEndian(value: Int): ByteArray = byteArrayOf(
        (value and 0xff).toByte(),
        ((value shr 8) and 0xff).toByte(),
        ((value shr 16) and 0xff).toByte(),
        ((value shr 24) and 0xff).toByte(),
    )

    /** Repair only our own fixed-format mono files. A killed write may leave one half-sample. */
    fun repairDurationMs(): Long {
        check(output == null && file.isFile)
        RandomAccessFile(file, "rw").use { handle ->
            val bytes = (handle.length() - HEADER_BYTES) / BYTES_PER_SAMPLE * BYTES_PER_SAMPLE
            require(bytes in 2L..(Int.MAX_VALUE - HEADER_BYTES).toLong())
            val expected = buildHeader(0L)
            val actual = ByteArray(HEADER_BYTES)
            handle.readFully(actual)
            require(actual.indices.all { it in 4..7 || it in 40..43 || actual[it] == expected[it] })
            handle.setLength(HEADER_BYTES + bytes)
            patchHeader(handle, bytes)
            return bytes * 1000L / (sampleRateHz * BYTES_PER_SAMPLE)
        }
    }

    companion object {
        const val HEADER_BYTES = 44
        const val DEFAULT_SAMPLE_RATE = 16_000
        const val DEFAULT_CHANNELS = 1
        const val DEFAULT_BITS_PER_SAMPLE = 16
        private const val BYTES_PER_SAMPLE = 2
        private const val PCM16_SCALE = 32_768f
    }
}
