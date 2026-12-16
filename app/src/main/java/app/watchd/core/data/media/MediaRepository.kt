package app.watchd.core.data.media

import app.watchd.BuildConfig
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.core.network.tmdb.TmdbMediaDto
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaRepository @Inject constructor(private val tmdb: TmdbApi) {
    val isConfigured: Boolean get() = BuildConfig.TMDB_READ_TOKEN.isNotBlank()

    suspend fun trending(page: Int = 1): List<MediaItem> =
        tmdb.trending(page = page).results.mapNotNull { it.toMediaItem() }

    suspend fun search(query: String, includeAdult: Boolean): List<MediaItem> =
        tmdb.searchMulti(query, includeAdult = includeAdult).results.mapNotNull { it.toMediaItem() }
}

/** Maps a TMDB result to a [MediaItem], dropping people and other non-title results. */
internal fun TmdbMediaDto.toMediaItem(fallbackType: MediaType? = null): MediaItem? {
    val type = when (mediaType) {
        "movie" -> MediaType.Movie
        "tv" -> MediaType.Tv
        null -> fallbackType ?: return null
        else -> return null
    }
    return MediaItem(
        tmdbId = id,
        type = type,
        title = displayTitle,
        posterUrl = TmdbApi.poster(posterPath),
        backdropUrl = TmdbApi.backdrop(backdropPath),
        year = year,
        rating = voteAverage,
    )
}
