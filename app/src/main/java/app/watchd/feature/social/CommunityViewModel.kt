package app.watchd.feature.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.social.SocialRepository
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.data.social.StorySeen
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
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

/** Stories are what people did in the last day. */
private val STORY_WINDOW: Duration = Duration.ofHours(24)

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
class CommunityViewModel @Inject constructor(
    private val social: SocialRepository,
    private val storySeen: StorySeen,
    private val clock: Clock,
) : ViewModel() {
    val traktSignedIn: Boolean = social.traktSignedIn
    val aniListSignedIn: Boolean = social.aniListSignedIn()

    private val _state = MutableStateFlow(
        CommunityUiState(source = if (aniListSignedIn || !traktSignedIn) SocialSource.AniList else SocialSource.Trakt),
    )
    val state: StateFlow<CommunityUiState> = _state.asStateFlow()

    private val pager = FeedPager(viewModelScope, social) { page -> social.activities(page) }
    val feed = pager.feed

    /** Stories from the last day, null while loading. */
    private val _stories = MutableStateFlow<List<StoryGroup>?>(null)
    val stories: StateFlow<List<StoryGroup>?> = _stories.asStateFlow()
    val seenStories: StateFlow<Set<Long>> = storySeen.seen

    private val _events = MutableStateFlow<CommunityEvent?>(null)
    val events: StateFlow<CommunityEvent?> = _events.asStateFlow()

    init {
        viewModelScope.launch { _state.update { it.copy(me = runCatching { social.me() }.getOrDefault(emptyList())) } }
        if (aniListSignedIn) {
            pager.loadMore()
            loadStories()
        }
        if (traktSignedIn) loadTrakt()
        viewModelScope.launch {
            _state.map { it.query.trim() }.distinctUntilChanged().debounce(SEARCH_DEBOUNCE_MS).collect(::search)
        }
    }

    fun setQuery(query: String) = _state.update { it.copy(query = query) }

    fun setSource(source: SocialSource) = _state.update { it.copy(source = source) }

    fun loadMore() = pager.loadMore()

    /** Pull to refresh: the feed, stories and your Trakt circle. */
    fun refresh() {
        if (aniListSignedIn) {
            refreshFeed()
            loadStories()
        }
        if (traktSignedIn) loadTrakt()
    }

    fun refreshFeed() {
        pager.refresh()
        loadStories()
    }

    fun loadStories() {
        viewModelScope.launch {
            val since = clock.instant().minus(STORY_WINDOW)
            val activities = runCatching { social.stories(since) }.getOrDefault(emptyList())
            _stories.value = groupStories(activities, storySeen.seen.value)
        }
    }

    fun markStorySeen(id: Long) = storySeen.mark(id)

    /** Likes or unlikes a story slide, keeping the same activity in the feed in step. */
    fun toggleStoryLike(id: Long) {
        val before = _stories.value?.flatMap { it.slides }?.firstOrNull { it.id == id } ?: return
        setStoryLike(id, before.likes + if (before.liked) -1 else 1, !before.liked)
        viewModelScope.launch {
            val (count, liked) = runCatching { social.toggleLike(id, reply = false) }
                .getOrDefault(before.likes to before.liked)
            setStoryLike(id, count, liked)
        }
    }

    private fun setStoryLike(id: Long, count: Int, liked: Boolean) {
        _stories.update { groups ->
            groups?.map { group ->
                group.copy(slides = group.slides.map { if (it.id == id) it.copy(likes = count, liked = liked) else it })
            }
        }
        pager.setLike(id, count, liked)
    }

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
