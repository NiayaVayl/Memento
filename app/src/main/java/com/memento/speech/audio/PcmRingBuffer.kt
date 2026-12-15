package com.memento.speech.audio

/**
 * Fixed-capacity ring buffer holding the latest normalized PCM samples. Phase 3 can take a
 * chronological snapshot of the trailing window for the ASR engine; writes that overflow simply
 * evict the oldest samples.
 *
 * All public operations are synchronized, so the capture loop and a consumer may call them from
 * different threads.
 */
class PcmRingBuffer(val capacity: Int) {
    init {
        require(capacity > 0) { "capacity must be positive" }
    }

    private val storage = FloatArray(capacity)
    private var writeIndex = 0
    private var filled = 0

    val size: Int
        @Synchronized get() = filled

    @Synchronized
    fun clear() {
        storage.fill(0f)
        writeIndex = 0
        filled = 0
    }

    /**
     * Appends [count] samples from [samples] (defaults to the whole array). When [count] is
     * greater than [capacity], only the newest [capacity] samples are retained.
     */
    @Synchronized
    fun write(samples: FloatArray, count: Int = samples.size) {
        require(count in 0..samples.size) { "invalid count=$count for size=${samples.size}" }
        if (count == 0) return
        // Skip samples that would be overwritten within this same call.
        val start = if (count > capacity) count - capacity else 0
        for (index in start until count) {
            storage[writeIndex] = samples[index]
            writeIndex = (writeIndex + 1) % capacity
            if (filled < capacity) filled++
        }
    }

    /** Returns the newest [maxSamples] entries in chronological (oldest → newest) order. */
    @Synchronized
    fun snapshot(maxSamples: Int = capacity): FloatArray {
        require(maxSamples >= 0) { "maxSamples must be non-negative" }
        val count = minOf(maxSamples, filled)
        if (count == 0) return FloatArray(0)
        val result = FloatArray(count)
        val start = (writeIndex - count + capacity) % capacity
        for (index in 0 until count) {
            result[index] = storage[(start + index) % capacity]
        }
        return result
    }
}
