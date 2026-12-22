package com.memento.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/** Shared by the paper renderer, pen recipes and Material controls. */
@Immutable
class PaperPalette(val dark: Boolean) {
    val DeskLight = if (dark) Color(0xFF1D3740) else Color(0xFFD5EAE0)
    val Desk = if (dark) Color(0xFF152932) else Color(0xFFC7E1D8)
    val DeskDeep = if (dark) Color(0xFF0C1925) else Color(0xFFBFDBD1)
    val Paper = if (dark) Color(0xFF293C47) else Color(0xFFF8F5EE)
    val PaperShade = if (dark) Color(0xFF21343E) else Color(0xFFECE6DA)
    val Slip = if (dark) Color(0xFF283D4C) else Color(0xFFFBF8F1)
    val Card = if (dark) Color(0xFF304453) else Color(0xFFFBF6E9)
    val Pad = if (dark) Color(0xFF343F49) else Color(0xFFF8F2DE)
    val Kraft = if (dark) Color(0xFF4F4135) else Color(0xFFDCC8A3)
    val Photo = if (dark) Color(0xFF354854) else Color(0xFFFFFDF6)
    val Graph = if (dark) Color(0xFF293D45) else Color(0xFFF4F7EF)
    val Check = if (dark) Color(0xFF264140) else Color(0xFFDFE9D8)
    val SketchShade = if (dark) Color(0xFF030811) else Color(0xFF3A2C1E)

    val Ink = if (dark) Color(0xFFFFF2D9) else Color(0xFF2A2420)
    val InkSoft = if (dark) Color(0xFFE2E4D9) else Color(0xFF4A423B)
    val InkMuted = if (dark) Color(0xFFD3DED8) else Color(0xFF4A433C)
    val Pencil = if (dark) Color(0xFFA8BDBD) else Color(0xFF6B6660)
    val PencilText = if (dark) Color(0xFFBDCFCF) else Color(0xFF5A554E)
    val PencilMark = if (dark) Color(0xFF8CA2AA) else Color(0xFF8E887F)
    val Divider = if (dark) Color(0x38EBF5FF) else Color(0x262A2420)
    val RuleBlue = if (dark) Color(0xFF65818B) else Color(0xFF8FB0D4)
    val RuleRed = if (dark) Color(0xFFC77A70) else Color(0xFFD9776A)
    val PadRule = if (dark) Color(0xFF50636D) else Color(0xFFB2C3DC)
    val CheckRule = if (dark) Color(0xFF809EAD) else Color(0xFF7FA37C)

    val VoiceKey = if (dark) Color(0xFFFF9974) else Color(0xFFFF8961)
    val OnAccent = Color(0xFF2A2420)
    val Marker = if (dark) Color(0xFFFF9C74) else Color(0xFFDF6B3C)
    val MarkerText = if (dark) Color(0xFFFFB793) else Color(0xFFA4502A)
    val HeadingStroke = if (dark) Color(0xFF976328) else Color(0xFFFFD866)
    val Highlight = Color(0xFFF8DC4C)
    val Red = if (dark) Color(0xFFFF9988) else Color(0xFFC2412D)
    val Green = if (dark) Color(0xFF91DAB0) else Color(0xFF3B7A4B)
    val BlueInk = if (dark) Color(0xFF95D3FF) else Color(0xFF2C4F9E)
    val Wave = if (dark) Color(0xFF77CDBB) else Color(0xFF397B70)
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
