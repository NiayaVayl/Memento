package com.memento.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.memento.app.R
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoTextStyles

/** Calm empty-state surface shared by History and Search. */
@Composable
fun EmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MementoDimens.CardCorner))
            .background(MementoColors.SurfaceWarm.copy(alpha = 0.7f))
            .border(1.dp, MementoColors.Divider, RoundedCornerShape(MementoDimens.CardCorner))
            .padding(horizontal = MementoDimens.Space24, vertical = MementoDimens.Space40),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MementoColors.Beige.copy(alpha = 0.6f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_spark),
                contentDescription = null,
                tint = MementoColors.AccentDeep,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(MementoDimens.Space20))
        Text(
            text = title,
            style = MementoTextStyles.SectionTitle,
            color = MementoColors.PrimaryText,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(MementoDimens.Space8))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MementoColors.SecondaryTextDeep,
            textAlign = TextAlign.Center,
        )
    }
}
