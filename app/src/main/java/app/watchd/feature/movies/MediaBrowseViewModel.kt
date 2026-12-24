package app.watchd.feature.movies

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import androidx.paging.PagingData
import androidx.paging.cachedIn
import app.watchd.core.data.media.DiscoverFilters
import app.watchd.core.data.media.DiscoverSort
import app.watchd.core.data.media.Keyword
import app.watchd.core.data.media.MediaRepository
import app.watchd.core.data.media.Monetization
import app.watchd.core.data.media.StreamingService
import app.watchd.core.data.media.TvKind
import app.watchd.core.data.media.TvStatus
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbGenre
import app.watchd.navigation.MediaBrowseRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The movie and TV browse screen: every TMDB discover filter, applied as it changes. */
@Suppress("TooManyFunctions")
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class MediaBrowseViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: MediaRepository,
    settings: SettingsRepository,
    clock: Clock,
) : ViewModel(), TmdbFilterActions {
    private val route = savedStateHandle.toRoute<MediaBrowseRoute>()
    val currentYear: Int = LocalDate.now(clock).year

    private val _filters = MutableStateFlow(
        DiscoverFilters(
            type = MediaType.valueOf(route.type),
            genreIds = setOfNotNull(route.genreId),
            query = route.query.orEmpty(),
            region = Locale.getDefault().country.takeIf { it.length == 2 } ?: "US",
        ),
    )
    val filters: StateFlow<DiscoverFilters> = _filters.asStateFlow()

    private val _genres = MutableStateFlow<List<TmdbGenre>>(emptyList())
    val genres: StateFlow<List<TmdbGenre>> = _genres.asStateFlow()

    val results: Flow<PagingData<MediaItem>> = combine(
        // Typing shouldn't fire a request per letter; filter taps apply at once.
        _filters.debounce { if (it.query.isNotBlank()) SEARCH_DEBOUNCE_MS else 0L },
        settings.settings.map { it.hideAdult }.distinctUntilChanged(),
    ) { filters, hide -> filters.copy(includeAdult = !hide) }
        .distinctUntilChanged()
        .flatMapLatest { repository.discover(it) }
        .cachedIn(viewModelScope)

    private val _services = MutableStateFlow<List<StreamingService>>(emptyList())

    /** Streaming services in the user's region, most-watched first. */
    val services: StateFlow<List<StreamingService>> = _services.asStateFlow()

    private val _keywordQuery = MutableStateFlow("")
    val keywordQuery: StateFlow<String> = _keywordQuery.asStateFlow()

    /** TMDB keyword suggestions for what's typed in the keyword box. */
    val keywordSuggestions: StateFlow<List<Keyword>> = _keywordQuery
        .debounce(SEARCH_DEBOUNCE_MS)
        .map { it.trim() }
        .distinctUntilChanged()
        .mapLatest { q ->
            if (q.length <
                2
            ) {
                emptyList()
            } else {
                runCatching { repository.keywords(q) }.getOrDefault(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    init {
        loadGenres(_filters.value.type)
    }

    fun setType(type: MediaType) {
        if (type == _filters.value.type) return
        // Genre ids differ between movies and TV, so genre filters reset with the type.
        _filters.update {
            it.copy(
                type = type,
                genreIds = emptySet(),
                excludedGenreIds = emptySet(),
                sort = it.sort.takeUnless { sort -> sort.movieOnly && type == MediaType.Tv } ?: DiscoverSort.Popular,
                tvStatus = emptySet(),
                tvKinds = emptySet(),
            )
        }
        loadGenres(type)
    }

    fun setSort(sort: DiscoverSort) = _filters.update { it.copy(sort = sort) }

    /** Off, then included, then excluded, then off again. */
    fun toggleGenre(id: Int) = _filters.update {
        when (id) {
            in it.genreIds -> it.copy(genreIds = it.genreIds - id, excludedGenreIds = it.excludedGenreIds + id)
            in it.excludedGenreIds -> it.copy(excludedGenreIds = it.excludedGenreIds - id)
            else -> it.copy(genreIds = it.genreIds + id)
        }
    }

    fun removeGenre(id: Int) = _filters.update {
        it.copy(genreIds = it.genreIds - id, excludedGenreIds = it.excludedGenreIds - id)
    }

    fun setQuery(value: String) = _filters.update { it.copy(query = value) }
    fun setLanguage(code: String?) = _filters.update { it.copy(language = code) }
    fun setCountry(code: String?) = _filters.update { it.copy(country = code) }
    fun setYear(year: Int?) = _filters.update { it.copy(year = year, yearFrom = null, yearTo = null) }

    override fun setKeywordQuery(value: String) {
        _keywordQuery.value = value
    }

    /** A suggestion tapped: include it and clear the box for the next one. */
    override fun addKeyword(keyword: Keyword) {
        _filters.update { it.copy(keywords = it.keywords + keyword, excludedKeywords = it.excludedKeywords - keyword) }
        _keywordQuery.value = ""
    }

    /** Included, then excluded, then dropped. */
    override fun cycleKeyword(keyword: Keyword) = _filters.update {
        when (keyword) {
            in it.keywords -> it.copy(
                keywords = it.keywords - keyword,
                excludedKeywords = it.excludedKeywords + keyword,
            )
            else -> it.copy(excludedKeywords = it.excludedKeywords - keyword)
        }
    }

    override fun setAnyKeyword(any: Boolean) = _filters.update { it.copy(anyKeyword = any) }
    fun setAnyGenre(any: Boolean) = _filters.update { it.copy(anyGenre = any) }

    override fun setRuntime(min: Int?, max: Int?) = _filters.update { it.copy(runtimeMin = min, runtimeMax = max) }
    override fun setMinVotes(votes: Int?) = _filters.update { it.copy(minVotes = votes) }

    /** A window replaces the single year. */
    override fun setYears(from: Int?, to: Int?) = _filters.update {
        it.copy(yearFrom = from, yearTo = to, year = it.year.takeIf { from == null && to == null })
    }

    /** Off, then included, then excluded, then off again. */
    override fun toggleService(id: Int) = _filters.update {
        when (id) {
            in it.providers -> it.copy(providers = it.providers - id, excludedProviders = it.excludedProviders + id)
            in it.excludedProviders -> it.copy(excludedProviders = it.excludedProviders - id)
            else -> it.copy(providers = it.providers + id)
        }
    }

    override fun toggleMonetization(value: Monetization) = _filters.update {
        it.copy(monetization = it.monetization.toggle(value))
    }
    override fun toggleTvStatus(value: TvStatus) = _filters.update { it.copy(tvStatus = it.tvStatus.toggle(value)) }
    override fun toggleTvKind(value: TvKind) = _filters.update { it.copy(tvKinds = it.tvKinds.toggle(value)) }

    private fun <T> Set<T>.toggle(value: T): Set<T> = if (value in this) this - value else this + value
    fun setMinRating(rating: Int?) = _filters.update { it.copy(minRating = rating) }
    fun clearFilters() = _filters.update { it.cleared() }

    private fun loadGenres(type: MediaType) {
        viewModelScope.launch {
            _genres.value = runCatching { repository.genres(type) }.getOrDefault(emptyList())
        }
        viewModelScope.launch {
            _services.value = runCatching {
                repository.streamingServices(type, _filters.value.region)
            }.getOrDefault(emptyList())
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 350L
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
