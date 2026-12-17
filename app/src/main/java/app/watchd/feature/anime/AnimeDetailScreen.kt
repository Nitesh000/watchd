package app.watchd.feature.anime

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.model.AnimeCharacter
import app.watchd.core.model.AnimeRef
import app.watchd.feature.title.TitleBodySkeleton
import app.watchd.feature.title.openUrl
import app.watchd.feature.wallpaper.WallpaperButton
import app.watchd.feature.wallpaper.WallpaperOption

private const val SCRIM_ALPHA = 0.8f
private const val BACKDROP_RATIO = 16f / 9f
private const val POSTER_RATIO = 2f / 3f
private const val BANNER_RATIO = 19f / 4f

@Composable
fun AnimeDetailScreen(
    onOpenAnime: (AnimeRef) -> Unit,
    onOpenSeason: (showTmdbId: Long, season: Int, title: String) -> Unit,
    onOpenMovie: (tmdbId: Long, title: String) -> Unit,
    onBack: () -> Unit,
    onShare: (aniListId: Long) -> Unit,
    modifier: Modifier = Modifier,
    onOpenGenre: (String) -> Unit = {},
    onOpenVoiceActor: (AnimeCharacter) -> Unit = {},
    viewModel: AnimeDetailViewModel = hiltViewModel(),
    listViewModel: AnimeListEntryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState by listViewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(modifier = modifier, contentWindowInsets = WindowInsets(0)) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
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
                                siteUrl = details.siteUrl,
                                onEpisodes = { mapping ->
                                    val tv = mapping.tmdbTvId
                                    val movie = mapping.tmdbMovieId
                                    when {
                                        tv != null -> onOpenSeason(tv, mapping.season ?: 1, details.title)
                                        movie != null -> onOpenMovie(movie, details.title)
                                    }
                                },
                                onOpenUrl = { openUrl(context, it) },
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
                            onOpenGenre = onOpenGenre,
                            onOpenVoiceActor = onOpenVoiceActor,
                        )
                    }
                    state.loading -> item(key = "loading") { TitleBodySkeleton() }
                    else -> item(key = "error") { ErrorState(state.error, viewModel::load) }
                }
            }
            FilledTonalIconButton(
                onClick = onBack,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = SCRIM_ALPHA),
                ),
                modifier = Modifier.statusBarsPadding().padding(8.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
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
                    onClick = { onShare(state.route.aniListId) },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = SCRIM_ALPHA),
                    ),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.share_open))
                }
            }
        }
    }
}
