package app.watchd.core.data.progress

import app.watchd.core.data.media.MediaRepository
import app.watchd.core.network.tmdb.TmdbApi
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Trakt has no images, so posters come from TMDB by id. Results are memoised for the process. */
@Singleton
class PosterResolver @Inject constructor(
    private val tmdb: TmdbApi,
    private val media: MediaRepository,
) {
    private val shows = ConcurrentHashMap<Long, String>()
    private val movies = ConcurrentHashMap<Long, String>()

    suspend fun showPoster(tmdbId: Long?): String? = resolve(tmdbId, shows) { tmdb.tv(it, append = "").posterPath }

    suspend fun moviePoster(tmdbId: Long?): String? = resolve(tmdbId, movies) { tmdb.movie(it, append = "").posterPath }

    private suspend fun resolve(id: Long?, cache: MutableMap<Long, String>, fetch: suspend (Long) -> String?): String? {
        if (id == null || !media.isConfigured) return null
        cache[id]?.let { return it }
        return runCatching { fetch(id) }.getOrNull()?.also { cache[id] = it }
    }
}
