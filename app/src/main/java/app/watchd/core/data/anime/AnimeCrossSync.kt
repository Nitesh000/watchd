package app.watchd.core.data.anime

import app.watchd.core.data.animemap.AnimeMappingRepository
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.database.AnimeMappingDao
import app.watchd.core.database.AnimeMappingEntity
import app.watchd.core.database.HistoryDao
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktSyncEpisodeNumber
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.network.trakt.TraktSyncMovie
import app.watchd.core.network.trakt.TraktSyncSeason
import app.watchd.core.network.trakt.TraktSyncShow
import javax.inject.Inject
import javax.inject.Singleton

/** How many titles each side gained in a [AnimeCrossSync.run]. */
data class CrossSyncResult(val toTrakt: Int, val toAniList: Int)

/** What to add to Trakt: shows with their missing episodes, and finished movies. */
internal data class TraktPush(val shows: List<TraktSyncShow>, val movies: List<TraktSyncMovie>) {
    val titles: Int get() = shows.size + movies.size
    val episodes: Int get() = shows.sumOf { show -> show.seasons.orEmpty().sumOf { it.episodes.orEmpty().size } }
}

/**
 * Brings anime progress on AniList and Trakt level with each other, both ways, without removing
 * anything: episodes counted on AniList but missing from Trakt are added to your Trakt history, and
 * AniList progress is raised to what you've watched on Trakt.
 *
 * Built to stay well inside both rate limits: one AniList request for your whole list, Trakt's
 * history from the local copy (refreshed incrementally), one Trakt request per few hundred
 * episodes, and AniList updates batched 25 to a request.
 */
@Singleton
class AnimeCrossSync @Inject constructor(
    private val library: AniListLibrary,
    private val trakt: TraktApi,
    private val history: HistoryRepository,
    private val historyDao: HistoryDao,
    private val mappings: AnimeMappingRepository,
    private val mappingDao: AnimeMappingDao,
) {
    suspend fun run(): CrossSyncResult {
        mappings.ensureFresh()
        history.sync()
        val listed = library.collection(LibraryType.Anime, includeAdult = true)

        val linked = listed.filter { it.progress > 0 }.mapNotNull { item ->
            mappingDao.get(item.mediaId)?.let {
                item to
                    it
            }
        }
        val episodes = historyDao.byType(TYPE_EPISODE).mapNotNull { h ->
            val show = h.tmdbId ?: return@mapNotNull null
            val season = h.season ?: return@mapNotNull null
            val number = h.episode ?: return@mapNotNull null
            WatchedKey(show, season, number)
        }.toSet()
        val movies = historyDao.byType(TYPE_MOVIE).mapNotNull { it.tmdbId }.toSet()
        val push = planTraktPush(linked, episodes, movies)
        push.shows.chunkedByEpisodes(EPISODES_PER_REQUEST).forEach { trakt.addToHistory(TraktSyncItems(shows = it)) }
        push.movies.chunked(MOVIES_PER_REQUEST).forEach { trakt.addToHistory(TraktSyncItems(movies = it)) }
        if (push.titles > 0) history.sync()

        val raised = library.pushTraktProgress(listed, limit = Int.MAX_VALUE)
        return CrossSyncResult(toTrakt = push.titles, toAniList = raised)
    }

    private companion object {
        const val EPISODES_PER_REQUEST = 500
        const val MOVIES_PER_REQUEST = 100
    }
}

internal data class WatchedKey(val tmdbShowId: Long, val season: Int, val episode: Int)

/**
 * The episodes and movies your AniList progress covers that Trakt doesn't have yet. They're dated
 * to when each aired ("released"), since AniList doesn't say when you watched them.
 */
internal fun planTraktPush(
    linked: List<Pair<LibraryItem, AnimeMappingEntity>>,
    watchedEpisodes: Set<WatchedKey>,
    watchedMovies: Set<Long>,
): TraktPush {
    val shows = linkedMapOf<Long, MutableMap<Int, MutableSet<Int>>>()
    val movies = linkedSetOf<Long>()
    linked.forEach { (item, map) ->
        val tv = map.tmdbTvId
        val movie = map.tmdbMovieId
        when {
            tv != null -> {
                val season = map.season ?: 1
                val missing = (1..item.progress).map { it + map.episodeOffset }
                    .filterNot { WatchedKey(tv, season, it) in watchedEpisodes }
                if (missing.isNotEmpty()) {
                    shows.getOrPut(tv) { sortedMapOf() }.getOrPut(season) { sortedSetOf() } +=
                        missing
                }
            }
            movie != null && movie !in watchedMovies -> movies += movie
        }
    }
    return TraktPush(
        shows = shows.map { (tv, seasons) ->
            TraktSyncShow(
                ids = TraktIds(tmdb = tv),
                seasons = seasons.map { (number, eps) ->
                    TraktSyncSeason(number, eps.map { TraktSyncEpisodeNumber(it, watchedAt = RELEASED) })
                },
            )
        },
        movies = movies.map { TraktSyncMovie(TraktIds(tmdb = it), watchedAt = RELEASED) },
    )
}

/** Trakt's watched_at value for "when it aired". */
private const val RELEASED = "released"

/** Splits shows into requests of at most [max] episodes (a show is never split). */
internal fun List<TraktSyncShow>.chunkedByEpisodes(max: Int): List<List<TraktSyncShow>> {
    val out = mutableListOf<MutableList<TraktSyncShow>>()
    var count = 0
    forEach { show ->
        val size = show.seasons.orEmpty().sumOf { it.episodes.orEmpty().size }.coerceAtLeast(1)
        if (out.isEmpty() || count + size > max) {
            out += mutableListOf<TraktSyncShow>()
            count = 0
        }
        out.last() += show
        count += size
    }
    return out
}
