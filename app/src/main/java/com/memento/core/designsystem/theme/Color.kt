package com.memento.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/** Shared by the paper renderer, pen recipes and Material controls. */
@Immutable
class PaperPalette(val dark: Boolean) {
    val DeskLight = if (dark) Color(0xFF201A35) else Color(0xFFD9EEFF)
    val Desk = if (dark) Color(0xFF111023) else Color(0xFFEDF6FF)
    val DeskDeep = if (dark) Color(0xFF100E1D) else Color(0xFFE0EEFF)
    val Paper = if (dark) Color(0xFF24213F) else Color(0xFFF7FAFF)
    val PaperShade = if (dark) Color(0xFF32314D) else Color(0xFFD6E5FD)
    val Slip = if (dark) Color(0xFF262441) else Color(0xFFF1FAFF)
    val Card = if (dark) Color(0xFF262443) else Color(0xFFF5FAFF)
    val Pad = if (dark) Color(0xFF20203B) else Color(0xFFF6FAFF)
    val Kraft = if (dark) Color(0xFF4F4135) else Color(0xFFDCC8A3)
    val Photo = if (dark) Color(0xFF272444) else Color(0xFFF1F7FF)
    val Graph = if (dark) Color(0xFF293D45) else Color(0xFFF4F7EF)
    val Check = if (dark) Color(0xFF264140) else Color(0xFFDFE9D8)
    val SketchShade = if (dark) Color(0xFF030811) else Color(0xFF3A2C1E)

    val Ink = if (dark) Color(0xFFF8F7FF) else Color(0xFF111D32)
    val InkSoft = if (dark) Color(0xFFE5E2F9) else Color(0xFF2B405C)
    val InkMuted = if (dark) Color(0xFFD3DED8) else Color(0xFF4A433C)
    val Pencil = if (dark) Color(0xFFA8BDBD) else Color(0xFF6B6660)
    val PencilText = if (dark) Color(0xFFC6C5E1) else Color(0xFF465E7D)
    val PencilMark = if (dark) Color(0xFF9994BD) else Color(0xFF879BB8)
    val Divider = if (dark) Color(0x38E6E0FF) else Color(0x20183A60)
    val RuleBlue = if (dark) Color(0xFF65818B) else Color(0xFF8FB0D4)
    val RuleRed = if (dark) Color(0xFFC77A70) else Color(0xFFD9776A)
    val PadRule = if (dark) Color(0xFF50636D) else Color(0xFFB2C3DC)
    val CheckRule = if (dark) Color(0xFF809EAD) else Color(0xFF7FA37C)

    val VoiceKey = if (dark) Color(0xFFFFB3E1) else Color(0xFF76E9FF)
    val OnAccent = if (dark) Color(0xFF101326) else Color(0xFF0B1E35)
    val Marker = if (dark) Color(0xFFFFA9DF) else Color(0xFF68DAFF)
    val MarkerText = if (dark) Color(0xFFFFB3DF) else Color(0xFF005CAD)
    val HeadingStroke = if (dark) Color(0xFF976328) else Color(0xFFFFD866)
    val Highlight = if (dark) Color(0xFFFFABDD) else Color(0xFF79DDFF)
    val Red = if (dark) Color(0xFFFF9988) else Color(0xFFC2412D)
    val Green = if (dark) Color(0xFF96F8CC) else Color(0xFF006D57)
    val BlueInk = if (dark) Color(0xFFC8C0FF) else Color(0xFF0056CC)
    val Wave = if (dark) Color(0xFFFFB4EF) else Color(0xFF006ABE)
    val Tangerine = Color(0xFFF59A2F)
    val Sky = Color(0xFF4AA8E8)
    val Lemon = Color(0xFFFBD63A)
    val Tomato = Color(0xFFE8483A)
    val Grass = Color(0xFF5DB85C)

    val StickyYellow = if (dark) Color(0xFF514933) else Color(0xFFF7E38A)
    val StickyYellowShade = Color(0xFFEFD472)
    val StickyGreen = if (dark) Color(0xFF344C42) else Color(0xFFCFE6A8)
    val StickyOrange = if (dark) Color(0xFF574238) else Color(0xFFF7C08E)
    val StickyPink = if (dark) Color(0xFF553C43) else Color(0xFFF6B8B0)
    val StickyBlue = if (dark) Color(0xFF2F485C) else Color(0xFFBCD8F0)
    val TapeEdge = if (dark) Color(0xFFDFBE80) else Color(0x598C8778)

    val Umber = SketchShade
    val OrangeText = MarkerText
    val InkYou = BlueInk
    val Focus = BlueInk
    val Hi = Highlight
    val Surface = Paper
    val SurfaceWarm = Card
    val Accent = Marker
    val AccentDeep = MarkerText
    val PrimaryText = Ink
    val SecondaryText = InkSoft
    val SecondaryTextDeep = PencilText
    val Success = Green
    val Error = Red
}

internal val DayPalette = PaperPalette(false)
internal val NightPalette = PaperPalette(true)
internal val LocalPalette = compositionLocalOf { DayPalette }

val MementoColors: PaperPalette
    @Composable get() = LocalPalette.current
