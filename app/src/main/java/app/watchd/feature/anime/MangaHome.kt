package app.watchd.feature.anime

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.anime.ANIME_GENRES
import app.watchd.core.data.anime.MangaShelf
import app.watchd.core.designsystem.component.EditorialHeader
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.GenreTiles
import app.watchd.core.designsystem.component.GlassIconButton
import app.watchd.core.designsystem.component.HeroCarousel
import app.watchd.core.designsystem.component.LocalFloatingNavInset
import app.watchd.core.designsystem.component.ShelfHeader
import app.watchd.core.designsystem.component.shelf
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.AnimeItem
import java.time.Instant

private const val MANGA_HERO_COUNT = 8

/** The Manga side of the Anime tab: trending hero, ready-made shelves and genres. */
@Composable
internal fun MangaHome(
    state: MangaHomeState,
    onOpenManga: (id: Long, title: String, coverUrl: String?) -> Unit,
    onOpenBrowse: (shelf: MangaShelf?, genre: String?, search: Boolean) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    kindToggle: @Composable () -> Unit = {},
) {
    val open: (AnimeItem) -> Unit = { onOpenManga(it.aniListId, it.title, it.coverUrl) }
    LazyColumn(
        contentPadding = PaddingValues(bottom = LocalFloatingNavInset.current + 24.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item(key = "header") {
            EditorialHeader(
                eyebrow = stringResource(R.string.manga_eyebrow),
                title = stringResource(R.string.tab_manga),
            ) {
                GlassIconButton(
                    Symbols.Tune,
                    stringResource(R.string.browse_filters),
                    onClick = { onOpenBrowse(null, null, false) },
                )
                GlassIconButton(
                    Symbols.Search,
                    stringResource(R.string.manga_search_hint),
                    onClick = { onOpenBrowse(null, null, true) },
                )
            }
        }
        item(key = "kind") { kindToggle() }
        if (state.allFailed) {
            item(key = "error") { ErrorState(null, onRetry, Modifier.padding(top = 48.dp)) }
            return@LazyColumn
        }
        item(key = "hero-header") {
            ShelfHeader(
                title = stringResource(R.string.manga_shelf_trending),
                onSeeAll = { onOpenBrowse(MangaShelf.Trending, null, false) },
                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
            )
        }
        item(key = "hero") {
            val trending = state.shelves.getValue(MangaShelf.Trending)
            HeroCarousel(
                items = trending.items.take(MANGA_HERO_COUNT).map {
                    it.toHero(open)
                },
                loading = trending.loading,
            )
        }
        MangaShelf.entries.filter { it != MangaShelf.Trending }.forEach { shelf ->
            val rail = state.shelves.getValue(shelf)
            shelf(
                key = "manga-${shelf.name}",
                title = { stringResource(shelf.title()) },
                items = rail.items,
                loading = rail.loading,
                itemKey = { "manga-${shelf.name}-${it.aniListId}" },
                onSeeAll = { onOpenBrowse(shelf, null, false) },
            ) { _, item, itemModifier -> AnimeCard(item, Instant.EPOCH, open, itemModifier, origin = shelf.name) }
        }
        item(key = "genres-header") {
            ShelfHeader(stringResource(R.string.discover_genres), Modifier.padding(top = 24.dp, bottom = 10.dp))
        }
        item(key = "genres") {
            GenreTiles(ANIME_GENRES.map { genre -> genre to { onOpenBrowse(null, genre, false) } })
        }
    }
}
