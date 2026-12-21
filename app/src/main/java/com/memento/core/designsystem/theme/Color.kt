package com.memento.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Memento color tokens — "Looseleaf / 手绘纸本" palette (Phase 14).
 *
 * Direction: a sage-green desk, warm paper sheets, ink-brown text, marker-orange accents and a
 * few highlighter/sticky colours. It adapts the *system* of the Looseleaf component library
 * (https://kevintngo.github.io/looseleaf — hand-drawn ink outlines, paper stock, tape, sticky
 * notes, marker highlights) to native Compose. Looseleaf is a React library; no web code is
 * bundled and no Tailwind is introduced.
 *
 * Every text/background pair used by the UI meets WCAG AA (4.5:1 for normal text) on paper:
 *  - [Ink] on [Paper] ≈ 14.1:1; [InkSoft] ≈ 9.0:1; [PencilText] ≈ 6.8:1
 *  - [MarkerText] (orange-brown) on [Paper] ≈ 5.1:1; [Red] ≈ 4.7:1; [Green] ≈ 4.7:1
 *  - [Paper] on [Red] ≈ 4.7:1; [Ink] on [Marker] ≈ 4.6:1
 *  - [Paper] on [Desk] ≈ 1.5:1 (paper is a surface, not text); text always sits on paper.
 * Marker/highlighter/sticky colours are decorative fills only, never small text on paper.
 */
object MementoColors {
    // ---- Desk ----------------------------------------------------------------
    /** #C7E1D8 – sage desk backdrop. */
    val Desk = Color(0xFFC7E1D8)

    /** #BFDBD1 – deeper desk edge for the vignette. */
    val DeskDeep = Color(0xFFBFDBD1)

    // ---- Paper stocks --------------------------------------------------------
    /** #F8F5EE – main paper sheet. */
    val Paper = Color(0xFFF8F5EE)

    /** #ECE6DA – paper shade for curled bottoms and inset areas. */
    val PaperShade = Color(0xFFECE6DA)

    /** #FBF8F1 – a brighter slip of paper. */
    val Slip = Color(0xFFFBF8F1)

    /** #FBF6E9 – warm card stock. */
    val Card = Color(0xFFFBF6E9)

    /** #F8F2DE – lined pad paper. */
    val Pad = Color(0xFFF8F2DE)

    /** #DCC8A3 – kraft paper / secondary container. */
    val Kraft = Color(0xFFDCC8A3)

    /** #FFFDF6 – photo/white card. */
    val Photo = Color(0xFFFFFDF6)

    // ---- Ink -----------------------------------------------------------------
    /** #2A2420 – primary ink. */
    val Ink = Color(0xFF2A2420)

    /** #4A423B – soft ink for secondary copy. */
    val InkSoft = Color(0xFF4A423B)

    /** #5A554E – pencil text (placeholder, meta). */
    val PencilText = Color(0xFF5A554E)

    /** #8E887F – pencil marks / hairlines (decorative). */
    val PencilMark = Color(0xFF8E887F)

    /** Warm shadow tint for hand-drawn sheets. */
    val SketchShade = Color(0xFF3A2C1E)

    // ---- Marker / accents ----------------------------------------------------
    /** #DF6B3C – marker orange (fills, active states, primary buttons). */
    val VoiceKey = Color(0xFFFF8961)
    val Marker = Color(0xFFDF6B3C)

    /** #A4502A – orange-brown text (AA on paper). */
    val MarkerText = Color(0xFFA4502A)

    /** #F8DC4C – highlighter yellow. */
    val Highlight = Color(0xFFF8DC4C)

    /** #C2412D – red felt (destructive, recording stop). */
    val Red = Color(0xFFC2412D)

    /** #3B7A4B – green felt (success). */
    val Green = Color(0xFF3B7A4B)

    /** #2C4F9E – blue ink (links, input caret). */
    val BlueInk = Color(0xFF2C4F9E)

    /** #F59A2F – tangerine marker. */
    val Tangerine = Color(0xFFF59A2F)

    /** #4AA8E8 – sky marker. */
    val Sky = Color(0xFF4AA8E8)

    // ---- Sticky notes --------------------------------------------------------
    /** #F7E38A – yellow sticky note. */
    val StickyYellow = Color(0xFFF7E38A)

    /** #EFD472 – yellow sticky shade. */
    val StickyYellowShade = Color(0xFFEFD472)

    /** #CFE6A8 – green sticky note. */
    val StickyGreen = Color(0xFFCFE6A8)

    /** #C3DA97 – green sticky shade. */
    val StickyGreenShade = Color(0xFFC3DA97)

    /** #F7C08E – orange sticky note. */
    val StickyOrange = Color(0xFFF7C08E)

    /** #EDB17E – orange sticky shade. */
    val StickyOrangeShade = Color(0xFFEDB17E)

    /** #F6B8B0 – pink sticky note. */
    val StickyPink = Color(0xFFF6B8B0)

    /** #EBA8A0 – pink sticky shade. */
    val StickyPinkShade = Color(0xFFEBA8A0)

    /** #BCD8F0 – blue sticky note. */
    val StickyBlue = Color(0xFFBCD8F0)

    /** #ACCAE4 – blue sticky shade. */
    val StickyBlueShade = Color(0xFFACCAE4)

    // ---- Tape ----------------------------------------------------------------
    /** Translucent cream tape. */
    val Tape = Color(0x80F6F4EC)

    /** Tape edge line. */
    val TapeEdge = Color(0x598C8778)

    // ---- Semantic aliases used by shared components --------------------------
    /** Page background = desk. */
    val Background = Desk

    /** Elevated surface = paper sheet. */
    val Surface = Paper

    /** Slightly lifted surface = card stock. */
    val SurfaceWarm = Card

    /** Secondary container = kraft/beige. */
    val Beige = Kraft

    /** Primary brand accent = marker orange. */
    val Accent = Marker

    /** Light end of the marker gradient. */
    val AccentLight = Tangerine

    /** Accessible accent for text on paper. */
    val AccentDeep = MarkerText

    /** Deep end of the marker gradient. */
    val AccentShade = Color(0xFFB8532A)

    /** Content on [Accent] (ink reads best on marker orange). */
    val OnAccent = Ink

    /** Primary text. */
    val PrimaryText = Ink

    /** Secondary text. */
    val SecondaryText = InkSoft

    /** Deeper secondary text for body-size copy. */
    val SecondaryTextDeep = PencilText

    /** Decorative labels. */
    val TertiaryText = PencilMark

    /** Hairlines. */
    val Divider = Color(0x262A2420)

    /** Success feedback. */
    val Success = Green

    /** Error feedback. */
    val Error = Red

    /** Translucent light rim for tactile edges. */
    val RimLight = Color(0x66FFFFFF)

    /** Fully transparent helper token. */
    val Transparent = Color(0x00000000)
}
