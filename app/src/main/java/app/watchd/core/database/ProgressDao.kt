package app.watchd.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ProgressDao {
    @Query("SELECT * FROM up_next ORDER BY lastWatchedAt DESC")
    fun upNext(): Flow<List<UpNextEntity>>

    @Query("SELECT * FROM upcoming WHERE firstAired >= :fromIso ORDER BY firstAired ASC")
    fun upcoming(fromIso: String): Flow<List<UpcomingEntity>>

    @Query("SELECT * FROM watchlist ORDER BY listedAt DESC")
    fun watchlist(): Flow<List<WatchlistEntity>>

    @Query("SELECT * FROM upcoming WHERE firstAired >= :fromIso ORDER BY firstAired ASC")
    suspend fun upcomingOnce(fromIso: String): List<UpcomingEntity>

    @Query("SELECT * FROM up_next ORDER BY lastWatchedAt DESC")
    suspend fun upNextOnce(): List<UpNextEntity>

    @Query("SELECT * FROM watchlist ORDER BY listedAt DESC")
    suspend fun watchlistOnce(): List<WatchlistEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM watchlist WHERE type = :type AND tmdbId = :tmdbId)")
    fun isOnWatchlist(type: String, tmdbId: Long): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM watchlist WHERE type = :type AND traktId = :traktId)")
    suspend fun isOnWatchlistOnce(type: String, traktId: Long): Boolean

    @Query("DELETE FROM watchlist WHERE type = :type AND tmdbId = :tmdbId")
    suspend fun removeFromWatchlist(type: String, tmdbId: Long)

    @Query("SELECT posterPath FROM up_next WHERE showTmdbId = :tmdbId AND posterPath IS NOT NULL LIMIT 1")
    suspend fun cachedShowPoster(tmdbId: Long): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUpNext(item: UpNextEntity)

    @Query("DELETE FROM up_next WHERE showTraktId = :showTraktId")
    suspend fun deleteUpNext(showTraktId: Long)

    @Transaction
    suspend fun replaceUpNext(items: List<UpNextEntity>) {
        clearUpNext()
        insertUpNext(items)
    }

    @Transaction
    suspend fun replaceUpcoming(items: List<UpcomingEntity>) {
        clearUpcoming()
        insertUpcoming(items)
    }

    @Transaction
    suspend fun replaceWatchlist(items: List<WatchlistEntity>) {
        clearWatchlist()
        insertWatchlist(items)
    }

    @Transaction
    suspend fun clearAll() {
        clearUpNext()
        clearUpcoming()
        clearWatchlist()
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUpNext(items: List<UpNextEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUpcoming(items: List<UpcomingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWatchlist(items: List<WatchlistEntity>)

    @Query("DELETE FROM up_next")
    suspend fun clearUpNext()

    @Query("DELETE FROM upcoming")
    suspend fun clearUpcoming()

    @Query("DELETE FROM watchlist")
    suspend fun clearWatchlist()
}
