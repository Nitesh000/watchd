package app.watchd.feature.section

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.CatalogItem
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.catalogCells
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.AnimeCharacter
import app.watchd.core.model.AnimeRef
import app.watchd.core.model.Company
import app.watchd.core.model.CompanyKind
import app.watchd.core.model.MediaItem
import app.watchd.core.model.Person
import app.watchd.core.model.SeasonSummary
import app.watchd.core.model.Video
import app.watchd.feature.anime.humanize
import app.watchd.feature.credits.CompanyLogo
import app.watchd.feature.credits.companyIcon
import app.watchd.feature.credits.roleLabel
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.QuickTarget
import app.watchd.feature.quick.quickTarget
import app.watchd.feature.title.openUrl
import coil3.compose.AsyncImage

/** Where a row's items lead. */
class SectionActions(
    val onOpenTitle: (MediaItem) -> Unit = {},
    val onOpenAnime: (AnimeRef) -> Unit = {},
    val onOpenPerson: (Person) -> Unit = {},
    val onOpenCompany: (Company) -> Unit = {},
    val onOpenSeason: (Int) -> Unit = {},
    val onOpenVoiceActor: (AnimeCharacter) -> Unit = {},
)

/** One row of a title, anime or manga page in full, as a vertical list or grid. */
@Composable
fun SectionScreen(
    onBack: () -> Unit,
    actions: SectionActions,
    modifier: Modifier = Modifier,
    viewModel: SectionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = rememberHeaderScrollBehavior()
    val source = state.source
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            BrowseTopBar(
                title = stringResource(state.section.label(source)),
                onBack = onBack,
                scrollBehavior = scrollBehavior,
                below = {
                    Text(
                        state.route.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    )
                },
            )
        },
    ) { padding ->
        val grid = state.section.isPosterGrid
        LazyVerticalGrid(
            columns = if (grid) catalogCells() else GridCells.Fixed(1),
            contentPadding = PaddingValues(
                start = if (grid) ScreenGutter - 4.dp else 0.dp,
                end = if (grid) ScreenGutter - 4.dp else 0.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 32.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (grid) 16.dp else 4.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                source != null -> sectionItems(state.section, source, actions)
                state.loading -> items(SKELETON_ROWS) { RowSkeleton() }
                else -> item(span = { GridItemSpan(maxLineSpan) }) { ErrorState(state.error, viewModel::load) }
            }
        }
    }
}

private val DetailSection.isPosterGrid: Boolean
    get() = this == DetailSection.Similar || this == DetailSection.Relations || this == DetailSection.Recommendations

private fun DetailSection.label(source: SectionSource?): Int = when (this) {
    DetailSection.Videos -> R.string.title_videos
    DetailSection.Cast -> R.string.title_cast
    DetailSection.Crew -> R.string.credits_made_by
    DetailSection.Studios -> {
        val companies = when (source) {
            is SectionSource.Title -> source.details.companies
            is SectionSource.Anime -> source.details.companies
            null -> emptyList()
        }
        if (companies.any {
                it.kind == CompanyKind.TmdbNetwork
            }
        ) {
            R.string.credits_studios_networks
        } else {
            R.string.credits_studios
        }
    }
    DetailSection.Seasons -> R.string.title_seasons
    DetailSection.Similar -> R.string.title_more_like_this
    DetailSection.Characters -> R.string.anime_characters
    DetailSection.Relations -> R.string.anime_relations
    DetailSection.Recommendations -> R.string.anime_recommendations
}

@Suppress("CyclomaticComplexMethod")
private fun LazyGridScope.sectionItems(section: DetailSection, source: SectionSource, actions: SectionActions) {
    val title = (source as? SectionSource.Title)?.details
    val anime = (source as? SectionSource.Anime)?.details
    when (section) {
        DetailSection.Videos -> items(title?.videos.orEmpty(), key = { it.youtubeKey }) { VideoRow(it) }
        DetailSection.Cast -> people(title?.cast.orEmpty(), actions.onOpenPerson)
        DetailSection.Crew -> people(title?.crew ?: anime?.credits.orEmpty(), actions.onOpenPerson)
        DetailSection.Studios -> items(
            title?.companies ?: anime?.companies.orEmpty(),
            key = { "${it.kind}-${it.id}" },
        ) { CompanyRow(it, actions.onOpenCompany) }
        DetailSection.Seasons -> items(title?.seasons.orEmpty(), key = { it.number }) { season ->
            SeasonRow(season, title?.posterUrl, actions.onOpenSeason)
        }
        DetailSection.Similar -> items(title?.similar.orEmpty(), key = { "${it.type}-${it.tmdbId}" }) { item ->
            val quick = LocalQuickActions.current
            CatalogItem(
                title = item.title,
                posterUrl = item.posterUrl,
                subtitle = item.year,
                onClick = { actions.onOpenTitle(item) },
                onLongClick = { quick(item.quickTarget()) },
            )
        }
        DetailSection.Characters -> items(anime?.characters.orEmpty(), key = { it.id }) { character ->
            CharacterRow(character, actions.onOpenVoiceActor)
        }
        DetailSection.Relations -> refs(anime?.relations.orEmpty(), actions.onOpenAnime)
        DetailSection.Recommendations -> refs(anime?.recommendations.orEmpty(), actions.onOpenAnime)
    }
}

private fun LazyGridScope.people(people: List<Person>, onOpen: (Person) -> Unit) {
    // Crew can list one person twice (director and writer): the key keeps both.
    items(people, key = { "${it.id}-${it.role}" }) { person ->
        ListRow(
            onClick = { onOpen(person) },
            leading = { RoundImage(person.profileUrl, AVATAR) },
            headline = person.name,
            supporting = person.role,
        )
    }
}

private fun LazyGridScope.refs(refs: List<AnimeRef>, onOpen: (AnimeRef) -> Unit) {
    items(refs, key = { it.id }) { ref ->
        val quick = LocalQuickActions.current
        CatalogItem(
            title = ref.title,
            posterUrl = ref.coverUrl,
            subtitle = ref.relation?.let(::humanize) ?: ref.format?.let(::humanize),
            onClick = { onOpen(ref) },
            onLongClick = { quick(QuickTarget.Anime(ref.id, ref.title, ref.coverUrl)) },
        )
    }
}

@Composable
private fun VideoRow(video: Video) {
    val context = LocalContext.current
    Column(Modifier.padding(horizontal = ScreenGutter, vertical = 8.dp)) {
        Surface(onClick = { openUrl(context, video.url) }, shape = MaterialTheme.shapes.extraLarge) {
            Box(contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(VIDEO_ASPECT),
                )
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(Symbols.PlayArrowFilled, contentDescription = null, modifier = Modifier.padding(12.dp))
                }
            }
        }
        Text(
            video.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
        Text(
            video.type,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CompanyRow(company: Company, onOpen: (Company) -> Unit) {
    ListRow(
        onClick = { onOpen(company) },
        leading = {
            CompanyLogo(
                company.logoUrl,
                companyIcon(company.kind, company.role),
                Modifier.size(LOGO_WIDTH, LOGO_HEIGHT),
            )
        },
        headline = company.name,
        supporting = stringResource(company.roleLabel()),
    )
}

@Composable
private fun SeasonRow(season: SeasonSummary, showPoster: String?, onOpen: (Int) -> Unit) {
    val episodes = pluralStringResource(R.plurals.title_episodes, season.episodeCount, season.episodeCount)
    ListRow(
        onClick = { onOpen(season.number) },
        leading = {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(width = 56.dp, height = 84.dp),
            ) {
                AsyncImage(season.posterUrl ?: showPoster, contentDescription = null, contentScale = ContentScale.Crop)
            }
        },
        headline = season.name,
        supporting = listOfNotNull(episodes, season.airDate?.take(YEAR_LENGTH)).joinToString(" · "),
    )
}

@Composable
private fun CharacterRow(character: AnimeCharacter, onOpenVoiceActor: (AnimeCharacter) -> Unit) {
    ListRow(
        onClick = { onOpenVoiceActor(character) }.takeIf { character.voiceActorId != null },
        leading = { RoundImage(character.imageUrl, AVATAR) },
        headline = character.name,
        supporting = character.role?.let(::humanize)?.replaceFirstChar { it.uppercase() },
        trailing = character.voiceActor?.let { actor ->
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        actor,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp).fillMaxWidth(VOICE_SHARE),
                    )
                    RoundImage(character.voiceActorImageUrl, VOICE_AVATAR)
                }
            }
        },
    )
}

/** A rounded, pressable row: picture, name and a line under it, and an optional end. */
@Composable
private fun ListRow(
    onClick: (() -> Unit)?,
    leading: @Composable () -> Unit,
    headline: String,
    supporting: String?,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenGutter - 8.dp)
            .clip(MaterialTheme.shapes.large)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            Text(
                headline,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            supporting?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
private fun RoundImage(url: String?, size: androidx.compose.ui.unit.Dp) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(size),
    ) {
        AsyncImage(url, contentDescription = null, contentScale = ContentScale.Crop)
    }
}

@Composable
private fun RowSkeleton() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkeletonBox(Modifier.size(AVATAR), CircleShape)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SkeletonBox(Modifier.fillMaxWidth(SKELETON_NAME).height(16.dp))
            SkeletonBox(Modifier.fillMaxWidth(SKELETON_ROLE).height(12.dp))
        }
    }
}

private val AVATAR = 56.dp
private val VOICE_AVATAR = 44.dp
private val LOGO_WIDTH = 72.dp
private val LOGO_HEIGHT = 40.dp
private const val VIDEO_ASPECT = 16f / 9f
private const val VOICE_SHARE = 0.45f
private const val YEAR_LENGTH = 4
private const val SKELETON_ROWS = 8
private const val SKELETON_NAME = 0.5f
private const val SKELETON_ROLE = 0.3f
