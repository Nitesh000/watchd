package app.watchd.core.data.media

import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.core.network.tmdb.TmdbMediaDto
import app.watchd.core.network.tmdb.TmdbPage
import kotlin.coroutines.cancellation.CancellationException

/** TMDB discover sorts. [tvValue] where TV names the field differently; [movieOnly] where TV has none. */
enum class DiscoverSort(
    val tmdbValue: String,
    val minVotes: Int?,
    val tvValue: String = tmdbValue,
    val movieOnly: Boolean = false,
) {
    Popular("popularity.desc", null),
    TopRated("vote_average.desc", 300),
    Newest("primary_release_date.desc", 20, tvValue = "first_air_date.desc"),
    Oldest("primary_release_date.asc", 20, tvValue = "first_air_date.asc"),
    MostVoted("vote_count.desc", null),
    Title("title.asc", 20, tvValue = "name.asc"),
    Revenue("revenue.desc", null, movieOnly = true),
}

/** TMDB's `with_watch_monetization_types`. */
enum class Monetization(
    val tmdb: String,
) {
    Subscription("flatrate"),
    Free("free"),
    Ads("ads"),
    Rent("rent"),
    Buy("buy"),
}

/** TMDB's TV `with_status` codes. */
enum class TvStatus(val code: Int) { Returning(0), Planned(1), InProduction(2), Ended(3), Cancelled(4), Pilot(5) }

/** TMDB's TV `with_type` codes. */
enum class TvKind(val code: Int) {
    Documentary(0),
    News(1),
    Miniseries(2),
    Reality(3),
    Scripted(4),
    TalkShow(5),
    Video(6),
}

/** A TMDB keyword, such as "time travel" or "based on novel or book". */
data class Keyword(val id: Int, val name: String)

/** A streaming service in the user's region. */
data class StreamingService(val id: Int, val name: String, val logoUrl: String?)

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
    // Advanced filters. Discover honours them; a typed search can't.
    val keywords: Set<Keyword> = emptySet(),
    /** Titles with any of the chosen keywords, not all of them. */
    val anyKeyword: Boolean = false,
    /** Titles with any of the chosen genres, not all of them. */
    val anyGenre: Boolean = false,
    val excludedKeywords: Set<Keyword> = emptySet(),
    /** Runtime in minutes (episode runtime for TV). Either end can be open. */
    val runtimeMin: Int? = null,
    val runtimeMax: Int? = null,
    val minVotes: Int? = null,
    /** A release window, used instead of a single [year]. */
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    /** The region streaming filters apply in, such as "US". */
    val region: String = "US",
    val providers: Set<Int> = emptySet(),
    val excludedProviders: Set<Int> = emptySet(),
    val monetization: Set<Monetization> = emptySet(),
    val tvStatus: Set<TvStatus> = emptySet(),
    val tvKinds: Set<TvKind> = emptySet(),
) {
    /** How many advanced filters are set, for the Advanced section's badge. */
    val advancedCount: Int get() = keywords.size + excludedKeywords.size + providers.size + excludedProviders.size +
        monetization.size + tvStatus.size + tvKinds.size + listOf(
            runtimeMin != null || runtimeMax != null,
            minVotes != null,
            yearFrom != null || yearTo != null,
        ).count { it }

    val isDefault: Boolean get() = sort == DiscoverSort.Popular && activeCount == 0

    /** How many filters are set, for the badge on the filter button. Sort doesn't count. */
    val activeCount: Int get() = genreIds.size + excludedGenreIds.size +
        listOf(language, country, year, minRating).count { it != null } + advancedCount

    fun cleared(): DiscoverFilters = DiscoverFilters(
        type = type,
        sort = sort,
        includeAdult = includeAdult,
        query = query,
        region = region,
    )

    /** Whether a search result passes the filters TMDB's search endpoint can't apply. */
    fun matches(dto: TmdbMediaDto): Boolean =
        (
            if (anyGenre &&
                genreIds.isNotEmpty()
            ) {
                dto.genreIds.any { it in genreIds }
            } else {
                dto.genreIds.containsAll(genreIds)
            }
            ) &&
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
        val sort = if (isTv) filters.sort.tvValue else filters.sort.tmdbValue
        val from = filters.yearFrom?.let { "$it-01-01" }
        val to = filters.yearTo?.let { "$it-12-31" }
        val streaming = filters.providers.isNotEmpty() ||
            filters.excludedProviders.isNotEmpty() ||
            filters.monetization.isNotEmpty()
        return tmdb.discover(
            mediaType = mediaType,
            page = page,
            sortBy = sort,
            // TMDB: "," needs every one, "|" any of them.
            withGenres = filters.genreIds.joined(if (filters.anyGenre) "|" else ",") { it },
            withoutGenres = filters.excludedGenreIds.takeIf { it.isNotEmpty() }?.joinToString(","),
            language = filters.language,
            country = filters.country,
            minVotes = listOfNotNull(filters.sort.minVotes, filters.minVotes).maxOrNull(),
            movieYear = filters.year.takeUnless { isTv || from != null || to != null },
            tvYear = filters.year.takeIf { isTv && from == null && to == null },
            includeAdult = filters.includeAdult,
            minRating = filters.minRating?.toDouble(),
            withKeywords = filters.keywords.joined(if (filters.anyKeyword) "|" else ",") { it.id },
            withoutKeywords = filters.excludedKeywords.joined { it.id },
            runtimeMin = filters.runtimeMin,
            runtimeMax = filters.runtimeMax,
            movieFrom = from.takeUnless { isTv },
            movieTo = to.takeUnless { isTv },
            tvFrom = from.takeIf { isTv },
            tvTo = to.takeIf { isTv },
            watchRegion = filters.region.takeIf { streaming },
            // Any of the chosen services ("|"), as people pick the ones they pay for.
            withProviders = filters.providers.joined("|") { it },
            withoutProviders = filters.excludedProviders.joined("|") { it },
            monetization = filters.monetization.joined("|") { it.tmdb },
            tvStatus = filters.tvStatus.takeIf { isTv }?.joined("|") { it.code },
            tvType = filters.tvKinds.takeIf { isTv }?.joined("|") { it.code },
        )
    }

    private fun <T> Set<T>.joined(separator: String = ",", value: (T) -> Any): String? =
        takeIf { it.isNotEmpty() }?.joinToString(separator) { value(it).toString() }

    private companion object {
        /** TMDB rejects pages above 500. */
        const val MAX_PAGE = 500

        /** How many filtered-out search pages to skip past in one load. */
        const val SEARCH_LOOKAHEAD = 4
    }
}
