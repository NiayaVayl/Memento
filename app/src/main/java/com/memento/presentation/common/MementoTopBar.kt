package com.memento.presentation.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.MementoIconButton
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens

/**
 * Shared top bar: circular back action, centered editorial title and optional trailing actions.
 * Used by every secondary screen so navigation affordances stay identical.
 */
@Composable
fun MementoTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(MementoDimens.TopBarHeight)
            .padding(horizontal = MementoDimens.Space8),
        contentAlignment = Alignment.Center,
    ) {
        MementoIconButton(
            iconRes = R.drawable.ic_arrow_back,
            contentDescription = stringResource(R.string.common_back),
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .testTag(TestTags.BACK_BUTTON),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MementoColors.PrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(horizontal = 56.dp)
                .testTag(TestTags.TOP_BAR_TITLE),
        )
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}
