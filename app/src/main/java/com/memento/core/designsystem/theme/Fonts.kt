package com.memento.core.designsystem.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.memento.app.R

/**
 * Bundled brand typefaces. Both families are licensed under the SIL Open Font License 1.1;
 * license texts ship in `assets/licenses/`.
 *
 * - [BrandSerifFamily] – Instrument Serif, used only for the Latin "Memento" wordmark.
 * - [DisplaySerifFamily] – Noto Serif SC, subsetted to the UI charset by
 *   `scripts/build_fonts.py` and instantiated at Regular / Medium / SemiBold.
 *
 * Body copy, controls and labels intentionally stay on the system sans-serif family so dynamic
 * user content (future notes in any language) stays fully covered without a 25 MB font payload.
 */
val BrandSerifFamily = FontFamily(
    Font(R.font.instrument_serif_regular, weight = FontWeight.Normal),
)

val DisplaySerifFamily = FontFamily(
    Font(R.font.noto_serif_sc_ui_regular, weight = FontWeight.Normal),
    Font(R.font.noto_serif_sc_ui_medium, weight = FontWeight.Medium),
    Font(R.font.noto_serif_sc_ui_semibold, weight = FontWeight.SemiBold),
)
