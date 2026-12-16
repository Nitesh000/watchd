package app.watchd.core.data.media

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import app.watchd.BuildConfig
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.core.network.tmdb.TmdbGenre
import app.watchd.core.network.tmdb.TmdbMediaDto
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class MediaRepository @Inject constructor(private val tmdb: TmdbApi) {
    val isConfigured: Boolean get() = BuildConfig.TMDB_READ_TOKEN.isNotBlank()

    suspend fun trending(type: MediaType? = null, page: Int = 1): List<MediaItem> = tmdb.trending(
        mediaType = when (type) {
            MediaType.Movie -> "movie"
            MediaType.Tv -> "tv"
            null -> "all"
        },
        page = page,
    ).results.mapNotNull { it.toMediaItem(fallbackType = type) }

    suspend fun search(query: String, includeAdult: Boolean): List<MediaItem> =
        tmdb.searchMulti(query, includeAdult = includeAdult).results.mapNotNull { it.toMediaItem() }

    suspend fun genres(type: MediaType): List<TmdbGenre> {
        genreCache[type]?.let { return it }
        return tmdb.genres(if (type == MediaType.Movie) "movie" else "tv").genres.also { genreCache[type] = it }
    }

    fun discover(filters: DiscoverFilters): Flow<PagingData<MediaItem>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false)) {
            DiscoverPagingSource(tmdb, filters)
        }.flow

    private val genreCache = ConcurrentHashMap<MediaType, List<TmdbGenre>>()

    private companion object {
        const val PAGE_SIZE = 20
    }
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
