package app.watchd.feature.continuewatching

import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.common.Countdown
import app.watchd.core.common.LocalTime
import app.watchd.core.common.episodeCode
import app.watchd.core.database.UpNextEntity
import app.watchd.core.database.UpcomingEntity
import app.watchd.core.designsystem.component.POSTER_ASPECT_RATIO
import app.watchd.core.designsystem.component.SlimProgress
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
internal fun UpcomingCard(item: UpcomingEntity, now: Instant, spoilerSafe: Boolean, modifier: Modifier = Modifier) {
    val airsAt = LocalTime.parse(item.firstAired)
    Card(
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
        enableDismissFromEndToStart = false,
        onDismiss = { value ->
            if (value == SwipeToDismissBoxValue.StartToEnd) markWatched()
            scope.launch { dismissState.reset() }
        },
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().padding(horizontal = 16.dp).clip(MaterialTheme.shapes.large),
                contentAlignment = Alignment.CenterStart,
            ) {
                Surface(color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxSize()) {
                    Box(contentAlignment = Alignment.CenterStart) {
                        Icon(
                            Symbols.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(start = 24.dp),
                        )
                    }
                }
            }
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
                        SlimProgress(item.completed.toFloat() / item.aired, Modifier.padding(top = 4.dp))
                        Text(
                            text = stringResource(R.string.continue_progress, item.completed, item.aired),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Box(Modifier.padding(end = 12.dp).size(48.dp), contentAlignment = Alignment.Center) {
                    if (marking) {
                        LoadingIndicator(Modifier.size(40.dp))
                    } else {
                        FilledTonalIconButton(
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                            onClick = markWatched,
                        ) {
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

/**
 * The one show to watch next, set larger than the rest of Up next: its poster light behind it, the
 * episode, progress and a single filled action.
 */
@Composable
internal fun UpNextHero(
    item: UpNextEntity,
    spoilerSafe: Boolean,
    marking: Boolean,
    onTick: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val surface = MaterialTheme.colorScheme.surfaceContainer
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = surface),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).height(UP_NEXT_HERO_HEIGHT),
    ) {
        Box(Modifier.fillMaxSize()) {
            if (item.posterPath != null) {
                AsyncImage(
                    model = TmdbApi.poster(item.posterPath, size = "w342"),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = HERO_ART_ALPHA,
                    modifier = Modifier.fillMaxSize().blur(HERO_BLUR),
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(listOf(surface.copy(alpha = HERO_SCRIM_START), surface)),
                ),
            )
            Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Poster(item.posterPath, item.showTitle, Modifier.fillMaxHeight().clip(MaterialTheme.shapes.medium))
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Text(
                        item.showTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = episodeLine(item.season, item.number, item.episodeTitle.takeUnless { spoilerSafe }),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    if (item.aired > 0) {
                        Text(
                            text = stringResource(R.string.continue_progress, item.completed, item.aired),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SlimProgress(
                            item.completed.toFloat() / item.aired,
                            Modifier.padding(top = 4.dp, bottom = 12.dp),
                        )
                    }
                    Box(Modifier.height(40.dp), contentAlignment = Alignment.CenterStart) {
                        if (marking) {
                            LoadingIndicator(Modifier.size(40.dp))
                        } else {
                            Button(
                                shapes = ButtonDefaults.shapes(),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onTick()
                                },
                            ) {
                                Icon(Symbols.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text(
                                    stringResource(R.string.continue_mark_watched),
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal val UP_NEXT_HERO_HEIGHT = 216.dp
private val HERO_BLUR = 28.dp
private const val HERO_ART_ALPHA = 0.55f
private const val HERO_SCRIM_START = 0.55f
