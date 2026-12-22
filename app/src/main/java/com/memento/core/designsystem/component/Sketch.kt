package com.memento.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.memento.core.designsystem.looseleaf.Ink
import com.memento.core.designsystem.looseleaf.LL
import com.memento.core.designsystem.looseleaf.LLBadge
import com.memento.core.designsystem.looseleaf.Paper
import com.memento.core.designsystem.looseleaf.RuleKind
import com.memento.core.designsystem.looseleaf.Stock
import com.memento.core.designsystem.looseleaf.StrokeOpts
import com.memento.core.designsystem.looseleaf.Tape
import com.memento.core.designsystem.looseleaf.TapePlacement
import com.memento.core.designsystem.looseleaf.box
import com.memento.core.designsystem.looseleaf.desk
import com.memento.core.designsystem.looseleaf.drawInk
import com.memento.core.designsystem.looseleaf.highlight
import com.memento.core.designsystem.looseleaf.loop
import com.memento.core.designsystem.looseleaf.squiggle
import com.memento.core.designsystem.looseleaf.underline
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoTextStyles

/**
 * Memento-facing wrappers around the Looseleaf port. Each wrapper keeps the Phase 14 call shape
 * but is now backed by the real Looseleaf ink engine / recipes (Paper, Tape, Button, Badge,
 * Input, Underline/Squiggle), so screens get the library's geometry rather than lookalikes.
 */

/** Sage desk backdrop (Looseleaf `.ll-desk` + vignette + grain). */
@Composable
fun DeskBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.desk(), content = content)
}

/** Modifier form of the desk background for screens that own their root layout. */
@Composable
fun Modifier.deskSurface(): Modifier = this.desk()

/**
 * A sheet of Looseleaf paper. [stock] picks the stock colour; [rotation] is the deterministic
 * tilt the library applies to its papers. Decorative ink is drawn behind content.
 */
@Composable
fun SketchSheet(
    modifier: Modifier = Modifier,
    stock: Color = MementoColors.Paper,
    shade: Color = MementoColors.PaperShade,
    corner: Dp = MementoDimens.SketchCorner,
    rotation: Float = 0f,
    seed: Int = 7,
    outlined: Boolean = true,
    shadow: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Paper(
        modifier = modifier,
        stock = stockOf(stock),
        tilt = rotation,
        seed = seed.toString(),
        tape = TapePlacement.None,
        content = content,
    )
}

/** Maps the palette colours screens already pass to the closest Looseleaf stock. */
@Composable
private fun stockOf(color: Color): Stock = when (color) {
    MementoColors.Card -> Stock.Card
    MementoColors.Slip, MementoColors.Photo -> Stock.Slip
    MementoColors.Pad -> Stock.Pad
    MementoColors.Kraft -> Stock.Kraft
    MementoColors.StickyYellow -> Stock.StickyYellow
    MementoColors.StickyGreen -> Stock.StickyGreen
    MementoColors.StickyOrange -> Stock.StickyOrange
    MementoColors.StickyPink -> Stock.StickyPink
    MementoColors.StickyBlue -> Stock.StickyBlue
    else -> Stock.Paper
}

/** Modifier form of [SketchSheet] for buttons, input frames and small surfaces. */
@Composable
fun Modifier.sketchSurface(
    fill: Color = MementoColors.Paper,
    shade: Color = MementoColors.PaperShade,
    corner: Dp = MementoDimens.SketchCorner,
    seed: Int = 7,
    outlined: Boolean = true,
    outlineAlpha: Float = 0.55f,
    shadow: Boolean = true,
): Modifier {
    val colors = MementoColors
    val fillColor = fill
    val outline = outlined
    val outlineA = outlineAlpha
    return this.drawWithCache {
        val w = size.width / density
        val h = size.height / density
        val r = corner.value
        val ink = Ink("surface|$seed|$w|$h", dark = colors.dark)
        val body = com.memento.core.designsystem.looseleaf.Geo.roundRectPoly(1.5f, 1.5f, w - 3f, h - 3f, r)
        ink.poly(body, fillColor, 0.97f, BlendMode.SrcOver)
        if (outline) ink.box(0f, 0f, w, h, "ink", corner = r, o = StrokeOpts(alpha = outlineA))
        onDrawBehind {
            scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
        }
    }
}

/** Circular paper disc used by the capture orb and small badges. */
@Composable
fun Modifier.sketchCircleSurface(
    fill: Color = MementoColors.Paper,
    shade: Color = MementoColors.PaperShade,
    seed: Int = 7,
    shadow: Boolean = true,
): Modifier {
    val colors = MementoColors
    val fillColor = fill
    return this.drawWithCache {
        val d = size.minDimension / density
        val c = d / 2f
        val ink = Ink("circle|$seed|$d", dark = colors.dark)
        val disc = List(24) { i ->
            val a = (i / 24f) * 2f * Math.PI.toFloat()
            com.memento.core.designsystem.looseleaf.Pt(c + kotlin.math.cos(a) * (c - 1f), c + kotlin.math.sin(a) * (c - 1f))
        }
        ink.poly(disc, fillColor, 1f, BlendMode.SrcOver)
        ink.loop(c, c, c - 1f, c - 1f, "ink", clean = false, o = StrokeOpts(width = 1.1f))
        onDrawBehind {
            scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
        }
    }
}

/** Marker-filled hand-drawn circle (Looseleaf table dot + ink loop). */
@Composable
fun Modifier.inkCircle(fill: Color, seed: String): Modifier {
    val colors = MementoColors
    val fillColor = fill
    return this.drawWithCache {
        val d = size.minDimension / density
        val c = d / 2f
        val ink = Ink("ink-circle|$seed|$d", dark = colors.dark)
        val disc = List(24) { i ->
            val a = (i / 24f) * 2f * Math.PI.toFloat()
            com.memento.core.designsystem.looseleaf.Pt(c + kotlin.math.cos(a) * (c - 1.5f), c + kotlin.math.sin(a) * (c - 1.5f))
        }
        ink.poly(disc, fillColor, 0.92f, BlendMode.Multiply)
        ink.loop(c, c, c - 1.5f, c - 1.5f, "ink", clean = false, o = StrokeOpts(width = 1.15f))
        onDrawBehind {
            scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
        }
    }
}

/** Small translucent tape strip (Looseleaf Tape). */
@Composable
fun TapeStrip(
    modifier: Modifier = Modifier,
    width: Dp = 64.dp,
    height: Dp = 20.dp,
    rotation: Float = -3f,
) {
    Tape(modifier = modifier, length = width, height = height, angle = rotation, seed = "tape-strip-$width")
}

/** Coloured Looseleaf sticky note with a tape strip on top and a slight tilt. */
@Composable
fun StickyNote(
    modifier: Modifier = Modifier,
    color: Color = MementoColors.StickyYellow,
    shade: Color = MementoColors.StickyYellowShade,
    rotation: Float = -1.4f,
    seed: Int = 11,
    taped: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    Paper(
        modifier = modifier,
        stock = stockOf(color),
        tilt = rotation,
        seed = seed.toString(),
        tape = if (taped) TapePlacement.Top else TapePlacement.None,
        content = content,
    )
}

/** Highlighter swipe (Looseleaf Highlight): text sits on top, decoration is behind it. */
@Composable
fun HighlightedText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MementoColors.Highlight,
    style: androidx.compose.ui.text.TextStyle = MementoTextStyles.Greeting,
    textColor: Color = MementoColors.Ink,
) {
    val colors = MementoColors
    Box(
        modifier = modifier.drawWithCache {
            val w = size.width / density
            val h = size.height / density
            val ink = Ink("highlight|$text", dark = colors.dark)
            ink.highlight(2f, h * 0.12f, w - 4f, h * 0.76f, k = 1f)
            onDrawBehind {
                scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
            }
        },
    ) {
        Text(text = text, style = style, color = textColor)
    }
}

/** Hand-drawn horizontal rule (Looseleaf Separator). */
@Composable
fun SketchRule(
    modifier: Modifier = Modifier,
    color: Color = MementoColors.Ink,
    alpha: Float = 0.25f,
    seed: Int = 3,
) {
    val colors = MementoColors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .drawWithCache {
                val w = size.width / density
                val ink = Ink("rule|$seed", dark = colors.dark)
                val rng = ink.next("rule")
                val pts = ArrayList<com.memento.core.designsystem.looseleaf.Pt>()
                for (i in 0..18) pts.add(com.memento.core.designsystem.looseleaf.Pt(w * i / 18f, 1f + rng.gauss(0f, 0.35f)))
                ink.stroke(pts, "pencil", StrokeOpts(alpha = alpha, simple = true, wobble = 0.3f))
                onDrawBehind {
                    scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
                }
            },
    )
}

/**
 * Looseleaf Underline: a single, double or wavy ink stroke under a word (quick pen flick).
 * [color] picks the pen class: Marker → marker pen, Ink → ink, Red → red felt.
 */
@Composable
fun SketchUnderline(
    modifier: Modifier = Modifier,
    color: Color = MementoColors.Marker,
    width: Dp = 96.dp,
    seed: Int = 5,
    kind: String = "single",
) {
    val colors = MementoColors
    Box(
        modifier = modifier
            .size(width = width, height = 8.dp)
            .drawWithCache {
                val w = size.width / density
                val ink = Ink("underline|$seed", dark = colors.dark)
                val pen = when (color) {
                    colors.Red, colors.Error -> "red.fine"
                    colors.Green, colors.Success -> "greenfelt.fine"
                    colors.Marker, colors.Accent -> "terracotta.fine"
                    colors.BlueInk -> "blue.fine"
                    else -> "ink.fine"
                }
                if (kind == "wavy") {
                    ink.squiggle(0f, 4f, w, penName = pen, h = 6f, amp = 0.85f, width = 1.6f)
                } else {
                    ink.underline(0f, 4f, w, penName = pen, width = 1.6f)
                    if (kind == "double") ink.underline(0f, 6.5f, w, penName = pen, width = 1.3f)
                }
                onDrawBehind {
                    scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
                }
            },
    )
}

/** Faint ruled lines for transcript / note text (kept for custom text surfaces). */
@Composable
fun Modifier.ruledSheet(
    lineSpacing: Dp = 29.dp,
    color: Color = MementoColors.Ink.copy(alpha = 0.07f),
    topInset: Dp = 0.dp,
): Modifier = this.drawBehind {
    val step = lineSpacing.toPx()
    var y = topInset.toPx() + step
    while (y < size.height) {
        drawLine(color = color, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
}

/** Hairline divider in pencil tone (Looseleaf Separator). */
@Composable
fun SketchDivider(
    modifier: Modifier = Modifier,
    color: Color = MementoColors.Ink,
    alpha: Float = 0.14f,
) {
    val colors = MementoColors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .drawWithCache {
                val w = size.width / density
                val ink = Ink("divider|20261221", dark = colors.dark)
                val rng = ink.next("line")
                val pts = ArrayList<com.memento.core.designsystem.looseleaf.Pt>()
                for (i in 0..18) pts.add(com.memento.core.designsystem.looseleaf.Pt(w * i / 18f, 1f + rng.gauss(0f, 0.35f)))
                ink.stroke(pts, "pencil", StrokeOpts(alpha = alpha, simple = true, wobble = 0.3f))
                onDrawBehind {
                    scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
                }
            },
    )
}

/** Small hand-drawn tag rendered as the Looseleaf Badge (secondary/highlight variant). */
@Composable
fun SketchTag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MementoColors.MarkerText,
    background: Color = MementoColors.StickyOrange,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LLBadge(
            text = text,
            variant = com.memento.core.designsystem.looseleaf.ButtonVariant.Secondary,
            tone = background,
            seed = text,
        )
    }
}
