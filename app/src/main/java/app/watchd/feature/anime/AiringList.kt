package app.watchd.feature.anime

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.common.Countdown
import app.watchd.core.designsystem.component.POSTER_ASPECT_RATIO
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.animeCoverKey
import app.watchd.core.designsystem.component.countdownLabel
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.model.AiringEntry
import coil3.compose.AsyncImage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val SKELETON_ROWS = 8

/** Airing schedule grouped by local day, so "today" means the user's today. */
internal fun LazyListScope.airingList(
    entries: List<AiringEntry>,
    loading: Boolean,
    now: Instant,
    onOpen: (AiringEntry) -> Unit,
) {
    if (loading && entries.isEmpty()) {
        items(SKELETON_ROWS) {
            SkeletonBox(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).height(88.dp),
                MaterialTheme.shapes.large,
            )
        }
        return
    }
    val zone = ZoneId.systemDefault()
    entries.groupBy { it.airingAt.atZone(zone).toLocalDate() }.forEach { (day, dayEntries) ->
        item(key = "day-$day") { DayHeader(day, LocalDate.now(zone)) }
        items(dayEntries, key = { it.scheduleId }) { AiringRow(it, now, zone, onOpen) }
    }
}

@Composable
private fun DayHeader(day: LocalDate, today: LocalDate) {
    val label = when (day) {
        today -> stringResource(R.string.day_today)
        today.plusDays(1) -> stringResource(R.string.day_tomorrow)
        else -> day.format(DateTimeFormatter.ofPattern("EEEE, d MMM"))
    }
    Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun AiringRow(entry: AiringEntry, now: Instant, zone: ZoneId, onOpen: (AiringEntry) -> Unit) {
    val shared = sharedPoster(animeCoverKey(entry.anime.id), "schedule-${entry.scheduleId}")
    Card(
        onClick = { shared.click { onOpen(entry) } },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = shared.modifier.width(52.dp).aspectRatio(POSTER_ASPECT_RATIO),
            ) {
                AsyncImage(model = entry.anime.coverUrl, contentDescription = null, contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    entry.anime.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.episode_number, entry.episode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = entry.airingAt.atZone(zone).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = countdownLabel(Countdown.between(now, entry.airingAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
