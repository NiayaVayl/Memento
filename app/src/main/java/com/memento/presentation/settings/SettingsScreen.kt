package com.memento.presentation.settings

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.DayStamp
import com.memento.core.designsystem.component.MarkerHeading
import com.memento.core.designsystem.component.deskSurface
import com.memento.core.designsystem.looseleaf.LL
import com.memento.core.designsystem.looseleaf.LLAlertDialog
import com.memento.core.designsystem.looseleaf.LLDialog
import com.memento.core.designsystem.looseleaf.LLRadio
import com.memento.core.designsystem.looseleaf.LLSwitch
import com.memento.core.designsystem.looseleaf.Paper
import com.memento.core.designsystem.looseleaf.ShadowKind
import com.memento.core.designsystem.looseleaf.Stock
import com.memento.core.designsystem.looseleaf.tiltFor
import com.memento.core.designsystem.theme.LocalThemeMode
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.core.designsystem.theme.ThemeMode
import com.memento.core.designsystem.theme.themeChoice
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
            .deskSurface()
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
            SettingsSection(title = stringResource(R.string.theme_title)) {
                AppearanceOptions()
            }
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
                    checked = saveAudio,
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
                        style = MementoTextStyles.ButtonLabel,
                        color = MementoColors.PrimaryText,
                    )
                    Spacer(Modifier.height(MementoDimens.Space8))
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
        LLDialog(
            onDismiss = { showLanguageDialog = false },
            dialogTestTag = TestTags.SETTINGS_LANGUAGE_DIALOG,
            seed = "language-dialog",
        ) {
            Text(
                text = stringResource(R.string.settings_language_dialog_title),
                style = MementoTextStyles.SectionTitle,
                color = LL.Ink,
            )
            Spacer(Modifier.height(MementoDimens.Space12))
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
            Spacer(Modifier.height(MementoDimens.Space8))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(text = stringResource(R.string.common_cancel), color = LL.InkSoft)
                }
            }
        }
    }

    if (showDeleteDialog) {
        LLAlertDialog(
            title = stringResource(R.string.settings_delete_all_confirm_title),
            message = stringResource(R.string.settings_delete_all_confirm_message),
            confirmText = stringResource(R.string.common_delete),
            dismissText = stringResource(R.string.common_cancel),
            onConfirm = {
                showDeleteDialog = false
                onDeleteAll()
            },
            onDismiss = { showDeleteDialog = false },
            danger = true,
            dialogTestTag = TestTags.SETTINGS_DELETE_DIALOG,
            confirmTestTag = TestTags.SETTINGS_DELETE_CONFIRM,
            seed = "delete-all-dialog",
        )
    }
}

@Composable
private fun AppearanceOptions() {
    Row(Modifier.fillMaxWidth().selectableGroup().padding(6.dp)) {
        for (mode in ThemeMode.entries) {
            val label = when (mode) {
                ThemeMode.System -> R.string.theme_system
                ThemeMode.Light -> R.string.theme_light
                ThemeMode.Dark -> R.string.theme_dark
            }
            val active = mode == LocalThemeMode.current
            Row(
                Modifier.weight(1f).heightIn(min = 52.dp).themeChoice(mode)
                    .background(
                        if (active) LL.MarkerText.copy(.14f) else Color.Transparent,
                        androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    ),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (mode != ThemeMode.System) {
                    DayStamp(night = mode == ThemeMode.Dark)
                    Spacer(Modifier.size(3.dp))
                }
                Text(stringResource(label), style = MementoTextStyles.ButtonLabel,
                    color = if (active) LL.MarkerText else LL.PencilText)
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MementoDimens.Space12)) {
        MarkerHeading(title, Modifier.padding(start = 4.dp))
        Paper(
            modifier = Modifier.fillMaxWidth(),
            stock = Stock.Paper,
            seed = "settings-$title",
            tilt = tiltFor("settings-$title", 0.3f),
            shadow = ShadowKind.Card,
        ) {
            Column(Modifier.fillMaxWidth()) { content() }
        }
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
    checked: Boolean? = null,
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
                if (onClick != null && checked != null) {
                    Modifier.toggleable(
                        value = checked, interactionSource = interactionSource,
                        indication = null, role = Role.Switch, onValueChange = { onClick() },
                    )
                } else if (onClick != null) {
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
                style = MementoTextStyles.ButtonLabel,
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
        if (checked != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(start = 12.dp)) {
                LLSwitch(checked, onCheckedChange = null)
                Spacer(Modifier.height(4.dp))
                Text(value.orEmpty(), style = MaterialTheme.typography.bodySmall, color = valueColor)
            }
        } else if (value != null && !valueOnNextLine) {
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
        LLRadio(selected = selected, seed = "lang-${language.storageValue}")
        Spacer(Modifier.size(MementoDimens.Space12))
        Text(
            text = languageLabel(language),
            style = MementoTextStyles.ReadingBody,
            color = LL.Ink,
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
