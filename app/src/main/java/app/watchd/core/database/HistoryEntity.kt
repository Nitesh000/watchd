package app.watchd.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** One play from Trakt's watch history: a movie or an episode. Feeds stats, year in review and exports. */
@Entity(tableName = "history", indices = [Index("watchedAt")])
data class HistoryEntity(
    /** Trakt history id. */
    @PrimaryKey val id: Long,
    val watchedAt: Long,
    /** "movie" or "episode". */
    val type: String,
    /** Trakt id of the movie, or of the show for an episode. */
    val traktId: Long?,
    val tmdbId: Long?,
    val imdbId: String?,
    val title: String,
    val year: Int?,
    val season: Int?,
    val episode: Int?,
    val runtimeMinutes: Int,
    /** Comma-separated Trakt genre slugs. */
    val genres: String,
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY watchedAt DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history ORDER BY watchedAt DESC")
    suspend fun all(): List<HistoryEntity>

    @Query("SELECT * FROM history WHERE type = :type ORDER BY watchedAt DESC")
    suspend fun byType(type: String): List<HistoryEntity>

    /** One row per title with its latest play, for the library index. */
    @Query(
        "SELECT type, tmdbId, title, year, MAX(watchedAt) AS watchedAt FROM history " +
            "WHERE tmdbId IS NOT NULL GROUP BY type, tmdbId",
    )
    suspend fun titles(): List<HistoryTitle>

    @Query("SELECT MAX(watchedAt) FROM history")
    suspend fun latestWatchedAt(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(items: List<HistoryEntity>)

    @Query("DELETE FROM history")
    suspend fun clear()

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun delete(id: Long)

    /** Plays of one movie ([type] "movie") or episodes of one show ("episode"), by TMDB id. */
    @Query("SELECT COUNT(*) FROM history WHERE type = :type AND tmdbId = :tmdbId")
    fun observeCount(type: String, tmdbId: Long): Flow<Int>

    @Query("DELETE FROM history WHERE type = :type AND tmdbId = :tmdbId")
    suspend fun deleteTitle(type: String, tmdbId: Long)

    /**
     * One row per movie ([type] "movie") or show ("episode"): its ids, latest play and, for shows,
     * how many different regular-season episodes were watched.
     */
    @Query(
        "SELECT tmdbId, MAX(traktId) AS traktId, MAX(imdbId) AS imdbId, MAX(title) AS title, MAX(year) AS year, " +
            "MAX(watchedAt) AS watchedAt, COUNT(DISTINCT CASE WHEN season > 0 THEN season * 10000 + episode END) " +
            "AS episodes FROM history WHERE type = :type AND tmdbId IS NOT NULL GROUP BY tmdbId",
    )
    suspend fun watchedTitles(type: String): List<WatchedTitleRow>
}

/** See [HistoryDao.watchedTitles]. */
data class WatchedTitleRow(
    val tmdbId: Long,
    val traktId: Long?,
    val imdbId: String?,
    val title: String,
    val year: Int?,
    val watchedAt: Long,
    val episodes: Int,
)

/** A title from the history with when it was last watched. */
data class HistoryTitle(val type: String, val tmdbId: Long, val title: String, val year: Int?, val watchedAt: Long)
