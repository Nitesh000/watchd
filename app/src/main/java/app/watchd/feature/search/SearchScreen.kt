package app.watchd.feature.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.designsystem.component.ChoiceChip
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PosterSkeleton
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

    Column(modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        OutlinedTextField(
            value = query,
            onValueChange = viewModel::onQueryChange,
            placeholder = { Text(stringResource(R.string.search_everything_hint)) },
            singleLine = true,
            leadingIcon = {
                IconButton(shapes = IconButtonDefaults.shapes(), onClick = onBack) {
                    Icon(
                        Symbols.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
            trailingIcon = {
                when {
                    query.isNotEmpty() -> IconButton(shapes = IconButtonDefaults.shapes(), onClick = {
                        viewModel.onQueryChange("")
                    }) {
                        Icon(Symbols.Close, contentDescription = stringResource(R.string.search_clear))
                    }
                    voiceAvailable -> IconButton(shapes = IconButtonDefaults.shapes(), onClick = {
                        voice.launch(
                            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                ),
                        )
                    }) { Icon(Symbols.Mic, contentDescription = stringResource(R.string.search_voice)) }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                keyboard?.hide()
                viewModel.submit()
            }),
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth().padding(16.dp).focusRequester(focus),
        )

        LibraryMatches(local, onOpen = { match ->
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
        })
        when (val r = results) {
            SearchResults.Idle -> RecentSearches(
                recent,
                onPick = viewModel::submit,
                onRemove = viewModel::removeRecent,
                onClear = viewModel::clearRecent,
            )
            SearchResults.Loading -> ResultGrid { items(SKELETON_COUNT) { PosterSkeleton() } }
            is SearchResults.Error -> ErrorState(r.message, onRetry = { viewModel.submit() })
            is SearchResults.Success -> {
                val titles = r.items.filtered(filters)
                val anime = r.anime.takeIf {
                    filters.scope == SearchScope.All || filters.scope == SearchScope.Anime
                }.orEmpty().sortedFor(filters.sort)
                val manga = r.manga.takeIf {
                    showManga && (filters.scope == SearchScope.All || filters.scope == SearchScope.Manga)
                }.orEmpty().sortedFor(filters.sort)
                SearchFilterChips(filters, showManga, viewModel::setScope, viewModel::setSort)
                if (titles.isEmpty() && anime.isEmpty() && manga.isEmpty()) {
                    MessageState(
                        title = stringResource(R.string.search_no_results_title),
                        body = stringResource(R.string.search_no_results_body, r.query),
                        icon = Symbols.SearchOff,
                    )
                } else {
                    val now = Instant.now()
                    // Section titles only when more than one kind of result is showing.
                    val titled = listOf(titles, anime, manga).count { it.isNotEmpty() } > 1
                    ResultGrid {
                        if (titled && titles.isNotEmpty()) sectionTitle(R.string.tab_movies_tv)
                        items(titles, key = { "${it.type}-${it.tmdbId}" }) { item ->
                            MediaPoster(item, onOpenTitle = {
                                viewModel.submit(query)
                                onOpenTitle(it)
                            })
                        }
                        if (titled && anime.isNotEmpty()) sectionTitle(R.string.tab_anime)
                        items(anime, key = { "anime-${it.aniListId}" }) { item ->
                            AnimeCard(item, now, onOpen = {
                                viewModel.submit(query)
                                onOpenAnime(it.aniListId, it.title, it.coverUrl)
                            })
                        }
                        if (titled && manga.isNotEmpty()) sectionTitle(R.string.tab_manga)
                        items(manga, key = { "manga-${it.aniListId}" }) { item ->
                            AnimeCard(item, now, onOpen = {
                                viewModel.submit(query)
                                onOpenAnime(it.aniListId, it.title, it.coverUrl)
                            }, origin = "search-manga")
                        }
                    }
                }
            }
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

/** Type and sort chips, wrapped onto lines so every choice stays visible. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchFilterChips(
    filters: SearchFilters,
    showManga: Boolean,
    onScope: (SearchScope) -> Unit,
    onSort: (SearchSort) -> Unit,
) {
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SearchScope.entries.filter { showManga || it != SearchScope.Manga }.forEach { scope ->
            ChoiceChip(stringResource(scope.label()), filters.scope == scope, { onScope(scope) })
        }
        Box(Modifier.width(4.dp))
        SearchSort.entries.forEach { sort ->
            ChoiceChip(stringResource(sort.label()), filters.sort == sort, { onSort(sort) })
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

@Composable
private fun RecentSearches(
    recent: List<String>,
    onPick: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    if (recent.isEmpty()) return
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            ListItem(
                headlineContent = {
                    Text(stringResource(R.string.search_recent), style = MaterialTheme.typography.titleSmall)
                },
                trailingContent = {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = onClear) {
                        Text(stringResource(R.string.search_clear_recent))
                    }
                },
            )
        }
        items(recent, key = { it }) { q ->
            ListItem(
                headlineContent = { Text(q) },
                leadingContent = { Icon(Symbols.History, contentDescription = null) },
                trailingContent = {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = { onRemove(q) }) {
                        Icon(Symbols.Close, contentDescription = stringResource(R.string.search_remove_recent, q))
                    }
                },
                modifier = Modifier.clickable { onPick(q) }.animateItem(),
            )
        }
    }
}

/** Search keeps posters (list rows would hide the artwork people scan for), with the user's column count. */
@Composable
private fun catalogGridForSearch(): GridCells {
    val columns = LocalDisplayPrefs.current.gridColumns
    return if (columns > 0) GridCells.Fixed(columns) else GridCells.Adaptive(minSize = 112.dp)
}
