package app.watchd.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.anime.AnimeQuery
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.library.LibraryIndexer
import app.watchd.core.data.library.ftsQuery
import app.watchd.core.data.media.MediaRepository
import app.watchd.core.data.settings.RecentSearchesStore
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.database.LibraryDao
import app.watchd.core.database.LibraryEntity
import app.watchd.core.model.AnimeItem
import app.watchd.core.model.MediaItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SearchResults {
    data object Idle : SearchResults
    data object Loading : SearchResults
    data class Error(val message: String?) : SearchResults
    data class Success(
        val query: String,
        val items: List<MediaItem>,
        val anime: List<AnimeItem> = emptyList(),
        val manga: List<AnimeItem> = emptyList(),
    ) : SearchResults
}

/** What the results show: everything, or one kind. */
enum class SearchScope { All, Movies, Tv, Anime, Manga }

/** How results are ordered. Relevance keeps each source's own order. */
enum class SearchSort { Relevance, TopRated, Newest }

data class SearchFilters(val scope: SearchScope = SearchScope.All, val sort: SearchSort = SearchSort.Relevance)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val media: MediaRepository,
    private val anime: AnimeRepository,
    private val recentStore: RecentSearchesStore,
    private val settings: SettingsRepository,
    private val libraryDao: LibraryDao,
    private val indexer: LibraryIndexer,
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<SearchResults>(SearchResults.Idle)
    val results: StateFlow<SearchResults> = _results.asStateFlow()

    val recent: StateFlow<List<String>> = recentStore.recent
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val configured: Boolean get() = media.isConfigured

    val showManga: StateFlow<Boolean> = settings.settings.map { it.showManga && it.animeEnabled }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val _filters = MutableStateFlow(SearchFilters())
    val filters: StateFlow<SearchFilters> = _filters.asStateFlow()

    fun setScope(scope: SearchScope) = _filters.update { it.copy(scope = scope) }
    fun setSort(sort: SearchSort) = _filters.update { it.copy(sort = sort) }

    /** Matches from your own library, from the on-device full-text index; instant and offline. */
    val local: StateFlow<List<LibraryEntity>> = _query
        .debounce(LOCAL_DEBOUNCE_MS)
        .map { ftsQuery(it) }
        .distinctUntilChanged()
        .mapLatest { match ->
            if (match ==
                null
            ) {
                emptyList()
            } else {
                val anime = settings.settings.first().animeEnabled
                runCatching { libraryDao.search(match, LOCAL_RESULTS) }.getOrDefault(emptyList())
                    .filter { anime || it.kind !in ANIME_KINDS }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    init {
        viewModelScope.launch { runCatching { indexer.ensureBuilt() } }
        viewModelScope.launch {
            _query.map { it.trim() }.debounce(DEBOUNCE_MS).distinctUntilChanged().collect { search(it) }
        }
    }

    fun onQueryChange(value: String) = _query.update { value }

    /** Explicit submit (keyboard action, voice, or tapping a recent search): search now and remember it. */
    fun submit(value: String = _query.value) {
        _query.value = value
        viewModelScope.launch {
            if (settings.settings.first().saveSearchHistory) recentStore.add(value)
            search(value.trim())
        }
    }

    fun removeRecent(value: String) = viewModelScope.launch { recentStore.remove(value) }
    fun clearRecent() = viewModelScope.launch { recentStore.clear() }

    private suspend fun search(q: String) {
        if (q.length < MIN_QUERY) {
            _results.value = SearchResults.Idle
            return
        }
        val current = _results.value
        if (current is SearchResults.Success && current.query == q) return
        _results.value = SearchResults.Loading
        val prefs = settings.settings.first()
        val hideAdult = prefs.hideAdult
        _results.value = coroutineScope {
            // TMDB and AniList in parallel; one failing still shows the other's results.
            val titles = async {
                if (media.isConfigured) runCatching { media.search(q, includeAdult = !hideAdult) } else null
            }
            val animeResults = async {
                if (!prefs.animeEnabled) return@async Result.success(emptyList())
                runCatching {
                    anime.browse(
                        AnimeQuery(search = q, includeAdult = !hideAdult),
                        page = 1,
                        perPage = ANIME_RESULTS,
                    ).items
                }
            }
            val mangaResults = async {
                if (!prefs.showManga || !prefs.animeEnabled) return@async null
                runCatching {
                    anime.browse(
                        AnimeQuery(search = q, manga = true, includeAdult = !hideAdult),
                        page = 1,
                        perPage = ANIME_RESULTS,
                    ).items
                }
            }
            val t = titles.await()
            val a = animeResults.await()
            val m = mangaResults.await()
            val failure = listOfNotNull(t?.exceptionOrNull(), a.exceptionOrNull())
            failure.firstOrNull { it is CancellationException }?.let { throw it }
            if (t?.isSuccess != true && a.isFailure) {
                SearchResults.Error(failure.firstOrNull()?.message)
            } else {
                SearchResults.Success(q, t?.getOrNull().orEmpty(), a.getOrNull().orEmpty(), m?.getOrNull().orEmpty())
            }
        }
    }

    private companion object {
        const val DEBOUNCE_MS = 350L
        const val LOCAL_DEBOUNCE_MS = 60L
        const val LOCAL_RESULTS = 20
        const val MIN_QUERY = 2
        const val ANIME_RESULTS = 24
        val ANIME_KINDS = setOf("anime", "manga")
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
