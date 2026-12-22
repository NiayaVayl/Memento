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
import kotlin.math.sin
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

private val leaf = Color(0xFF408977)

// Rotate the whole sprig around its root. The stem ends underneath the flower's center.
private fun DrawScope.sprig(root: Offset, tip: Offset, sway: Float, stemInk: Color) {
    val direction = if (tip.x < root.x) -1f else 1f
    val control = root + Offset(direction * 18f, -8f)
    rotate(sway, root) {
        val stem = Path().apply {
            moveTo(root.x, root.y)
            quadraticTo(control.x, control.y, tip.x, tip.y)
        }
        drawPath(stem, stemInk, style = Stroke(1.5f, cap = StrokeCap.Round))
        for (i in 0..3) {
            // Attach each leaf to a point on the same quadratic Bézier as the stem.
            val t = .18f + i * .17f
            val u = 1f - t
            val at = root * (u * u) + control * (2f * u * t) + tip * (t * t)
            val sign = if (i % 2 == 0) -1 else 1
            rotate(direction * (45f + sign * 51f), at) {
                val p = Path().apply {
                    moveTo(at.x, at.y)
                    quadraticTo(at.x - 7f, at.y - 7f, at.x + 1f, at.y - 14f)
                    quadraticTo(at.x + 7f, at.y - 6f, at.x, at.y)
                }
                drawPath(p, if (sign > 0) Color(0xFF9FCB8E) else leaf)
                drawPath(p, pen, style = Stroke(1.35f, join = StrokeJoin.Round))
            }
        }
        daisy(tip, sway * 3f)
    }
}

private fun DrawScope.daisy(center: Offset, turn: Float) {
    for (i in 0..5) rotate(turn + i * 60f, center) {
        val point = center - Offset(0f, 6f)
        drawCircle(cream, 3.8f, point)
        drawCircle(pen, 3.8f, point, style = Stroke(1.25f))
    }
    drawCircle(butter, 4.3f, center)
    drawCircle(pen, 4.3f, center, style = Stroke(1.4f))
}

@Composable
fun Cassette(
    modifier: Modifier = Modifier,
    pressed: Boolean = false,
    recording: Boolean = false,
    paused: Boolean = false,
    level: () -> Float = { 0f },
) {
    val night = MementoColors.dark
    val glow = remember(night) {
        if (night) Brush.radialGradient(listOf(butter, Color.Transparent), Offset(120f, 64f), 101f) else null
    }
    val sketch = if (night) Color(0xFFFFE3A2) else pen
    val stemInk = if (night) Color(0xFF9BD7BE) else pen
    val wind = animateFloatAsState(if (pressed) 95f else 0f, label = "wind")
    val ambient = rememberInfiniteTransition(label = "cassette")
    val cycle = ambient.animateFloat(
        0f, 6.2831855f, infiniteRepeatable(tween(5400, easing = LinearEasing)), label = "sway",
    )
    val reel = remember { Animatable(0f) }
    LaunchedEffect(recording, paused) {
        if (recording && !paused) {
            // Six teeth per reel: turns differing by 60 degrees are visually identical.
            val from = reel.value % 60f
            reel.snapTo(from)
            reel.animateTo(from + 360f, infiniteRepeatable(tween(4200, easing = LinearEasing)))
        } else if (reel.value != 0f) {
            reel.animateTo(reel.value + 9f, tween(240))
        }
    }
    val tilt = animateFloatAsState(
        if (pressed) 3f else if (paused) -1f else -6f, spring(dampingRatio = .48f, stiffness = 450f), label = "tape_tilt",
    )
    Canvas(modifier) {
        artboard(278f, 120f) {
            val t = if (paused) 0f else cycle.value
            val wave = sin(t)
            val voice = if (recording && !paused) level().coerceIn(0f, 1f) else 0f
            translate(left = 19f) {
                if (glow != null) {
                    drawCircle(glow, 101f, Offset(120f, 64f), alpha = .20f + .045f * wave)
                }
                drawOval(pen.copy(alpha = .11f), Offset(54f, 103f), Size(139f, 8f))
                sprig(Offset(57f, 106f), Offset(22f, 75f), wave * 4, stemInk)
                sprig(Offset(180f, 99f), Offset(214f, 65f), -wave * 4, stemInk)
                star(-2f, 51f, 8f + 1.8f * wave, butter)
                star(191f, 20f, 10f - 2f * wave, coral)
                star(206f, 10f, 4.2f + wave, butter)
                star(49f, 21f, 4f - wave, Color(0xFF86C7C1))
                star(228f, 87f, 5.2f + wave, butter)
                for (i in 0..5) {
                    val dx = i * 6.5f
                    drawCircle(leaf.copy(alpha = .65f), 1.2f, Offset(-6f + dx, 92f + sin(i * .7f) * 6f))
                    drawCircle(leaf.copy(alpha = .65f), 1.2f, Offset(223f + dx, 48f - sin(i * .65f) * 6f))
                }
                translate(-7f, -3f - 3.5f * wave - voice * 6f) {
                    rotate(-12f + wave * 5f, Offset(34f, 36f)) {
                        drawOval(sketch, Offset(17f, 38f), Size(10f, 7f))
                        drawOval(sketch, Offset(33f, 36f), Size(10f, 7f))
                        line(26f, 41f, 26f, 23f, 2.4f, sketch)
                        line(42f, 39f, 42f, 20f, 2.4f, sketch)
                        line(26f, 24f, 42f, 21f, 4.5f, sketch)
                    }
                }
                translate(0f, wave * 3 - voice * 5) {
                    line(206f, 39f, 213f, 28f, 2.4f, sketch)
                    line(211f, 44f, 224f, 39f, 2.5f, sketch)
                    line(215f, 49f, 221f, 50f, 2.1f, sketch)
                }
                translate(0f, -1.6f * wave - voice * 2f) {
                    rotate(tilt.value + wave * 1.45f, Offset(120f, 60f)) {
                        sticker(56f, 22f, 134f, 83f, 10f, Color(0xFFDB9242), 2.5f)
                        sticker(53f, 17f, 134f, 83f, 9f, butter, 2.6f)
                        line(65f, 21f, 101f, 21.3f, 2f, cream)
                        sticker(62f, 27f, 116f, 52f, 6f, cream)
                        drawRect(Color(0xFFF56850), Offset(63f, 49f), Size(114f, 11f))
                        drawRect(Color(0xFFFFAA58), Offset(63f, 60f), Size(114f, 9f))
                        drawRect(Color(0xFF77BBAC), Offset(63f, 69f), Size(114f, 4f))
                        sticker(68f, 31f, 14f, 14f, 3f, pen, 1f)
                        line(71.5f, 42f, 75f, 33.7f, 1.5f, cream)
                        line(75f, 33.7f, 78.5f, 42f, 1.5f, cream)
                        line(73f, 39f, 77f, 39f, 1.5f, cream)
                        line(88f, 36f, 168f, 36.4f, 1f, pen.copy(alpha = .38f))
                        line(88f, 42f, 142f, 42.3f, 1f, pen.copy(alpha = .38f))
                        for (i in 0..7) line(150f + i * 2.5f, 41f, 150f + i * 2.5f, 44f, 1.1f, pen.copy(.68f))
                        sticker(77f, 47f, 86f, 26f, 13f, pen)
                        val angle = reel.value + wind.value
                        for (cx in listOf(91f, 149f)) {
                            val hub = Offset(cx, 60f)
                            drawCircle(cream, 10.5f, hub)
                            drawCircle(pen, 5.5f, hub)
                            for (i in 0..5) rotate(angle + i * 60f, hub) {
                                line(cx, 55f, cx, 52f, 2.4f)
                            }
                        }
                        if (paused) line(115f, 61f, 125f, 61f, 2f, cream)
                        else drawArc(cream, 12f, 156f, false, Offset(113f, 53f), Size(14f, 11f), style = Stroke(2.3f, cap = StrokeCap.Round))
                        for (x in listOf(60f, 180f)) for (y in listOf(24f, 93f)) {
                            drawCircle(pen, 2.2f, Offset(x, y))
                            line(x - .75f, y + .75f, x + .75f, y - .75f, .8f, cream)
                        }
                        val foot = Path().apply {
                            moveTo(78f, 99f)
                            lineTo(84f, 84f)
                            lineTo(156f, 84f)
                            lineTo(162f, 99f)
                            close()
                        }
                        drawPath(foot, Color(0xFFF3AC53))
                        for (i in 0..6) line(111f + i * 3f, 89f, 111f + i * 3f, 95f, 1f, pen.copy(.42f))
                        drawPath(foot, pen, style = Stroke(1.8f, join = StrokeJoin.Round))
                        for (x in listOf(91f, 105f, 135f, 149f)) {
                            drawCircle(pen, if (x in 100f..140f) 2f else 3f, Offset(x, 92f))
                        }
                    }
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
    val stroke = MementoColors.HeadingStroke
    Text(
        text, style = MementoTextStyles.SectionTitle, color = MementoColors.Ink,
        modifier = modifier.drawBehind {
            rotate(-2f) {
                drawLine(stroke.copy(alpha = .87f), Offset(0f, size.height * .77f),
                    Offset(size.width, size.height * .77f), 8.dp.toPx(), StrokeCap.Round)
            }
        },
    )
}

/** A small, hand-folded plane lives only on an empty transcript. */
@Composable
fun PaperFlight(modifier: Modifier, paused: Boolean) {
    val cycle = rememberInfiniteTransition(label = "paper_airplane").animateFloat(
        0f, 6.2831855f, infiniteRepeatable(tween(5900, easing = LinearEasing)), label = "air_current",
    )
    Canvas(modifier) {
        artboard(170f, 76f) {
            val t = if (paused) 0f else cycle.value
            val drift = sin(t)
            val ink = Color(0xFF41665E)
            val trail = Path().apply {
                moveTo(6f, 45f)
                cubicTo(29f, 65f, 70f, 25f, 51f, 26f)
                cubicTo(31f, 27f, 55f, 79f, 108f + drift * 3f, 39f + drift * 4f)
            }
            drawPath(trail, ink.copy(.65f), style = Stroke(
                1.25f, cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.6f, 4.3f), 0f),
            ))
            translate(3f * drift, 4f * drift) {
                rotate(3f * drift, Offset(130f, 30f)) {
                    fun fold(a: Offset, b: Offset, c: Offset, tint: Color) {
                        val shape = Path().apply {
                            moveTo(a.x, a.y)
                            lineTo(b.x, b.y)
                            lineTo(c.x, c.y)
                            close()
                        }
                        drawPath(shape, tint)
                        drawPath(shape, ink, style = Stroke(1.45f, join = StrokeJoin.Round))
                    }
                    val tip = Offset(156f, 9f)
                    val seam = Offset(117f, 34f)
                    val base = Offset(119f, 51f)
                    val edge = Offset(124f, 37f)
                    fold(tip, Offset(98f, 27f), seam, Color(0xFFFFEB91))
                    fold(tip, seam, base, Color(0xFFFFBF60))
                    fold(base, edge, Offset(136f, 39f), Color(0xFFE68F58))
                    fold(tip, edge, Offset(144f, 46f), Color(0xFFFFDD76))
                    line(128f, 36f, 145f, 21f, 1.2f, cream)
                }
            }
            star(85f, 20f, 4f + drift, butter)
            star(155f, 54f, 3f - drift, cream)
        }
    }
}

@Composable
fun DayStamp(night: Boolean) {
    val outline = if (MementoColors.dark) cream else pen
    Canvas(Modifier.size(20.dp)) {
        artboard(26f, 26f) {
            if (night) {
                val moon = Path().apply {
                    moveTo(14f, 3f)
                    cubicTo(0f, 2f, 1f, 24f, 15f, 22f)
                    quadraticTo(21f, 21f, 23f, 15f)
                    cubicTo(14f, 18f, 9f, 9f, 14f, 3f)
                }
                drawPath(moon, butter)
                drawPath(moon, outline, style = Stroke(1.6f, join = StrokeJoin.Round))
                star(19f, 7f, 3.2f, cream)
            } else {
                val center = Offset(13f, 13f)
                drawCircle(butter, 6.6f, center)
                drawCircle(outline, 6.6f, center, style = Stroke(1.45f))
                for (i in 0..7) rotate(45f * i + 8f, center) {
                    line(13f, 3.5f, 13f, 1.3f, 1.6f, outline)
                }
            }
        }
    }
}
