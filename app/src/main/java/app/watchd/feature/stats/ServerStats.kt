package app.watchd.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.component.BarChart
import app.watchd.core.network.anilist.AniStatPerson
import app.watchd.core.network.anilist.AniTypeStats
import coil3.compose.AsyncImage

private const val MINUTES_PER_DAY = 1440.0
private const val TOP_ROWS = 8
private const val YEARS_SHOWN = 25
private const val CENTURY = 100
private const val ONE_DECIMAL = "%.1f"

/** A person on a stats rail; [id] is their AniList staff id. */
data class StatPerson(val id: Long, val name: String, val imageUrl: String?)

/** Your Trakt ratings, 1 to 10. */
internal fun LazyListScope.ratingsChart(counts: List<Int>) {
    item(key = "ratings") {
        StatsCard(stringResource(R.string.stats_your_ratings)) {
            BarChart(
                values = counts.map { it.toFloat() },
                labels = counts.indices.map { "${it + 1}" },
                valueLabels = counts.mapIndexed { i, n -> pluralStringResource(R.plurals.stats_rated, n, i + 1, n) },
                initialSelection = counts.indices.maxBy { counts[it] },
            )
        }
    }
}

/** AniList's statistics for your anime and manga. */
internal fun LazyListScope.aniListStats(
    anime: AniTypeStats?,
    manga: AniTypeStats?,
    onOpenPerson: (StatPerson) -> Unit,
) {
    item(key = "anilist-header") { SectionTitle(stringResource(R.string.stats_anilist)) }
    anime?.takeIf { it.count > 0 }?.let { stats ->
        item(key = "anime-tiles") { AnimeTiles(stats) }
        typeCharts("anime", stats, onOpenPerson)
    }
    manga?.takeIf { it.count > 0 }?.let { stats ->
        item(key = "manga-header") { SectionTitle(stringResource(R.string.stats_manga)) }
        item(key = "manga-tiles") { MangaTiles(stats) }
        typeCharts("manga", stats, onOpenPerson)
    }
}

private fun LazyListScope.typeCharts(key: String, stats: AniTypeStats, onOpenPerson: (StatPerson) -> Unit) {
    distributionCharts(key, stats)
    creatorCharts(key, stats, onOpenPerson)
}

private fun LazyListScope.distributionCharts(key: String, stats: AniTypeStats) {
    val genres = stats.genres.mapNotNull { g -> g.genre?.let { it to g.count } }
    if (genres.isNotEmpty()) item(key = "$key-genres") { RankedCard(stringResource(R.string.stats_genres), genres) }
    val scores = stats.scores.filter { (it.score ?: 0) > 0 }.sortedBy { it.score }
    if (scores.size > 1) {
        item(key = "$key-scores") {
            StatsCard(stringResource(R.string.stats_scores)) {
                BarChart(
                    values = scores.map { it.count.toFloat() },
                    labels = scores.map { "${it.score}" },
                    valueLabels = scores.map {
                        pluralStringResource(R.plurals.stats_rated, it.count, it.score ?: 0, it.count)
                    },
                    initialSelection = scores.indices.maxBy { scores[it].count },
                )
            }
        }
    }
    val formats = stats.formats.mapNotNull { f -> f.format?.let { formatName(it) to f.count } }
    if (formats.size > 1) item(key = "$key-formats") { RankedCard(stringResource(R.string.stats_formats), formats) }
    val years = stats.releaseYears.mapNotNull { y ->
        y.releaseYear?.let { it to y.count }
    }.sortedBy { it.first }.takeLast(YEARS_SHOWN)
    if (years.size > 1) {
        item(key = "$key-years") {
            StatsCard(stringResource(R.string.stats_release_years)) {
                BarChart(
                    values = years.map { it.second.toFloat() },
                    labels = years.map { "'" + (it.first % CENTURY).toString().padStart(2, '0') },
                    valueLabels = years.map { "${it.first} · ${it.second}" },
                    initialSelection = years.indices.maxBy { years[it].second },
                )
            }
        }
    }
}

private fun LazyListScope.creatorCharts(key: String, stats: AniTypeStats, onOpenPerson: (StatPerson) -> Unit) {
    val studios = stats.studios.mapNotNull { s -> s.studio?.name?.let { it to s.count } }
    if (studios.isNotEmpty()) item(key = "$key-studios") { RankedCard(stringResource(R.string.stats_studios), studios) }
    val tags = stats.tags.mapNotNull { t -> t.tag?.name?.let { it to t.count } }
    if (tags.isNotEmpty()) item(key = "$key-tags") { RankedCard(stringResource(R.string.stats_tags), tags) }
    val actors = stats.voiceActors.mapNotNull { v -> v.voiceActor?.toPerson()?.let { it to v.count } }
    if (actors.isNotEmpty()) {
        item(key = "$key-va") {
            PeopleRail(stringResource(R.string.stats_voice_actors), actors, onOpenPerson)
        }
    }
    val staff = stats.staff.mapNotNull { v -> v.staff?.toPerson()?.let { it to v.count } }
    if (staff.isNotEmpty()) {
        item(key = "$key-staff") {
            PeopleRail(stringResource(R.string.stats_staff), staff, onOpenPerson)
        }
    }
}

private fun AniStatPerson.toPerson() = StatPerson(
    id,
    name?.userPreferred ?: name?.full.orEmpty(),
    image?.medium ?: image?.large,
)

/** "TV_SHORT" as "TV short". */
internal fun formatName(format: String): String = when (format) {
    "TV", "OVA", "ONA" -> format
    else -> format.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }.replace("Tv ", "TV ")
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun AnimeTiles(stats: AniTypeStats) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberTile(stringResource(R.string.stats_titles), "${stats.count}", Modifier.weight(1f))
        NumberTile(
            stringResource(R.string.stats_days),
            ONE_DECIMAL.format(stats.minutesWatched / MINUTES_PER_DAY),
            Modifier.weight(1f),
        )
        NumberTile(stringResource(R.string.stats_episodes), "${stats.episodesWatched}", Modifier.weight(1f))
        NumberTile(stringResource(R.string.stats_mean_score), ONE_DECIMAL.format(stats.meanScore), Modifier.weight(1f))
    }
}

@Composable
private fun MangaTiles(stats: AniTypeStats) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberTile(stringResource(R.string.stats_titles), "${stats.count}", Modifier.weight(1f))
        NumberTile(stringResource(R.string.stats_chapters), "${stats.chaptersRead}", Modifier.weight(1f))
        NumberTile(stringResource(R.string.stats_mean_score), ONE_DECIMAL.format(stats.meanScore), Modifier.weight(1f))
    }
}

@Composable
private fun NumberTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun StatsCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

/** Labelled horizontal bars, longest first, in one hue. */
@Composable
private fun RankedCard(title: String, rows: List<Pair<String, Int>>) {
    val top = rows.sortedByDescending { it.second }.take(TOP_ROWS)
    val max = top.maxOf { it.second }.coerceAtLeast(1)
    StatsCard(title) {
        top.forEach { (label, count) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clearAndSetSemantics { contentDescription = "$label: $count" },
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(0.38f),
                )
                Box(Modifier.weight(0.5f).height(12.dp).padding(horizontal = 8.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = MaterialTheme.shapes.extraSmall,
                        modifier = Modifier.fillMaxWidth(count / max.toFloat()).fillMaxHeight(),
                    ) {}
                }
                Text(
                    "$count",
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.12f),
                )
            }
        }
    }
}

@Composable
private fun PeopleRail(title: String, people: List<Pair<StatPerson, Int>>, onOpen: (StatPerson) -> Unit) {
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(people, key = { it.first.id }) { (person, count) ->
                Surface(onClick = {
                    onOpen(person)
                }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(
                        Modifier.width(96.dp).padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.size(64.dp),
                        ) {
                            AsyncImage(
                                model = person.imageUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                            )
                        }
                        Text(
                            person.name,
                            style = MaterialTheme.typography.labelLarge,
                            minLines = 2,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            pluralStringResource(R.plurals.stats_titles_count, count, count),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
