package app.watchd.feature.movies

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.media.DiscoverFilters
import app.watchd.core.data.media.Keyword
import app.watchd.core.data.media.Monetization
import app.watchd.core.data.media.StreamingService
import app.watchd.core.data.media.TvKind
import app.watchd.core.data.media.TvStatus
import app.watchd.core.designsystem.component.ChoiceChip
import app.watchd.core.designsystem.component.FilterSection
import app.watchd.core.designsystem.component.MatchToggle
import app.watchd.core.designsystem.component.RangeFilter
import app.watchd.core.designsystem.component.TriState
import app.watchd.core.designsystem.component.TriStateChip
import app.watchd.core.designsystem.component.WatchdSearchField
import app.watchd.core.designsystem.component.compactCount
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.minutesRange
import app.watchd.core.designsystem.component.yearsRange
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.MediaType
import coil3.compose.AsyncImage
import java.util.Locale

/** What the advanced TMDB sections show beyond the filters themselves. */
data class TmdbAdvancedState(
    val services: List<StreamingService>,
    val keywordQuery: String,
    val suggestions: List<Keyword>,
    val currentYear: Int,
)

/** What the advanced TMDB sections can change; the browse view model implements it. */
interface TmdbFilterActions {
    fun setKeywordQuery(value: String)
    fun addKeyword(keyword: Keyword)
    fun cycleKeyword(keyword: Keyword)
    fun setRuntime(min: Int?, max: Int?)
    fun setMinVotes(votes: Int?)
    fun setYears(from: Int?, to: Int?)
    fun toggleService(id: Int)
    fun toggleMonetization(value: Monetization)
    fun toggleTvStatus(value: TvStatus)
    fun toggleTvKind(value: TvKind)
    fun setAnyKeyword(any: Boolean)
}

/** Everything TMDB's discover endpoint honours beyond the basic filters. */
@Composable
@Suppress("LongMethod")
internal fun MediaAdvancedSections(filters: DiscoverFilters, state: TmdbAdvancedState, actions: TmdbFilterActions) {
    val tv = filters.type == MediaType.Tv
    KeywordPicker(filters, state, actions)
    if (state.services.isNotEmpty()) ServicePicker(filters, state.services, actions)
    FilterSection(stringResource(R.string.filter_monetization)) {
        Monetization.entries.forEach { value ->
            ChoiceChip(stringResource(value.label()), value in filters.monetization, {
                actions.toggleMonetization(value)
            })
        }
    }
    RangeFilter(
        title = stringResource(if (tv) R.string.filter_episode_runtime else R.string.filter_runtime),
        min = filters.runtimeMin,
        max = filters.runtimeMax,
        bounds = 0..if (tv) MAX_EPISODE_RUNTIME else MAX_RUNTIME,
        step = RUNTIME_STEP,
        label = { min, max -> minutesRange(min, max) },
        onChange = actions::setRuntime,
    )
    RangeFilter(
        title = stringResource(R.string.filter_years),
        min = filters.yearFrom,
        max = filters.yearTo,
        bounds = FIRST_YEAR..state.currentYear + 1,
        step = 1,
        label = { from, to -> yearsRange(from, to) },
        onChange = actions::setYears,
    )
    FilterSection(stringResource(R.string.filter_min_votes)) {
        ChoiceChip(stringResource(R.string.filter_any), filters.minVotes == null, { actions.setMinVotes(null) })
        MIN_VOTES.forEach { votes ->
            ChoiceChip(
                stringResource(R.string.votes_at_least, compactCount(votes)),
                filters.minVotes == votes,
                { actions.setMinVotes(votes) },
            )
        }
    }
    if (tv) {
        FilterSection(stringResource(R.string.filter_tv_status)) {
            TvStatus.entries.forEach { value ->
                ChoiceChip(stringResource(value.label()), value in filters.tvStatus, { actions.toggleTvStatus(value) })
            }
        }
        FilterSection(stringResource(R.string.filter_tv_kind)) {
            TvKind.entries.forEach { value ->
                ChoiceChip(stringResource(value.label()), value in filters.tvKinds, { actions.toggleTvKind(value) })
            }
        }
    }
}

/** TMDB has tens of thousands of keywords, so they're searched, not listed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeywordPicker(filters: DiscoverFilters, state: TmdbAdvancedState, actions: TmdbFilterActions) {
    val chosen = filters.keywords + filters.excludedKeywords
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(stringResource(R.string.filter_keywords_tristate))
        WatchdSearchField(
            query = state.keywordQuery,
            onQueryChange = actions::setKeywordQuery,
            placeholder = stringResource(R.string.filter_keywords_search),
        )
        val suggestions = state.suggestions.filter { it !in chosen }
        if (chosen.isNotEmpty() || suggestions.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                filters.keywords.forEach { TriStateChip(it.name, TriState.Included, { actions.cycleKeyword(it) }) }
                filters.excludedKeywords.forEach {
                    TriStateChip(it.name, TriState.Excluded, { actions.cycleKeyword(it) })
                }
                suggestions.forEach { keyword ->
                    TriStateChip(keyword.name, TriState.Off, { actions.addKeyword(keyword) }, icon = {
                        Icon(
                            Symbols.Add,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize),
                        )
                    })
                }
            }
        }
        if (filters.keywords.size > 1) MatchToggle(filters.anyKeyword, actions::setAnyKeyword)
        if (chosen.isEmpty()) {
            Text(
                stringResource(R.string.filter_keywords_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Services with their logos, most-watched first; tap twice to leave one out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServicePicker(filters: DiscoverFilters, services: List<StreamingService>, actions: TmdbFilterActions) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val chosen = services.filter { it.id in filters.providers || it.id in filters.excludedProviders }
    val rest = services.filterNot { it in chosen }
    val visible = if (showAll) rest else rest.take(SERVICES_SHOWN)
    val region = Locale.Builder().setRegion(filters.region).build().getDisplayCountry(currentLocale())
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.filter_streaming))
        Text(
            stringResource(R.string.filter_streaming_region, region),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (chosen + visible).forEach { service ->
                val state = when (service.id) {
                    in filters.providers -> TriState.Included
                    in filters.excludedProviders -> TriState.Excluded
                    else -> TriState.Off
                }
                val logo = service.logoUrl
                TriStateChip(
                    service.name,
                    state,
                    { actions.toggleService(service.id) },
                    icon = logo?.let {
                        {
                            AsyncImage(
                                model = it,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize).clip(CircleShape),
                            )
                        }
                    },
                )
            }
        }
        if (rest.size > visible.size) {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = { showAll = true }) {
                Text(stringResource(R.string.filter_show_all, rest.size))
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
    )
}

@StringRes
private fun Monetization.label(): Int = when (this) {
    Monetization.Subscription -> R.string.monetization_subscription
    Monetization.Free -> R.string.monetization_free
    Monetization.Ads -> R.string.monetization_ads
    Monetization.Rent -> R.string.monetization_rent
    Monetization.Buy -> R.string.monetization_buy
}

@StringRes
private fun TvStatus.label(): Int = when (this) {
    TvStatus.Returning -> R.string.tv_status_returning
    TvStatus.Planned -> R.string.tv_status_planned
    TvStatus.InProduction -> R.string.tv_status_in_production
    TvStatus.Ended -> R.string.tv_status_ended
    TvStatus.Cancelled -> R.string.tv_status_cancelled
    TvStatus.Pilot -> R.string.tv_status_pilot
}

@StringRes
private fun TvKind.label(): Int = when (this) {
    TvKind.Documentary -> R.string.tv_kind_documentary
    TvKind.News -> R.string.tv_kind_news
    TvKind.Miniseries -> R.string.tv_kind_miniseries
    TvKind.Reality -> R.string.tv_kind_reality
    TvKind.Scripted -> R.string.tv_kind_scripted
    TvKind.TalkShow -> R.string.tv_kind_talk
    TvKind.Video -> R.string.tv_kind_video
}

private const val MAX_RUNTIME = 240
private const val MAX_EPISODE_RUNTIME = 90
private const val RUNTIME_STEP = 10
private const val FIRST_YEAR = 1920
private const val SERVICES_SHOWN = 16
private val MIN_VOTES = listOf(100, 1_000, 5_000, 20_000)

/** The advanced TMDB sections with sample picks, for screenshot tests. */
@Composable
internal fun MediaAdvancedPreview(services: List<StreamingService>, modifier: Modifier = Modifier) {
    val filters = DiscoverFilters(
        type = MediaType.Tv,
        keywords = setOf(Keyword(1, "time travel"), Keyword(6, "parallel universe")),
        anyKeyword = true,
        excludedKeywords = setOf(Keyword(2, "zombie")),
        providers = setOf(services.first().id),
        excludedProviders = setOf(services[1].id),
        runtimeMin = 20,
        runtimeMax = 60,
        yearFrom = 2010,
        tvStatus = setOf(TvStatus.Returning),
    )
    val state = TmdbAdvancedState(
        services = services,
        keywordQuery = "time",
        suggestions = listOf(Keyword(3, "time loop"), Keyword(4, "time machine"), Keyword(5, "timeline")),
        currentYear = 2026,
    )
    val actions = object : TmdbFilterActions {
        override fun setKeywordQuery(value: String) = Unit
        override fun addKeyword(keyword: Keyword) = Unit
        override fun cycleKeyword(keyword: Keyword) = Unit
        override fun setRuntime(min: Int?, max: Int?) = Unit
        override fun setMinVotes(votes: Int?) = Unit
        override fun setYears(from: Int?, to: Int?) = Unit
        override fun toggleService(id: Int) = Unit
        override fun toggleMonetization(value: Monetization) = Unit
        override fun toggleTvStatus(value: TvStatus) = Unit
        override fun toggleTvKind(value: TvKind) = Unit
        override fun setAnyKeyword(any: Boolean) = Unit
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        app.watchd.core.designsystem.component.AdvancedFilters(
            count = filters.advancedCount,
            summary = stringResource(R.string.filter_advanced_tmdb),
        ) {
            MediaAdvancedSections(filters, state, actions)
        }
    }
}
