package com.memento.presentation.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.memento.core.designsystem.component.SignalMark
import com.memento.core.designsystem.looseleaf.LL
import com.memento.core.designsystem.looseleaf.Paper
import com.memento.core.designsystem.looseleaf.ShadowKind
import com.memento.core.designsystem.looseleaf.Stock
import com.memento.core.designsystem.looseleaf.TapePlacement
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoTextStyles


@Composable
fun EmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Paper(
        modifier = modifier.fillMaxWidth(),
        stock = Stock.Paper,
        seed = "empty-$title",
        shadow = ShadowKind.Paper,
        tape = TapePlacement.Top,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SignalMark(Modifier.size(45.dp))
            Spacer(Modifier.height(MementoDimens.Space20))
            Text(
                text = title,
                style = MementoTextStyles.SectionTitle,
                color = LL.Ink,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(MementoDimens.Space8))
            Text(
                text = description,
                style = MementoTextStyles.PoeticBody,
                color = LL.InkSoft,
                textAlign = TextAlign.Center,
            )
        }
    }
}
