package app.watchd.feature.movies

import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import app.watchd.R
import app.watchd.core.data.media.DiscoverFilters
import app.watchd.core.data.media.DiscoverSort
import app.watchd.core.designsystem.component.AdvancedFilters
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.ChoiceChip
import app.watchd.core.designsystem.component.FilterSection
import app.watchd.core.designsystem.component.FilterSheet
import app.watchd.core.designsystem.component.MatchToggle
import app.watchd.core.designsystem.component.TriState
import app.watchd.core.designsystem.component.TriStateChip
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbGenre
import app.watchd.feature.credits.Refreshable
import java.util.Locale

private val LANGUAGES = listOf("en", "ja", "ko", "hi", "ta", "te", "ml", "es", "fr", "de", "it", "zh", "pt", "tr")
private val COUNTRIES = listOf("US", "GB", "IN", "JP", "KR", "FR", "DE", "ES", "IT", "CN", "CA", "AU", "BR", "MX", "TR")
private val MIN_RATINGS = listOf(6, 7, 8, 9)
private const val YEARS_SHOWN = 16

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaBrowseScreen(
    onBack: () -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MediaBrowseViewModel = hiltViewModel(),
) {
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    val results = viewModel.results.collectAsLazyPagingItems()
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = rememberHeaderScrollBehavior()
    val locale = currentLocale()

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            BrowseTopBar(
                title = stringResource(
                    if (filters.type == MediaType.Movie) R.string.browse_all_movies else R.string.browse_all_tv,
                ),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                filterCount = filters.activeCount,
                onOpenFilters = { sheetOpen = true },
                search = filters.query,
                onSearchChange = viewModel::setQuery,
                searchHint = stringResource(
                    if (filters.type == MediaType.Movie) R.string.browse_search_movies else R.string.browse_search_tv,
                ),
            )
        },
    ) { padding ->
        // No chip row above the results: the filter button's badge counts what's set, and the
        // sheet changes or resets it.
        Refreshable(results) {
            MediaGrid(results, padding, onOpenTitle) {}
        }
    }

    if (sheetOpen) {
        FilterSheet(
            title = stringResource(R.string.browse_filters),
            onDismiss = { sheetOpen = false },
            onReset = viewModel::clearFilters,
            resultsLabel = stringResource(R.string.browse_show_results),
        ) {
            MediaFilterSections(filters, genres, viewModel, locale)
            val services by viewModel.services.collectAsStateWithLifecycle()
            val keywordQuery by viewModel.keywordQuery.collectAsStateWithLifecycle()
            val suggestions by viewModel.keywordSuggestions.collectAsStateWithLifecycle()
            AdvancedFilters(
                count = filters.advancedCount,
                summary = stringResource(R.string.filter_advanced_tmdb),
            ) {
                if (filters.query.isNotBlank()) {
                    Text(
                        stringResource(R.string.filter_advanced_search_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                MediaAdvancedSections(
                    filters = filters,
                    state = TmdbAdvancedState(services, keywordQuery, suggestions, viewModel.currentYear),
                    actions = viewModel,
                )
            }
        }
    }
}

@Composable
private fun MediaFilterSections(
    filters: DiscoverFilters,
    genres: List<TmdbGenre>,
    vm: MediaBrowseViewModel,
    locale: Locale,
) {
    FilterSection(stringResource(R.string.filter_type)) {
        ChoiceChip(stringResource(R.string.movies_type_movies), filters.type == MediaType.Movie, {
            vm.setType(MediaType.Movie)
        })
        ChoiceChip(stringResource(R.string.movies_type_tv), filters.type == MediaType.Tv, { vm.setType(MediaType.Tv) })
    }
    FilterSection(stringResource(R.string.filter_sort)) {
        DiscoverSort.entries.filter { filters.type == MediaType.Movie || !it.movieOnly }.forEach { sort ->
            ChoiceChip(stringResource(sort.label()), filters.sort == sort, { vm.setSort(sort) })
        }
    }
    if (genres.isNotEmpty()) {
        FilterSection(stringResource(R.string.filter_genres_tristate)) {
            genres.forEach { genre ->
                val state = when (genre.id) {
                    in filters.genreIds -> TriState.Included
                    in filters.excludedGenreIds -> TriState.Excluded
                    else -> TriState.Off
                }
                TriStateChip(genre.name, state, { vm.toggleGenre(genre.id) })
            }
        }
        if (filters.genreIds.size > 1) MatchToggle(filters.anyGenre, vm::setAnyGenre)
    }
    FilterSection(stringResource(R.string.filter_year)) {
        ChoiceChip(stringResource(R.string.filter_any), filters.year == null, { vm.setYear(null) })
        for (year in vm.currentYear + 1 downTo vm.currentYear + 2 - YEARS_SHOWN) {
            ChoiceChip(year.toString(), filters.year == year, { vm.setYear(year) })
        }
    }
    FilterSection(stringResource(R.string.filter_min_rating)) {
        ChoiceChip(stringResource(R.string.filter_any), filters.minRating == null, { vm.setMinRating(null) })
        MIN_RATINGS.forEach { rating ->
            ChoiceChip(
                stringResource(R.string.filter_rating_at_least, rating),
                filters.minRating == rating,
                { vm.setMinRating(rating) },
            )
        }
    }
    FilterSection(stringResource(R.string.filter_language)) {
        ChoiceChip(stringResource(R.string.filter_any), filters.language == null, { vm.setLanguage(null) })
        LANGUAGES.forEach { code ->
            ChoiceChip(languageName(code, locale), filters.language == code, { vm.setLanguage(code) })
        }
    }
    FilterSection(stringResource(R.string.filter_country)) {
        ChoiceChip(stringResource(R.string.filter_any), filters.country == null, { vm.setCountry(null) })
        COUNTRIES.forEach { code ->
            ChoiceChip(countryName(code, locale), filters.country == code, { vm.setCountry(code) })
        }
    }
}

@StringRes
internal fun DiscoverSort.label(): Int = when (this) {
    DiscoverSort.Popular -> R.string.sort_popular
    DiscoverSort.TopRated -> R.string.sort_top_rated
    DiscoverSort.Newest -> R.string.sort_newest
    DiscoverSort.Oldest -> R.string.sort_oldest
    DiscoverSort.MostVoted -> R.string.sort_most_voted
    DiscoverSort.Title -> R.string.sort_title
    DiscoverSort.Revenue -> R.string.sort_revenue
}

private fun languageName(code: String, locale: Locale): String =
    Locale.forLanguageTag(code).getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }

private fun countryName(code: String, locale: Locale): String =
    Locale.Builder().setRegion(code).build().getDisplayCountry(locale)
