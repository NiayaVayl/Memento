package com.memento.speech.engine

import kotlinx.coroutines.flow.StateFlow

/**
 * Unified ASR engine contract (see docs/MODEL_INTEGRATION.md). Implementations must perform
 * inference locally with TFLite/LiteRT and must not block the caller's main thread; suspend
 * methods switch to the engine's inference dispatcher.
 */
interface AsrEngine {
    val state: StateFlow<AsrEngineState>
    val results: StateFlow<RecognitionResult>
    val performance: StateFlow<AsrPerformanceStats>

    suspend fun initialize(): Result<Unit>

    suspend fun startSession(): Result<Unit>

    suspend fun acceptAudio(samples: FloatArray): RecognitionResult

    suspend fun finishSession(): RecognitionResult

    suspend fun close()
}

sealed interface AsrEngineState {
    data object Uninitialized : AsrEngineState
    data object Initializing : AsrEngineState
    data object Ready : AsrEngineState
    data object Listening : AsrEngineState
    data class Error(val code: AsrEngineError, val message: String? = null) : AsrEngineState
    data object Released : AsrEngineState
}

enum class AsrEngineError {
    MODEL_UNAVAILABLE,
    INITIALIZATION_FAILED,
    FEATURE_EXTRACTION_FAILED,
    INFERENCE_FAILED,
    NOT_INITIALIZED,
    INVALID_STATE,
    SESSION_ACTIVE,
    RELEASED,
}

class AsrEngineException(
    val code: AsrEngineError,
    message: String? = null,
    cause: Throwable? = null,
) : Exception(message, cause) {
    override fun toString(): String = "AsrEngineException(code=$code, message=${message ?: ""})"
}

/**
 * Confirmed text is the stable prefix; partial text is the still-revisable tail of the latest
 * sliding window. [text] preserves the original transcript. The recording UI appends [previewSuffix]
 * to [confirmedText] instead. On errors the engine keeps [confirmedText] and clears
 * partial text until the session is finished.
 */
data class RecognitionResult(
    val confirmedText: String = "",
    val partialText: String = "",
    val isFinal: Boolean = false,
    val detectedLanguage: String? = null,
    private val alignedPreview: String? = null,
) {
    val text: String get() = joinSubtitleSegments(confirmedText, partialText)

    /** Display only, including any word separator. Never feed back into the transcript. */
    val previewSuffix: String
        get() = when {
            isFinal || partialText.isEmpty() -> ""
            alignedPreview != null -> alignedPreview
            confirmedText.isNotEmpty() && isAsciiAlphanumeric(confirmedText.last()) &&
                isAsciiAlphanumeric(partialText.first()) -> " $partialText"
            else -> partialText
        }
}

/** Window-level performance counters. RTF excludes audio I/O and UI work. */
data class AsrPerformanceStats(
    val windowCount: Int = 0,
    val audioProcessedMs: Long = 0,
    val featureMs: Long = 0,
    val inferenceMs: Long = 0,
    val skippedSilentWindows: Int = 0,
    val detectionMs: Long = 0,
    val speechDetected: Boolean = false,
) {
    val computeMs: Long get() = detectionMs + featureMs + inferenceMs
    val realTimeFactor: Double
        get() = if (audioProcessedMs > 0) computeMs.toDouble() / audioProcessedMs else 0.0
}

/**
 * Joins confirmed and partial display text. A space is inserted only between two ASCII
 * alphanumeric characters; Chinese text and CJK punctuation keep their own typography.
 */
internal fun joinSubtitleSegments(confirmed: String, partial: String): String {
    val left = confirmed.trimEnd()
    val right = partial.trimStart()
    if (left.isEmpty()) return right
    if (right.isEmpty()) return left
    return if (isAsciiAlphanumeric(left.last()) && isAsciiAlphanumeric(right.first())) {
        "$left $right"
    } else {
        left + right
    }
}

private fun isAsciiAlphanumeric(ch: Char): Boolean =
    ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9'
