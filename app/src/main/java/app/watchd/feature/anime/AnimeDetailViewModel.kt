package app.watchd.feature.anime

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.animemap.AnimeMapping
import app.watchd.core.data.animemap.AnimeMappingRepository
import app.watchd.core.model.AnimeDetails
import app.watchd.navigation.AnimeDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AnimeDetailUiState(
    val route: AnimeDetailRoute,
    val details: AnimeDetails? = null,
    val loading: Boolean = true,
    val error: String? = null,
    /** Null while the mapping is loading, or when there is none. */
    val mapping: AnimeMapping? = null,
    val mappingChecked: Boolean = false,
    val showSpoilerTags: Boolean = false,
)

@HiltViewModel
class AnimeDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AnimeRepository,
    private val mappings: AnimeMappingRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<AnimeDetailRoute>()
    private val _state = MutableStateFlow(AnimeDetailUiState(route))
    val state: StateFlow<AnimeDetailUiState> = _state.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            val mapping = runCatching { mappings.mappingFor(route.aniListId) }.getOrNull()
                ?.takeIf { it.tmdbTvId != null || it.tmdbMovieId != null }
            _state.update { it.copy(mapping = mapping, mappingChecked = true) }
        }
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val details = repository.details(route.aniListId)
                _state.update { it.copy(details = details, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun toggleSpoilerTags() = _state.update { it.copy(showSpoilerTags = !it.showSpoilerTags) }
}
