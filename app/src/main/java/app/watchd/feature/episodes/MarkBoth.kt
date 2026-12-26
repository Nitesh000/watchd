package app.watchd.feature.episodes

import app.watchd.core.data.anime.AniListEpisodeSync
import app.watchd.core.data.anime.AniListLink
import app.watchd.core.data.anime.ListEntry
import app.watchd.core.data.episodes.EpisodeRepository
import app.watchd.core.data.progress.WatchedTitle
import kotlin.coroutines.cancellation.CancellationException

/** Whether Trakt refused, and the AniList entry to show afterwards (the old one if AniList refused). */
internal class MarkOutcome(val traktFailed: Boolean, val aniList: ListEntry?)

/** The AniList entry as it'll be once [keys] are marked, for showing straight away. */
internal fun ListEntry?.afterMark(link: AniListLink?, keys: Collection<Pair<Int, Int>>, watched: Boolean): ListEntry? {
    val entry = this ?: return null
    val progress = link?.progressAfter(entry, keys, watched) ?: return entry
    return entry.copy(progress = progress)
}

/**
 * Marks [keys] on Trakt when [traktId] is set, and moves the AniList progress to match when the
 * page was opened from an anime ([entry] and [link]).
 */
@Suppress("LongParameterList")
internal suspend fun markBoth(
    keys: Set<Pair<Int, Int>>,
    watched: Boolean,
    traktId: Long?,
    show: (Long) -> WatchedTitle,
    entry: ListEntry?,
    link: AniListLink?,
    repository: EpisodeRepository,
    aniList: AniListEpisodeSync,
    title: String,
): MarkOutcome {
    val traktFailed = traktId != null &&
        runCatching { repository.setWatched(traktId, keys, watched, show(traktId)) }
            .onFailure { if (it is CancellationException) throw it }
            .isFailure
    val saved = if (entry != null && link != null) {
        runCatching { aniList.mark(entry, link, keys, watched, title) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrElse { return MarkOutcome(traktFailed, entry) } ?: entry.afterMark(link, keys, watched)
    } else {
        entry
    }
    return MarkOutcome(traktFailed, saved)
}
