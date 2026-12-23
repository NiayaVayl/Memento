package com.memento.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.memento.core.designsystem.theme.MementoColors

/** The glass disc is inset so that the entire 48 dp control remains tappable. */
@Composable
fun MementoIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MementoColors.Ink,
    variant: ButtonVariant = ButtonVariant.Ghost,
) {
    val fill = MementoColors.Paper.copy(.44f)
    val rim = Color.White.copy(if (MementoColors.dark) .25f else .5f)
    GlassButton(
        text = "",
        onClick = onClick,
        size = ButtonSize.IconLg,
        variant = variant,
        icon = iconRes,
        contentColor = if (variant == ButtonVariant.Default) MementoColors.OnAccent else tint,
        modifier = modifier
            .size(48.dp)
            .drawBehind {
                drawCircle(fill, 19.dp.toPx())
                drawCircle(rim, 19.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
            .semantics { this.contentDescription = contentDescription },
    )
}
