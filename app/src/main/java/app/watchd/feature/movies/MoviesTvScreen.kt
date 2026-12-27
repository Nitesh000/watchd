package app.watchd.feature.movies

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.media.MediaShelf
import app.watchd.core.designsystem.component.EditorialHeader
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.GenreTiles
import app.watchd.core.designsystem.component.GlassIconButton
import app.watchd.core.designsystem.component.HeroCarousel
import app.watchd.core.designsystem.component.HeroItem
import app.watchd.core.designsystem.component.LocalFloatingNavInset
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.RankedItem
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.ShelfHeader
import app.watchd.core.designsystem.component.headerKey
import app.watchd.core.designsystem.component.posterKey
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.designsystem.component.shelf
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.WatchdSymbols
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.quickTarget
import java.util.Locale

private const val HERO_COUNT = 8
private const val TOP_COUNT = 10

@Composable
fun MoviesTvScreen(
    onOpenTitle: (MediaItem) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenShelf: (MediaType, MediaShelf) -> Unit,
    onOpenBrowse: (MediaType, genreId: Int?, genreName: String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MoviesTvViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    MoviesTvHome(
        state = state,
        onOpenTitle = onOpenTitle,
        onOpenSearch = onOpenSearch,
        onOpenShelf = onOpenShelf,
        onOpenBrowse = onOpenBrowse,
        onType = viewModel::setType,
        onRetry = viewModel::refresh,
        modifier = modifier,
    )
}

/** The Movies & TV tab's content, without the view model (also used by screenshot tests). */
@Composable
internal fun MoviesTvHome(
    state: MoviesHomeState,
    onOpenTitle: (MediaItem) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenShelf: (MediaType, MediaShelf) -> Unit,
    onOpenBrowse: (MediaType, genreId: Int?, genreName: String?) -> Unit,
    onType: (MediaType) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val type = state.type

    PullToReload(onRefresh = onRetry, dataKey = state, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = LocalFloatingNavInset.current + 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                EditorialHeader(
                    eyebrow = stringResource(R.string.discover_eyebrow),
                    title = stringResource(
                        if (type ==
                            MediaType.Movie
                        ) {
                            R.string.movies_type_movies
                        } else {
                            R.string.movies_type_tv
                        },
                    ),
                ) {
                    GlassIconButton(
                        Symbols.Tune,
                        stringResource(R.string.browse_filters),
                        onClick = { onOpenBrowse(type, null, null) },
                    )
                    GlassIconButton(
                        Symbols.Search,
                        stringResource(R.string.movies_search_hint),
                        onClick = onOpenSearch,
                    )
                }
            }
            item(key = "type") {
                Row(Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 4.dp)) {
                    PillToggle(
                        options = listOf(
                            stringResource(R.string.movies_type_movies),
                            stringResource(R.string.movies_type_tv),
                        ),
                        selectedIndex = MediaType.entries.indexOf(type),
                        onSelect = { onType(MediaType.entries[it]) },
                        icons = listOf(Symbols.Movie, WatchdSymbols.Television),
                    )
                }
            }
            if (!state.configured) {
                item(key = "unconfigured") {
                    MessageState(
                        title = stringResource(R.string.tmdb_not_configured_title),
                        body = stringResource(R.string.tmdb_not_configured_body),
                        icon = Symbols.Key,
                        modifier = Modifier.padding(top = 48.dp),
                    )
                }
                return@LazyColumn
            }
            if (state.allFailed) {
                item(key = "error") { ErrorState(null, onRetry, Modifier.padding(top = 48.dp)) }
                return@LazyColumn
            }
            heroAndTop(state, onOpenTitle, onOpenShelf)
            shelf(
                key = "for-you-$type",
                title = { stringResource(R.string.discover_for_you) },
                subtitle = { stringResource(R.string.discover_for_you_body) },
                items = state.recommended.items,
                loading = state.recommended.loading,
                itemKey = { "for-you-${it.tmdbId}" },
            ) { _, item, itemModifier -> MediaPoster(item, onOpenTitle, itemModifier, origin = "for-you") }
            MediaShelf.forType(type).filter {
                it != MediaShelf.TrendingToday && it != MediaShelf.TrendingWeek
            }.forEach { s ->
                val rail = state.rail(s)
                shelf(
                    key = "${s.name}-$type",
                    title = { stringResource(s.title(type)) },
                    items = rail.items,
                    loading = rail.loading,
                    itemKey = { "${s.name}-${it.tmdbId}" },
                    onSeeAll = { onOpenShelf(type, s) },
                ) { _, item, itemModifier -> MediaPoster(item, onOpenTitle, itemModifier, origin = s.name) }
            }
            if (state.genres.isNotEmpty()) {
                item(key = "genres-header") {
                    ShelfHeader(stringResource(R.string.discover_genres), Modifier.padding(top = 24.dp, bottom = 10.dp))
                }
                item(key = "genres-$type") {
                    GenreTiles(state.genres.map { genre -> genre.name to { onOpenBrowse(type, genre.id, genre.name) } })
                }
            }
            item(key = "browse-all") {
                BrowseAllCard(type) { onOpenBrowse(type, null, null) }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.heroAndTop(
    state: MoviesHomeState,
    onOpenTitle: (MediaItem) -> Unit,
    onOpenShelf: (MediaType, MediaShelf) -> Unit,
) {
    val type = state.type
    item(key = "hero-header") {
        ShelfHeader(
            title = stringResource(R.string.movies_trending),
            onSeeAll = { onOpenShelf(type, MediaShelf.TrendingWeek) },
            modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
        )
    }
    item(key = "hero-$type") {
        val week = state.rail(MediaShelf.TrendingWeek)
        HeroCarousel(
            items = week.items.take(HERO_COUNT).map { it.toHero(onOpenTitle) },
            loading = week.loading,
        )
    }
    val today = state.rail(MediaShelf.TrendingToday)
    shelf(
        key = "top-$type",
        title = { stringResource(R.string.discover_top_10_today) },
        items = today.items.take(TOP_COUNT),
        loading = today.loading,
        itemKey = { "top-${it.tmdbId}" },
        onSeeAll = { onOpenShelf(type, MediaShelf.TrendingToday) },
    ) { index, item, _ ->
        RankedItem(rank = index + 1) { MediaPoster(item, onOpenTitle, it, origin = "top") }
    }
}

@Composable
private fun BrowseAllCard(type: MediaType, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 24.dp),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(if (type == MediaType.Movie) R.string.browse_all_movies else R.string.browse_all_tv),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(stringResource(R.string.browse_all_body), style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Symbols.ArrowForward, contentDescription = null)
        }
    }
}

private fun MediaItem.toHero(open: (MediaItem) -> Unit) = HeroItem(
    key = tmdbId,
    title = title,
    imageUrl = backdropUrl ?: posterUrl,
    caption = year,
    rating = ratingLabel(),
    onClick = { open(this) },
    sharedKey = headerKey(type.name, tmdbId),
)

/**
 * A poster for a [MediaItem] that morphs into its title page. The same title can sit in several
 * rails at once, so each rail passes its own [origin] to keep the shared-element keys unique.
 */
@Composable
internal fun MediaPoster(
    item: MediaItem,
    onOpenTitle: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    origin: String = "",
) {
    val type = stringResource(if (item.type == MediaType.Movie) R.string.media_movie else R.string.media_tv)
    val shared = sharedPoster(posterKey(item.type.name, item.tmdbId), origin)
    PosterCard(
        title = item.title,
        posterUrl = item.posterUrl,
        subtitle = listOfNotNull(item.year, type).joinToString(" · "),
        rating = item.ratingLabel(),
        onClick = { shared.click { onOpenTitle(item) } },
        imageModifier = shared.modifier,
        modifier = modifier,
        onLongClick = LocalQuickActions.current.let { quick -> { quick(item.quickTarget()) } },
    )
}

internal fun MediaItem.ratingLabel(): String? = rating?.takeIf {
    it > 0
}?.let { String.format(Locale.ROOT, "%.1f", it) }

@StringRes
internal fun MediaShelf.title(type: MediaType): Int = when (this) {
    MediaShelf.TrendingToday -> R.string.discover_trending_today
    MediaShelf.TrendingWeek -> R.string.movies_trending
    MediaShelf.NowPlaying -> R.string.shelf_now_playing
    MediaShelf.Upcoming -> R.string.shelf_upcoming
    MediaShelf.AiringToday -> R.string.shelf_airing_today
    MediaShelf.OnTheAir -> R.string.shelf_on_the_air
    MediaShelf.Popular -> if (type == MediaType.Movie) R.string.shelf_popular_movies else R.string.shelf_popular_tv
    MediaShelf.TopRated -> R.string.shelf_top_rated
}
