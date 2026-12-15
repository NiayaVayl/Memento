package com.memento.presentation.common

import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.memento.app.R
import com.memento.core.common.TestTags
import com.memento.core.designsystem.component.MementoIconButton
import com.memento.core.designsystem.theme.MementoColors
import com.memento.core.designsystem.theme.MementoDimens
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.core.designsystem.theme.MementoTextStyles

/**
 * Calm, design-system-compliant placeholder for destinations whose real feature arrives in a
 * later phase. It is intentionally explicit about not being functional yet – no fake data or
 * mock behaviour is shown.
 *
 * The central ornament (a warm disc with a four-point spark inside a slow orbiting ring) echoes
 * the Home capture button and the empty-state spark, giving unfinished destinations a coherent
 * Memento identity without pretending to be a feature.
 */
@Composable
fun PlaceholderScreen(
    @StringRes titleRes: Int,
    @StringRes descriptionRes: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    noteId: Long? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MementoColors.Background)
            .systemBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(MementoDimens.TopBarHeight)
                .padding(horizontal = MementoDimens.Space16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MementoIconButton(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = stringResource(R.string.action_back),
                onClick = onBack,
                modifier = Modifier.testTag(TestTags.BACK_BUTTON),
            )
            Spacer(Modifier.width(MementoDimens.Space12))
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge,
                color = MementoColors.PrimaryText,
                modifier = Modifier.testTag(TestTags.PLACEHOLDER_TITLE),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = MementoDimens.ScreenHorizontal)
                .padding(bottom = MementoDimens.Space48),
            contentAlignment = Alignment.Center,
        ) {
            PlaceholderContent(descriptionRes = descriptionRes, noteId = noteId)
        }
    }
}

@Composable
private fun PlaceholderContent(
    @StringRes descriptionRes: Int,
    noteId: Long?,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 520, easing = MementoMotion.Emphasized),
        label = "placeholder_alpha",
    )
    val offset by animateDpAsState(
        targetValue = if (visible) 0.dp else 16.dp,
        animationSpec = tween(durationMillis = 640, easing = MementoMotion.Emphasized),
        label = "placeholder_offset",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha
            translationY = offset.toPx()
        },
    ) {
        PlaceholderOrnament()
        Spacer(Modifier.height(MementoDimens.Space32))
        Text(
            text = stringResource(R.string.placeholder_stage_label),
            style = MementoTextStyles.Eyebrow,
            color = MementoColors.AccentDeep,
        )
        if (noteId != null) {
            Spacer(Modifier.height(MementoDimens.Space8))
            Text(
                text = stringResource(R.string.placeholder_note_id_format, noteId),
                style = MaterialTheme.typography.bodySmall,
                color = MementoColors.SecondaryTextDeep,
            )
        }
        Spacer(Modifier.height(MementoDimens.Space12))
        Text(
            text = stringResource(descriptionRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MementoColors.SecondaryTextDeep,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(0.88f),
        )
    }
}

@Composable
private fun PlaceholderOrnament(modifier: Modifier = Modifier) {
    val orbit = rememberInfiniteTransition(label = "placeholder_orbit")
    val angle by orbit.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = MementoMotion.ORBIT_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit_angle",
    )

    Box(
        modifier = modifier.size(MementoDimens.OrnamentSize),
        contentAlignment = Alignment.Center,
    ) {
        // Hairline orbit ring.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .border(
                    width = 1.dp,
                    color = MementoColors.Accent.copy(alpha = 0.28f),
                    shape = CircleShape,
                ),
        )

        // Slow orbiting dot sitting on the ring.
        Box(
            modifier = Modifier
                .matchParentSize()
                .rotate(angle),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-3).dp)
                    .size(6.dp)
                    .shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = MementoColors.AccentDeep.copy(alpha = 0.35f),
                        spotColor = MementoColors.AccentDeep.copy(alpha = 0.35f),
                    )
                    .clip(CircleShape)
                    .background(MementoColors.AccentDeep),
            )
        }

        // Warm central disc with the Memento spark.
        Box(
            modifier = Modifier
                .size(76.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = MementoColors.AccentShade.copy(alpha = 0.16f),
                    spotColor = MementoColors.AccentShade.copy(alpha = 0.20f),
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(MementoColors.Surface, MementoColors.SurfaceWarm),
                    ),
                )
                .border(width = 1.dp, color = MementoColors.Divider, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_spark),
                contentDescription = null,
                tint = MementoColors.AccentDeep,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
