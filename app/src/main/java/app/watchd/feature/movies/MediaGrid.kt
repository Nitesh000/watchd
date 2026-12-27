package app.watchd.feature.movies

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import app.watchd.R
import app.watchd.core.designsystem.component.CatalogItem
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PosterSkeleton
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.catalogCells
import app.watchd.core.designsystem.component.posterKey
import app.watchd.core.designsystem.component.sharedElementModifier
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.quickTarget

private const val SKELETONS = 12
private const val APPEND_SKELETONS = 3

/** A paged grid (or list, per Settings → Display) of movies and shows. */
@Composable
internal fun MediaGrid(
    results: LazyPagingItems<MediaItem>,
    padding: PaddingValues,
    onOpenTitle: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    header: (LazyGridScope.() -> Unit)? = null,
) {
    LazyVerticalGrid(
        columns = catalogCells(),
        contentPadding = PaddingValues(
            start = ScreenGutter - 4.dp,
            end = ScreenGutter - 4.dp,
            top = padding.calculateTopPadding() + 4.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        header?.invoke(this)
        when (val refresh = results.loadState.refresh) {
            is LoadState.Loading -> if (results.itemCount == 0) items(SKELETONS) { PosterSkeleton() }
            is LoadState.Error -> if (results.itemCount == 0) {
                item(key = "error", span = { GridItemSpan(maxLineSpan) }) {
                    ErrorState(refresh.error, results::retry)
                }
            }
            is LoadState.NotLoading -> if (results.itemCount == 0) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    MessageState(
                        title = stringResource(R.string.browse_empty_title),
                        body = stringResource(R.string.browse_empty_body),
                        icon = Symbols.SearchOff,
                    )
                }
            }
        }
        items(results.itemCount, key = results.itemKey { "${it.type}-${it.tmdbId}" }) { index ->
            results[index]?.let { MediaCatalogItem(it, onOpenTitle) }
        }
        if (results.loadState.append is LoadState.Loading) items(APPEND_SKELETONS) { PosterSkeleton() }
    }
}

@Composable
private fun MediaCatalogItem(item: MediaItem, onOpenTitle: (MediaItem) -> Unit) {
    val type = stringResource(if (item.type == MediaType.Movie) R.string.media_movie else R.string.media_tv)
    CatalogItem(
        title = item.title,
        posterUrl = item.posterUrl,
        subtitle = listOfNotNull(item.year, type).joinToString(" · "),
        rating = item.ratingLabel(),
        onClick = { onOpenTitle(item) },
        imageModifier = sharedElementModifier(posterKey(item.type.name, item.tmdbId)),
        onLongClick = LocalQuickActions.current.let { quick -> { quick(item.quickTarget()) } },
    )
}
