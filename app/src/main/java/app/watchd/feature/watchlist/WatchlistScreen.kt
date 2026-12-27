package app.watchd.feature.watchlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.data.watchlist.WatchKind
import app.watchd.core.data.watchlist.WatchlistEntry
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.CatalogItem
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.PosterSkeleton
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.component.WatchdPullToRefresh
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.catalogCells
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.component.rememberLatestSnackbar
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.designsystem.icon.WatchdSymbols
import app.watchd.feature.lists.icon
import app.watchd.feature.lists.label
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.QuickTarget

private const val SKELETONS = 9

/**
 * Your lists in one place: movies and shows from Watchd's own lists, anime and manga from AniList.
 * Pick a list (Planning is the watchlist), filter by kind, sort, pull to refresh, remove with Undo.
 */
@Composable
fun WatchlistScreen(
    onBack: () -> Unit,
    onOpen: (WatchlistEntry) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WatchlistViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = rememberHeaderScrollBehavior()
    val snackbar = rememberLatestSnackbar()
    val removed = stringResource(R.string.watchlist_removed)
    val undo = stringResource(R.string.action_undo)
    val failed = stringResource(R.string.watchlist_failed)
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                is WatchlistEvent.Removed ->
                    snackbar.show(removed.format(event.entry.title), SnackbarTone.Info, undo) {
                        viewModel.undo(event.entry)
                    }
                WatchlistEvent.Failed -> snackbar.show(failed, SnackbarTone.Error)
            }
        }
    }
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        snackbarHost = { WatchdSnackbarHost(snackbar.state) },
        topBar = {
            BrowseTopBar(stringResource(R.string.watchlist_title), onBack, scrollBehavior) {
                SortMenu(state.sort, viewModel::setSort)
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(Symbols.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.watchlist_add)) },
            )
        },
    ) { padding ->
        WatchdPullToRefresh(
            isRefreshing = state.refreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            WatchlistGrid(
                state,
                padding,
                onOpen,
                WatchlistActions(viewModel::setStatus, viewModel::setFilter, viewModel::remove),
            )
        }
    }
}

internal class WatchlistActions(
    val onStatus: (WatchStatus) -> Unit = {},
    val onFilter: (WatchlistFilter) -> Unit = {},
    val onRemove: (WatchlistEntry) -> Unit = {},
)

@Composable
internal fun WatchlistGrid(
    state: WatchlistUiState,
    padding: PaddingValues,
    onOpen: (WatchlistEntry) -> Unit,
    actions: WatchlistActions,
) {
    val onFilter = actions.onFilter
    val onRemove = actions.onRemove
    val quick = LocalQuickActions.current
    LazyVerticalGrid(
        columns = catalogCells(),
        contentPadding = PaddingValues(
            start = ScreenGutter - 4.dp,
            end = ScreenGutter - 4.dp,
            top = padding.calculateTopPadding() + 4.dp,
            // Room for the Add button.
            bottom = padding.calculateBottomPadding() + 96.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "lists", span = { GridItemSpan(maxLineSpan) }) {
            PillToggle(
                options = WatchStatus.entries.map { "${it.label()} ${state.statusCounts[it] ?: 0}" },
                selectedIndex = WatchStatus.entries.indexOf(state.status),
                onSelect = { actions.onStatus(WatchStatus.entries[it]) },
                icons = WatchStatus.entries.map { it.icon() },
            )
        }
        if (state.traktFull) {
            item(key = "trakt-full", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.watchlist_trakt_full),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        if (state.filters.size > 2) {
            item(key = "filters", span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.padding(bottom = 4.dp)) {
                    PillToggle(
                        options = state.filters.map { filter ->
                            "${stringResource(filter.label)} ${state.counts[filter] ?: 0}"
                        },
                        selectedIndex = state.filters.indexOf(state.filter),
                        onSelect = { onFilter(state.filters[it]) },
                        icons = state.filters.map { it.icon },
                    )
                }
            }
        }
        val entries = state.entries
        when {
            entries == null -> items(SKELETONS) { PosterSkeleton() }
            entries.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                MessageState(
                    title = stringResource(R.string.watchlist_empty_title),
                    body = stringResource(R.string.watchlist_empty_body),
                    icon = Symbols.BookmarkAdd,
                )
            }
            else -> items(entries, key = { it.key }) { entry ->
                CatalogItem(
                    title = entry.title,
                    posterUrl = entry.posterUrl,
                    onClick = { onOpen(entry) },
                    onLongClick = { quick(entry.quickTarget()) },
                    subtitle = listOfNotNull(stringResource(entry.kind.label), entry.year).joinToString(" · "),
                    // Removing an anime deletes its AniList entry, progress and all: only offered for Planning.
                    badge = if (entry.kind.ownList || entry.status == WatchStatus.Planning) {
                        { RemoveBadge(entry, onRemove) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun RemoveBadge(entry: WatchlistEntry, onRemove: (WatchlistEntry) -> Unit) {
    FilledTonalIconButton(
        onClick = { onRemove(entry) },
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier.size(32.dp),
    ) {
        Icon(
            Symbols.BookmarkRemove,
            contentDescription = stringResource(R.string.watchlist_remove, entry.title),
            modifier = Modifier.size(18.dp),
        )
    }
}

private val WatchKind.ownList: Boolean get() = this == WatchKind.Movie || this == WatchKind.Show

@Composable
private fun SortMenu(sort: WatchlistSort, onSort: (WatchlistSort) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(shapes = IconButtonDefaults.shapes(), onClick = { open = true }) {
            Icon(Symbols.Sort, contentDescription = stringResource(R.string.watchlist_sort))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            WatchlistSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(stringResource(option.label)) },
                    leadingIcon = { RadioButton(selected = option == sort, onClick = null) },
                    onClick = {
                        onSort(option)
                        open = false
                    },
                )
            }
        }
    }
}

internal val WatchKind.label: Int
    get() = when (this) {
        WatchKind.Movie -> R.string.watchlist_kind_movie
        WatchKind.Show -> R.string.watchlist_kind_show
        WatchKind.Anime -> R.string.watchlist_kind_anime
        WatchKind.Manga -> R.string.watchlist_kind_manga
    }

private val WatchlistFilter.label: Int
    get() = kind?.label ?: R.string.watchlist_filter_all

private val WatchlistFilter.icon
    get() = when (this) {
        WatchlistFilter.All -> TagSymbols.Apps
        WatchlistFilter.Movies -> Symbols.Movie
        WatchlistFilter.Shows -> WatchdSymbols.Television
        WatchlistFilter.Anime -> WatchdSymbols.Tomoe
        WatchlistFilter.Manga -> TagSymbols.MenuBook
    }

private val WatchlistSort.label: Int
    get() = when (this) {
        WatchlistSort.Added -> R.string.watchlist_sort_added
        WatchlistSort.Title -> R.string.watchlist_sort_title
        WatchlistSort.Year -> R.string.watchlist_sort_year
    }

internal fun WatchlistEntry.quickTarget(): QuickTarget = when (kind) {
    WatchKind.Movie -> QuickTarget.Title(app.watchd.core.model.MediaType.Movie, id, title, posterUrl, year)
    WatchKind.Show -> QuickTarget.Title(app.watchd.core.model.MediaType.Tv, id, title, posterUrl, year)
    WatchKind.Anime, WatchKind.Manga -> QuickTarget.Anime(id, title, posterUrl, year)
}
