package app.watchd.core.data.credits

import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.watchd.core.data.anime.toAnimeItem
import app.watchd.core.data.media.toMediaItem
import app.watchd.core.model.AnimeItem
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.GraphQlRequest
import app.watchd.core.network.tmdb.TmdbApi
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** One page of a company's titles, and whether there's another. */
data class WorksPage<T>(val items: List<T>, val hasMore: Boolean)

/** Everything a production company, TV network or anime studio has made. */
@Singleton
class CompanyRepository @Inject constructor(
    private val tmdb: TmdbApi,
    private val aniList: AniListApi,
) {
    /** A TMDB company's movies or shows, or a network's shows ([network]), most popular first. */
    suspend fun tmdbWorks(
        id: Long,
        type: MediaType,
        network: Boolean,
        page: Int,
        includeAdult: Boolean,
    ): WorksPage<MediaItem> {
        val result = tmdb.discover(
            mediaType = if (type == MediaType.Movie) "movie" else "tv",
            page = page,
            includeAdult = includeAdult,
            withCompanies = id.toString().takeUnless { network },
            withNetworks = id.toString().takeIf { network },
        )
        return WorksPage(
            result.results.mapNotNull { it.toMediaItem(fallbackType = type) },
            result.page < result.totalPages,
        )
    }

    /** An AniList studio's anime, most popular first. */
    suspend fun studioWorks(id: Long, page: Int, includeAdult: Boolean): WorksPage<AnimeItem> {
        val vars = buildJsonObject {
            put("id", id)
            put("page", page)
        }
        val response = aniList.studio(GraphQlRequest(AniListQueries.STUDIO, vars))
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
        val media = response.data?.studio?.media ?: throw IOException("No studio")
        return WorksPage(
            media.nodes.filter { includeAdult || !it.isAdult }.map { it.toAnimeItem() },
            media.pageInfo.hasNextPage,
        )
    }
}

/** Pages through [fetch] (1, 2, 3…), dropping repeats so lazy grids never see a duplicate key. */
class WorksPagingSource<T : Any>(
    private val key: (T) -> Any,
    private val fetch: suspend (page: Int) -> WorksPage<T>,
) : PagingSource<Int, T>() {
    private val seen = mutableSetOf<Any>()

    override fun getRefreshKey(state: PagingState<Int, T>): Int? = null

    @Suppress("TooGenericExceptionCaught")
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
        val page = params.key ?: 1
        return try {
            val result = fetch(page)
            LoadResult.Page(
                data = synchronized(seen) { result.items.filter { seen.add(key(it)) } },
                prevKey = null,
                nextKey = if (result.hasMore && result.items.isNotEmpty()) page + 1 else null,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }
}
