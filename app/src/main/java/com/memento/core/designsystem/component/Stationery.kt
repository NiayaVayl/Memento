package com.memento.core.designsystem.component

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoTextStyles

private val pen = Color(0xFF302B26)
private val butter = Color(0xFFFFD866)
private val coral = Color(0xFFFC845C)
private val cream = Color(0xFFFFFBEA)

private fun DrawScope.line(x: Float, y: Float, u: Float, v: Float, width: Float = 2f, color: Color = pen) {
    drawLine(color, Offset(x, y), Offset(u, v), width, StrokeCap.Round)
}

private fun DrawScope.sticker(x: Float, y: Float, w: Float, h: Float, r: Float, color: Color, nib: Float = 2f) {
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))
    drawRoundRect(pen, Offset(x, y), Size(w, h), CornerRadius(r), Stroke(nib))
}

private fun DrawScope.star(x: Float, y: Float, r: Float, fill: Color) {
    val shape = Path().apply {
        moveTo(x, y - r)
        quadraticTo(x + 1, y - 1, x + r * .8f, y)
        quadraticTo(x + 1, y + 1, x, y + r)
        quadraticTo(x - 1, y + 1, x - r * .8f, y)
        quadraticTo(x - 1, y - 1, x, y - r)
        close()
    }
    drawPath(shape, fill)
    drawPath(shape, pen, style = Stroke(1.7f, join = StrokeJoin.Round))
}

/** Draw in one aspect-preserving viewport, even in compact landscape layouts. */
private fun DrawScope.artboard(w: Float, h: Float, paint: DrawScope.() -> Unit) {
    val k = minOf(size.width / w, size.height / h)
    translate((size.width - k * w) / 2, (size.height - k * h) / 2) {
        scale(k, pivot = Offset.Zero, block = paint)
    }
}

@Composable
fun Cassette(
    modifier: Modifier = Modifier,
    pressed: Boolean = false,
    elapsedMs: (() -> Long)? = null,
) {
    val wind = animateFloatAsState(if (pressed) 95f else 0f, label = "wind")
    val tilt by animateFloatAsState(
        if (pressed) 4f else -6f, spring(dampingRatio = .48f, stiffness = 450f), label = "tape_tilt",
    )
    Canvas(modifier) {
        artboard(240f, 120f) {
            drawOval(pen.copy(alpha = .11f), Offset(55f, 103f), Size(136f, 8f))
            star(29f, 72f, 12f, butter)
            star(208f, 38f, 9f, coral)
            star(219f, 25f, 5f, butter)
            rotate(-12f, Offset(34f, 36f)) {
                drawOval(pen, Offset(17f, 38f), Size(10f, 7f))
                drawOval(pen, Offset(33f, 36f), Size(10f, 7f))
                line(26f, 41f, 26f, 23f, 2.4f)
                line(42f, 39f, 42f, 20f, 2.4f)
                line(26f, 24f, 42f, 21f, 4.5f)
            }
            line(201f, 69f, 215f, 62f, 2.6f)
            line(204f, 76f, 221f, 77f, 2.5f)
            line(202f, 83f, 212f, 90f, 2.4f)
            rotate(tilt, Offset(120f, 60f)) {
                sticker(56f, 22f, 134f, 83f, 10f, Color(0xFFDB9242), 2.5f)
                sticker(53f, 17f, 134f, 83f, 9f, butter, 2.6f)
                line(65f, 21f, 101f, 21.3f, 2f, cream)
                sticker(62f, 27f, 116f, 52f, 6f, cream)
                drawRect(coral, Offset(63f, 52f), Size(114f, 17f))
                drawRect(Color(0xFF77BBAC), Offset(63f, 69f), Size(114f, 4f))
                line(72f, 35f, 166f, 35.5f, 1.1f, pen.copy(alpha = .42f))
                line(72f, 42f, 166f, 42.4f, 1.1f, pen.copy(alpha = .42f))
                sticker(77f, 47f, 86f, 26f, 13f, pen)
                val angle = elapsedMs?.let { (it() % 3000L) * .12f } ?: wind.value
                for (cx in listOf(91f, 149f)) {
                    val hub = Offset(cx, 60f)
                    drawCircle(cream, 10.5f, hub)
                    drawCircle(pen, 5.5f, hub)
                    for (i in 0..5) rotate(angle + i * 60f, hub) {
                        line(cx, 55f, cx, 52f, 2.4f)
                    }
                }
                drawArc(cream, 12f, 156f, false, Offset(113f, 53f), Size(14f, 11f), style = Stroke(2.3f, cap = StrokeCap.Round))
                for (x in listOf(60f, 180f)) for (y in listOf(24f, 93f)) {
                    drawCircle(pen, 1.9f, Offset(x, y))
                }
                val foot = Path().apply {
                    moveTo(78f, 99f)
                    lineTo(84f, 84f)
                    lineTo(156f, 84f)
                    lineTo(162f, 99f)
                    close()
                }
                drawPath(foot, Color(0xFFF3AC53))
                drawPath(foot, pen, style = Stroke(1.8f, join = StrokeJoin.Round))
                for (x in listOf(91f, 105f, 135f, 149f)) {
                    drawCircle(pen, if (x in 100f..140f) 2f else 3f, Offset(x, 92f))
                }
            }
        }
    }
}

@Composable
fun Notebook(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        artboard(44f, 44f) {
            rotate(-9f, Offset(22f, 22f)) {
                sticker(9f, 6f, 29f, 34f, 3f, coral, 2.4f)
                sticker(8f, 4f, 28f, 33f, 3f, cream, 2.4f)
                line(15f, 5f, 15f, 36f, 1.3f)
                for (i in 0..2) {
                    val y = 12f + 9f * i
                    line(5f, y, 11f, y, 2.7f)
                    line(19f, y, 31f, y, if (i == 1) 4f else 1.5f, if (i == 1) coral else Color(0xFF749BB5))
                }
            }
        }
    }
}

@Composable
fun MarkerHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MementoTextStyles.SectionTitle, color = MementoColors.Ink,
        modifier = modifier.drawBehind {
            rotate(-2f) {
                drawLine(butter.copy(alpha = .87f), Offset(0f, size.height * .77f),
                    Offset(size.width, size.height * .77f), 8.dp.toPx(), StrokeCap.Round)
            }
        },
    )
}
