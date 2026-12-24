package app.watchd.feature.discussion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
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
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.feature.social.Composer
import kotlinx.coroutines.flow.distinctUntilChanged

private const val LOAD_AHEAD = 4
private const val SKELETONS = 5

/** Calls [onNearEnd] when the list scrolls close to its last item. */
@Composable
private fun LoadMoreEffect(listState: LazyListState, onNearEnd: () -> Unit) {
    val callback by rememberUpdatedState(onNearEnd)
    LaunchedEffect(listState) {
        snapshotFlow {
            listState.layoutInfo.let {
                (it.visibleItemsInfo.lastOrNull()?.index ?: 0) >= it.totalItemsCount - LOAD_AHEAD
            }
        }
            .distinctUntilChanged()
            .collect { nearEnd -> if (nearEnd) callback() }
    }
}

/** AniList forum threads about one anime or manga. */
@Composable
fun DiscussionsScreen(
    onBack: () -> Unit,
    onOpenThread: (id: Long, title: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DiscussionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = rememberHeaderScrollBehavior()
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, viewModel::loadMore)
    val title = viewModel.route.title.ifBlank { stringResource(R.string.discussion_title) }
    val openThread by rememberUpdatedState(onOpenThread)
    LaunchedEffect(state.started) {
        val started = state.started ?: return@LaunchedEffect
        viewModel.consumeStarted()
        openThread(started.first, started.second)
    }
    if (state.composing) {
        NewThreadSheet(
            mediaTitle = viewModel.route.title,
            posting = state.posting,
            failed = state.postFailed,
            onPost = viewModel::startThread,
            onDismiss = { viewModel.compose(false) },
        )
    }
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        topBar = { BrowseTopBar(title, onBack, scrollBehavior) },
        floatingActionButton = {
            // Starting a thread needs an AniList sign-in, like posting comments.
            if (viewModel.canPost) {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.compose(true) },
                    icon = { Icon(Symbols.Edit, contentDescription = null) },
                    text = { Text(stringResource(R.string.discussion_new)) },
                    modifier = Modifier.navigationBarsPadding(),
                )
            }
        },
    ) { padding ->
        PullToReload(
            onRefresh = viewModel::refresh,
            dataKey = state,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = ScreenGutter,
                    end = ScreenGutter,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            ) {
                val threads = state.threads
                when {
                    state.failed -> item { ErrorState(null, viewModel::refresh) }
                    threads == null -> items(SKELETONS) {
                        SkeletonBox(Modifier.fillMaxWidth().height(96.dp), shape = MaterialTheme.shapes.large)
                    }
                    threads.isEmpty() -> item { NoThreads() }
                    else -> items(threads, key = { it.id }) { thread ->
                        ThreadCard(thread, onOpen = { onOpenThread(thread.id, thread.title) })
                    }
                }
                if (state.loadingMore && state.threads != null) {
                    item { SkeletonBox(Modifier.fillMaxWidth().height(96.dp), shape = MaterialTheme.shapes.large) }
                }
            }
        }
    }
}

/** One forum thread: the opening post, comments with replies, likes and a comment box. */
@Composable
fun ThreadScreen(
    onBack: () -> Unit,
    onOpenUser: (SocialUser) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ThreadViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val failedText = stringResource(R.string.discussion_post_failed)
    LaunchedEffect(state.sendFailed) {
        if (state.sendFailed) {
            viewModel.consumeSendFailed()
            snackbar.show(failedText, SnackbarTone.Error)
        }
    }
    val scrollBehavior = rememberHeaderScrollBehavior()
    val listState = rememberLazyListState()
    LoadMoreEffect(listState, viewModel::loadMore)
    val canPost = viewModel.signedIn && state.thread?.locked == false
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { WatchdSnackbarHost(snackbar) },
        topBar = { BrowseTopBar(stringResource(R.string.discussion_thread), onBack, scrollBehavior) },
        bottomBar = { if (canPost) ThreadComposer(state, viewModel) },
    ) { padding ->
        PullToReload(
            onRefresh = viewModel::load,
            dataKey = state,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = ScreenGutter,
                    end = ScreenGutter,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp,
                ),
                modifier = Modifier.fillMaxSize(),
            ) {
                threadContent(state, viewModel, onOpenUser, canPost)
            }
        }
    }
}

@Composable
private fun ThreadComposer(state: ThreadUiState, viewModel: ThreadViewModel) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            state.replyTo?.let { ReplyingTo(it.user?.name.orEmpty(), onCancel = { viewModel.replyTo(null) }) }
            Composer(
                hint = stringResource(
                    if (state.replyTo != null) R.string.social_reply_hint else R.string.discussion_comment_hint,
                ),
                sending = state.sending,
                onSend = viewModel::send,
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.threadContent(
    state: ThreadUiState,
    viewModel: ThreadViewModel,
    onOpenUser: (SocialUser) -> Unit,
    canPost: Boolean,
) {
    val thread = state.thread
    when {
        state.failed -> item { ErrorState(null, viewModel::load) }
        thread == null -> item {
            SkeletonBox(Modifier.fillMaxWidth().height(200.dp), shape = MaterialTheme.shapes.extraLarge)
        }
        else -> {
            item(key = "thread") {
                ThreadHeader(
                    thread = thread,
                    revealed = state.threadRevealed,
                    onReveal = viewModel::revealThread,
                    onOpenUser = onOpenUser,
                    onLike = viewModel::likeThread,
                )
            }
            item(key = "comments-header") { CommentsHeader(state, canPost, viewModel.signedIn) }
            val comments = state.comments
            if (comments == null) {
                items(SKELETONS) { SkeletonBox(Modifier.fillMaxWidth().height(72.dp).padding(vertical = 6.dp)) }
            } else {
                items(comments, key = { it.id }) { comment ->
                    CommentCard(
                        comment = comment,
                        revealed = comment.id in state.revealed,
                        onReveal = { viewModel.reveal(comment.id) },
                        onOpenUser = onOpenUser,
                        onLike = { viewModel.likeComment(comment.id) },
                        onReply = if (canPost) ({ viewModel.replyTo(comment) }) else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentsHeader(state: ThreadUiState, canPost: Boolean, signedIn: Boolean) {
    Column(Modifier.padding(start = 4.dp, top = 16.dp, bottom = 4.dp)) {
        Text(
            stringResource(
                if (state.comments?.isEmpty() ==
                    true
                ) {
                    R.string.discussion_no_comments
                } else {
                    R.string.discussion_comments
                },
            ),
            style = MaterialTheme.typography.titleMedium,
        )
        val note = when {
            state.thread?.locked == true -> R.string.discussion_locked_note
            !signedIn -> R.string.discussion_sign_in
            else -> null
        }
        if (note != null && !canPost) {
            Text(
                stringResource(note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
