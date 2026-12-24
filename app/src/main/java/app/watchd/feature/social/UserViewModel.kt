package app.watchd.feature.social

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.progress.PosterResolver
import app.watchd.core.data.social.AniListGroup
import app.watchd.core.data.social.SocialRepository
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.data.social.UserList
import app.watchd.core.data.social.UserProfile
import app.watchd.core.data.social.WatchingNow
import app.watchd.core.model.MediaItem
import app.watchd.navigation.UserRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The sections of an AniList profile. */
enum class UserTab { Activity, Anime, Manga }

data class UserUiState(
    val profile: UserProfile? = null,
    val failed: Boolean = false,
    val error: Throwable? = null,
    val followBusy: Boolean = false,
    val tab: UserTab = UserTab.Activity,
    val anime: List<AniListGroup>? = null,
    val manga: List<AniListGroup>? = null,
    val watching: WatchingNow? = null,
    val history: List<MediaItem>? = null,
    val watchlist: List<MediaItem>? = null,
    val lists: List<UserList>? = null,
    /** Trakt hides a private profile's lists from people it hasn't approved. */
    val hidden: Boolean = false,
)

private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class UserViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val social: SocialRepository,
    posters: PosterResolver,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<UserRoute>()
    val user = SocialUser(SocialSource.valueOf(route.source), route.id, route.name, route.avatarUrl)
    val canFollow: Boolean = when (user.source) {
        SocialSource.Trakt -> social.traktSignedIn
        SocialSource.AniList -> social.aniListSignedIn()
    }
    val canLike: Boolean = social.aniListSignedIn()

    private val _state = MutableStateFlow(UserUiState())
    private val posterCache = MediaPosters(viewModelScope, posters)
    val state: StateFlow<UserUiState> = combine(_state, posterCache.resolved) { state, images ->
        state.copy(
            history = state.history?.withPosters(images),
            watchlist = state.watchlist?.withPosters(images),
            watching = state.watching?.let { it.copy(item = it.item.withPoster(images)) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UserUiState())

    private val pager = FeedPager(viewModelScope, social) { page -> social.activities(page, user.id.toLongOrNull()) }
    val feed = pager.feed

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(failed = false) }
        viewModelScope.launch {
            val result = runCatching { social.profile(user) }
            val profile = result.getOrNull()
            _state.update { it.copy(profile = profile, failed = profile == null, error = result.exceptionOrNull()) }
            if (profile == null) return@launch
            when (user.source) {
                SocialSource.AniList -> pager.loadMore()
                SocialSource.Trakt -> loadTrakt(profile.user)
            }
        }
    }

    private suspend fun loadTrakt(owner: SocialUser) = coroutineScope {
        val watching = async { runCatching { social.watching(owner) }.getOrNull() }
        val history = async { runCatching { social.history(owner) }.getOrNull() }
        val watchlist = async { runCatching { social.watchlist(owner) }.getOrNull() }
        val lists = async { runCatching { social.lists(owner) }.getOrNull() }
        val h = history.await()
        val w = watchlist.await()
        val l = lists.await()
        val now = watching.await()
        _state.update {
            it.copy(
                watching = now,
                history = h.orEmpty(),
                watchlist = w.orEmpty(),
                lists = l.orEmpty(),
                hidden = h == null && w == null && l == null,
            )
        }
        posterCache.load(listOfNotNull(now?.item) + h.orEmpty() + w.orEmpty())
    }

    fun selectTab(tab: UserTab) {
        _state.update { it.copy(tab = tab) }
        val id = user.id.toLongOrNull() ?: return
        val current = _state.value
        val type = when (tab) {
            UserTab.Anime -> LibraryType.Anime.takeIf { current.anime == null }
            UserTab.Manga -> LibraryType.Manga.takeIf { current.manga == null }
            UserTab.Activity -> null
        } ?: return
        viewModelScope.launch {
            val groups = runCatching { social.aniListGroups(id, type) }.getOrDefault(emptyList())
            _state.update { if (type == LibraryType.Anime) it.copy(anime = groups) else it.copy(manga = groups) }
        }
    }

    fun toggleFollow() {
        val profile = _state.value.profile ?: return
        if (_state.value.followBusy) return
        val target = !profile.following
        _state.update { it.copy(followBusy = true, profile = profile.copy(following = target)) }
        viewModelScope.launch {
            val now = runCatching { social.setFollowing(profile.user, target) }.getOrDefault(!target)
            _state.update { state -> state.copy(followBusy = false, profile = state.profile?.copy(following = now)) }
        }
    }

    fun toggleLike(id: Long) = pager.toggleLike(id)

    fun retryFeed() = pager.refresh()

    fun loadMore() = pager.loadMore()

    fun createList(name: String, private: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch {
            runCatching { social.createList(name.trim(), private) }.onSuccess { list ->
                _state.update { it.copy(lists = it.lists.orEmpty() + list) }
            }
        }
    }
}
