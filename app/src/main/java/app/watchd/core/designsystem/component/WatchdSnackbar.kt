package app.watchd.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** What a snackbar is about; it picks the badge icon and colours. */
enum class SnackbarTone { Success, Info, Error }

/** Snackbar visuals that carry a [tone]. Plain `showSnackbar` calls show as [SnackbarTone.Info]. */
class WatchdSnackbarVisuals(
    override val message: String,
    val tone: SnackbarTone = SnackbarTone.Info,
    override val actionLabel: String? = null,
    override val duration: SnackbarDuration = SnackbarDuration.Short,
    override val withDismissAction: Boolean = false,
) : SnackbarVisuals

suspend fun SnackbarHostState.show(
    message: String,
    tone: SnackbarTone = SnackbarTone.Info,
    actionLabel: String? = null,
): SnackbarResult = showSnackbar(WatchdSnackbarVisuals(message, tone, actionLabel))

/**
 * One snackbar at a time. A new message replaces the one on screen (or waiting) instead of
 * queueing behind it, so ticking twenty episodes in a row shows one toast, not twenty.
 */
@Stable
class LatestSnackbar(val state: SnackbarHostState, private val scope: CoroutineScope) {
    private var job: Job? = null

    fun show(
        message: String,
        tone: SnackbarTone = SnackbarTone.Info,
        actionLabel: String? = null,
        onAction: () -> Unit = {
        },
    ) {
        // Cancelling the previous call takes its snackbar off screen, or out of the queue.
        job?.cancel()
        job = scope.launch {
            if (state.show(message, tone, actionLabel) == SnackbarResult.ActionPerformed) onAction()
        }
    }
}

@Composable
fun rememberLatestSnackbar(): LatestSnackbar {
    val scope = rememberCoroutineScope()
    return remember(scope) { LatestSnackbar(SnackbarHostState(), scope) }
}

/** A [SnackbarHost] that draws [WatchdSnackbar]. */
@Composable
fun WatchdSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data -> WatchdSnackbar(data) }
}

/** The time a Short snackbar stays up, for the countdown bar. */
private const val SHORT_MILLIS = 4_000
private const val ENTER_SCALE = 0.86f

/**
 * A Material 3 Expressive snackbar: a soft rounded card that springs in, a shaped badge for the
 * tone, a shape-morphing action button and, when there's an action, a bar that runs down until
 * it goes away.
 */
@Composable
fun WatchdSnackbar(data: SnackbarData, modifier: Modifier = Modifier) {
    val visuals = data.visuals
    val tone = (visuals as? WatchdSnackbarVisuals)?.tone ?: SnackbarTone.Info
    val colors = MaterialTheme.colorScheme
    val (badge, onBadge) = when (tone) {
        SnackbarTone.Success -> colors.primary to colors.onPrimary
        SnackbarTone.Info -> colors.secondaryContainer to colors.onSecondaryContainer
        SnackbarTone.Error -> colors.error to colors.onError
    }
    val pop = remember { Animatable(ENTER_SCALE) }
    LaunchedEffect(data) {
        pop.snapTo(ENTER_SCALE)
        pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainerHighest,
        contentColor = colors.onSurface,
        shadowElevation = 6.dp,
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
            },
    ) {
        Column {
            Row(
                Modifier.padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Badge(tone.icon(), badge, onBadge)
                Spacer(Modifier.width(12.dp))
                Text(
                    visuals.message,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                visuals.actionLabel?.let { label ->
                    Spacer(Modifier.width(8.dp))
                    SnackbarAction(label, colors, data::performAction)
                }
            }
            if (visuals.actionLabel != null && visuals.duration == SnackbarDuration.Short) {
                Countdown(data, colors.primary)
            }
        }
    }
}

/** Undo is an icon (named for screen readers); any other action keeps its text. */
@Composable
private fun SnackbarAction(label: String, colors: ColorScheme, onClick: () -> Unit) {
    if (label == stringResource(R.string.action_undo)) {
        FilledTonalIconButton(
            onClick = onClick,
            shapes = IconButtonDefaults.shapes(),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
            ),
            modifier = Modifier.size(44.dp),
        ) {
            Icon(TagSymbols.Undo, contentDescription = label, modifier = Modifier.size(22.dp))
        }
    } else {
        FilledTonalButton(
            shapes = ButtonDefaults.shapes(),
            onClick = onClick,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
            ),
        ) { Text(label) }
    }
}

@Composable
private fun Badge(icon: ImageVector, container: Color, content: Color) {
    Box(
        Modifier.size(40.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun Countdown(data: SnackbarData, color: Color) {
    val left = remember(data) { Animatable(1f) }
    LaunchedEffect(data) { left.animateTo(0f, tween(SHORT_MILLIS, easing = LinearEasing)) }
    LinearProgressIndicator(
        progress = { left.value },
        color = color,
        trackColor = Color.Transparent,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 6.dp).height(3.dp),
    )
}

private fun SnackbarTone.icon(): ImageVector = when (this) {
    SnackbarTone.Success -> Symbols.TaskAlt
    SnackbarTone.Info -> Symbols.Info
    SnackbarTone.Error -> Symbols.CloudOff
}
