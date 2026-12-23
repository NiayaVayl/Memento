package com.memento.core.designsystem.looseleaf

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.memento.core.designsystem.component.glass
import com.memento.core.designsystem.component.skyline
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.core.designsystem.theme.PaperPalette
import kotlin.math.max
import kotlin.math.min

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
// Keep the existing sheet API while the experimental theme uses a shared glass surface.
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
    Box(modifier.glass(), content = content)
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
fun Modifier.desk(): Modifier = skyline()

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
    val paint = when (variant) {
        ButtonVariant.Default -> colors.Marker
        ButtonVariant.Destructive -> colors.Red
        ButtonVariant.Secondary -> colors.Hi
        ButtonVariant.Outline -> colors.Paper
        else -> if (pressed) colors.Ink.copy(.09f) else Color.Transparent
    }
    drawRoundRect(paint, cornerRadius = CornerRadius(size.height / 2))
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
    val active = LL.MarkerText
    androidx.compose.material3.Switch(
        checked = checked, onCheckedChange = onCheckedChange, modifier = modifier,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedTrackColor = active, checkedThumbColor = LL.Paper,
            uncheckedThumbColor = LL.PencilText, uncheckedTrackColor = LL.PaperShade,
            uncheckedBorderColor = LL.Divider,
        ),
    )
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
    Box(modifier.fillMaxWidth().height(1.dp).background(LL.Divider.copy(alpha = alpha * .45f)))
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
                    .glass(18.dp)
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
    androidx.compose.material3.RadioButton(
        selected, onClick = null, modifier = modifier,
        colors = androidx.compose.material3.RadioButtonDefaults.colors(
            selectedColor = LL.MarkerText, unselectedColor = LL.PencilText,
        ),
    )
}
