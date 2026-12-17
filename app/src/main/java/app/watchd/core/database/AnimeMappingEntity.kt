package app.watchd.core.database

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction

/** Links an AniList entry to the TMDB show season (and therefore the Trakt show) it belongs to. */
@Entity(tableName = "anime_mapping")
data class AnimeMappingEntity(
    @PrimaryKey val anilistId: Long,
    val malId: Long? = null,
    val tmdbTvId: Long?,
    val tmdbMovieId: Long?,
    /** TMDB season number, when known. */
    val season: Int?,
    /** Episode 1 on AniList is episode (offset + 1) of [season]. */
    val episodeOffset: Int,
)

@Dao
interface AnimeMappingDao {
    @Query("SELECT * FROM anime_mapping WHERE anilistId = :anilistId")
    suspend fun get(anilistId: Long): AnimeMappingEntity?

    @Query("SELECT * FROM anime_mapping WHERE malId = :malId LIMIT 1")
    suspend fun byMalId(malId: Long): AnimeMappingEntity?

    @Query("SELECT * FROM anime_mapping WHERE tmdbTvId IN (:tmdbIds) AND malId IS NOT NULL")
    suspend fun byTmdbTv(tmdbIds: List<Long>): List<AnimeMappingEntity>

    @Query("SELECT * FROM anime_mapping WHERE tmdbTvId IN (:tmdbIds)")
    suspend fun allByTmdbTv(tmdbIds: List<Long>): List<AnimeMappingEntity>

    /** TMDB show ids that are anime, for telling anime apart from other shows. */
    @Query("SELECT DISTINCT tmdbTvId FROM anime_mapping WHERE tmdbTvId IS NOT NULL")
    suspend fun animeShowIds(): List<Long>

    @Query("SELECT DISTINCT tmdbMovieId FROM anime_mapping WHERE tmdbMovieId IS NOT NULL")
    suspend fun animeMovieIds(): List<Long>

    @Query("SELECT COUNT(*) FROM anime_mapping")
    suspend fun count(): Int

    @Transaction
    suspend fun replaceAll(items: List<AnimeMappingEntity>) {
        clear()
        insert(items)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(items: List<AnimeMappingEntity>)

    @Query("DELETE FROM anime_mapping")
    suspend fun clear()
}
