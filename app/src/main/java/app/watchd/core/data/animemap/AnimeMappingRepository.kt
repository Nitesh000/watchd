package app.watchd.core.data.animemap

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import app.watchd.core.database.AnimeMappingDao
import app.watchd.core.database.AnimeMappingEntity
import app.watchd.core.network.animelists.AnimeListsApi
import app.watchd.core.network.animelists.FribbEntry
import java.io.InputStream
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.DecodeSequenceMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeToSequence
import kotlinx.serialization.json.longOrNull

/** Where an AniList entry's episodes live on TMDB/Trakt. */
data class AnimeMapping(val tmdbTvId: Long?, val tmdbMovieId: Long?, val season: Int?, val episodeOffset: Int) {
    /** TMDB/Trakt episode number for AniList episode [anilistEpisode]. */
    fun episodeNumber(anilistEpisode: Int): Int = anilistEpisode + episodeOffset
}

/**
 * AniList splits each season (and each cour) into its own entry, while Trakt and TMDB have one show
 * with seasons. This maps one to the other using Fribb's anime-lists, cached in Room and refreshed weekly.
 */
@Singleton
class AnimeMappingRepository @Inject constructor(
    private val api: AnimeListsApi,
    private val dao: AnimeMappingDao,
    private val prefs: DataStore<Preferences>,
    private val json: Json,
    private val clock: Clock,
) {
    private val refreshLock = Mutex()

    suspend fun mappingFor(anilistId: Long): AnimeMapping? {
        ensureFresh()
        return dao.get(anilistId)?.let { AnimeMapping(it.tmdbTvId, it.tmdbMovieId, it.season, it.episodeOffset) }
    }

    /** Downloads the list when the cache is empty or older than a week. Failures keep the old cache. */
    suspend fun ensureFresh(force: Boolean = false) = refreshLock.withLock {
        val last = prefs.data.first()[LAST_REFRESH] ?: 0L
        val stale = clock.millis() - last > MAX_AGE.toMillis()
        if (!force && !stale && dao.count() > 0) return@withLock
        runCatching {
            val entities = withContext(Dispatchers.IO) { api.fullList().byteStream().use { parse(it) } }
            if (entities.isNotEmpty()) {
                dao.replaceAll(entities)
                prefs.edit { it[LAST_REFRESH] = clock.millis() }
            }
        }
    }

    internal fun parse(stream: InputStream): List<AnimeMappingEntity> =
        json.decodeToSequence<FribbEntry>(stream, DecodeSequenceMode.ARRAY_WRAPPED)
            .mapNotNull { it.toEntity() }
            .toList()

    private companion object {
        val LAST_REFRESH = longPreferencesKey("anime_mapping_refreshed_at")
        val MAX_AGE: Duration = Duration.ofDays(7)
    }
}

internal fun FribbEntry.toEntity(): AnimeMappingEntity? {
    val anilist = anilistId ?: return null
    val ids = tmdb as? JsonObject ?: return null
    val tv = ids["tv"]?.firstLong()
    val movie = ids["movie"]?.firstLong()
    if (tv == null && movie == null) return null
    return AnimeMappingEntity(
        anilistId = anilist,
        malId = malId,
        tmdbTvId = tv,
        tmdbMovieId = movie,
        season = season?.get("tmdb"),
        episodeOffset = episodeOffset?.get("tmdb") ?: 0,
    )
}

private fun JsonElement.firstLong(): Long? = when (this) {
    is JsonPrimitive -> longOrNull
    is JsonArray -> (firstOrNull() as? JsonPrimitive)?.longOrNull
    else -> null
}
