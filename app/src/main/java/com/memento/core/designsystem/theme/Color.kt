package com.memento.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Memento color tokens.
 *
 * Every color used by product UI must come from this file or from
 * [androidx.compose.material3.MaterialTheme.colorScheme], which is mapped from these tokens.
 * Page code must not hardcode colors.
 *
 * The base palette follows the product spec: warm ivory background, deep grey ink, low-saturation
 * warm-brown accent. A small set of related shades exists for depth and accessibility:
 *
 * - [AccentDeep] / [AccentLight] / [AccentShade] build the tactile tonal gradient of primary
 *   controls and keep text readable on the ivory background.
 * - [SecondaryTextDeep] keeps body-size secondary copy at a comfortable contrast ratio while the
 *   original #8E8980 stays available for decorative labels.
 * - [SurfaceWarm] / [RimLight] give elevated surfaces a soft, warm edge.
 */
object MementoColors {
    /** #F6F3ED – warm ivory page background. */
    val Background = Color(0xFFF6F3ED)

    /** #FFFFFF – elevated surfaces such as cards. */
    val Surface = Color(0xFFFFFFFF)

    /** #FBF8F3 – warm near-white for softly elevated surfaces. */
    val SurfaceWarm = Color(0xFFFBF8F3)

    /** #E8DFD2 – soft beige for secondary containers. */
    val Beige = Color(0xFFE8DFD2)

    /** #B69A7C – low-saturation warm brown brand accent. */
    val Accent = Color(0xFFB69A7C)

    /** #A28669 – light end of the warm-brown tonal gradient. */
    val AccentLight = Color(0xFFA28669)

    /** #8C7054 – accessible shade of [Accent] for text and primary controls. */
    val AccentDeep = Color(0xFF8C7054)

    /** #735B43 – deep end of the warm-brown tonal gradient. */
    val AccentShade = Color(0xFF735B43)

    /** #FFFBF5 – content placed on [AccentDeep]. */
    val OnAccent = Color(0xFFFFFBF5)

    /** #34332F – primary text. */
    val PrimaryText = Color(0xFF34332F)

    /** #8E8980 – decorative / label secondary text. */
    val SecondaryText = Color(0xFF8E8980)

    /** #6E6960 – accessible shade of [SecondaryText] for body-size copy. */
    val SecondaryTextDeep = Color(0xFF6E6960)

    /** #E8E3DA – hairlines and dividers. */
    val Divider = Color(0xFFE8E3DA)

    /** #78947D – success feedback. */
    val Success = Color(0xFF78947D)

    /** #C47770 – error feedback. */
    val Error = Color(0xFFC47770)

    /** Translucent light rim for tactile button edges. */
    val RimLight = Color(0x47FFFFFF)

    /** Fully transparent helper token for gradients and pressed overlays. */
    val Transparent = Color(0x00000000)
}
