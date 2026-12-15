package com.memento.presentation.common

import androidx.annotation.StringRes
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.MementoIconButton
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens

/**
 * Calm, design-system-compliant placeholder for destinations whose real feature arrives in a
 * later phase. It is intentionally explicit about not being functional yet – no fake data or
 * mock behaviour is shown.
 */
@Composable
fun PlaceholderScreen(
    @StringRes titleRes: Int,
    @StringRes descriptionRes: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    noteId: Long? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MementoColors.Background)
            .systemBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(MementoDimens.TopBarHeight)
                .padding(start = 12.dp, end = MementoDimens.ScreenHorizontal),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MementoIconButton(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = stringResource(R.string.action_back),
                onClick = onBack,
                modifier = Modifier.testTag(TestTags.BACK_BUTTON),
            )
            Spacer(Modifier.width(MementoDimens.Space4))
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge,
                color = MementoColors.PrimaryText,
                modifier = Modifier.testTag(TestTags.PLACEHOLDER_TITLE),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = MementoDimens.ScreenHorizontal)
                .padding(bottom = MementoDimens.Space48),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MementoColors.Beige),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MementoColors.Accent),
                    )
                }
                Spacer(Modifier.height(MementoDimens.Space24))
                Text(
                    text = stringResource(R.string.placeholder_stage_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MementoColors.AccentDeep,
                )
                if (noteId != null) {
                    Spacer(Modifier.height(MementoDimens.Space8))
                    Text(
                        text = stringResource(R.string.placeholder_note_id_format, noteId),
                        style = MaterialTheme.typography.bodySmall,
                        color = MementoColors.SecondaryTextDeep,
                    )
                }
                Spacer(Modifier.height(MementoDimens.Space12))
                Text(
                    text = stringResource(descriptionRes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MementoColors.SecondaryTextDeep,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(0.86f),
                )
            }
        }
    }
}
