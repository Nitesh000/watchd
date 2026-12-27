package app.watchd.feature.anime

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.common.Countdown
import app.watchd.core.data.animemap.AnimeMapping
import app.watchd.core.designsystem.component.DetailActionGroup
import app.watchd.core.designsystem.component.DetailButton
import app.watchd.core.designsystem.component.ExpandableText
import app.watchd.core.designsystem.component.GenrePills
import app.watchd.core.designsystem.component.POSTER_ASPECT_RATIO
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.SectionHeading
import app.watchd.core.designsystem.component.TagMeter
import app.watchd.core.designsystem.component.WatchSource
import app.watchd.core.designsystem.component.WatchSourceRow
import app.watchd.core.designsystem.component.animeCoverKey
import app.watchd.core.designsystem.component.claimedSharedKey
import app.watchd.core.designsystem.component.countdownLabel
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.headerKey
import app.watchd.core.designsystem.component.pullUp
import app.watchd.core.designsystem.component.sharedElementModifier
import app.watchd.core.designsystem.component.sharedHeader
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.AnimeCharacter
import app.watchd.core.model.AnimeDetails
import app.watchd.core.model.AnimeLink
import app.watchd.core.model.AnimeRef
import app.watchd.core.model.AnimeReview
import app.watchd.core.model.AnimeTag
import app.watchd.core.model.Company
import app.watchd.core.model.Person
import app.watchd.core.model.RecommendationVote
import app.watchd.core.model.Video
import app.watchd.feature.credits.MadeBy
import app.watchd.feature.credits.ReportSubject
import app.watchd.feature.credits.aniListEditUrl
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.QuickTarget
import app.watchd.feature.review.WriteReviewButton
import app.watchd.feature.section.DetailSection
import app.watchd.feature.video.TrailerRow
import coil3.compose.AsyncImage
import java.text.NumberFormat
import java.time.Instant
import kotlinx.coroutines.delay

private val HERO_HEIGHT = 240.dp
private val COVER_WIDTH = 120.dp
private val COVER_OVERLAP = 72.dp
private val CHARACTER_WIDTH = 84.dp
private val CHARACTER_INSET = 6.dp
private val REF_WIDTH = 112.dp
private val HEART_SIZE = 30.dp
private const val HEART_REST_SCALE = 0.9f
private val VOTE_BUTTON = 36.dp
private val REVIEW_WIDTH = 280.dp
private val GRAPH_HEIGHT = 120.dp
private val STATUS_BAR_HEIGHT = 12.dp
private const val DESCRIPTION_COLLAPSED_LINES = 5
private const val MIN_BAR_FRACTION = 0.02f
private const val BAR_AREA_FRACTION = 0.8f
private const val BAR_MIN_ALPHA = 0.35f
private const val SCORE_STEP = 10
private const val TICK_MS = 60_000L
private const val SCORE_SCALE = 10f
private const val REVIEW_LINES = 4

/** AniList enums such as TV_SHORT or SIDE_STORY, as "TV short" and "Side story". */
internal fun humanize(value: String): String = value.lowercase().replace('_', ' ')
    .replaceFirstChar { it.uppercase() }
    .replace("Tv", "TV").replace("Ova", "OVA").replace("Ona", "ONA")

@Composable
internal fun AnimeHero(aniListId: Long, title: String, coverUrl: String?, details: AnimeDetails?) {
    val background = MaterialTheme.colorScheme.surface
    val header = sharedHeader(claimedSharedKey(headerKey("anime", aniListId)))
    Column {
        Box(
            header.bounds.fillMaxWidth().height(HERO_HEIGHT),
        ) {
            val banner = details?.bannerUrl
            if (banner != null) {
                AsyncImage(banner, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh))
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to background)))
        }
        Row(
            Modifier.padding(horizontal = 16.dp).pullUp(COVER_OVERLAP),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                shadowElevation = 6.dp,
                modifier = header.above.width(COVER_WIDTH).aspectRatio(POSTER_ASPECT_RATIO),
            ) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = sharedElementModifier(
                        claimedSharedKey(animeCoverKey(aniListId)),
                    ).fillMaxSize().clip(MaterialTheme.shapes.large),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                details?.romaji?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (details != null) HeroMeta(details)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ColumnScope.HeroMeta(details: AnimeDetails) {
    val parts = buildList {
        details.format?.let { add(humanize(it)) }
        (details.seasonYear ?: details.startYear)?.let { add(it.toString()) }
        details.episodes?.let { add(pluralStringResource(R.plurals.anime_episode_count, it, it)) }
        details.chapters?.let { add(pluralStringResource(R.plurals.manga_chapter_count, it, it)) }
        details.volumes?.let { add(pluralStringResource(R.plurals.manga_volume_count, it, it)) }
        details.durationMinutes?.let { add(pluralStringResource(R.plurals.anime_minutes, it, it)) }
    }
    Text(
        parts.joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    (details.studio ?: details.authors.takeIf { it.isNotEmpty() }?.joinToString(", "))?.let {
        Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
    details.score?.let { score ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Symbols.StarFilled, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text("%.1f".format(currentLocale(), score / SCORE_SCALE), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(R.string.anime_score_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun AnimeActions(
    mapping: AnimeMapping?,
    mappingChecked: Boolean,
    onEpisodes: (AnimeMapping) -> Unit,
    onDiscuss: () -> Unit,
    manga: Boolean = false,
) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // The same connected group as movie and show pages.
        val items = buildList<@Composable (ToggleButtonShapes, Modifier) -> Unit> {
            // Episodes come from the Trakt mapping, which only anime have.
            if (!manga) {
                add { shapes, modifier ->
                    DetailButton(
                        stringResource(R.string.anime_open_episodes),
                        Symbols.Tv,
                        onClick = { mapping?.let(onEpisodes) },
                        shapes = shapes,
                        modifier = modifier,
                        enabled = mapping != null,
                    )
                }
            }
            add { shapes, modifier ->
                DetailButton(stringResource(R.string.anime_discuss), Symbols.Forum, onDiscuss, shapes, modifier)
            }
        }
        DetailActionGroup(items)
        if (!manga && mappingChecked && mapping == null) {
            Text(
                stringResource(R.string.anime_no_mapping),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** What's next, genres, the description and the trailer. */
private fun LazyListScope.overviewSections(
    details: AnimeDetails,
    onOpenUrl: (String) -> Unit,
    onOpenGenre: (String) -> Unit,
) {
    val next = details.nextAiringAt
    val nextEpisode = details.nextEpisode
    if (next != null && nextEpisode != null) item(key = "next") { NextEpisode(nextEpisode, next) }
    if (details.genres.isNotEmpty()) item(key = "genres") { Genres(details.genres, onOpenGenre) }
    details.description?.let { item(key = "description") { Description(it) } }
    details.trailer?.let { item(key = "trailer") { Trailer(it, details.title, onOpenUrl) } }
}

internal fun LazyListScope.animeSections(
    details: AnimeDetails,
    showSpoilerTags: Boolean,
    onToggleSpoilerTags: () -> Unit,
    onOpenAnime: (AnimeRef) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenVoiceActor: (AnimeCharacter) -> Unit = {},
    onOpenReviewer: (AnimeReview) -> Unit = {},
    onOpenTag: (String) -> Unit = {},
    onOpenReview: (Long) -> Unit = {},
    onOpenStaff: (Person) -> Unit = {},
    onOpenCompany: (Company) -> Unit = {},
    showCredits: Boolean = true,
    /** Signed in to AniList: write a review of this title. */
    onWriteReview: (() -> Unit)? = null,
    /** Signed in to AniList: heart characters and vote on recommendations. */
    onToggleFavourite: ((AnimeCharacter) -> Unit)? = null,
    onRateRecommendation: ((AnimeRef, Boolean) -> Unit)? = null,
    /** Opens a long row (characters, recommendations…) in full. */
    onSeeAll: ((DetailSection) -> Unit)? = null,
) {
    val seeAll = { section: DetailSection, count: Int ->
        onSeeAll?.takeIf { section.worthOpening(count) }?.let { open -> { open(section) } }
    }
    overviewSections(details, onOpenUrl, onOpenGenre)
    statSections(details, showSpoilerTags, onToggleSpoilerTags, onOpenUrl, onOpenTag)
    peopleSections(details, showCredits, onOpenVoiceActor, onToggleFavourite, onOpenStaff, onOpenCompany, seeAll)
    if (details.relations.isNotEmpty()) {
        item(key = "relations") {
            Refs(
                stringResource(R.string.anime_relations),
                details.relations,
                onOpenAnime,
                seeAll(DetailSection.Relations, details.relations.size),
            )
        }
    }
    if (details.recommendations.isNotEmpty()) {
        item(key = "recommendations") {
            Recommendations(
                details.recommendations,
                onOpenAnime,
                onRateRecommendation,
                seeAll(DetailSection.Recommendations, details.recommendations.size),
            )
        }
    }
    if (details.reviews.isNotEmpty() || onWriteReview != null) {
        item(key = "reviews") { Reviews(details.reviews, onOpenReview, onOpenReviewer, onWriteReview) }
    }
    item(key = "attribution") {
        Column(Modifier.padding(16.dp)) {
            details.siteUrl?.let { url ->
                TextButton(shapes = ButtonDefaults.shapes(), onClick = { onOpenUrl(url) }) {
                    Text(stringResource(R.string.anime_open_anilist))
                    Spacer(Modifier.width(4.dp))
                    Icon(Symbols.OpenInNew, null, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                stringResource(R.string.anime_attribution),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Trailer(trailer: Video, title: String, onOpenUrl: (String) -> Unit) {
    Column {
        SectionHeader(stringResource(R.string.anime_trailer))
        TrailerRow(listOf(trailer.copy(name = stringResource(R.string.anime_trailer_name, title))), onOpenUrl)
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun NextEpisode(episode: Int, at: Instant) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(at) {
        while (true) {
            delay(TICK_MS)
            now = Instant.now()
        }
    }
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
    ) {
        Text(
            stringResource(R.string.anime_next_episode_long, episode, countdownLabel(Countdown.between(now, at))),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun Genres(genres: List<String>, onOpenGenre: (String) -> Unit) {
    GenrePills(genres, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), onClick = onOpenGenre)
}

@Composable
private fun Description(text: String) {
    ExpandableText(
        text,
        collapsedLines = DESCRIPTION_COLLAPSED_LINES,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
internal fun Streaming(links: List<AnimeLink>, onOpenUrl: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(stringResource(R.string.anime_where_to_watch))
        // The same chips as movie and show pages; AniList's white site glyphs sit on the site's colour.
        WatchSourceRow(
            sources = links.map { link ->
                WatchSource(
                    key = link.url,
                    name = link.site,
                    url = link.url,
                    glyphUrl = link.iconUrl,
                    glyphColor = link.color?.let(::parseHexColor),
                )
            },
            onOpenUrl = onOpenUrl,
        )
    }
}

private fun parseHexColor(hex: String): Color? =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrNull()

@Composable
private fun ScoreGraph(buckets: List<Int>) {
    val max = buckets.max()
    Column(Modifier.padding(horizontal = 16.dp)) {
        SectionHeader(stringResource(R.string.anime_score_distribution))
        Row(
            Modifier.fillMaxWidth().height(GRAPH_HEIGHT),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            buckets.forEachIndexed { index, count ->
                val fraction = if (max == 0) 0f else count.toFloat() / max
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
                        text = "${(index + 1) * SCORE_STEP}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBar(distribution: Map<String, Int>) {
    val order = listOf("CURRENT", "PLANNING", "COMPLETED", "PAUSED", "DROPPED")
    val entries = order.mapNotNull { key -> distribution[key]?.takeIf { it > 0 }?.let { key to it } }
    val total = entries.sumOf { it.second }.coerceAtLeast(1)
    val colors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.outline,
        MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(stringResource(R.string.anime_status_distribution))
        Row(Modifier.fillMaxWidth().height(STATUS_BAR_HEIGHT).clip(CircleShape)) {
            entries.forEach { (key, count) ->
                Box(Modifier.weight(count.toFloat() / total).fillMaxHeight().background(colors[order.indexOf(key)]))
            }
        }
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            entries.forEach { (key, count) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(colors[order.indexOf(key)]))
                    Text("${statusLabel(key)} · $count", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun statusLabel(key: String): String = stringResource(
    when (key) {
        "CURRENT" -> R.string.anime_list_current
        "PLANNING" -> R.string.anime_list_planning
        "COMPLETED" -> R.string.anime_list_completed
        "PAUSED" -> R.string.anime_list_paused
        else -> R.string.anime_list_dropped
    },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tags(
    tags: List<AnimeTag>,
    showSpoilers: Boolean,
    onToggleSpoilers: () -> Unit,
    onOpenTag: (String) -> Unit,
) {
    val visible = tags.filter { showSpoilers || !it.spoiler }
    Column {
        SectionHeader(stringResource(R.string.anime_tags))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp).animateContentSize(),
        ) {
            visible.forEach { tag ->
                TagMeter(tag.name, tag.rank, tag.spoiler, category = tag.category, onClick = { onOpenTag(tag.name) })
            }
        }
        if (tags.any { it.spoiler }) {
            FilterChip(
                selected = showSpoilers,
                onClick = onToggleSpoilers,
                label = {
                    Text(
                        stringResource(
                            if (showSpoilers) R.string.anime_hide_spoiler_tags else R.string.anime_show_spoiler_tags,
                        ),
                    )
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun Characters(
    characters: List<AnimeCharacter>,
    onOpen: (AnimeCharacter) -> Unit,
    onToggleFavourite: ((AnimeCharacter) -> Unit)?,
    onSeeAll: (() -> Unit)?,
) {
    Column {
        SectionHeading(stringResource(R.string.anime_characters), onSeeAll = onSeeAll)
        // Cards carry 6 dp of padding inside their pressed highlight, so the row spacing is trimmed to match.
        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            items(characters, key = { it.id }) { character -> CharacterCard(character, onOpen, onToggleFavourite) }
        }
    }
}

@Composable
private fun CharacterCard(
    character: AnimeCharacter,
    onOpen: (AnimeCharacter) -> Unit,
    onToggleFavourite: ((AnimeCharacter) -> Unit)?,
) {
    // Tapping a character opens their voice actor's page, when AniList lists one.
    val clickable = if (character.voiceActorId != null) {
        Modifier.clip(MaterialTheme.shapes.medium).clickable { onOpen(character) }
    } else {
        Modifier
    }
    // The padding sits inside the rounded pressed highlight, so long names stay clear of its corners.
    Column(
        Modifier
            .width(CHARACTER_WIDTH + CHARACTER_INSET * 2)
            .then(clickable)
            .padding(
                start = CHARACTER_INSET,
                end = CHARACTER_INSET,
                top = CHARACTER_INSET,
                bottom = CHARACTER_INSET * 2,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(CHARACTER_WIDTH),
            ) {
                AsyncImage(character.imageUrl, character.name, contentScale = ContentScale.Crop)
            }
            character.voiceActorImageUrl?.let { url ->
                Surface(
                    shape = CircleShape,
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(CHARACTER_WIDTH / 2.5f).align(Alignment.BottomEnd),
                ) {
                    AsyncImage(url, character.voiceActor, contentScale = ContentScale.Crop)
                }
            }
            onToggleFavourite?.let { toggle ->
                HeartBadge(character, { toggle(character) }, Modifier.align(Alignment.TopEnd))
            }
        }
        // Fixed lines (name 2, voice actor 1, even when empty): every card in the row is the
        // same height, so the content below doesn't jump while you swipe.
        Text(
            character.name,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            character.voiceActor.orEmpty(),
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

/** A small heart on a character's portrait: filled once you've favourited them on AniList. */
@Composable
private fun HeartBadge(character: AnimeCharacter, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val on = character.favourite
    val scale by animateFloatAsState(
        if (on) 1f else HEART_REST_SCALE,
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "heart",
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = 2.dp,
        modifier = modifier.size(HEART_SIZE).graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    ) {
        Icon(
            if (on) Symbols.FavoriteFilled else Symbols.Favorite,
            contentDescription = stringResource(
                if (on) R.string.anime_unheart_character else R.string.anime_heart_character,
                character.name,
            ),
            modifier = Modifier.padding(6.dp),
        )
    }
}

/** Recommendations, each with AniList's vote total and up/down buttons when signed in. */
@Composable
private fun Recommendations(
    refs: List<AnimeRef>,
    onOpen: (AnimeRef) -> Unit,
    onRate: ((AnimeRef, Boolean) -> Unit)?,
    onSeeAll: (() -> Unit)?,
) {
    val title = stringResource(R.string.anime_recommendations)
    Column {
        SectionHeading(title, onSeeAll = onSeeAll)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(refs, key = { it.id }) { ref ->
                Column(Modifier.width(REF_WIDTH)) {
                    RefCard(ref, title, onOpen)
                    ref.vote?.let { VoteRow(ref, it, onRate) }
                }
            }
        }
    }
}

@Composable
private fun VoteRow(ref: AnimeRef, vote: RecommendationVote, onRate: ((AnimeRef, Boolean) -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        VoteButton(up = true, on = vote.mine > 0, enabled = onRate != null) { onRate?.invoke(ref, true) }
        Text(
            NumberFormat.getIntegerInstance(currentLocale()).format(vote.rating),
            style = MaterialTheme.typography.labelLarge,
            color = when {
                vote.mine > 0 -> MaterialTheme.colorScheme.primary
                vote.mine < 0 -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
        )
        VoteButton(up = false, on = vote.mine < 0, enabled = onRate != null) { onRate?.invoke(ref, false) }
    }
}

@Composable
private fun VoteButton(up: Boolean, on: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val icon = when {
        up && on -> Symbols.ThumbUpFilled
        up -> Symbols.ThumbUp
        on -> Symbols.ThumbDownFilled
        else -> Symbols.ThumbDown
    }
    IconButton(
        onClick = onClick,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
        modifier = Modifier.size(VOTE_BUTTON),
    ) {
        Icon(
            icon,
            contentDescription = stringResource(if (up) R.string.anime_rec_up else R.string.anime_rec_down),
            tint = when {
                on && up -> MaterialTheme.colorScheme.primary
                on -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun RefCard(ref: AnimeRef, section: String, onOpen: (AnimeRef) -> Unit, modifier: Modifier = Modifier) {
    val shared = sharedPoster(animeCoverKey(ref.id), section)
    PosterCard(
        title = ref.title,
        posterUrl = ref.coverUrl,
        subtitle = ref.relation?.let(::humanize) ?: ref.format?.let(::humanize),
        onClick = { shared.click { onOpen(ref) } },
        onLongClick = LocalQuickActions.current.let { quick ->
            { quick(QuickTarget.Anime(ref.id, ref.title, ref.coverUrl)) }
        },
        imageModifier = shared.modifier,
        modifier = modifier,
    )
}

@Composable
private fun Refs(title: String, refs: List<AnimeRef>, onOpen: (AnimeRef) -> Unit, onSeeAll: (() -> Unit)?) {
    Column {
        SectionHeading(title, onSeeAll = onSeeAll)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(refs, key = { it.id }) { ref -> RefCard(ref, title, onOpen, Modifier.width(REF_WIDTH)) }
        }
    }
}

@Composable
private fun Reviews(
    reviews: List<AnimeReview>,
    onOpenReview: (Long) -> Unit,
    onOpenReviewer: (AnimeReview) -> Unit,
    onWriteReview: (() -> Unit)?,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) { SectionHeader(stringResource(R.string.anime_reviews)) }
            onWriteReview?.let { WriteReviewButton(it, Modifier.padding(end = 8.dp, top = 12.dp)) }
        }
        if (reviews.isNotEmpty()) ReviewRow(reviews, onOpenReview, onOpenReviewer)
    }
}

@Composable
private fun ReviewRow(reviews: List<AnimeReview>, onOpenReview: (Long) -> Unit, onOpenReviewer: (AnimeReview) -> Unit) {
    Column {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(reviews, key = { it.id }) { review -> ReviewCard(review, onOpenReview, onOpenReviewer) }
        }
    }
}

@Composable
private fun ReviewCard(review: AnimeReview, onOpenReview: (Long) -> Unit, onOpenReviewer: (AnimeReview) -> Unit) {
    Card(
        onClick = { onOpenReview(review.id) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.width(REVIEW_WIDTH),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // The reviewer opens their profile; the rest of the card opens the review.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.clip(CircleShape).clickable { onOpenReviewer(review) }.padding(end = 8.dp),
            ) {
                AsyncImage(review.authorAvatar, null, modifier = Modifier.size(24.dp).clip(CircleShape))
                Text(
                    review.author.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                review.score?.let {
                    Text(stringResource(R.string.anime_review_score, it), style = MaterialTheme.typography.labelLarge)
                }
            }
            Text(
                review.summary,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = REVIEW_LINES,
                // Same height for every review card in the row.
                minLines = REVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Symbols.ThumbUp,
                    null,
                    tint = if (review.mine > 0) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    modifier = Modifier.size(14.dp),
                )
                Text("${review.upVotes}", style = MaterialTheme.typography.labelMedium)
                Icon(
                    Symbols.ThumbDown,
                    null,
                    tint = if (review.mine < 0) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    modifier = Modifier.size(14.dp),
                )
                Text("${review.downVotes}", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun LazyListScope.statSections(
    details: AnimeDetails,
    showSpoilerTags: Boolean,
    onToggleSpoilerTags: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenTag: (String) -> Unit,
) {
    if (details.streamingLinks.isNotEmpty()) item(key = "streaming") { Streaming(details.streamingLinks, onOpenUrl) }
    if (details.scoreDistribution.any { it > 0 }) item(key = "scores") { ScoreGraph(details.scoreDistribution) }
    if (details.statusDistribution.isNotEmpty()) item(key = "status") { StatusBar(details.statusDistribution) }
    if (details.tags.isNotEmpty()) {
        item(key = "tags") {
            Tags(details.tags, showSpoilerTags, onToggleSpoilerTags, onOpenTag)
        }
    }
}

@Suppress("LongParameterList")
private fun LazyListScope.peopleSections(
    details: AnimeDetails,
    showCredits: Boolean,
    onOpenVoiceActor: (AnimeCharacter) -> Unit,
    onToggleFavourite: ((AnimeCharacter) -> Unit)?,
    onOpenStaff: (Person) -> Unit,
    onOpenCompany: (Company) -> Unit,
    seeAll: (DetailSection, Int) -> (() -> Unit)?,
) {
    if (details.characters.isNotEmpty()) {
        item(key = "characters") {
            Characters(
                details.characters,
                onOpenVoiceActor,
                onToggleFavourite,
                seeAll(DetailSection.Characters, details.characters.size),
            )
        }
    }
    if (showCredits && (details.credits.isNotEmpty() || details.companies.isNotEmpty())) {
        item(key = "made-by") {
            MadeBy(
                details.credits,
                details.companies,
                onOpenStaff,
                onOpenCompany,
                report = ReportSubject(details.title, R.string.report_source_anilist, aniListEditUrl(details.id)),
                onSeeAllPeople = seeAll(DetailSection.Crew, details.credits.size),
                onSeeAllCompanies = seeAll(DetailSection.Studios, details.companies.size),
            )
        }
    }
}
