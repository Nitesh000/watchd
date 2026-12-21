package app.watchd.core.data.ratings

import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktRatedMovie
import app.watchd.core.network.trakt.TraktRatingItem
import app.watchd.core.network.trakt.TraktRatingsBody
import app.watchd.core.network.trakt.TraktSyncEpisodeNumber
import app.watchd.core.network.trakt.TraktSyncSeason
import app.watchd.core.network.trakt.TraktSyncShow
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Something you can rate on Trakt. */
sealed interface RatingTarget {
    data class Movie(val traktId: Long) : RatingTarget
    data class Show(val traktId: Long) : RatingTarget
    data class Episode(val showTraktId: Long, val season: Int, val number: Int) : RatingTarget
}

/**
 * Your Trakt ratings, 1 to 10 (shown as five stars with halves). All of them load in three calls the
 * first time one is needed, then stay in memory; rating something updates Trakt and the copy here.
 */
@Singleton
class RatingsRepository @Inject constructor(private val trakt: TraktApi) {
    private val mutex = Mutex()
    private var cache: MutableMap<RatingTarget, Int>? = null

    /** Your rating, or 0 when you haven't rated it. */
    suspend fun mine(target: RatingTarget): Int = loaded()[target] ?: 0

    /** Rates [target] from 1 to 10; 0 removes your rating. */
    suspend fun rate(target: RatingTarget, rating: Int) {
        val body = body(target, rating.coerceIn(1, MAX))
        if (rating <= 0) trakt.removeRatings(body) else trakt.addRatings(body)
        mutex.withLock {
            cache?.let { if (rating <= 0) it.remove(target) else it[target] = rating }
        }
    }

    /** How many titles you gave each score, 1 to 10 (index 0 is 1). */
    suspend fun distribution(): IntArray {
        val counts = IntArray(MAX_RATING)
        loaded().values.filter { it in 1..MAX_RATING }.forEach { counts[it - 1]++ }
        return counts
    }

    fun clear() {
        cache = null
    }

    private suspend fun loaded(): Map<RatingTarget, Int> = mutex.withLock {
        cache ?: coroutineScope {
            val kinds = listOf("movies", "shows", "episodes").map { async { trakt.myRatings(it) } }
            kinds.flatMap { it.await() }.mapNotNull { item -> item.target()?.let { it to item.rating } }
                .toMap(HashMap())
                .also { cache = it }
        }
    }

    private fun TraktRatingItem.target(): RatingTarget? {
        val episode = episode
        val showId = show?.ids?.trakt
        return when {
            episode != null && showId != null -> RatingTarget.Episode(showId, episode.season, episode.number)
            movie != null -> movie.ids.trakt?.let(RatingTarget::Movie)
            showId != null && type == "show" -> RatingTarget.Show(showId)
            else -> null
        }
    }

    private fun body(target: RatingTarget, rating: Int): TraktRatingsBody = when (target) {
        is RatingTarget.Movie -> TraktRatingsBody(
            movies = listOf(TraktRatedMovie(TraktIds(trakt = target.traktId), rating)),
        )
        is RatingTarget.Show -> TraktRatingsBody(
            shows = listOf(TraktSyncShow(TraktIds(trakt = target.traktId), rating = rating)),
        )
        is RatingTarget.Episode -> TraktRatingsBody(
            shows = listOf(
                TraktSyncShow(
                    TraktIds(trakt = target.showTraktId),
                    seasons = listOf(
                        TraktSyncSeason(target.season, listOf(TraktSyncEpisodeNumber(target.number, rating = rating))),
                    ),
                ),
            ),
        )
    }

    private companion object {
        const val MAX = 10
    }
}

private const val MAX_RATING = 10
