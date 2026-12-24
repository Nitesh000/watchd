package app.watchd.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.CatalogItem
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PosterSkeleton
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.catalogCells
import app.watchd.core.designsystem.component.posterKey
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.model.MediaItem
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.quickTarget
import kotlinx.coroutines.flow.distinctUntilChanged

private const val SKELETONS = 12
private const val PREFETCH_AHEAD = 24

/** Every show, movie or watchlist title from Profile, as a grid or list (Settings → Display). */
@Composable
fun ProfileListScreen(
    onBack: () -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileListViewModel = hiltViewModel(),
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val scrollBehavior = rememberHeaderScrollBehavior()
    val gridState = rememberLazyGridState()
    LaunchedEffect(gridState, items) {
        val all = items ?: return@LaunchedEffect
        snapshotFlow { gridState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { first -> viewModel.loadPosters(all.drop(first).take(PREFETCH_AHEAD)) }
    }
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { BrowseTopBar(stringResource(viewModel.list.title), onBack, scrollBehavior) },
    ) { padding ->
        PullToReload(
            onRefresh = viewModel::refresh,
            dataKey = items,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyVerticalGrid(
                columns = catalogCells(),
                state = gridState,
                contentPadding = PaddingValues(
                    start = ScreenGutter - 4.dp,
                    end = ScreenGutter - 4.dp,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                val all = items
                when {
                    all == null -> items(SKELETONS) { PosterSkeleton() }
                    all.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        MessageState(
                            title = stringResource(R.string.profile_list_empty_title),
                            body = stringResource(R.string.profile_nothing_yet),
                        )
                    }
                    else -> items(all, key = { posterKey(it.item) }) { entry ->
                        val shared = sharedPoster(posterKey(entry.item.type.name, entry.item.tmdbId), "list")
                        CatalogItem(
                            title = entry.item.title,
                            posterUrl = entry.item.posterUrl,
                            onClick = { shared.click { onOpenTitle(entry.item) } },
                            onLongClick = LocalQuickActions.current.let { quick ->
                                { quick(entry.item.quickTarget()) }
                            },
                            imageModifier = shared.modifier,
                            subtitle = if (entry.count > 0) {
                                pluralStringResource(R.plurals.profile_episodes_watched, entry.count, entry.count)
                            } else {
                                entry.item.year
                            },
                        )
                    }
                }
            }
        }
    }
}
