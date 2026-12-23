package com.memento.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag

@Composable
fun MementoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    testTag: String? = null,
    variant: ButtonVariant = ButtonVariant.Default,
    contentColor: Color? = null,
) {
    GlassButton(
        text = text,
        onClick = onClick,
        enabled = enabled,
        variant = variant,
        size = ButtonSize.Lg,
        contentColor = contentColor,
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    )
}
