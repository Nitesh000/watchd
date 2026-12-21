package app.watchd.core.data.media

import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.core.network.tmdb.TmdbMediaDto
import app.watchd.core.network.tmdb.TmdbPage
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
    /** Genres to leave out (tap a genre twice). */
    val excludedGenreIds: Set<Int> = emptySet(),
    val language: String? = null,
    val country: String? = null,
    val year: Int? = null,
    /** Minimum TMDB rating out of 10. */
    val minRating: Int? = null,
    val includeAdult: Boolean = false,
    /** A title search. TMDB's search has no filters, so the other filters apply to each page here. */
    val query: String = "",
) {
    val isDefault: Boolean get() = sort == DiscoverSort.Popular && activeCount == 0

    /** How many filters are set, for the badge on the filter button. Sort doesn't count. */
    val activeCount: Int get() = genreIds.size + excludedGenreIds.size +
        listOf(language, country, year, minRating).count { it != null }

    fun cleared(): DiscoverFilters = DiscoverFilters(
        type = type,
        sort = sort,
        includeAdult = includeAdult,
        query = query,
    )

    /** Whether a search result passes the filters TMDB's search endpoint can't apply. */
    fun matches(dto: TmdbMediaDto): Boolean =
        dto.genreIds.containsAll(genreIds) &&
            dto.genreIds.none { it in excludedGenreIds } &&
            (language == null || dto.originalLanguage == language) &&
            (country == null || dto.originCountry.isEmpty() || country in dto.originCountry) &&
            (minRating == null || (dto.voteAverage ?: 0.0) >= minRating)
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
            var next = page
            var response: TmdbPage<TmdbMediaDto>
            var items: List<MediaItem>
            // A filtered search page can come back empty; read on a few pages so the grid isn't blank.
            do {
                response = fetch(next)
                items = synchronized(seen) {
                    response.results
                        .filter { filters.query.isBlank() || filters.matches(it) }
                        .mapNotNull { it.toMediaItem(fallbackType = filters.type) }
                        .filter { seen.add(it.tmdbId) }
                }
                next++
            } while (items.isEmpty() && next <= response.totalPages && next - page < SEARCH_LOOKAHEAD)
            val last = next - 1
            LoadResult.Page(
                data = items,
                prevKey = if (page == 1) null else page - 1,
                nextKey = if (last >= response.totalPages || last >= MAX_PAGE) null else last + 1,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }

    private suspend fun fetch(page: Int): TmdbPage<TmdbMediaDto> {
        val isTv = filters.type == MediaType.Tv
        val mediaType = if (isTv) "tv" else "movie"
        if (filters.query.isNotBlank()) {
            return tmdb.search(
                mediaType = mediaType,
                query = filters.query.trim(),
                page = page,
                includeAdult = filters.includeAdult,
                movieYear = filters.year.takeUnless { isTv },
                tvYear = filters.year.takeIf { isTv },
            )
        }
        // TV uses first_air_date for "newest".
        val sort = if (isTv && filters.sort == DiscoverSort.Newest) "first_air_date.desc" else filters.sort.tmdbValue
        return tmdb.discover(
            mediaType = mediaType,
            page = page,
            sortBy = sort,
            withGenres = filters.genreIds.takeIf { it.isNotEmpty() }?.joinToString(","),
            withoutGenres = filters.excludedGenreIds.takeIf { it.isNotEmpty() }?.joinToString(","),
            language = filters.language,
            country = filters.country,
            minVotes = filters.sort.minVotes,
            movieYear = filters.year.takeUnless { isTv },
            tvYear = filters.year.takeIf { isTv },
            includeAdult = filters.includeAdult,
            minRating = filters.minRating?.toDouble(),
        )
    }

    private companion object {
        /** TMDB rejects pages above 500. */
        const val MAX_PAGE = 500

        /** How many filtered-out search pages to skip past in one load. */
        const val SEARCH_LOOKAHEAD = 4
    }
}
