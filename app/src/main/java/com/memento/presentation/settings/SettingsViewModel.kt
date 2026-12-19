package com.memento.presentation.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.memento.data.preferences.RecognitionLanguage
import com.memento.data.preferences.RecognitionPreferences
import com.memento.domain.repository.NoteRepository
import com.memento.domain.usecase.DeleteAllNotesUseCase
import com.memento.speech.model.SenseVoiceAndroidRuntime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface DeleteAllUiState {
    data object Idle : DeleteAllUiState
    data object Deleting : DeleteAllUiState
    data class Deleted(val count: Int) : DeleteAllUiState
    data object Failed : DeleteAllUiState
}

class SettingsViewModel(
    application: Application,
    repository: NoteRepository,
    private val preferences: RecognitionPreferences,
) : AndroidViewModel(application) {
    private val deleteAllNotesUseCase = DeleteAllNotesUseCase(repository)

    private val _language = MutableStateFlow(preferences.getLanguage())
    val language: StateFlow<RecognitionLanguage> = _language.asStateFlow()

    private val _saveAudio = MutableStateFlow(preferences.getSaveAudio())
    val saveAudio: StateFlow<Boolean> = _saveAudio.asStateFlow()

    private val _deleteState = MutableStateFlow<DeleteAllUiState>(DeleteAllUiState.Idle)
    val deleteState: StateFlow<DeleteAllUiState> = _deleteState.asStateFlow()

    val modelBundled: Boolean = SenseVoiceAndroidRuntime.isModelBundled(application)

    val versionName: String = runCatching {
        application.packageManager.getPackageInfo(application.packageName, 0).versionName
    }.getOrNull().orEmpty().ifBlank { "1.0" }

    fun setLanguage(language: RecognitionLanguage) {
        preferences.setLanguage(language)
        _language.value = language
    }

    fun setSaveAudio(enabled: Boolean) {
        preferences.setSaveAudio(enabled)
        _saveAudio.value = enabled
    }

    fun deleteAllNotes() {
        if (_deleteState.value is DeleteAllUiState.Deleting) return
        viewModelScope.launch {
            _deleteState.value = DeleteAllUiState.Deleting
            _deleteState.value = deleteAllNotesUseCase().fold(
                onSuccess = { count -> DeleteAllUiState.Deleted(count) },
                onFailure = { DeleteAllUiState.Failed },
            )
        }
    }

    fun consumeDeleteState() {
        if (_deleteState.value !is DeleteAllUiState.Deleting) {
            _deleteState.value = DeleteAllUiState.Idle
        }
    }
}
