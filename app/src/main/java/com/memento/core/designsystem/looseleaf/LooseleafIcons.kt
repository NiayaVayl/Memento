package com.memento.core.designsystem.looseleaf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.memento.app.R
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Looseleaf icon set (ported from `src/lib/ink/art/icons/`, MIT).
 *
 * Each icon is defined on a 24x24 grid as a list of parts:
 *  - `s` stroke (path + optional weight multiplier + optional hand hints)
 *  - `f` fill (path; colour "acc" = accent fill, skipped in the UI tone exactly like the original)
 *  - `d` dot (x, y, radius)
 * The path DSL is Looseleaf's own: M/L/Q/C (SVG-like), O (wobbly circle), E (elliptical arc), Z.
 * Rendering runs through the same seeded RNG + pen engine as [Ink], so the icons wobble like
 * hand-drawn ink and stay stable across recompositions.
 */
data class IconPart(val kind: Char, val d: String = "", val x: Float = 0f, val y: Float = 0f, val r: Float = 0f, val weight: Float = 1f, val accent: Boolean = false)

data class IconDef(val parts: List<IconPart>, val grid: Int = 24, val mirror: Boolean = false)

object LooseleafIcons {
    private fun s(d: String, w: Float = 1f) = IconPart('s', d, weight = w)
    private fun f(d: String, accent: Boolean = false) = IconPart('f', d, accent = accent)
    private fun dot(x: Float, y: Float, r: Float) = IconPart('d', x = x, y = y, r = r)

    val defs: Map<String, IconDef> = mapOf(
        "mic" to IconDef(listOf(
            s("M9.1 7.2 Q9 3 12 3 Q15 3 14.9 7.2 L14.9 10.6 Q15 14.2 12 14.2 Q9 14.3 9.1 10.6 Z", 1.15f),
            s("M10.9 6.6 L13.1 6.5 M10.8 9.2 L13.2 9.3", 0.7f),
            s("M5.3 10.6 L5.4 11.6 Q5.5 17.6 12 17.6 Q18.6 17.6 18.6 11.4 L18.5 10.4", 1.05f),
            s("M12 17.8 L12.1 21.1 M8.4 21.4 L15.7 21.2", 1.05f),
        ), mirror = true),
        "search" to IconDef(listOf(
            s("O 10.4 10.4 6.7"),
            s("M15 14.9 L20.9 20.8", 1.4f),
        )),
        "settings-2" to IconDef(listOf(
            s("O 7.1 7.4 2.8 O 17.1 16.9 2.6", 0.95f),
            s("M9.6 7.5 L20.9 7 M3.2 17.2 L14.6 16.8", 1.05f),
        ), mirror = true),
        "rotate-ccw-clock" to IconDef(listOf(
            s("M3.9 8.6 L6 6.65 E 12.4 12.4 8.6 8.6 222 512"),
            s("M3.6 3.6 L3.7 8.4 L8.5 8.6", 1.1f),
            s("M12.5 8 L12.4 12.6 L15.5 14.5", 0.9f),
        )),
        "arrow-left" to IconDef(listOf(
            s("M19.8 11.8 Q11.9 12.7 3.9 12.2", 1.09f),
            s("M10.5 6.3 L4 12 L11 18", 1.15f),
        )),
        "copy" to IconDef(listOf(
            s("M9.4 9.1 L20.3 8.8 L20.5 20.2 L9.2 20.5 Z"),
            s("M14.9 8.2 L14.7 4.1 L3.9 4.3 L3.7 15.1 L8.4 15", 0.95f),
        )),
        "trash" to IconDef(listOf(
            s("M3.9 6.7 L20.2 6.3"),
            s("M9.2 6.3 L9.5 4.1 L14.6 3.9 L14.8 6.2", 0.95f),
            s("M5.9 7 L7 19.6 Q7.1 20.6 8.2 20.6 L15.9 20.5 Q17 20.4 17.1 19.4 L18.3 6.8"),
            s("M9.9 10.9 L10.1 16.2 M14 10.2 L13.8 17.3", 0.85f),
        ), mirror = true),
        "circle-play" to IconDef(listOf(
            s("O 12 12.1 9.4", 1.1f),
            s("M10.1 7.9 L16 11.6 M16.1 12.4 L10.2 16.3 M9.8 16 L10.4 7.6", 1.15f),
        )),
        "play" to IconDef(listOf(
            s("M6.3 3.2 L19.8 11.5 M19.9 12.5 L6.4 21 M6 20.6 L6.7 2.6", 1.15f),
        )),
        "square" to IconDef(listOf(
            s("M3.7 5.4 L18.8 4.8 Q20.1 4.8 20.1 6.2 L20.3 20.2", 1.05f),
            s("M4.4 3.9 L4.1 18.8 Q4.1 20.3 5.6 20.4 L20.6 20.7", 1.05f),
        ), mirror = true),
        "check" to IconDef(listOf(
            s("M4.6 12.5 Q7.2 14.1 9.6 17.6 Q13.7 10.3 20.2 5.8", 1.15f),
        )),
        "x" to IconDef(listOf(
            s("M6.2 5.4 Q12.6 11.8 18.8 18.9", 1.12f),
            s("M17.9 4.7 Q11.6 12.3 6.4 19.3", 1.15f),
        ), mirror = true),
        "plus" to IconDef(listOf(
            s("M11.8 4.5 Q12.3 12 12.5 19.7", 1.25f),
            s("M4.4 13.2 Q12 12.5 19.8 12.1", 1.25f),
        ), mirror = true),
        "sparkles" to IconDef(listOf(
            s("M10.4 5 Q11.5 11.3 18.2 12.6 Q11.6 14.2 10.2 21 Q9.2 14.4 2.8 13.1 Q9.6 11.7 10.4 5 Z"),
            s("M18.6 2.9 L18.7 7.5 M16.3 5.2 L20.9 5.1", 0.9f),
            s("M19.9 16.4 L19.8 20.2 M18 18.3 L21.7 18.4", 0.9f),
        )),
        "loader-circle" to IconDef(listOf(
            s("E 12 12.1 8.5 8.4 -25 250", 1.1f),
        )),
        "clock" to IconDef(listOf(
            s("O 12.1 12.2 8.9"),
            s("M11.7 12.8 L14.3 7.5 M11.7 12.8 L15.4 15.1"),
            s("M11.6 5.7 L11.7 6.9", 0.8f),
        )),
        "audio-lines" to IconDef(listOf(
            s("M4.4 8.8 L4.6 15.4 M8.3 5.4 L8.6 18.6", 1.2f),
            s("M12.4 20.7 L12.2 3.2", 1.25f),
            s("M16.3 10.4 L16.4 13.6 M20.2 7.2 L20.3 16.6", 1.2f),
        ), mirror = true),
        "audio-waveform" to IconDef(listOf(
            s("M2.8 12.2 C3.1 11.8 3.8 9 4.5 9.6 C5.2 10.2 6.1 16.6 7 15.6 C8 14.6 9.2 3.3 10.2 3.8 C11.2 4.3 12 17.8 12.9 18.6 C13.8 19.4 14.6 9.1 15.4 8.4 C16.2 7.7 16.9 13.8 17.6 14.2 C18.3 14.6 18.9 11.4 19.5 11 C20.1 10.7 20.9 11.9 21.2 12.1", 1.15f),
        ), mirror = true),
        "file-text" to IconDef(listOf(
            s("M13.5 2.8 L6 3 L5.8 21 L18.3 20.8 L18.6 8.9 Z"),
            s("M13.8 2.6 L14.1 8.6 L19.4 8.8", 0.95f),
            s("M9.2 12.4 L15.6 12.3 M9.1 15.6 L14.8 15.5 M9.2 18.7 L11.9 18.6", 0.85f),
        )),
        "circle-check" to IconDef(listOf(
            s("M20 8.5 C21.4 11.5 20.8 15.1 18.6 17.6 C16.4 20.1 12.9 21.1 9.6 20.2 C6.4 19.3 4 16.7 3.5 13.4 C3 10.2 4.4 7 7.1 5.1 C9.9 3.3 13.4 3.2 16.3 4.8", 1f),
            s("M7.6 12.6 Q9.3 13.9 10.8 15.9 Q14.6 10.4 20.8 5", 1.25f),
        )),
        "circle-x" to IconDef(listOf(
            s("M6.6 5.2 C9.8 2.8 14.4 3 17.5 5.5 C20.7 8.1 21.5 12.4 19.7 15.9 C17.8 19.4 13.7 21.1 9.8 20 C5.9 19 3.3 15.4 3.5 11.5 C3.7 7.7 6.7 4.5 10.6 3.9", 1f),
            s("M8.4 8.6 Q12.1 12.2 15.8 15.9 M15.8 8.4 Q12 12.3 8.4 16", 1.1f),
        ), mirror = true),
        "square-check" to IconDef(listOf(
            s("M4.3 5.6 L4.0 19.6 Q12 20.4 19.5 19.7 L19.9 11.6", 1f),
            s("M2.9 5.3 Q9 4.6 14.8 5", 1f),
            s("M7 11.8 Q8.9 13 10.3 15.4 Q15 9.4 21.3 3.7", 1.25f),
        )),
        "circle-dot" to IconDef(listOf(
            s("M5.7 6 C8.6 3.1 13.2 2.6 16.7 4.7 C20.2 6.9 21.6 11.2 20.1 15 C18.6 18.8 14.6 21.1 10.5 20.4 C6.5 19.8 3.5 16.4 3.4 12.3 C3.2 8.3 6 4.8 10 3.8", 1.05f),
            dot(12.3f, 11.7f, 3.1f),
        ), mirror = true),
    )
}

/** Parses Looseleaf's icon path DSL into polylines. */
internal data class DslSub(val pts: List<Pt>, val closed: Boolean, val anchor: BooleanArray)

internal object Dsl {
    private val tokenRe = Regex("[MLlQCOEZ]|-?\\d*\\.?\\d+(?:e-?\\d+)?")

    fun parse(d: String, step: Float = 0.6f, rnd: Rng): List<DslSub> {
        val tok = tokenRe.findAll(d).map { it.value }.toList()
        val subs = ArrayList<DslSub>()
        var pts = ArrayList<Pt>()
        var anchor = ArrayList<Boolean>()
        var closed = false
        var cx = 0f; var cy = 0f; var sx = 0f; var sy = 0f
        var i = 0
        fun isNum(): Boolean = i < tok.size && !(tok[i].length == 1 && tok[i][0] in "MLlQCOEZ")
        fun num(): Float = tok[i++].toFloat()
        fun push(x: Float, y: Float, a: Boolean) {
            pts.add(Pt(x, y)); anchor.add(a); cx = x; cy = y
        }
        fun flush() {
            if (pts.isNotEmpty()) subs.add(DslSub(pts.toList(), closed, anchor.toBooleanArray()))
            pts = ArrayList(); anchor = ArrayList(); closed = false
        }
        while (i < tok.size) {
            val c = tok[i++]
            when (c) {
                "M" -> {
                    flush()
                    sx = num(); sy = num(); push(sx, sy, true)
                    while (isNum()) { val x = num(); val y = num(); push(x, y, true) }
                }
                "L" -> while (isNum()) { val x = num(); val y = num(); push(x, y, true) }
                "l" -> while (isNum()) { val dx = num(); val dy = num(); push(cx + dx, cy + dy, true) }
                "Q" -> while (isNum()) {
                    val x1 = num(); val y1 = num(); val x2 = num(); val y2 = num()
                    val x0 = cx; val y0 = cy
                    val n = max(3, ceil(hypot(x2 - x0, y2 - y0) / step).toInt())
                    for (k in 1..n) {
                        val t = k.toFloat() / n; val u = 1f - t
                        push(u * u * x0 + 2f * u * t * x1 + t * t * x2, u * u * y0 + 2f * u * t * y1 + t * t * y2, k == n)
                    }
                }
                "C" -> while (isNum()) {
                    val x1 = num(); val y1 = num(); val x2 = num(); val y2 = num(); val x3 = num(); val y3 = num()
                    val x0 = cx; val y0 = cy
                    val n = max(4, ceil((hypot(x1 - x0, y1 - y0) + hypot(x2 - x1, y2 - y1) + hypot(x3 - x2, y3 - y2)) / step).toInt())
                    for (k in 1..n) {
                        val t = k.toFloat() / n; val u = 1f - t
                        push(
                            u * u * u * x0 + 3f * u * u * t * x1 + 3f * u * t * t * x2 + t * t * t * x3,
                            u * u * u * y0 + 3f * u * u * t * y1 + 3f * u * t * t * y2 + t * t * t * y3,
                            k == n,
                        )
                    }
                }
                "O" -> {
                    val ox = num(); val oy = num(); val rx = num(); val ry = if (isNum()) num() else rx
                    flush()
                    val n = max(20, ceil(((rx + ry) * PI.toFloat() * 1.1f) / step).toInt())
                    val a0 = -2.3f + (rnd.next() - 0.5f) * 0.7f
                    for (k in 0..n) {
                        val a = a0 + (k.toFloat() / n) * 2f * PI.toFloat() * 1.09f
                        val kk = 1f + 0.02f * sin(2f * a)
                        push(ox + cos(a) * rx * kk, oy + sin(a) * ry * kk, false)
                    }
                    closed = true
                    sx = pts.firstOrNull()?.x ?: ox; sy = pts.firstOrNull()?.y ?: oy
                }
                "E" -> {
                    val ox = num(); val oy = num(); val rx = num(); val ry = num()
                    val a0 = num() * PI.toFloat() / 180f
                    val a1 = num() * PI.toFloat() / 180f
                    val ax = ox + cos(a0) * rx
                    val ay = oy + sin(a0) * ry
                    if (pts.isEmpty() || hypot(ax - cx, ay - cy) > 0.8f) flush()
                    val n = max(6, ceil((kotlin.math.abs(a1 - a0) * max(rx, ry)) / step).toInt())
                    for (k in 0..n) {
                        val a = a0 + ((a1 - a0) * k) / n
                        push(ox + cos(a) * rx, oy + sin(a) * ry, k == 0 || k == n)
                    }
                }
                "Z" -> {
                    if (pts.size > 2) {
                        val first = pts[0]
                        val look = pts[min(3, pts.size - 1)]
                        val dl = hypot(look.x - first.x, look.y - first.y).let { if (it == 0f) 1f else it }
                        val ux = (look.x - first.x) / dl
                        val uy = (look.y - first.y) / dl
                        val ov = 0.9f + rnd.next() * 1.0f
                        push(sx, sy, false)
                        push(sx + ux * ov * 0.5f - uy * 0.2f, sy + uy * ov * 0.5f + ux * 0.2f, false)
                        push(sx + ux * ov - uy * 0.45f, sy + uy * ov + ux * 0.45f, false)
                        closed = true
                    }
                }
            }
        }
        flush()
        return subs
    }
}

/** Renders a Looseleaf icon through the ink engine, matching drawSkeleton (tone "ui"). */
@Composable
fun LooseleafIcon(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LL.Ink,
    accent: Color = Color(0xFFF8DC4C),
) {
    val asset = when (name) {
        "mic" -> R.drawable.ic_mic
        "arrow-left" -> R.drawable.ic_arrow_back
        "search" -> R.drawable.ic_search
        "settings-2" -> R.drawable.ic_settings
        "rotate-ccw-clock" -> R.drawable.ic_history
        "copy" -> R.drawable.ic_copy
        "trash" -> R.drawable.ic_delete
        "x" -> R.drawable.ic_close
        else -> null
    }
    if (asset != null) {
        androidx.compose.material3.Icon(
            androidx.compose.ui.res.painterResource(asset), null, modifier.size(size), tint,
        )
        return
    }
    val def = LooseleafIcons.defs[name] ?: LooseleafIcons.defs.getValue("file-text")
    val px = size.value
    val ink = remember(name, px, tint, accent) {
        buildIconInk(name, def, px, tint, accent)
    }
    Canvas(modifier = modifier.size(size)) {
        scale(density, density, pivot = Offset.Zero) {
            drawInk(ink)
        }
    }
}

private fun buildIconInk(name: String, def: IconDef, px: Float, tint: Color, accent: Color): Ink {
    val ink = Ink("icon|$name|$px", calm = false)
    val k = px / def.grid
    val nib = max(1.45f, min(3.4f, px * 0.068f)) * if (px <= 20f) 1.12f else 1f
    val sPen = dayPens.get("ink.fine").copy(color = tint, step = if (px <= 40f) 0.7f else 1.2f)
    val penW = sPen.w
    val root = ink.rootRng.fork("skel")
    val cornerR = nib * 0.55f
    val amp = clampF(px * 0.002f, 0.04f, 0.22f)
    def.parts.forEachIndexed { index, part ->
        val pr = root.fork("p$index")
        when (part.kind) {
            'f' -> {
                val colour = if (part.accent) accent else tint
                Dsl.parse(part.d, 0.5f, pr).filter { it.pts.size > 2 }.forEachIndexed { pi, sub ->
                    val px2 = wander(sub.pts, pr.fork("w$pi"), k, amp)
                    ink.poly(roughPoly(px2, pr.fork("r$pi"), 0.1f, 4f), colour, 0.9f, androidx.compose.ui.graphics.BlendMode.Multiply)
                }
            }
            's' -> {
                Dsl.parse(part.d, max(0.35f, 0.9f / k), pr).forEachIndexed { si, sub ->
                    if (sub.pts.size < 2) return@forEachIndexed
                    val r = pr.fork("s$si")
                    val px2 = wander(sub.pts, r.fork("w"), k, amp)
                    val pts = roundCorners(px2, sub.anchor, cornerR)
                    val w = (nib * part.weight) / penW
                    ink.stroke(pts, sPen, StrokeOpts(width = w, alpha = 1f, wobble = 0.12f, speed = 1f, dry = 0f, start = "soft", end = "soft", poly = true))
                }
            }
            'd' -> {
                val rr = max(part.r * k, nib * 0.62f)
                ink.dot(part.x * k, part.y * k, rr, "ink", StrokeOpts(color = tint))
            }
        }
    }
    return ink
}

private fun min3(a: Float, b: Float, c: Float): Float = minOf(a, b, c)
private fun clampF(v: Float, a: Float, b: Float): Float = if (v < a) a else if (v > b) b else v

private fun wander(pts: List<Pt>, rng: Rng, k: Float, amp: Float): List<Pt> {
    var l = 20f
    for (i in 1 until pts.size) l += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y) * k
    val nx = noise1(rng.fork("x"), l, 7f * k)
    val ny = noise1(rng.fork("y"), l, 7f * k)
    val ox = rng.gauss(0f, amp * 0.6f)
    val oy = rng.gauss(0f, amp * 0.6f)
    var s = 0f
    return pts.mapIndexed { i, p ->
        if (i > 0) s += hypot(p.x - pts[i - 1].x, p.y - pts[i - 1].y) * k
        Pt(p.x * k + ox + nx(s) * amp, p.y * k + oy + ny(s) * amp)
    }
}

private fun roundCorners(pts: List<Pt>, anchor: BooleanArray, r: Float): List<Pt> {
    if (pts.size < 3 || r < 0.2f) return pts
    val out = ArrayList<Pt>()
    out.add(pts[0])
    for (i in 1 until pts.size - 1) {
        val a = pts[i - 1]; val b = pts[i]; val c = pts[i + 1]
        if (!anchor.getOrElse(i) { false }) { out.add(b); continue }
        val l1 = hypot(b.x - a.x, b.y - a.y)
        val l2 = hypot(c.x - b.x, c.y - b.y)
        if (l1 < r * 1.6f || l2 < r * 1.6f) { out.add(b); continue }
        val cosv = ((b.x - a.x) * (c.x - b.x) + (b.y - a.y) * (c.y - b.y)) / (l1 * l2)
        if (cosv > 0.85f) { out.add(b); continue }
        val rr = minOf(r, l1 * 0.4f, l2 * 0.4f)
        val p1 = Pt(b.x + ((a.x - b.x) / l1) * rr, b.y + ((a.y - b.y) / l1) * rr)
        val p2 = Pt(b.x + ((c.x - b.x) / l2) * rr, b.y + ((c.y - b.y) / l2) * rr)
        for (t in 0..4) {
            val u = t / 4f; val v = 1f - u
            out.add(Pt(v * v * p1.x + 2f * u * v * b.x + u * u * p2.x, v * v * p1.y + 2f * u * v * b.y + u * u * p2.y))
        }
    }
    out.add(pts.last())
    return out
}
