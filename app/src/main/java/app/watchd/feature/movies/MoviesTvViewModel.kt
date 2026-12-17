package app.watchd.feature.movies

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.media.MediaRepository
import app.watchd.core.data.media.MediaShelf
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbGenre
import app.watchd.feature.anime.Rail
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MoviesHomeState(
    val configured: Boolean = true,
    val type: MediaType = MediaType.Movie,
    val shelves: Map<MediaShelf, Rail<MediaItem>> = emptyMap(),
    val recommended: Rail<MediaItem> = Rail(loading = false),
    val genres: List<TmdbGenre> = emptyList(),
) {
    fun rail(shelf: MediaShelf): Rail<MediaItem> = shelves[shelf] ?: Rail()
    val allFailed: Boolean get() = shelves.isNotEmpty() && shelves.values.all { it.failed }
}

/**
 * The Movies & TV tab: a hero of this week's trending titles, a Top 10 for today, picks based on
 * the user's history and TMDB's lists (now playing, upcoming, airing today, popular, top rated).
 */
@HiltViewModel
class MoviesTvViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val history: HistoryRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(MoviesHomeState(configured = repository.isConfigured))
    val state: StateFlow<MoviesHomeState> = _state.asStateFlow()
    private val jobs = mutableListOf<Job>()

    init {
        if (repository.isConfigured) load(MediaType.Movie)
    }

    fun setType(type: MediaType) {
        if (type == _state.value.type) return
        load(type)
    }

    fun refresh() = load(_state.value.type)

    private fun load(type: MediaType) {
        jobs.forEach { it.cancel() }
        jobs.clear()
        _state.update { MoviesHomeState(configured = it.configured, type = type) }
        MediaShelf.forType(type).forEach { shelf ->
            jobs += viewModelScope.launch {
                val result = attempt { repository.shelf(type, shelf).items.take(RAIL_SIZE) }
                _state.update { s ->
                    if (s.type != type) {
                        s
                    } else {
                        s.copy(shelves = s.shelves + (shelf to Rail(result.orEmpty(), false, result == null)))
                    }
                }
            }
        }
        jobs += viewModelScope.launch {
            val genres = attempt { repository.genres(type) }.orEmpty()
            _state.update { if (it.type == type) it.copy(genres = genres) else it }
        }
        jobs += viewModelScope.launch { loadRecommended(type) }
    }

    /** Seeds are the titles of this type the user watched most recently on Trakt. */
    private suspend fun loadRecommended(type: MediaType) {
        val historyType = if (type == MediaType.Movie) "movie" else "episode"
        val watched = history.history.first().filter { it.type == historyType }.mapNotNull { it.tmdbId }.distinct()
        if (watched.isEmpty()) return
        _state.update { if (it.type == type) it.copy(recommended = Rail(loading = true)) else it }
        val result = attempt {
            repository.recommendedFor(
                seeds = watched.take(SEEDS).map { type to it },
                exclude = watched.map { type to it }.toSet(),
            )
        }
        _state.update {
            if (it.type == type) it.copy(recommended = Rail(result.orEmpty(), false, result == null)) else it
        }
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
        const val RAIL_SIZE = 20
        const val SEEDS = 6
    }
}
