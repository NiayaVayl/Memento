package com.memento.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing

object MementoMotion {
    /** Emphasized decelerate – enters briskly, settles slowly. */
    val Emphasized: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    /** Standard easing for colour and opacity changes. */
    val Standard: Easing = FastOutSlowInEasing

    /** Page transition. */
    const val ENTER_MS = 340
    const val EXIT_MS = 200

    /** Related notes turn inside the current glass panel. */
    const val NOTE_TURN_MS = 360
    const val NOTE_SHIFT_DP = 16
}
