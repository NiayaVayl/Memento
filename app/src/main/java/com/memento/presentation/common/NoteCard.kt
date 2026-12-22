package com.memento.presentation.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memento.app.R
import com.memento.core.designsystem.looseleaf.LL
import com.memento.core.designsystem.looseleaf.LooseleafIcon
import com.memento.core.designsystem.looseleaf.Paper
import com.memento.core.designsystem.looseleaf.ShadowKind
import com.memento.core.designsystem.looseleaf.Stock
import com.memento.core.designsystem.looseleaf.TapePlacement
import com.memento.core.designsystem.looseleaf.tiltFor
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.domain.model.Note
import com.memento.domain.usecase.NoteTitleGenerator

/**
 * Paper note card used by Home, History and Search — a Looseleaf [Paper] sheet with stock cycling,
 * deterministic tilt and the library's soft shadow. On press it sinks 1dp like a Looseleaf
 * paper object. Optional [query] highlights matches with a marker swipe.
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
    val sink by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(durationMillis = 90, easing = MementoMotion.Standard),
        label = "note_card_sink",
    )
    val title = remember(note.title, note.content, note.aiTitle) {
        NoteTitleGenerator.manualTitle(note.title, note.content)
            ?: note.aiTitle ?: NoteTitleGenerator.automaticHeading(note.content)
    }
    val preview = remember(note.content, query) { searchPreview(note.content, query) }
    val stock = when ((note.id % 5).toInt()) {
        0 -> Stock.Card
        1 -> Stock.Paper
        2 -> Stock.Slip
        3 -> Stock.Pad
        else -> Stock.Photo
    }
    val seed = "note-${note.id}"

    Paper(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = sink * 2.dp.toPx()
                scaleX = 1f - sink * .025f
                scaleY = scaleX
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        stock = stock,
        tilt = tiltFor(seed, stock.tiltMax * 0.5f),
        seed = seed,
        shadow = ShadowKind.Card,
        tape = TapePlacement.None,
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = MementoDimens.Space20,
                vertical = MementoDimens.Space12,
            ),
        ) {
            Text(
                text = highlightMatches(title ?: preview.ifBlank { stringResource(R.string.note_untitled) }, query),
                modifier = Modifier.padding(end = 28.dp),
                style = if (title == null) {
                    MementoTextStyles.ReadingBody.copy(fontSize = 18.sp, lineHeight = 26.sp)
                } else MementoTextStyles.NoteTitle.copy(fontSize = 19.sp, lineHeight = 25.sp),
                color = LL.Ink,
                maxLines = if (title == null) 3 else 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (title != null && preview.isNotEmpty()) {
                Spacer(Modifier.height(MementoDimens.Space4))
                Text(
                    text = highlightMatches(preview, query),
                    style = MementoTextStyles.ReadingBody.copy(fontSize = 16.sp, lineHeight = 24.sp),
                    color = LL.InkSoft,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(MementoDimens.Space8))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatShortDateTime(timestampMs),
                    style = MementoTextStyles.DateLabel.copy(fontSize = 13.sp),
                    color = LL.PencilText,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LooseleafIcon("mic", size = 15.dp, tint = LL.OrangeText)
                    Text(
                        formatDuration(note.durationMs), Modifier.padding(start = 4.dp),
                        style = MementoTextStyles.DateLabel.copy(fontSize = 13.sp), color = LL.InkSoft,
                    )
                }
            }
        }
        val clip = when ((note.id % 3).toInt()) {
            0 -> Color(0xFFE76A43)
            1 -> Color(0xFF438779)
            else -> Color(0xFF6086BD)
        }
        Canvas(Modifier.align(Alignment.TopEnd).offset((-16).dp, (-4).dp).size(20.dp, 32.dp)) {
            rotate(12f) {
                val wire = Path().apply {
                    moveTo(15.dp.toPx(), 5.dp.toPx())
                    relativeLineTo(0f, 18.dp.toPx())
                    relativeCubicTo(0f, 9.dp.toPx(), -12.dp.toPx(), 9.dp.toPx(), -12.dp.toPx(), 0f)
                    relativeLineTo(0f, -18.dp.toPx())
                    relativeCubicTo(0f, -6.dp.toPx(), 9.dp.toPx(), -6.dp.toPx(), 9.dp.toPx(), 0f)
                    relativeLineTo(0f, 16.dp.toPx())
                    relativeCubicTo(0f, 5.dp.toPx(), -6.dp.toPx(), 5.dp.toPx(), -6.dp.toPx(), 0f)
                    relativeLineTo(0f, -11.dp.toPx())
                }
                drawPath(wire, clip, style = Stroke(1.65.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}

/**
 * Builds an annotated string where every case-insensitive occurrence of [query] carries a
 * highlighter swipe. Blank queries return plain text. Indices are kept on the original string so
 * Chinese, Latin and punctuation all highlight correctly.
 */
@Composable
fun highlightMatches(
    text: String,
    query: String?,
    highlightColor: Color = LL.Hi,
): AnnotatedString {
    val needle = query?.trim().orEmpty()
    if (needle.isEmpty()) return AnnotatedString(text)
    val matchInk = LL.OnAccent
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
                    background = highlightColor.copy(alpha = 0.75f),
                    color = matchInk,
                    fontWeight = FontWeight.SemiBold,
                ),
            ) {
                append(text.substring(match, match + needle.length))
            }
            cursor = match + needle.length
        }
    }
}
