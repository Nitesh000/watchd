package app.watchd.feature.comments

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.common.LocalTime
import app.watchd.core.data.comments.Comment
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.linkedText
import app.watchd.core.designsystem.icon.Symbols
import coil3.compose.AsyncImage

/** Callbacks for [commentsSection], grouped so the section can be dropped into any LazyColumn. */
data class CommentActions(
    val onReveal: (Comment) -> Unit,
    val onLike: (Comment) -> Unit,
    val onReplies: (Comment) -> Unit,
    val onReply: (Comment) -> Unit,
    val onWrite: () -> Unit,
    val onReport: (Comment) -> Unit,
    val onBlock: (Comment) -> Unit,
    val onLoadMore: () -> Unit,
    /** Opens the commenter's profile. */
    val onOpenUser: (Comment) -> Unit = {},
    /** An "@name" in a reply: that Trakt user. */
    val onOpenMention: (String) -> Unit = {},
)

private const val SKELETON_COMMENTS = 3
private const val COLLAPSED_LINES = 8
private const val HIDDEN_ALPHA = 0f

fun LazyListScope.commentsSection(state: CommentsUiState, actions: CommentActions) {
    if (!state.available || state.target == null) return
    commentsHeader(state, actions)
    state.comments.forEach { comment ->
        item(key = "comment-${comment.id}") {
            CommentCard(comment, state, actions, Modifier.animateItem())
        }
        state.replies[comment.id]?.forEach { reply ->
            item(key = "reply-${reply.id}") {
                CommentCard(reply, state, actions, Modifier.padding(start = 32.dp).animateItem())
            }
        }
    }
    commentsFooter(state, actions)
}

private fun LazyListScope.commentsHeader(state: CommentsUiState, actions: CommentActions) {
    item(key = "comments-header") {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 24.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.comments_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (state.signedIn) {
                FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = actions.onWrite) {
                    Icon(Symbols.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.comments_write))
                }
            }
        }
    }
    if (!state.watched && state.comments.isNotEmpty()) {
        item(key = "comments-spoiler-warning") {
            Text(
                text = stringResource(R.string.comments_unwatched_warning),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
}

private fun LazyListScope.commentsFooter(state: CommentsUiState, actions: CommentActions) {
    when {
        state.loading && state.comments.isEmpty() -> items(SKELETON_COMMENTS) {
            SkeletonBox(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).height(96.dp),
                MaterialTheme.shapes.large,
            )
        }
        state.error != null -> item(key = "comments-error") {
            TextButton(
                shapes = ButtonDefaults.shapes(),
                onClick = actions.onLoadMore,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Text(stringResource(R.string.comments_error))
            }
        }
        state.comments.isEmpty() && state.endReached -> item(key = "comments-empty") {
            Text(
                text = stringResource(R.string.comments_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        !state.endReached -> item(key = "comments-more") {
            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                if (state.loading) {
                    LoadingIndicator()
                } else {
                    OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = actions.onLoadMore) {
                        Text(stringResource(R.string.comments_load_more))
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentCard(
    comment: Comment,
    state: CommentsUiState,
    actions: CommentActions,
    modifier: Modifier = Modifier,
) {
    val hidden = state.isHidden(comment)
    val liked = comment.id in state.liked
    val haptics = LocalHapticFeedback.current
    var menu by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    onClick = { actions.onOpenUser(comment) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(32.dp),
                ) {
                    if (comment.avatarUrl != null) {
                        AsyncImage(
                            model = comment.avatarUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Text(comment.username.take(1).uppercase(), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                // The name opens their profile too.
                Column(
                    // Padding inside the rounded press highlight keeps the first letters clear of its corners.
                    Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable { actions.onOpenUser(comment) }
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = comment.displayName ?: comment.username,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    LocalTime.parse(comment.createdAt)?.let {
                        Text(
                            text = LocalTime.dayAndTime(it),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                comment.userRating?.let {
                    Text(
                        "★ $it",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Box {
                    IconButton(shapes = IconButtonDefaults.shapes(), onClick = { menu = true }) {
                        Icon(
                            Symbols.MoreVert,
                            contentDescription = stringResource(R.string.comments_more_actions),
                        )
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = {
                        menu = false
                    }, shape = MaterialTheme.shapes.large) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.comments_report)) }, onClick = {
                            menu = false
                            actions.onReport(comment)
                        })
                        if (comment.username != state.username) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.comments_block, comment.username)) },
                                onClick = {
                                    menu = false
                                    actions.onBlock(comment)
                                },
                            )
                        }
                    }
                }
            }

            Box {
                val spoilerLabel = stringResource(R.string.comments_spoiler_hidden)
                Text(
                    text = linkedText(comment.text.replace(SPOILER_TAGS, ""), actions.onOpenMention),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_LINES,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .then(if (hidden) Modifier.semantics { contentDescription = spoilerLabel } else Modifier)
                        .then(
                            when {
                                !hidden -> Modifier.clickable { expanded = !expanded }
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> Modifier.blur(10.dp)
                                // blur() is a no-op before Android 12, so hide the text outright there.
                                else -> Modifier.alpha(HIDDEN_ALPHA)
                            },
                        ),
                )
                if (hidden) {
                    FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = {
                        actions.onReveal(comment)
                    }, modifier = Modifier.align(Alignment.Center)) {
                        Icon(Symbols.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(
                                if (comment.needsBlur) R.string.comments_reveal_spoiler else R.string.comments_reveal,
                            ),
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        actions.onLike(comment)
                    },
                    enabled = state.signedIn,
                ) {
                    Icon(
                        if (liked) Symbols.FavoriteFilled else Symbols.Favorite,
                        contentDescription = stringResource(R.string.comments_like),
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("${comment.likes + if (liked) 1 else 0}")
                }
                if (comment.parentId == null && comment.replies > 0) {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = { actions.onReplies(comment) }) {
                        if (comment.id in state.loadingReplies) {
                            LoadingIndicator(Modifier.size(18.dp))
                        } else {
                            Text(pluralStringResource(R.plurals.comments_replies, comment.replies, comment.replies))
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (state.signedIn && comment.parentId == null) {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = { actions.onReply(comment) }) {
                        Icon(
                            Symbols.Reply,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.comments_reply))
                    }
                }
            }
        }
    }
}

private val SPOILER_TAGS = Regex("\\[/?spoiler]", RegexOption.IGNORE_CASE)
