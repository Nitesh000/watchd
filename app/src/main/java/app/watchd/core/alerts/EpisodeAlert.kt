package app.watchd.core.alerts

import app.watchd.core.database.UpcomingEntity
import app.watchd.core.model.AiringEntry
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
    /** Set for anime alerts from AniList's airing schedule; they have episode numbers but no seasons. */
    val aniListId: Long? = null,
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

/**
 * Anime airings from AniList, one alert each, leaving out shows whose Trakt calendar already has an
 * alert ([skipAniListIds]). Request codes use the airing schedule id, offset so they never collide
 * with Trakt episode ids.
 */
internal fun animeAlertsFor(
    airings: List<AiringEntry>,
    skipAniListIds: Set<Long>,
    now: Instant,
    horizon: Duration,
): List<EpisodeAlert> = airings.mapNotNull { airing ->
    if (airing.anime.id in skipAniListIds) return@mapNotNull null
    if (!airing.airingAt.isAfter(now) || airing.airingAt.isAfter(now.plus(horizon))) return@mapNotNull null
    EpisodeAlert(
        requestCode = ("anilist-" + airing.scheduleId).hashCode(),
        at = airing.airingAt,
        showTitle = airing.anime.title,
        season = 0,
        number = airing.episode,
        episodeTitle = null,
        showTmdbId = null,
        aniListId = airing.anime.id,
    )
}
