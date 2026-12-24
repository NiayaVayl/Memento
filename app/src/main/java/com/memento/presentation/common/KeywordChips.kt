package com.memento.presentation.common

import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun KeywordChips(
    terms: List<String>,
    query: String? = null,
    autoScroll: Boolean = false,
    onKeyword: (String) -> Unit,
) {
    if (terms.isEmpty()) return
    val needle = query?.trim().orEmpty()
    val ordered = remember(terms, needle) {
        if (needle.isEmpty()) terms else terms.sortedBy {
            when {
                it.equals(needle, ignoreCase = true) -> 0
                it.contains(needle, ignoreCase = true) -> 1
                else -> 2
            }
        }
    }
    key(ordered, needle) {
        val scroll = rememberScrollState()
        val overflow = scroll.maxValue in 1 until Int.MAX_VALUE
        val playback = if (autoScroll && overflow) Modifier.autoPan(scroll) else Modifier
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(top = 8.dp).fillMaxWidth()
                .testTag("keyword-track")
                .then(playback)
                .then(if (overflow) Modifier.fadingEdges(scroll) else Modifier)
                .horizontalScroll(scroll),
        ) {
            for (term in ordered) key(term) {
                KeywordChip(term, needle.isNotEmpty() && term.contains(needle, ignoreCase = true), onKeyword)
            }
        }
    }
}

/** Only mask the clipped edge. Keep the first and last labels fully legible at rest. */
private fun Modifier.fadingEdges(scroll: ScrollState) = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}.drawWithCache {
    val width = minOf(18.dp.toPx(), size.width / 4)
    val left = Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), endX = width)
    val right = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = size.width - width)
    val ltr = layoutDirection == LayoutDirection.Ltr
    onDrawWithContent {
        drawContent()
        val before = scroll.value
        val after = scroll.maxValue - before
        fun fade(mask: Brush, hidden: Int) {
            if (hidden > 0) drawRect(mask, alpha = (hidden / (width * .6f)).coerceAtMost(1f), blendMode = BlendMode.DstOut)
        }
        fade(left, if (ltr) before else after)
        fade(right, if (ltr) after else before)
    }
}

/** Observe contact without consuming it. A chip tap or a drag always wins over playback. */
@Composable
private fun Modifier.autoPan(scroll: ScrollState): Modifier {
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val accessibility = LocalContext.current.getSystemService(AccessibilityManager::class.java)
    if (scale == 0f || !LocalWindowInfo.current.isWindowFocused || accessibility?.isTouchExplorationEnabled == true) {
        return this
    }
    var visible by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    val speed = with(LocalDensity.current) { 15.dp.toPx() } / scale
    if (visible && !touched) {
        LaunchedEffect(scroll, scroll.maxValue, speed) {
            var forward = scroll.canScrollForward
            while (isActive) {
                delay(2_000)
                if (scroll.isScrollInProgress) continue
                if (!scroll.canScrollForward) forward = false
                if (!scroll.canScrollBackward) forward = true
                val start = withFrameNanos { it }
                var last = start
                while (if (forward) scroll.canScrollForward else scroll.canScrollBackward) {
                    val now = withFrameNanos { it }
                    if (touched || scroll.isScrollInProgress) break
                    val dt = (now - last).coerceAtMost(64_000_000L) / 1_000_000_000f
                    val remaining = if (forward) scroll.maxValue - scroll.value else scroll.value
                    val ramp = minOf(1f, (now - start) / 300_000_000f, remaining / (speed * .2f))
                    val distance = speed * dt * ramp.coerceAtLeast(.2f)
                    // Don't hold a scroll mutation between frames: that would swallow the first tap.
                    scroll.scrollBy(if (forward) distance else -distance)
                    last = now
                }
            }
        }
    }
    return onGloballyPositioned { visible = !it.boundsInWindow().isEmpty }
        .pointerInput(scroll) {
            awaitPointerEventScope {
                while (true) {
                    touched = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
                }
            }
        }
}

@Composable
private fun KeywordChip(term: String, matched: Boolean, onKeyword: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val tint = MementoColors.AccentDeep
    val glint = if (MementoColors.dark) Color.White.copy(.22f) else Color.White.copy(.75f)
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val depth by animateFloatAsState(if (pressed) 1f else 0f, MementoMotion.press(pressed), label = "chip")
    val sheen = remember { Animatable(1f) }
    Text(
        term,
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
        color = tint,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.graphicsLayer {
            scaleX = 1f - depth * .05f
            scaleY = scaleX
        }.clip(RoundedCornerShape(10.dp))
            .drawWithCache {
                val streak = Brush.linearGradient(
                    listOf(glint.copy(0f), glint, glint.copy(0f)),
                    end = Offset(size.width * .55f, size.height * .35f),
                )
                val glass = Brush.verticalGradient(listOf(tint.copy(.14f), tint.copy(.075f)))
                onDrawBehind {
                    drawRect(glass)
                    drawRect(tint.copy((if (matched) .10f else 0f) + depth.coerceIn(0f, 1f) * .08f))
                    if (sheen.value < 1f) {
                        translate(left = size.width * (1.7f * sheen.value - .65f)) { drawRect(streak) }
                    }
                }
            }
            .testTag("keyword-$term")
            .clickable(interactionSource = interactions, indication = null) {
                scope.launch {
                    sheen.snapTo(0f)
                    sheen.animateTo(1f, tween(180, easing = MementoMotion.Standard))
                }
                onKeyword(term)
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
    )
}
