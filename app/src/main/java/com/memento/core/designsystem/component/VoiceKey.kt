package com.memento.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.memento.core.designsystem.looseleaf.LooseleafIcon
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoTextStyles

@Composable
fun VoiceKey(
    label: String,
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactions: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val haptics = LocalHapticFeedback.current
    val pressed by interactions.collectIsPressedAsState()
    val down by animateFloatAsState(if (pressed) 1f else 0f, spring(.58f, 900f), label = "key_travel")
    Row(
        modifier = modifier
            .widthIn(min = 184.dp)
            .heightIn(min = 50.dp)
            .graphicsLayer { translationY = down * 3.dp.toPx() }
            .drawBehind {
                val corner = CornerRadius(15.dp.toPx())
                val ink = MementoColors.Ink
                drawRoundRect(ink, Offset(1.dp.toPx(), (4f - 3f * down).dp.toPx()), size, corner)
                drawRoundRect(MementoColors.VoiceKey, cornerRadius = corner)
                drawRoundRect(ink, cornerRadius = corner, style = Stroke(1.8.dp.toPx()))
            }
            .clickable(interactionSource = interactions, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 24.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LooseleafIcon(icon, size = 23.dp, tint = MementoColors.Ink)
        Spacer(Modifier.width(9.dp))
        Text(label, style = MementoTextStyles.SectionTitle, color = MementoColors.Ink)
    }
}
