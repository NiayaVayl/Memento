package com.memento.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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

/** The glass disc is inset so that the entire 48 dp control remains tappable. */
@Composable
fun MementoIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LL.Ink,
    variant: ButtonVariant = ButtonVariant.Ghost,
) {
    val fill = LL.Paper.copy(.44f)
    val rim = Color.White.copy(if (LL.dark) .25f else .5f)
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
            .drawBehind {
                drawCircle(fill, 19.dp.toPx())
                drawCircle(rim, 19.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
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
