package app.watchd.feature.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.R
import app.watchd.core.data.social.Activity
import app.watchd.core.data.social.ActivityMedia
import app.watchd.core.data.social.Reply
import app.watchd.core.data.social.SocialRepository
import app.watchd.core.data.social.SocialUser
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.component.show
import app.watchd.navigation.ActivityRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ActivityUiState(
    val activity: Activity? = null,
    val replies: List<Reply>? = null,
    val failed: Boolean = false,
    val sending: Boolean = false,
    val replyFailed: Boolean = false,
)

@HiltViewModel
class ActivityViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val social: SocialRepository,
) : ViewModel() {
    private val id = savedStateHandle.toRoute<ActivityRoute>().id
    val signedIn = social.aniListSignedIn()
    private val _state = MutableStateFlow(ActivityUiState())
    val state: StateFlow<ActivityUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(failed = false) }
        viewModelScope.launch {
            val activity = runCatching { social.activity(id) }.getOrNull()
            val replies = runCatching { social.replies(id) }.getOrDefault(emptyList())
            _state.update { it.copy(activity = activity, replies = replies, failed = activity == null) }
        }
    }

    fun reply(text: String) {
        if (text.isBlank() || !signedIn) return
        _state.update { it.copy(sending = true) }
        viewModelScope.launch {
            val ok = runCatching { social.reply(id, text) }.isSuccess
            val replies = if (ok) runCatching { social.replies(id) }.getOrNull() else null
            _state.update { state ->
                state.copy(
                    sending = false,
                    replyFailed = !ok,
                    replies = replies ?: state.replies,
                    activity = state.activity?.let { if (ok) it.copy(replies = it.replies + 1) else it },
                )
            }
        }
    }

    fun consumeReplyFailed() = _state.update { it.copy(replyFailed = false) }

    fun likeActivity() {
        val before = _state.value.activity ?: return
        if (!signedIn) return
        _state.update {
            it.copy(
                activity = before.copy(
                    liked = !before.liked,
                    likes =
                    before.likes + if (before.liked) -1 else 1,
                ),
            )
        }
        viewModelScope.launch {
            val (count, liked) = runCatching { social.toggleLike(before.id, reply = false) }.getOrDefault(
                before.likes to before.liked,
            )
            _state.update { it.copy(activity = it.activity?.copy(likes = count, liked = liked)) }
        }
    }

    fun likeReply(replyId: Long) {
        val before = _state.value.replies?.firstOrNull { it.id == replyId } ?: return
        if (!signedIn) return
        setReply(replyId, before.likes + if (before.liked) -1 else 1, !before.liked)
        viewModelScope.launch {
            val (count, liked) = runCatching { social.toggleLike(replyId, reply = true) }.getOrDefault(
                before.likes to before.liked,
            )
            setReply(replyId, count, liked)
        }
    }

    private fun setReply(id: Long, likes: Int, liked: Boolean) = _state.update { state ->
        state.copy(replies = state.replies?.map { if (it.id == id) it.copy(likes = likes, liked = liked) else it })
    }
}

/** A status or list update with its replies, a like button and a reply box. */
@Composable
fun ActivityScreen(
    onBack: () -> Unit,
    onOpenUser: (SocialUser) -> Unit,
    onOpenMedia: (ActivityMedia) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ActivityViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val failedText = stringResource(R.string.social_reply_failed)
    LaunchedEffect(state.replyFailed) {
        if (state.replyFailed) {
            viewModel.consumeReplyFailed()
            snackbar.show(failedText, SnackbarTone.Error)
        }
    }
    val scrollBehavior = rememberHeaderScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { WatchdSnackbarHost(snackbar) },
        topBar = { BrowseTopBar(stringResource(R.string.social_post), onBack, scrollBehavior) },
        bottomBar = {
            if (viewModel.signedIn && state.activity != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                    Composer(
                        hint = stringResource(R.string.social_reply_hint),
                        sending = state.sending,
                        onSend = viewModel::reply,
                        modifier = Modifier.navigationBarsPadding().imePadding().padding(
                            horizontal = 12.dp,
                            vertical = 8.dp,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        PullToReload(
            onRefresh = viewModel::load,
            dataKey = state,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = ScreenGutter,
                    end = ScreenGutter,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                val activity = state.activity
                when {
                    state.failed -> item { ErrorState(null, viewModel::load) }
                    activity == null -> item {
                        SkeletonBox(Modifier.fillMaxWidth().height(180.dp), shape = MaterialTheme.shapes.extraLarge)
                    }
                    else -> {
                        item(key = "activity") {
                            ActivityCard(
                                activity = activity,
                                onOpenUser = onOpenUser,
                                onOpenMedia = { activity.media?.let(onOpenMedia) },
                                onLike = viewModel::likeActivity,
                                onOpen = null,
                            )
                        }
                        val replies = state.replies.orEmpty()
                        item(key = "replies-header") {
                            Text(
                                if (replies.isEmpty()) {
                                    stringResource(
                                        R.string.social_no_replies,
                                    )
                                } else {
                                    stringResource(R.string.social_replies)
                                },
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                            )
                        }
                        items(replies, key = { it.id }) { reply ->
                            ReplyCard(reply, onOpenUser = onOpenUser, onLike = { viewModel.likeReply(reply.id) })
                        }
                    }
                }
            }
        }
    }
}
