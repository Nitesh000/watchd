package app.watchd.feature.movies

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.media.MediaRepository
import app.watchd.core.model.MediaItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface MoviesTvUiState {
    data object NotConfigured : MoviesTvUiState
    data object Loading : MoviesTvUiState
    data class Error(val message: String?) : MoviesTvUiState
    data class Success(val trending: List<MediaItem>) : MoviesTvUiState
}

@HiltViewModel
class MoviesTvViewModel @Inject constructor(
    private val repository: MediaRepository,
) : ViewModel() {
    private val _state = MutableStateFlow<MoviesTvUiState>(MoviesTvUiState.Loading)
    val state: StateFlow<MoviesTvUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        if (!repository.isConfigured) {
            _state.value = MoviesTvUiState.NotConfigured
            return
        }
        _state.value = MoviesTvUiState.Loading
        viewModelScope.launch {
            _state.value = try {
                MoviesTvUiState.Success(repository.trending())
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                MoviesTvUiState.Error(e.message)
            }
        }
    }
}
