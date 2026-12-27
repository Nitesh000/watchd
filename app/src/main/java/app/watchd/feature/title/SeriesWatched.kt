package app.watchd.feature.title

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.component.DetailActionHeight
import app.watchd.core.designsystem.component.asButtonShapes
import app.watchd.core.designsystem.icon.Symbols
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private const val BURST_MS = 750
private const val BURST_PIECES = 14
private const val BURST_REACH = 2.4f
private const val PRESS_SCALE = 0.9f
private const val FULL_TURN = 360f

/**
 * Marks every aired episode of a show watched, after a confirm. When it lands the button turns
 * primary with a bouncy pop, the icon swaps to a check and a ring of confetti bursts out of it.
 */
@Composable
internal fun SeriesWatchedButton(
    watched: Boolean,
    busy: Boolean,
    title: String,
    onMark: () -> Unit,
    shapes: ToggleButtonShapes,
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource? = null,
    /** Takes every episode off your history again; offered when the series is watched. */
    onUnmark: (() -> Unit)? = null,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    var unmarking by rememberSaveable { mutableStateOf(false) }
    var requested by rememberSaveable { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val pop = remember { Animatable(1f) }
    val burst = remember { Animatable(1f) }
    LaunchedEffect(watched) {
        if (watched && requested) {
            requested = false
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            burst.snapTo(0f)
            pop.snapTo(PRESS_SCALE)
            launchBoth(
                {
                    pop.animateTo(
                        1f,
                        spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessLow),
                    )
                },
                { burst.animateTo(1f, tween(BURST_MS, easing = FastOutSlowInEasing)) },
            )
        }
    }
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (watched) colors.primary else colors.surfaceContainerHighest,
        label = "seriesContainer",
    )
    val content by animateColorAsState(
        if (watched) colors.onPrimary else colors.onSurface,
        label = "seriesContent",
    )
    val confetti = listOf(colors.primary, colors.tertiary, colors.secondary, colors.inversePrimary)

    Box(modifier, contentAlignment = Alignment.Center) {
        Button(
            shapes = shapes.asButtonShapes(),
            contentPadding = ButtonDefaults.ContentPadding,
            onClick = {
                when {
                    busy -> Unit
                    !watched -> confirming = true
                    onUnmark != null -> unmarking = true
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
            interactionSource = interactionSource,
            modifier = Modifier.fillMaxWidth().heightIn(min = DetailActionHeight).graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
        ) {
            AnimatedContent(
                targetState = when {
                    busy && requested -> SeriesState.Working
                    watched -> SeriesState.Done
                    else -> SeriesState.Idle
                },
                transitionSpec = {
                    (scaleIn(spring(Spring.DampingRatioMediumBouncy)) + fadeIn()) togetherWith
                        (scaleOut() + fadeOut())
                },
                label = "seriesIcon",
            ) { state ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when (state) {
                        SeriesState.Working -> LoadingIndicator(
                            Modifier.size(ButtonDefaults.IconSize + 4.dp),
                            color = content,
                        )
                        SeriesState.Done -> Icon(Symbols.TaskAlt, null, Modifier.size(ButtonDefaults.IconSize))
                        SeriesState.Idle -> Icon(Symbols.DoneAll, null, Modifier.size(ButtonDefaults.IconSize))
                    }
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    val label = if (state ==
                        SeriesState.Done
                    ) {
                        R.string.title_series_watched
                    } else {
                        R.string.title_mark_series
                    }
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        // On top of the button, starting at its edge, so every piece is seen leaving it.
        Confetti(burst.value, confetti, Modifier.matchParentSize())
    }

    if (unmarking && onUnmark != null) {
        UnmarkDialog(
            title = stringResource(R.string.title_unmark_series_title),
            body = stringResource(R.string.title_unmark_series_body, title),
            onUnmark = {
                unmarking = false
                onUnmark()
            },
            onDismiss = { unmarking = false },
        )
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            icon = { Icon(Symbols.DoneAll, contentDescription = null) },
            title = { Text(stringResource(R.string.title_mark_series_confirm_title)) },
            text = { Text(stringResource(R.string.title_mark_series_confirm_body, title)) },
            confirmButton = {
                Button(shapes = ButtonDefaults.shapes(), onClick = {
                    confirming = false
                    requested = true
                    onMark()
                }) { Text(stringResource(R.string.title_mark_series_confirm)) }
            },
            dismissButton = {
                TextButton(shapes = ButtonDefaults.shapes(), onClick = { confirming = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

private enum class SeriesState { Idle, Working, Done }

private suspend fun launchBoth(first: suspend () -> Unit, second: suspend () -> Unit) {
    coroutineScope {
        launch { first() }
        launch { second() }
    }
}

/** Rounded confetti flying out of the button's centre; [progress] runs 0 → 1, and 1 draws nothing. */
@Composable
private fun Confetti(progress: Float, palette: List<Color>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (progress >= 1f) return@Canvas
        val centre = Offset(size.width / 2, size.height / 2)
        val reach = size.height * BURST_REACH
        val alpha = 1f - progress
        repeat(BURST_PIECES) { i ->
            val angle = 2 * PI * i / BURST_PIECES
            val travel = reach * progress * (0.7f + (i % 3) * 0.25f)
            val at = Offset(
                centre.x + (cos(angle) * (size.width / 2 + travel)).toFloat(),
                centre.y + (sin(angle) * (size.height / 2 + travel)).toFloat(),
            )
            val piece = (1f - progress * 0.6f) * 10.dp.toPx()
            val color = palette[i % palette.size].copy(alpha = alpha)
            if (i % 2 == 0) {
                drawCircle(color, radius = piece / 2, center = at)
            } else {
                rotate(progress * FULL_TURN + i * 30f, pivot = at) {
                    drawRoundRect(
                        color,
                        topLeft = Offset(at.x - piece / 2, at.y - piece / 4),
                        size = Size(piece, piece / 2),
                        cornerRadius = CornerRadius(piece / 4),
                    )
                }
            }
        }
    }
}
