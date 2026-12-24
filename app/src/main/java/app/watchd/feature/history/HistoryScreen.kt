package app.watchd.feature.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.component.show
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.model.MediaItem
import coil3.compose.AsyncImage
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.flow.distinctUntilChanged

private const val SKELETON_ROWS = 8
private const val PREFETCH_AHEAD = 30

/** Every play on Trakt, by day, with a filter and a way to remove a play. */
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
    onOpenEpisode: (showTmdbId: Long, season: Int, episode: Int, title: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val removed = stringResource(R.string.history_removed)
    val failed = stringResource(R.string.error_body)
    LaunchedEffect(viewModel) {
        viewModel.events.collect {
            if (it ==
                HistoryEvent.Removed
            ) {
                snackbar.show(removed, SnackbarTone.Success)
            } else {
                snackbar.show(failed, SnackbarTone.Error)
            }
        }
    }
    var confirm by remember { mutableStateOf<Play?>(null) }
    confirm?.let { play ->
        RemoveDialog(play, onDismiss = { confirm = null }, onConfirm = {
            confirm = null
            viewModel.remove(play)
        })
    }
    val listState = rememberLazyListState()
    val plays = remember(state.days) { state.days.orEmpty().flatMap { it.plays } }
    LaunchedEffect(listState, plays) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { first -> viewModel.loadPosters(plays.drop((first - 2).coerceAtLeast(0)).take(PREFETCH_AHEAD)) }
    }
    val scrollBehavior = rememberHeaderScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        snackbarHost = { WatchdSnackbarHost(snackbar) },
        topBar = { BrowseTopBar(stringResource(R.string.history_title), onBack, scrollBehavior) },
    ) { padding ->
        PullToReload(
            onRefresh = viewModel::refresh,
            dataKey = state,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = ScreenGutter,
                    end = ScreenGutter,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "filter") {
                    PillToggle(
                        options = listOf(
                            stringResource(R.string.history_all),
                            stringResource(R.string.history_movies),
                            stringResource(R.string.history_episodes),
                        ),
                        selectedIndex = state.filter.ordinal,
                        onSelect = { viewModel.setFilter(HistoryFilter.entries[it]) },
                        fill = true,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    )
                }
                val days = state.days
                when {
                    days == null -> items(SKELETON_ROWS) {
                        SkeletonBox(Modifier.fillMaxWidth().height(80.dp), shape = MaterialTheme.shapes.large)
                    }
                    days.isEmpty() -> item(key = "empty") {
                        MessageState(
                            title = stringResource(R.string.history_empty),
                            body = stringResource(R.string.history_empty_body),
                            icon = Symbols.History,
                        )
                    }
                    else -> days.forEach { day ->
                        item(key = "day:${day.date}", contentType = "day") { DayHeader(day) }
                        items(day.plays, key = { it.id }, contentType = { "play" }) { play ->
                            PlayRow(
                                play = play,
                                onOpen = {
                                    if (play.season != null && play.episode != null) {
                                        onOpenEpisode(play.item.tmdbId, play.season, play.episode, play.item.title)
                                    } else {
                                        onOpenTitle(play.item)
                                    }
                                },
                                onRemove = { confirm = play },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayHeader(day: PlayDay) {
    val locale = currentLocale()
    val today = LocalDate.now(ZoneId.systemDefault())
    val label = when (day.date) {
        today -> stringResource(R.string.history_today)
        today.minusDays(1) -> stringResource(R.string.history_yesterday)
        else -> day.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
    }
    val minutes = day.plays.sumOf { it.runtimeMinutes }
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text(
            pluralStringResource(R.plurals.history_day_plays, day.plays.size, day.plays.size) +
                if (minutes > 0) " · " + formatRuntime(minutes) else "",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun formatRuntime(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return if (hours >
        0
    ) {
        stringResource(R.string.history_runtime_hm, hours, rest)
    } else {
        stringResource(R.string.history_runtime_m, rest)
    }
}

private const val MINUTES_PER_HOUR = 60

@Composable
private fun PlayRow(play: Play, onOpen: () -> Unit, onRemove: () -> Unit) {
    val time = play.watchedAt.atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(currentLocale()))
    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                AsyncImage(
                    model = play.item.posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 44.dp, height = 66.dp).clip(MaterialTheme.shapes.medium),
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    play.item.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val what = if (play.season != null && play.episode != null) {
                    stringResource(R.string.history_episode, play.season, play.episode)
                } else {
                    stringResource(R.string.history_movie)
                }
                Text(
                    "$what · $time",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PlayMenu(onRemove)
        }
    }
}

@Composable
private fun PlayMenu(onRemove: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, shapes = IconButtonDefaults.shapes()) {
            Icon(Symbols.MoreVert, contentDescription = stringResource(R.string.history_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.history_remove)) },
                leadingIcon = { Icon(TagSymbols.Delete, contentDescription = null) },
                onClick = {
                    open = false
                    onRemove()
                },
            )
        }
    }
}

@Composable
private fun RemoveDialog(play: Play, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.history_remove)) },
        text = { Text(stringResource(R.string.history_remove_body, play.item.title)) },
        confirmButton = {
            TextButton(onClick = onConfirm, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.social_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
