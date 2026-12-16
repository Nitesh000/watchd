package app.watchd.feature.anime

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.common.AnimeSeason
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.model.AnimeItem
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AnimeUiState(
    val season: AnimeSeason,
    val isCurrentSeason: Boolean,
    val loading: Boolean = true,
    val items: List<AnimeItem> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class AnimeViewModel @Inject constructor(
    private val repository: AnimeRepository,
    private val settings: SettingsRepository,
    clock: Clock,
) : ViewModel() {
    private val currentSeason = AnimeSeason.of(LocalDate.now(clock))
    private val _state = MutableStateFlow(AnimeUiState(season = currentSeason, isCurrentSeason = true))
    val state: StateFlow<AnimeUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        load(currentSeason)
    }

    fun previousSeason() = load(_state.value.season.previous())
    fun nextSeason() = load(_state.value.season.next())
    fun retry() = load(_state.value.season)

    private fun load(season: AnimeSeason) {
        loadJob?.cancel()
        _state.update {
            it.copy(season = season, isCurrentSeason = season == currentSeason, loading = true, error = null)
        }
        loadJob = viewModelScope.launch {
            try {
                val hideAdult = settings.settings.first().hideAdult
                val items = repository.seasonal(season, includeAdult = !hideAdult)
                _state.update { it.copy(loading = false, items = items) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }
}
