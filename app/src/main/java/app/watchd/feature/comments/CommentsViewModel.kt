package app.watchd.feature.comments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.comments.BlockedUsersStore
import app.watchd.core.data.comments.Comment
import app.watchd.core.data.comments.CommentTarget
import app.watchd.core.data.comments.CommentsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CommentsUiState(
    val available: Boolean = false,
    val target: CommentTarget? = null,
    /** Whether the user has watched the item. Unwatched means every comment starts blurred. */
    val watched: Boolean = false,
    val comments: List<Comment> = emptyList(),
    val loading: Boolean = false,
    val endReached: Boolean = false,
    val error: String? = null,
    val signedIn: Boolean = false,
    val username: String? = null,
    val liked: Set<Long> = emptySet(),
    val revealed: Set<Long> = emptySet(),
    val replies: Map<Long, List<Comment>> = emptyMap(),
    val loadingReplies: Set<Long> = emptySet(),
    val posting: Boolean = false,
) {
    fun isHidden(comment: Comment): Boolean = comment.id !in revealed && (!watched || comment.needsBlur)
}

sealed interface CommentsEvent {
    data object Posted : CommentsEvent
    data class Blocked(val username: String) : CommentsEvent
    data class Error(val message: String?) : CommentsEvent
}

@HiltViewModel
class CommentsViewModel @Inject constructor(
    private val repository: CommentsRepository,
    private val blockedStore: BlockedUsersStore,
    auth: TraktAuthRepository,
) : ViewModel() {
    private val local = MutableStateFlow(CommentsUiState(available = auth.isConfigured))
    private val events = Channel<CommentsEvent>(Channel.BUFFERED)
    val eventFlow: Flow<CommentsEvent> = events.receiveAsFlow()
    private var page = 0

    val state: StateFlow<CommentsUiState> = combine(local, blockedStore.blocked, auth.session) { s, blocked, session ->
        s.copy(
            comments = s.comments.filterNot { it.username in blocked },
            replies = s.replies.mapValues { (_, list) -> list.filterNot { it.username in blocked } },
            signedIn = session != null,
            username = session?.username,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), local.value)

    /** Called by the host screen once it knows the Trakt target; safe to call repeatedly. */
    fun bind(target: CommentTarget, watched: Boolean) {
        val current = local.value
        if (current.target == target) {
            if (current.watched != watched) local.update { it.copy(watched = watched) }
            return
        }
        page = 0
        local.update { CommentsUiState(available = it.available, target = target, watched = watched) }
        loadMore()
    }

    fun loadMore() {
        val s = local.value
        val target = s.target ?: return
        if (s.loading || s.endReached) return
        local.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val next = repository.comments(target, page + 1)
                page++
                local.update {
                    it.copy(
                        comments = (it.comments + next).distinctBy { c -> c.id },
                        loading = false,
                        endReached = next.size < PAGE_SIZE,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                local.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun reveal(id: Long) = local.update { it.copy(revealed = it.revealed + id) }

    fun toggleLike(comment: Comment) {
        val wasLiked = comment.id in local.value.liked
        local.update { it.copy(liked = if (wasLiked) it.liked - comment.id else it.liked + comment.id) }
        viewModelScope.launch {
            runCatching {
                if (wasLiked) repository.unlike(comment.id) else repository.like(comment.id)
            }.onFailure { e ->
                local.update { it.copy(liked = if (wasLiked) it.liked + comment.id else it.liked - comment.id) }
                events.send(CommentsEvent.Error(e.message))
            }
        }
    }

    fun toggleReplies(comment: Comment) {
        if (local.value.replies.containsKey(comment.id)) {
            local.update { it.copy(replies = it.replies - comment.id) }
            return
        }
        local.update { it.copy(loadingReplies = it.loadingReplies + comment.id) }
        viewModelScope.launch {
            val result = runCatching { repository.replies(comment.id) }
            local.update { s ->
                s.copy(
                    loadingReplies = s.loadingReplies - comment.id,
                    replies = result.getOrNull()?.let { s.replies + (comment.id to it) } ?: s.replies,
                )
            }
            result.exceptionOrNull()?.let { events.send(CommentsEvent.Error(it.message)) }
        }
    }

    /** Posts a top-level comment, or a reply when [replyTo] is set. */
    fun post(text: String, spoiler: Boolean, replyTo: Comment?) {
        val target = local.value.target ?: return
        local.update { it.copy(posting = true) }
        viewModelScope.launch {
            try {
                if (replyTo == null) {
                    val posted = repository.post(target, text, spoiler)
                    local.update {
                        it.copy(comments = listOf(posted) + it.comments, revealed = it.revealed + posted.id)
                    }
                } else {
                    val posted = repository.reply(replyTo.id, text, spoiler)
                    local.update { s ->
                        s.copy(
                            replies = s.replies + (replyTo.id to (s.replies[replyTo.id].orEmpty() + posted)),
                            comments = s.comments.map {
                                if (it.id ==
                                    replyTo.id
                                ) {
                                    it.copy(replies = it.replies + 1)
                                } else {
                                    it
                                }
                            },
                            revealed = s.revealed + posted.id,
                        )
                    }
                }
                events.send(CommentsEvent.Posted)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                events.send(CommentsEvent.Error(e.message))
            } finally {
                local.update { it.copy(posting = false) }
            }
        }
    }

    fun block(username: String) {
        viewModelScope.launch {
            blockedStore.block(username)
            events.send(CommentsEvent.Blocked(username))
        }
    }

    fun unblock(username: String) {
        viewModelScope.launch { blockedStore.unblock(username) }
    }

    fun reportUrl(comment: Comment): String = repository.reportUrl(comment.id)

    private companion object {
        const val PAGE_SIZE = 20
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
