package com.memento.core.designsystem.theme

import androidx.compose.ui.unit.dp

/**
 * Spacing, radius and sizing tokens — sketchbook edition.
 *
 * The scale keeps the 4dp rhythm with a 25%+ adjacency (4, 8, 12, 16, 20, 24, 32, 40, 48, 56,
 * 64, 72). Screens use 24dp horizontal margins. Group spacing exceeds inner spacing: sections
 * are separated by [Space24] / [Space32], items inside a section by [Space8] / [Space12].
 */
object MementoDimens {
    val Space2 = 2.dp
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space20 = 20.dp
    val Space24 = 24.dp
    val Space32 = 32.dp
    val Space40 = 40.dp
    val Space48 = 48.dp
    val Space56 = 56.dp
    val Space64 = 64.dp
    val Space72 = 72.dp

    val ScreenHorizontal = 24.dp

    /** Minimum comfortable touch target. */
    val MinTouchTarget = 48.dp

    /** Height of the top bar (secondary screens). */
    val TopBarHeight = 64.dp

    /** Height of the floating bottom dock on Home. */
    val DockHeight = 60.dp

    /** Card corner radius (hand-drawn corners are slightly smaller than glass). */
    val CardCorner = 18.dp

    /** Sheet corner radius for paper cards. */
    val SketchCorner = 16.dp

    /** Sticky-note corner radius. */
    val StickyCorner = 12.dp

    /** Small container / input corner radius. */
    val SmallCorner = 12.dp

    /** Pill / primary button corner radius. */
    val PillCorner = 28.dp

    val MicButtonSize = 140.dp
    val MicHaloSize = 168.dp

    /** Diameter of the focal ornament on placeholder pages. */
    val OrnamentSize = 112.dp

    /** Size of the accent period after the wordmark. */
    val BrandDotSize = 5.dp

    /** Width of the marker underline / rule. */
    val RuleWidth = 2.dp
    val RuleWidthBold = 3.dp

    /** Width of the floating recent-note card on Home. */
    val RecentCardWidth = 240.dp

    /** Height of the search input and primary action. */
    val InputHeight = 52.dp
    val PrimaryButtonHeight = 56.dp

    /** Diameter of the in-page circular control (record stop / play). */
    val ControlSize = 96.dp
    val ControlSizeSmall = 44.dp
}

/**
 * Elevation tokens: hand-drawn depth comes from layered shadows + slight tilt, not from glass.
 * Kept as a small set so shadows stay consistent across screens.
 */
object MementoElevation {
    /** Flat (no shadow; ink outline only). */
    val Flat = 0.dp

    /** Contact: pressed buttons, chips. */
    val Contact = 2.dp

    /** Raised: sticky notes, small controls. */
    val Raised = 4.dp

    /** Floating: the capture orb, the bottom dock. */
    val Floating = 8.dp

    /** Overlay: dialogs, menus. */
    val Overlay = 12.dp
}
