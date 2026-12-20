package app.watchd.feature.episodes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Modifier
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
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.SpoilerImage
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.rememberLatestSnackbar
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.feature.comments.CommentsViewModel
import app.watchd.feature.comments.commentsSection
import app.watchd.feature.comments.rememberCommentActions
import app.watchd.feature.title.RatingGraph
import app.watchd.feature.title.TitleBodySkeleton

private const val STILL_ASPECT = 16f / 9f
private const val SCRIM_ALPHA = 0.8f

@Composable
fun EpisodeScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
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
    val commentActions = rememberCommentActions(commentsViewModel, snackbar, comments.posting)
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(state.commentTarget, state.watched, state.watchStateKnown) {
        val target = state.commentTarget
        if (target != null && state.watchStateKnown) commentsViewModel.bind(target, state.watched)
    }

    Scaffold(modifier = modifier, snackbarHost = {
        WatchdSnackbarHost(snackbar.state)
    }, contentWindowInsets = WindowInsets(0)) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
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
                        item(key = "header") {
                            Column(
                                Modifier.padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${state.route.showTitle} · ${episodeCode(episode.season, episode.number)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = if (state.hideDetails) {
                                        stringResource(R.string.episode_number, episode.number)
                                    } else {
                                        episode.title ?: stringResource(R.string.episode_number, episode.number)
                                    },
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                episodeMeta(episode)?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (state.signedIn && state.showTraktId != null) {
                            item(key = "watched") {
                                val onClick = {
                                    haptics.performHapticFeedback(
                                        if (state.watched) HapticFeedbackType.ToggleOff else HapticFeedbackType.Confirm,
                                    )
                                    viewModel.toggleWatched()
                                }
                                Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                    if (state.watched) {
                                        Button(
                                            shapes = ButtonDefaults.shapes(),
                                            onClick = onClick,
                                            enabled = !state.pending,
                                        ) {
                                            WatchedLabel(R.string.episode_watched)
                                        }
                                    } else {
                                        OutlinedButton(
                                            shapes = ButtonDefaults.shapes(),
                                            onClick = onClick,
                                            enabled = !state.pending,
                                        ) {
                                            WatchedLabel(R.string.continue_mark_watched)
                                        }
                                    }
                                }
                            }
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
