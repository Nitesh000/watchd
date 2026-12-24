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
import java.time.temporal.ChronoUnit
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
    /** True while the selected day's week is still loading. */
    val loading: Boolean = true,
    val error: String? = null,
)

/**
 * Two weeks of airing episodes, from the start of the user's today. Each week loads the first
 * time one of its days is picked, so opening the screen costs one week of AniList requests.
 */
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

    /** Weeks (0 = this one, 1 = next) already loaded, and those loading now. */
    private val loaded = mutableSetOf<Int>()
    private val inFlight = mutableSetOf<Int>()

    init {
        ensureWeek(0)
    }

    fun select(day: LocalDate) {
        _state.update { it.copy(selected = day) }
        ensureWeek(weekOf(day))
        refreshLoading()
    }

    /** Pull to refresh: load the selected day's week again. */
    fun refresh() {
        val week = weekOf(_state.value.selected)
        if (week in inFlight) return
        loaded -= week
        ensureWeek(week)
    }

    /** Try the selected day's week again after an error. */
    fun retry() = ensureWeek(weekOf(_state.value.selected))

    private fun weekOf(day: LocalDate): Int = (ChronoUnit.DAYS.between(today, day) / WEEK).toInt()

    private fun refreshLoading() = _state.update { it.copy(loading = weekOf(it.selected) in inFlight) }

    @Suppress("TooGenericExceptionCaught")
    private fun ensureWeek(week: Int) {
        if (week in loaded || !inFlight.add(week)) return
        _state.update { it.copy(error = null) }
        refreshLoading()
        viewModelScope.launch {
            try {
                val start = today.plusDays(week * WEEK)
                val from = start.atStartOfDay(zone).toInstant()
                val to = start.plusDays(WEEK).atStartOfDay(zone).toInstant()
                val entries = repository.airing(from, to, !settings.settings.first().hideAdult, maxPages = MAX_PAGES)
                loaded += week
                _state.update { s ->
                    s.copy(byDay = s.byDay + entries.groupBy { it.airingAt.atZone(zone).toLocalDate() })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message) }
            } finally {
                inFlight -= week
                refreshLoading()
            }
        }
    }

    private companion object {
        const val DAYS = 14L
        const val WEEK = 7L
        const val MAX_PAGES = 8
    }
}
