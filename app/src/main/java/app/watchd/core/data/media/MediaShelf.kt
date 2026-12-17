package app.watchd.core.data.media

import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import kotlin.coroutines.cancellation.CancellationException

/** The ready-made lists on the Movies & TV tab. Some exist only for one type. */
enum class MediaShelf(val movie: Boolean, val tv: Boolean) {
    TrendingToday(movie = true, tv = true),
    TrendingWeek(movie = true, tv = true),
    NowPlaying(movie = true, tv = false),
    Upcoming(movie = true, tv = false),
    AiringToday(movie = false, tv = true),
    OnTheAir(movie = false, tv = true),
    Popular(movie = true, tv = true),
    TopRated(movie = true, tv = true),
    ;

    fun availableFor(type: MediaType): Boolean = if (type == MediaType.Movie) movie else tv

    companion object {
        fun forType(type: MediaType): List<MediaShelf> = entries.filter { it.availableFor(type) }
    }
}

data class MediaPage(val items: List<MediaItem>, val totalPages: Int)

class ShelfPagingSource(
    private val repository: MediaRepository,
    private val type: MediaType,
    private val shelf: MediaShelf,
) : PagingSource<Int, MediaItem>() {
    private val seen = mutableSetOf<Long>()

    override fun getRefreshKey(state: PagingState<Int, MediaItem>): Int? =
        state.anchorPosition?.let { state.closestPageToPosition(it)?.prevKey?.plus(1) }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, MediaItem> {
        val page = params.key ?: 1
        return try {
            val result = repository.shelf(type, shelf, page)
            LoadResult.Page(
                data = synchronized(seen) { result.items.filter { seen.add(it.tmdbId) } },
                prevKey = if (page == 1) null else page - 1,
                nextKey = if (page >= result.totalPages || page >= MAX_PAGE) null else page + 1,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }

    private companion object {
        const val MAX_PAGE = 500
    }
}
