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
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
    secondary: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = MementoColors
    val ink = colors.OnAccent
    val haptics = LocalHapticFeedback.current
    val pressed by interactions.collectIsPressedAsState()
    val down by animateFloatAsState(if (pressed) 1f else 0f, spring(.58f, 900f), label = "key_travel")
    Row(
        modifier = modifier
            .widthIn(min = if (icon == "mic") 190.dp else 72.dp)
            .heightIn(min = 50.dp)
            .graphicsLayer { translationY = down * 3.dp.toPx() }
            .drawBehind {
                val corner = CornerRadius(15.dp.toPx())
                drawRoundRect(ink, Offset(1.dp.toPx(), (4f - 3f * down).dp.toPx()), size, corner)
                val paint = when {
                    !secondary -> colors.VoiceKey
                    icon == "play" -> Color(0xFFFFD772)
                    else -> Color(0xFFFFF9E9)
                }
                drawRoundRect(paint, cornerRadius = corner)
                drawLine(Color.White.copy(.56f), Offset(16.dp.toPx(), 3.dp.toPx()),
                    Offset(size.width - 16.dp.toPx(), 3.dp.toPx()), 1.35.dp.toPx(), StrokeCap.Round)
                drawRoundRect(ink, cornerRadius = corner, style = Stroke(1.8.dp.toPx()))
            }
            .clickable(enabled = enabled, interactionSource = interactions, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = if (icon == "mic") 24.dp else 8.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon == "pause" || icon == "square") {
            Canvas(Modifier.size(21.dp)) {
                if (icon == "square") {
                    drawRoundRect(ink, Offset(size.width * .18f, size.height * .18f),
                        size * .64f, CornerRadius(3.dp.toPx()))
                } else {
                    for (x in listOf(.34f, .66f)) {
                        drawLine(ink, Offset(size.width * x, size.height * .22f),
                            Offset(size.width * x, size.height * .78f), 3.5.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        } else LooseleafIcon(icon, size = 23.dp, tint = ink)
        Spacer(Modifier.width(if (icon == "mic") 9.dp else 5.dp))
        Text(label, style = MementoTextStyles.SectionTitle,
            fontSize = if (icon == "mic") 20.sp else 18.sp, color = ink)
    }
}
