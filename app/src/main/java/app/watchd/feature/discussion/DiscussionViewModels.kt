package app.watchd.feature.discussion

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.core.data.social.Discussions
import app.watchd.core.data.social.ForumComment
import app.watchd.core.data.social.ForumThread
import app.watchd.navigation.DiscussionsRoute
import app.watchd.navigation.ThreadRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ThreadsUiState(
    val threads: List<ForumThread>? = null,
    /** The new-thread sheet: open, posting, and whether the last try failed. */
    val composing: Boolean = false,
    val posting: Boolean = false,
    val postFailed: Boolean = false,
    /** A thread just started, to open (id and title). */
    val started: Pair<Long, String>? = null,
    val hasMore: Boolean = false,
    val loadingMore: Boolean = false,
    val failed: Boolean = false,
)

@HiltViewModel
class DiscussionsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val discussions: Discussions,
) : ViewModel() {
    val route = savedStateHandle.toRoute<DiscussionsRoute>()
    private val _state = MutableStateFlow(ThreadsUiState())
    val state: StateFlow<ThreadsUiState> = _state.asStateFlow()
    private var page = 0
    private var job: Job? = null
    val canPost: Boolean get() = discussions.canPost

    init {
        refresh()
    }

    fun refresh() {
        page = 0
        _state.value = ThreadsUiState()
        loadMore()
    }

    fun compose(open: Boolean) = _state.update { it.copy(composing = open, postFailed = false) }

    fun startThread(title: String, body: String, kind: ThreadKind) {
        if (_state.value.posting) return
        _state.update { it.copy(posting = true, postFailed = false) }
        val category = if (kind == ThreadKind.General) {
            if (route.manga) CATEGORY_MANGA else CATEGORY_ANIME
        } else {
            kind.categoryId
        }
        viewModelScope.launch {
            val id = runCatching { discussions.startThread(route.mediaId, title, body, listOf(category)) }.getOrNull()
            _state.update {
                if (id == null) {
                    it.copy(posting = false, postFailed = true)
                } else {
                    it.copy(posting = false, composing = false, started = id to title)
                }
            }
            if (id != null) refreshKeepingStarted()
        }
    }

    /** Reloads the list behind the new thread, so it's there on the way back. */
    private fun refreshKeepingStarted() {
        val started = _state.value.started
        page = 0
        _state.value = ThreadsUiState(started = started)
        loadMore()
    }

    fun consumeStarted() = _state.update { it.copy(started = null) }

    fun loadMore() {
        if (job?.isActive == true) return
        val current = _state.value
        if (current.threads != null && !current.hasMore) return
        _state.update { it.copy(loadingMore = true, failed = false) }
        job = viewModelScope.launch {
            val result = runCatching { discussions.threads(route.mediaId, page + 1) }.getOrNull()
            _state.update { state ->
                if (result == null) {
                    state.copy(loadingMore = false, failed = state.threads == null)
                } else {
                    page += 1
                    val merged = (state.threads.orEmpty() + result.first).distinctBy { it.id }
                    state.copy(threads = merged, hasMore = result.second, loadingMore = false)
                }
            }
        }
    }
}

data class ThreadUiState(
    val thread: ForumThread? = null,
    val comments: List<ForumComment>? = null,
    val hasMore: Boolean = false,
    val failed: Boolean = false,
    val sending: Boolean = false,
    val sendFailed: Boolean = false,
    /** The comment being replied to, or null for a new top-level comment. */
    val replyTo: ForumComment? = null,
    /** Comments whose spoilers the reader chose to show. */
    val revealed: Set<Long> = emptySet(),
    val threadRevealed: Boolean = false,
)

@HiltViewModel
class ThreadViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val discussions: Discussions,
) : ViewModel() {
    val route = savedStateHandle.toRoute<ThreadRoute>()
    val signedIn get() = discussions.canPost
    private val _state = MutableStateFlow(ThreadUiState())
    val state: StateFlow<ThreadUiState> = _state.asStateFlow()
    private var page = 0
    private var job: Job? = null

    init {
        load()
    }

    fun load() {
        page = 0
        _state.update { it.copy(failed = false, comments = null) }
        viewModelScope.launch {
            val thread = runCatching { discussions.thread(route.id) }.getOrNull()
            _state.update { it.copy(thread = thread, failed = thread == null) }
            if (thread != null) loadMore()
        }
    }

    fun loadMore() {
        if (job?.isActive == true) return
        val current = _state.value
        if (current.comments != null && !current.hasMore) return
        job = viewModelScope.launch {
            val result = runCatching { discussions.comments(route.id, page + 1) }.getOrNull()
            _state.update { state ->
                if (result == null) {
                    state.copy(comments = state.comments ?: emptyList())
                } else {
                    page += 1
                    val merged = (state.comments.orEmpty() + result.first).distinctBy { it.id }
                    state.copy(comments = merged, hasMore = result.second)
                }
            }
        }
    }

    fun replyTo(comment: ForumComment?) = _state.update { it.copy(replyTo = comment) }

    fun reveal(id: Long) = _state.update { it.copy(revealed = it.revealed + id) }

    fun revealThread() = _state.update { it.copy(threadRevealed = true) }

    fun send(text: String) {
        if (text.isBlank() || !signedIn) return
        val parent = _state.value.replyTo?.id
        _state.update { it.copy(sending = true) }
        viewModelScope.launch {
            val ok = runCatching { discussions.post(route.id, text, parent) }.isSuccess
            _state.update { it.copy(sending = false, sendFailed = !ok, replyTo = if (ok) null else it.replyTo) }
            if (ok) reloadComments()
        }
    }

    fun consumeSendFailed() = _state.update { it.copy(sendFailed = false) }

    fun likeThread() {
        val before = _state.value.thread ?: return
        if (!signedIn) return
        _state.update {
            it.copy(thread = before.copy(liked = !before.liked, likes = before.likes + delta(before.liked)))
        }
        viewModelScope.launch {
            val (count, liked) = runCatching { discussions.toggleLike(before.id, comment = false) }
                .getOrDefault(before.likes to before.liked)
            _state.update { it.copy(thread = it.thread?.copy(likes = count, liked = liked)) }
        }
    }

    fun likeComment(id: Long) {
        val before = _state.value.comments?.firstOrNull { it.id == id } ?: return
        if (!signedIn) return
        setComment(id, before.likes + delta(before.liked), !before.liked)
        viewModelScope.launch {
            val (count, liked) = runCatching { discussions.toggleLike(id, comment = true) }
                .getOrDefault(before.likes to before.liked)
            setComment(id, count, liked)
        }
    }

    /** Reloads every page read so far, so a new reply shows in its place. */
    private suspend fun reloadComments() {
        val pages = page.coerceAtLeast(1)
        val all = mutableListOf<ForumComment>()
        var more = false
        for (p in 1..pages) {
            val result = runCatching { discussions.comments(route.id, p) }.getOrNull() ?: return
            all += result.first
            more = result.second
        }
        _state.update { state ->
            state.copy(
                comments = all.distinctBy { it.id },
                hasMore = more,
                thread = state.thread?.copy(replies = state.thread.replies + 1),
            )
        }
    }

    private fun setComment(id: Long, likes: Int, liked: Boolean) = _state.update { state ->
        state.copy(comments = state.comments?.map { if (it.id == id) it.copy(likes = likes, liked = liked) else it })
    }

    private fun delta(liked: Boolean) = if (liked) -1 else 1
}
