package app.watchd.feature.title

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonGroupMenuState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.component.GenrePills
import app.watchd.core.designsystem.component.POSTER_ASPECT_RATIO
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.WatchSource
import app.watchd.core.designsystem.component.WatchSourceRow
import app.watchd.core.designsystem.component.claimedSharedKey
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.headerKey
import app.watchd.core.designsystem.component.posterKey
import app.watchd.core.designsystem.component.providerSearchUrl
import app.watchd.core.designsystem.component.sharedElementModifier
import app.watchd.core.designsystem.component.sharedHeader
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.theme.LocalMotionLevel
import app.watchd.core.designsystem.theme.pressExpansion
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.model.Person
import app.watchd.core.model.RatingDistribution
import app.watchd.core.model.TitleDetails
import app.watchd.core.model.Video
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.quickTarget
import coil3.compose.AsyncImage
import java.util.Locale

private val HERO_HEIGHT = 300.dp
private val HERO_POSTER_WIDTH = 120.dp
private val POSTER_OVERLAP = 72.dp
private const val OVERVIEW_COLLAPSED_LINES = 4
private const val MINUTES_PER_HOUR = 60

@Composable
internal fun TitleHero(
    type: MediaType,
    tmdbId: Long,
    title: String,
    posterUrl: String?,
    backdropUrl: String?,
    details: TitleDetails?,
) {
    val background = MaterialTheme.colorScheme.surface
    val header = sharedHeader(claimedSharedKey(headerKey(type.name, tmdbId)))
    Column {
        Box(
            header.bounds.fillMaxWidth().height(HERO_HEIGHT),
        ) {
            if (backdropUrl != null) {
                AsyncImage(
                    model = backdropUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh))
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.4f to Color.Transparent, 1f to background),
                ),
            )
        }
        Row(
            Modifier.padding(horizontal = 16.dp).offset(y = -POSTER_OVERLAP),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                shadowElevation = 6.dp,
                modifier = header.above.width(HERO_POSTER_WIDTH).aspectRatio(POSTER_ASPECT_RATIO),
            ) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = sharedElementModifier(claimedSharedKey(posterKey(type.name, tmdbId)))
                        .fillMaxSize()
                        .clip(MaterialTheme.shapes.large),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (details != null) {
                    Text(
                        text = metaLine(details),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    details.rating?.let { rating ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Symbols.StarFilled,
                                null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = String.format(currentLocale(), "%.1f", rating),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "TMDB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp - POSTER_OVERLAP))
    }
}

@Composable
private fun metaLine(details: TitleDetails): String {
    val parts = mutableListOf<String>()
    details.year?.let(parts::add)
    details.runtimeMinutes?.takeIf { it > 0 }?.let { m ->
        parts += if (m >= MINUTES_PER_HOUR) {
            stringResource(R.string.title_runtime_hm, m / MINUTES_PER_HOUR, m % MINUTES_PER_HOUR)
        } else {
            stringResource(R.string.title_runtime_m, m)
        }
    }
    if (details.type == MediaType.Tv && details.seasons.isNotEmpty()) {
        val count = details.seasons.count { it.number > 0 }
        parts += pluralStringResource(R.plurals.title_seasons, count, count)
    }
    return parts.joinToString(" · ")
}

/** The show-level "mark series watched" action: [watched] is true once every aired episode is. */
internal class SeriesAction(val watched: Boolean, val onMark: () -> Unit)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TitleActions(
    details: TitleDetails,
    signedIn: Boolean,
    onWatchlist: Boolean,
    busy: Boolean,
    onToggleWatchlist: () -> Unit,
    onTick: (() -> Unit)?,
    series: SeriesAction? = null,
) {
    if (!signedIn) return
    // Taller, rounded-rectangle buttons side by side, so they read as actions, not as the pill tags below.
    // A ButtonGroup: the pressed button widens and its neighbours squeeze (Expressive).
    ButtonGroup(
        overflowIndicator = { menu -> ButtonGroupDefaults.OverflowIndicator(menu) },
        expandedRatio = LocalMotionLevel.current.pressExpansion,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        val watchlist = @Composable {
            Icon(
                if (onWatchlist) Symbols.BookmarkAddedFilled else Symbols.BookmarkAdd,
                contentDescription = null,
            )
            Spacer(Modifier.width(8.dp))
            ActionLabel(stringResource(if (onWatchlist) R.string.title_on_watchlist else R.string.title_add_watchlist))
        }
        customItem(
            buttonGroupContent = {
                val interaction = remember { MutableInteractionSource() }
                val size = Modifier.weight(1f).animateWidth(interaction).heightIn(min = ActionButtonHeight)
                if (onWatchlist) {
                    FilledTonalButton(
                        shapes = actionButtonShapes(),
                        contentPadding = ActionButtonPadding,
                        onClick = onToggleWatchlist,
                        enabled = !busy,
                        interactionSource = interaction,
                        modifier = size,
                    ) { watchlist() }
                } else {
                    Button(
                        shapes = actionButtonShapes(),
                        onClick = onToggleWatchlist,
                        enabled = !busy,
                        contentPadding = ActionButtonPadding,
                        interactionSource = interaction,
                        modifier = size,
                    ) { watchlist() }
                }
            },
            menuContent = { menu -> MenuAction(stringResource(R.string.title_add_watchlist), onToggleWatchlist, menu) },
        )
        if (onTick != null) {
            customItem(
                buttonGroupContent = {
                    val interaction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        shapes = actionButtonShapes(),
                        onClick = onTick,
                        enabled = !busy,
                        contentPadding = ActionButtonPadding,
                        interactionSource = interaction,
                        modifier = Modifier.weight(1f).animateWidth(interaction).heightIn(min = ActionButtonHeight),
                    ) {
                        Icon(Symbols.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        ActionLabel(stringResource(R.string.title_watched))
                    }
                },
                menuContent = { menu -> MenuAction(stringResource(R.string.title_watched), onTick, menu) },
            )
        }
        if (series != null) {
            customItem(
                buttonGroupContent = {
                    val interaction = remember { MutableInteractionSource() }
                    SeriesWatchedButton(
                        series.watched,
                        busy,
                        details.title,
                        series.onMark,
                        Modifier.weight(1f).animateWidth(interaction),
                        interaction,
                    )
                },
                menuContent = { menu -> MenuAction(stringResource(R.string.title_watched), series.onMark, menu) },
            )
        }
    }
}

@Composable
private fun MenuAction(label: String, onClick: () -> Unit, menu: ButtonGroupMenuState) {
    DropdownMenuItem(
        text = { Text(label) },
        onClick = {
            onClick()
            menu.dismiss()
        },
    )
}

/** The title page's action buttons: 56 dp, rounded rectangles that squash a little when pressed. */
internal val ActionButtonHeight = 56.dp
internal val ActionButtonPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)

@Composable
internal fun actionButtonShapes() =
    ButtonDefaults.shapes(shape = MaterialTheme.shapes.large, pressedShape = MaterialTheme.shapes.small)

@Composable
internal fun ActionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

internal fun LazyListScope.titleSections(
    details: TitleDetails,
    ratings: RatingDistribution?,
    onOpenTitle: (MediaItem) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenSeason: (Int) -> Unit,
    onOpenPerson: (Person) -> Unit = {},
    currentSeason: Int? = null,
    myRating: Int? = null,
    onRate: (Int) -> Unit = {},
) {
    if (details.genres.isNotEmpty()) item(key = "genres") { Genres(details.genres) }
    if (details.overview != null || details.tagline != null) item(key = "overview") { Overview(details) }
    // Order: description, seasons, (trailers, where to watch), ratings, cast, more like this; comments follow.
    if (details.type == MediaType.Tv && details.seasons.isNotEmpty()) {
        item(key = "seasons") { Seasons(details, onOpenSeason, currentSeason) }
    }
    if (details.videos.isNotEmpty()) item(key = "videos") { Videos(details.videos, onOpenUrl) }
    details.providers?.takeUnless { it.isEmpty }?.let { providers ->
        item(key = "providers") { WhereToWatch(providers, details.title, onOpenUrl) }
    }
    ratings?.takeIf { it.votes > 0 }?.let { item(key = "ratings") { RatingGraph(it) } }
    myRating?.let { item(key = "my-rating") { YourRating(it, onRate) } }
    if (details.cast.isNotEmpty()) item(key = "cast") { Cast(details.cast, onOpenPerson) }
    if (details.similar.isNotEmpty()) item(key = "similar") { Similar(details.similar, onOpenTitle) }
}

internal fun LazyListScope.attribution() {
    item(key = "attribution") {
        Text(
            text = stringResource(R.string.title_attribution),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun Genres(genres: List<String>) {
    GenrePills(genres, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
}

@Composable
private fun Overview(details: TitleDetails) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clickable {
            expanded = !expanded
        }.padding(horizontal = 16.dp, vertical = 8.dp).animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        details.tagline?.let {
            Text(
                it,
                style = MaterialTheme.typography.titleSmall,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        details.overview?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = if (expanded) Int.MAX_VALUE else OVERVIEW_COLLAPSED_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WhereToWatch(
    providers: app.watchd.core.model.WatchProviders,
    title: String,
    onOpenUrl: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(stringResource(R.string.title_where_to_watch))
        listOf(
            R.string.providers_stream to providers.stream,
            R.string.providers_free to providers.free,
            R.string.providers_rent to providers.rent,
            R.string.providers_buy to providers.buy,
        ).filter { it.second.isNotEmpty() }.forEach { (label, list) ->
            WatchSourceRow(
                sources = list.map { provider ->
                    WatchSource(
                        key = "$label-${provider.id}",
                        name = provider.name,
                        url = providerSearchUrl(provider.name, title),
                        logoUrl = provider.logoUrl,
                    )
                },
                onOpenUrl = onOpenUrl,
                label = stringResource(label),
            )
        }
        Text(
            text = stringResource(
                R.string.providers_justwatch,
                Locale.Builder().setRegion(providers.country).build().displayCountry,
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
internal fun RatingGraph(ratings: RatingDistribution) {
    Column {
        SectionHeader(stringResource(R.string.title_ratings))
        Row(
            Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = String.format(currentLocale(), "%.1f", ratings.average),
                    style = MaterialTheme.typography.displaySmall,
                )
                Text(
                    text = pluralStringResource(R.plurals.title_votes, ratings.votes, ratings.votes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Trakt",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                Modifier.weight(1f).height(RATING_GRAPH_HEIGHT),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                ratings.counts.forEachIndexed { index, count ->
                    val fraction = if (ratings.max == 0) 0f else count.toFloat() / ratings.max
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(fraction.coerceAtLeast(MIN_BAR_FRACTION) * BAR_AREA_FRACTION)
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(
                                        alpha =
                                        BAR_MIN_ALPHA + (1 - BAR_MIN_ALPHA) * fraction,
                                    ),
                                ),
                        )
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }
                }
            }
        }
    }
}

private val RATING_GRAPH_HEIGHT = 120.dp
private const val MIN_BAR_FRACTION = 0.02f
private const val BAR_AREA_FRACTION = 0.8f
private const val BAR_MIN_ALPHA = 0.35f

@Composable
private fun Videos(videos: List<Video>, onOpenUrl: (String) -> Unit) {
    Column {
        SectionHeader(stringResource(R.string.title_videos))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(videos, key = { it.youtubeKey }) { video ->
                Column(Modifier.width(VIDEO_WIDTH)) {
                    Surface(onClick = { onOpenUrl(video.url) }, shape = MaterialTheme.shapes.large) {
                        Box(contentAlignment = Alignment.Center) {
                            AsyncImage(
                                model = video.thumbnailUrl,
                                contentDescription = video.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().aspectRatio(VIDEO_ASPECT),
                            )
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                                Icon(
                                    Symbols.PlayArrowFilled,
                                    contentDescription = null,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }
                    }
                    // Two lines always: every trailer card is the same height, so the content
                    // below doesn't jump while you swipe.
                    Text(
                        text = video.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}

private val CARD_INSET = 6.dp
private val VIDEO_WIDTH = 240.dp
private const val VIDEO_ASPECT = 16f / 9f

@Composable
private fun Cast(cast: List<Person>, onOpen: (Person) -> Unit) {
    Column {
        SectionHeader(stringResource(R.string.title_cast))
        // Cards carry 6 dp of padding inside their pressed highlight, so the row spacing is trimmed to match.
        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            items(cast, key = { it.id }) { person ->
                Column(
                    // The pressed highlight is rounded; the padding inside it keeps long names clear of its corners.
                    Modifier
                        .width(CAST_WIDTH + CARD_INSET * 2)
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onOpen(person) }
                        .padding(start = CARD_INSET, end = CARD_INSET, top = CARD_INSET, bottom = CARD_INSET * 2),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(CAST_WIDTH),
                    ) {
                        AsyncImage(
                            model = person.profileUrl,
                            contentDescription = person.name,
                            contentScale = ContentScale.Crop,
                        )
                    }
                    // Fixed lines (name 2, role 1, even when empty): every card is the same
                    // height, so the content below doesn't jump while you swipe.
                    Text(
                        person.name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = person.role.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        minLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private val CAST_WIDTH = 84.dp

@Composable
private fun Seasons(details: TitleDetails, onOpenSeason: (Int) -> Unit, currentSeason: Int?) {
    val listState = rememberLazyListState()
    // Open on the season you're watching rather than at Specials / Season 1.
    LaunchedEffect(currentSeason, details.seasons) {
        val index = details.seasons.indexOfFirst { it.number == currentSeason }
        if (index > 0) listState.animateScrollToItem(index)
    }
    Column {
        SectionHeader(stringResource(R.string.title_seasons))
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(details.seasons, key = { it.number }) { season ->
                PosterCard(
                    title = season.name,
                    posterUrl = season.posterUrl ?: details.posterUrl,
                    subtitle = if (season.number == currentSeason) {
                        stringResource(R.string.title_season_current)
                    } else {
                        pluralStringResource(R.plurals.title_episodes, season.episodeCount, season.episodeCount)
                    },
                    onClick = { onOpenSeason(season.number) },
                    modifier = Modifier.width(SIMILAR_WIDTH),
                )
            }
        }
    }
}

@Composable
private fun Similar(items: List<MediaItem>, onOpenTitle: (MediaItem) -> Unit) {
    Column {
        SectionHeader(stringResource(R.string.title_more_like_this))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { "${it.type}-${it.tmdbId}" }) { item ->
                val shared = sharedPoster(posterKey(item.type.name, item.tmdbId), "similar")
                PosterCard(
                    title = item.title,
                    posterUrl = item.posterUrl,
                    subtitle = item.year,
                    onClick = { shared.click { onOpenTitle(item) } },
                    onLongClick = LocalQuickActions.current.let { quick -> { quick(item.quickTarget()) } },
                    imageModifier = shared.modifier,
                    modifier = Modifier.width(SIMILAR_WIDTH),
                )
            }
        }
    }
}

private val SIMILAR_WIDTH = 112.dp

@Composable
internal fun TitleBodySkeleton() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkeletonBox(Modifier.width(220.dp).height(40.dp), MaterialTheme.shapes.extraLarge)
        SkeletonBox(Modifier.fillMaxWidth().height(16.dp), MaterialTheme.shapes.small)
        SkeletonBox(Modifier.fillMaxWidth().height(16.dp), MaterialTheme.shapes.small)
        SkeletonBox(Modifier.fillMaxWidth(0.6f).height(16.dp), MaterialTheme.shapes.small)
        SkeletonBox(Modifier.fillMaxWidth().height(120.dp), MaterialTheme.shapes.large)
    }
}
