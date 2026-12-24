package app.watchd.core.data.anime

import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.watchd.core.model.AnimeItem
import app.watchd.core.network.anilist.AniMediaDto
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AnimeBrowsePagingSource(
    private val repository: AnimeRepository,
    private val query: AnimeQuery,
) : PagingSource<Int, AnimeItem>() {
    /** Ids already loaded by this source, so lazy lists never see a duplicate key. */
    private val seen = mutableSetOf<Long>()

    /** "Has any" of several tags: AniList only matches all, so one list per tag is merged. */
    private val merge = query.takeIf { it.anyTag && it.tags.size > 1 }?.let { TagMerge(repository, it) }

    override fun getRefreshKey(state: PagingState<Int, AnimeItem>): Int? =
        if (merge != null) null else state.anchorPosition?.let { state.closestPageToPosition(it)?.prevKey?.plus(1) }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, AnimeItem> {
        val page = params.key ?: 1
        return try {
            if (merge != null) {
                val (items, more) = merge.next(params.loadSize)
                return LoadResult.Page(
                    data = synchronized(seen) { items.filter { seen.add(it.aniListId) } },
                    prevKey = null,
                    nextKey = if (more) page + 1 else null,
                )
            }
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

/**
 * A k-way merge of one AniList list per tag, in the chosen sort. Every stream keeps its head
 * loaded, so the next item out is always the best of all of them; a title with several of the
 * tags appears once.
 */
internal class TagMerge(private val repository: AnimeRepository, query: AnimeQuery) {
    private class Stream(val query: AnimeQuery) {
        val buffer = ArrayDeque<AniMediaDto>()
        var page = 1
        var hasNext = true
    }

    private val streams = query.tags.map { tag -> Stream(query.copy(tags = setOf(tag), anyTag = false)) }
    private val order = mergeOrder(query.sort)
    private val emitted = mutableSetOf<Long>()
    private val lock = Mutex()

    suspend fun next(count: Int): Pair<List<AnimeItem>, Boolean> = lock.withLock {
        val out = mutableListOf<AnimeItem>()
        while (out.size < count) {
            refill()
            val head = streams.filter { it.buffer.isNotEmpty() }.minWithOrNull { a, b ->
                order.compare(a.buffer.first(), b.buffer.first())
            } ?: break
            val media = head.buffer.removeFirst()
            if (emitted.add(media.id)) out += media.toAnimeItem()
        }
        out to streams.any { it.buffer.isNotEmpty() || it.hasNext }
    }

    private suspend fun refill() = coroutineScope {
        streams.filter { it.buffer.isEmpty() && it.hasNext }.map { stream ->
            async {
                val (media, hasNext) = repository.browseMedia(stream.query, stream.page)
                stream.buffer.addAll(media)
                stream.page++
                stream.hasNext = hasNext && media.isNotEmpty()
            }
        }.awaitAll()
    }
}

/** The same order AniList sorts by, so merged lists interleave correctly. Ties go to the newer id. */
internal fun mergeOrder(sort: AnimeSort): Comparator<AniMediaDto> {
    fun desc(key: (AniMediaDto) -> Long?): Comparator<AniMediaDto> =
        compareByDescending<AniMediaDto> { key(it) ?: Long.MIN_VALUE }
    val start: (AniMediaDto) -> Long? = { m ->
        m.startDate?.year?.let { year ->
            year * DATE_YEAR + (m.startDate.month ?: 0) * DATE_MONTH +
                (m.startDate.day ?: 0)
        }
            ?.toLong()
    }
    val primary = when (sort) {
        AnimeSort.Trending -> desc { it.trending?.toLong() }
        AnimeSort.Popularity -> desc { it.popularity?.toLong() }
        AnimeSort.Score -> desc { it.averageScore?.toLong() }
        AnimeSort.Favourites -> desc { it.favourites?.toLong() }
        AnimeSort.Newest -> desc(start)
        AnimeSort.Oldest -> compareBy<AniMediaDto> { start(it) ?: Long.MAX_VALUE }
        AnimeSort.Title -> compareBy { it.title.romaji.orEmpty().lowercase() }
        AnimeSort.MostEpisodes -> desc { it.episodes?.toLong() }
        AnimeSort.MostChapters -> desc { it.chapters?.toLong() }
        AnimeSort.Longest -> desc { it.duration?.toLong() }
        AnimeSort.RecentlyUpdated -> desc { it.updatedAt }
        AnimeSort.RecentlyAdded -> desc { it.id }
    }
    return primary.thenByDescending { it.id }
}

private const val DATE_YEAR = 10_000
private const val DATE_MONTH = 100
