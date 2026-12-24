package com.memento.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.core.designsystem.theme.MementoPalette

@Composable
fun GlassPanel(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.glass(), content = content)
}

@Composable
fun MementoIcon(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = MementoColors.Ink,
) {
    Icon(painterResource(icon), contentDescription = null, modifier = modifier.size(size), tint = tint)
}

enum class ButtonVariant { Default, Destructive, Ghost }

enum class ButtonSize(val height: Dp, val padH: Dp, val textSize: Int, val iconSize: Dp) {
    Sm(32.dp, 12.dp, 15, 16.dp),
    Lg(40.dp, 24.dp, 17, 18.dp),
    IconSm(32.dp, 0.dp, 16, 16.dp),
    IconLg(48.dp, 0.dp, 18, 24.dp),
}

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Default,
    size: ButtonSize = ButtonSize.Lg,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
    contentColor: Color? = null,
) {
    val colors = MementoColors
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val sink by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = MementoMotion.press(pressed && enabled),
        label = "button_press_sink",
    )
    val isIcon = icon != null
    val textColor = contentColor ?: when (variant) {
        ButtonVariant.Default -> colors.OnAccent
        ButtonVariant.Destructive -> colors.Slip
        ButtonVariant.Ghost -> colors.Ink
    }
    Box(
        modifier = modifier
            .height(size.height)
            .then(if (isIcon) Modifier.width(size.height) else Modifier.defaultMinSize(minWidth = 24.dp))
            .graphicsLayer {
                translationY = sink * 1.5.dp.toPx()
                scaleX = 1f - sink * if (isIcon) .095f else .035f
                scaleY = scaleX
                alpha = if (enabled) 1f else 0.6f
            }
            .drawBehind {
                drawButtonBackground(colors, variant, pressed && enabled)
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = if (isIcon) 0.dp else size.padH),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            MementoIcon(icon, size = size.iconSize, tint = textColor)
        } else {
            Text(
                text = text,
                style = MementoTextStyles.ButtonLabel.copy(fontSize = size.textSize.sp),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun DrawScope.drawButtonBackground(colors: MementoPalette, variant: ButtonVariant, pressed: Boolean) {
    val paint = when (variant) {
        ButtonVariant.Default -> colors.Marker
        ButtonVariant.Destructive -> colors.Red
        ButtonVariant.Ghost -> if (pressed) colors.Ink.copy(.09f) else Color.Transparent
    }
    drawRoundRect(paint, cornerRadius = CornerRadius(size.height / 2))
}

@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val active = MementoColors.MarkerText
    androidx.compose.material3.Switch(
        checked = checked, onCheckedChange = onCheckedChange, modifier = modifier,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedTrackColor = active, checkedThumbColor = MementoColors.Paper,
            uncheckedThumbColor = MementoColors.PencilText, uncheckedTrackColor = MementoColors.PaperShade,
            uncheckedBorderColor = MementoColors.Divider,
        ),
    )
}

@Composable
fun GlassSeparator(
    modifier: Modifier = Modifier,
    alpha: Float = 0.25f,
) {
    Box(modifier.fillMaxWidth().height(1.dp).background(MementoColors.Divider.copy(alpha = alpha * .45f)))
}

@Composable
fun GlassInputGroup(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    @DrawableRes leadingIcon: Int? = null,
    trailing: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    textStyle: TextStyle = MementoTextStyles.ButtonLabel.copy(fontSize = 17.sp),
    height: Dp = 40.dp,
) {
    val colors = MementoColors
    val interactionSource = remember { MutableInteractionSource() }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        textStyle = textStyle.copy(color = colors.Ink),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.Focus),
        interactionSource = interactionSource,
        modifier = modifier,
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .glass(18.dp)
                    .padding(start = if (leadingIcon != null) 12.dp else 0.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingIcon != null) {
                    MementoIcon(leadingIcon, size = 20.dp, tint = colors.InkMuted)
                    Spacer(Modifier.width(10.dp))
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(text = placeholder, style = textStyle, color = colors.PencilText, maxLines = 1)
                    }
                    inner()
                }
                if (trailing != null) trailing()
            }
        },
    )
}

@Composable
fun GlassDialog(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dialogTestTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (dialogTestTag != null) Modifier.testTag(dialogTestTag) else Modifier)
                    .then(modifier),
            ) {
                Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp), content = content)
            }
        }
    }
}

@Composable
fun GlassAlertDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
    dialogTestTag: String? = null,
    confirmTestTag: String? = null,
) {
    val colors = MementoColors
    GlassDialog(
        onDismiss = onDismiss,
        dialogTestTag = dialogTestTag,
    ) {
        Text(
            text = title,
            style = MementoTextStyles.SectionTitle,
            color = colors.Ink,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = message,
            style = MementoTextStyles.PoeticBody.copy(fontSize = 15.sp, lineHeight = 23.sp),
            color = colors.InkSoft,
        )
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassButton(
                text = dismissText,
                onClick = onDismiss,
                variant = ButtonVariant.Ghost,
                size = ButtonSize.Sm,
            )
            Spacer(Modifier.width(8.dp))
            GlassButton(
                text = confirmText,
                onClick = onConfirm,
                variant = if (danger) ButtonVariant.Destructive else ButtonVariant.Default,
                size = ButtonSize.Sm,
                modifier = if (confirmTestTag != null) Modifier.testTag(confirmTestTag) else Modifier,
            )
        }
    }
}

@Composable
fun GlassRadio(
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    androidx.compose.material3.RadioButton(
        selected, onClick = null, modifier = modifier,
        colors = androidx.compose.material3.RadioButtonDefaults.colors(
            selectedColor = MementoColors.MarkerText, unselectedColor = MementoColors.PencilText,
        ),
    )
}
