package com.memento.data.preferences

import android.content.Context
import androidx.core.content.edit

/** Language hint passed to SenseVoice (auto 0, zh 3, en 4). */
enum class RecognitionLanguage(
    val engineId: Int,
    val storageValue: String,
) {
    AUTO(0, "auto"),
    ZH(3, "zh"),
    EN(4, "en"),
    ;

    companion object {
        fun fromStorage(value: String?): RecognitionLanguage =
            entries.firstOrNull { it.storageValue == value } ?: AUTO
    }
}

/** Small local preferences store for recognition/recording settings. No network access. */
class RecognitionPreferences(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun getLanguage(): RecognitionLanguage =
        RecognitionLanguage.fromStorage(preferences.getString(KEY_LANGUAGE, null))

    fun setLanguage(language: RecognitionLanguage) {
        preferences.edit { putString(KEY_LANGUAGE, language.storageValue) }
    }

    /** Whether a recording session should also persist its original WAV audio (opt-in, local). */
    fun getSaveAudio(): Boolean = preferences.getBoolean(KEY_SAVE_AUDIO, false)

    fun setSaveAudio(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_SAVE_AUDIO, enabled) }
    }

    private companion object {
        const val PREFERENCES_NAME = "memento_settings"
        const val KEY_LANGUAGE = "recognition_language"
        const val KEY_SAVE_AUDIO = "save_audio"
    }
}
