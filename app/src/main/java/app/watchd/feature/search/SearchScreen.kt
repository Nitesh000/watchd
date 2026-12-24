package app.watchd.feature.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.database.LibraryEntity
import app.watchd.core.designsystem.component.ChoiceChip
import app.watchd.core.designsystem.component.CollapsingHeader
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.FilterSection
import app.watchd.core.designsystem.component.FilterSheet
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PosterSkeleton
import app.watchd.core.designsystem.component.SearchFilterButton
import app.watchd.core.designsystem.component.WatchdSearchField
import app.watchd.core.designsystem.component.groupedShape
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.AnimeItem
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.feature.anime.AnimeCard
import app.watchd.feature.movies.MediaPoster
import app.watchd.feature.title.openUrl
import java.time.Instant

private const val SKELETON_COUNT = 9

@Composable
fun SearchScreen(
    onOpenTitle: (MediaItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAnime: (id: Long, title: String, coverUrl: String?) -> Unit = { _, _, _ -> },
    onOpenFilters: (scope: SearchScope, query: String) -> Unit = { _, _ -> },
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val showManga by viewModel.showManga.collectAsStateWithLifecycle()
    val local by viewModel.local.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val voiceAvailable = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(context.packageManager) != null
    }
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(viewModel::submit)
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    // The search field hides while you scroll down through results and comes back on scroll up,
    // like every other header (shared behaviour, see ScrollChrome).
    val header = rememberHeaderScrollBehavior()
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    if (filtersOpen) {
        SearchFilterSheet(
            filters,
            showManga,
            onScope = viewModel::setScope,
            onSort = viewModel::setSort,
            onDismiss = { filtersOpen = false },
            onMoreFilters = { scope ->
                filtersOpen = false
                onOpenFilters(scope, query)
            },
        )
    }

    Column(
        modifier.fillMaxSize().statusBarsPadding().imePadding().nestedScroll(header.nestedScrollConnection),
    ) {
        // The screen already pads for the status bar.
        CollapsingHeader(header, windowInsets = WindowInsets(0)) {
            WatchdSearchField(
                query = query,
                onQueryChange = viewModel::onQueryChange,
                placeholder = stringResource(R.string.search_everything_hint),
                onSearch = {
                    keyboard?.hide()
                    viewModel.submit()
                },
                leading = {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) {
                        Icon(Symbols.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (query.isEmpty() && voiceAvailable) {
                        IconButton(shapes = IconButtonDefaults.shapes(), onClick = {
                            voice.launch(
                                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                    .putExtra(
                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                    ),
                            )
                        }) { Icon(Symbols.Mic, contentDescription = stringResource(R.string.search_voice)) }
                    }
                    // Type and sort live in a sheet, like the browse screens, so they never take
                    // room from the results. The badge says how many are set.
                    SearchFilterButton(filters.activeCount, onClick = { filtersOpen = true })
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
            )
        }

        val openMatch: (LibraryEntity) -> Unit = { match ->
            when (match.kind) {
                "movie", "tv" -> onOpenTitle(
                    MediaItem(
                        match.externalId,
                        if (match.kind ==
                            "movie"
                        ) {
                            MediaType.Movie
                        } else {
                            MediaType.Tv
                        },
                        match.title,
                        match.posterUrl,
                        null,
                        match.year?.toString(),
                        null,
                    ),
                )
                "manga" -> openUrl(context, "https://anilist.co/manga/${match.externalId}")
                else -> onOpenAnime(match.externalId, match.title, match.posterUrl)
            }
        }
        when (val r = results) {
            SearchResults.Idle -> {
                LibraryMatches(local, onOpen = openMatch)
                RecentSearches(
                    recent,
                    onPick = viewModel::submit,
                    onRemove = viewModel::removeRecent,
                    onClear = viewModel::clearRecent,
                )
            }
            SearchResults.Loading -> ResultGrid {
                libraryRow(local, openMatch)
                items(SKELETON_COUNT) { PosterSkeleton() }
            }
            is SearchResults.Error -> {
                LibraryMatches(local, onOpen = openMatch)
                ErrorState(r.message, onRetry = { viewModel.submit() })
            }
            is SearchResults.Success -> SearchSuccess(
                results = r,
                filters = filters,
                showManga = showManga,
                library = local,
                onOpenMatch = openMatch,
                onOpenTitle = {
                    viewModel.submit(query)
                    onOpenTitle(it)
                },
                onOpenAnime = { id, title, cover ->
                    viewModel.submit(query)
                    onOpenAnime(id, title, cover)
                },
            )
        }
    }
}

/** Results for a search. Library matches scroll with the results, so the results get the screen. */
@Composable
@Suppress("LongParameterList")
internal fun SearchSuccess(
    results: SearchResults.Success,
    filters: SearchFilters,
    showManga: Boolean,
    library: List<LibraryEntity>,
    onOpenMatch: (LibraryEntity) -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
    onOpenAnime: (id: Long, title: String, coverUrl: String?) -> Unit,
    now: Instant = Instant.now(),
) {
    val titles = results.items.filtered(filters)
    val anime = results.anime.takeIf {
        filters.scope == SearchScope.All || filters.scope == SearchScope.Anime
    }.orEmpty().sortedFor(filters.sort)
    val manga = results.manga.takeIf {
        showManga && (filters.scope == SearchScope.All || filters.scope == SearchScope.Manga)
    }.orEmpty().sortedFor(filters.sort)
    // Section titles only when more than one kind of result is showing.
    val titled = listOf(titles, anime, manga).count { it.isNotEmpty() } > 1
    ResultGrid {
        libraryRow(library, onOpenMatch)
        if (titles.isEmpty() && anime.isEmpty() && manga.isEmpty()) {
            item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                MessageState(
                    title = stringResource(R.string.search_no_results_title),
                    body = stringResource(R.string.search_no_results_body, results.query),
                    icon = Symbols.SearchOff,
                )
            }
        }
        if (titled && titles.isNotEmpty()) sectionTitle(R.string.tab_movies_tv)
        items(titles, key = { "${it.type}-${it.tmdbId}" }) { item -> MediaPoster(item, onOpenTitle = onOpenTitle) }
        if (titled && anime.isNotEmpty()) sectionTitle(R.string.tab_anime)
        items(anime, key = { "anime-${it.aniListId}" }) { item ->
            AnimeCard(item, now, onOpen = { onOpenAnime(it.aniListId, it.title, it.coverUrl) })
        }
        if (titled && manga.isNotEmpty()) sectionTitle(R.string.tab_manga)
        items(manga, key = { "manga-${it.aniListId}" }) { item ->
            AnimeCard(item, now, onOpen = { onOpenAnime(it.aniListId, it.title, it.coverUrl) }, origin = "search-manga")
        }
    }
}

private fun LazyGridScope.sectionTitle(@StringRes title: Int) {
    item(key = "section-$title", span = { GridItemSpan(maxLineSpan) }) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private fun List<MediaItem>.filtered(filters: SearchFilters): List<MediaItem> {
    val scoped = when (filters.scope) {
        SearchScope.All -> this
        SearchScope.Movies -> filter { it.type == MediaType.Movie }
        SearchScope.Tv -> filter { it.type == MediaType.Tv }
        SearchScope.Anime, SearchScope.Manga -> emptyList()
    }
    return when (filters.sort) {
        SearchSort.Relevance -> scoped
        SearchSort.TopRated -> scoped.sortedByDescending { it.rating ?: 0.0 }
        SearchSort.Newest -> scoped.sortedByDescending { it.year.orEmpty() }
    }
}

private fun List<AnimeItem>.sortedFor(sort: SearchSort): List<AnimeItem> = when (sort) {
    SearchSort.Relevance -> this
    SearchSort.TopRated -> sortedByDescending { it.score ?: 0 }
    // Upcoming episodes first, then the rest as AniList ranked them.
    SearchSort.Newest -> sortedByDescending { it.nextAiringAt != null }
}

private fun LazyGridScope.libraryRow(
    matches: List<LibraryEntity>,
    onOpen: (LibraryEntity) -> Unit,
) {
    if (matches.isEmpty()) return
    item(key = "library", span = { GridItemSpan(maxLineSpan) }) {
        // The grid already has side padding.
        LibraryMatches(matches, onOpen = onOpen, edgePadding = 0.dp)
    }
}

private val SearchFilters.activeCount: Int
    get() = (if (scope != SearchScope.All) 1 else 0) + (if (sort != SearchSort.Relevance) 1 else 0)

/** Type and sort, in the same sheet the browse screens use. */
@Composable
private fun SearchFilterSheet(
    filters: SearchFilters,
    showManga: Boolean,
    onScope: (SearchScope) -> Unit,
    onSort: (SearchSort) -> Unit,
    onDismiss: () -> Unit,
    onMoreFilters: (SearchScope) -> Unit,
) {
    FilterSheet(
        title = stringResource(R.string.browse_filters),
        onDismiss = onDismiss,
        onReset = {
            onScope(SearchScope.All)
            onSort(SearchSort.Relevance)
        },
        resultsLabel = stringResource(R.string.browse_show_results),
    ) {
        FilterSection(stringResource(R.string.filter_type)) {
            val anime = LocalDisplayPrefs.current.anime
            SearchScope.entries.filter {
                (showManga || it != SearchScope.Manga) && (anime || it != SearchScope.Anime)
            }.forEach { scope ->
                ChoiceChip(stringResource(scope.label()), filters.scope == scope, { onScope(scope) })
            }
        }
        FilterSection(stringResource(R.string.filter_sort)) {
            SearchSort.entries.forEach { sort ->
                ChoiceChip(stringResource(sort.label()), filters.sort == sort, { onSort(sort) })
            }
        }
        MoreFilters(showManga, onMoreFilters)
    }
}

/** Search itself can only narrow by type; the browse screens take every filter the APIs offer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoreFilters(showManga: Boolean, onOpen: (SearchScope) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceContainerHigh, shape = MaterialTheme.shapes.extraLarge) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(color = colors.primary, contentColor = colors.onPrimary, shape = MaterialTheme.shapes.large) {
                    Icon(Symbols.Tune, contentDescription = null, modifier = Modifier.padding(8.dp).size(20.dp))
                }
                Text(
                    stringResource(R.string.filter_more_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                stringResource(R.string.filter_more_body),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val anime = LocalDisplayPrefs.current.anime
                SearchScope.entries.filter {
                    it != SearchScope.All &&
                        (showManga || it != SearchScope.Manga) &&
                        (anime || it != SearchScope.Anime)
                }
                    .forEach { scope ->
                        FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = { onOpen(scope) }) {
                            Text(stringResource(scope.label()))
                        }
                    }
            }
        }
    }
}

@StringRes
private fun SearchScope.label(): Int = when (this) {
    SearchScope.All -> R.string.search_scope_all
    SearchScope.Movies -> R.string.movies_type_movies
    SearchScope.Tv -> R.string.movies_type_tv
    SearchScope.Anime -> R.string.tab_anime
    SearchScope.Manga -> R.string.tab_manga
}

@StringRes
private fun SearchSort.label(): Int = when (this) {
    SearchSort.Relevance -> R.string.sort_relevance
    SearchSort.TopRated -> R.string.sort_top_rated
    SearchSort.Newest -> R.string.sort_newest
}

@Composable
private fun ResultGrid(content: androidx.compose.foundation.lazy.grid.LazyGridScope.() -> Unit) {
    LazyVerticalGrid(
        columns = catalogGridForSearch(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
        content = content,
    )
}

/**
 * Recent searches as one grouped list, Material 3 Expressive style: rounded tiles that join into
 * a single shape (large outer corners, small inner ones), each with a tinted history badge.
 * Nothing searched yet: a friendly start state instead of a blank screen.
 */
@Composable
internal fun RecentSearches(
    recent: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    if (recent.isEmpty()) {
        MessageState(
            title = stringResource(R.string.search_start_title),
            body = stringResource(R.string.search_start_body),
            icon = Symbols.Search,
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item(key = "header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.search_recent),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(shapes = ButtonDefaults.shapes(), onClick = onClear) {
                    Text(stringResource(R.string.search_clear_recent))
                }
            }
        }
        itemsIndexed(recent, key = { _, q -> q }) { index, q ->
            RecentSearchTile(
                query = q,
                shape = groupedShape(index, recent.size),
                onPick = { onPick(q) },
                onRemove = { onRemove(q) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun RecentSearchTile(
    query: String,
    shape: Shape,
    onPick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onPick, shape = shape, color = colors.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Icon(Symbols.History, contentDescription = null, modifier = Modifier.padding(8.dp).size(20.dp))
            }
            Text(
                query,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(shapes = IconButtonDefaults.shapes(), onClick = onRemove) {
                Icon(
                    Symbols.Close,
                    contentDescription = stringResource(R.string.search_remove_recent, query),
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** Search keeps posters (list rows would hide the artwork people scan for), with the user's column count. */
@Composable
private fun catalogGridForSearch(): GridCells {
    val columns = LocalDisplayPrefs.current.gridColumns
    return if (columns > 0) GridCells.Fixed(columns) else GridCells.Adaptive(minSize = 112.dp)
}
