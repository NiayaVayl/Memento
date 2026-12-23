package com.memento.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoTextStyles

@Composable
fun Modifier.glass(radius: Dp = 22.dp, subtle: Boolean = false, dialogue: Boolean = false): Modifier {
    val shape = RoundedCornerShape(radius)
    val night = MementoColors.dark
    val rim = Brush.linearGradient(listOf(
        Color.White.copy(if (night) .46f else .98f), Color.White.copy(.13f), MementoColors.VoiceKey.copy(.46f),
    ))
    val tint = if (night) listOf(Color(0xFF3B345B), Color(0xFF18162D))
        else listOf(Color.White, Color(0xFFE6F3FF))
    val opacity = when {
        subtle -> .43f
        dialogue -> if (night) .68f else .66f
        else -> .81f
    }
    return clip(shape).background(Brush.linearGradient(listOf(
        tint.first().copy(opacity + .06f), tint.last().copy(opacity), tint.last().copy(opacity + .10f),
    ))).border(1.dp, rim, shape)
}

@Composable
fun SignalMark(modifier: Modifier = Modifier, tint: Color = MementoColors.Ink) {
    Canvas(modifier) {
        val w = size.width / 32
        val h = size.height / 32
        for ((i, length) in listOf(9, 22, 15, 26, 11).withIndex()) {
            val x = (4 + 6 * i) * w
            val y = length * h / 2
            drawLine(tint, Offset(x - y * .21f, center.y + y), Offset(x + y * .21f, center.y - y),
                3.9f * w, StrokeCap.Round)
        }
    }
}

@Composable
fun MarkerHeading(text: String, modifier: Modifier = Modifier) {
    val color = MementoColors.MarkerText
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(12.dp, 16.dp)) {
            val w = size.width
            drawLine(color, Offset(1f, size.height), Offset(w * .42f, 1f), 3.dp.toPx())
            drawLine(color.copy(.45f), Offset(w * .48f, size.height), Offset(w * .90f, 1f), 2.dp.toPx())
        }
        Spacer(Modifier.width(7.dp))
        Text(text, style = MementoTextStyles.SectionTitle, color = MementoColors.Ink)
    }
}

@Composable
fun DayStamp(night: Boolean) {
    val tint = MementoColors.Ink
    Canvas(Modifier.size(21.dp)) {
        val stroke = Stroke(1.8.dp.toPx(), join = StrokeJoin.Round)
        if (night) {
            val w = size.width
            val moon = Path().apply {
                moveTo(.43f * w, .08f * w)
                cubicTo(-.15f * w, .19f * w, .04f * w, 1.15f * w, .70f * w, .87f * w)
                quadraticTo(.86f * w, .8f * w, .92f * w, .63f * w)
                cubicTo(.58f * w, .72f * w, .32f * w, .39f * w, .43f * w, .08f * w)
                close()
            }
            drawPath(moon, tint, style = stroke)
            drawCircle(tint, w * .065f, Offset(w * .75f, w * .23f))
        } else {
            drawCircle(tint, size.width * .225f, style = stroke)
            for (i in 0..7) rotate(45f * i) {
                drawLine(tint, Offset(center.x, 1.dp.toPx()), Offset(center.x, 3.dp.toPx()),
                    stroke.width, StrokeCap.Round)
            }
        }
    }
}

@Composable
fun SpeakerTag() {
    val color = MementoColors.VoiceKey
    Row(
        Modifier.background(Color(0xFF101427), RoundedCornerShape(7.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SignalMark(Modifier.size(15.dp), color)
        Spacer(Modifier.width(6.dp))
        Text(if (MementoColors.dark) "JINNI" else "FAIRY", color = Color.White,
            fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, fontSize = 14.sp, letterSpacing = 1.sp)
        Spacer(Modifier.width(9.dp))
        Canvas(Modifier.size(12.dp, 11.dp)) {
            for (i in 0..2) {
                val x = size.width * i / 3f
                drawLine(color.copy(1f - i * .3f), Offset(x, size.height),
                    Offset(x + size.width * .28f, 0f), 2.dp.toPx())
            }
        }
    }
}
