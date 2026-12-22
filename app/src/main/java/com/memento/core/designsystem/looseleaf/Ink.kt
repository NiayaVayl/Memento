package com.memento.core.designsystem.looseleaf

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A Kotlin/Compose port of the Looseleaf ink engine
 * (https://github.com/kevintngo/looseleaf, MIT). The original is TypeScript/SVG; this file keeps
 * the same algorithms — seeded RNG, noise, spline/resample, pen stroke ribbons, wobble shapes,
 * fills and the layered [Ink] builder — and emits Compose draw operations instead of SVG markup.
 * Seed strings produce the same numbers as the original, so component shapes match the library.
 */

// ---------------------------------------------------------------------------------------------
// Points and geometry helpers
// ---------------------------------------------------------------------------------------------

data class Pt(val x: Float, val y: Float)

internal fun mix(a: Pt, b: Pt, t: Float): Pt = Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
internal fun clamp(v: Float, a: Float, b: Float): Float = if (v < a) a else if (v > b) b else v
internal fun smooth(t: Float): Float = if (t <= 0f) 0f else if (t >= 1f) 1f else t * t * (3f - 2f * t)

object Geo {
    fun seg(x1: Float, y1: Float, x2: Float, y2: Float, bow: Float = 0f, cnt: Int = 8): List<Pt> {
        val dx = x2 - x1
        val dy = y2 - y1
        val len = hypot(dx, dy).let { if (it == 0f) 1f else it }
        val nx = -dy / len
        val ny = dx / len
        val out = ArrayList<Pt>(cnt + 1)
        for (i in 0..cnt) {
            val t = i.toFloat() / cnt
            val b = bow * sin(PI.toFloat() * t)
            out.add(Pt(x1 + dx * t + nx * b, y1 + dy * t + ny * b))
        }
        return out
    }

    fun densify(pts: List<Pt>, step: Float = 1.5f): List<Pt> {
        if (pts.isEmpty()) return pts
        val out = ArrayList<Pt>(pts.size * 2)
        out.add(pts[0])
        for (i in 1 until pts.size) {
            val a = pts[i - 1]
            val b = pts[i]
            val c = max(1, ceil(hypot(b.x - a.x, b.y - a.y) / step).toInt())
            for (k in 1..c) out.add(mix(a, b, k.toFloat() / c))
        }
        return out
    }

    /** Catmull-Rom style spline through the points (same construction as Looseleaf's spline). */
    fun spline(pts: List<Pt>, step: Float = 1.5f): List<Pt> {
        if (pts.size < 3) return densify(pts, step)
        val out = ArrayList<Pt>()
        val first = pts[0]
        val second = pts[1]
        val last = pts[pts.size - 1]
        val prev = pts[pts.size - 2]
        val p = ArrayList<Pt>(pts.size + 2)
        p.add(Pt(first.x - (second.x - first.x), first.y - (second.y - first.y)))
        p.addAll(pts)
        p.add(Pt(last.x + (last.x - prev.x), last.y + (last.y - prev.y)))
        for (i in 1 until p.size - 2) {
            val p0 = p[i - 1]
            val p1 = p[i]
            val p2 = p[i + 1]
            val p3 = p[i + 2]
            val d01 = max(1e-3f, hypot(p1.x - p0.x, p1.y - p0.y).pow(0.5f))
            val d12 = max(1e-3f, hypot(p2.x - p1.x, p2.y - p1.y).pow(0.5f))
            val d23 = max(1e-3f, hypot(p3.x - p2.x, p3.y - p2.y).pow(0.5f))
            val cnt = max(2, ceil(hypot(p2.x - p1.x, p2.y - p1.y) / step).toInt())
            val t1 = d01
            val t2 = d01 + d12
            val t3 = d01 + d12 + d23
            for (k in 0 until cnt) {
                val u = t1 + (t2 - t1) * (k.toFloat() / cnt)
                val a1 = mix(p0, p1, u / t1)
                val a2 = mix(p1, p2, (u - t1) / (t2 - t1))
                val a3 = mix(p2, p3, (u - t2) / (t3 - t2))
                val b1 = mix(a1, a2, u / t2)
                val b2 = mix(a2, a3, (u - t1) / (t3 - t1))
                out.add(mix(b1, b2, (u - t1) / (t2 - t1)))
            }
        }
        out.add(Pt(last.x, last.y))
        return out
    }

    class Resampled(val x: FloatArray, val y: FloatArray, val s: FloatArray, val l: Float)

    fun resample(p: List<Pt>, step: Float): Resampled {
        val cum = FloatArray(p.size)
        for (i in 1 until p.size) {
            cum[i] = cum[i - 1] + hypot(p[i].x - p[i - 1].x, p[i].y - p[i - 1].y)
        }
        val l = cum[cum.size - 1]
        val cnt = max(2, (l / step).roundToIntSafe() + 1)
        val x = FloatArray(cnt)
        val y = FloatArray(cnt)
        val s = FloatArray(cnt)
        var j = 0
        for (i in 0 until cnt) {
            val si = l * i / (cnt - 1)
            while (j < p.size - 2 && cum[j + 1] < si) j++
            val segLen = (cum[j + 1] - cum[j]).let { if (it == 0f) 1f else it }
            val t = clamp((si - cum[j]) / segLen, 0f, 1f)
            val a = p[j]
            val b = p[min(j + 1, p.size - 1)]
            x[i] = a.x + (b.x - a.x) * t
            y[i] = a.y + (b.y - a.y) * t
            s[i] = si
        }
        return Resampled(x, y, s, l)
    }

    private fun Float.roundToIntSafe(): Int = if (this.isFinite()) kotlin.math.round(this).toInt() else 0

    fun densifyClosed(pts: List<Pt>, step: Float = 4f): List<Pt> {
        val out = ArrayList<Pt>()
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[(i + 1) % pts.size]
            val c = max(1, ceil(hypot(b.x - a.x, b.y - a.y) / step).toInt())
            for (k in 0 until c) out.add(Pt(a.x + (b.x - a.x) * k / c, a.y + (b.y - a.y) * k / c))
        }
        return out
    }

    fun area(pts: List<Pt>): Float {
        var a = 0f
        for (i in pts.indices) {
            val p = pts[i]
            val q = pts[(i + 1) % pts.size]
            a += p.x * q.y - q.x * p.y
        }
        return a / 2f
    }

    fun centroid(pts: List<Pt>): Pt {
        var a = 0f
        var cx = 0f
        var cy = 0f
        for (i in pts.indices) {
            val p = pts[i]
            val q = pts[(i + 1) % pts.size]
            val c = p.x * q.y - q.x * p.y
            a += c
            cx += (p.x + q.x) * c
            cy += (p.y + q.y) * c
        }
        if (kotlin.math.abs(a) < 1e-6f) {
            var x0 = Float.MAX_VALUE; var y0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
            for (p in pts) { x0 = min(x0, p.x); y0 = min(y0, p.y); x1 = max(x1, p.x); y1 = max(y1, p.y) }
            return Pt((x0 + x1) / 2f, (y0 + y1) / 2f)
        }
        return Pt(cx / (3f * a), cy / (3f * a))
    }

    fun roundRectPoly(x: Float, y: Float, w: Float, h: Float, r0: Float = 0f, per: Int = 5): List<Pt> {
        val r = min(r0, min(w / 2f, h / 2f))
        if (r < 0.3f) return listOf(Pt(x, y), Pt(x + w, y), Pt(x + w, y + h), Pt(x, y + h))
        val pts = ArrayList<Pt>()
        fun arc(cx: Float, cy: Float, a0: Float) {
            for (i in 0..per) {
                val a = a0 + (i.toFloat() / per) * (PI.toFloat() / 2f)
                pts.add(Pt(cx + cos(a) * r, cy + sin(a) * r))
            }
        }
        arc(x + w - r, y + r, -PI.toFloat() / 2f)
        arc(x + w - r, y + h - r, 0f)
        arc(x + r, y + h - r, PI.toFloat() / 2f)
        arc(x + r, y + r, PI.toFloat())
        return pts
    }

    fun pillPoly(x: Float, y: Float, w: Float, h: Float, per: Int = 7): List<Pt> =
        roundRectPoly(x, y, w, h, h / 2f, per)

    fun wobblePoly(pts: List<Pt>, rng: Rng, amp: Float, wl: Float = 24f): List<Pt> {
        val m = pts.size
        val cum = FloatArray(m + 1)
        for (i in 1..m) {
            val a = pts[i - 1]
            val b = pts[i % m]
            cum[i] = cum[i - 1] + hypot(b.x - a.x, b.y - a.y)
        }
        val f = noise1(rng, cum[m], wl)
        val g = noise1(rng, cum[m], wl * 0.3f)
        val sg = if (area(pts) >= 0f) 1f else -1f
        val out = ArrayList<Pt>(m)
        for (i in 0 until m) {
            val p = pts[i]
            val a = pts[(i + m - 1) % m]
            val b = pts[(i + 1) % m]
            val tx = b.x - a.x
            val ty = b.y - a.y
            val l = hypot(tx, ty).let { if (it == 0f) 1f else it }
            val off = amp * (f(cum[i]) + 0.3f * g(cum[i]))
            out.add(Pt(p.x + (ty / l) * off * sg, p.y - (tx / l) * off * sg))
        }
        return out
    }

    fun offsetPoly(pts: List<Pt>, d: Float): List<Pt> {
        // Inset/outset by scaling around the centroid; used only for soft wash fills.
        val c = centroid(pts)
        var maxR = 0f
        for (p in pts) maxR = max(maxR, hypot(p.x - c.x, p.y - c.y))
        if (maxR < 0.001f) return pts
        val k = ((maxR + d) / maxR).coerceAtLeast(0.2f)
        return pts.map { Pt(c.x + (it.x - c.x) * k, c.y + (it.y - c.y) * k) }
    }
}

private fun Float.roundToIntSafe(): Int = if (this.isFinite()) kotlin.math.round(this).toInt() else 0

/** Smooth closed path through midpoints of the polygon (Looseleaf's `smoothClosed`). */
internal fun smoothClosedPath(pts: List<Pt>): Path {
    val path = Path()
    val m = pts.size
    if (m < 3) return path
    val first = pts[0]
    val last = pts[m - 1]
    path.moveTo((last.x + first.x) / 2f, (last.y + first.y) / 2f)
    for (i in 0 until m) {
        val a = pts[i]
        val b = pts[(i + 1) % m]
        path.quadraticTo(a.x, a.y, (a.x + b.x) / 2f, (a.y + b.y) / 2f)
    }
    path.close()
    return path
}

/** Straight-segment closed path. */
internal fun polygonPath(pts: List<Pt>): Path {
    val path = Path()
    if (pts.size < 3) return path
    path.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
    path.close()
    return path
}

// ---------------------------------------------------------------------------------------------
// RNG (port of src/lib/ink/rng.ts)
// ---------------------------------------------------------------------------------------------

class Rng(val seed: Int) {
    private var s: Int = seed
    private var spare: Float = Float.NaN

    fun next(): Float {
        s += 0x6d2b79f5
        var t = s
        t = (t xor (t ushr 15)) * (t or 1)
        t = t xor (t + (t xor (t ushr 7)) * (t or 61))
        return ((t xor (t ushr 14)).toUInt().toLong()).toFloat() / 4294967296f
    }

    fun range(a: Float, b: Float): Float = a + (b - a) * next()

    fun chance(p: Float): Boolean = next() < p

    fun sign(): Int = if (next() < 0.5f) -1 else 1

    fun gauss(mean: Float = 0f, sd: Float = 1f): Float {
        if (!spare.isNaN()) {
            val v = spare
            spare = Float.NaN
            return mean + sd * v
        }
        var u = 0f
        while (u == 0f) u = next()
        val r = sqrt(-2f * ln(u))
        val a = 2f * PI.toFloat() * next()
        spare = r * sin(a)
        return mean + sd * r * cos(a)
    }

    fun fork(name: String): Rng = Rng(derive(seed, name))

    companion object {
        private const val AVALANCHE = 0x9e3779b9.toInt()

        private fun avalanche(h0: Int): Int {
            var h = h0
            h = h xor (h ushr 16)
            h *= 0x85ebca6b.toInt()
            h = h xor (h ushr 13)
            h *= 0xc2b2ae35.toInt()
            h = h xor (h ushr 16)
            return h
        }

        fun hashSeed(s: String): Int {
            var h = 0x811c9dc5L.toInt()
            for (c in s) {
                h = h xor c.code
                h *= 0x01000193
            }
            val a = avalanche(h)
            return if (a == 0) AVALANCHE else a
        }

        fun hashSeed(n: Int): Int {
            val a = avalanche(n)
            return if (a == 0) AVALANCHE else a
        }

        fun derive(base: Int, name: String): Int {
            var h = (0x811c9dc5L.toInt() xor base)
            h *= 0x01000193
            for (c in name) {
                h = h xor c.code
                h *= 0x01000193
            }
            val a = avalanche(h)
            return if (a == 0) AVALANCHE else a
        }

        fun make(seed: String): Rng = Rng(hashSeed(seed))
        fun make(seed: Int): Rng = Rng(hashSeed(seed))
    }
}

/** 1-D value noise (port of src/lib/ink/noise.ts). */
fun noise1(rng: Rng, length: Float, wavelength: Float): (Float) -> Float {
    val n = max(6, ceil(length / wavelength).toInt() + 6)
    val k = FloatArray(n) { rng.next() * 2f - 1f }
    val off = rng.next() * wavelength
    val maxI = n - 3
    return fun(s: Float): Float {
        val u = (s + off) / wavelength
        val fl = floor(u).toInt()
        val i = max(1, min(maxI, fl + 1))
        val t = if (fl + 1 > maxI) 1f else u - fl
        val p0 = k[i - 1]
        val p1 = k[i]
        val p2 = k[i + 1]
        val p3 = k[i + 2]
        return 0.5f * (2f * p1 + (-p0 + p2) * t + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t * t + (-p0 + 3f * p1 - 3f * p2 + p3) * t * t * t)
    }
}

// ---------------------------------------------------------------------------------------------
// Pens (port of src/lib/ink/pens.ts)
// ---------------------------------------------------------------------------------------------

enum class PenKind { Felt, Pencil, Marker, Hl }

data class PenSpec(
    val kind: PenKind,
    val color: Color,
    val w: Float,
    val alpha: Float,
    val wobAmp: Float,
    val wobWl: Float,
    val wobTr: Float,
    val step: Float,
    val halo: Float = 0f,
    val bleed: Float = 1f,
    val core: Float = 0.3f,
    val feather: Float = 0f,
    val skip: Float = 0f,
    val swell: Float = 0.4f,
    val dir: Float = 0f,
    val dryAmt: Float = 0f,
    val dens: Float = 0.5f,
    val nib: Float = 0f,
    val edge: Float = 0.2f,
    val wet: Float = 0.2f,
    val cutK: Float = 0.22f,
    val smear: Float = 0f,
)

internal val dayPens = Pens(com.memento.core.designsystem.theme.DayPalette)
private val nightPens = Pens(com.memento.core.designsystem.theme.NightPalette)

internal class Pens(colors: com.memento.core.designsystem.theme.PaperPalette) {
    private val ink = colors.Ink
    private val pencil = colors.PencilText
    private val red = colors.Red
    private val green = colors.Green
    private val marker = colors.Marker
    private val hi = colors.Hi
    private val blue = colors.BlueInk
    private val focus = colors.Focus
    private val lemon = colors.Lemon
    private val grass = colors.Grass
    private val sky = colors.Sky
    private val tomato = colors.Tomato

    private fun felt(color: Color, w: Float = 1.7f, alpha: Float = 0.92f, amp: Float = 0.8f, wl: Float = 80f, tr: Float = 0.16f, halo: Float = 0.14f, bleed: Float = 1.05f, core: Float = 0.36f, skip: Float = 0.3f, swell: Float = 0.4f, dir: Float = 0.06f) = PenSpec(
        kind = PenKind.Felt, color = color, w = w, alpha = alpha, wobAmp = amp, wobWl = wl, wobTr = tr,
        step = 1.8f, halo = halo, bleed = bleed, core = core, feather = 0.5f, skip = skip, swell = swell, dir = dir, dens = 0.5f,
    )

    private fun pencil(color: Color, alpha: Float = 0.95f, smear: Float = 0.22f, w: Float = 1.5f) = PenSpec(
        kind = PenKind.Pencil, color = color, w = w, alpha = alpha, wobAmp = 0.6f, wobWl = 110f, wobTr = 0.12f,
        step = 1.3f, halo = 0f, bleed = 1f, core = 0.3f, feather = 0f, skip = 0f, swell = 0.4f, dir = 0f,
        dryAmt = 0f, dens = 0.5f, smear = smear,
    )

    private fun marker(color: Color, w: Float = 9f, alpha: Float = 0.62f, nib: Float = -0.75f, edge: Float = 0.3f, wet: Float = 0.22f, bleed: Float = 1f, amp: Float = 0.9f, wl: Float = 90f, tr: Float = 0.1f, step: Float = 2.2f, cutK: Float = 0.22f, kind: PenKind = PenKind.Marker) = PenSpec(
        kind = kind, color = color, w = w, alpha = alpha, wobAmp = amp, wobWl = wl, wobTr = tr, step = step,
        halo = 0f, bleed = bleed, core = 0.3f, feather = 0f, skip = 0f, swell = 0.4f, dir = 0f,
        dryAmt = 0f, dens = 0.5f, nib = nib, edge = edge, wet = wet, cutK = cutK,
    )

    private fun fineFelt(p: PenSpec) = p.copy(
        w = p.w * 0.68f, alpha = min(0.96f, p.alpha + 0.02f), wobAmp = p.wobAmp * 0.7f, wobWl = p.wobWl * 1.2f, wobTr = p.wobTr * 0.6f,
        step = 1.6f, halo = p.halo * 0.55f, bleed = p.bleed * 0.6f, core = p.core * 0.8f, feather = p.feather * 0.4f,
        skip = p.skip * 0.4f, swell = 0.18f, dir = 0f, dens = 0.3f,
    )

    private fun brushFelt(p: PenSpec) = p.copy(
        w = p.w * 2f, alpha = p.alpha - 0.02f, wobAmp = p.wobAmp * 1.1f, wobWl = p.wobWl * 1.1f, wobTr = p.wobTr * 0.75f,
        step = 2.2f, halo = p.halo * 0.85f, bleed = p.bleed * 1.2f, core = p.core * 1.1f, feather = p.feather * 1.1f,
        skip = 0.15f, swell = 0.8f, dir = 0.38f, dryAmt = 0.55f, dens = 0.8f,
    )

    private fun finePencil(p: PenSpec) = p.copy(
        w = p.w * 0.68f, alpha = p.alpha * 0.92f, smear = p.smear * 0.8f, wobAmp = p.wobAmp * 0.8f, step = 1.1f,
    )

    private fun brushPencil(p: PenSpec) = p.copy(
        w = p.w * 1.9f, alpha = p.alpha * 0.88f, smear = p.smear * 1.4f, dir = 0.14f, dryAmt = 0.25f, step = 1.6f,
    )

    private val inkPen = felt(ink)
    private val redPen = felt(red, w = 1.75f, alpha = 0.9f)
    private val greenPen = felt(green, w = 1.75f, alpha = 0.9f)
    private val focusPen = felt(focus, w = 2.2f, alpha = 0.95f, amp = 0.9f, wl = 70f, halo = 0.16f, bleed = 1.2f, core = 0.3f, skip = 0.15f)
    private val pencilPen = pencil(pencil)
    private val redPencil = pencil(red, alpha = 0.9f, smear = 0.26f)
    private val greenPencil = pencil(green, alpha = 0.9f, smear = 0.26f)
    private val orangePencil = pencil(Color(0xFFF59A2F), alpha = 0.9f, smear = 0.28f)
    private val bluePencil = pencil(blue, alpha = 0.88f, smear = 0.26f, w = 1.4f)

    private val pens: Map<String, PenSpec> = buildMap {
        val feltBase = mapOf("ink" to inkPen, "blue" to inkPen.copy(color = blue), "redfelt" to redPen, "greenfelt" to greenPen, "focus" to focusPen)
        for ((k, p) in feltBase) {
            put(k, p)
            put("$k.fine", fineFelt(p))
            put("$k.brush", brushFelt(p))
        }
        val pencilBase = mapOf("pencil" to pencilPen, "red" to redPencil, "green" to greenPencil, "orange" to orangePencil, "bluepencil" to bluePencil)
        for ((k, p) in pencilBase) {
            put(k, p)
            put("$k.fine", finePencil(p))
            put("$k.brush", brushPencil(p))
        }
        put("marker", marker(marker))
        put("hi", marker(hi, w = 14f, alpha = 0.52f, nib = 1.45f, edge = 0.14f, wet = 0.2f, bleed = 0.6f, amp = 0.5f, wl = 160f, tr = 0.05f, step = 2.4f, cutK = 0.28f, kind = PenKind.Hl))
        put("m_lemon", marker(lemon))
        put("m_grass", marker(grass))
        put("m_sky", marker(sky))
        put("m_tomato", marker(tomato))
        put("m_marker", marker(marker))
    }

    fun get(name: String): PenSpec = pens[name] ?: inkPen
}

// ---------------------------------------------------------------------------------------------
// Stroke engine (port of src/lib/ink/pen.ts, tier "lo")
// ---------------------------------------------------------------------------------------------

data class StrokeOpts(
    val width: Float = 1f,
    val alpha: Float = 1f,
    val wobble: Float = 1f,
    val simple: Boolean = false,
    val poly: Boolean = false,
    val raw: Boolean = false,
    val start: String? = null,
    val end: String? = null,
    val speed: Float = 1f,
    val dry: Float = 1f,
    val color: Color? = null,
)

data class InkOp(
    val path: Path,
    val color: Color,
    val alpha: Float,
    val blend: BlendMode = BlendMode.SrcOver,
    val strokeWidth: Float? = null,
)

private class GeoData(
    val x: FloatArray,
    val y: FloatArray,
    val s: FloatArray,
    val tx: FloatArray,
    val ty: FloatArray,
    val nx: FloatArray,
    val ny: FloatArray,
    val th: FloatArray,
    val turn: FloatArray,
    val v: FloatArray,
    val l: Float,
    val n: Int,
    val seg: Float,
    val endMode: String,
    val startMode: String,
    val nW9: (Float) -> Float,
    val nP40: (Float) -> Float,
    val nDry: (Float) -> Float,
    val nFlow: (Float) -> Float,
    val nDens: (Float) -> Float,
    val nTooth: (Float) -> Float,
    val nGap: (Float) -> Float,
)

private fun wrapAngle(a: Float): Float = if (a > PI.toFloat()) a - 2f * PI.toFloat() else if (a < -PI.toFloat()) a + 2f * PI.toFloat() else a

private fun prepare(pts: List<Pt>, p: PenSpec, rng: Rng, o: StrokeOpts): GeoData {
    var raw = 0f
    for (i in 1 until pts.size) raw += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
    val step0 = max(p.step * 1.5f * (if (o.simple) 1.8f else 1f), raw / 6000f)
    val dense = if (o.poly) Geo.densify(pts, step0) else Geo.spline(pts, step0)
    var l0 = 0f
    for (i in 1 until dense.size) l0 += hypot(dense[i].x - dense[i - 1].x, dense[i].y - dense[i - 1].y)
    val step = if (l0 < 30f) max(0.7f, min(step0, l0 / 22f)) else step0
    val r = Geo.resample(dense, step)
    val n = r.x.size
    val l = r.l
    val rn = rng.fork("noise")
    val nLow = noise1(rn, l, p.wobWl)
    val nMid = noise1(rn, l, p.wobWl * 0.3f)
    val nTr = noise1(rn, l, 4.5f)
    val nW9 = noise1(rn, l, 9f)
    val nP40 = noise1(rn, l, 40f)
    val nDry = noise1(rn, l, 26f)
    val nFlow = noise1(rn, l, 18f)
    val r2 = rng.fork("noise2")
    val nDens = noise1(r2, l, 55f)
    val nTooth = noise1(r2, l, 7f)
    val nGap = noise1(r2, l, 9f)
    val wob = if (o.raw) 0f else o.wobble
    if (wob > 0f && n > 2) {
        val amp = p.wobAmp * wob * clamp(l / 120f, 0.2f, 1.4f)
        val tr = p.wobTr * wob
        val dx = FloatArray(n)
        val dy = FloatArray(n)
        for (i in 0 until n) {
            val a = max(0, i - 1)
            val b = min(n - 1, i + 1)
            val tx = r.x[b] - r.x[a]
            val ty = r.y[b] - r.y[a]
            val len = hypot(tx, ty).let { if (it == 0f) 1f else it }
            val off = amp * (nLow(r.s[i]) + 0.3f * nMid(r.s[i])) + tr * nTr(r.s[i])
            dx[i] = (ty / len) * off
            dy[i] = (-tx / len) * off
        }
        for (i in 0 until n) {
            r.x[i] += dx[i]
            r.y[i] += dy[i]
        }
    }
    val tx = FloatArray(n)
    val ty = FloatArray(n)
    val nx = FloatArray(n)
    val ny = FloatArray(n)
    val th = FloatArray(n)
    for (i in 0 until n) {
        val a = max(0, i - 1)
        val b = min(n - 1, i + 1)
        val dx = r.x[b] - r.x[a]
        val dy = r.y[b] - r.y[a]
        val len = hypot(dx, dy).let { if (it == 0f) 1f else it }
        tx[i] = dx / len
        ty[i] = dy / len
        nx[i] = ty[i]
        ny[i] = -tx[i]
        th[i] = kotlin.math.atan2(dy, dx)
    }
    val turn = FloatArray(n)
    for (i in 0 until n) {
        val a = max(0, i - 2)
        val b = min(n - 1, i + 2)
        turn[i] = wrapAngle(th[b] - th[a]) * (4f / max(1, b - a))
    }
    val seg = if (n > 1) l / (n - 1) else 1f
    val endMode = o.end ?: if (rng.fork("end").next() < 0.5f) "pool" else "flick"
    val startMode = o.start ?: if (rng.fork("start").next() < 0.8f) "pool" else "soft"
    val v = FloatArray(n)
    for (i in 0 until n) {
        val vA = min(1f, sqrt((r.s[i] + 0.6f) / 9f))
        val vD = if (endMode == "flick") 1f else min(1f, sqrt((l - r.s[i] + 0.6f) / 11f))
        val vC = 1f / (1f + (kotlin.math.abs(turn[i]) / (4f * seg)) * 5f)
        v[i] = min(vA, min(vD, vC))
    }
    for (pass in 0 until 2) {
        for (i in 1 until n) v[i] = min(v[i], v[i - 1] * 0.55f + v[i] * 0.45f + 0.08f)
        for (i in n - 2 downTo 0) v[i] = min(v[i], v[i + 1] * 0.55f + v[i] * 0.45f + 0.08f)
    }
    for (i in 0 until n) v[i] = clamp(v[i] * o.speed, 0f, 1f)
    return GeoData(r.x, r.y, r.s, tx, ty, nx, ny, th, turn, v, l, n, seg, endMode, startMode, nW9, nP40, nDry, nFlow, nDens, nTooth, nGap)
}

private fun ribbon(g: GeoData, left: FloatArray, right: FloatArray, a: Int, b: Int, capS: Boolean = true, capE: Boolean = true, capN: Int = 2): List<Pt> {
    val pts = ArrayList<Pt>()
    for (i in a..b) pts.add(Pt(g.x[i] + g.nx[i] * left[i], g.y[i] + g.ny[i] * left[i]))
    if (capE) {
        val r = (left[b] + right[b]) / 2f
        for (k in 1..capN) {
            val ph = (k.toFloat() / (capN + 1)) * PI.toFloat()
            val c = cos(ph)
            val s = sin(ph)
            val w = if (c >= 0) left[b] else right[b]
            pts.add(Pt(g.x[b] + g.nx[b] * w * c + g.tx[b] * r * s, g.y[b] + g.ny[b] * w * c + g.ty[b] * r * s))
        }
    }
    for (i in b downTo a) pts.add(Pt(g.x[i] - g.nx[i] * right[i], g.y[i] - g.ny[i] * right[i]))
    if (capS) {
        val r = (left[a] + right[a]) / 2f
        for (k in 1..capN) {
            val ph = (k.toFloat() / (capN + 1)) * PI.toFloat()
            val c = cos(ph)
            val s = sin(ph)
            val w = if (c >= 0) right[a] else left[a]
            pts.add(Pt(g.x[a] - g.nx[a] * w * c - g.tx[a] * r * s, g.y[a] - g.ny[a] * w * c - g.ty[a] * r * s))
        }
    }
    return pts
}

private fun blobPts(cx: Float, cy: Float, r: Float, jag: Float, rnd: Rng, nv: Int = 10): List<Pt> {
    val pts = ArrayList<Pt>(nv)
    val a0 = rnd.next() * 2f * PI.toFloat()
    for (i in 0 until nv) {
        val a = a0 + (i.toFloat() / nv) * 2f * PI.toFloat()
        val rr = r * (1f + jag * (rnd.next() * 2f - 1f))
        pts.add(Pt(cx + cos(a) * rr, cy + sin(a) * rr))
    }
    return pts
}

/** Port of pen.ts `lineStroke` for felt and pencil pens (tier lo). */
private fun lineStroke(pts: List<Pt>, p: PenSpec, rng: Rng, o: StrokeOpts): List<InkOp> {
    val g = prepare(pts, p, rng, o)
    val n = g.n
    val w = p.w * o.width
    val alpha = o.alpha * p.alpha
    val color = o.color ?: p.color
    val felt = p.kind == PenKind.Felt
    val hw = FloatArray(n)
    val taper = min(g.l * 0.35f, (2.5f + 3.5f * w) * 1f)
    for (i in 0 until n) {
        val toEnd = g.l - g.s[i]
        if (felt) {
            var h = 0.5f * w * (0.8f + p.swell * (1f - g.v[i])) * (1f + 0.1f * g.nW9(g.s[i])) * (1f + 0.07f * g.nP40(g.s[i]))
            h *= 1f + p.dir * sin(g.th[i])
            h *= 1f + 0.08f * p.dens * g.nDens(g.s[i])
            h *= 1f + 0.16f * exp(-g.s[i] / 2.5f)
            if (g.endMode == "flick" && toEnd < taper) h *= 0.3f + 0.7f * max(0f, toEnd / taper).pow(0.75f)
            if (p.skip > 0f && g.v[i] > 0.9f) {
                val dry = g.nDry(g.s[i])
                val t = 1f - 0.55f * p.skip
                if (dry > t) h *= max(0.42f, 1f - (dry - t) * 5f)
            }
            hw[i] = max(0.12f, h)
        } else {
            val pr = 0.86f + 0.18f * g.nP40(g.s[i]) + 0.1f * (1f - g.v[i])
            val t0 = min(0.3f * g.l, 5f)
            val t1 = min(0.4f * g.l, if (g.endMode == "flick") 9f else 5f)
            var e = 1f
            if (g.s[i] < t0) e *= 0.5f + 0.5f * (g.s[i] / t0)
            if (toEnd < t1) e *= 0.4f + 0.6f * (max(0f, toEnd) / t1)
            var h = max(0.15f, 0.5f * w * e * pr * (1f + 0.1f * g.nW9(g.s[i])))
            h *= 1f + p.dir * sin(g.th[i])
            hw[i] = max(0.12f, h)
        }
    }
    fun lane(fnL: (Int) -> Float, fnR: (Int) -> Float = fnL): Path {
        val l = FloatArray(n) { fnL(it) }
        val r = FloatArray(n) { fnR(it) }
        return smoothClosedPath(ribbon(g, l, r, 0, n - 1, true, true, if (o.simple) 1 else 2))
    }
    val ops = ArrayList<InkOp>()
    if (felt) {
        if (p.kind == PenKind.Pencil && !o.simple && p.smear > 0f) {
            ops.add(InkOp(lane({ hw[it] * 1.2f }), color, p.smear, BlendMode.SrcOver))
        }
        ops.add(InkOp(lane({ hw[it] }), color, alpha, BlendMode.SrcOver))
        if (!o.simple) {
            val core = FloatArray(n) { i ->
                if (p.kind == PenKind.Felt) {
                    val dn = 1f + 0.6f * p.dens * g.nDens(g.s[i] + 17f)
                    val c = 0.72f * hw[i] * max((1f - g.v[i]).pow(1.2f), 0.8f * (0.5f + 0.5f * g.nFlow(g.s[i])) - 0.1f) * dn
                    if (c > 0.18f) c else 0f
                } else {
                    if (hw[i] > 0.3f) hw[i] * 0.55f * (0.7f + 0.3f * g.nP40(g.s[i] + 13f)) * (1f + 0.4f * p.dens * g.nDens(g.s[i] + 5f)) else 0f
                }
            }
            if (core.any { it > 0f }) {
                ops.add(InkOp(lane({ core[it] }), color, if (p.kind == PenKind.Felt) p.core else alpha * 0.55f, BlendMode.SrcOver))
            }
        }
    } else {
        ops.add(InkOp(lane({ hw[it] }), color, alpha, BlendMode.SrcOver))
    }
    return ops
}

/** Port of pen.ts `markerStroke` for marker / highlighter pens. */
private fun markerStroke(pts: List<Pt>, p: PenSpec, rng: Rng, o: StrokeOpts): List<InkOp> {
    val g = prepare(pts, p, rng, o.copy(start = o.start ?: "pool"))
    val n = g.n
    val w = p.w * o.width
    val alpha = o.alpha * p.alpha
    val rl = rng.fork("layers")
    val hl = p.kind == PenKind.Hl
    val color = o.color ?: p.color
    val hwA = FloatArray(n)
    val nE = noise1(rl, g.l, 3.5f)
    val nE2 = noise1(rl, g.l, 3.5f)
    val nS = noise1(rl, g.l, 30f)
    val taper = min(0.25f * g.l, 0.5f * w)
    val cutLen = min(w * p.cutK, g.l * 0.4f)
    val slantA = if (rl.next() < 0.5f) 1f else -1f
    val lo = FloatArray(n)
    val ro = FloatArray(n)
    for (i in 0 until n) {
        val ang = kotlin.math.atan2(g.ty[i], g.tx[i])
        val chisel = if (hl) 0.8f + 0.2f * kotlin.math.abs(sin(ang - p.nib)) else 0.5f + 0.5f * kotlin.math.abs(sin(ang - p.nib))
        var hw = 0.5f * w * chisel * (1f + 0.06f * 0f)
        if (g.endMode == "flick" && g.l - g.s[i] < taper) hw *= 0.6f + 0.4f * ((g.l - g.s[i]) / taper)
        hwA[i] = hw
        var a = hw * (1f + 0.35f * p.edge * nE(g.s[i]) * 0.5f)
        var b = hw * (1f + 0.35f * p.edge * nE2(g.s[i]) * 0.5f)
        if (g.s[i] < cutLen) {
            val c = 1f - 0.6f * (1f - g.s[i] / cutLen)
            if (slantA > 0f) a *= c else b *= c
        }
        if (g.l - g.s[i] < cutLen) {
            val c = 1f - 0.6f * (1f - (g.l - g.s[i]) / cutLen)
            if (slantA > 0f) b *= c else a *= c
        }
        lo[i] = a
        ro[i] = b
    }
    fun lane(fnL: (Int) -> Float, fnR: (Int) -> Float): Path {
        val a = FloatArray(n) { fnL(it) }
        val b = FloatArray(n) { fnR(it) }
        return smoothClosedPath(ribbon(g, a, b, 0, n - 1, false, false, 1))
    }
    val ops = ArrayList<InkOp>()
    // halo (wet edge)
    ops.add(InkOp(lane({ lo[it] + p.bleed * (0.5f + 0.5f * nE(g.s[it] + 9f)) }, { ro[it] + p.bleed * (0.5f + 0.5f * nE2(g.s[it] + 9f)) }), color, alpha * p.wet, BlendMode.Multiply))
    // body
    ops.add(InkOp(lane({ lo[it] }, { ro[it] }), color, alpha, BlendMode.Multiply))
    // rim
    val rimL = lane({ lo[it] }, { -lo[it] + 0.8f * (0.6f + 0.8f * 0.5f) })
    val rimR = lane({ -ro[it] + 0.8f * (0.6f + 0.8f * 0.5f) }, { ro[it] })
    ops.add(InkOp(rimL, color, p.edge, BlendMode.Multiply))
    ops.add(InkOp(rimR, color, p.edge, BlendMode.Multiply))
    // streaks (only for non-hl markers in hi tier; lo tier skips them in the original)
    if (!hl && g.l > 6f) {
        val base = (rl.next() - 0.5f) * 0.9f
        val off = { i: Int -> hwA[i] * (base + 0.25f * nS(g.s[i])) }
        ops.add(InkOp(lane({ max(0.1f, 0.3f + off(it)) }, { max(0.1f, 0.3f - off(it)) }), color, p.edge * 0.5f, BlendMode.Multiply))
    }
    return ops
}

// ---------------------------------------------------------------------------------------------
// Shapes (port of src/lib/ink/shapes.ts)
// ---------------------------------------------------------------------------------------------

internal object Shapes {
    fun dirv(a: Pt, b: Pt): Pt {
        val l = hypot(b.x - a.x, b.y - a.y).let { if (it == 0f) 1f else it }
        return Pt((b.x - a.x) / l, (b.y - a.y) / l)
    }

    fun chain(vs: List<Pt>, bows: List<Float>, rad: Float, rng: Rng, cnt: Float = 14f): List<Pt> {
        val e = vs.size - 1
        val d = ArrayList<Pt>()
        val len = ArrayList<Float>()
        for (i in 0 until e) {
            d.add(dirv(vs[i], vs[i + 1]))
            len.add(hypot(vs[i + 1].x - vs[i].x, vs[i + 1].y - vs[i].y))
        }
        val rv = FloatArray(e + 1)
        for (j in 1 until e) {
            val r = min(rad * (0.75f + rng.next() * 0.5f), min(len[j - 1] * 0.45f, len[j] * 0.45f))
            rv[j] = if (r < 0.6f) 0f else r
        }
        val out = ArrayList<Pt>()
        for (i in 0 until e) {
            val s = Pt(vs[i].x + d[i].x * rv[i], vs[i].y + d[i].y * rv[i])
            val en = Pt(vs[i + 1].x - d[i].x * rv[i + 1], vs[i + 1].y - d[i].y * rv[i + 1])
            val pts = Geo.seg(s.x, s.y, en.x, en.y, bows.getOrElse(i) { 0f }, max(2, ceil(hypot(en.x - s.x, en.y - s.y) / cnt).toInt()))
            if (i > 0 && rv[i] == 0f) pts.drop(1)
            out.addAll(if (i > 0 && rv[i] == 0f) pts.drop(1) else pts)
            if (i < e - 1 && rv[i + 1] > 0f) {
                val vv = vs[i + 1]
                val r = rv[i + 1]
                val a = en
                val b = Pt(vv.x + d[i + 1].x * r, vv.y + d[i + 1].y * r)
                val k = 0.9f + rng.next() * 0.1f
                val c = Pt(vv.x * k + ((a.x + b.x) / 2f) * (1f - k), vv.y * k + ((a.y + b.y) / 2f) * (1f - k))
                for (j in 1..3) {
                    val t = j / 4f
                    val u = 1f - t
                    out.add(Pt(u * u * a.x + 2f * u * t * c.x + t * t * b.x, u * u * a.y + 2f * u * t * c.y + t * t * b.y))
                }
            }
        }
        return out
    }

    fun lineLines(x1: Float, y1: Float, x2: Float, y2: Float): List<List<Pt>> = listOf(listOf(Pt(x1, y1), Pt(x2, y2)))

    fun boxLines(rng: Rng, x: Float, y: Float, w: Float, h: Float, corner: Float? = null, loose: Float = 1f): List<Pt> {
        val k = loose
        val m = min(w, h)
        val jc = clamp(0.012f * m, 0.12f, 0.4f) * k
        val tilt = rng.gauss(0f, 0.0012f) * k
        val rad = corner ?: clamp(m * 0.09f, 0.9f, 3.4f)
        fun c(px: Float, py: Float, sy: Float): Pt = Pt(px + rng.gauss(0f, jc), py + rng.gauss(0f, jc) + sy * tilt * w)
        val tl = c(x, y, 0f)
        val tr = c(x + w, y, 1f)
        val br = c(x + w, y + h, 1f)
        val bl = c(x, y + h, 0f)
        fun lift(l: Float): Float = rng.range(0.05f, 0.32f) * clamp(l / 110f, 0.3f, 1.2f) * k
        fun drift(l: Float): Float = rng.gauss(0f, 0.1f) * clamp(l / 40f, 0.4f, 1f) * k
        val t0 = rng.range(0.35f, 0.65f)
        val s = Pt(tl.x + (tr.x - tl.x) * t0, tl.y + (tr.y - tl.y) * t0)
        val run = min(0.06f * w, rng.range(1.6f, 2.6f))
        val vs = listOf(s, tr, br, bl, tl, Pt(s.x + run, s.y))
        val bows = listOf(-lift(w * (1f - t0)), drift(h), lift(w), drift(h), -lift(w * t0 + run))
        return chain(vs, bows, rad, rng)
    }

    fun loopLines(rng: Rng, cx: Float, cy: Float, rx: Float, ry: Float, clean: Boolean = false, turns: Float? = null, drift: Float? = null, breathe: Float = 0.035f, loose: Float = 1f): List<Pt> {
        if (clean) {
            val a0 = rng.range(-2.9f, -1.8f)
            val steps = max(24, ceil((rx + ry) * 0.6f).toInt())
            val turn = 1f + 2.2f / max(6f, PI.toFloat() * (rx + ry))
            val ph = rng.range(0f, 2f * PI.toFloat())
            val pts = ArrayList<Pt>(steps + 1)
            for (i in 0..steps) {
                val a = a0 + (i.toFloat() / steps) * turn * 2f * PI.toFloat()
                val kk = 1f + 0.006f * sin(2f * a + ph)
                pts.add(Pt(cx + cos(a) * rx * kk, cy + sin(a) * ry * kk))
            }
            return pts
        }
        val turnsV = turns ?: rng.range(1.05f, 1.18f)
        val a0 = rng.range(-2.9f, -1.8f)
        val tilt = rng.gauss(0f, 0.05f) * loose
        val driftV = drift ?: rng.range(-0.07f, 0.05f)
        val ph = rng.range(0f, 2f * PI.toFloat())
        val steps = max(16, ceil((rx + ry) * turnsV * 0.5f).toInt())
        val pts = ArrayList<Pt>(steps + 1)
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val a = a0 + t * turnsV * 2f * PI.toFloat()
            val kk = 1f + breathe * sin(2f * a + ph) + driftV * t
            val ex = cos(a) * rx * kk
            val ey = sin(a) * ry * kk
            pts.add(Pt(cx + ex * cos(tilt) - ey * sin(tilt), cy + ex * sin(tilt) + ey * cos(tilt)))
        }
        return pts
    }

    fun checkLines(rng: Rng, x: Float, y: Float, s: Float): List<Pt> {
        val a = Pt(x + s * rng.range(0f, 0.1f), y + s * rng.range(0.45f, 0.58f))
        val b = Pt(x + s * rng.range(0.32f, 0.42f), y + s * rng.range(0.86f, 0.96f))
        val c = Pt(x + s * rng.range(0.9f, 1.02f), y + s * rng.range(0f, 0.1f))
        val mid = Pt(b.x + (c.x - b.x) * 0.45f - s * 0.05f, b.y + (c.y - b.y) * 0.45f + s * 0.02f)
        val out = ArrayList<Pt>()
        out.addAll(Geo.seg(a.x, a.y, b.x, b.y, s * 0.03f, 4))
        out.add(mid)
        out.add(c)
        return out
    }

    fun squiggleLines(rng: Rng, x: Float, y: Float, w: Float, h: Float = 12f, amp: Float = 1f, wl: Float = 1f): List<Pt> {
        val ampV = clamp(h * 0.2f, 1.4f, 3.2f) * amp
        val wlV = clamp(h * 1.1f, 10f, 18f) * wl
        val p1 = rng.range(0f, 2f * PI.toFloat())
        val p2 = rng.range(0f, 2f * PI.toFloat())
        val p3 = rng.range(0f, 2f * PI.toFloat())
        val drift = rng.gauss(0f, 0.6f)
        val pts = ArrayList<Pt>()
        var ph = rng.range(0f, 2f * PI.toFloat())
        var xx = x
        var idx = 0
        while (xx <= x + w) {
            ph += (1.8f / wlV) * 2f * PI.toFloat() * (1f + 0.22f * sin(xx / 37f + p1) + 0.1f * sin(xx / 11f + p2))
            val a = ampV * (0.72f + 0.28f * sin(xx / 53f + p3) + 0.12f * sin(xx / 17f + p1))
            val py = y + sin(ph) * a + drift * sin(((xx - x) / w) * PI.toFloat())
            if (idx % 2 == 0) pts.add(Pt(xx, py))
            xx += 1.8f
            idx++
        }
        return pts
    }

    fun dashedBoxLines(rng: Rng, x: Float, y: Float, w: Float, h: Float, r0: Float = 4f, dash0: Float? = null, gap0: Float? = null): List<List<Pt>> {
        val r = min(r0, min(w / 2f, h / 2f))
        val corner = ArrayList<Pt>()
        val per = 5
        fun arc(cx: Float, cy: Float, a0: Float) {
            for (i in 0..per) {
                val a = a0 + (i.toFloat() / per) * (PI.toFloat() / 2f)
                corner.add(Pt(cx + cos(a) * r, cy + sin(a) * r))
            }
        }
        if (r < 0.5f) corner.addAll(listOf(Pt(x, y), Pt(x + w, y), Pt(x + w, y + h), Pt(x, y + h)))
        else {
            arc(x + w - r, y + r, -PI.toFloat() / 2f)
            arc(x + w - r, y + h - r, 0f)
            arc(x + r, y + h - r, PI.toFloat() / 2f)
            arc(x + r, y + r, PI.toFloat())
        }
        val closed = corner + corner[0]
        val cum = FloatArray(closed.size)
        for (i in 1 until closed.size) cum[i] = cum[i - 1] + hypot(closed[i].x - closed[i - 1].x, closed[i].y - closed[i - 1].y)
        val perLen = cum[cum.size - 1]
        fun at(d0: Float): Pt {
            val d = ((d0 % perLen) + perLen) % perLen
            var i = 1
            while (i < cum.size - 1 && cum[i] < d) i++
            val t = (d - cum[i - 1]) / ((cum[i] - cum[i - 1]).let { if (it == 0f) 1f else it })
            return Pt(closed[i - 1].x + (closed[i].x - closed[i - 1].x) * t, closed[i - 1].y + (closed[i].y - closed[i - 1].y) * t)
        }
        val dash = dash0 ?: clamp(min(w, h) * 0.3f, 5f, 9f)
        val gap = gap0 ?: dash * 0.55f
        val count = max(4, kotlin.math.round(perLen / (dash + gap)).toInt())
        val step = perLen / count
        val len = step * (dash / (dash + gap))
        val d0 = rng.next() * step
        val out = ArrayList<List<Pt>>()
        for (i in 0 until count) {
            val d = d0 + i * step
            val pts = ArrayList<Pt>()
            for (k in 0..4) pts.add(at(d + (len * k) / 4f))
            out.add(pts)
        }
        return out
    }
}

// ---------------------------------------------------------------------------------------------
// Fills (port of src/lib/ink/fills.ts)
// ---------------------------------------------------------------------------------------------

internal fun roughPoly(poly: List<Pt>, rng: Rng, amt: Float = 0.8f, step: Float = 4f): List<Pt> {
    val pts = Geo.densifyClosed(poly, step)
    var per = 0f
    for (i in pts.indices) {
        val a = pts[i]
        val b = pts[(i + 1) % pts.size]
        per += hypot(b.x - a.x, b.y - a.y)
    }
    val nz = noise1(rng, per + 60f, 22f)
    val nz2 = noise1(rng, per + 60f, 6f)
    val sgn = if (Geo.area(pts) >= 0f) 1f else -1f
    var s = 0f
    val out = ArrayList<Pt>(pts.size)
    for (i in pts.indices) {
        val p = pts[i]
        val q = pts[(i + 1) % pts.size]
        val r = pts[(i - 1 + pts.size) % pts.size]
        val tx = q.x - r.x
        val ty = q.y - r.y
        val l = hypot(tx, ty).let { if (it == 0f) 1f else it }
        if (i > 0) s += hypot(p.x - pts[i - 1].x, p.y - pts[i - 1].y)
        val off = amt * (nz(s) * 0.8f + nz2(s) * 0.5f)
        out.add(Pt(p.x + (ty / l) * sgn * off, p.y - (tx / l) * sgn * off))
    }
    return out
}

// ---------------------------------------------------------------------------------------------
// Ink builder (port of src/lib/ink/builder.ts)
// ---------------------------------------------------------------------------------------------

class Ink(val seed: String, val calm: Boolean = false, dark: Boolean = false) {
    internal val pens = if (dark) nightPens else dayPens
    private val rng: Rng = Rng.make(seed)
    /** Exposed for ports (icons/art) that fork their own named RNGs from the root seed. */
    internal val rootRng: Rng get() = rng
    private var count = 0
    val ops: MutableList<InkOp> = ArrayList()
    val knobsWobble: Float = if (calm) 0.3f else 1f
    val knobsMisreg: Float = if (calm) 0f else 1f
    val knobsWidth: Float = if (calm) 0.85f else 1f

    fun next(name: String): Rng = rng.fork("$name:${count++}")

    fun stroke(pts: List<Pt>, penName: String, o: StrokeOpts = StrokeOpts()) {
        val p0 = pens.get(penName)
        val p = p0.copy(bleed = p0.bleed * (if (calm) 0.7f else 1f))
        val r = next("s")
        val jr = r.fork("jit")
        val width = o.width * knobsWidth * (1f + jr.gauss(0f, 0.05f))
        val alpha = o.alpha * (1f + jr.gauss(0f, 0.04f)).coerceIn(0.92f, 1.08f)
        val res = strokeInternal(pts, p, r, o.copy(width = width, alpha = alpha, wobble = o.wobble * knobsWobble))
        ops.addAll(res)
    }

    fun stroke(pts: List<Pt>, p: PenSpec, o: StrokeOpts = StrokeOpts()) {
        val r = next("s")
        ops.addAll(strokeInternal(pts, p, r, o))
    }

    private fun strokeInternal(ptsIn: List<Pt>, p: PenSpec, rng: Rng, o: StrokeOpts): List<InkOp> {
        val pts = ptsIn.filter { it.x.isFinite() && it.y.isFinite() }
        if (pts.isEmpty()) return emptyList()
        if (pts.size == 1) return dotInternal(pts[0].x, pts[0].y, p.w * 0.6f, p, rng, o)
        return if (p.kind == PenKind.Marker || p.kind == PenKind.Hl) markerStroke(pts, p, rng, o) else lineStroke(pts, p, rng, o)
    }

    private fun dotInternal(cx: Float, cy: Float, r: Float, p: PenSpec, rng: Rng, o: StrokeOpts): List<InkOp> {
        val rl = rng.fork("dot")
        val color = o.color ?: p.color
        val rr = r * o.width
        return listOf(InkOp(smoothClosedPath(blobPts(cx, cy, rr, 0.09f, rl, 11)), color, p.alpha * o.alpha))
    }

    fun dot(cx: Float, cy: Float, r: Float, penName: String, o: StrokeOpts = StrokeOpts()) {
        val p = pens.get(penName)
        ops.addAll(dotInternal(cx, cy, r, p, next("d"), o))
    }

    /** Smooth-filled polygon with a material blend (marker/hl use multiply). */
    fun poly(pts: List<Pt>, color: Color, alpha: Float, blend: BlendMode = BlendMode.Multiply) {
        if (pts.size < 3) return
        ops.add(InkOp(smoothClosedPath(pts), color, alpha, blend))
    }

    fun lines(lines: List<List<Pt>>, penName: String, o: StrokeOpts = StrokeOpts()) {
        for (l in lines) stroke(l, penName, o)
    }
}

/** Draws the accumulated ink operations onto the current Compose draw scope. */
fun DrawScope.drawInk(ink: Ink) {
    for (op in ink.ops) {
        val sw = op.strokeWidth
        if (sw != null) {
            drawPath(op.path, op.color, op.alpha, style = androidx.compose.ui.graphics.drawscope.Stroke(width = sw * density), blendMode = op.blend)
        } else {
            drawPath(op.path, op.color, op.alpha, style = Fill, blendMode = op.blend)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Fill helpers (used by recipes)
// ---------------------------------------------------------------------------------------------

internal fun Ink.solidFill(poly: List<Pt>, color: Color, alpha: Float, roughAmt: Float = 0.1f) {
    val rng = next("solid")
    poly(roughPoly(poly, rng, roughAmt, 4f), color, alpha, BlendMode.Multiply)
}

internal fun Ink.blobFill(poly: List<Pt>, color: Color, alpha: Float = 0.9f) {
    val rng = next("blob")
    poly(roughPoly(poly, rng, 0.1f, 4f), color, max(alpha, 0.92f), BlendMode.Multiply)
}

internal fun Ink.wash(poly: List<Pt>, color: Color, alpha: Float = 0.5f, inset: Float = 0.9f) {
    val rng = next("wash")
    val p = Geo.wobblePoly(Geo.densifyClosed(Geo.offsetPoly(poly, -inset), 4f), rng, 0.7f * knobsWobble, 18f)
    poly(p, color, alpha, BlendMode.Multiply)
}

internal fun Ink.highlight(x: Float, y: Float, w: Float, h: Float, k: Float = 0.86f) {
    val rng = next("hl")
    val cy = y + h / 2f
    val x1 = x - (1f + rng.next() * 3f)
    val x2 = x + w + 1f + rng.next() * 4f
    val y1 = cy + rng.gauss(0f, 0.04f * h)
    val y2 = cy + rng.gauss(0f, 0.05f * h) - 0.004f * w
    val mid = Pt((x1 + x2) / 2f, (y1 + y2) / 2f + rng.gauss(0f, 0.04f * h))
    val p = pens.get("hi")
    stroke(listOf(Pt(x1, y1), mid, Pt(x2, y2)), p, StrokeOpts(width = (h * k) / p.w, end = if (rng.next() < 0.5f) "flick" else "pool", start = "pool", wobble = 0.6f))
}

internal fun Ink.underline(x: Float, y: Float, w: Float, penName: String = "ink", width: Float = 1f) {
    val rng = next("ul")
    val p = pens.get(penName)
    val jitter = rng.gauss(0f, 0.004f * w)
    val pts = listOf(Pt(x, y), Pt(x + w, y + jitter))
    stroke(pts, p, StrokeOpts(width = width / p.w, wobble = 0.4f, start = "soft", end = "flick", simple = true))
}

internal fun Ink.squiggle(x: Float, y: Float, w: Float, penName: String = "pencil.fine", h: Float = 7f, amp: Float = 1f, width: Float = 1f) {
    val rng = next("sq")
    val p = pens.get(penName)
    stroke(Shapes.squiggleLines(rng, x, y, w, h, amp), p, StrokeOpts(width = width / p.w, wobble = 0.5f, simple = true, end = "flick"))
}

internal fun Ink.box(x: Float, y: Float, w: Float, h: Float, penName: String = "ink", corner: Float? = null, loose: Float = 1f, o: StrokeOpts = StrokeOpts()) {
    val rng = next("box")
    val p = pens.get(penName)
    val pts = Shapes.boxLines(rng, x, y, w, h, corner, loose)
    stroke(pts, p, o.copy(poly = false, start = "soft", end = "soft", wobble = 0.28f * (o.wobble)))
}

internal fun Ink.loop(cx: Float, cy: Float, rx: Float, ry: Float, penName: String = "ink", clean: Boolean = false, o: StrokeOpts = StrokeOpts()) {
    val rng = next("loop")
    val p = pens.get(penName)
    val pts = Shapes.loopLines(rng, cx, cy, rx, ry, clean)
    stroke(pts, p, o.copy(wobble = 0.7f, start = "pool", end = "flick", simple = clean))
}

internal fun Ink.check(x: Float, y: Float, s: Float, penName: String = "greenfelt") {
    val rng = next("check")
    val p = pens.get(penName)
    stroke(Shapes.checkLines(rng, x, y, s), p, StrokeOpts(start = "pool", end = "flick", speed = 1.1f, wobble = 0.5f))
}

internal fun Ink.dashedBox(x: Float, y: Float, w: Float, h: Float, corner: Float = 4f, penName: String = "pencil") {
    val rng = next("dash")
    val p = pens.get(penName)
    for (l in Shapes.dashedBoxLines(rng, x, y, w, h, corner)) {
        stroke(l, p, StrokeOpts(simple = true, start = "soft", end = "soft", width = 0.85f, alpha = 0.9f))
    }
}

internal fun Ink.focusRing(x: Float, y: Float, w: Float, h: Float, corner: Float = 4f) {
    val rng = next("focus")
    val gap = 4f
    val r = corner + gap
    val pts = Shapes.boxLines(rng.fork("ring"), x - gap, y - gap, w + gap * 2, h + gap * 2, r, 1f)
    stroke(pts, "focus", StrokeOpts(poly = false, wobble = 0.3f))
}
