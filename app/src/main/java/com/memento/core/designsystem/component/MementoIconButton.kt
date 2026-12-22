package com.memento.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.memento.app.R
import com.memento.core.designsystem.looseleaf.ButtonSize
import com.memento.core.designsystem.looseleaf.ButtonVariant
import com.memento.core.designsystem.looseleaf.LL
import com.memento.core.designsystem.looseleaf.LLButton
import com.memento.core.designsystem.looseleaf.LooseleafIcon

/**
 * Looseleaf icon button: `variant="ghost"` glyph button by default (no disc, no ink outline);
 * `outline` gives a paper-filled button with the hand-drawn ink frame. Maps legacy drawable
 * resources onto the Looseleaf icon set so screens keep their existing call sites and semantics.
 */
@Composable
fun MementoIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LL.Ink,
    variant: ButtonVariant = ButtonVariant.Ghost,
) {
    LLButton(
        text = "",
        onClick = onClick,
        size = ButtonSize.IconLg,
        variant = variant,
        icon = looseleafIconFor(iconRes),
        contentColor = if (variant == ButtonVariant.Default) LL.OnAccent else tint,
        seed = "icon-$iconRes",
        modifier = modifier
            .size(48.dp)
            .semantics { this.contentDescription = contentDescription },
    )
}

/** Maps a Memento drawable to the corresponding Looseleaf icon name. */
fun looseleafIconFor(@DrawableRes iconRes: Int): String = when (iconRes) {
    R.drawable.ic_arrow_back -> "arrow-left"
    R.drawable.ic_search -> "search"
    R.drawable.ic_settings -> "settings-2"
    R.drawable.ic_history -> "rotate-ccw-clock"
    R.drawable.ic_mic -> "mic"
    R.drawable.ic_copy -> "copy"
    R.drawable.ic_delete -> "trash"
    R.drawable.ic_close -> "x"
    R.drawable.ic_spark -> "sparkles"
    else -> "file-text"
}

/** Plain Looseleaf icon, for spots that do not need a button wrapper. */
@Composable
fun MementoLooseleafIcon(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LL.Ink,
) {
    LooseleafIcon(name = name, modifier = modifier, size = size, tint = tint)
}
