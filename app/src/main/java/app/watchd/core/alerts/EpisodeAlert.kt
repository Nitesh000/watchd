package app.watchd.core.alerts

import app.watchd.core.database.UpcomingEntity
import java.time.Duration
import java.time.Instant

/** One local notification to post when an episode airs. */
data class EpisodeAlert(
    val requestCode: Int,
    val at: Instant,
    val showTitle: String,
    val season: Int,
    val number: Int,
    val episodeTitle: String?,
    val showTmdbId: Long?,
)

/**
 * Airings in (now, now + horizon], one alert each. Request codes are stable, so a reschedule replaces
 * alarms rather than duplicating them.
 */
internal fun alertsFor(upcoming: List<UpcomingEntity>, now: Instant, horizon: Duration): List<EpisodeAlert> =
    upcoming.mapNotNull { item ->
        val at = runCatching { Instant.parse(item.firstAired) }.getOrNull() ?: return@mapNotNull null
        if (!at.isAfter(now) || at.isAfter(now.plus(horizon))) return@mapNotNull null
        EpisodeAlert(
            requestCode = item.episodeTraktId.hashCode(),
            at = at,
            showTitle = item.showTitle,
            season = item.season,
            number = item.number,
            episodeTitle = item.episodeTitle,
            showTmdbId = item.showTmdbId,
        )
    }.sortedBy { it.at }
