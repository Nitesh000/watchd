package app.watchd.core.data.episodes

import app.watchd.core.data.progress.WatchedTitle
import app.watchd.core.data.progress.WatchlistKeeper
import app.watchd.core.data.title.NO_CACHE
import app.watchd.core.data.title.TitleRepository
import app.watchd.core.model.MediaType
import app.watchd.core.model.RatingDistribution
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.core.network.tmdb.TmdbEpisodeDto
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktShowProgress
import app.watchd.core.network.trakt.TraktSyncEpisodeNumber
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.network.trakt.TraktSyncSeason
import app.watchd.core.network.trakt.TraktSyncShow
import javax.inject.Inject
import javax.inject.Singleton

data class Episode(
    val season: Int,
    val number: Int,
    val title: String?,
    val overview: String?,
    val stillUrl: String?,
    /** yyyy-MM-dd from TMDB. */
    val airDate: String?,
    val runtime: Int?,
    val rating: Double?,
)

data class SeasonDetails(
    val number: Int,
    val name: String,
    val overview: String?,
    val episodes: List<Episode>,
)

/** Trakt watched state for a show, keyed by (season, episode). */
/** Watched episodes as (season, number), plus every aired episode Trakt knows about. */
data class WatchedEpisodes(val watched: Set<Pair<Int, Int>>, val aired: Set<Pair<Int, Int>> = emptySet()) {
    operator fun contains(key: Pair<Int, Int>) = key in watched

    /** Aired episodes before [season]x[number] that aren't watched, oldest first. Specials never count. */
    fun earlierUnwatched(season: Int, number: Int): List<Pair<Int, Int>> {
        if (season <= 0) return emptyList()
        return aired
            .filter { (s, e) -> s > 0 && (s < season || (s == season && e < number)) && (s to e) !in watched }
            .sortedWith(compareBy({ it.first }, { it.second }))
    }

    /** The aired episode right after [season]x[number] (specials only lead to specials), or null at the end. */
    fun nextAfter(season: Int, number: Int): Pair<Int, Int>? = aired
        .filter { (s, e) -> (s > 0) == (season > 0) && (s > season || (s == season && e > number)) }
        .minWithOrNull(compareBy({ it.first }, { it.second }))

    fun with(keys: Collection<Pair<Int, Int>>, watched: Boolean) =
        copy(watched = if (watched) this.watched + keys else this.watched - keys.toSet())

    companion object {
        val Empty = WatchedEpisodes(emptySet())
    }
}

@Singleton
class EpisodeRepository @Inject constructor(
    private val tmdb: TmdbApi,
    private val trakt: TraktApi,
    private val titles: TitleRepository,
    private val watchlist: WatchlistKeeper,
) {
    suspend fun season(showTmdbId: Long, season: Int, fresh: Boolean = false): SeasonDetails {
        val dto = tmdb.season(showTmdbId, season, if (fresh) NO_CACHE else null)
        return SeasonDetails(
            number = dto.seasonNumber,
            name = dto.name ?: "Season $season",
            overview = dto.overview?.takeIf { it.isNotBlank() },
            episodes = dto.episodes.map { it.toEpisode() },
        )
    }

    suspend fun showTraktId(showTmdbId: Long): Long? = titles.traktId(MediaType.Tv, showTmdbId)

    suspend fun watched(showTraktId: Long, includeSpecials: Boolean): WatchedEpisodes =
        trakt.showProgress(showTraktId, specials = includeSpecials, countSpecials = includeSpecials).toWatched()

    suspend fun ratings(showTraktId: Long, season: Int, number: Int): RatingDistribution {
        val r = trakt.episodeRatings(showTraktId.toString(), season, number)
        return RatingDistribution(r.rating, r.votes, (1..MAX_RATING).map { r.distribution[it.toString()] ?: 0 })
    }

    suspend fun setWatched(showTraktId: Long, season: Int, numbers: List<Int>, watched: Boolean) =
        setWatched(showTraktId, numbers.map { season to it }, watched)

    /**
     * Marks (season, number) episodes watched or not, across seasons, in one request. [show] names
     * the show for the watchlist when marking watched.
     */
    suspend fun setWatched(
        showTraktId: Long,
        episodes: Collection<Pair<Int, Int>>,
        watched: Boolean,
        show: WatchedTitle? = null,
    ) {
        val seasons = episodes.groupBy({ it.first }, { it.second }).toSortedMap().map { (season, numbers) ->
            TraktSyncSeason(season, numbers.sorted().map { TraktSyncEpisodeNumber(it) })
        }
        val body = TraktSyncItems(shows = listOf(TraktSyncShow(ids = TraktIds(trakt = showTraktId), seasons = seasons)))
        if (watched) {
            trakt.addToHistory(body)
            watchlist.keep(show ?: WatchedTitle("show", showTraktId))
        } else {
            trakt.removeFromHistory(body)
        }
    }

    private companion object {
        const val MAX_RATING = 10
    }
}

internal fun TraktShowProgress.toWatched() = WatchedEpisodes(
    watched = seasons.flatMap { s -> s.episodes.filter { it.completed }.map { s.number to it.number } }.toSet(),
    aired = seasons.flatMap { s -> s.episodes.map { s.number to it.number } }.toSet(),
)

private fun TmdbEpisodeDto.toEpisode() = Episode(
    season = seasonNumber,
    number = episodeNumber,
    title = name?.takeIf { it.isNotBlank() },
    overview = overview?.takeIf { it.isNotBlank() },
    stillUrl = TmdbApi.backdrop(stillPath, size = "w780"),
    airDate = airDate,
    runtime = runtime,
    rating = voteAverage?.takeIf { it > 0 },
)
