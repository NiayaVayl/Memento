package com.memento.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.memento.core.designsystem.looseleaf.ButtonSize
import com.memento.core.designsystem.looseleaf.ButtonVariant
import com.memento.core.designsystem.looseleaf.LL
import com.memento.core.designsystem.looseleaf.LLButton

/**
 * Full-width primary action, drawn as the Looseleaf `Button` (default variant): a marker band
 * fill, hand-drawn ink outline, contact line and the 1px press sink. Uses the same recipe and
 * geometry as the library instead of a bespoke pill.
 */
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
    LLButton(
        text = text,
        onClick = onClick,
        enabled = enabled,
        variant = variant,
        size = ButtonSize.Lg,
        seed = "primary-$text",
        contentColor = contentColor,
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    )
}
