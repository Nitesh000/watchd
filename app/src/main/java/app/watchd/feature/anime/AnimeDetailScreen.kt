package app.watchd.feature.anime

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
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.WatchdPullToRefresh
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.AnimeCharacter
import app.watchd.core.model.AnimeRef
import app.watchd.core.model.Company
import app.watchd.core.model.Person
import app.watchd.feature.title.TitleBodySkeleton
import app.watchd.feature.title.openUrl
import app.watchd.feature.wallpaper.WallpaperButton
import app.watchd.feature.wallpaper.WallpaperOption
import app.watchd.navigation.SECTION_ANILIST
import app.watchd.navigation.SeasonRoute
import app.watchd.navigation.SectionRoute

private const val SCRIM_ALPHA = 0.8f
private const val BACKDROP_RATIO = 16f / 9f
private const val POSTER_RATIO = 2f / 3f
private const val BANNER_RATIO = 19f / 4f

@Composable
fun AnimeDetailScreen(
    onOpenAnime: (AnimeRef) -> Unit,
    /** Opens the mapped show's season, linked to this anime's AniList progress. */
    onOpenSeason: (route: SeasonRoute) -> Unit,
    onOpenMovie: (tmdbId: Long, title: String) -> Unit,
    onBack: () -> Unit,
    onShare: (aniListId: Long) -> Unit,
    modifier: Modifier = Modifier,
    onOpenGenre: (genre: String, manga: Boolean) -> Unit = { _, _ -> },
    onOpenTag: (tag: String, manga: Boolean) -> Unit = { _, _ -> },
    onOpenVoiceActor: (AnimeCharacter) -> Unit = {},
    onOpenSection: (SectionRoute) -> Unit = {},
    onOpenUser: (SocialUser) -> Unit = {},
    onOpenDiscussions: (aniListId: Long, title: String, manga: Boolean) -> Unit = { _, _, _ -> },
    onOpenReview: (reviewId: Long) -> Unit = {},
    onOpenStaff: (Person) -> Unit = {},
    onOpenCompany: (Company) -> Unit = {},
    onWriteReview: (aniListId: Long, title: String) -> Unit = { _, _ -> },
    viewModel: AnimeDetailViewModel = hiltViewModel(),
    listViewModel: AnimeListEntryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState by listViewModel.state.collectAsStateWithLifecycle()
    // Back from its episodes page, where ticking episodes moves your AniList progress.
    var resumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        if (resumed) listViewModel.reload() else resumed = true
        onPauseOrDispose { }
    }
    val context = LocalContext.current
    val showCredits = LocalDisplayPrefs.current.credits

    Scaffold(modifier = modifier, contentWindowInsets = WindowInsets(0)) { padding ->
        // Pull down for fresh details and your own state; the indicator sits below the status bar.
        WatchdPullToRefresh(
            isRefreshing = state.refreshing,
            onRefresh = {
                viewModel.refresh()
                listViewModel.reload()
            },
            modifier = Modifier.fillMaxSize().padding(padding),
            indicatorPadding = WindowInsets.statusBars.asPaddingValues(),
        ) {
            val details = state.details
            LazyColumn(
                contentPadding = PaddingValues(
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 32.dp,
                ),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "hero") {
                    AnimeHero(
                        aniListId = state.route.aniListId,
                        title = details?.title ?: state.route.title,
                        coverUrl = details?.coverUrl ?: state.route.coverUrl,
                        details = details,
                    )
                }
                when {
                    details != null -> {
                        item(key = "actions") {
                            AnimeActions(
                                mapping = state.mapping,
                                mappingChecked = state.mappingChecked,
                                onEpisodes = { mapping ->
                                    val tv = mapping.tmdbTvId
                                    val movie = mapping.tmdbMovieId
                                    when {
                                        tv != null -> onOpenSeason(
                                            SeasonRoute(
                                                showTmdbId = tv,
                                                season = mapping.season ?: 1,
                                                showTitle = details.title,
                                                aniListId = details.id,
                                                episodeOffset = mapping.episodeOffset,
                                            ),
                                        )
                                        movie != null -> onOpenMovie(movie, details.title)
                                    }
                                },
                                onDiscuss = { onOpenDiscussions(details.id, details.title, details.manga) },
                                manga = details.manga,
                            )
                        }
                        if (listState.entry != null) {
                            item(key = "list-entry") { AnimeListEntryCard(listState, listViewModel) }
                        }
                        animeSections(
                            details = details,
                            showSpoilerTags = state.showSpoilerTags,
                            onToggleSpoilerTags = viewModel::toggleSpoilerTags,
                            onOpenAnime = onOpenAnime,
                            onOpenUrl = { openUrl(context, it) },
                            onOpenGenre = { onOpenGenre(it, details.manga) },
                            onOpenTag = { onOpenTag(it, details.manga) },
                            onOpenReview = onOpenReview,
                            onOpenStaff = onOpenStaff,
                            onOpenCompany = onOpenCompany,
                            showCredits = showCredits,
                            onWriteReview = { onWriteReview(details.id, details.title) }.takeIf { viewModel.canVote },
                            onOpenVoiceActor = onOpenVoiceActor,
                            onToggleFavourite = viewModel::toggleFavourite.takeIf { viewModel.canVote },
                            onRateRecommendation = viewModel::rate.takeIf { viewModel.canVote },
                            onSeeAll = { section ->
                                onOpenSection(SectionRoute(SECTION_ANILIST, details.id, section.name, details.title))
                            },
                            onOpenReviewer = { review ->
                                onOpenUser(
                                    SocialUser(
                                        SocialSource.AniList,
                                        review.authorId?.toString() ?: "0",
                                        review.author.orEmpty(),
                                        review.authorAvatar,
                                    ),
                                )
                            },
                        )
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
                        details?.bannerUrl?.let {
                            WallpaperOption(stringResource(R.string.wallpaper_banner), it, BANNER_RATIO)
                        },
                        details?.coverUrl?.let {
                            WallpaperOption(stringResource(R.string.wallpaper_cover), it, POSTER_RATIO)
                        },
                    ),
                    name = details?.title.orEmpty(),
                )
                FilledTonalIconButton(
                    shapes = IconButtonDefaults.shapes(),
                    onClick = { onShare(state.route.aniListId) },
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
