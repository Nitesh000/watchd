package app.watchd.feature.movies

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import app.watchd.core.data.media.DiscoverFilters
import app.watchd.core.data.media.DiscoverSort
import app.watchd.core.data.media.MediaRepository
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbGenre
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowseUiState(
    val configured: Boolean = true,
    val filters: DiscoverFilters = DiscoverFilters(),
    val genres: List<TmdbGenre> = emptyList(),
    val trending: List<MediaItem> = emptyList(),
    val trendingLoading: Boolean = true,
)

@HiltViewModel
class MoviesTvViewModel @Inject constructor(
    private val repository: MediaRepository,
    settings: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(BrowseUiState(configured = repository.isConfigured))
    val state: StateFlow<BrowseUiState> = _state.asStateFlow()

    private val hideAdult = settings.settings.map { it.hideAdult }.distinctUntilChanged()

    val results: Flow<PagingData<MediaItem>> = combine(
        _state.map { it.filters }.distinctUntilChanged(),
        hideAdult,
    ) { filters, hide -> filters.copy(includeAdult = !hide) }
        .distinctUntilChanged()
        .flatMapLatest { repository.discover(it) }
        .cachedIn(viewModelScope)

    init {
        if (repository.isConfigured) loadTypeData(MediaType.Movie)
    }

    fun setType(type: MediaType) {
        if (type == _state.value.filters.type) return
        // Genre ids differ between movies and TV, so genre filters reset with the type.
        _state.update { it.copy(filters = it.filters.copy(type = type, genreIds = emptySet())) }
        loadTypeData(type)
    }

    fun setSort(sort: DiscoverSort) = updateFilters { it.copy(sort = sort) }
    fun toggleGenre(id: Int) = updateFilters {
        it.copy(genreIds = if (id in it.genreIds) it.genreIds - id else it.genreIds + id)
    }
    fun setLanguage(code: String?) = updateFilters { it.copy(language = code) }
    fun setCountry(code: String?) = updateFilters { it.copy(country = code) }
    fun clearFilters() = updateFilters { DiscoverFilters(type = it.type) }

    fun retryTrending() = loadTypeData(_state.value.filters.type)

    private fun updateFilters(block: (DiscoverFilters) -> DiscoverFilters) {
        _state.update { it.copy(filters = block(it.filters)) }
    }

    private fun loadTypeData(type: MediaType) {
        _state.update { it.copy(trendingLoading = true) }
        viewModelScope.launch {
            val genres = runCatching { repository.genres(type) }.getOrDefault(emptyList())
            val trending = runCatching { repository.trending(type) }.getOrDefault(emptyList())
            _state.update { s ->
                if (s.filters.type != type) s else s.copy(genres = genres, trending = trending, trendingLoading = false)
            }
        }
    }
}
