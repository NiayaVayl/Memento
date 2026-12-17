package com.memento.presentation.common

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memento.app.R
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.domain.model.Note

/**
 * Rounded note row used by Home, History and Search. User content uses the system sans-serif
 * family (full glyph coverage); optional [query] highlights matching substrings.
 */
@Composable
fun NoteCard(
    note: Note,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    query: String? = null,
    timestampMs: Long = note.updatedAt,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = if (pressed) MementoColors.SurfaceWarm else MementoColors.Surface,
        animationSpec = tween(durationMillis = 150, easing = MementoMotion.Standard),
        label = "note_card_background",
    )
    val shape = RoundedCornerShape(MementoDimens.CardCorner)
    val title = note.title.ifBlank { stringResource(R.string.note_untitled) }
    val preview = notePreview(note.content)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(width = 1.dp, color = MementoColors.Divider, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = MementoDimens.Space20, vertical = MementoDimens.Space16),
    ) {
        Text(
            text = highlightMatches(title, query),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                lineHeight = 24.sp,
            ),
            color = MementoColors.PrimaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (preview.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = highlightMatches(preview, query),
                style = MaterialTheme.typography.bodyMedium,
                color = MementoColors.SecondaryTextDeep,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatShortDateTime(timestampMs),
                style = MaterialTheme.typography.labelMedium,
                color = MementoColors.SecondaryText,
            )
            Text(
                text = stringResource(R.string.note_duration_format, formatDuration(note.durationMs)),
                style = MaterialTheme.typography.labelMedium,
                color = MementoColors.SecondaryTextDeep,
            )
        }
    }
}

/**
 * Builds an annotated string where every case-insensitive occurrence of [query] carries a soft
 * beige highlight. Blank queries return plain text. Indices are kept on the original string so
 * Chinese, Latin and punctuation all highlight correctly.
 */
fun highlightMatches(text: String, query: String?, highlightColor: androidx.compose.ui.graphics.Color = MementoColors.Beige): AnnotatedString {
    val needle = query?.trim().orEmpty()
    if (needle.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        var cursor = 0
        while (cursor < text.length) {
            val match = text.indexOf(needle, startIndex = cursor, ignoreCase = true)
            if (match < 0) {
                append(text.substring(cursor))
                break
            }
            append(text.substring(cursor, match))
            withStyle(
                SpanStyle(
                    background = highlightColor,
                    color = MementoColors.PrimaryText,
                    fontWeight = FontWeight.SemiBold,
                ),
            ) {
                append(text.substring(match, match + needle.length))
            }
            cursor = match + needle.length
        }
    }
}
