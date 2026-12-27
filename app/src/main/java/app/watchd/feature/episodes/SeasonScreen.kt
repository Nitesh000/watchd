package app.watchd.feature.episodes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.episodes.Episode
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.SpoilerImage
import app.watchd.core.designsystem.component.WatchdPullToRefresh
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.feature.credits.ANIME_LINKS_ISSUES
import app.watchd.feature.credits.ReportLink
import app.watchd.feature.credits.ReportSubject
import app.watchd.feature.credits.WrongInfoButton
import app.watchd.feature.credits.tmdbSeasonEditUrl
import app.watchd.navigation.SeasonRoute

private const val SKELETON_ROWS = 6
private const val STILL_ASPECT = 16f / 9f

@Composable
fun SeasonScreen(
    onOpenEpisode: (season: Int, episode: Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SeasonViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    state.earlierPrompt?.let { prompt ->
        EarlierEpisodesDialog(
            prompt = prompt,
            onMarkAll = { viewModel.answerEarlier(includeEarlier = true) },
            onJustThis = { viewModel.answerEarlier(includeEarlier = false) },
            onDismiss = viewModel::dismissEarlier,
        )
    }
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(state.season?.name ?: stringResource(R.string.season_number, state.route.season))
                        if (state.route.showTitle.isNotEmpty()) {
                            Text(state.route.showTitle, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) {
                        Icon(
                            Symbols.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (state.canTrack && !state.season?.episodes.isNullOrEmpty()) {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = viewModel::markAll) {
                            Icon(Symbols.DoneAll, contentDescription = stringResource(R.string.season_mark_all))
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val season = state.season
        WatchdPullToRefresh(
            isRefreshing = state.refreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom =
                    padding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    season != null -> {
                        season.overview?.let { overview ->
                            if (!state.spoilerSafe) {
                                item(key = "overview") {
                                    Text(
                                        overview,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                }
                            }
                        }
                        if (season.episodes.isEmpty()) {
                            item(key = "empty") {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    MessageState(
                                        title = stringResource(R.string.season_empty_title),
                                        body = stringResource(R.string.season_empty_body),
                                        icon = Symbols.CalendarMonth,
                                    )
                                    ReportMissing(state.route)
                                }
                            }
                        }
                        items(season.episodes, key = { it.number }) { episode ->
                            val watched = state.isWatched(episode.number)
                            EpisodeRow(
                                episode = episode,
                                watched = watched,
                                // Spoiler-safe mode hides everything about episodes the user hasn't seen.
                                hideDetails = state.spoilerSafe && !watched,
                                canTrack = state.canTrack,
                                onToggle = { viewModel.toggle(episode.number) },
                                onClick = { onOpenEpisode(episode.season, episode.number) },
                            )
                        }
                    }
                    state.loading -> items(SKELETON_ROWS) {
                        SkeletonBox(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(96.dp),
                            MaterialTheme.shapes.large,
                        )
                    }
                    else -> item {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ErrorState(state.error, viewModel::load)
                            ReportMissing(state.route)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: Episode,
    watched: Boolean,
    hideDetails: Boolean,
    canTrack: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.width(128.dp).aspectRatio(STILL_ASPECT),
            ) {
                SpoilerImage(
                    url = episode.stillUrl,
                    hidden = hideDetails,
                    contentDescription = null,
                    hiddenDescription = stringResource(R.string.spoiler_hidden),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (hideDetails || episode.title == null) {
                        stringResource(R.string.episode_number, episode.number)
                    } else {
                        stringResource(R.string.episode_number_title, episode.number, episode.title)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                episodeMeta(episode)?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (canTrack) {
                FilledIconToggleButton(
                    checked = watched,
                    onCheckedChange = {
                        haptics.performHapticFeedback(
                            if (it) HapticFeedbackType.Confirm else HapticFeedbackType.ToggleOff,
                        )
                        onToggle()
                    },
                ) {
                    Icon(Symbols.Check, contentDescription = stringResource(R.string.continue_mark_watched))
                }
            }
        }
    }
}

/**
 * No episodes, or they wouldn't load: fix the season on TMDB, or, for an anime, report that it's
 * linked to the wrong TMDB show or season.
 */
@Composable
private fun ReportMissing(route: SeasonRoute) {
    val title = listOf(route.showTitle, stringResource(R.string.season_number, route.season))
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    val subject = ReportSubject(
        title = title,
        source = R.string.report_source_tmdb,
        fixUrl = tmdbSeasonEditUrl(route.showTmdbId, route.season),
        extra = listOfNotNull(
            route.aniListId?.let {
                ReportLink(R.string.report_anime_link, R.string.report_anime_link_body, ANIME_LINKS_ISSUES)
            },
        ),
    )
    WrongInfoButton(subject, label = R.string.report_missing_episodes)
}
