package app.watchd.feature.person

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.person.CreditGroup
import app.watchd.core.data.person.CreditTarget
import app.watchd.core.data.person.PersonCredit
import app.watchd.core.data.person.PersonDetails
import app.watchd.core.data.person.PersonSorts
import app.watchd.core.data.person.PersonSource
import app.watchd.core.designsystem.component.CatalogItem
import app.watchd.core.designsystem.component.CatalogLayout
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.ExpandableText
import app.watchd.core.designsystem.component.GlassIconButton
import app.watchd.core.designsystem.component.ListSearchField
import app.watchd.core.designsystem.component.ListToolButtons
import app.watchd.core.designsystem.component.LocalDisplayPrefs
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.POSTER_ASPECT_RATIO
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.animeCoverKey
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.posterKey
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.designsystem.component.shelf
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.WorksSort
import app.watchd.feature.credits.ReportSubject
import app.watchd.feature.credits.WrongInfoButton
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.QuickTarget
import app.watchd.navigation.PersonRoute
import coil3.compose.AsyncImage
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun PersonScreen(
    onBack: () -> Unit,
    onOpenCredit: (PersonCredit) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PersonViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PersonContent(
        state = state,
        onBack = onBack,
        onOpenCredit = onOpenCredit,
        onGroup = viewModel::selectGroup,
        onRetry = viewModel::load,
        tools = PersonListTools(viewModel::toggleSearch, viewModel::setQuery, viewModel::setSort),
        modifier = modifier,
        onToggleFavourite = viewModel::toggleFavourite.takeIf { viewModel.canVote },
    )
}

/** The person page without its view model, for previews and screenshots. */
@Composable
internal fun PersonContent(
    state: PersonUiState,
    onBack: () -> Unit,
    onOpenCredit: (PersonCredit) -> Unit,
    onGroup: (CreditGroup) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    /** Signed in to AniList, on an AniList person: hearts them. */
    onToggleFavourite: (() -> Unit)? = null,
    tools: PersonListTools = PersonListTools(),
) {
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        PullToReload(onRefresh = onRetry, dataKey = state, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                val details = state.details
                when {
                    details != null -> PersonList(state, details, onOpenCredit, onGroup, tools)
                    state.loading -> PersonSkeleton(state)
                    else -> ErrorState(state.error, onRetry, Modifier.align(Alignment.Center))
                }
                GlassIconButton(
                    Symbols.ArrowBack,
                    stringResource(R.string.action_back),
                    onBack,
                    Modifier.statusBarsPadding().padding(start = 12.dp, top = 8.dp),
                )
                val favourite = state.details?.favourite
                if (favourite != null && onToggleFavourite != null) {
                    GlassIconButton(
                        if (favourite) Symbols.FavoriteFilled else Symbols.Favorite,
                        stringResource(if (favourite) R.string.person_unheart else R.string.person_heart),
                        onToggleFavourite,
                        Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 12.dp, top = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonList(
    state: PersonUiState,
    details: PersonDetails,
    onOpenCredit: (PersonCredit) -> Unit,
    onGroup: (CreditGroup) -> Unit,
    tools: PersonListTools,
) {
    val prefs = LocalDisplayPrefs.current
    val columns = when {
        prefs.layout == CatalogLayout.List -> 1
        prefs.gridColumns > 0 -> prefs.gridColumns
        else -> GRID_COLUMNS
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 32.dp), modifier = Modifier.fillMaxSize()) {
        item(key = "hero") { PersonHero(details, state.route.imageUrl) }
        details.bio?.let { bio -> item(key = "bio") { Bio(bio) } }
        shelf(
            key = "known-for",
            title = { stringResource(R.string.person_known_for) },
            items = details.credits[CreditGroup.KnownFor].orEmpty(),
            loading = false,
            itemKey = { it.key },
        ) { _, credit, itemModifier -> CreditCard(credit, onOpenCredit, itemModifier) }
        val selected = state.selectedGroup
        if (selected != null) {
            item(key = "groups") {
                GroupPicker(state, selected, details, onGroup, tools)
            }
            val shown = state.shownCredits
            if (shown.isEmpty()) {
                item(key = "no-match") {
                    MessageState(
                        title = stringResource(R.string.works_no_match_title),
                        body = stringResource(R.string.works_no_match_body),
                        icon = Symbols.SearchOff,
                    )
                }
            }
            creditGrid(shown, columns, onOpenCredit)
        }
        item(key = "report") {
            Box(Modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
                WrongInfoButton(personReport(details.name, state.route))
            }
        }
    }
}

private fun personReport(name: String, route: PersonRoute): ReportSubject =
    if (route.source == PersonSource.AniList.name) {
        ReportSubject(name, R.string.report_source_anilist, "https://anilist.co/edit/staff/${route.id}")
    } else {
        ReportSubject(name, R.string.report_source_tmdb, "https://www.themoviedb.org/person/${route.id}/edit")
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonHero(details: PersonDetails, fallbackImage: String?) {
    val locale = currentLocale()
    Box(Modifier.fillMaxWidth()) {
        // The portrait, blown up and faded out downwards, as the page's backdrop. The fade is an
        // alpha mask, so the app's background glow shows through instead of a hard edge.
        AsyncImage(
            model = details.imageUrl ?: fallbackImage,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.4f,
            modifier = Modifier
                .fillMaxWidth()
                .height(HERO_BACKDROP)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(listOf(Color.Black, Color.Transparent)),
                        blendMode = BlendMode.DstIn,
                    )
                },
        )
        Column(Modifier.statusBarsPadding().padding(top = 64.dp)) {
            Row(
                Modifier.padding(horizontal = ScreenGutter),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                    modifier = Modifier.width(PORTRAIT_WIDTH).aspectRatio(POSTER_ASPECT_RATIO),
                ) {
                    AsyncImage(
                        model = details.imageUrl ?: fallbackImage,
                        contentDescription = details.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Column(Modifier.weight(1f).padding(bottom = 4.dp)) {
                    details.occupation?.let {
                        Text(
                            it.uppercase(locale),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                        )
                    }
                    Text(
                        details.name,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    details.nativeName?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        pluralStringResource(R.plurals.person_credits, details.creditCount, details.creditCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            val facts = facts(details)
            if (facts.isNotEmpty()) {
                FlowRow(
                    Modifier.padding(horizontal = ScreenGutter).padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    facts.forEach { (icon, text) -> FactPill(icon, text) }
                }
            }
        }
    }
}

@Composable
private fun facts(details: PersonDetails): List<Pair<ImageVector, String>> {
    val locale = currentLocale()
    val dates = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    val born = details.born?.format(dates) ?: details.bornYear?.toString()
    return listOfNotNull(
        born?.let {
            Symbols.Cake to run {
                val age = details.age?.takeIf { details.died == null }
                if (age !=
                    null
                ) {
                    stringResource(R.string.person_born_age, it, age)
                } else {
                    stringResource(R.string.person_born, it)
                }
            }
        },
        details.died?.let { Symbols.Flower to stringResource(R.string.person_died, it.format(dates)) },
        details.from?.let { Symbols.LocationOn to stringResource(R.string.person_from, it) },
        details.activeSince?.let { Symbols.Mic to stringResource(R.string.person_active_since, it) },
        details.favourites?.takeIf { it > 0 }?.let {
            Symbols.Favorite to
                stringResource(R.string.person_favourites, NumberFormat.getIntegerInstance(locale).format(it))
        },
    )
}

@Composable
private fun FactPill(icon: ImageVector, text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Row(
            Modifier.padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun Bio(bio: String) {
    ExpandableText(
        bio,
        collapsedLines = BIO_LINES,
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenGutter).padding(top = 20.dp),
    )
}

@Composable
private fun GroupPicker(
    state: PersonUiState,
    selected: CreditGroup,
    details: PersonDetails,
    onGroup: (CreditGroup) -> Unit,
    tools: PersonListTools,
) {
    val groups = state.groups
    Column(Modifier.padding(top = 24.dp, bottom = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(start = ScreenGutter, end = ScreenGutter - 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.person_filmography),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            ListToolButtons(
                searchOpen = state.searchOpen,
                onToggleSearch = tools.onToggleSearch,
                sort = state.sort,
                sorts = PersonSorts,
                onSort = tools.onSort,
            )
        }
        ListSearchField(
            visible = state.searchOpen,
            query = state.query,
            onQueryChange = tools.onQuery,
            hint = stringResource(R.string.list_search_hint, details.name),
            modifier = Modifier.padding(horizontal = ScreenGutter),
        )
        if (groups.size > 1) {
            PillToggle(
                options = groups.map { "${it.label()} ${details.credits[it].orEmpty().size}" },
                selectedIndex = groups.indexOf(selected),
                onSelect = { onGroup(groups[it]) },
                segmentWidth = GROUP_SEGMENT,
                modifier = Modifier.padding(horizontal = ScreenGutter).padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun CreditGroup.label(): String = stringResource(
    when (this) {
        CreditGroup.KnownFor -> R.string.person_known_for
        CreditGroup.VoiceRoles -> R.string.person_voice_roles
        CreditGroup.Movies -> R.string.person_movies
        CreditGroup.Tv -> R.string.person_tv
        CreditGroup.Crew -> R.string.person_crew
        CreditGroup.StaffWork -> R.string.person_staff
    },
)

private fun LazyListScope.creditGrid(credits: List<PersonCredit>, columns: Int, onOpen: (PersonCredit) -> Unit) {
    items(credits.chunked(columns), key = { row -> row.first().key }) { row ->
        Row(
            Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            row.forEach { credit -> CreditCard(credit, onOpen, Modifier.weight(1f)) }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun CreditCard(credit: PersonCredit, onOpen: (PersonCredit) -> Unit, modifier: Modifier = Modifier) {
    val subtitle = listOfNotNull(credit.role, credit.year?.toString()).joinToString(" · ")
    val base = when (val target = credit.target) {
        is CreditTarget.Title -> posterKey(target.type.name, target.tmdbId)
        is CreditTarget.Anime -> animeCoverKey(target.aniListId)
    }
    // The same title can sit in two groups (Known for and Movies), so the card's own key is the origin.
    val shared = sharedPoster(base, credit.key)
    CatalogItem(
        title = credit.title,
        posterUrl = credit.posterUrl,
        onClick = { shared.click { onOpen(credit) } },
        onLongClick = LocalQuickActions.current.let { quick ->
            val target = when (val t = credit.target) {
                is CreditTarget.Title -> QuickTarget.Title(t.type, t.tmdbId, credit.title, credit.posterUrl)
                is CreditTarget.Anime -> QuickTarget.Anime(t.aniListId, credit.title, credit.posterUrl)
            }
            { quick(target) }
        },
        imageModifier = shared.modifier,
        subtitle = subtitle.ifEmpty { null },
        rating = credit.score,
        badge = credit.characterImageUrl?.let { url -> { CharacterFace(url, credit.role) } },
        modifier = modifier,
    )
}

/** The character's face on a voice-role poster. */
@Composable
private fun CharacterFace(url: String, name: String?) {
    Surface(
        shape = CircleShape,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface),
        shadowElevation = 2.dp,
        modifier = Modifier.size(FACE_SIZE),
    ) {
        AsyncImage(url, name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun PersonSkeleton(state: PersonUiState) {
    Column(Modifier.statusBarsPadding().padding(top = 64.dp, start = ScreenGutter, end = ScreenGutter)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Bottom) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.width(PORTRAIT_WIDTH).aspectRatio(POSTER_ASPECT_RATIO),
            ) {
                state.route.imageUrl?.let {
                    AsyncImage(
                        it,
                        state.route.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.route.name.isNotEmpty()) {
                    Text(
                        state.route.name,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                    )
                } else {
                    SkeletonBox(Modifier.fillMaxWidth().height(32.dp))
                }
                SkeletonBox(Modifier.width(96.dp).height(16.dp))
            }
        }
        repeat(BIO_LINES) { SkeletonBox(Modifier.padding(top = 12.dp).fillMaxWidth().height(14.dp)) }
        Row(Modifier.padding(top = 28.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(GRID_COLUMNS) {
                SkeletonBox(Modifier.weight(1f).aspectRatio(POSTER_ASPECT_RATIO), MaterialTheme.shapes.large)
            }
        }
    }
}

private const val GRID_COLUMNS = 3
private const val BIO_LINES = 5
private val HERO_BACKDROP = 360.dp
private val PORTRAIT_WIDTH = 132.dp
private val GROUP_SEGMENT = 112.dp
private val FACE_SIZE = 34.dp

/** What the filmography's search and sort controls do. */
internal class PersonListTools(
    val onToggleSearch: () -> Unit = {},
    val onQuery: (String) -> Unit = {},
    val onSort: (WorksSort) -> Unit = {},
)
