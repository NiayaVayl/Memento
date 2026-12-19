package com.memento.presentation.settings

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.data.preferences.RecognitionLanguage
import com.memento.presentation.common.MementoTopBar

@Composable
fun SettingsScreen(
    language: RecognitionLanguage,
    saveAudio: Boolean,
    modelBundled: Boolean,
    versionName: String,
    deleteState: DeleteAllUiState,
    onLanguageChange: (RecognitionLanguage) -> Unit,
    onSaveAudioChange: (Boolean) -> Unit,
    onDeleteAll: () -> Unit,
    onConsumeDeleteState: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    val deleting = deleteState is DeleteAllUiState.Deleting

    LaunchedEffect(deleteState) {
        when (deleteState) {
            is DeleteAllUiState.Deleted -> {
                Toast.makeText(
                    context,
                    resources.getString(R.string.settings_delete_all_done, deleteState.count),
                    Toast.LENGTH_SHORT,
                ).show()
                onConsumeDeleteState()
            }

            DeleteAllUiState.Failed -> {
                Toast.makeText(
                    context,
                    resources.getString(R.string.settings_delete_all_failed),
                    Toast.LENGTH_SHORT,
                ).show()
                onConsumeDeleteState()
            }

            else -> Unit
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MementoColors.Background)
            .systemBarsPadding()
            .testTag(TestTags.SETTINGS_SCREEN),
    ) {
        MementoTopBar(title = stringResource(R.string.settings_title), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = MementoDimens.ScreenHorizontal,
                    end = MementoDimens.ScreenHorizontal,
                    top = MementoDimens.Space8,
                    bottom = MementoDimens.Space32,
                ),
            verticalArrangement = Arrangement.spacedBy(MementoDimens.Space24),
        ) {
            SettingsSection(title = stringResource(R.string.settings_section_recognition)) {
                SettingsRow(
                    title = stringResource(R.string.settings_language_title),
                    description = stringResource(R.string.settings_language_desc),
                    value = languageLabel(language),
                    onClick = { showLanguageDialog = true },
                    modifier = Modifier.testTag(TestTags.SETTINGS_LANGUAGE_ROW),
                )
            }
            SettingsSection(title = stringResource(R.string.settings_section_recording)) {
                SettingsRow(
                    title = stringResource(R.string.settings_recording_format_title),
                    description = stringResource(R.string.settings_recording_format_value),
                )
                RowDivider()
                SettingsRow(
                    title = stringResource(R.string.settings_save_audio_title),
                    description = stringResource(R.string.settings_save_audio_desc),
                    value = stringResource(
                        if (saveAudio) R.string.settings_save_audio_on else R.string.settings_save_audio_off,
                    ),
                    valueColor = if (saveAudio) MementoColors.AccentDeep else MementoColors.SecondaryText,
                    onClick = { onSaveAudioChange(!saveAudio) },
                    modifier = Modifier.testTag(TestTags.SETTINGS_SAVE_AUDIO_ROW),
                )
            }
            SettingsSection(title = stringResource(R.string.settings_section_privacy)) {
                SettingsRow(
                    title = stringResource(R.string.settings_delete_all_title),
                    description = stringResource(R.string.settings_delete_all_desc),
                    value = if (deleting) stringResource(R.string.settings_deleting) else null,
                    onClick = { if (!deleting) showDeleteDialog = true },
                    destructive = true,
                    modifier = Modifier.testTag(TestTags.SETTINGS_DELETE_ALL_ROW),
                )
            }
            SettingsSection(title = stringResource(R.string.settings_section_model)) {
                SettingsRow(
                    title = stringResource(R.string.settings_model_name_title),
                    value = stringResource(R.string.settings_model_name_value),
                )
                RowDivider()
                SettingsRow(
                    title = stringResource(R.string.settings_model_status_title),
                    value = stringResource(
                        if (modelBundled) R.string.settings_model_available else R.string.settings_model_missing,
                    ),
                    valueColor = if (modelBundled) MementoColors.Success else MementoColors.Error,
                    valueOnNextLine = true,
                )
                RowDivider()
                SettingsRow(
                    title = stringResource(R.string.settings_model_runtime_title),
                    value = stringResource(R.string.settings_model_runtime_value),
                    valueOnNextLine = true,
                )
                RowDivider()
                Text(
                    text = stringResource(R.string.settings_model_license_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MementoColors.SecondaryTextDeep,
                    modifier = Modifier.padding(
                        horizontal = MementoDimens.Space20,
                        vertical = MementoDimens.Space16,
                    ),
                )
            }
            SettingsSection(title = stringResource(R.string.settings_section_about)) {
                SettingsRow(
                    title = stringResource(R.string.settings_version_title),
                    value = stringResource(R.string.settings_version_value, versionName),
                )
                RowDivider()
                Column(
                    modifier = Modifier.padding(
                        horizontal = MementoDimens.Space20,
                        vertical = MementoDimens.Space16,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.settings_privacy_title),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = MementoColors.PrimaryText,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.settings_privacy_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MementoColors.SecondaryTextDeep,
                    )
                }
            }
        }
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            modifier = Modifier.testTag(TestTags.SETTINGS_LANGUAGE_DIALOG),
            containerColor = MementoColors.Surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_language_dialog_title),
                    style = MementoTextStyles.SectionTitle,
                    color = MementoColors.PrimaryText,
                )
            },
            text = {
                Column {
                    RecognitionLanguage.entries.forEach { option ->
                        LanguageOption(
                            language = option,
                            selected = option == language,
                            onClick = {
                                onLanguageChange(option)
                                showLanguageDialog = false
                            },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(text = stringResource(R.string.common_cancel), color = MementoColors.SecondaryTextDeep)
                }
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            modifier = Modifier.testTag(TestTags.SETTINGS_DELETE_DIALOG),
            containerColor = MementoColors.Surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_delete_all_confirm_title),
                    style = MementoTextStyles.SectionTitle,
                    color = MementoColors.PrimaryText,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_delete_all_confirm_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MementoColors.SecondaryTextDeep,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAll()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MementoColors.Error),
                    modifier = Modifier.testTag(TestTags.SETTINGS_DELETE_CONFIRM),
                ) {
                    Text(text = stringResource(R.string.common_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(text = stringResource(R.string.common_cancel), color = MementoColors.SecondaryTextDeep)
                }
            },
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MementoDimens.Space8)) {
        Text(
            text = title,
            style = MementoTextStyles.SectionTitle,
            color = MementoColors.PrimaryText,
            modifier = Modifier.padding(start = 4.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MementoDimens.CardCorner))
                .background(MementoColors.Surface)
                .border(1.dp, MementoColors.Divider, RoundedCornerShape(MementoDimens.CardCorner)),
            content = { content() },
        )
    }
}

@Composable
private fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    value: String? = null,
    valueColor: Color = MementoColors.AccentDeep,
    valueOnNextLine: Boolean = false,
    onClick: (() -> Unit)? = null,
    destructive: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = if (pressed) MementoColors.SurfaceWarm else Color.Transparent,
        animationSpec = tween(durationMillis = 150, easing = MementoMotion.Standard),
        label = "settings_row_background",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = MementoDimens.Space20, vertical = MementoDimens.Space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (destructive) MementoColors.Error else MementoColors.PrimaryText,
            )
            if (description != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MementoColors.SecondaryTextDeep,
                )
            }
            if (value != null && valueOnNextLine) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = valueColor,
                )
            }
        }
        if (value != null && !valueOnNextLine) {
            Spacer(Modifier.size(MementoDimens.Space12))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = valueColor,
            )
        }
    }
}

@Composable
private fun RowDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MementoDimens.Space20)
            .height(1.dp)
            .background(MementoColors.Divider),
    )
}

@Composable
private fun LanguageOption(
    language: RecognitionLanguage,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .testTag(TestTags.settingsLanguageOption(language.storageValue))
            .padding(vertical = MementoDimens.Space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .then(
                    if (selected) {
                        Modifier.background(MementoColors.AccentDeep)
                    } else {
                        Modifier.border(1.dp, MementoColors.Divider, CircleShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(MementoColors.OnAccent),
                )
            }
        }
        Spacer(Modifier.size(MementoDimens.Space12))
        Text(
            text = languageLabel(language),
            style = MaterialTheme.typography.bodyLarge,
            color = MementoColors.PrimaryText,
        )
    }
}

@Composable
private fun languageLabel(language: RecognitionLanguage): String = stringResource(
    when (language) {
        RecognitionLanguage.AUTO -> R.string.settings_language_auto
        RecognitionLanguage.ZH -> R.string.settings_language_zh
        RecognitionLanguage.EN -> R.string.settings_language_en
    },
)
