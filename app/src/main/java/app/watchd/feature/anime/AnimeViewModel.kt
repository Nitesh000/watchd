package app.watchd.feature.anime

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.common.AnimeSeason
import app.watchd.core.data.anime.AnimeQuery
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.anime.AnimeShelf
import app.watchd.core.data.anime.TrendWindow
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.database.AnimeMappingDao
import app.watchd.core.model.AiringEntry
import app.watchd.core.model.AnimeItem
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One rail's content. */
data class Rail<T>(val items: List<T> = emptyList(), val loading: Boolean = true, val failed: Boolean = false)

data class AnimeHomeState(
    val season: AnimeSeason,
    val shelves: Map<AnimeShelf, Rail<AnimeItem>> = AnimeShelf.entries.associateWith { Rail() },
    val topWindow: TrendWindow = TrendWindow.Week,
    val top: Rail<AnimeItem> = Rail(),
    val airingNext: Rail<AiringEntry> = Rail(),
    val recommended: Rail<AnimeItem> = Rail(loading = false),
) {
    val allFailed: Boolean get() = shelves.values.all { it.failed } && top.failed
}

/**
 * The Anime tab: a hero, a Top rail (today, week or month), airing next, picks based on what the
 * user watched, and ready-made shelves that open the browse screen.
 */
@HiltViewModel
class AnimeViewModel @Inject constructor(
    private val repository: AnimeRepository,
    private val settings: SettingsRepository,
    private val history: HistoryRepository,
    private val mappings: AnimeMappingDao,
    private val clock: Clock,
) : ViewModel() {
    private val currentSeason = AnimeSeason.of(LocalDate.now(clock))
    private val _state = MutableStateFlow(AnimeHomeState(season = currentSeason))
    val state: StateFlow<AnimeHomeState> = _state.asStateFlow()
    val showManga: StateFlow<Boolean> = settings.settings.map { it.showManga }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)
    private var topJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        _state.update { AnimeHomeState(season = currentSeason, topWindow = it.topWindow) }
        AnimeShelf.entries.forEach(::loadShelf)
        loadTop(_state.value.topWindow)
        loadAiringNext()
        loadRecommended()
    }

    fun setTopWindow(window: TrendWindow) {
        if (window == _state.value.topWindow && !_state.value.top.failed) return
        _state.update { it.copy(topWindow = window, top = Rail()) }
        loadTop(window)
    }

    /** The browse screen's starting filters for a shelf. */
    fun queryFor(shelf: AnimeShelf): AnimeQuery = shelf.query(currentSeason)

    private suspend fun includeAdult() = !settings.settings.first().hideAdult

    private fun loadShelf(shelf: AnimeShelf) = viewModelScope.launch {
        val result = attempt {
            repository.browse(shelf.query(currentSeason).copy(includeAdult = includeAdult()), page = 1, RAIL_SIZE).items
        }
        _state.update { s ->
            s.copy(shelves = s.shelves + (shelf to Rail(result.orEmpty(), loading = false, failed = result == null)))
        }
    }

    private fun loadTop(window: TrendWindow) {
        topJob?.cancel()
        topJob = viewModelScope.launch {
            val result = attempt { repository.topTrending(window, clock.instant(), includeAdult()) }
            _state.update {
                it.copy(top = Rail(result.orEmpty().take(TOP_SIZE), loading = false, failed = result == null))
            }
        }
    }

    private fun loadAiringNext() = viewModelScope.launch {
        val now = clock.instant()
        val result = attempt {
            repository.airing(now, now.plus(Duration.ofHours(AIRING_HOURS)), includeAdult(), maxPages = 1)
                .sortedByDescending { it.popularity }
                .take(RAIL_SIZE)
                .sortedBy { it.airingAt }
        }
        _state.update { it.copy(airingNext = Rail(result.orEmpty(), loading = false, failed = result == null)) }
    }

    /** Seeds are the anime shows the user watched most recently on Trakt, mapped to AniList. */
    private fun loadRecommended() = viewModelScope.launch {
        val watchedShows = history.history.first()
            .filter { it.type == "episode" }
            .mapNotNull { it.tmdbId }
            .distinct()
        if (watchedShows.isEmpty()) return@launch
        val byShow = mappings.allByTmdbTv(watchedShows).groupBy { it.tmdbTvId }
        val watched = byShow.values.flatten().map { it.anilistId }.toSet()
        // The first AniList entry of each watched show, most recent show first.
        val seeds = watchedShows.mapNotNull { id -> byShow[id]?.minByOrNull { it.season ?: 0 }?.anilistId }
        if (seeds.isEmpty()) return@launch
        _state.update { it.copy(recommended = Rail(loading = true)) }
        val result = attempt { repository.recommendedFor(seeds, watched, includeAdult()) }
        _state.update { it.copy(recommended = Rail(result.orEmpty(), loading = false, failed = result == null)) }
    }

    /** A failed rail shows nothing rather than an error; the rest of the page still works. */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private companion object {
        const val RAIL_SIZE = 15
        const val TOP_SIZE = 10
        const val AIRING_HOURS = 24L
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
