package app.watchd.feature.movies

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import androidx.paging.PagingData
import androidx.paging.cachedIn
import app.watchd.core.data.media.DiscoverFilters
import app.watchd.core.data.media.DiscoverSort
import app.watchd.core.data.media.MediaRepository
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbGenre
import app.watchd.navigation.MediaBrowseRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
@HiltViewModel
class MediaBrowseViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: MediaRepository,
    settings: SettingsRepository,
    clock: Clock,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<MediaBrowseRoute>()
    val currentYear: Int = LocalDate.now(clock).year

    private val _filters = MutableStateFlow(
        DiscoverFilters(type = MediaType.valueOf(route.type), genreIds = setOfNotNull(route.genreId)),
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

    init {
        loadGenres(_filters.value.type)
    }

    fun setType(type: MediaType) {
        if (type == _filters.value.type) return
        // Genre ids differ between movies and TV, so genre filters reset with the type.
        _filters.update { it.copy(type = type, genreIds = emptySet(), excludedGenreIds = emptySet()) }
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
    fun setYear(year: Int?) = _filters.update { it.copy(year = year) }
    fun setMinRating(rating: Int?) = _filters.update { it.copy(minRating = rating) }
    fun clearFilters() = _filters.update { it.cleared() }

    private fun loadGenres(type: MediaType) {
        viewModelScope.launch {
            _genres.value = runCatching { repository.genres(type) }.getOrDefault(emptyList())
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 350L
    }
}
