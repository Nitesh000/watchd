package app.watchd.feature.social

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.UserProfile
import app.watchd.core.data.social.UserStats
import app.watchd.core.designsystem.icon.TagSymbols
import coil3.compose.AsyncImage

private const val ABOUT_LINES = 4
private const val MINUTES_PER_HOUR = 60

/** Banner, avatar, name, follow button, bio, numbers and the followers/following buttons. */
@Composable
internal fun UserHeader(
    profile: UserProfile,
    canFollow: Boolean,
    followBusy: Boolean,
    onToggleFollow: () -> Unit,
    onOpenPeople: (followers: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().height(BANNER_HEIGHT),
            ) {
                profile.bannerUrl?.let {
                    AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop)
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.padding(start = 16.dp).offset(y = BANNER_HEIGHT - AVATAR_SIZE / 2),
            ) {
                Avatar(profile.user.avatarUrl, profile.user.name, Modifier.padding(4.dp), size = AVATAR_SIZE)
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = AVATAR_SIZE / 2 + 8.dp).padding(start = AVATAR_SIZE + 32.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(1f))
            if (canFollow && !profile.isMe) FollowButton(profile.following, followBusy, onToggleFollow)
        }
        Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                profile.user.name,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    SourceLabel(profile.user.source),
                    stringResource(R.string.social_follows_you).takeIf { profile.followsYou && !profile.isMe },
                    stringResource(R.string.social_private).takeIf { profile.user.isPrivate },
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        profile.about?.takeIf { it.isNotBlank() }?.let { About(it) }
        profile.stats?.let { StatsRow(profile.user.source, it) }
        PeopleButtons(onOpenPeople)
    }
}

private val BANNER_HEIGHT = 132.dp
private val AVATAR_SIZE = 72.dp

@Composable
private fun FollowButton(following: Boolean, busy: Boolean, onClick: () -> Unit) {
    if (following) {
        OutlinedButton(onClick = onClick, enabled = !busy, shapes = ButtonDefaults.shapes()) {
            Icon(TagSymbols.PersonRemove, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.social_unfollow))
        }
    } else {
        Button(onClick = onClick, enabled = !busy, shapes = ButtonDefaults.shapes()) {
            Icon(TagSymbols.PersonAdd, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.social_follow))
        }
    }
}

@Composable
private fun About(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = if (expanded) Int.MAX_VALUE else ABOUT_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable { expanded = !expanded }
            .padding(horizontal = 4.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatsRow(source: SocialSource, stats: UserStats) {
    val tiles = buildList {
        when (source) {
            SocialSource.Trakt -> {
                stats.movies?.let { add(it.toString() to R.string.social_stat_movies) }
                stats.shows?.let { add(it.toString() to R.string.social_stat_shows) }
                add(stats.episodes.toString() to R.string.social_stat_episodes)
                add((stats.minutes / MINUTES_PER_HOUR).toString() to R.string.social_stat_hours)
            }
            SocialSource.AniList -> {
                stats.anime?.let { add(it.toString() to R.string.social_stat_anime) }
                add(stats.episodes.toString() to R.string.social_stat_episodes)
                stats.manga?.let { add(it.toString() to R.string.social_stat_manga) }
                stats.chapters?.let { add(it.toString() to R.string.social_stat_chapters) }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.forEach { (value, label) ->
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(value, style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PeopleButtons(onOpenPeople: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { onOpenPeople(false) }, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.social_following))
        }
        FilledTonalButton(onClick = { onOpenPeople(true) }, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.social_followers))
        }
    }
}
