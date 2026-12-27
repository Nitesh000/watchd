package app.watchd.feature.title

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.component.DetailActionGroup
import app.watchd.core.designsystem.component.DetailToggle
import app.watchd.core.designsystem.component.ExpandableText
import app.watchd.core.designsystem.component.GenrePills
import app.watchd.core.designsystem.component.POSTER_ASPECT_RATIO
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.SectionHeading
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.WatchSource
import app.watchd.core.designsystem.component.WatchSourceRow
import app.watchd.core.designsystem.component.claimedSharedKey
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.headerKey
import app.watchd.core.designsystem.component.posterKey
import app.watchd.core.designsystem.component.providerSearchUrl
import app.watchd.core.designsystem.component.pullUp
import app.watchd.core.designsystem.component.sharedElementModifier
import app.watchd.core.designsystem.component.sharedHeader
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.Company
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.model.Person
import app.watchd.core.model.RatingDistribution
import app.watchd.core.model.TitleDetails
import app.watchd.core.model.Video
import app.watchd.feature.credits.MadeBy
import app.watchd.feature.credits.ReportSubject
import app.watchd.feature.credits.tmdbTitleEditUrl
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.quickTarget
import app.watchd.feature.section.DetailSection
import app.watchd.feature.video.TrailerRow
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
            Modifier.padding(horizontal = 16.dp).pullUp(POSTER_OVERLAP),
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
        Spacer(Modifier.height(16.dp))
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

/**
 * Marking watched: a movie, or a whole show ([watched] once every aired episode is). [onUnmark]
 * takes it off your history again, for a mistaken tap.
 */
internal class WatchedAction(val watched: Boolean, val onMark: () -> Unit, val onUnmark: () -> Unit)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TitleActions(
    details: TitleDetails,
    signedIn: Boolean,
    onWatchlist: Boolean,
    busy: Boolean,
    onToggleWatchlist: () -> Unit,
    watched: WatchedAction?,
) {
    if (!signedIn) return
    // One connected Expressive group, the same on movie, show, anime and manga pages.
    val items = buildList<@Composable (ToggleButtonShapes, Modifier) -> Unit> {
        add { shapes, modifier ->
            DetailToggle(
                label = stringResource(if (onWatchlist) R.string.title_on_watchlist else R.string.title_add_watchlist),
                icon = Symbols.BookmarkAdd,
                checkedIcon = Symbols.BookmarkAddedFilled,
                checked = onWatchlist,
                onClick = onToggleWatchlist,
                enabled = !busy,
                shapes = shapes,
                modifier = modifier,
            )
        }
        if (watched != null && details.type == MediaType.Movie) {
            add { shapes, modifier -> MovieWatchedButton(watched, busy, details.title, shapes, modifier) }
        }
        if (watched != null && details.type == MediaType.Tv) {
            add { shapes, modifier ->
                SeriesWatchedButton(
                    watched.watched,
                    busy,
                    details.title,
                    watched.onMark,
                    shapes,
                    modifier,
                    onUnmark = watched.onUnmark,
                )
            }
        }
    }
    DetailActionGroup(items, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
}

internal fun LazyListScope.titleSections(
    details: TitleDetails,
    ratings: RatingDistribution?,
    onOpenTitle: (MediaItem) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenSeason: (Int) -> Unit,
    onOpenPerson: (Person) -> Unit = {},
    onOpenCompany: (Company) -> Unit = {},
    onOpenGenre: (type: MediaType, id: Int, name: String) -> Unit = { _, _, _ -> },
    showCredits: Boolean = true,
    currentSeason: Int? = null,
    myRating: Int? = null,
    onRate: (Int) -> Unit = {},
    /** Opens a long row (cast, trailers…) in full; its arrow shows once the row is long enough. */
    onSeeAll: ((DetailSection) -> Unit)? = null,
) {
    val seeAll = { section: DetailSection, count: Int ->
        onSeeAll?.takeIf { section.worthOpening(count) }?.let { open -> { open(section) } }
    }
    if (details.genres.isNotEmpty()) item(key = "genres") { Genres(details, onOpenGenre) }
    if (details.overview != null || details.tagline != null) item(key = "overview") { Overview(details) }
    // Order: description, seasons, (trailers, where to watch), ratings, cast, more like this; comments follow.
    if (details.type == MediaType.Tv && details.seasons.isNotEmpty()) {
        item(key = "seasons") {
            Seasons(details, onOpenSeason, currentSeason, seeAll(DetailSection.Seasons, details.seasons.size))
        }
    }
    if (details.videos.isNotEmpty()) {
        item(key = "videos") { Videos(details.videos, onOpenUrl, seeAll(DetailSection.Videos, details.videos.size)) }
    }
    details.providers?.takeUnless { it.isEmpty }?.let { providers ->
        item(key = "providers") { WhereToWatch(providers, details.title, onOpenUrl) }
    }
    ratings?.takeIf { it.votes > 0 }?.let { item(key = "ratings") { RatingGraph(it) } }
    myRating?.let { item(key = "my-rating") { YourRating(it, onRate) } }
    peopleSections(details, onOpenPerson, onOpenCompany, showCredits, seeAll)
    if (details.similar.isNotEmpty()) {
        item(key = "similar") {
            Similar(details.similar, onOpenTitle, seeAll(DetailSection.Similar, details.similar.size))
        }
    }
}

/** Cast, then who made it. */
private fun LazyListScope.peopleSections(
    details: TitleDetails,
    onOpenPerson: (Person) -> Unit,
    onOpenCompany: (Company) -> Unit,
    showCredits: Boolean,
    seeAll: (DetailSection, Int) -> (() -> Unit)?,
) {
    if (details.cast.isNotEmpty()) {
        item(key = "cast") { Cast(details.cast, onOpenPerson, seeAll(DetailSection.Cast, details.cast.size)) }
    }
    if (showCredits && (details.crew.isNotEmpty() || details.companies.isNotEmpty())) {
        item(key = "made-by") {
            MadeBy(
                details.crew,
                details.companies,
                onOpenPerson,
                onOpenCompany,
                report = ReportSubject(
                    details.title,
                    R.string.report_source_tmdb,
                    tmdbTitleEditUrl(details.tmdbId, details.type == MediaType.Movie),
                ),
                onSeeAllPeople = seeAll(DetailSection.Crew, details.crew.size),
                onSeeAllCompanies = seeAll(DetailSection.Studios, details.companies.size),
            )
        }
    }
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
private fun Genres(details: TitleDetails, onOpenGenre: (type: MediaType, id: Int, name: String) -> Unit) {
    GenrePills(
        details.genres,
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        onClick = if (details.genreIds.size == details.genres.size) {
            { name -> onOpenGenre(details.type, details.genreIds[details.genres.indexOf(name)], name) }
        } else {
            null
        },
    )
}

@Composable
private fun Overview(details: TitleDetails) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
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
            ExpandableText(it, collapsedLines = OVERVIEW_COLLAPSED_LINES, style = MaterialTheme.typography.bodyLarge)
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
private fun Videos(videos: List<Video>, onOpenUrl: (String) -> Unit, onSeeAll: (() -> Unit)?) {
    Column {
        SectionHeading(stringResource(R.string.title_videos), onSeeAll = onSeeAll)
        TrailerRow(videos, onOpenUrl)
    }
}

private val CARD_INSET = 6.dp

@Composable
private fun Cast(cast: List<Person>, onOpen: (Person) -> Unit, onSeeAll: (() -> Unit)?) {
    Column {
        SectionHeading(stringResource(R.string.title_cast), onSeeAll = onSeeAll)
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
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = person.role.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        minLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private val CAST_WIDTH = 84.dp

@Composable
private fun Seasons(
    details: TitleDetails,
    onOpenSeason: (Int) -> Unit,
    currentSeason: Int?,
    onSeeAll: (() -> Unit)?,
) {
    val listState = rememberLazyListState()
    // Open on the season you're watching rather than at Specials / Season 1.
    LaunchedEffect(currentSeason, details.seasons) {
        val index = details.seasons.indexOfFirst { it.number == currentSeason }
        if (index > 0) listState.animateScrollToItem(index)
    }
    Column {
        SectionHeading(stringResource(R.string.title_seasons), onSeeAll = onSeeAll)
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
private fun Similar(items: List<MediaItem>, onOpenTitle: (MediaItem) -> Unit, onSeeAll: (() -> Unit)?) {
    Column {
        SectionHeading(stringResource(R.string.title_more_like_this), onSeeAll = onSeeAll)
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
