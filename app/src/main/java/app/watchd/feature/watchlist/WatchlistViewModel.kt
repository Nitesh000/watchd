package app.watchd.feature.watchlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.data.watchlist.WatchKind
import app.watchd.core.data.watchlist.WatchlistEntry
import app.watchd.core.data.watchlist.WatchlistRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Which titles the page shows; [kind] null is everything. */
enum class WatchlistFilter(
    val kind: WatchKind?,
) {
    All(null),
    Movies(WatchKind.Movie),
    Shows(WatchKind.Show),
    Anime(WatchKind.Anime),
    Manga(WatchKind.Manga),
}

enum class WatchlistSort { Added, Title, Year }

data class WatchlistUiState(
    /** Null while loading. */
    val entries: List<WatchlistEntry>? = null,
    val filter: WatchlistFilter = WatchlistFilter.All,
    /** Which list: Planning is the watchlist. */
    val status: WatchStatus = WatchStatus.Planning,
    val statusCounts: Map<WatchStatus, Int> = emptyMap(),
    val sort: WatchlistSort = WatchlistSort.Added,
    /** Filters worth offering: All plus every kind on the list. */
    val filters: List<WatchlistFilter> = listOf(WatchlistFilter.All),
    val counts: Map<WatchlistFilter, Int> = emptyMap(),
    val refreshing: Boolean = false,
    val aniListSignedIn: Boolean = false,
    /** Trakt's free watchlist is full, so titles you're watching stay on the phone only. */
    val traktFull: Boolean = false,
)

sealed interface WatchlistEvent {
    data class Removed(val entry: WatchlistEntry) : WatchlistEvent

    data object Failed : WatchlistEvent
}

private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class WatchlistViewModel @Inject constructor(private val repository: WatchlistRepository) : ViewModel() {
    private val options = MutableStateFlow(Options())
    private val events = Channel<WatchlistEvent>(Channel.BUFFERED)
    val eventFlow = events.receiveAsFlow()

    val state: StateFlow<WatchlistUiState> = combine(repository.entries, options, repository.traktFull) {
            everything,
            opts,
            full,
        ->
        val statusCounts = WatchStatus.entries.associateWith { st -> everything.count { it.status == st } }
        val all = everything.filter { it.status == opts.status }
        val counts = WatchlistFilter.entries.associateWith { filter ->
            if (filter.kind == null) all.size else all.count { it.kind == filter.kind }
        }
        val filters = WatchlistFilter.entries.filter { it.kind == null || (counts[it] ?: 0) > 0 }
        val filter = opts.filter.takeIf { it in filters } ?: WatchlistFilter.All
        WatchlistUiState(
            entries = all.filter { filter.kind == null || it.kind == filter.kind }.sortedWith(opts.sort.comparator()),
            filter = filter,
            status = opts.status,
            statusCounts = statusCounts,
            sort = opts.sort,
            filters = filters,
            counts = counts,
            refreshing = opts.refreshing,
            aniListSignedIn = repository.aniListSignedIn,
            traktFull = full,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), WatchlistUiState())

    init {
        refresh()
    }

    fun refresh() {
        if (options.value.refreshing) return
        options.update { it.copy(refreshing = true) }
        viewModelScope.launch {
            runCatching { repository.refreshAniList() }
            options.update { it.copy(refreshing = false) }
        }
    }

    fun setFilter(filter: WatchlistFilter) = options.update { it.copy(filter = filter) }

    fun setSort(sort: WatchlistSort) = options.update { it.copy(sort = sort) }

    fun setStatus(status: WatchStatus) = options.update { it.copy(status = status) }

    fun remove(entry: WatchlistEntry) {
        viewModelScope.launch {
            runCatching { repository.remove(entry) }
                .onSuccess { events.send(WatchlistEvent.Removed(entry)) }
                .onFailure { events.send(WatchlistEvent.Failed) }
        }
    }

    fun undo(entry: WatchlistEntry) {
        viewModelScope.launch {
            runCatching { repository.restore(entry) }.onFailure { events.send(WatchlistEvent.Failed) }
        }
    }

    private data class Options(
        val filter: WatchlistFilter = WatchlistFilter.All,
        val status: WatchStatus = WatchStatus.Planning,
        val sort: WatchlistSort = WatchlistSort.Added,
        val refreshing: Boolean = false,
    )
}

private fun WatchlistSort.comparator(): Comparator<WatchlistEntry> = when (this) {
    WatchlistSort.Added -> compareByDescending { it.addedAt }
    WatchlistSort.Title -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
    WatchlistSort.Year -> compareByDescending<WatchlistEntry> { it.year?.toIntOrNull() ?: 0 }.thenBy { it.title }
}
