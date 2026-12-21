package com.memento.core.designsystem.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.memento.app.R

/** Licenses for the bundled fonts are included in assets/licenses. */
val BrandSerifFamily = FontFamily(
    Font(R.font.instrument_serif_regular, weight = FontWeight.Normal),
)

/** Xiaolai is subsetted to strings.xml. Use only for fixed interface copy. */
val SketchHandFamily = FontFamily(Font(R.font.xiaolai_ui))

/** The complete Yozai Medium font supports free-form notes, queries and live text. */
val WritingFamily = FontFamily(Font(R.font.yozai_medium, weight = FontWeight.Medium))

val KevinSansFamily = FontFamily(
    Font(R.font.kevin_sans_regular, weight = FontWeight.Normal),
    Font(R.font.kevin_sans_bold, weight = FontWeight.Bold),
)

val DisplaySerifFamily = SketchHandFamily
