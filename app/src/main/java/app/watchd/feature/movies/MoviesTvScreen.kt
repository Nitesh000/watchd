package app.watchd.feature.movies

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import app.watchd.R
import app.watchd.core.data.media.DiscoverFilters
import app.watchd.core.data.media.DiscoverSort
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.PosterSkeleton
import app.watchd.core.designsystem.component.posterKey
import app.watchd.core.designsystem.component.sharedElementModifier
import app.watchd.core.designsystem.component.topLevelWindowInsets
import app.watchd.core.designsystem.component.transparentTopBarColors
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbGenre
import java.util.Locale

private const val SKELETON_COUNT = 12
private const val APPEND_SKELETONS = 3
private val LANGUAGES = listOf("en", "ja", "ko", "hi", "ta", "te", "ml", "es", "fr", "de", "it", "zh", "pt", "tr")
private val COUNTRIES = listOf("US", "GB", "IN", "JP", "KR", "FR", "DE", "ES", "IT", "CN", "CA", "AU", "BR", "MX", "TR")

@Composable
fun MoviesTvScreen(
    onOpenTitle: (MediaItem) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MoviesTvViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val results = viewModel.results.collectAsLazyPagingItems()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = topLevelWindowInsets(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_movies_tv)) },
                colors = transparentTopBarColors(),
                actions = {
                    IconButton(onClick = onOpenSearch) {
                        Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.movies_search_hint))
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        if (!state.configured) {
            MessageState(
                title = stringResource(R.string.tmdb_not_configured_title),
                body = stringResource(R.string.tmdb_not_configured_body),
                icon = Icons.Rounded.Key,
                modifier = Modifier.fillMaxSize().padding(padding),
            )
            return@Scaffold
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 112.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 16.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            fullSpan("type") { TypeToggle(state.filters.type, viewModel::setType) }
            fullSpan("filters") {
                FilterRow(
                    filters = state.filters,
                    genres = state.genres,
                    onSort = viewModel::setSort,
                    onGenre = viewModel::toggleGenre,
                    onLanguage = viewModel::setLanguage,
                    onCountry = viewModel::setCountry,
                    onClear = viewModel::clearFilters,
                )
            }
            if (state.filters.isDefault && (state.trendingLoading || state.trending.isNotEmpty())) {
                fullSpan("trending-title") { SectionTitle(R.string.movies_trending) }
                fullSpan("trending") { TrendingRow(state.trending, state.trendingLoading, onOpenTitle) }
                fullSpan("results-title") { SectionTitle(state.filters.sort.label()) }
            }
            discoverResults(results, onOpenTitle)
        }
    }
}

private fun LazyGridScope.fullSpan(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

private fun LazyGridScope.discoverResults(results: LazyPagingItems<MediaItem>, onOpenTitle: (MediaItem) -> Unit) {
    when (val refresh = results.loadState.refresh) {
        is LoadState.Loading -> if (results.itemCount == 0) items(SKELETON_COUNT) { PosterSkeleton() }
        is LoadState.Error -> if (results.itemCount == 0) {
            fullSpan("error") { ErrorState(refresh.error.message, results::retry) }
        }
        is LoadState.NotLoading -> Unit
    }
    items(results.itemCount, key = results.itemKey { "${it.type}-${it.tmdbId}" }) { index ->
        results[index]?.let { MediaPoster(it, onOpenTitle) }
    }
    if (results.loadState.append is LoadState.Loading) items(APPEND_SKELETONS) { PosterSkeleton() }
}

@Composable
private fun TypeToggle(selected: MediaType, onSelect: (MediaType) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        MediaType.entries.forEachIndexed { index, type ->
            SegmentedButton(
                selected = type == selected,
                onClick = { onSelect(type) },
                shape = SegmentedButtonDefaults.itemShape(index, MediaType.entries.size),
            ) {
                Text(
                    stringResource(
                        if (type ==
                            MediaType.Movie
                        ) {
                            R.string.movies_type_movies
                        } else {
                            R.string.movies_type_tv
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun FilterRow(
    filters: DiscoverFilters,
    genres: List<TmdbGenre>,
    onSort: (DiscoverSort) -> Unit,
    onGenre: (Int) -> Unit,
    onLanguage: (String?) -> Unit,
    onCountry: (String?) -> Unit,
    onClear: () -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "sort") {
            DropdownChip(
                label = stringResource(filters.sort.label()),
                selected = filters.sort != DiscoverSort.Popular,
                options = DiscoverSort.entries.map { it to stringResource(it.label()) },
                onSelect = onSort,
            )
        }
        item(key = "language") {
            DropdownChip(
                label = filters.language?.let(::languageName) ?: stringResource(R.string.filter_language),
                selected = filters.language != null,
                options = listOf<String?>(null).plus(LANGUAGES).map { code ->
                    code to (code?.let(::languageName) ?: stringResource(R.string.filter_any_language))
                },
                onSelect = onLanguage,
            )
        }
        item(key = "country") {
            DropdownChip(
                label = filters.country?.let(::countryName) ?: stringResource(R.string.filter_country),
                selected = filters.country != null,
                options = listOf<String?>(null).plus(COUNTRIES).map { code ->
                    code to (code?.let(::countryName) ?: stringResource(R.string.filter_any_country))
                },
                onSelect = onCountry,
            )
        }
        items(genres, key = { "genre-${it.id}" }) { genre ->
            val selected = genre.id in filters.genreIds
            FilterChip(
                selected = selected,
                onClick = { onGenre(genre.id) },
                label = { Text(genre.name) },
                leadingIcon = if (selected) {
                    { Icon(Icons.Rounded.Check, contentDescription = null) }
                } else {
                    null
                },
            )
        }
        if (!filters.isDefault) {
            item(key = "clear") {
                InputChip(selected = false, onClick = onClear, label = { Text(stringResource(R.string.filter_clear)) })
            }
        }
    }
}

@Composable
private fun <T> DropdownChip(label: String, selected: Boolean, options: List<Pair<T, String>>, onSelect: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected,
            onClick = { expanded = true },
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun TrendingRow(items: List<MediaItem>, loading: Boolean, onOpenTitle: (MediaItem) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (loading && items.isEmpty()) {
            items(APPEND_SKELETONS * 2) { PosterSkeleton(Modifier.width(TRENDING_WIDTH)) }
        } else {
            items(items, key = { "trending-${it.type}-${it.tmdbId}" }) {
                MediaPoster(it, onOpenTitle, Modifier.width(TRENDING_WIDTH), sharedKeySuffix = "-trending")
            }
        }
    }
}

private val TRENDING_WIDTH = 140.dp

@Composable
private fun SectionTitle(@StringRes title: Int) {
    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
}

/**
 * A poster for a [MediaItem]. The same title can appear in two lists at once (trending and the
 * grid), so the trending row uses a key suffix to keep shared-element keys unique on screen.
 */
@Composable
internal fun MediaPoster(
    item: MediaItem,
    onOpenTitle: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    sharedKeySuffix: String = "",
) {
    val type = stringResource(if (item.type == MediaType.Movie) R.string.media_movie else R.string.media_tv)
    PosterCard(
        title = item.title,
        posterUrl = item.posterUrl,
        subtitle = listOfNotNull(item.year, type).joinToString(" · "),
        onClick = { onOpenTitle(item) },
        imageModifier = if (sharedKeySuffix.isEmpty()) {
            sharedElementModifier(posterKey(item.type.name, item.tmdbId))
        } else {
            Modifier
        },
        modifier = modifier,
    )
}

@StringRes
private fun DiscoverSort.label(): Int = when (this) {
    DiscoverSort.Popular -> R.string.sort_popular
    DiscoverSort.TopRated -> R.string.sort_top_rated
    DiscoverSort.Newest -> R.string.sort_newest
    DiscoverSort.MostVoted -> R.string.sort_most_voted
}

private fun languageName(code: String): String =
    Locale.forLanguageTag(code).getDisplayLanguage(Locale.getDefault()).replaceFirstChar { it.titlecase() }

private fun countryName(code: String): String = Locale.Builder().setRegion(
    code,
).build().getDisplayCountry(Locale.getDefault())
