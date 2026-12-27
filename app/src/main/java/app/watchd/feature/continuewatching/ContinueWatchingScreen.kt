package app.watchd.feature.continuewatching

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.common.episodeCode
import app.watchd.core.data.settings.ContinueFilter
import app.watchd.core.database.UpNextEntity
import app.watchd.core.database.WatchlistEntity
import app.watchd.core.designsystem.component.EditorialHeader
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.LocalFloatingNavInset
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.posterKey
import app.watchd.core.designsystem.component.rememberLatestSnackbar
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.designsystem.component.show
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.designsystem.icon.WatchdSymbols
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.quickTarget
import java.time.Instant
import kotlinx.coroutines.delay

private const val TICK_MS = 60_000L
private const val SKELETON_CARDS = 3
private const val SKELETON_ROWS = 5

@Composable
fun ContinueWatchingScreen(
    onOpenTitle: (MediaItem) -> Unit,
    onOpenEpisode: (EpisodeTarget) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ContinueWatchingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = rememberLatestSnackbar()
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(TICK_MS)
            now = Instant.now()
        }
    }

    val markedFormat = stringResource(R.string.continue_marked_watched)
    val undo = stringResource(R.string.action_undo)
    val hiddenFormat = stringResource(R.string.continue_hidden)
    val errorFallback = stringResource(R.string.error_body)
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is ContinueEvent.MarkedWatched -> {
                    snackbar.show(
                        message = markedFormat.format(
                            event.item.showTitle,
                            episodeCode(event.item.season, event.item.number),
                        ),
                        tone = SnackbarTone.Success,
                        actionLabel = undo,
                    ) { viewModel.undoMarkWatched(event.item) }
                }
                is ContinueEvent.Hidden -> snackbar.show(
                    message = hiddenFormat.format(event.item.showTitle),
                    tone = SnackbarTone.Info,
                    actionLabel = undo,
                ) { viewModel.unhide(event.item) }
                is ContinueEvent.Error -> snackbar.show(event.message ?: errorFallback, SnackbarTone.Error)
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        // The header scrolls with the content and handles the status bar itself.
        contentWindowInsets = WindowInsets(bottom = LocalFloatingNavInset.current),
        snackbarHost = { WatchdSnackbarHost(snackbar.state) },
    ) { padding ->
        when {
            !state.configured -> Column(Modifier.fillMaxSize().padding(padding)) {
                ContinueHeader(now)
                MessageState(
                    title = stringResource(R.string.continue_sign_in_title),
                    body = stringResource(R.string.trakt_not_configured),
                    icon = Symbols.Key,
                    modifier = Modifier.weight(1f),
                )
            }
            !state.signedIn -> Column(Modifier.fillMaxSize().padding(padding)) {
                ContinueHeader(now)
                MessageState(
                    title = stringResource(R.string.continue_sign_in_title),
                    body = stringResource(R.string.continue_sign_in_body),
                    icon = Symbols.PlayCircleFilled,
                    actionLabel = stringResource(R.string.continue_sign_in_action),
                    onAction = { openCustomTab(context, viewModel.authorizeUrl()) },
                    modifier = Modifier.weight(1f),
                )
            }
            else -> PullToRefreshBox(
                isRefreshing = state.refreshing && !state.firstLoad,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                ContinueContent(
                    state,
                    now,
                    viewModel::markWatched,
                    onOpenTitle,
                    onOpenEpisode = onOpenEpisode,
                    bottomPadding = padding.calculateBottomPadding(),
                    onFilter = viewModel::setFilter,
                    onHide = viewModel::hide,
                )
            }
        }
    }
}

@Composable
internal fun ContinueContent(
    state: ContinueUiState,
    now: Instant,
    onTick: (app.watchd.core.database.UpNextEntity) -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
    onOpenEpisode: (EpisodeTarget) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onFilter: (ContinueFilter) -> Unit,
    onHide: (app.watchd.core.database.UpNextEntity) -> Unit = {},
) {
    val loadingEmpty = state.firstLoad && state.upNext.isEmpty() && state.upcoming.isEmpty()
    val anime = LocalDisplayPrefs.current.anime
    val allEmpty = !state.firstLoad && state.upNext.isEmpty() && state.upcoming.isEmpty() && state.watchlist.isEmpty()
    LazyColumn(
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "header") { ContinueHeader(now) }
        // With anime turned off there's nothing to split, so no filter.
        if (anime) {
            item(key = "filter") {
                Row(Modifier.fillMaxWidth().padding(horizontal = ScreenGutter)) {
                    PillToggle(
                        options = ContinueFilter.entries.map { stringResource(it.label()) },
                        selectedIndex = state.filter.ordinal,
                        onSelect = { onFilter(ContinueFilter.entries[it]) },
                        icons = listOf(TagSymbols.Apps, WatchdSymbols.Television, WatchdSymbols.Tomoe),
                    )
                }
            }
        }
        when {
            loadingEmpty -> skeletons()
            allEmpty -> item {
                MessageState(
                    title = stringResource(R.string.continue_empty_title),
                    body = stringResource(R.string.continue_empty_body),
                    icon = Symbols.TaskAlt,
                )
            }
            else -> {
                if (state.upcoming.isNotEmpty()) {
                    header(R.string.continue_upcoming)
                    item(key = "upcoming-row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = ScreenGutter),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.upcoming, key = {
                                it.episodeTraktId
                            }) { upcoming ->
                                UpcomingCard(
                                    upcoming,
                                    now,
                                    state.spoilerSafe,
                                    onClick = {
                                        upcoming.showTmdbId?.let {
                                            onOpenEpisode(
                                                EpisodeTarget(it, upcoming.season, upcoming.number, upcoming.showTitle),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                if (state.upNext.isNotEmpty()) {
                    header(R.string.continue_up_next)
                    if (state.showTimeLeft && state.episodesLeft > 0) {
                        item(key = "up-next-left") { UpNextTotal(state.episodesLeft, state.minutesLeft) }
                    }
                    items(state.upNext, key = { it.showTraktId }) { item ->
                        UpNextRow(
                            item = item,
                            spoilerSafe = state.spoilerSafe,
                            marking = item.showTraktId in state.marking,
                            onTick = { onTick(item) },
                            onHide = { onHide(item) },
                            // Straight to the episode you're on, not the show page.
                            onClick = {
                                item.showTmdbId?.let {
                                    onOpenEpisode(EpisodeTarget(it, item.season, item.number, item.showTitle))
                                }
                            },
                            modifier = Modifier.animateItem(),
                            showTimeLeft = state.showTimeLeft,
                        )
                    }
                }
                if (state.watchlist.isNotEmpty()) {
                    header(R.string.continue_planned)
                    item(key = "planned-row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = ScreenGutter),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.watchlist, key = { "${it.type}-${it.tmdbId ?: "t${it.traktId}"}" }) { item ->
                                val media = item.toMediaItem()
                                val shared = media?.let { sharedPoster(posterKey(it.type.name, it.tmdbId), "planned") }
                                PosterCard(
                                    title = item.title,
                                    posterUrl = TmdbApi.poster(item.posterPath),
                                    subtitle = item.year?.toString(),
                                    onClick = { media?.let { shared?.click { onOpenTitle(it) } } },
                                    onLongClick = LocalQuickActions.current.let { quick ->
                                        media?.let { { quick(it.quickTarget()) } }
                                    },
                                    imageModifier = shared?.modifier ?: Modifier,
                                    modifier = Modifier.width(112.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueHeader(now: Instant, modifier: Modifier = Modifier) {
    EditorialHeader(eyebrow = greeting(now), title = stringResource(R.string.continue_title), modifier = modifier)
}

/** "Good evening" and friends, from the local time. */
@Composable
private fun greeting(now: Instant): String {
    val hour = now.atZone(java.time.ZoneId.systemDefault()).hour
    return stringResource(
        when (hour) {
            in MORNING_START until AFTERNOON_START -> R.string.greeting_morning
            in AFTERNOON_START until EVENING_START -> R.string.greeting_afternoon
            in EVENING_START until NIGHT_START -> R.string.greeting_evening
            else -> R.string.greeting_night
        },
    )
}

private const val MORNING_START = 5
private const val AFTERNOON_START = 12
private const val EVENING_START = 17
private const val NIGHT_START = 22

@androidx.annotation.StringRes
private fun ContinueFilter.label(): Int = when (this) {
    ContinueFilter.All -> R.string.search_scope_all
    ContinueFilter.MoviesTv -> R.string.tab_movies_tv
    ContinueFilter.Anime -> R.string.tab_anime
}

/** One quiet line under "Up next": everything aired that's still to watch. */
@Composable
private fun UpNextTotal(episodes: Int, minutes: Int) {
    val count = pluralStringResource(R.plurals.continue_episodes_left, episodes, episodes)
    Text(
        text = if (minutes > 0) stringResource(R.string.continue_total_time, count, timeLeftLabel(minutes)) else count,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = ScreenGutter).padding(bottom = 4.dp),
    )
}

private fun LazyListScope.header(title: Int) {
    item(key = "header-$title") {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = ScreenGutter, end = ScreenGutter, top = 16.dp, bottom = 4.dp),
        )
    }
}

private fun LazyListScope.skeletons() {
    item(key = "skeleton-upcoming") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = ScreenGutter, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            userScrollEnabled = false,
        ) {
            items(SKELETON_CARDS) {
                SkeletonBox(
                    Modifier.width(UPCOMING_CARD_WIDTH).height(UPCOMING_CARD_HEIGHT),
                    MaterialTheme.shapes.extraLarge,
                )
            }
        }
    }
    items(SKELETON_ROWS, key = { "skeleton-row-$it" }) {
        SkeletonBox(
            Modifier.fillMaxWidth().padding(horizontal = ScreenGutter).height(UP_NEXT_ROW_HEIGHT),
            MaterialTheme.shapes.large,
        )
    }
}

private fun openCustomTab(context: Context, uri: Uri) {
    CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
}

/** An episode for Continue to open directly. */
data class EpisodeTarget(val showTmdbId: Long, val season: Int, val number: Int, val showTitle: String)

private fun WatchlistEntity.toMediaItem(): MediaItem? = tmdbId?.let {
    MediaItem(
        it,
        if (type ==
            "movie"
        ) {
            MediaType.Movie
        } else {
            MediaType.Tv
        },
        title,
        TmdbApi.poster(posterPath),
        null,
        year?.toString(),
        null,
    )
}
