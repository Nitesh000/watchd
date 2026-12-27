package app.watchd.core.database.lists

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import app.watchd.core.database.WatchlistEntity
import kotlinx.coroutines.flow.Flow

/**
 * Your status for one movie or show (Planning, Watching, Completed, Paused, Dropped). Unlike the
 * main database, which only caches Trakt, TMDB and AniList, this is data only Watchd has, so it
 * lives in its own file that is never wiped on a schema change, and goes into every backup.
 */
@Entity(
    tableName = "title_status",
    primaryKeys = ["type", "tmdbId"],
    indices = [Index("status", "updatedAt"), Index("status", "addedAt")],
)
data class TitleStatusEntity(
    /** "movie" or "show". */
    val type: String,
    val tmdbId: Long,
    val traktId: Long? = null,
    val imdbId: String? = null,
    val tvdbId: Long? = null,
    val title: String,
    val year: Int? = null,
    /** TMDB poster path ("/abc.jpg") or a full URL. */
    val posterPath: String? = null,
    /** A [app.watchd.core.data.lists.WatchStatus] name. */
    val status: String,
    /** You chose this status yourself; automatic updates only replace it after new watching. */
    val manual: Boolean = false,
    /** When it was first added, epoch millis. */
    val addedAt: Long,
    /** When the status last changed, epoch millis. */
    val updatedAt: Long,
    /** Your rating out of 10, if any, kept for exports. */
    val rating: Int? = null,
)

@Dao
interface TitleStatusDao {
    @Query("SELECT * FROM title_status ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<TitleStatusEntity>>

    @Query("SELECT * FROM title_status")
    suspend fun all(): List<TitleStatusEntity>

    @Query("SELECT * FROM title_status WHERE type = :type AND tmdbId = :tmdbId")
    fun observe(type: String, tmdbId: Long): Flow<TitleStatusEntity?>

    @Query("SELECT * FROM title_status WHERE type = :type AND tmdbId = :tmdbId")
    suspend fun get(type: String, tmdbId: Long): TitleStatusEntity?

    /** All rows in one transaction: a batch either lands whole or not at all. */
    @Upsert
    suspend fun upsert(items: List<TitleStatusEntity>)

    @Query("SELECT * FROM title_status WHERE status = :status ORDER BY updatedAt DESC")
    fun observeStatus(status: String): Flow<List<TitleStatusEntity>>

    @Query("DELETE FROM title_status WHERE type = :type AND tmdbId = :tmdbId")
    suspend fun delete(type: String, tmdbId: Long)

    @Query("DELETE FROM title_status")
    suspend fun clear()

    /** Swaps everything for [items] in one transaction, for a restore. */
    @Transaction
    suspend fun replaceAll(items: List<TitleStatusEntity>) {
        clear()
        upsert(items)
    }

    /** Your Planning list, shaped like the Trakt watchlist cache for the rows and widgets that show it. */
    @Query(PLANNING)
    fun planning(): Flow<List<WatchlistEntity>>

    @Query(PLANNING)
    suspend fun planningOnce(): List<WatchlistEntity>

    private companion object {
        const val PLANNING = "SELECT type, COALESCE(traktId, 0) AS traktId, title, year, tmdbId, posterPath, " +
            "strftime('%Y-%m-%dT%H:%M:%SZ', addedAt / 1000, 'unixepoch') AS listedAt FROM title_status " +
            "WHERE status = 'Planning' ORDER BY addedAt DESC"
    }
}

@Database(entities = [TitleStatusEntity::class], version = 1, exportSchema = true)
abstract class ListsDatabase : RoomDatabase() {
    abstract fun titleStatusDao(): TitleStatusDao
}
