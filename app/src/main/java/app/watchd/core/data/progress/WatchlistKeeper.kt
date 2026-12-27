package app.watchd.core.data.progress

import app.watchd.core.data.lists.StatusTitle
import app.watchd.core.data.lists.TitleStatusRepository
import app.watchd.core.database.ProgressDao
import javax.inject.Inject
import javax.inject.Singleton

/** What was just watched, for [WatchlistKeeper]. */
data class WatchedTitle(
    /** "movie" or "show". */
    val type: String,
    val traktId: Long,
    val tmdbId: Long? = null,
    val title: String? = null,
    val year: Int? = null,
    val posterPath: String? = null,
)

/**
 * Moves what you watch along your lists: a movie to Completed, a show to Watching (and onto the
 * Trakt watchlist), or Completed once [keep] is told it's [finished]. Without a TMDB id the next
 * sync sets the status from your history instead.
 */
@Singleton
class WatchlistKeeper @Inject constructor(
    private val statuses: TitleStatusRepository,
    private val dao: ProgressDao,
) {
    suspend fun keep(watched: WatchedTitle, finished: Boolean = false) {
        val tmdb = watched.tmdbId ?: return
        val poster = watched.posterPath ?: dao.cachedShowPoster(tmdb).takeIf { watched.type != StatusTitle.MOVIE }
        statuses.watched(
            StatusTitle(
                type = watched.type,
                tmdbId = tmdb,
                title = watched.title.orEmpty(),
                traktId = watched.traktId,
                year = watched.year,
                posterPath = poster,
            ),
            finished,
        )
    }
}
