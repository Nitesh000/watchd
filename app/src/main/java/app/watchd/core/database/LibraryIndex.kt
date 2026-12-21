package app.watchd.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/**
 * Everything in your library, one row per title: what you've watched, your watchlist, Up next and
 * your AniList lists. [key] is "movie:<tmdb>", "tv:<tmdb>", "anime:<anilist>" or "manga:<anilist>".
 */
@Entity(tableName = "library")
data class LibraryEntity(
    @PrimaryKey val key: String,
    /** "movie", "tv", "anime" or "manga". */
    val kind: String,
    val title: String,
    val year: Int?,
    val posterUrl: String?,
    /** TMDB id for movies and shows, AniList id for anime and manga. */
    val externalId: Long,
    /** Where it's from: "history", "watchlist", "up_next" or "anilist". */
    val source: String,
    /** Epoch millis of the last thing that happened to it, for ordering. */
    val touchedAt: Long,
    /** When the indexer last saw it; rows it no longer sees are dropped. */
    val indexedAt: Long,
)

/** Full-text index over [LibraryEntity.title]; Room keeps it in step with triggers. */
@Fts4(contentEntity = LibraryEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "library_fts")
data class LibraryFts(val title: String)

@Dao
interface LibraryDao {
    /**
     * Titles whose words start with every word in [match] (an FTS4 query like `"spy"* "fam"*`).
     * The index answers in milliseconds however big the library is; only the matches get sorted.
     */
    @Query(
        """
        SELECT * FROM library WHERE rowid IN (
            SELECT rowid FROM library_fts WHERE library_fts MATCH :match LIMIT :scan
        )
        ORDER BY length(title), touchedAt DESC
        LIMIT :limit
        """,
    )
    suspend fun search(match: String, limit: Int, scan: Int = SCAN_LIMIT): List<LibraryEntity>

    @Query("SELECT COUNT(*) FROM library")
    suspend fun count(): Int

    /** Updates in place (keeping the row id the index points at) or inserts. */
    @Upsert
    suspend fun upsert(items: List<LibraryEntity>)

    @Query("DELETE FROM library WHERE indexedAt < :before")
    suspend fun deleteStale(before: Long)

    /** Swaps in a fresh snapshot in one transaction; searches never see half of it. */
    @Transaction
    suspend fun replaceAll(items: List<LibraryEntity>, now: Long) {
        items.chunked(CHUNK).forEach { upsert(it) }
        deleteStale(now)
    }

    @Query("DELETE FROM library")
    suspend fun clear()

    companion object {
        const val SCAN_LIMIT = 2_000
        private const val CHUNK = 500
    }
}
