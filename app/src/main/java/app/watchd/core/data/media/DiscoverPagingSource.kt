package app.watchd.core.data.media

import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import kotlin.coroutines.cancellation.CancellationException

enum class DiscoverSort(val tmdbValue: String, val minVotes: Int?) {
    Popular("popularity.desc", null),
    TopRated("vote_average.desc", 300),
    Newest("primary_release_date.desc", 20),
    MostVoted("vote_count.desc", null),
}

data class DiscoverFilters(
    val type: MediaType = MediaType.Movie,
    val sort: DiscoverSort = DiscoverSort.Popular,
    val genreIds: Set<Int> = emptySet(),
    val language: String? = null,
    val country: String? = null,
    val year: Int? = null,
    /** Minimum TMDB rating out of 10. */
    val minRating: Int? = null,
    val includeAdult: Boolean = false,
) {
    val isDefault: Boolean get() = sort == DiscoverSort.Popular && activeCount == 0

    /** How many filters are set, for the badge on the filter button. Sort doesn't count. */
    val activeCount: Int get() = genreIds.size + listOf(language, country, year, minRating).count { it != null }

    fun cleared(): DiscoverFilters = DiscoverFilters(type = type, sort = sort, includeAdult = includeAdult)
}

class DiscoverPagingSource(
    private val tmdb: TmdbApi,
    private val filters: DiscoverFilters,
) : PagingSource<Int, MediaItem>() {
    /** TMDB pages shift while popularity changes; lazy lists must never see a duplicate key. */
    private val seen = mutableSetOf<Long>()

    override fun getRefreshKey(state: PagingState<Int, MediaItem>): Int? =
        state.anchorPosition?.let { state.closestPageToPosition(it)?.prevKey?.plus(1) }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, MediaItem> {
        val page = params.key ?: 1
        return try {
            val isTv = filters.type == MediaType.Tv
            // TV uses first_air_date for "newest".
            val sort = if (isTv &&
                filters.sort == DiscoverSort.Newest
            ) {
                "first_air_date.desc"
            } else {
                filters.sort.tmdbValue
            }
            val response = tmdb.discover(
                mediaType = if (isTv) "tv" else "movie",
                page = page,
                sortBy = sort,
                withGenres = filters.genreIds.takeIf { it.isNotEmpty() }?.joinToString(","),
                language = filters.language,
                country = filters.country,
                minVotes = filters.sort.minVotes,
                movieYear = filters.year.takeUnless { isTv },
                tvYear = filters.year.takeIf { isTv },
                includeAdult = filters.includeAdult,
                minRating = filters.minRating?.toDouble(),
            )
            LoadResult.Page(
                data = synchronized(seen) {
                    response.results.mapNotNull {
                        it.toMediaItem(fallbackType = filters.type)
                    }.filter { seen.add(it.tmdbId) }
                },
                prevKey = if (page == 1) null else page - 1,
                nextKey = if (page >= response.totalPages || page >= MAX_PAGE) null else page + 1,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }

    private companion object {
        /** TMDB rejects pages above 500. */
        const val MAX_PAGE = 500
    }
}
