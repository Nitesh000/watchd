package app.watchd.feature.anime

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.model.AiringEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScheduleState(
    val days: List<LocalDate>,
    val selected: LocalDate,
    val byDay: Map<LocalDate, List<AiringEntry>> = emptyMap(),
    val loading: Boolean = true,
    val error: String? = null,
)

/** Seven days of airing episodes, from the start of the user's today. */
@HiltViewModel
class AnimeScheduleViewModel @Inject constructor(
    private val repository: AnimeRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
) : ViewModel() {
    private val zone: ZoneId = clock.zone
    private val today = LocalDate.now(clock)
    private val _state = MutableStateFlow(ScheduleState(days = (0L until DAYS).map(today::plusDays), selected = today))
    val state: StateFlow<ScheduleState> = _state.asStateFlow()

    init {
        load()
    }

    fun select(day: LocalDate) = _state.update { it.copy(selected = day) }

    @Suppress("TooGenericExceptionCaught")
    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val from = today.atStartOfDay(zone).toInstant()
                val to = today.plusDays(DAYS).atStartOfDay(zone).toInstant()
                val entries = repository.airing(from, to, !settings.settings.first().hideAdult, maxPages = MAX_PAGES)
                _state.update { s ->
                    s.copy(byDay = entries.groupBy { it.airingAt.atZone(zone).toLocalDate() }, loading = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    private companion object {
        const val DAYS = 7L
        const val MAX_PAGES = 8
    }
}
