package com.memento.core.designsystem.theme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.toOffset
import kotlin.math.hypot
import kotlin.math.max

enum class ThemeMode {
    System, Light, Dark;

    fun isDark(systemDark: Boolean) = this == Dark || (this == System && systemDark)
}

val LocalThemeMode = compositionLocalOf { ThemeMode.System }
val LocalChangeTheme = compositionLocalOf<(ThemeMode, Offset?) -> Unit> { { _, _ -> } }

internal fun revealRadius(width: Float, height: Float, origin: Offset): Float =
    hypot(max(origin.x, width - origin.x), max(origin.y, height - origin.y))

private class ThemeTarget {
    var coordinates: LayoutCoordinates? = null
    var press: Offset? = null

    fun center(): Offset? = coordinates?.takeIf { it.isAttached }?.let {
        it.localToRoot(it.size.center.toOffset())
    }
}

/** Observe the actual press without consuming scroll gestures or bypassing accessible clicks. */
@Composable
fun Modifier.themeChoice(mode: ThemeMode, actionLabel: String? = null): Modifier {
    val target = remember { ThemeTarget() }
    val change = LocalChangeTheme.current
    val active = LocalThemeMode.current == mode
    val option = actionLabel == null
    return this
        .onGloballyPositioned { target.coordinates = it }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                target.press = target.coordinates?.localToRoot(down.position)
                // Clickable handles up in Main. Clear after it, including cancelled scrolls.
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                } while (event.changes.any { it.pressed })
                target.press = null
            }
        }
        .semantics { if (option) selected = active }
        .clickable(
            role = if (option) Role.RadioButton else Role.Button,
            onClickLabel = actionLabel,
        ) { change(mode, target.press ?: target.center()) }
}
