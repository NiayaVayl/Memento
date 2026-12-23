package com.memento.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memento.core.designsystem.theme.MementoColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeywordChips(terms: List<String>, onKeyword: (String) -> Unit) {
    if (terms.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 8.dp)) {
        for (term in terms) {
            Text(
                "# $term",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = MementoColors.AccentDeep,
                modifier = Modifier.clip(RoundedCornerShape(10.dp))
                    .background(MementoColors.AccentDeep.copy(alpha = .10f))
                    .testTag("keyword-$term")
                    .clickable { onKeyword(term) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }
}
