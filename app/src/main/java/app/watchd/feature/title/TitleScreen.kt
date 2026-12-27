package app.watchd.feature.title

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.data.social.SocialUser
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.component.WatchdPullToRefresh
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.rememberLatestSnackbar
import app.watchd.core.designsystem.component.show
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.model.Company
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.model.Person
import app.watchd.feature.comments.CommentsViewModel
import app.watchd.feature.comments.commentsSection
import app.watchd.feature.comments.rememberCommentActions
import app.watchd.feature.lists.labelRes
import app.watchd.feature.social.AddToListSheet
import app.watchd.feature.wallpaper.WallpaperButton
import app.watchd.feature.wallpaper.WallpaperOption
import app.watchd.navigation.SectionRoute

@Composable
fun TitleScreen(
    onOpenTitle: (MediaItem) -> Unit,
    onOpenSeason: (showTmdbId: Long, season: Int, showTitle: String) -> Unit,
    onBack: () -> Unit,
    onShare: (type: MediaType, tmdbId: Long) -> Unit,
    modifier: Modifier = Modifier,
    onOpenPerson: (Person) -> Unit = {},
    onOpenCompany: (Company) -> Unit = {},
    onOpenGenre: (type: MediaType, id: Int, name: String) -> Unit = { _, _, _ -> },
    onOpenEpisode: (showTmdbId: Long, season: Int, number: Int, showTitle: String) -> Unit = { _, _, _, _ -> },
    onOpenUser: (SocialUser) -> Unit = {},
    onOpenSection: (SectionRoute) -> Unit = {},
    viewModel: TitleViewModel = hiltViewModel(),
    commentsViewModel: CommentsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val showCredits = LocalDisplayPrefs.current.credits
    val comments by commentsViewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = rememberLatestSnackbar()
    val commentActions = rememberCommentActions(commentsViewModel, snackbar, comments.posting, onOpenUser)
    LaunchedEffect(state.commentTarget, state.watched, state.watchStateKnown) {
        val target = state.commentTarget
        if (target != null && state.watchStateKnown) commentsViewModel.bind(target, state.watched)
    }
    val messages = mapOf(
        TitleMessage.MarkedWatched to stringResource(R.string.title_marked_watched),
        TitleMessage.MarkedSeriesWatched to stringResource(R.string.title_marked_series),
        TitleMessage.MarkedUnwatched to stringResource(R.string.title_marked_unwatched),
    )
    val errorFallback = stringResource(R.string.error_body)
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is TitleEvent.Message -> snackbar.show(messages.getValue(event.text), SnackbarTone.Success)
                is TitleEvent.Error -> snackbar.show(event.message ?: errorFallback, SnackbarTone.Error)
                is TitleEvent.Listed -> snackbar.show(listedMessage(resources, event.status), SnackbarTone.Success)
            }
        }
    }

    var addingToList by rememberSaveable { mutableStateOf(false) }
    if (addingToList) {
        AddToListSheet(type = state.type, tmdbId = state.route.tmdbId, onDismiss = { addingToList = false })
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
            val details = state.details
            LazyColumn(
                state = rememberLazyListState(),
                contentPadding = PaddingValues(
                    bottom =
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 32.dp,
                ),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "hero") {
                    TitleHero(
                        type = state.type,
                        tmdbId = state.route.tmdbId,
                        title = details?.title ?: state.route.title,
                        posterUrl = details?.posterUrl ?: state.route.posterUrl,
                        backdropUrl = details?.backdropUrl ?: state.route.backdropUrl,
                        details = details,
                    )
                }
                when {
                    details != null -> {
                        item(key = "actions") {
                            TitleActions(
                                details = details,
                                signedIn = state.signedIn,
                                list = ListAction(state.listStatus, viewModel::setStatus, viewModel::removeFromLists),
                                busy = state.busy,
                                watched = when {
                                    !state.watchStateKnown -> null
                                    state.type == MediaType.Movie -> WatchedAction(
                                        state.watched,
                                        viewModel::markWatched,
                                        viewModel::unmarkWatched,
                                    )
                                    else -> WatchedAction(
                                        state.watched,
                                        viewModel::markSeriesWatched,
                                        viewModel::unmarkWatched,
                                    )
                                },
                            )
                        }
                        state.next?.let { next ->
                            item(key = "continue") {
                                ContinueCard(
                                    next = next,
                                    onOpen = { onOpenEpisode(details.tmdbId, next.season, next.number, details.title) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                        titleSections(
                            details = details,
                            ratings = state.ratings,
                            onOpenTitle = onOpenTitle,
                            onOpenUrl = { openUrl(context, it) },
                            onOpenSeason = { onOpenSeason(details.tmdbId, it, details.title) },
                            onOpenPerson = onOpenPerson,
                            onOpenCompany = onOpenCompany,
                            onOpenGenre = onOpenGenre,
                            showCredits = showCredits,
                            currentSeason = state.next?.season,
                            myRating = state.myRating,
                            onRate = viewModel::rate,
                            onSeeAll = { section ->
                                onOpenSection(
                                    SectionRoute(details.type.name, details.tmdbId, section.name, details.title),
                                )
                            },
                        )
                        commentsSection(comments, commentActions)
                        attribution()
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
            Row(
                Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WallpaperButton(
                    options = listOfNotNull(
                        details?.backdropOriginalUrl?.let {
                            WallpaperOption(stringResource(R.string.wallpaper_backdrop), it, BACKDROP_RATIO)
                        },
                        details?.posterOriginalUrl?.let {
                            WallpaperOption(stringResource(R.string.wallpaper_poster), it, POSTER_RATIO)
                        },
                    ),
                    name = details?.title.orEmpty(),
                )
                if (state.signedIn && details != null) {
                    FilledTonalIconButton(
                        shapes = IconButtonDefaults.shapes(),
                        onClick = { addingToList = true },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = SCRIM_ALPHA),
                        ),
                    ) {
                        Icon(TagSymbols.PlaylistAdd, contentDescription = stringResource(R.string.social_add_to_list))
                    }
                }
                FilledTonalIconButton(
                    shapes = IconButtonDefaults.shapes(),
                    onClick = { onShare(state.type, state.route.tmdbId) },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = SCRIM_ALPHA),
                    ),
                ) {
                    Icon(Symbols.Share, contentDescription = stringResource(R.string.share_open))
                }
            }
        }
    }
}

private const val SCRIM_ALPHA = 0.8f
private const val BACKDROP_RATIO = 16f / 9f
private const val POSTER_RATIO = 2f / 3f
private const val BANNER_RATIO = 19f / 4f

internal fun openUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
}

private fun listedMessage(resources: android.content.res.Resources, status: WatchStatus?): String =
    if (status == null) {
        resources.getString(R.string.list_removed_title)
    } else {
        resources.getString(R.string.list_moved_to, resources.getString(status.labelRes()))
    }
