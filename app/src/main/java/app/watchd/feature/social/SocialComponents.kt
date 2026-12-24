package app.watchd.feature.social

import android.text.format.DateUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.social.Activity
import app.watchd.core.data.social.Reply
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.designsystem.component.linkedText
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import coil3.compose.AsyncImage

@Composable
internal fun Avatar(url: String?, name: String, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = modifier.size(size)) {
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop)
        } else {
            Box(contentAlignment = Alignment.Center) {
                Text(name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
internal fun SourceLabel(source: SocialSource) = when (source) {
    SocialSource.Trakt -> stringResource(R.string.profile_source_trakt)
    SocialSource.AniList -> stringResource(R.string.profile_source_anilist)
}

@Composable
internal fun UserRow(
    user: SocialUser,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(user.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(
                if (user.isPrivate) {
                    SourceLabel(user.source) + " · " + stringResource(R.string.social_private)
                } else {
                    SourceLabel(user.source)
                },
            )
        },
        leadingContent = { Avatar(user.avatarUrl, user.name) },
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier.clip(MaterialTheme.shapes.large).clickableRow(onClick),
    )
}

private fun Modifier.clickableRow(onClick: () -> Unit) = clickable(onClick = onClick)

@Composable
internal fun relativeTime(instant: java.time.Instant): String {
    val now = System.currentTimeMillis()
    if (now - instant.toEpochMilli() < DateUtils.MINUTE_IN_MILLIS) return stringResource(R.string.social_just_now)
    return DateUtils.getRelativeTimeSpanString(
        instant.toEpochMilli(),
        now,
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE,
    ).toString()
}

/** What an AniList list update says, e.g. "Watched episode 5 of" or "Completed". */
@Composable
internal fun activityVerb(activity: Activity): String {
    val manga = activity.media?.manga == true
    val progress = activity.progress
    return when (activity.status?.lowercase()) {
        "watched episode" -> stringResource(R.string.activity_watched, progress.orEmpty())
        "read chapter" -> stringResource(R.string.activity_read, progress.orEmpty())
        "rewatched episode" -> stringResource(R.string.activity_rewatched, progress.orEmpty())
        "reread chapter" -> stringResource(R.string.activity_reread, progress.orEmpty())
        "completed" -> stringResource(R.string.activity_completed)
        "plans to watch", "plans to read" ->
            stringResource(if (manga) R.string.activity_plans_read else R.string.activity_plans_watch)
        "dropped" -> stringResource(R.string.activity_dropped)
        "paused watching", "paused reading" -> stringResource(R.string.activity_paused)
        else -> activity.status.orEmpty().replaceFirstChar { it.uppercase() }
    }
}

/** A status post or list update, with like and reply buttons. */
@Composable
internal fun ActivityCard(
    activity: Activity,
    onOpenUser: (SocialUser) -> Unit,
    onOpenMedia: (Long) -> Unit,
    onLike: () -> Unit,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onOpen ?: {},
        enabled = onOpen != null,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ActivityHeader(activity, onOpenUser)
            activity.text?.takeIf { it.isNotBlank() }?.let {
                Text(
                    linkedText(it, onMention = { name -> onOpenUser(mentionOf(activity.user.source, name)) }),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = if (onOpen !=
                        null
                    ) {
                        8
                    } else {
                        Int.MAX_VALUE
                    },
                )
            }
            activity.media?.let { media -> ActivityMediaRow(activity, onOpenMedia = { onOpenMedia(media.aniListId) }) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LikeButton(activity.likes, activity.liked, onLike)
                if (onOpen != null) {
                    TextButton(
                        shapes = ButtonDefaults.shapes(),
                        onClick = onOpen,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Icon(
                            Symbols.Reply,
                            contentDescription = stringResource(R.string.social_replies),
                            modifier = Modifier.size(18.dp),
                        )
                        Text("  ${activity.replies}")
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityHeader(activity: Activity, onOpenUser: (SocialUser) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(onClick = { onOpenUser(activity.user) }, shape = CircleShape) {
            Avatar(activity.user.avatarUrl, activity.user.name, size = 36.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(activity.user.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Text(
                relativeTime(activity.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActivityMediaRow(activity: Activity, onOpenMedia: () -> Unit) {
    val media = activity.media ?: return
    Surface(
        onClick = onOpenMedia,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = media.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 44.dp, height = 64.dp).clip(MaterialTheme.shapes.small),
            )
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(
                    activityVerb(activity),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    media.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun LikeButton(count: Int, liked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tint by animateColorAsState(
        if (liked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "like",
    )
    TextButton(shapes = ButtonDefaults.shapes(), onClick = onClick, modifier = modifier) {
        Icon(
            if (liked) Symbols.FavoriteFilled else Symbols.Favorite,
            contentDescription = stringResource(if (liked) R.string.social_unlike else R.string.social_like),
            tint = tint,
            modifier = Modifier.size(18.dp),
        )
        Text("  $count", color = tint)
    }
}

@Composable
internal fun ReplyCard(
    reply: Reply,
    onOpenUser: (SocialUser) -> Unit,
    onLike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(onClick = {
            onOpenUser(reply.user)
        }, shape = CircleShape) { Avatar(reply.user.avatarUrl, reply.user.name, size = 32.dp) }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    reply.user.name,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    "  " + relativeTime(reply.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                linkedText(reply.text, onMention = { onOpenUser(mentionOf(reply.user.source, it)) }),
                style = MaterialTheme.typography.bodyMedium,
            )
            LikeButton(reply.likes, reply.liked, onLike)
        }
    }
}

/** A text field with a send button, for status posts and replies. */
@Composable
internal fun Composer(
    hint: String,
    sending: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by rememberSaveable { mutableStateOf("") }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(hint) },
            shape = MaterialTheme.shapes.extraLarge,
            maxLines = 5,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.width(8.dp))
        FilledIconButton(
            onClick = {
                onSend(text.trim())
                text = ""
            },
            enabled = text.isNotBlank() && !sending,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(TagSymbols.Send, contentDescription = stringResource(R.string.social_send))
        }
    }
}

/** The person an "@name" points to: Trakt by slug, AniList by name. */
internal fun mentionOf(source: SocialSource, name: String) = when (source) {
    SocialSource.Trakt -> SocialUser(source, name.lowercase(), name, null)
    SocialSource.AniList -> SocialUser(source, "0", name, null)
}
