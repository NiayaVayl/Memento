package com.memento.core.designsystem.component

import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import com.memento.app.R
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoMotion
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Artwork(val sky: ImageBitmap, val fairy: ImageBitmap, val jinni: ImageBitmap)
private val LocalArt = staticCompositionLocalOf<Artwork?> { null }

/** Decode once off the UI thread. Only the top of each full-length portrait is visible. */
@Composable
fun CompanionArt(content: @Composable () -> Unit) {
    val resources = LocalContext.current.applicationContext.resources
    val art by produceState<Artwork?>(null, resources) {
        value = withContext(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            fun portrait(id: Int) = resources.openRawResource(id).use { stream ->
                val decoder = BitmapRegionDecoder.newInstance(stream, false)!!
                try {
                    decoder.decodeRegion(
                        Rect(0, 0, decoder.width, decoder.width * 7 / 8),
                        BitmapFactory.Options().apply { inSampleSize = 2 },
                    ).asImageBitmap()
                } finally {
                    decoder.recycle()
                }
            }
            Artwork(
                BitmapFactory.decodeResource(resources, R.drawable.skyline).asImageBitmap(),
                portrait(R.drawable.fairy), portrait(R.drawable.jinni),
            )
        }
    }
    CompositionLocalProvider(LocalArt provides art, content = content)
}

@Composable
internal fun Modifier.skyline(immersive: Boolean = false): Modifier {
    val focus = animateFloatAsState(
        if (immersive) 1f else 0f, tween(300, easing = MementoMotion.Standard), label = "skyline focus",
    )
    val sky = LocalArt.current?.sky
    val colors = MementoColors
    return background(colors.Desk).drawWithCache {
        // Interpolate the veil, keeping a single opaque city beneath both navigation layers.
        val amount = focus.value
        fun tint(y: Float, clearAlpha: Float): Pair<Float, Color> {
            val readingAlpha = .83f + .14f * y
            return y to colors.Desk.copy(alpha = readingAlpha + (clearAlpha - readingAlpha) * amount)
        }
        val haze = Brush.verticalGradient(
            tint(0f, if (colors.dark) .24f else .78f),
            tint(.31f, .04f), tint(.48f, .02f), tint(.78f, .77f), tint(1f, 1f),
        )
        val width = (sky?.width ?: 0) / 2
        val src = IntOffset((if (colors.dark) width else 0) + 2, 0)
        val region = IntSize(width - 4, sky?.height ?: 0)
        onDrawBehind {
            if (sky != null) {
                drawImage(sky, src, region, IntOffset.Zero, size.toIntSize(), filterQuality = FilterQuality.Medium)
            }
            drawRect(haze)
        }
    }
}

// Original illustrations in a 2624-unit design space. Keep the pale edges of the hair and ribbons.
private val fairyOutline = """
M 1110 254 Q 1170 167 1324 178 Q 1445 179 1517 252
Q 1555 247 1580 295 L 1610 306 L 1582 311 L 1590 361
Q 1635 423 1656 605 Q 1709 918 1765 1021
Q 1839 1194 1921 1400 Q 1983 1543 2010 1650 Q 2060 1855 2010 2025
L 1972 1933 L 1953 2022 L 1989 2050 L 1972 2165 L 1890 2210 L 1850 2290
L 505 2290 L 299 1860 Q 294 1851 324 1822
Q 522 1645 658 1431 Q 625 1416 639 1365
Q 675 1246 776 1172 L 917 1068 Q 1012 896 1031 761
Q 968 749 970 615 Q 958 538 986 442 L 958 447 L 988 418
Q 996 372 1042 355 Q 1074 307 1110 254 Z
M 660 1429 Q 719 1344 879 1124 Q 718 1210 661 1322 Q 623 1405 660 1429 Z
"""
private val jinniOutline = """
M 1070 325 Q 1144 227 1219 251 Q 1319 235 1351 250
Q 1530 311 1621 585 Q 1696 753 1801 950 Q 1895 1118 1991 1310
Q 2085 1450 2215 1630 L 2365 1830
L 2490 2290 L 280 2290 L 365 1830 Q 470 1668 607 1470
Q 674 1375 725 1310 Q 803 1166 884 1019 L 860 1017 L 830 990 L 821 1026
Q 801 1015 840 913 L 926 637 Q 965 431 1070 325 Z
M 891 949 L 883 997 L 890 1012 L 903 979 Z
M 1708 592 Q 1717 572 1730 598 Q 1742 586 1749 605 Q 1747 618 1720 629 Q 1701 610 1708 592 Z
"""

internal class CompanionSceneState(val list: LazyListState) {
    var level by mutableStateOf<() -> Float>({ 0f })
    var greetingTick by mutableIntStateOf(0)
    var newNoteId by mutableStateOf<Long?>(null)
}

internal val LocalScene = staticCompositionLocalOf<CompanionSceneState> { error("Missing companion stage") }

internal fun portraitHeight(viewport: Dp, width: Dp) =
    (viewport - 339.dp).coerceIn(154.dp, minOf(446.dp, width * 1.1f).coerceAtLeast(154.dp))

/** One camera for both routes. Only the foreground panels navigate. */
@Composable
internal fun CompanionStage(recording: Boolean) {
    val scene = LocalScene.current
    val entry = animateFloatAsState(if (recording) 1f else 0f, tween(480), label = "listening")
    // Keep a single clock for the full scene. Stop it when the portrait scrolls off screen.
    val visible by remember(scene) {
        derivedStateOf { scene.list.layoutInfo.visibleItemsInfo.any { it.key == "capture" } }
    }
    val animated = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor != 0f
    val drift = if (!animated) {
        remember { mutableFloatStateOf(0f) }
    } else if (recording || visible) {
        rememberInfiniteTransition(label = "sky").animateFloat(
            0f, 1f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "drift",
        )
    } else null
    if (animated && drift != null) AmbientSky(drift, scene)
    BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding(),
        contentAlignment = Alignment.TopCenter) {
        if (recording && maxHeight < 436.dp) return@BoxWithConstraints
        val art = portraitHeight(maxHeight, maxWidth)
        Box(Modifier.widthIn(max = 600.dp).fillMaxSize().padding(top = 56.dp).clipToBounds()) {
            Box(Modifier.fillMaxWidth().graphicsLayer {
                val item = scene.list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "capture" }
                translationY = (item?.offset ?: 0) * (1f - entry.value)
                alpha = if (item == null) entry.value else 1f
            }) {
                if (drift != null) SignalOrbit(Modifier.fillMaxWidth().height(art), drift, scene.greetingTick) {
                    if (animated) scene.level() else 0f
                }
                val height = art + 116.dp
                CompanionPortrait(Modifier.fillMaxWidth().height(height), art / height)
            }
        }
    }
}

@Composable
internal fun CompanionPortrait(modifier: Modifier, visibleFraction: Float) {
    val dark = MementoColors.dark
    val art = LocalArt.current
    val bitmap = if (dark) art?.jinni else art?.fairy
    val outline = remember(dark) {
        PathParser().parsePathString(if (dark) jinniOutline else fairyOutline).toPath().apply {
            fillType = PathFillType.EvenOdd
        }
    }
    val fade = Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val mask = Brush.verticalGradient(
                0f to Color.White, visibleFraction to Color.White,
                (visibleFraction + (1f - visibleFraction) * .63f) to Color.Transparent,
            )
            onDrawWithContent {
                drawContent()
                drawRect(mask, blendMode = BlendMode.DstIn)
            }
        }
    Canvas(modifier.clipToBounds().then(fade)) {
        if (bitmap == null) return@Canvas
        val top = if (dark) 211f else 146f
        val k = size.height * visibleFraction / 1230f
        translate(center.x - (if (dark) 1320f else 1330f) * k, -top * k) {
            scale(k, pivot = Offset.Zero) {
                drawPath(outline, Color.White.copy(.67f), style = Stroke(8f, join = StrokeJoin.Round))
                clipPath(outline) {
                    drawImage(bitmap, dstSize = IntSize(2624, 2296), filterQuality = FilterQuality.Medium)
                }
            }
        }
    }
}

/** Light motes and a broken orbit rendered behind the character. */
@Composable
private fun SignalOrbit(modifier: Modifier, phase: State<Float>, greetingTick: Int, level: () -> Float) {
    // A fresh orbit (returning home or scrolling back) should never replay an old tap.
    val firstTick = remember { greetingTick }
    val greeting = remember { Animatable(1f) }
    LaunchedEffect(greetingTick) {
        if (greetingTick != firstTick) {
            greeting.snapTo(0f)
            greeting.animateTo(1f, tween(650, easing = LinearEasing))
        }
    }
    val tint = MementoColors.VoiceKey
    Canvas(modifier.graphicsLayer()) {
        val t = phase.value * 2f
        val energy = level().coerceIn(0f, 1f)
        val d = size.minDimension * (.91f + .055f * energy)
        val pivot = Offset(center.x, size.height * .56f)
        val origin = pivot - Offset(d / 2, d / 2)
        val bounds = androidx.compose.ui.geometry.Size(d, d)
        if (energy > .01f) {
            drawCircle(tint.copy(.09f * energy), d / 2, pivot, style = Stroke(12.dp.toPx()))
            drawCircle(tint.copy(.52f * energy), d / 2, pivot, style = Stroke(2.dp.toPx()))
        }
        rotate(360 * t, pivot) {
            for (i in 0..2) {
                drawArc(Color.White.copy(.56f), 120f * i, 86f, false, origin, bounds, style = Stroke(.8.dp.toPx()))
                drawArc(tint, 120f * i + 90f, 8f, false, origin, bounds, style = Stroke(2.dp.toPx()))
            }
        }
        val progress = greeting.value
        if (progress < 1f) {
            val shine = sin(progress * 3.1415927f)
            repeat(2) { i ->
                rotate(180f * i + 150f * progress - 75f, pivot) {
                    drawArc(tint.copy(.35f * shine), -36f, 36f, false, origin, bounds,
                        style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(Color.White.copy(shine), -28f, 28f, false, origin, bounds,
                        style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                    drawCircle(Color.White, 3.dp.toPx() * shine, pivot + Offset(d / 2, 0f))
                }
            }
        }
        for (i in 0..21) {
            val x = ((i * .618f) % 1f) * size.width
            val y = (1f - (t + i * .277f) % 1f) * size.height
            val radius = (1.35f + sin(6.283185f * t * 3 + i)) * density
            val light = Color.White.copy(.74f)
            if (i % 3 == 0) {
                drawLine(light, Offset(x - radius * 2, y), Offset(x + radius * 2, y), density)
                drawLine(light, Offset(x, y - radius * 2), Offset(x, y + radius * 2), density)
            } else drawCircle(light, radius * .72f, Offset(x, y))
        }
    }
}
