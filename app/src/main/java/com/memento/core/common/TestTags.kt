package com.memento.core.common

/**
 * Stable semantics tags shared by UI tests.
 * Keep these values referenced from tests instead of duplicating string literals.
 */
object TestTags {
    const val HOME_SCREEN = "home_screen"
    const val THEME_BUTTON = "theme_button"
    const val MIC_BUTTON = "mic_button"
    const val SEARCH_BUTTON = "search_button"
    const val SETTINGS_BUTTON = "settings_button"
    const val HISTORY_BUTTON = "history_button"
    const val BACK_BUTTON = "back_button"
    const val TOP_BAR_TITLE = "top_bar_title"
    const val SCREEN_TITLE = "screen_title"

    // Recording
    const val RECORDING_SCREEN = "recording_screen"
    const val RECORDING_STATUS = "recording_status"
    const val RECORDING_TIMER = "recording_timer"
    const val RECORDING_PAUSE = "recording_pause"
    const val RECORDING_LATEST = "recording_latest"
    const val RECORDING_MIC_BUTTON = "recording_mic_button"
    const val RECORDING_TRANSCRIPT = "recording_transcript"
    const val RECORDING_WAVEFORM = "recording_waveform"
    const val RECORDING_PERMISSION_GRANT = "recording_permission_grant"
    const val RECORDING_OPEN_SETTINGS = "recording_open_settings"
    const val RECORDING_RETRY_SAVE = "recording_retry_save"
    const val RECORDING_AUDIO_WARNING = "recording_audio_warning"

    // History
    const val HISTORY_SCREEN = "history_screen"
    const val HISTORY_LIST = "history_list"
    const val HISTORY_EMPTY = "history_empty"
    const val HISTORY_SECTION_TODAY = "history_section_today"
    const val HISTORY_SECTION_YESTERDAY = "history_section_yesterday"
    const val HISTORY_SECTION_EARLIER = "history_section_earlier"

    // Search
    const val SEARCH_SCREEN = "search_screen"
    const val SEARCH_FIELD = "search_field"
    const val SEARCH_CLEAR = "search_clear"
    const val SEARCH_RESULTS = "search_results"
    const val SEARCH_EMPTY = "search_empty"
    const val SEARCH_PROMPT = "search_prompt"

    // Note detail
    const val NOTE_DETAIL_SCREEN = "note_detail_screen"
    const val NOTE_PAPER = "note_paper"
    const val NOTE_TITLE_FIELD = "note_title_field"
    const val NOTE_CONTENT_FIELD = "note_content_field"
    const val NOTE_COPY_BUTTON = "note_copy_button"
    const val NOTE_DELETE_BUTTON = "note_delete_button"
    const val NOTE_NOT_FOUND = "note_not_found"
    const val NOTE_SAVE_STATUS = "note_save_status"
    const val NOTE_DELETE_CONFIRM = "note_delete_confirm"
    const val NOTE_AUDIO_ROW = "note_audio_row"
    const val NOTE_AUDIO_BUTTON = "note_audio_button"

    // Settings
    const val SETTINGS_SCREEN = "settings_screen"
    const val SETTINGS_LANGUAGE_ROW = "settings_language_row"
    const val SETTINGS_DELETE_ALL_ROW = "settings_delete_all_row"
    const val SETTINGS_LANGUAGE_DIALOG = "settings_language_dialog"
    const val SETTINGS_DELETE_DIALOG = "settings_delete_dialog"
    const val SETTINGS_DELETE_CONFIRM = "settings_delete_confirm"
    const val SETTINGS_SAVE_AUDIO_ROW = "settings_save_audio_row"

    fun noteItem(id: Long): String = "note_item_$id"
    fun historyNoteItem(id: Long): String = "history_note_item_$id"
    fun searchResult(id: Long): String = "search_result_$id"
    fun settingsLanguageOption(storage: String): String = "settings_language_$storage"
}
