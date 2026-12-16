package app.watchd.feature.comments

import android.content.Intent
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import app.watchd.R
import app.watchd.core.data.comments.Comment

/**
 * Wires a [CommentsViewModel] to a screen: builds the [CommentActions], shows the composer sheet
 * and turns events into snackbars. Returns the actions for [commentsSection].
 */
@Composable
fun rememberCommentActions(
    viewModel: CommentsViewModel,
    snackbar: SnackbarHostState,
    posting: Boolean,
): CommentActions {
    val context = LocalContext.current
    var composing by remember { mutableStateOf(false) }
    var replyTo by remember { mutableStateOf<Comment?>(null) }

    val postedText = stringResource(R.string.comments_posted)
    val blockedFormat = stringResource(R.string.comments_blocked)
    val undo = stringResource(R.string.action_undo)
    val errorFallback = stringResource(R.string.error_body)
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            when (event) {
                CommentsEvent.Posted -> {
                    composing = false
                    snackbar.showSnackbar(postedText)
                }
                is CommentsEvent.Blocked -> {
                    val result = snackbar.showSnackbar(
                        blockedFormat.format(event.username),
                        undo,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.unblock(event.username)
                }
                is CommentsEvent.Error -> snackbar.showSnackbar(event.message ?: errorFallback)
            }
        }
    }

    if (composing) {
        CommentComposer(
            replyTo = replyTo,
            posting = posting,
            onPost = { text, spoiler -> viewModel.post(text, spoiler, replyTo) },
            onDismiss = { composing = false },
        )
    }

    return remember(viewModel) {
        CommentActions(
            onReveal = { viewModel.reveal(it.id) },
            onLike = viewModel::toggleLike,
            onReplies = viewModel::toggleReplies,
            onReply = {
                replyTo = it
                composing = true
            },
            onWrite = {
                replyTo = null
                composing = true
            },
            onReport = { comment ->
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, viewModel.reportUrl(comment).toUri())) }
            },
            onBlock = { viewModel.block(it.username) },
            onLoadMore = viewModel::loadMore,
        )
    }
}
