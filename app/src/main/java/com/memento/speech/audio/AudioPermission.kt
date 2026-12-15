package com.memento.speech.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat

/** Runtime microphone permission entry point. UI requests it in Phase 5; the recorder checks it. */
object AudioPermission {
    const val RECORD_AUDIO: String = Manifest.permission.RECORD_AUDIO

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
}
