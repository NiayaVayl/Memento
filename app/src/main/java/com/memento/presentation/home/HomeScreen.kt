package com.memento.presentation.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.MementoIconButton
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoTheme
import java.time.LocalDate

/**
 * Home is the single entry point for capturing a thought.
 *
 * Phase 0 delivers the real home layout, design-system foundation and navigation entry points.
 * The microphone button currently opens the Recording placeholder; Phase 2/3 will replace that
 * destination with the real audio capture and on-device ASR flow. No fake recognition is shown.
 */
@Composable
fun HomeScreen(
    onStartRecording: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateLabel = rememberTodayLabel()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MementoColors.Background)
            .systemBarsPadding()
            .padding(horizontal = MementoDimens.ScreenHorizontal)
            .testTag(TestTags.HOME_SCREEN),
    ) {
        Spacer(Modifier.height(MementoDimens.Space16))
        HomeHeader(dateLabel = dateLabel, onOpenSearch = onOpenSearch)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = MementoDimens.Space24),
            ) {
                Text(
                    text = stringResource(R.string.home_greeting),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MementoColors.PrimaryText,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(MementoDimens.Space12))
                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MementoColors.SecondaryTextDeep,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(MementoDimens.Space40))
                MicButton(onClick = onStartRecording)
            }
        }

        RecentSection()

        Spacer(Modifier.height(MementoDimens.Space12))
        HomeFooter(onOpenHistory = onOpenHistory, onOpenSettings = onOpenSettings)
        Spacer(Modifier.height(MementoDimens.Space8))
    }
}

@Composable
private fun rememberTodayLabel(): String {
    val today = LocalDate.now()
    val weekdays = stringArrayResource(R.array.weekdays)
    val weekday = weekdays[today.dayOfWeek.value - 1]
    return stringResource(R.string.home_date_format, today.monthValue, today.dayOfMonth, weekday)
}

@Composable
private fun HomeHeader(
    dateLabel: String,
    onOpenSearch: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp,
                ),
                color = MementoColors.PrimaryText,
            )
            Spacer(Modifier.height(MementoDimens.Space4))
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MementoColors.SecondaryTextDeep,
            )
        }
        MementoIconButton(
            iconRes = R.drawable.ic_search,
            contentDescription = stringResource(R.string.action_search),
            onClick = onOpenSearch,
            modifier = Modifier.testTag(TestTags.SEARCH_BUTTON),
        )
    }
}

/**
 * Large circular capture button with a slow, breathing halo.
 * The halo is decorative; the button itself keeps a 136dp hit area and a 48dp+ target.
 */
@Composable
private fun MicButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "mic_breath")
    val breathScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "halo_scale",
    )
    val description = stringResource(R.string.action_start_recording)

    Box(
        modifier = modifier.size(MementoDimens.MicHaloSize),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(MementoDimens.MicHaloSize)
                .scale(breathScale)
                .clip(CircleShape)
                .background(MementoColors.Accent.copy(alpha = 0.10f)),
        )
        Box(
            modifier = Modifier
                .size(MementoDimens.MicButtonSize)
                .shadow(
                    elevation = 18.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = MementoColors.AccentDeep.copy(alpha = 0.35f),
                    spotColor = MementoColors.AccentDeep.copy(alpha = 0.45f),
                )
                .clip(CircleShape)
                .background(MementoColors.AccentDeep)
                .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
                .semantics { contentDescription = description }
                .testTag(TestTags.MIC_BUTTON),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_mic),
                contentDescription = null,
                tint = MementoColors.OnAccent,
                modifier = Modifier.size(40.dp),
            )
        }
    }
}

@Composable
private fun RecentSection() {
    Column(verticalArrangement = Arrangement.spacedBy(MementoDimens.Space12)) {
        Text(
            text = stringResource(R.string.home_recent_title),
            style = MaterialTheme.typography.titleMedium,
            color = MementoColors.PrimaryText,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MementoDimens.CardCorner))
                .background(MementoColors.Surface)
                .border(
                    width = 1.dp,
                    color = MementoColors.Divider,
                    shape = RoundedCornerShape(MementoDimens.CardCorner),
                )
                .padding(horizontal = MementoDimens.Space20, vertical = MementoDimens.Space20),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MementoColors.Accent),
            )
            Spacer(Modifier.width(MementoDimens.Space12))
            Text(
                text = stringResource(R.string.home_empty_recent),
                style = MaterialTheme.typography.bodyMedium,
                color = MementoColors.SecondaryTextDeep,
            )
        }
    }
}

@Composable
private fun HomeFooter(
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FooterAction(
            iconRes = R.drawable.ic_history,
            label = stringResource(R.string.action_history),
            onClick = onOpenHistory,
            modifier = Modifier.testTag(TestTags.HISTORY_BUTTON),
        )
        FooterAction(
            iconRes = R.drawable.ic_settings,
            label = stringResource(R.string.action_settings),
            onClick = onOpenSettings,
            modifier = Modifier.testTag(TestTags.SETTINGS_BUTTON),
        )
    }
}

@Composable
private fun FooterAction(
    @DrawableRes iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(MementoDimens.MinTouchTarget)
            .clip(RoundedCornerShape(MementoDimens.PillCorner))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MementoDimens.Space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = MementoColors.SecondaryTextDeep,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(MementoDimens.Space8))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MementoColors.SecondaryTextDeep,
        )
    }
}

@Preview(name = "Home · light", showBackground = true, backgroundColor = 0xFFF6F3ED, widthDp = 393, heightDp = 852)
@Composable
private fun HomeScreenPreview() {
    MementoTheme {
        HomeScreen(
            onStartRecording = {},
            onOpenHistory = {},
            onOpenSearch = {},
            onOpenSettings = {},
        )
    }
}
