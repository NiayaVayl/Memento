package com.memento.presentation.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.MementoIconButton
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.core.designsystem.theme.MementoTextStyles
import com.memento.core.designsystem.theme.MementoTheme
import com.memento.domain.model.Note
import com.memento.presentation.common.formatShortDateTime
import com.memento.presentation.common.notePreview
import java.time.LocalDate

/**
 * Home is the single entry point for capturing a thought and seeing the latest saved notes.
 *
 * The microphone opens the real recording destination (AudioRecord + on-device SenseVoice).
 * Recent notes come from Room via [HomeViewModel]; tapping a card opens its detail screen. No
 * fake recognition or seeded note data is shown.
 *
 * Motion in this screen is deliberately calm: one staggered reveal on first entry, a slow
 * exhaling halo behind the capture button, and spring feedback on press. Returning to Home is
 * handled by the navigation transition instead of replaying the reveal.
 */
@Composable
fun HomeScreen(
    onStartRecording: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    recentNotes: List<Note> = emptyList(),
    onOpenNote: (Long) -> Unit = {},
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
        Spacer(Modifier.height(MementoDimens.Space8))
        Reveal(delayMillis = 0) {
            HomeHeader(dateLabel = dateLabel, onOpenSearch = onOpenSearch)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = MementoDimens.Space8),
            ) {
                Reveal(delayMillis = 90) {
                    Text(
                        text = stringResource(R.string.home_greeting),
                        style = MementoTextStyles.Greeting,
                        color = MementoColors.PrimaryText,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(MementoDimens.Space12))
                Reveal(delayMillis = 150) {
                    Text(
                        text = stringResource(R.string.home_subtitle),
                        style = MementoTextStyles.HeroSubtitle,
                        color = MementoColors.SecondaryTextDeep,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(MementoDimens.Space32))
                Reveal(delayMillis = 220, offsetY = 10.dp) {
                    MicButton(onClick = onStartRecording)
                }
            }
        }

        Reveal(delayMillis = 320) {
            RecentSection(recentNotes = recentNotes, onOpenNote = onOpenNote)
        }
        Spacer(Modifier.height(MementoDimens.Space16))
        Reveal(delayMillis = 390) {
            HomeDock(onOpenHistory = onOpenHistory, onOpenSettings = onOpenSettings)
        }
        Spacer(Modifier.height(MementoDimens.Space8))
    }
}

/**
 * Fades and lifts a section into place once per saved state. [rememberSaveable] keeps the
 * animation from replaying when the user returns from another destination.
 */
@Composable
private fun Reveal(
    delayMillis: Int,
    modifier: Modifier = Modifier,
    offsetY: Dp = 14.dp,
    content: @Composable () -> Unit,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(
            durationMillis = MementoMotion.REVEAL_ALPHA_MS,
            delayMillis = delayMillis,
            easing = MementoMotion.Emphasized,
        ),
        label = "reveal_alpha",
    )
    val offset by animateDpAsState(
        targetValue = if (visible) 0.dp else offsetY,
        animationSpec = tween(
            durationMillis = MementoMotion.REVEAL_MS,
            delayMillis = delayMillis,
            easing = MementoMotion.Emphasized,
        ),
        label = "reveal_offset",
    )

    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            translationY = offset.toPx()
        },
    ) {
        content()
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
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MementoTextStyles.Wordmark,
                    color = MementoColors.PrimaryText,
                )
                Spacer(Modifier.width(MementoDimens.Space4))
                Box(
                    modifier = Modifier
                        .padding(bottom = MementoDimens.Space8)
                        .size(MementoDimens.BrandDotSize)
                        .clip(CircleShape)
                        .background(MementoColors.Accent),
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = dateLabel,
                style = MementoTextStyles.DateLabel,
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
 * Circular capture button with tactile tonal depth.
 *
 * - A soft radial aura anchors the button on the ivory canvas.
 * - A hairline ring exhales slowly (0.94 → 1.16 scale, 0.30 → 0 alpha).
 * - Pressing scales the button to 0.94 on a soft spring, lowers its shadow and adds a light
 *   scrim, with a subtle haptic tick on tap.
 */
@Composable
private fun MicButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.action_start_recording)
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = MementoMotion.PressSpring,
        label = "mic_press_scale",
    )
    val elevation by animateDpAsState(
        targetValue = if (pressed) 8.dp else 20.dp,
        animationSpec = tween(durationMillis = 200, easing = MementoMotion.Standard),
        label = "mic_elevation",
    )
    val pressScrim by animateFloatAsState(
        targetValue = if (pressed) 0.10f else 0f,
        animationSpec = tween(durationMillis = 150, easing = MementoMotion.Standard),
        label = "mic_press_scrim",
    )

    val halo = rememberInfiniteTransition(label = "mic_halo")
    val pulseScale by halo.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = MementoMotion.HALO_MS, easing = MementoMotion.Emphasized),
            repeatMode = RepeatMode.Restart,
        ),
        label = "halo_scale",
    )
    val pulseAlpha by halo.animateFloat(
        initialValue = 0.30f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = MementoMotion.HALO_MS, easing = MementoMotion.Standard),
            repeatMode = RepeatMode.Restart,
        ),
        label = "halo_alpha",
    )

    Box(
        modifier = modifier.size(MementoDimens.MicHaloSize),
        contentAlignment = Alignment.Center,
    ) {
        // Soft radial aura.
        Box(
            modifier = Modifier
                .size(MementoDimens.MicHaloSize)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MementoColors.Accent.copy(alpha = 0.16f),
                            MementoColors.Accent.copy(alpha = 0.05f),
                            MementoColors.Transparent,
                        ),
                    ),
                ),
        )

        // Slow exhaling ring.
        Box(
            modifier = Modifier
                .size(MementoDimens.MicButtonSize)
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                    alpha = pulseAlpha
                }
                .clip(CircleShape)
                .border(width = 1.dp, color = MementoColors.Accent, shape = CircleShape),
        )

        // Button body.
        Box(
            modifier = Modifier
                .size(MementoDimens.MicButtonSize)
                .scale(pressScale)
                .shadow(
                    elevation = elevation,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = MementoColors.AccentShade.copy(alpha = 0.35f),
                    spotColor = MementoColors.AccentShade.copy(alpha = 0.45f),
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MementoColors.AccentLight,
                            MementoColors.AccentDeep,
                            MementoColors.AccentShade,
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(MementoColors.RimLight, MementoColors.Transparent),
                    ),
                    shape = CircleShape,
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = description,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
                )
                .semantics { contentDescription = description }
                .testTag(TestTags.MIC_BUTTON),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        color = MementoColors.PrimaryText.copy(alpha = pressScrim),
                        shape = CircleShape,
                    ),
            )
            Icon(
                painter = painterResource(id = R.drawable.ic_mic),
                contentDescription = null,
                tint = MementoColors.OnAccent,
                modifier = Modifier.size(44.dp),
            )
        }
    }
}

@Composable
private fun RecentSection(
    recentNotes: List<Note>,
    onOpenNote: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MementoDimens.Space12)) {
        Text(
            text = stringResource(R.string.home_recent_title),
            style = MementoTextStyles.SectionTitle,
            color = MementoColors.PrimaryText,
        )
        if (recentNotes.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 12.dp,
                        shape = RoundedCornerShape(MementoDimens.CardCorner),
                        clip = false,
                        ambientColor = MementoColors.AccentShade.copy(alpha = 0.10f),
                        spotColor = MementoColors.AccentShade.copy(alpha = 0.14f),
                    )
                    .clip(RoundedCornerShape(MementoDimens.CardCorner))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(MementoColors.Surface, MementoColors.SurfaceWarm),
                        ),
                    )
                    .border(
                        width = 1.dp,
                        color = MementoColors.Divider,
                        shape = RoundedCornerShape(MementoDimens.CardCorner),
                    )
                    .padding(horizontal = MementoDimens.Space20, vertical = MementoDimens.Space16),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MementoColors.Beige.copy(alpha = 0.75f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_spark),
                        contentDescription = null,
                        tint = MementoColors.AccentDeep,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Spacer(Modifier.width(MementoDimens.Space12))
                Text(
                    text = stringResource(R.string.home_empty_recent),
                    style = MementoTextStyles.PoeticBody,
                    color = MementoColors.SecondaryTextDeep,
                )
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(MementoDimens.Space12),
            ) {
                items(items = recentNotes, key = { note -> note.id }) { note ->
                    HomeRecentCard(
                        note = note,
                        onClick = { onOpenNote(note.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeRecentCard(
    note: Note,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(MementoDimens.CardCorner)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = if (pressed) MementoColors.SurfaceWarm else MementoColors.Surface,
        animationSpec = tween(durationMillis = 150),
        label = "home_recent_background",
    )
    Column(
        modifier = Modifier
            .width(232.dp)
            .clip(shape)
            .background(background)
            .border(width = 1.dp, color = MementoColors.Divider, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .testTag(TestTags.noteItem(note.id))
            .padding(horizontal = MementoDimens.Space16, vertical = MementoDimens.Space12),
    ) {
        Text(
            text = note.title.ifBlank { stringResource(R.string.note_untitled) },
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                fontSize = 15.sp,
            ),
            color = MementoColors.PrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (note.content.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = notePreview(note.content, maxCharacters = 28),
                style = MaterialTheme.typography.bodySmall,
                color = MementoColors.SecondaryTextDeep,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = formatShortDateTime(note.updatedAt),
            style = MaterialTheme.typography.labelSmall,
            color = MementoColors.SecondaryText,
        )
    }
}

@Composable
private fun HomeDock(
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val shape = RoundedCornerShape(MementoDimens.PillCorner)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(MementoDimens.DockHeight)
            .shadow(
                elevation = 16.dp,
                shape = shape,
                clip = false,
                ambientColor = MementoColors.AccentShade.copy(alpha = 0.12f),
                spotColor = MementoColors.AccentShade.copy(alpha = 0.16f),
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MementoColors.Surface.copy(alpha = 0.94f),
                        MementoColors.SurfaceWarm.copy(alpha = 0.94f),
                    ),
                ),
            )
            .border(width = 1.dp, color = MementoColors.Divider, shape = shape)
            .padding(horizontal = MementoDimens.Space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockAction(
            iconRes = R.drawable.ic_history,
            label = stringResource(R.string.action_history),
            onClick = onOpenHistory,
            modifier = Modifier
                .weight(1f)
                .testTag(TestTags.HISTORY_BUTTON),
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(18.dp)
                .background(MementoColors.Divider),
        )
        DockAction(
            iconRes = R.drawable.ic_settings,
            label = stringResource(R.string.action_settings),
            onClick = onOpenSettings,
            modifier = Modifier
                .weight(1f)
                .testTag(TestTags.SETTINGS_BUTTON),
        )
    }
}

@Composable
private fun DockAction(
    @DrawableRes iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = MementoMotion.DockPressSpring,
        label = "dock_press_scale",
    )
    val contentColor by animateColorAsState(
        targetValue = if (pressed) MementoColors.AccentDeep else MementoColors.PrimaryText,
        animationSpec = tween(durationMillis = 140, easing = MementoMotion.Standard),
        label = "dock_content_color",
    )
    val containerColor by animateColorAsState(
        targetValue = if (pressed) MementoColors.Beige.copy(alpha = 0.55f) else MementoColors.Transparent,
        animationSpec = tween(durationMillis = 140, easing = MementoMotion.Standard),
        label = "dock_container_color",
    )

    Row(
        modifier = modifier
            .padding(horizontal = MementoDimens.Space4, vertical = MementoDimens.Space4)
            .height(MementoDimens.MinTouchTarget)
            .scale(pressScale)
            .clip(RoundedCornerShape(MementoDimens.PillCorner))
            .background(containerColor)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(MementoDimens.Space8))
        Text(
            text = label,
            style = MementoTextStyles.DockLabel,
            color = contentColor,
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
