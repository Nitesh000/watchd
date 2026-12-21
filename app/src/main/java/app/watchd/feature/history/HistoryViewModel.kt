package app.watchd.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.data.progress.PosterResolver
import app.watchd.core.database.HistoryEntity
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HistoryFilter { All, Movies, Episodes }

/** One play. [item] opens the movie or show. */
data class Play(
    val id: Long,
    val item: MediaItem,
    val season: Int?,
    val episode: Int?,
    val watchedAt: Instant,
    val runtimeMinutes: Int,
)

/** A day of plays, newest day first. */
data class PlayDay(val date: LocalDate, val plays: List<Play>)

data class HistoryUiState(
    val days: List<PlayDay>? = null,
    val filter: HistoryFilter = HistoryFilter.All,
    val total: Int = 0,
)

enum class HistoryEvent { Removed, Failed }

private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val history: HistoryRepository,
    private val posters: PosterResolver,
) : ViewModel() {
    private val filter = MutableStateFlow(HistoryFilter.All)
    private val images = MutableStateFlow<Map<String, String>>(emptyMap())
    private val requested = mutableSetOf<String>()
    private val _events = MutableSharedFlow<HistoryEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<HistoryEvent> = _events.asSharedFlow()

    val state: StateFlow<HistoryUiState> = combine(history.history, filter, images) { rows, f, posters ->
        val kept = rows.filter { row ->
            row.tmdbId != null &&
                when (f) {
                    HistoryFilter.All -> true
                    HistoryFilter.Movies -> row.type == TYPE_MOVIE
                    HistoryFilter.Episodes -> row.type != TYPE_MOVIE
                }
        }
        val zone = ZoneId.systemDefault()
        val days = kept.map { it.toPlay(posters) }
            .groupBy { it.watchedAt.atZone(zone).toLocalDate() }
            .map { (date, plays) -> PlayDay(date, plays) }
        HistoryUiState(days = days, filter = f, total = kept.size)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HistoryUiState())

    fun setFilter(value: HistoryFilter) {
        filter.value = value
    }

    /** Looks up posters for the plays on screen; each title is asked for once. */
    fun loadPosters(plays: List<Play>) {
        val missing = plays.map { it.item }.distinctBy { key(it) }.filter {
            it.posterUrl == null &&
                requested.add(key(it))
        }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            for (item in missing) {
                val path = if (item.type ==
                    MediaType.Movie
                ) {
                    posters.moviePoster(item.tmdbId)
                } else {
                    posters.showPoster(item.tmdbId)
                }
                TmdbApi.poster(path)?.let { url -> images.update { it + (key(item) to url) } }
            }
        }
    }

    fun remove(play: Play) {
        viewModelScope.launch {
            val ok = runCatching { history.removePlay(play.id) }.isSuccess
            _events.tryEmit(if (ok) HistoryEvent.Removed else HistoryEvent.Failed)
        }
    }

    fun refresh() {
        viewModelScope.launch { runCatching { history.sync(full = true) } }
    }
}

private fun key(item: MediaItem) = "${item.type}:${item.tmdbId}"

private fun HistoryEntity.toPlay(images: Map<String, String>): Play {
    val type = if (type == TYPE_MOVIE) MediaType.Movie else MediaType.Tv
    val item = MediaItem(tmdbId ?: 0, type, title, null, null, year?.toString(), null)
    return Play(
        id = id,
        item = item.copy(posterUrl = images[key(item)]),
        season = season,
        episode = episode,
        watchedAt = Instant.ofEpochMilli(watchedAt),
        runtimeMinutes = runtimeMinutes,
    )
}
