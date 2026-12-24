package com.memento.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memento.app.R
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.core.designsystem.theme.MementoTextStyles

enum class VoiceIcon { Mic, Play, Pause, Stop }

@Composable
fun VoiceKey(
    label: String,
    icon: VoiceIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    interactions: MutableInteractionSource = remember { MutableInteractionSource() },
    secondary: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = MementoColors
    val ink = if (secondary) colors.Ink else colors.OnAccent
    val haptics = LocalHapticFeedback.current
    val pressed by interactions.collectIsPressedAsState()
    val down by animateFloatAsState(if (pressed) 1f else 0f, MementoMotion.press(pressed), label = "key_travel")
    Row(
        modifier = modifier
            .heightIn(min = 51.dp)
            .graphicsLayer {
                translationY = down * 1.5.dp.toPx()
                scaleX = 1f - down * .032f
                scaleY = scaleX
                alpha = if (enabled) 1f else .55f
            }
            .clip(RoundedCornerShape(32.dp))
            .drawBehind {
                val paint = when {
                    secondary -> listOf(colors.Paper, colors.PaperShade)
                    colors.dark -> listOf(Color(0xFFFFC6ED), Color(0xFFE5ADFF), Color(0xFFB5B4FF))
                    else -> listOf(Color(0xFF74F5FC), Color(0xFF51D8FF), Color(0xFF73ACFF))
                }
                drawRect(Brush.linearGradient(paint))
                val corner = CornerRadius(size.height / 2)
                drawRoundRect(Color.White.copy(.67f), cornerRadius = corner, style = Stroke(2.dp.toPx()))
                if (!secondary) {
                    for (i in 0..4) {
                        val y = size.height * .35f
                        val x = size.width - (12 + i * 7).dp.toPx()
                        drawLine(ink.copy(.12f - .018f * i), Offset(x, center.y - y),
                            Offset(x - 12.dp.toPx(), center.y + y), 3.dp.toPx())
                    }
                }
            }
            .clickable(enabled = enabled, interactionSource = interactions, indication = null, role = Role.Button) {
                // Pause/resume and save are acknowledged by the recording state, not the tap.
                if (icon == VoiceIcon.Mic) haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon == VoiceIcon.Pause || icon == VoiceIcon.Stop) {
            Canvas(Modifier.size(21.dp)) {
                if (icon == VoiceIcon.Stop) {
                    drawRoundRect(ink, Offset(size.width * .18f, size.height * .18f),
                        size * .64f, CornerRadius(3.dp.toPx()))
                } else {
                    for (x in listOf(.34f, .66f)) {
                        drawLine(ink, Offset(size.width * x, size.height * .22f),
                            Offset(size.width * x, size.height * .78f), 3.5.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        } else {
            MementoIcon(if (icon == VoiceIcon.Mic) R.drawable.ic_mic else R.drawable.ic_play, size = 23.dp, tint = ink)
        }
        Spacer(Modifier.width(if (icon == VoiceIcon.Mic) 9.dp else 5.dp))
        Text(label, style = MementoTextStyles.SectionTitle,
            fontSize = if (icon == VoiceIcon.Mic) 18.sp else 16.sp, color = ink)
    }
}
