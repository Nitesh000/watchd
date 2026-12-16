package app.watchd.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.media.MediaRepository
import app.watchd.core.data.settings.RecentSearchesStore
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.model.MediaItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface SearchResults {
    data object Idle : SearchResults
    data object Loading : SearchResults
    data class Error(val message: String?) : SearchResults
    data class Success(val query: String, val items: List<MediaItem>) : SearchResults
}

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val media: MediaRepository,
    private val recentStore: RecentSearchesStore,
    private val settings: SettingsRepository,
) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<SearchResults>(SearchResults.Idle)
    val results: StateFlow<SearchResults> = _results.asStateFlow()

    val recent: StateFlow<List<String>> = recentStore.recent
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val configured: Boolean get() = media.isConfigured

    init {
        viewModelScope.launch {
            _query.map { it.trim() }.debounce(DEBOUNCE_MS).distinctUntilChanged().collect { search(it) }
        }
    }

    fun onQueryChange(value: String) = _query.update { value }

    /** Explicit submit (keyboard action, voice, or tapping a recent search): search now and remember it. */
    fun submit(value: String = _query.value) {
        _query.value = value
        viewModelScope.launch {
            recentStore.add(value)
            search(value.trim())
        }
    }

    fun removeRecent(value: String) = viewModelScope.launch { recentStore.remove(value) }
    fun clearRecent() = viewModelScope.launch { recentStore.clear() }

    private suspend fun search(q: String) {
        if (q.length < MIN_QUERY || !media.isConfigured) {
            _results.value = SearchResults.Idle
            return
        }
        val current = _results.value
        if (current is SearchResults.Success && current.query == q) return
        _results.value = SearchResults.Loading
        _results.value = try {
            val hideAdult = settings.settings.first().hideAdult
            SearchResults.Success(q, media.search(q, includeAdult = !hideAdult))
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            SearchResults.Error(e.message)
        }
    }

    private companion object {
        const val DEBOUNCE_MS = 350L
        const val MIN_QUERY = 2
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
