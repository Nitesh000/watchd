package app.watchd.core.data.anime

import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.watchd.core.model.AnimeItem
import kotlin.coroutines.cancellation.CancellationException

class AnimeBrowsePagingSource(
    private val repository: AnimeRepository,
    private val query: AnimeQuery,
) : PagingSource<Int, AnimeItem>() {
    /** Ids already loaded by this source, so lazy lists never see a duplicate key. */
    private val seen = mutableSetOf<Long>()

    override fun getRefreshKey(state: PagingState<Int, AnimeItem>): Int? =
        state.anchorPosition?.let { state.closestPageToPosition(it)?.prevKey?.plus(1) }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, AnimeItem> {
        val page = params.key ?: 1
        return try {
            val result = repository.browse(query, page)
            LoadResult.Page(
                // AniList can repeat a show across page boundaries while rankings shift.
                data = synchronized(seen) { result.items.filter { seen.add(it.aniListId) } },
                prevKey = if (page == 1) null else page - 1,
                nextKey = if (result.hasNext) page + 1 else null,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }
}
