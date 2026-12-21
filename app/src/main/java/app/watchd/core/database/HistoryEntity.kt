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

    @Query("SELECT MAX(watchedAt) FROM history")
    suspend fun latestWatchedAt(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(items: List<HistoryEntity>)

    @Query("DELETE FROM history")
    suspend fun clear()

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun delete(id: Long)
}
