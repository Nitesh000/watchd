package app.watchd.feature.continuewatching

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.common.Countdown
import app.watchd.core.common.LocalTime
import app.watchd.core.common.episodeCode
import app.watchd.core.database.UpNextEntity
import app.watchd.core.database.UpcomingEntity
import app.watchd.core.designsystem.component.POSTER_ASPECT_RATIO
import app.watchd.core.designsystem.component.countdownLabel
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.network.tmdb.TmdbApi
import coil3.compose.AsyncImage
import java.time.Instant
import kotlinx.coroutines.launch

internal val UPCOMING_CARD_WIDTH = 288.dp
internal val UPCOMING_CARD_HEIGHT = 132.dp
internal val UP_NEXT_ROW_HEIGHT = 112.dp

@Composable
internal fun UpcomingCard(
    item: UpcomingEntity,
    now: Instant,
    spoilerSafe: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val airsAt = LocalTime.parse(item.firstAired)
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = modifier.width(UPCOMING_CARD_WIDTH).height(UPCOMING_CARD_HEIGHT),
    ) {
        Row(Modifier.fillMaxSize()) {
            Poster(item.posterPath, item.showTitle, Modifier.fillMaxHeight())
            Column(Modifier.padding(12.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.showTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = episodeLine(item.season, item.number, item.episodeTitle.takeUnless { spoilerSafe }),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.weight(1f))
                if (airsAt != null) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
                        Text(
                            text = countdownLabel(Countdown.between(now, airsAt)),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = LocalTime.dayAndTime(airsAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun UpNextRow(
    item: UpNextEntity,
    spoilerSafe: Boolean,
    marking: Boolean,
    onTick: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showTimeLeft: Boolean = false,
    onHide: (() -> Unit)? = null,
) {
    val haptics = LocalHapticFeedback.current
    val markWatched = {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        onTick()
    }
    val dismissState = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromEndToStart = onHide != null,
        onDismiss = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> markWatched()
                SwipeToDismissBoxValue.EndToStart -> {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onHide?.invoke()
                }
                SwipeToDismissBoxValue.Settled -> Unit
            }
            scope.launch { dismissState.reset() }
        },
        backgroundContent = {
            SwipeBackground(
                hiding =
                dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart,
            )
        },
        modifier = modifier,
    ) {
        Card(
            onClick = onClick,
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(UP_NEXT_ROW_HEIGHT),
        ) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Poster(item.posterPath, item.showTitle, Modifier.fillMaxHeight())
                Column(
                    Modifier.weight(1f).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        item.showTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = episodeLine(item.season, item.number, item.episodeTitle.takeUnless { spoilerSafe }),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.aired > 0) {
                        LinearWavyProgressIndicator(
                            progress = { item.completed.toFloat() / item.aired },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        )
                        val left = (item.aired - item.completed).coerceAtLeast(0)
                        val runtime = item.runtime
                        Text(
                            text = when {
                                !showTimeLeft || left == 0 ->
                                    stringResource(R.string.continue_progress, item.completed, item.aired)
                                runtime == null -> stringResource(
                                    R.string.continue_progress_left,
                                    item.completed,
                                    item.aired,
                                    left,
                                )
                                else -> stringResource(
                                    R.string.continue_progress_time_left,
                                    item.completed,
                                    item.aired,
                                    timeLeftLabel(left * runtime),
                                )
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Box(Modifier.padding(end = 12.dp).size(48.dp), contentAlignment = Alignment.Center) {
                    if (marking) {
                        LoadingIndicator(Modifier.size(40.dp))
                    } else {
                        FilledTonalIconButton(shapes = IconButtonDefaults.shapes(), onClick = markWatched) {
                            Icon(
                                Symbols.Check,
                                contentDescription = stringResource(R.string.continue_mark_watched),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Poster(path: String?, title: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier.aspectRatio(POSTER_ASPECT_RATIO),
    ) {
        if (path != null) {
            AsyncImage(
                model = TmdbApi.poster(path, size = "w185"),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun episodeLine(season: Int, number: Int, title: String?): String =
    if (title.isNullOrBlank()) episodeCode(season, number) else "${episodeCode(season, number)} · $title"

private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR

/** "45 min", "6 h 40 min" or "1 d 4 h". */
@Composable
internal fun timeLeftLabel(minutes: Int): String = when {
    minutes < MINUTES_PER_HOUR -> stringResource(R.string.time_left_m, minutes)
    minutes < MINUTES_PER_DAY ->
        stringResource(R.string.time_left_hm, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
    else -> stringResource(
        R.string.time_left_dh,
        minutes / MINUTES_PER_DAY,
        minutes % MINUTES_PER_DAY / MINUTES_PER_HOUR,
    )
}

/** Green tick when swiping right (watched), a quiet "hide" when swiping left. */
@Composable
private fun SwipeBackground(hiding: Boolean) {
    val alignment = if (hiding) Alignment.CenterEnd else Alignment.CenterStart
    Box(Modifier.fillMaxSize().padding(horizontal = 16.dp).clip(MaterialTheme.shapes.large)) {
        Surface(
            color = if (hiding) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                MaterialTheme.colorScheme.primary
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(contentAlignment = alignment) {
                Icon(
                    if (hiding) Symbols.VisibilityOff else Symbols.Check,
                    contentDescription = null,
                    tint = if (hiding) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }
    }
}
