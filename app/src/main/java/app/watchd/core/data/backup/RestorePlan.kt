package app.watchd.core.data.backup

import app.watchd.core.data.lists.WatchStatus
import app.watchd.core.database.lists.TitleStatusEntity
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktRatedMovie
import app.watchd.core.network.trakt.TraktRatingsBody
import app.watchd.core.network.trakt.TraktSyncEpisodeNumber
import app.watchd.core.network.trakt.TraktSyncMovie
import app.watchd.core.network.trakt.TraktSyncSeason
import app.watchd.core.network.trakt.TraktSyncShow
import java.time.Instant
import kotlinx.serialization.json.JsonObject

/**
 * What a restore would bring back: only what's missing now, so running it twice changes nothing
 * the second time, and an interrupted restore picks up where it stopped. A part is null when its
 * account isn't signed in.
 */
data class RestorePlan(
    val exportedAt: String?,
    val lists: List<TitleStatusEntity>,
    val movies: List<TraktSyncMovie>?,
    val shows: List<TraktSyncShow>?,
    val ratings: TraktRatingsBody?,
    val aniList: List<BackupAniListEntry>?,
    val settings: JsonObject?,
) {
    val episodeCount: Int get() = shows.orEmpty().sumOf { s ->
        s.seasons.orEmpty().sumOf { it.episodes.orEmpty().size }
    }
    val ratingCount: Int get() = ratings?.let { it.movies.size + it.shows.size } ?: 0

    /** The backup had Trakt data, but Trakt isn't signed in. */
    var traktNeedsSignIn: Boolean = false
        internal set

    /** The backup had AniList data, but AniList isn't signed in (or anime is off). */
    var aniListNeedsSignIn: Boolean = false
        internal set

    val isEmpty: Boolean
        get() = lists.isEmpty() &&
            movies.isNullOrEmpty() &&
            episodeCount == 0 &&
            ratingCount == 0 &&
            aniList.isNullOrEmpty() &&
            settings == null
}

/** Which parts to restore; everything by default. */
data class RestoreChoice(
    val lists: Boolean = true,
    val history: Boolean = true,
    val ratings: Boolean = true,
    val aniList: Boolean = true,
    val settings: Boolean = true,
)

/**
 * Compares [backup] with what's here now. [trakt] is what Trakt holds right now (its watched movies,
 * watched shows and ratings, read fresh, so plays deleted on trakt.tv count as missing);
 * [aniListIds] the titles on your AniList lists. Pass null for an account that isn't signed in.
 */
internal fun planRestore(
    backup: BackupContents,
    localLists: Map<Pair<String, Long>, TitleStatusEntity>,
    trakt: BackupContents?,
    aniListIds: Set<Long>?,
): RestorePlan {
    val hasTrakt = backup.watchedMovies.isNotEmpty() || backup.watchedShows.isNotEmpty() || backup.ratings.isNotEmpty()
    return RestorePlan(
        exportedAt = backup.exportedAt,
        lists = listChanges(backup, localLists),
        movies = trakt?.let { missingMovies(backup.watchedMovies, it.watchedMovies) },
        shows = trakt?.let { missingEpisodes(backup.watchedShows, it.watchedShows) },
        ratings = trakt?.let { missingRatings(backup.ratings, it.ratings) },
        aniList = aniListIds?.let { ids -> backup.aniList.filter { it.mediaId !in ids }.distinctBy { it.mediaId } },
        settings = backup.settings,
    ).apply {
        traktNeedsSignIn = hasTrakt && trakt == null
        aniListNeedsSignIn = backup.aniList.isNotEmpty() && aniListIds == null
    }
}

/**
 * Your lists: a title missing here comes back as it was; one you've changed since the backup keeps
 * today's status. Titles from the backup's Trakt watchlist that aren't on any list come back as Planning.
 */
private fun listChanges(
    backup: BackupContents,
    local: Map<Pair<String, Long>, TitleStatusEntity>,
): List<TitleStatusEntity> {
    val out = LinkedHashMap<Pair<String, Long>, TitleStatusEntity>()
    backup.lists.forEach { row ->
        val key = row.type to row.tmdbId
        val now = local[key]
        when {
            now == null || WatchStatus.from(now.status) == null -> out[key] = row
            row.updatedAt > now.updatedAt && row.status != now.status ->
                out[key] =
                    row.copy(posterPath = row.posterPath ?: now.posterPath, addedAt = minOf(row.addedAt, now.addedAt))
        }
    }
    backup.watchlist.forEach { item ->
        val tmdb = item.ids.tmdb ?: return@forEach
        val key = item.type to tmdb
        if (key in local || key in out) return@forEach
        val at = item.listedAt.millis()
        out[key] = TitleStatusEntity(
            type = item.type,
            tmdbId = tmdb,
            traktId = item.ids.trakt,
            imdbId = item.ids.imdb,
            tvdbId = item.ids.tvdb,
            title = item.title,
            year = item.year,
            status = WatchStatus.Planning.name,
            // Brought back from the Trakt watchlist, so your watch history can still move it on.
            manual = false,
            addedAt = at,
            updatedAt = at,
        )
    }
    return out.values.toList()
}

private fun missingMovies(backup: List<BackupMovie>, now: List<BackupMovie>): List<TraktSyncMovie> {
    val seen = now.flatMapTo(HashSet()) { keys(it.ids.trakt, it.ids.tmdb) }
    return backup.filter { m -> keys(m.ids.trakt, m.ids.tmdb).none { it in seen } }
        .distinctBy { it.ids.trakt ?: it.ids.tmdb }
        .map { TraktSyncMovie(it.ids.forSync(), watchedAt = it.watchedAt) }
}

private fun missingEpisodes(backup: List<BackupShow>, now: List<BackupShow>): List<TraktSyncShow> {
    val seen = HashSet<String>()
    now.forEach { show ->
        val showKeys = keys(show.ids.trakt, show.ids.tmdb)
        show.episodes.forEach { e -> showKeys.forEach { seen += "$it:${e.season}:${e.number}" } }
    }
    return backup.mapNotNull { show ->
        val showKeys = keys(show.ids.trakt, show.ids.tmdb)
        val missing = show.episodes.distinctBy { it.season to it.number }
            .filter { e -> showKeys.none { "$it:${e.season}:${e.number}" in seen } }
        if (missing.isEmpty()) return@mapNotNull null
        TraktSyncShow(
            ids = show.ids.forSync(),
            seasons = missing.groupBy { it.season }.toSortedMap().map { (season, eps) ->
                TraktSyncSeason(
                    season,
                    eps.sortedBy {
                        it.number
                    }.map { TraktSyncEpisodeNumber(it.number, it.watchedAt) },
                )
            },
        )
    }
}

/** Ratings you no longer have on Trakt. A title you've rated again since keeps today's rating. */
private fun missingRatings(backup: List<BackupRating>, current: List<BackupRating>): TraktRatingsBody {
    val rated = current.flatMapTo(HashSet()) { r -> keys(r.ids.trakt, r.ids.tmdb).map { "${r.type}:$it" } }
    val missing = backup.filter { r -> keys(r.ids.trakt, r.ids.tmdb).none { "${r.type}:$it" in rated } }
        .distinctBy { "${it.type}:${it.ids.trakt ?: it.ids.tmdb}" }
    return TraktRatingsBody(
        movies = missing.filter { it.type == "movie" }.map { TraktRatedMovie(it.ids.forSync(), it.rating, it.ratedAt) },
        shows = missing.filter { it.type == "show" }.map { TraktSyncShow(it.ids.forSync(), rating = it.rating) },
    )
}

/** Ids prefixed by kind, so a Trakt id never matches a TMDB id. */
private fun keys(trakt: Long?, tmdb: Long?): List<String> = listOfNotNull(trakt?.let { "t$it" }, tmdb?.let { "m$it" })

/** Trakt matches by any id; the slug alone is enough to confuse it, so leave it out. */
private fun TraktIds.forSync() = copy(slug = null)

private fun String?.millis(): Long = this?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L
