package com.memento.speech.audio

import android.content.Context

/**
 * Production entry point. Checks the runtime RECORD_AUDIO permission before AudioRecord starts;
 * callers must request/grant the permission first (Phase 5 recording screen).
 */
fun AudioRecorder.Companion.android(
    context: Context,
    config: AudioConfig = AudioConfig.Default,
    onChunk: ((AudioChunk) -> Unit)? = null,
): AudioRecorder = AudioRecorder(
    factory = AndroidAudioInputFactory,
    config = config,
    permissionCheck = { AudioPermission.hasPermission(context.applicationContext) },
    onChunk = onChunk,
)
