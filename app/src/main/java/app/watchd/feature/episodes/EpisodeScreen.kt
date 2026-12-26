package app.watchd.feature.episodes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.common.episodeCode
import app.watchd.core.data.episodes.Episode
import app.watchd.core.data.social.SocialUser
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.SpoilerImage
import app.watchd.core.designsystem.component.WatchdPullToRefresh
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.rememberLatestSnackbar
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.feature.comments.CommentsViewModel
import app.watchd.feature.comments.commentsSection
import app.watchd.feature.comments.rememberCommentActions
import app.watchd.feature.title.RatingGraph
import app.watchd.feature.title.TitleBodySkeleton
import app.watchd.feature.title.YourRating

private const val STILL_ASPECT = 16f / 9f
private const val SCRIM_ALPHA = 0.8f

@Composable
fun EpisodeScreen(
    onBack: () -> Unit,
    onOpenShow: () -> Unit,
    onOpenEpisode: (season: Int, number: Int) -> Unit,
    modifier: Modifier = Modifier,
    onOpenUser: (SocialUser) -> Unit = {},
    viewModel: EpisodeViewModel = hiltViewModel(),
    commentsViewModel: CommentsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val comments by commentsViewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberLatestSnackbar()
    state.earlierPrompt?.let { prompt ->
        EarlierEpisodesDialog(
            prompt = prompt,
            onMarkAll = { viewModel.answerEarlier(includeEarlier = true) },
            onJustThis = { viewModel.answerEarlier(includeEarlier = false) },
            onDismiss = viewModel::dismissEarlier,
        )
    }
    val commentActions = rememberCommentActions(commentsViewModel, snackbar, comments.posting, onOpenUser)
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(state.commentTarget, state.isWatched, state.watchStateKnown) {
        val target = state.commentTarget
        if (target != null && state.watchStateKnown) commentsViewModel.bind(target, state.isWatched)
    }

    Scaffold(modifier = modifier, snackbarHost = {
        WatchdSnackbarHost(snackbar.state)
    }, contentWindowInsets = WindowInsets(0)) { padding ->
        // Pull down for fresh details and your own state; the indicator sits below the status bar.
        WatchdPullToRefresh(
            isRefreshing = state.refreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize().padding(padding),
            indicatorPadding = WindowInsets.statusBars.asPaddingValues(),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    bottom =
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 32.dp,
                ),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "still") { Still(state) }
                val episode = state.episode
                when {
                    episode != null -> {
                        item(key = "header") { EpisodeHeader(state, episode, onOpenShow) }
                        item(key = "actions") {
                            EpisodeActions(
                                state = state,
                                onToggle = {
                                    haptics.performHapticFeedback(
                                        if (state.isWatched) {
                                            HapticFeedbackType.ToggleOff
                                        } else {
                                            HapticFeedbackType.Confirm
                                        },
                                    )
                                    viewModel.toggleWatched()
                                },
                                onNext = onOpenEpisode,
                            )
                        }
                        episode.overview?.let { overview ->
                            item(key = "overview") {
                                Text(
                                    text = if (state.hideDetails) {
                                        stringResource(
                                            R.string.spoiler_overview_hidden,
                                        )
                                    } else {
                                        overview
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                        state.ratings?.takeIf { it.votes > 0 }?.let { item(key = "ratings") { RatingGraph(it) } }
                        state.myRating?.let { item(key = "my-rating") { YourRating(it, viewModel::rate) } }
                        commentsSection(comments, commentActions)
                    }
                    state.loading -> item(key = "loading") { TitleBodySkeleton() }
                    else -> item(key = "error") { ErrorState(state.error, viewModel::load) }
                }
            }
            FilledTonalIconButton(
                shapes = IconButtonDefaults.shapes(),
                onClick = onBack,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = SCRIM_ALPHA),
                ),
                modifier = Modifier.statusBarsPadding().padding(8.dp),
            ) {
                Icon(Symbols.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        }
    }
}

/** "Show · S02E03" (tap for the show page), the episode title and its air date and runtime. */
@Composable
private fun EpisodeHeader(state: EpisodeUiState, episode: Episode, onOpenShow: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.clip(
                MaterialTheme.shapes.small,
            ).clickable(onClick = onOpenShow).padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${state.route.showTitle} · ${episodeCode(episode.season, episode.number)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(
                Symbols.KeyboardArrowRight,
                contentDescription = stringResource(R.string.episode_open_show),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = if (state.hideDetails) {
                stringResource(R.string.episode_number, episode.number)
            } else {
                episode.title ?: stringResource(R.string.episode_number, episode.number)
            },
            style = MaterialTheme.typography.headlineSmall,
        )
        episodeMeta(episode)?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Mark watched, and step to the next episode without going back to the season list. */
@Composable
private fun EpisodeActions(state: EpisodeUiState, onToggle: () -> Unit, onNext: (Int, Int) -> Unit) {
    val next = state.next
    val canMark = state.canMark
    if (!canMark && next == null) return
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (canMark) {
            if (state.isWatched) {
                Button(shapes = ButtonDefaults.shapes(), onClick = onToggle, enabled = !state.pending) {
                    WatchedLabel(R.string.episode_watched)
                }
            } else {
                OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = onToggle, enabled = !state.pending) {
                    WatchedLabel(R.string.continue_mark_watched)
                }
            }
        }
        if (next != null) {
            // Once this one is watched, the next episode is the obvious next step.
            val label = stringResource(R.string.episode_next, episodeCode(next.first, next.second))
            val open = { onNext(next.first, next.second) }
            if (state.isWatched) {
                Button(shapes = ButtonDefaults.shapes(), onClick = open) { NextLabel(label) }
            } else {
                FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = open) { NextLabel(label) }
            }
        }
    }
}

@Composable
private fun RowScope.NextLabel(text: String) {
    Text(text)
    Spacer(Modifier.width(6.dp))
    Icon(Symbols.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
}

@Composable
private fun RowScope.WatchedLabel(text: Int) {
    Icon(Symbols.Check, contentDescription = null)
    Spacer(Modifier.width(6.dp))
    Text(stringResource(text))
}

@Composable
private fun Still(state: EpisodeUiState) {
    val background = MaterialTheme.colorScheme.surface
    Box(Modifier.fillMaxWidth().aspectRatio(STILL_ASPECT).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        SpoilerImage(
            url = state.episode?.stillUrl,
            hidden = state.hideDetails,
            contentDescription = null,
            hiddenDescription = stringResource(R.string.spoiler_hidden),
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to background)))
    }
}
