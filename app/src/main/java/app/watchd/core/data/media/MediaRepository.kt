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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

    suspend fun shelf(type: MediaType, shelf: MediaShelf, page: Int = 1): MediaPage {
        val path = type.tmdbPath
        val response = when (shelf) {
            MediaShelf.TrendingToday -> tmdb.trending(path, window = "day", page = page)
            MediaShelf.TrendingWeek -> tmdb.trending(path, window = "week", page = page)
            MediaShelf.NowPlaying -> tmdb.list(path, "now_playing", page)
            MediaShelf.Upcoming -> tmdb.list(path, "upcoming", page)
            MediaShelf.AiringToday -> tmdb.list(path, "airing_today", page)
            MediaShelf.OnTheAir -> tmdb.list(path, "on_the_air", page)
            MediaShelf.Popular -> tmdb.list(path, "popular", page)
            MediaShelf.TopRated -> tmdb.list(path, "top_rated", page)
        }
        return MediaPage(response.results.mapNotNull { it.toMediaItem(fallbackType = type) }, response.totalPages)
    }

    fun shelfPager(type: MediaType, shelf: MediaShelf): Flow<PagingData<MediaItem>> =
        Pager(PagingConfig(pageSize = PAGE_SIZE, enablePlaceholders = false)) {
            ShelfPagingSource(this, type, shelf)
        }.flow

    /**
     * Titles recommended across [seeds] (most recent first), ranked by how many seeds recommend
     * them and how high they appear. Seeds and [exclude] are left out.
     */
    suspend fun recommendedFor(
        seeds: List<Pair<MediaType, Long>>,
        exclude: Set<Pair<MediaType, Long>>,
    ): List<MediaItem> = coroutineScope {
        val lists = seeds.take(MAX_SEEDS).map { (type, id) ->
            async {
                runCatching { tmdb.recommendations(type.tmdbPath, id).results }.getOrDefault(emptyList())
                    .mapNotNull { it.toMediaItem(fallbackType = type) }
            }
        }.awaitAll()
        val scores = LinkedHashMap<Pair<MediaType, Long>, Pair<MediaItem, Int>>()
        lists.forEach { list ->
            list.forEachIndexed { index, item ->
                val key = item.type to item.tmdbId
                if (key in exclude || key in seeds) return@forEachIndexed
                val previous = scores[key]?.second ?: 0
                scores[key] = item to previous + RECOMMENDATION_DEPTH - index
            }
        }
        scores.values.sortedByDescending { it.second }.take(RECOMMENDED_COUNT).map { it.first }
    }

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
    private val serviceCache = ConcurrentHashMap<String, List<StreamingService>>()

    /** Keyword suggestions for the advanced filter, best matches first. */
    suspend fun keywords(query: String): List<Keyword> =
        tmdb.searchKeywords(query.trim()).results.take(KEYWORD_SUGGESTIONS).map { Keyword(it.id, it.name) }

    /** Streaming services in [region], most-watched first. */
    suspend fun streamingServices(type: MediaType, region: String): List<StreamingService> {
        val key = "${type.name}:$region"
        serviceCache[key]?.let { return it }
        return tmdb.providers(if (type == MediaType.Movie) "movie" else "tv", region).results
            .sortedBy { it.priority }
            .map { StreamingService(it.id, it.name, TmdbApi.poster(it.logoPath, size = "w92")) }
            .also { serviceCache[key] = it }
    }

    private companion object {
        const val PAGE_SIZE = 20
        const val MAX_SEEDS = 6
        const val RECOMMENDATION_DEPTH = 20
        const val RECOMMENDED_COUNT = 20
        const val KEYWORD_SUGGESTIONS = 12
    }
}

val MediaType.tmdbPath: String get() = if (this == MediaType.Movie) "movie" else "tv"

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
