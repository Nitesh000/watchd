package app.watchd.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

/** The next unwatched episode of a followed show. One row per show. */
@Entity(tableName = "up_next")
data class UpNextEntity(
    @PrimaryKey val showTraktId: Long,
    val showTitle: String,
    val showTmdbId: Long?,
    val showSlug: String?,
    val posterPath: String?,
    val episodeTraktId: Long,
    val season: Int,
    val number: Int,
    val episodeTitle: String?,
    /** ISO-8601 UTC. */
    val firstAired: String?,
    val lastWatchedAt: String?,
    val aired: Int,
    val completed: Int,
    /** Typical episode length in minutes (Trakt's show runtime), for "time left". */
    val runtime: Int? = null,
)

/** An upcoming airing from the user's Trakt calendar. */
@Entity(tableName = "upcoming")
data class UpcomingEntity(
    @PrimaryKey val episodeTraktId: Long,
    val showTraktId: Long,
    val showTitle: String,
    val showTmdbId: Long?,
    val posterPath: String?,
    val season: Int,
    val number: Int,
    val episodeTitle: String?,
    /** ISO-8601 UTC. */
    val firstAired: String,
)

/** An item on the user's Trakt watchlist ("planned"). */
@Entity(tableName = "watchlist", primaryKeys = ["type", "traktId"])
data class WatchlistEntity(
    /** "movie" or "show". */
    val type: String,
    val traktId: Long,
    val title: String,
    val year: Int?,
    val tmdbId: Long?,
    val posterPath: String?,
    val listedAt: String?,
)
