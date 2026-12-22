package com.memento.core.designsystem.looseleaf

import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.PaperPalette
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.memento.core.designsystem.theme.MementoTextStyles
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------------------------------------
// Looseleaf tokens (ported from src/styles/looseleaf.css and src/lib/ink/paper/stocks.ts)
// ---------------------------------------------------------------------------------------------

val LL: PaperPalette
    @Composable get() = MementoColors

enum class Stock(val color: (PaperPalette) -> Color, val shadow: ShadowKind, val tiltMax: Float, val gum: Boolean = false) {
    Paper({ it.Paper }, ShadowKind.Paper, 0.6f),
    Card({ it.Card }, ShadowKind.Card, 0.5f),
    Slip({ it.Slip }, ShadowKind.Slip, 0.7f),
    Pad({ it.Pad }, ShadowKind.Pad, 0.45f),
    Kraft({ it.Kraft }, ShadowKind.Slip, 1f),
    Photo({ it.Photo }, ShadowKind.Card, 1.5f),
    StickyYellow({ it.StickyYellow }, ShadowKind.Sticky, 1.6f, gum = true),
    StickyGreen({ it.StickyGreen }, ShadowKind.Sticky, 1.6f, gum = true),
    StickyOrange({ it.StickyOrange }, ShadowKind.Sticky, 1.6f, gum = true),
    StickyPink({ it.StickyPink }, ShadowKind.Sticky, 1.6f, gum = true),
    StickyBlue({ it.StickyBlue }, ShadowKind.Sticky, 1.6f, gum = true),
}

enum class ShadowKind(val layers: List<ShadowLayer>, val elevation: Dp, val softness: Float) {
    Hair(listOf(ShadowLayer(1f, 1.5f, 0f, 0.16f)), 1.dp, 0.6f),
    Loose(listOf(ShadowLayer(1f, 2f, 0f, 0.12f), ShadowLayer(6f, 16f, -2f, 0.12f)), 6.dp, 1.1f),
    Slip(listOf(ShadowLayer(1f, 1f, 0f, 0.2f), ShadowLayer(4f, 8f, -3f, 0.2f)), 4.dp, 1f),
    Card(listOf(ShadowLayer(1f, 1.5f, 0f, 0.2f), ShadowLayer(6f, 11f, -5f, 0.24f)), 6.dp, 1.2f),
    Pad(listOf(ShadowLayer(1f, 1.5f, 0f, 0.18f), ShadowLayer(10f, 20f, -8f, 0.22f)), 10.dp, 1.3f),
    Paper(listOf(ShadowLayer(1f, 1.5f, 0f, 0.2f), ShadowLayer(2f, 5f, -1f, 0.1f), ShadowLayer(12f, 22f, -8f, 0.2f)), 12.dp, 1.3f),
    Sticky(listOf(ShadowLayer(1f, 1f, 0f, 0.2f), ShadowLayer(9f, 10f, -7f, 0.34f)), 9.dp, 1.4f),
}

data class ShadowLayer(val dy: Float, val blur: Float, val spread: Float, val alpha: Float)

enum class RuleKind { None, Ruled, RuledHand, Index, Pad, Graph, Dots }

/** Deterministic tilt from a seed, matching Looseleaf's `tiltFor(seed, max)`. */
fun tiltFor(seed: String, max: Float): Float {
    val r = Rng.make("tilt:$seed")
    val sign = r.sign()
    return sign * max * (0.25f + 0.75f * r.next())
}

// ---------------------------------------------------------------------------------------------
// Sheet outline (port of src/lib/ink/paper/edges.ts + paper-ink.ts drawSheet)
// ---------------------------------------------------------------------------------------------

private data class Rough(val b: Float, val lo: Float, val mid: Float, val hi: Float, val f0: Float, val f1: Float, val step: Float)

private val ROUGH = mapOf(
    "cut" to Rough(0.55f, 0.16f, 0f, 0.05f, 0f, 0f, 14f),
    "torn" to Rough(2.5f, 1.5f, 1.15f, 0.6f, 0.9f, 0.8f, 1.7f),
)

private data class EdgeSample(val u: Float, val e: Float, val f: Float)

private fun roughSide(kind: String, len: Float, rng: Rng, amp: Float): List<EdgeSample> {
    val k = ROUGH.getValue(kind)
    val lo = noise1(rng.fork("lo"), len, 22f)
    val mid = noise1(rng.fork("mid"), len, 3.2f)
    val hi = noise1(rng.fork("hi"), len, 0.9f)
    val fz = noise1(rng.fork("fz"), len, 1.1f)
    val cnt = max(2, kotlin.math.round(len / k.step).toInt())
    val out = ArrayList<EdgeSample>(cnt + 1)
    for (i in 0..cnt) {
        val u = (i.toFloat() / cnt) * len
        val fade = min(1f, min(u / 7f, (len - u) / 7f))
        val e = max(0.15f, (k.b + k.lo * lo(u) + k.mid * mid(u) + k.hi * hi(u)) * amp) * (0.35f + 0.65f * fade)
        val f = max(0f, k.f0 + k.f1 * fz(u)) * amp * fade
        out.add(EdgeSample(u, e, f))
    }
    return out
}

private data class SheetOutline(val pts: List<Pt>, val rim: List<Pt>, val fibrous: Boolean)

private fun sheetOutline(rng: Rng, w: Float, h: Float, edge: String, amp: Float): SheetOutline {
    val top = roughSide(edge, w, rng.fork("top"), amp)
    val right = roughSide(edge, h, rng.fork("right"), amp)
    val bottom = roughSide(edge, w, rng.fork("bottom"), amp)
    val left = roughSide(edge, h, rng.fork("left"), amp)
    val pts = ArrayList<Pt>()
    val rim = ArrayList<Pt>()
    fun push(p: Pt, r: Pt) { pts.add(p); rim.add(r) }
    for (q in top) push(Pt(q.u, q.e), Pt(q.u, q.e - q.f))
    for (q in right) push(Pt(w - q.e, q.u), Pt(w - q.e + q.f, q.u))
    for (q in bottom) push(Pt(w - q.u, h - q.e), Pt(w - q.u, h - q.e + q.f))
    for (q in left) push(Pt(q.e, h - q.u), Pt(q.e - q.f, h - q.u))
    return SheetOutline(pts, rim, edge == "torn" || edge == "deckle")
}

private fun buildSheetInk(colors: PaperPalette, seed: String, w: Float, h: Float, stock: Stock, edge: String, outlineAlpha: Float, calmed: Boolean): Ink {
    val ink = Ink(seed, calm = calmed)
    val rng = ink.next("sheet")
    val outline = sheetOutline(rng, w, h, edge, if (calmed) 0.3f else 1f)
    if (outline.fibrous) {
        // Paper rim (light torn fibres) just inside the ink line.
        ink.ops.add(InkOp(smoothClosedPath(outline.rim), stock.color(colors), 0.42f, BlendMode.SrcOver))
    }
    ink.ops.add(InkOp(smoothClosedPath(outline.pts), colors.Ink, outlineAlpha, BlendMode.SrcOver, strokeWidth = 0.6f))
    return ink
}

// ---------------------------------------------------------------------------------------------
// Shadow + face drawing (all coordinates are dp; the draw scope is scaled by density)
// ---------------------------------------------------------------------------------------------

private fun buildGrainPath(w: Float, h: Float, seed: Int): Path {
    val random = Random(seed)
    val path = Path()
    for (i in 0 until 90) {
        val x = random.nextFloat() * w
        val y = random.nextFloat() * h
        val r = 0.4f + random.nextFloat() * 0.7f
        path.addOval(Rect(x - r, y - r, x + r, y + r))
    }
    return path
}

/** Draws the paper face (stock colour, top-left light, grain, gum) and rules in dp space. */
private fun DrawScope.drawPaperFace(colors: PaperPalette, stock: Stock, rules: RuleKind, wDp: Float, hDp: Float, grain: Path) {
    val rr = 1f
    val path = Path().apply {
        addRoundRect(RoundRect(Rect(0.5f, 0.5f, wDp - 0.5f, hDp - 0.5f), CornerRadius(rr, rr)))
    }
    clipPath(path) {
        drawRect(stock.color(colors), topLeft = Offset.Zero, size = Size(wDp, hDp))
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = if (colors.dark) 0.045f else 0.38f), Color.Transparent, colors.Umber.copy(alpha = 0.035f)),
                start = Offset.Zero,
                end = Offset(wDp, hDp),
            ),
            topLeft = Offset.Zero,
            size = Size(wDp, hDp),
        )
        if (stock.gum) {
            val gh = min(22f, hDp * 0.2f)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.OrangeText.copy(alpha = 0.10f), colors.OrangeText.copy(alpha = 0f)),
                    startY = 0f,
                    endY = gh,
                ),
                topLeft = Offset.Zero,
                size = Size(wDp, gh),
            )
        }
    }
    drawPath(grain, colors.Ink.copy(alpha = 0.035f))
    drawRules(colors, rules, wDp, hDp)
}

private fun DrawScope.drawRules(colors: PaperPalette, kind: RuleKind, wDp: Float, hDp: Float) {
    when (kind) {
        RuleKind.None, RuleKind.RuledHand -> Unit
        RuleKind.Ruled, RuleKind.Pad, RuleKind.Index -> {
            val pitch = if (kind == RuleKind.Ruled) 28f else 30f
            val first = when (kind) {
                RuleKind.Ruled -> 44f
                RuleKind.Pad -> 40f
                else -> 79f
            }
            val ruleColor = if (kind == RuleKind.Pad) colors.PadRule else colors.RuleBlue.copy(alpha = 0.82f)
            val red = colors.RuleRed.copy(alpha = 0.88f)
            if (kind == RuleKind.Ruled) {
                drawLine(red, Offset(44f, 0f), Offset(44f, hDp), strokeWidth = 1.2f)
            }
            if (kind == RuleKind.Index) {
                drawLine(red, Offset(0f, 50f), Offset(wDp, 50f), strokeWidth = 1.2f)
            }
            var y = first
            while (y < hDp - 4f) {
                drawLine(ruleColor, Offset(8f, y), Offset(wDp - 8f, y), strokeWidth = 0.9f)
                y += pitch
            }
        }
        RuleKind.Graph -> {
            val fine = colors.CheckRule.copy(alpha = 0.16f)
            val bold = colors.CheckRule.copy(alpha = 0.24f)
            var x = 0f
            while (x < wDp) {
                drawLine(if ((x / 16f).toInt() % 4 == 0) bold else fine, Offset(x, 0f), Offset(x, hDp), strokeWidth = 1f)
                x += 16f
            }
            var y = 0f
            while (y < hDp) {
                drawLine(if ((y / 16f).toInt() % 4 == 0) bold else fine, Offset(0f, y), Offset(wDp, y), strokeWidth = 1f)
                y += 16f
            }
        }
        RuleKind.Dots -> {
            var y = 10f
            while (y < hDp) {
                var x = 10f
                while (x < wDp) {
                    drawCircle(colors.PencilMark.copy(alpha = 0.8f), radius = 0.8f, center = Offset(x, y))
                    x += 20f
                }
                y += 20f
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Paper composable (Looseleaf <Paper>)
// ---------------------------------------------------------------------------------------------

/**
 * A Looseleaf paper sheet: stock colour, optional ruled rules, hand-drawn outline (cut or torn
 * edge), deterministic tilt, layered shadow and optional tape. Decoration is drawn behind the
 * content and excluded from semantics; content is a normal BoxScope.
 */
@Composable
fun Paper(
    modifier: Modifier = Modifier,
    stock: Stock = Stock.Paper,
    rules: RuleKind = RuleKind.None,
    edge: String = "cut",
    tilt: Float? = null,
    tape: TapePlacement = TapePlacement.None,
    layTape: Boolean = false,
    seed: String = "paper",
    shadow: ShadowKind = stock.shadow,
    outlineAlpha: Float = 0.13f,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LL
    val deg = tilt ?: tiltFor(seed, stock.tiltMax)
    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = deg }
            .shadow(
                elevation = shadow.elevation,
                shape = RoundedCornerShape(2.dp),
                clip = false,
                ambientColor = colors.Umber.copy(alpha = 0.55f),
                spotColor = colors.Umber.copy(alpha = 0.55f),
            )
            .drawWithCache {
                val wDp = size.width / density
                val hDp = size.height / density
                val inkLocal = buildSheetInk(colors, "$seed|sheet", wDp, hDp, stock, edge, outlineAlpha, false)
                val grain = buildGrainPath(wDp, hDp, 20261221)
                onDrawBehind {
                    scale(density, density, pivot = Offset.Zero) {
                        drawPaperFace(colors, stock, rules, wDp, hDp, grain)
                        drawInk(inkLocal)
                    }
                }
            },
    ) {
        content()
        when (tape) {
            TapePlacement.None -> Unit
            TapePlacement.Top -> {
                val stick = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (layTape) 0f else 1f) }
                if (layTape) androidx.compose.runtime.LaunchedEffect(Unit) {
                    stick.animateTo(1f, androidx.compose.animation.core.tween(320, delayMillis = 220))
                }
                Tape(
                    modifier = Modifier.align(Alignment.TopCenter).offset(y = (-11).dp)
                        .graphicsLayer {
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, .5f)
                            scaleX = stick.value
                            rotationZ = -10f * (1f - stick.value)
                        },
                    length = 72.dp,
                    height = 22.dp,
                    angle = -2f,
                    seed = "$seed|tape",
                )
            }
            TapePlacement.Both -> {
                Tape(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-24).dp, y = (-8).dp),
                    length = 72.dp,
                    height = 22.dp,
                    angle = -38f,
                    seed = "$seed|tape-a",
                )
                Tape(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 24.dp, y = (-8).dp),
                    length = 72.dp,
                    height = 22.dp,
                    angle = 36f,
                    seed = "$seed|tape-b",
                )
            }
            TapePlacement.Corner -> Tape(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-24).dp, y = (-8).dp),
                length = 72.dp,
                height = 22.dp,
                angle = -38f,
                seed = "$seed|tape",
            )
        }
    }
}

enum class TapePlacement { None, Top, Corner, Both }

// ---------------------------------------------------------------------------------------------
// Tape (port of src/lib/ink/paper/props.ts tape())
// ---------------------------------------------------------------------------------------------

@Composable
fun Tape(
    modifier: Modifier = Modifier,
    length: Dp = 72.dp,
    height: Dp = 22.dp,
    angle: Float = 0f,
    seed: String = "tape",
) {
    val colors = LL
    Box(
        modifier = modifier
            .graphicsLayer { rotationZ = angle }
            .drawWithCache {
                val w = length.value
                val h = height.value
                val rng = Rng.make("$seed|tape")
                val r = rng.fork("tape")
                val left = tapeEnd("saw", 0.5f, 1f, h, r.fork("l"))
                val right = tapeEnd("saw", w - 0.5f, -1f, h, r.fork("r")).reversed()
                val body = polygonPath(left + right)
                val crinkle = 1 + (r.fork("crinkle").next() * 2.4f).toInt()
                onDrawBehind {
                    scale(density, density, pivot = Offset.Zero) {
                        clipPath(body) {
                            drawRect(Color(0xFFDCC8A3).copy(alpha = 0.2f), topLeft = Offset.Zero, size = Size(w, h))
                            drawRect(Color(0xAAFFD887), topLeft = Offset.Zero, size = Size(w, h))
                            for (i in 0 until crinkle) {
                                val cr = r.fork("c$i")
                                val x = cr.range(0.15f, 0.85f) * w
                                val sl = cr.range(-0.5f, 0.5f) * h
                                val cw = cr.range(1.6f, 4.6f)
                                drawLine(
                                    color = Color.White.copy(alpha = 0.2f),
                                    start = Offset(x - sl / 2f, -1f),
                                    end = Offset(x + sl / 2f, h + 1f),
                                    strokeWidth = cw,
                                )
                                drawLine(
                                    color = colors.Ink.copy(alpha = 0.07f),
                                    start = Offset(x - sl / 2f + cw * 0.85f, -1f),
                                    end = Offset(x + sl / 2f + cw * 0.85f, h + 1f),
                                    strokeWidth = 0.7f,
                                )
                            }
                            drawLine(colors.TapeEdge.copy(alpha = 0.9f), Offset(0f, 0.5f), Offset(w, 0.5f), strokeWidth = 0.7f)
                            drawLine(colors.TapeEdge.copy(alpha = 0.9f), Offset(0f, h - 0.5f), Offset(w, h - 0.5f), strokeWidth = 0.7f)
                            drawLine(Color.White.copy(alpha = 0.34f), Offset(0f, 1.7f), Offset(w, 1.7f), strokeWidth = 0.6f)
                            drawLine(Color.White.copy(alpha = 0.34f), Offset(0f, h - 1.7f), Offset(w, h - 1.7f), strokeWidth = 0.6f)
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to Color.White.copy(alpha = 0f),
                                        0.3f to Color.White.copy(alpha = 0.24f),
                                        0.62f to Color.White.copy(alpha = 0f),
                                        1f to colors.Ink.copy(alpha = 0.05f),
                                    ),
                                ),
                                topLeft = Offset.Zero,
                                size = Size(w, h),
                            )
                        }
                    }
                }
            }
            .size(width = length, height = height),
    )
}

private fun tapeEnd(kind: String, x0: Float, dir: Float, h: Float, r: Rng): List<Pt> {
    val slant = r.range(-1.6f, 1.6f)
    fun at(y: Float, depth: Float) = Pt(x0 + dir * (depth + (slant * y) / h), y)
    val out = ArrayList<Pt>()
    if (kind == "straight") return listOf(at(0f, 0.3f), at(h, 0.3f))
    val pitch = r.range(1.7f, 2.3f)
    var y = 0f
    var k = 0
    while (y < h + 0.1f) {
        out.add(at(min(y, h), if (k % 2 == 1) r.range(0.8f, 1.9f) else 0.2f))
        y += pitch
        k++
    }
    return out
}

// ---------------------------------------------------------------------------------------------
// Desk background (port of .ll-desk + desk vignette + grain)
// ---------------------------------------------------------------------------------------------

@Composable
fun Desk(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .desk(),
        content = content,
    )
}

/** Modifier form of the desk background for screens that own their root layout. */
@Composable
fun Modifier.desk(): Modifier {
    val colors = LL
    val brush = Brush.verticalGradient(listOf(colors.DeskLight, colors.Desk, colors.DeskDeep))
    return this
        .background(brush)
        .drawWithCache {
            val random = Random(20261221)
            val dots = Path()
            for (i in 0 until 160) {
                val x = random.nextFloat() * size.width
                val y = random.nextFloat() * size.height
                val r = (0.4f + random.nextFloat() * 0.8f) * density
                dots.addOval(Rect(x - r, y - r, x + r, y + r))
            }
            val fibres = Path()
            for (i in 0 until 24) {
                val x = random.nextFloat() * size.width
                val y = random.nextFloat() * size.height
                val len = (0.04f + random.nextFloat() * 0.1f) * size.width
                fibres.moveTo(x, y)
                fibres.lineTo(x + len, y + (random.nextFloat() - 0.5f) * 6f)
            }
            val stars = Path()
            if (colors.dark) {
                repeat(16) {
                    val x = random.nextFloat() * size.width
                    val y = random.nextFloat() * size.height
                    val r = (1f + random.nextFloat() * 2f) * density
                    stars.moveTo(x, y - r)
                    stars.quadraticTo(x, y, x + r * .75f, y)
                    stars.quadraticTo(x, y, x, y + r)
                    stars.quadraticTo(x, y, x - r * .75f, y)
                    stars.quadraticTo(x, y, x, y - r)
                    stars.close()
                }
            }
            val vignette = Brush.radialGradient(
                colors = listOf(Color.Transparent, colors.Umber.copy(alpha = 0.08f)),
                center = Offset(size.width * 0.5f, size.height * 0.4f),
                radius = size.width * 1.15f,
            )
            onDrawBehind {
                drawRect(brush = vignette)
                drawPath(dots, colors.Ink.copy(alpha = 0.04f))
                if (colors.dark) drawPath(stars, colors.Ink.copy(alpha = .42f))
                else drawPath(fibres, Color.White.copy(alpha = 0.06f), style = Stroke(width = 1f))
            }
        }
}

// ---------------------------------------------------------------------------------------------
// Button (port of src/lib/ink/recipes/button-ink.ts + components/ui/button.tsx)
// ---------------------------------------------------------------------------------------------

enum class ButtonVariant { Default, Secondary, Destructive, Outline, Ghost, Link }

enum class ButtonSize(val height: Dp, val padH: Dp, val textSize: Int, val iconSize: Dp) {
    Default(36.dp, 16.dp, 16, 16.dp),
    Sm(32.dp, 12.dp, 15, 16.dp),
    Lg(40.dp, 24.dp, 17, 18.dp),
    Icon(36.dp, 0.dp, 16, 16.dp),
    IconSm(32.dp, 0.dp, 16, 16.dp),
    IconLg(48.dp, 0.dp, 18, 24.dp),
    Xs(24.dp, 8.dp, 14, 12.dp),
}

@Composable
fun LLButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Default,
    size: ButtonSize = ButtonSize.Default,
    enabled: Boolean = true,
    pill: Boolean = false,
    icon: String? = null,
    iconAfter: Boolean = false,
    seed: String = text,
    contentColor: Color? = null,
) {
    val colors = LL
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val sink by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        label = "ll_press_sink",
    )
    val isIcon = size == ButtonSize.Icon || size == ButtonSize.IconSm || size == ButtonSize.IconLg
    val textColor = contentColor ?: when (variant) {
        ButtonVariant.Default -> colors.OnAccent
        ButtonVariant.Secondary -> colors.OnAccent
        ButtonVariant.Destructive -> colors.Slip
        ButtonVariant.Outline -> colors.Ink
        ButtonVariant.Ghost -> colors.Ink
        ButtonVariant.Link -> colors.InkYou
    }
    Box(
        modifier = modifier
            .height(size.height)
            .then(if (isIcon) Modifier.width(size.height) else Modifier.defaultMinSize(minWidth = 24.dp))
            .graphicsLayer {
                translationY = sink * 1.dp.toPx()
                alpha = if (enabled) 1f else 0.6f
            }
            .drawBehind {
                drawButtonInk(colors, seed, variant, enabled, pill, pressed && enabled)
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = if (isIcon) 0.dp else size.padH),
        contentAlignment = Alignment.Center,
    ) {
        if (isIcon) {
            if (icon != null) {
                LooseleafIcon(name = icon, size = size.iconSize, tint = textColor)
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (icon != null && !iconAfter) {
                    LooseleafIcon(name = icon, size = size.iconSize, tint = textColor)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MementoTextStyles.ButtonLabel.copy(fontSize = size.textSize.sp),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (icon != null && iconAfter) {
                    Spacer(Modifier.width(8.dp))
                    LooseleafIcon(name = icon, size = size.iconSize, tint = textColor)
                }
            }
        }
    }
}

/** Draws the Looseleaf button ink at the composable's real size, in dp space. */
internal fun DrawScope.drawButtonInk(colors: PaperPalette, seed: String, variant: ButtonVariant, enabled: Boolean, pill: Boolean, pressed: Boolean = false) {
    val w = size.width / density
    val h = size.height / density
    val ink = Ink("button|$seed", dark = colors.dark)
    val r = if (pill && variant != ButtonVariant.Link) min(h, w) / 2f - 0.5f else clampF(h * 0.09f, 2.5f, 4.4f)
    val body = Geo.roundRectPoly(0.5f, 0.5f, w - 1f, h - 1f, r)
    val small = min(w, h) < 30f || pill
    val outlinePen = if (variant == ButtonVariant.Destructive) "redfelt" else "ink"
    if (variant == ButtonVariant.Outline) ink.poly(body, colors.Slip, 0.9f, BlendMode.SrcOver)
    if (variant == ButtonVariant.Default) {
        if (small) ink.blobFill(body, colors.Marker, 0.9f) else ink.solidFill(roughPoly(body, ink.next("band"), 0.1f, 4f), colors.Marker, 0.84f)
    } else if (variant == ButtonVariant.Secondary) {
        if (small) ink.blobFill(body, colors.Hi, 0.85f) else ink.solidFill(roughPoly(body, ink.next("band"), 0.1f, 4f), colors.Hi, 0.8f)
    } else if (variant == ButtonVariant.Destructive) {
        if (small) ink.blobFill(body, colors.Red, 0.97f) else ink.solidFill(roughPoly(body, ink.next("band"), 0.1f, 4f), colors.Red, 0.97f)
    }
    if (variant == ButtonVariant.Link) {
        val y = h / 2f + 16f * 0.56f
        ink.underline(w * 0.1f, y, w * 0.8f, "blue.fine")
    } else if (variant != ButtonVariant.Ghost) {
        ink.box(0f, 0f, w, h, outlinePen, corner = r, o = StrokeOpts(width = 1f))
    }
    if (pressed && enabled) {
        when (variant) {
            ButtonVariant.Ghost -> ink.highlight(6f, h * 0.22f, w - 12f, h * 0.56f)
            ButtonVariant.Link -> ink.underline(w * 0.06f, h / 2f + 16f * 0.56f + 0.5f, w * 0.88f, "blue.brush")
            ButtonVariant.Outline -> ink.wash(body, colors.Hi, 0.5f)
            else -> ink.poly(body, colors.Marker, if (variant == ButtonVariant.Destructive) 0.18f else 0.34f, BlendMode.Multiply)
        }
    }
    if (enabled && variant != ButtonVariant.Ghost && variant != ButtonVariant.Link) {
        // Looseleaf's "drop" line under the button (a hand-drawn contact shadow).
        val d = 3.6f + h / 40f
        val drop = Shapes.chain(
            listOf(Pt(r + d + 2f, h + d), Pt(w + d, h + d), Pt(w + d, r + d + 2f)),
            listOf(0.25f, -0.2f),
            max(2.5f, r + 1f),
            ink.next("drop"),
        )
        ink.stroke(drop, "ink.fine", StrokeOpts(width = 1.35f, simple = w > 360f, start = "soft", end = "soft", wobble = 0.25f))
    }
    scale(density, density, pivot = Offset.Zero) {
        drawInk(ink)
    }
}

private fun clampF(v: Float, a: Float, b: Float): Float = if (v < a) a else if (v > b) b else v

// ---------------------------------------------------------------------------------------------
// Badge (port of src/lib/ink/recipes/badge-ink.ts + components/ui/badge.tsx)
// ---------------------------------------------------------------------------------------------

@Composable
fun LLBadge(
    text: String,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Default,
    tone: Color = LL.Marker,
    seed: String = text,
) {
    val colors = LL
    Box(
        modifier = modifier
            .height(24.dp)
            .drawWithCache {
                val w = size.width / density
                val h = size.height / density
                val ink = Ink("badge|$seed", dark = colors.dark)
                val r = h / 2f
                val body = Geo.pillPoly(0.5f, 0.5f, w - 1f, h - 1f)
                if (variant == ButtonVariant.Default) {
                    ink.blobFill(body, tone, 0.9f)
                    ink.box(0f, 0f, w, h, "ink.fine", corner = r)
                } else if (variant == ButtonVariant.Secondary) {
                    ink.highlight(2f, h * 0.08f, w - 4f, h * 0.84f)
                } else if (variant == ButtonVariant.Destructive) {
                    ink.blobFill(body, colors.Red, 0.97f)
                    ink.box(0f, 0f, w, h, "redfelt", corner = r, o = StrokeOpts(width = 0.8f))
                } else {
                    ink.box(0f, 0f, w, h, "ink.fine", corner = r)
                }
                onDrawBehind {
                    scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
                }
            }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MementoTextStyles.BadgeLabel,
            color = when (variant) {
                ButtonVariant.Destructive -> colors.Slip
                ButtonVariant.Default -> colors.OnAccent
                else -> colors.Ink
            },
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Sticky note (Looseleaf <StickyNote>)
// ---------------------------------------------------------------------------------------------

@Composable
fun StickyNote(
    modifier: Modifier = Modifier,
    color: Stock = Stock.StickyYellow,
    tilt: Float? = null,
    seed: String = "sticky",
    tape: TapePlacement = TapePlacement.Top,
    content: @Composable BoxScope.() -> Unit,
) {
    Paper(
        modifier = modifier,
        stock = color,
        tilt = tilt ?: tiltFor(seed, color.tiltMax),
        tape = tape,
        seed = seed,
        shadow = ShadowKind.Sticky,
        content = content,
    )
}

// ---------------------------------------------------------------------------------------------
// Input / field frame (port of src/lib/ink/recipes/field-frame-ink.ts)
// ---------------------------------------------------------------------------------------------

@Composable
fun LLTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    textStyle: TextStyle = MementoTextStyles.ReadingBody,
    singleLine: Boolean = false,
    ruled: Boolean = false,
    lineHeight: Dp = 29.dp,
    seed: String = "field",
    cursorColor: Color = LL.Focus,
) {
    val colors = LL
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        textStyle = textStyle.copy(color = colors.Ink),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(cursorColor),
        interactionSource = interactionSource,
        modifier = modifier.drawWithCache {
            val w = size.width / density
            val h = size.height / density
            val frame = Ink("field|$seed", dark = colors.dark)
            val r = clampF(min(w, h) * 0.08f, 2f, 4f)
            val body = Geo.roundRectPoly(1.5f, 1.5f, w - 3f, h - 3f, r)
            frame.poly(body, colors.Slip, 0.7f, BlendMode.SrcOver)
            if (ruled) {
                val lh = lineHeight.value
                var y = 8f + lh * 0.74f
                while (y < h - 4f) {
                    frame.stroke(listOf(Pt(8f, y), Pt(w - 8f, y)), "pencil.fine", StrokeOpts(color = colors.RuleBlue, alpha = 0.9f, width = 1.05f, simple = true))
                    y += lh
                }
            }
            frame.box(0f, 0f, w, h, "pencil", corner = r, o = StrokeOpts(width = 1.15f))
            if (focused) frame.focusRing(0f, 0f, w, h, corner = r)
            onDrawBehind {
                scale(density, density, pivot = Offset.Zero) { drawInk(frame) }
            }
        }.padding(horizontal = 12.dp, vertical = 8.dp),
        decorationBox = { inner ->
            Box(contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(text = placeholder, style = textStyle, color = colors.PencilText)
                }
                inner()
            }
        },
    )
}

// ---------------------------------------------------------------------------------------------
// Checkbox (port of src/lib/ink/recipes/checkbox-ink.ts)
// ---------------------------------------------------------------------------------------------

@Composable
fun LLCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    seed: String = "check",
) {
    val colors = LL
    Box(
        modifier = modifier
            .size(20.dp)
            .drawWithCache {
                val s = size.minDimension / density
                val ink = Ink("checkbox|$seed", dark = colors.dark)
                val body = Geo.roundRectPoly(0f, 0f, s, s, clampF(s * 0.18f, 2f, 4f))
                ink.poly(body, colors.Slip, 0.85f, BlendMode.SrcOver)
                ink.box(0f, 0f, s, s, "ink", corner = clampF(s * 0.18f, 2f, 4f))
                if (checked) {
                    ink.blobFill(body, colors.Marker, 0.86f)
                    ink.check(s * 0.12f, -s * 0.1f, s * 1.02f, "ink")
                }
                onDrawBehind {
                    scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Checkbox,
                onClick = { onCheckedChange(!checked) },
            ),
    )
}

// ---------------------------------------------------------------------------------------------
// Switch (port of src/lib/ink/recipes/switch-ink.ts)
// ---------------------------------------------------------------------------------------------

@Composable
fun LLSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    seed: String = "switch",
) {
    val colors = LL
    val slide by animateFloatAsState(if (checked) 1f else 0f, label = "switch_slide")
    Box(
        modifier = modifier
            .height(24.dp)
            .width(44.dp)
            .drawWithCache {
                val w = size.width / density
                val h = size.height / density
                val ink = Ink("switch|$seed", dark = colors.dark)
                val r = h / 2f
                val body = Geo.pillPoly(0.5f, 0.5f, w - 1f, h - 1f)
                ink.poly(body, colors.Slip, 0.85f, BlendMode.SrcOver)
                if (checked) ink.solidFill(body, colors.Marker, 0.94f)
                val pts = ArrayList<Pt>()
                pts.add(Pt(w / 2f, 0.5f))
                fun end(cx: Float, a0: Float) {
                    for (i in 0..12) {
                        val a = a0 + (i / 12f) * PI.toFloat()
                        pts.add(Pt(cx + cos(a) * r, 0.5f + r + sin(a) * r))
                    }
                }
                end(w - 0.5f - r, -PI.toFloat() / 2f)
                end(0.5f + r, PI.toFloat() / 2f)
                pts.add(Pt(w / 2f + min(3f, w * 0.08f), 0.5f))
                ink.stroke(pts, "ink", StrokeOpts(simple = true, poly = true, wobble = 0.1f))
                onDrawBehind {
                    scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
                }
            }
            .then(if (onCheckedChange == null) Modifier else Modifier.toggleable(
                value = checked,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )),
    ) {
        // Thumb
        Box(
            modifier = Modifier
                .offset { androidx.compose.ui.unit.IntOffset((2.dp + 20.dp * slide).roundToPx(), 2.dp.roundToPx()) }
                .size(20.dp)
                .drawWithCache {
                    val d = size.minDimension / density
                    val c = d / 2f
                    val rad = c - 0.8f
                    val ink = Ink("thumb|$seed", dark = colors.dark)
                    val disc = List(24) { i ->
                        val a = (i / 24f) * 2f * PI.toFloat()
                        Pt(c + cos(a) * (rad + 0.4f), c + sin(a) * (rad + 0.4f))
                    }
                    ink.poly(disc, colors.Slip, 1f, BlendMode.SrcOver)
                    ink.loop(c, c, rad, rad, "ink", clean = true, o = StrokeOpts(simple = true))
                    onDrawBehind {
                        scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
                    }
                },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Separator (Looseleaf Separator)
// ---------------------------------------------------------------------------------------------

@Composable
fun LLSeparator(
    modifier: Modifier = Modifier,
    seed: String = "sep",
    alpha: Float = 0.25f,
) {
    val colors = LL
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.dp)
            .drawWithCache {
                val w = size.width / density
                val ink = Ink("sep|$seed", dark = colors.dark)
                val rng = ink.next("line")
                val pts = ArrayList<Pt>()
                for (i in 0..18) {
                    pts.add(Pt(w * i / 18f, 1f + rng.gauss(0f, 0.35f)))
                }
                ink.stroke(pts, "pencil", StrokeOpts(alpha = alpha, simple = true, wobble = 0.3f))
                onDrawBehind {
                    scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
                }
            },
    )
}

// ---------------------------------------------------------------------------------------------
// Index card (port of index-card.tsx + index-card-ink.ts)
// ---------------------------------------------------------------------------------------------

@Composable
fun IndexCard(
    modifier: Modifier = Modifier,
    flag: Color? = null,
    seed: String = "index",
    tilt: Float? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LL
    Paper(
        modifier = modifier,
        stock = Stock.Card,
        rules = RuleKind.Index,
        tilt = tilt ?: tiltFor(seed, 0.5f * 0.45f),
        seed = seed,
        shadow = ShadowKind.Card,
    ) {
        content()
        if (flag != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 15.dp, y = 58.dp)
                    .width(15.dp)
                    .height(42.dp)
                    .drawBehind {
                        val p = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(size.width - 3.dp.toPx(), 0f)
                            lineTo(size.width, size.height / 2f)
                            lineTo(size.width - 3.dp.toPx(), size.height)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(p, colors.Ink.copy(alpha = 0.18f))
                        drawPath(p, flag.copy(alpha = 0.92f))
                        drawPath(p, colors.Ink.copy(alpha = 0.28f), style = Stroke(width = 0.6.dp.toPx()))
                    },
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Input group (port of input-group.tsx + input-group-ink.ts)
// ---------------------------------------------------------------------------------------------

/** Draws the Looseleaf input-group frame (a rounded field frame with an optional rule edge). */
private fun DrawScope.drawInputGroupFrame(colors: PaperPalette, w: Float, h: Float, seed: String, focused: Boolean) {
    val frame = Ink("input-group|$seed", dark = colors.dark)
    val r = clampF(min(w, h) * 0.08f, 2f, 4f)
    val body = Geo.roundRectPoly(1.5f, 1.5f, w - 3f, h - 3f, r)
    frame.poly(body, colors.Slip, 0.7f, BlendMode.SrcOver)
    frame.box(0f, 0f, w, h, "pencil", corner = r, o = StrokeOpts(width = 1.15f))
    if (focused) frame.focusRing(0f, 0f, w, h, corner = r)
    scale(density, density, pivot = Offset.Zero) { drawInk(frame) }
}

/**
 * Looseleaf InputGroup: a hand-drawn field frame with a leading icon and optional trailing
 * addon (e.g. a clear button). The text control itself is borderless and handed to [inner].
 */
@Composable
fun LLInputGroup(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    textStyle: TextStyle = MementoTextStyles.ButtonLabel.copy(fontSize = 17.sp),
    seed: String = "input-group",
    height: Dp = 40.dp,
) {
    val colors = LL
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        textStyle = textStyle.copy(color = colors.Ink),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.Focus),
        interactionSource = interactionSource,
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .drawWithCache {
                        val w = size.width / density
                        val h = size.height / density
                        onDrawBehind { drawInputGroupFrame(colors, w, h, seed, focused) }
                    }
                    .padding(start = if (leadingIcon != null) 12.dp else 0.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingIcon != null) {
                    LooseleafIcon(name = leadingIcon, size = 20.dp, tint = colors.InkMuted)
                    Spacer(Modifier.width(10.dp))
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(text = placeholder, style = textStyle, color = colors.PencilText, maxLines = 1)
                    }
                    inner()
                }
                if (trailing != null) trailing()
            }
        },
    )
}

// ---------------------------------------------------------------------------------------------
// Alert dialog (port of alert-dialog.tsx + alert-dialog-ink.ts)
// ---------------------------------------------------------------------------------------------

/**
 * Looseleaf AlertDialog: a paper sheet on a dim overlay with a paper-neutral or destructive
 * confirmation. `tone="danger"` follows the library by taping the sheet's top corners with
 * striped washi tape; the title/description sit in the paper, the actions are Looseleaf buttons.
 */
@Composable
fun LLDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dialogTestTag: String? = null,
    seed: String = "dialog",
    stock: Stock = Stock.Paper,
    dangerTape: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Paper(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (dialogTestTag != null) Modifier.testTag(dialogTestTag) else Modifier)
                    .then(modifier),
                stock = stock,
                seed = seed,
                tilt = tiltFor(seed, 0.4f),
                shadow = ShadowKind.Paper,
            ) {
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp), content = content)
                if (dangerTape) {
                    Tape(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = (-20).dp, y = (-8).dp),
                        length = 68.dp,
                        height = 20.dp,
                        angle = -38f,
                        seed = "$seed|hz-a",
                    )
                    Tape(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 20.dp, y = (-8).dp),
                        length = 68.dp,
                        height = 20.dp,
                        angle = 36f,
                        seed = "$seed|hz-b",
                    )
                }
            }
        }
    }
}

/**
 * Looseleaf AlertDialog: a paper sheet on a dim overlay with a paper-neutral or destructive
 * confirmation. `tone="danger"` follows the library by taping the sheet's top corners with
 * striped washi tape; the title/description sit in the paper, the actions are Looseleaf buttons.
 */
@Composable
fun LLAlertDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
    dialogTestTag: String? = null,
    confirmTestTag: String? = null,
    seed: String = "dialog",
) {
    val colors = LL
    LLDialog(
        onDismiss = onDismiss,
        dialogTestTag = dialogTestTag,
        seed = seed,
        dangerTape = danger,
    ) {
        Text(
            text = title,
            style = MementoTextStyles.SectionTitle,
            color = colors.Ink,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = message,
            style = MementoTextStyles.PoeticBody.copy(fontSize = 15.sp, lineHeight = 23.sp),
            color = colors.InkSoft,
        )
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LLButton(
                text = dismissText,
                onClick = onDismiss,
                variant = ButtonVariant.Ghost,
                size = ButtonSize.Sm,
                seed = "$seed-dismiss",
            )
            Spacer(Modifier.width(8.dp))
            LLButton(
                text = confirmText,
                onClick = onConfirm,
                variant = if (danger) ButtonVariant.Destructive else ButtonVariant.Default,
                size = ButtonSize.Sm,
                seed = "$seed-confirm",
                modifier = if (confirmTestTag != null) Modifier.testTag(confirmTestTag) else Modifier,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Radio (port of src/lib/ink/recipes/radio-group-ink.ts)
// ---------------------------------------------------------------------------------------------

@Composable
fun LLRadio(
    selected: Boolean,
    modifier: Modifier = Modifier,
    seed: String = "radio",
) {
    val colors = LL
    Box(
        modifier = modifier
            .size(22.dp)
            .drawWithCache {
                val s = size.minDimension / density
                val c = s / 2f
                val r = s / 2f - 1f
                val ink = Ink("radio|$seed|$selected", dark = colors.dark)
                val disc = List(24) { i ->
                    val a = (i / 24f) * 2f * PI.toFloat()
                    Pt(c + cos(a) * r, c + sin(a) * r)
                }
                ink.poly(disc, colors.Slip, 0.85f, BlendMode.SrcOver)
                if (selected) {
                    val dotR = clampF(r * 0.68f, 2.6f, 14f)
                    val dot = List(20) { i ->
                        val a = (i / 20f) * 2f * PI.toFloat()
                        Pt(c + cos(a) * dotR, c + sin(a) * dotR)
                    }
                    ink.blobFill(dot, colors.Marker, 0.88f)
                }
                ink.loop(c, c, r, r, "ink", clean = true, o = StrokeOpts(width = 1.1f, simple = true))
                onDrawBehind {
                    scale(density, density, pivot = Offset.Zero) { drawInk(ink) }
                }
            },
    )
}
