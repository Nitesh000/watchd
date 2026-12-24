package app.watchd.feature.discussion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.social.ForumComment
import app.watchd.core.data.social.ForumThread
import app.watchd.core.data.social.SPOILER_MARK
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.designsystem.component.LocalOpenLink
import app.watchd.core.designsystem.component.appendLinked
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.feature.social.Avatar
import app.watchd.feature.social.LikeButton
import app.watchd.feature.social.relativeTime
import java.text.NumberFormat

/** A thread in the list: title, who started it, replies and when it was last active. */
@Composable
internal fun ThreadCard(thread: ForumThread, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onOpen,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (thread.pinned) Badge(stringResource(R.string.discussion_pinned))
                if (thread.locked) {
                    Icon(
                        Symbols.Lock,
                        stringResource(R.string.discussion_locked),
                        Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    thread.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            ThreadMeta(thread)
        }
    }
}

@Composable
private fun Badge(text: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun ThreadMeta(thread: ForumThread) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        thread.user?.let { Avatar(it.avatarUrl, it.name, size = 20.dp) }
        Spacer(Modifier.width(6.dp))
        Text(
            listOfNotNull(
                thread.user?.name,
                pluralStringResource(R.plurals.discussion_replies, thread.replies, thread.replies),
                relativeTime(thread.activeAt),
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The opening post of a thread. */
@Composable
internal fun ThreadHeader(
    thread: ForumThread,
    revealed: Boolean,
    onReveal: () -> Unit,
    onOpenUser: (SocialUser) -> Unit,
    onLike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(thread.title, style = MaterialTheme.typography.titleLarge)
            thread.user?.let { user ->
                Surface(onClick = {
                    onOpenUser(user)
                }, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer) {
                    ThreadMeta(thread)
                }
            }
            val body = if (revealed) thread.bodySpoiler ?: thread.body else thread.body
            body?.let {
                Text(
                    withSpoilerChips(it, onMention = { name ->
                        onOpenUser(aniListMention(name))
                    }),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (thread.bodySpoiler != null && !revealed) SpoilerButton(onReveal)
            Row(verticalAlignment = Alignment.CenterVertically) {
                LikeButton(thread.likes, thread.liked, onLike)
                Text(
                    pluralStringResource(
                        R.plurals.discussion_views,
                        thread.views,
                        NumberFormat.getIntegerInstance(currentLocale()).format(thread.views),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun SpoilerButton(onClick: () -> Unit) {
    TextButton(shapes = ButtonDefaults.shapes(), onClick = onClick) {
        Icon(Symbols.Visibility, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.discussion_show_spoiler))
    }
}

/** A comment, indented when it's a reply, with like and reply buttons. */
@Composable
internal fun CommentCard(
    comment: ForumComment,
    revealed: Boolean,
    onReveal: () -> Unit,
    onOpenUser: (SocialUser) -> Unit,
    onLike: () -> Unit,
    onReply: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().padding(start = if (comment.depth > 0) 40.dp else 0.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val user = comment.user
        Surface(onClick = { user?.let(onOpenUser) }, shape = CircleShape) {
            Avatar(user?.avatarUrl, user?.name.orEmpty(), size = if (comment.depth > 0) 28.dp else 36.dp)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    user?.name.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    "  " + relativeTime(comment.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                withSpoilerChips(
                    if (revealed) comment.spoilerText ?: comment.text else comment.text,
                    onMention = { onOpenUser(aniListMention(it)) },
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                LikeButton(comment.likes, comment.liked, onLike)
                if (onReply != null) {
                    TextButton(shapes = ButtonDefaults.shapes(), onClick = onReply) {
                        Icon(
                            Symbols.Reply,
                            null,
                            Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.discussion_reply),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (comment.spoilerText != null && !revealed) SpoilerButton(onReveal)
            }
        }
    }
}

/** Hidden spoilers read as a quiet "spoiler" chip in the text rather than as blank blocks. */
@Composable
internal fun withSpoilerChips(text: String, onMention: ((String) -> Unit)? = null): AnnotatedString {
    val open = LocalOpenLink.current
    val linkColor = MaterialTheme.colorScheme.primary
    if (SPOILER_MARK !in text) {
        return remember(text, open, linkColor) {
            AnnotatedString.Builder().apply { appendLinked(text, linkColor, open, onMention) }.toAnnotatedString()
        }
    }
    val label = stringResource(R.string.discussion_spoiler)
    val chip = SpanStyle(
        background = MaterialTheme.colorScheme.surfaceContainerHighest,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontStyle = FontStyle.Italic,
    )
    val parts = text.split(SPOILER_MARK)
    return buildAnnotatedString {
        parts.forEachIndexed { index, part ->
            appendLinked(part, linkColor, open, onMention)
            if (index < parts.lastIndex) withStyle(chip) { append("\u00A0$label\u00A0") }
        }
    }
}

/** Shown above the composer while replying to someone, with a way to cancel. */
@Composable
internal fun ReplyingTo(name: String, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Symbols.Reply, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(R.string.discussion_replying_to, name),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.weight(1f),
        )
        TextButton(shapes = ButtonDefaults.shapes(), onClick = onCancel) {
            Text(stringResource(R.string.action_cancel))
        }
    }
}

/** Empty list of threads. */
@Composable
internal fun NoThreads(modifier: Modifier = Modifier) {
    app.watchd.core.designsystem.component.MessageState(
        title = stringResource(R.string.discussion_empty),
        body = stringResource(R.string.discussion_empty_body),
        icon = TagSymbols.Forum,
        modifier = modifier,
    )
}

/** An "@name" on AniList: opened by name (AniList looks users up by name when the id is 0). */
internal fun aniListMention(name: String) = SocialUser(SocialSource.AniList, "0", name, null)
