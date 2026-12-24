package com.memento.core.designsystem.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.memento.core.designsystem.theme.MementoColors
import kotlin.math.sin

// Centers of windows, antenna lights and stars on the night half of skyline.png.
// Only the illumination changes. All positions use the same crop as Modifier.skyline.
private val lamps = listOf(
    Offset(731f, 762f), Offset(752f, 774f), Offset(806f, 674f), Offset(830f, 674f),
    Offset(999f, 719f), Offset(1064f, 678f), Offset(1148f, 682f), Offset(1193f, 744f),
)
private val stars = listOf(Offset(745f, 201f), Offset(803f, 293f), Offset(1076f, 207f), Offset(1168f, 275f))

@Composable
internal fun AmbientSky(drift: State<Float>, scene: CompanionSceneState) {
    val night = MementoColors.dark
    val accent = MementoColors.VoiceKey
    Spacer(Modifier.fillMaxSize().graphicsLayer().drawWithCache {
        fun light(color: Color) = Brush.radialGradient(
            0f to color, .42f to color.copy(.42f), 1f to color.copy(0f),
            center = Offset.Zero, radius = 100f,
        )
        val gold = light(Color(0xFFFFE4A9))
        val bloom = light(accent)
        val white = light(Color.White)
        val w = size.width
        val h = size.height
        fun mapNight(point: Offset) = Offset((point.x - 629f) * w / 623f, point.y * h / 1254f)
        val windows = lamps.map(::mapNight)
        val sky = stars.map(::mapNight)
        onDrawBehind {
            val angle = drift.value * 6.283185f
            val voice = scene.level()
            if (night) {
                sky.forEachIndexed { i, at ->
                    val shine = (.5f + .5f * sin(angle * (3 + i) + i * 2f))
                    val arm = (1.1f + shine * 2f).dp.toPx()
                    val ink = Color.White.copy(.28f + .54f * shine)
                    glow(white, at, arm * 3, arm * 3, .27f * shine)
                    drawLine(ink, at - Offset(arm, 0f), at + Offset(arm, 0f), .7.dp.toPx())
                    drawLine(ink, at - Offset(0f, arm), at + Offset(0f, arm), .7.dp.toPx())
                }
                windows.forEachIndexed { i, at ->
                    val lit = (.5f + .5f * sin(angle * (2 + i % 4) + i * 3.4f))
                    val radius = (8f + lit * 4f).dp.toPx()
                    glow(if (i % 3 == 0) gold else bloom, at, radius, radius, lit * .5f)
                    drawCircle(Color(0xFFFFE4F5).copy(.76f * lit), 1.dp.toPx(), at)
                }
                glow(bloom, Offset(.84f * w, .40f * h), .33f * w, .17f * h, .07f + .045f * sin(angle * 2))
            } else {
                // Warm grazing light and a soft moving edge of shade across the clouds.
                val sun = .5f + .5f * sin(angle * 2)
                glow(gold, Offset(0f, .265f * h), w * (.29f + .09f * sun), .18f * h, .27f + .24f * sun)
                glow(white, Offset(w * (.25f + .22f * sin(angle)), h * .395f), .38f * w, .058f * h, .32f)
                glow(bloom, Offset(w * (.81f + .17f * sin(angle + 1f)), .45f * h), .36f * w, .07f * h, .19f)
            }
            if (voice > .01f) {
                glow(bloom, Offset(w * .5f, h * .39f), .61f * w, .27f * h, .34f * voice)
            }
        }
    })
}

private fun DrawScope.glow(brush: Brush, at: Offset, rx: Float, ry: Float, opacity: Float) {
    withTransform({
        translate(at.x, at.y)
        scale(rx / 100f, ry / 100f, Offset.Zero)
    }) {
        drawCircle(brush, 100f, Offset.Zero, alpha = opacity)
    }
}
