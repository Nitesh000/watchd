package app.watchd.feature.social

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.watchd.R
import app.watchd.core.data.social.Activity
import app.watchd.core.data.social.ActivityMedia
import app.watchd.core.data.social.SocialUser
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.icon.Symbols
import coil3.compose.AsyncImage

/** One person's stories: their activity from the last day, oldest first, the way it's played. */
data class StoryGroup(val user: SocialUser, val slides: List<Activity>) {
    fun unseen(seen: Set<Long>) = slides.any { it.id !in seen }

    /** Where to start: the first slide not seen yet, or the beginning when all are. */
    fun startIndex(seen: Set<Long>) = slides.indexOfFirst { it.id !in seen }.coerceAtLeast(0)
}

/**
 * Groups [activities] (any order) by person. People with something you haven't seen come first,
 * then the rest; within each, whoever posted most recently leads.
 */
internal fun groupStories(activities: List<Activity>, seen: Set<Long>): List<StoryGroup> =
    activities.groupBy { it.user.id }.values
        .map { items -> StoryGroup(items.first().user, items.sortedBy { it.createdAt }) }
        .sortedWith(
            compareByDescending<StoryGroup> { it.unseen(seen) }.thenByDescending { group ->
                group.slides.maxOf { it.createdAt }
            },
        )

private val RING = 66.dp
private val STORY_AVATAR = 58.dp
private val STORY_WIDTH = 72.dp
private const val SKELETON_STORIES = 5

/** The row of story rings above the feed. Hidden when no one you follow did anything today. */
@Composable
internal fun StoriesRow(
    groups: List<StoryGroup>?,
    seen: Set<Long>,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (groups != null && groups.isEmpty()) return
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
    ) {
        if (groups == null) {
            items(SKELETON_STORIES) { SkeletonBox(Modifier.size(RING), shape = CircleShape) }
        } else {
            itemsIndexed(groups, key = { _, group -> group.user.id }) { index, group ->
                StoryRing(group, group.unseen(seen), onClick = { onOpen(index) })
            }
        }
    }
}

@Composable
private fun StoryRing(group: StoryGroup, unseen: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ring = if (unseen) {
        Modifier.border(
            3.dp,
            Brush.sweepGradient(listOf(colors.primary, colors.tertiary, colors.secondary, colors.primary)),
            CircleShape,
        )
    } else {
        Modifier.border(1.dp, colors.outlineVariant, CircleShape)
    }
    Column(
        Modifier.width(STORY_WIDTH).clip(MaterialTheme.shapes.medium).clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(RING).then(ring), contentAlignment = Alignment.Center) {
            Avatar(group.user.avatarUrl, group.user.name, size = STORY_AVATAR)
        }
        Text(
            group.user.name,
            style = MaterialTheme.typography.labelSmall,
            color = if (unseen) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
}

private const val SLIDE_MS = 5_000
private const val TAP_BACK_FRACTION = 0.3f
private val DISMISS_DRAG = 120.dp
private val POSTER_WIDTH = 190.dp

/** What to do from a story slide. */
internal class StoryActions(
    val onSeen: (Long) -> Unit,
    val onLike: (Long) -> Unit,
    val onOpenMedia: (ActivityMedia) -> Unit,
    val onOpenActivity: (Long) -> Unit,
    val onOpenUser: (SocialUser) -> Unit,
)

/**
 * Full-screen stories, starting at [startGroup]. Each slide plays for a few seconds; tap the right
 * side for the next, the left for the previous, hold to pause, swipe down or press back to close.
 * After a person's last slide it moves on to the next person.
 */
@Composable
internal fun StoryViewer(
    groups: List<StoryGroup>,
    startGroup: Int,
    seen: Set<Long>,
    actions: StoryActions,
    onDismiss: () -> Unit,
) {
    var groupIndex by rememberSaveable { mutableIntStateOf(startGroup.coerceIn(0, groups.lastIndex)) }
    var slideIndex by rememberSaveable { mutableIntStateOf(groups[groupIndex].startIndex(seen)) }
    val group = groups[groupIndex.coerceIn(0, groups.lastIndex)]
    val slide = group.slides[slideIndex.coerceIn(0, group.slides.lastIndex)]
    val dismiss by rememberUpdatedState(onDismiss)
    fun next() {
        when {
            slideIndex < group.slides.lastIndex -> slideIndex++
            groupIndex < groups.lastIndex -> {
                groupIndex++
                slideIndex = groups[groupIndex].startIndex(seen)
            }
            else -> dismiss()
        }
    }

    fun previous() {
        when {
            slideIndex > 0 -> slideIndex--
            groupIndex > 0 -> {
                groupIndex--
                slideIndex = groups[groupIndex].slides.lastIndex
            }
        }
    }
    var paused by remember { mutableStateOf(false) }
    val progress = remember(slide.id) { Animatable(0f) }
    val advance by rememberUpdatedState(::next)
    val back by rememberUpdatedState(::previous)
    LaunchedEffect(slide.id) { actions.onSeen(slide.id) }
    LaunchedEffect(slide.id, paused) {
        if (paused) return@LaunchedEffect
        val left = ((1f - progress.value) * SLIDE_MS).toInt()
        progress.animateTo(1f, tween(left, easing = LinearEasing))
        advance()
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val dismissPx = with(LocalDensity.current) { DISMISS_DRAG.toPx() }
        Box(
            Modifier.fillMaxSize().background(Color.Black)
                .pointerInput(Unit) {
                    var dragged = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dragged = 0f },
                        onDragEnd = { if (dragged > dismissPx) dismiss() },
                        onVerticalDrag = { _, amount -> dragged += amount },
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            paused = true
                            tryAwaitRelease()
                            paused = false
                        },
                        onTap = { offset -> if (offset.x < size.width * TAP_BACK_FRACTION) back() else advance() },
                    )
                },
        ) {
            StoryPage(slide, group.slides.size, slideIndex, progress.value, actions, onDismiss)
        }
    }
}

/** One slide: its backdrop, the progress bars, who posted it, the content and like/reply. */
@Composable
internal fun StoryPage(
    slide: Activity,
    count: Int,
    index: Int,
    progress: Float,
    actions: StoryActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        SlideBackground(slide)
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            ProgressBars(count, index, progress)
            StoryHeader(slide, onOpenUser = { actions.onOpenUser(slide.user) }, onClose = onClose)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                SlideContent(slide, onOpenMedia = actions.onOpenMedia)
            }
            StoryFooter(
                slide,
                onLike = { actions.onLike(slide.id) },
                onReply = { actions.onOpenActivity(slide.id) },
            )
        }
    }
}

@Composable
private fun SlideBackground(slide: Activity, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val banner = slide.media?.bannerUrl
    val cover = slide.media?.coverUrl
    Box(modifier.fillMaxSize()) {
        if (banner != null) {
            // The title's banner art fills the slide: barely softened, so it reads as the scene,
            // with the poster on top.
            AsyncImage(
                model = banner,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.7f,
                modifier = Modifier.fillMaxSize().blur(BANNER_BLUR),
            )
        } else if (cover != null) {
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.55f,
                modifier = Modifier.fillMaxSize().blur(COVER_BLUR),
            )
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(listOf(colors.primaryContainer, colors.tertiaryContainer)),
                ),
            )
        }
        // Darker at the top and bottom, so the white header and buttons read on any backdrop.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.5f),
                    SCRIM_TOP to Color.Transparent,
                    SCRIM_BOTTOM to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.6f),
                ),
            ),
        )
    }
}

private val BANNER_BLUR = 6.dp
private val COVER_BLUR = 32.dp
private const val SCRIM_TOP = 0.2f
private const val SCRIM_BOTTOM = 0.8f

@Composable
private fun ProgressBars(count: Int, current: Int, progress: Float) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { index ->
            val fill = when {
                index < current -> 1f
                index == current -> progress
                else -> 0f
            }
            Box(
                Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.3f)),
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(Color.White))
            }
        }
    }
}

@Composable
private fun StoryHeader(slide: Activity, onOpenUser: () -> Unit, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(onClick = onOpenUser, shape = CircleShape, color = Color.Transparent) {
            Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(slide.user.avatarUrl, slide.user.name, size = 36.dp)
                Column(Modifier.padding(start = 10.dp)) {
                    Text(
                        slide.user.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1,
                    )
                    Text(
                        relativeTime(slide.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
            Icon(Symbols.Close, stringResource(R.string.story_close), tint = Color.White)
        }
    }
}

@Composable
private fun SlideContent(slide: Activity, onOpenMedia: (ActivityMedia) -> Unit) {
    val media = slide.media
    if (media != null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = MaterialTheme.shapes.extraLarge, shadowElevation = 8.dp, color = Color.Black) {
                AsyncImage(
                    model = media.coverUrl,
                    contentDescription = media.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.width(POSTER_WIDTH).aspectRatio(2f / 3f),
                )
            }
            Text(
                activityVerb(slide),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
            )
            Text(
                media.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            FilledTonalButton(onClick = { onOpenMedia(media) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(if (media.manga) R.string.story_open_manga else R.string.story_open_anime))
            }
        }
    } else {
        Text(
            slide.text.orEmpty(),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            textAlign = TextAlign.Center,
            maxLines = 14,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
    }
}

@Composable
private fun StoryFooter(slide: Activity, onLike: () -> Unit, onReply: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onLike, shapes = ButtonDefaults.shapes()) {
            Icon(
                if (slide.liked) Symbols.FavoriteFilled else Symbols.Favorite,
                contentDescription = stringResource(if (slide.liked) R.string.social_unlike else R.string.social_like),
                tint = if (slide.liked) MaterialTheme.colorScheme.error else Color.White,
            )
            Text("  ${slide.likes}", color = Color.White)
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onReply, shapes = ButtonDefaults.shapes()) {
            Icon(Symbols.Reply, contentDescription = null, tint = Color.White)
            Text(
                "  " + if (slide.replies == 0) {
                    stringResource(R.string.story_reply)
                } else {
                    pluralStringResource(R.plurals.story_replies, slide.replies, slide.replies)
                },
                color = Color.White,
            )
        }
    }
}
