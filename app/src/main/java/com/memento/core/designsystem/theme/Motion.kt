package com.memento.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

object MementoMotion {
    /** Emphasized decelerate – enters briskly, settles slowly. */
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    /** Standard easing for colour and opacity changes. */
    val Standard: Easing = FastOutSlowInEasing

    /** Quick press, small elastic return. Compose applies the system animator scale. */
    fun press(pressed: Boolean): FiniteAnimationSpec<Float> =
        if (pressed) tween(85, easing = Emphasized) else spring(dampingRatio = .68f, stiffness = 640f)

    /** Page transition. */
    const val ENTER_MS = 340
    const val EXIT_MS = 200

    /** Related notes turn inside the current glass panel. */
    const val NOTE_TURN_MS = 360
    const val NOTE_SHIFT_DP = 16
}
