package com.memento.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Round lettering for short headings, pen strokes for longer passages and metadata. */
val MementoTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 40.sp,
        lineHeight = 50.sp,
        letterSpacing = 0.sp,
    ),
    displayMedium = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 34.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp,
    ),
    displaySmall = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 30.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 38.sp,
        letterSpacing = 0.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 34.sp,
        letterSpacing = 0.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.4.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.2.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = WritingFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = WritingFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = WritingFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = WritingFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = WritingFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = WritingFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.6.sp,
    ),
)

/**
 * Named styles for roles that do not map cleanly onto Material's type scale.
 */
object MementoTextStyles {
    /** Latin-only wordmark; Kevin Sans, paired with the notebook mark. */
    val Wordmark = TextStyle(
        fontFamily = KevinSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 29.sp,
        lineHeight = 38.sp,
        letterSpacing = 0.sp,
    )

    /** Small editorial meta line: "12月15日 · 星期二". */
    val DateLabel = TextStyle(
        fontFamily = WritingFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.3.sp,
    )

    /** Hero question; the single most prominent line on Home. */
    val Greeting = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 27.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.55.sp,
    )

    /** Small supporting line under the greeting. */
    val HeroSubtitle = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.3.sp,
    )

    /** Section heading ("最近记录"). */
    val SectionTitle = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.4.sp,
    )

    /** Poetic empty-state sentence. */
    val PoeticBody = TextStyle(
        fontFamily = WritingFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.2.sp,
    )

    /** Small tracked label above a section or screen title. */
    val Eyebrow = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.4.sp,
    )

    /** Label inside the floating bottom dock. */
    val DockLabel = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.2.sp,
    )

    /** Editorial numeral ("01", "02"); Instrument Serif. */
    val Index = TextStyle(
        fontFamily = BrandSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.5.sp,
    )

    /** Oversized decorative quote mark; always low-opacity, never read by screen readers. */
    val Quote = TextStyle(
        fontFamily = BrandSerifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 88.sp,
        lineHeight = 88.sp,
        letterSpacing = 0.sp,
    )

    /** Timer digits; tabular figures so the width never jumps. */
    val Timer = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 40.sp,
        lineHeight = 44.sp,
        letterSpacing = 1.sp,
        fontFeatureSettings = "tnum",
    )

    /** Editable title in the same handwriting as the note. */
    val NoteTitle = TextStyle(
        fontFamily = WritingFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp,
    )

    /** Editable note body / live transcript: 18sp with a 29sp line height. */
    val ReadingBody = TextStyle(
        fontFamily = WritingFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 29.sp,
        letterSpacing = 0.35.sp,
    )

    /** Fixed button label. */
    val ButtonLabel = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    )

    /** Looseleaf badge label (14px default). */
    val BadgeLabel = TextStyle(
        fontFamily = SketchHandFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    )
}
