package com.memento.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Motion language: short travel distances, slightly decelerated curves and soft springs.
 * Motion must support the content, never compete with it (recording and inference always win).
 */
object MementoMotion {
    /** Emphasized decelerate – enters briskly, settles slowly. */
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    /** Standard easing for colour and opacity changes. */
    val Standard: Easing = FastOutSlowInEasing

    /** Page transition. */
    const val ENTER_MS = 340
    const val EXIT_MS = 200

    /** Staggered home reveal. */
    const val REVEAL_MS = 620
    const val REVEAL_ALPHA_MS = 460

    /** Continuous ambient motion. */
    const val HALO_MS = 3200
    const val ORBIT_MS = 22000

    /** Press release spring for the capture button and smaller controls. */
    val PressSpring: SpringSpec<Float> = spring(dampingRatio = 0.55f, stiffness = 650f)
    val DockPressSpring: SpringSpec<Float> = spring(dampingRatio = 0.6f, stiffness = 600f)

    fun <T> reveal(delayMillis: Int = 0): TweenSpec<T> = tween(
        durationMillis = REVEAL_MS,
        delayMillis = delayMillis,
        easing = Emphasized,
    )

    fun <T> fade(
        delayMillis: Int = 0,
        durationMillis: Int = REVEAL_ALPHA_MS,
    ): TweenSpec<T> = tween(
        durationMillis = durationMillis,
        delayMillis = delayMillis,
        easing = Standard,
    )

    fun <T> enter(): TweenSpec<T> = tween(durationMillis = ENTER_MS, easing = Emphasized)

    fun <T> exit(): TweenSpec<T> = tween(durationMillis = EXIT_MS, easing = Standard)
}
