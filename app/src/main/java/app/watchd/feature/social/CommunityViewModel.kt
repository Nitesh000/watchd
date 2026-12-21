package app.watchd.feature.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.social.SocialRepository
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val SEARCH_DEBOUNCE_MS = 350L

data class CommunityUiState(
    val me: List<SocialUser> = emptyList(),
    val query: String = "",
    /** Null while a search runs (or before one). */
    val results: List<SocialUser>? = null,
    val searching: Boolean = false,
    val source: SocialSource = SocialSource.AniList,
    val traktFollowing: List<SocialUser>? = null,
    val traktFollowers: List<SocialUser>? = null,
    val posting: Boolean = false,
)

/** The Community page: find people, the AniList feed of people you follow, and your Trakt circle. */
@HiltViewModel
@OptIn(FlowPreview::class)
class CommunityViewModel @Inject constructor(private val social: SocialRepository) : ViewModel() {
    val traktSignedIn: Boolean = social.traktSignedIn
    val aniListSignedIn: Boolean = social.aniListSignedIn()

    private val _state = MutableStateFlow(
        CommunityUiState(source = if (aniListSignedIn || !traktSignedIn) SocialSource.AniList else SocialSource.Trakt),
    )
    val state: StateFlow<CommunityUiState> = _state.asStateFlow()

    private val pager = FeedPager(viewModelScope, social) { page -> social.activities(page) }
    val feed = pager.feed

    private val _events = MutableStateFlow<CommunityEvent?>(null)
    val events: StateFlow<CommunityEvent?> = _events.asStateFlow()

    init {
        viewModelScope.launch { _state.update { it.copy(me = runCatching { social.me() }.getOrDefault(emptyList())) } }
        if (aniListSignedIn) pager.loadMore()
        if (traktSignedIn) loadTrakt()
        viewModelScope.launch {
            _state.map { it.query.trim() }.distinctUntilChanged().debounce(SEARCH_DEBOUNCE_MS).collect(::search)
        }
    }

    fun setQuery(query: String) = _state.update { it.copy(query = query) }

    fun setSource(source: SocialSource) = _state.update { it.copy(source = source) }

    fun loadMore() = pager.loadMore()

    fun refreshFeed() = pager.refresh()

    fun toggleLike(id: Long) = pager.toggleLike(id)

    fun post(text: String) {
        if (text.isBlank()) return
        _state.update { it.copy(posting = true) }
        viewModelScope.launch {
            val ok = runCatching { social.postStatus(text) }.isSuccess
            _state.update { it.copy(posting = false) }
            _events.value = if (ok) CommunityEvent.Posted else CommunityEvent.Failed
            if (ok) pager.refresh()
        }
    }

    fun consumeEvent() {
        _events.value = null
    }

    fun loadTrakt() {
        viewModelScope.launch {
            val me = SocialUser(SocialSource.Trakt, "me", "", null)
            val following = runCatching { social.following(me) }.getOrDefault(emptyList())
            val followers = runCatching { social.followers(me) }.getOrDefault(emptyList())
            _state.update { it.copy(traktFollowing = following, traktFollowers = followers) }
        }
    }

    private suspend fun search(query: String) {
        if (query.length < 2) {
            _state.update { it.copy(results = null, searching = false) }
            return
        }
        _state.update { it.copy(searching = true) }
        val found = runCatching { social.search(query) }.getOrDefault(emptyList())
        _state.update { if (it.query.trim() == query) it.copy(results = found, searching = false) else it }
    }
}

enum class CommunityEvent { Posted, Failed }
