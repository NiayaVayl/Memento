package com.memento.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Memento color tokens.
 *
 * Every color used by product UI must come from this file or from
 * [androidx.compose.material3.MaterialTheme.colorScheme], which is mapped from these tokens.
 * Page code must not hardcode colors.
 *
 * [AccentDeep] and [SecondaryTextDeep] are derived shades of the brand tokens. They exist so
 * interactive elements and body-size secondary copy keep readable contrast on the warm ivory
 * background (brand Accent #B69A7C and SecondaryText #8E8980 are intentionally low contrast on
 * their own and are reserved for decorative / label use).
 */
object MementoColors {
    /** #F6F3ED – warm ivory page background. */
    val Background = Color(0xFFF6F3ED)

    /** #FFFFFF – elevated surfaces such as note cards. */
    val Surface = Color(0xFFFFFFFF)

    /** #E8DFD2 – soft beige for secondary containers. */
    val Beige = Color(0xFFE8DFD2)

    /** #B69A7C – low-saturation warm brown brand accent. */
    val Accent = Color(0xFFB69A7C)

    /** #8C7054 – accessible shade of [Accent] for text and primary controls. */
    val AccentDeep = Color(0xFF8C7054)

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
}
