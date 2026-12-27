package app.watchd.core.data.credits

import androidx.paging.PagingSource
import androidx.paging.PagingState
import app.watchd.core.data.anime.toAnimeItem
import app.watchd.core.data.media.toMediaItem
import app.watchd.core.model.AnimeItem
import app.watchd.core.model.Company
import app.watchd.core.model.CompanyKind
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.model.WorksSort
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.AniStudioPage
import app.watchd.core.network.anilist.GraphQlRequest
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.core.network.tmdb.TmdbCompanyDetails
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** One page of a company's titles, and whether there's another. */
data class WorksPage<T>(val items: List<T>, val hasMore: Boolean)

/** About a company, network or studio, for the top of its page. */
data class CompanyProfile(
    val name: String,
    val logoUrl: String?,
    val description: String?,
    val headquarters: String?,
    val country: String?,
    val homepage: String?,
    val parent: Company?,
    val favourites: Int?,
    val animationStudio: Boolean,
    /** The Wikipedia article [description] came from, when TMDB had none. */
    val descriptionUrl: String? = null,
    /** Its page on TMDB or AniList, where wrong details can be fixed. */
    val sourceUrl: String,
)

/** Everything a production company, TV network or anime studio has made. */
@Singleton
class CompanyRepository @Inject constructor(
    private val tmdb: TmdbApi,
    private val aniList: AniListApi,
    private val logos: StudioLogos,
    private val wiki: CompanyWiki,
) {
    /** The company's page details; with no description of its own, its Wikipedia summary. */
    suspend fun profile(kind: CompanyKind, id: Long): CompanyProfile {
        val profile = ownProfile(kind, id)
        if (profile.description != null) return profile
        val about = wiki.about(profile.name) ?: return profile
        return profile.copy(description = about.text, descriptionUrl = about.url)
    }

    private suspend fun ownProfile(kind: CompanyKind, id: Long): CompanyProfile = when (kind) {
        CompanyKind.TmdbCompany -> tmdb.company(id).toProfile(CompanyKind.TmdbCompany, sourceUrl(kind, id))
        CompanyKind.TmdbNetwork -> tmdb.network(id).toProfile(CompanyKind.TmdbNetwork, sourceUrl(kind, id))
        CompanyKind.AniListStudio -> {
            val studio = studioPage(id, 1)
            CompanyProfile(
                name = studio.name,
                logoUrl = logos.logoFor(studio.name),
                description = null,
                headquarters = null,
                country = null,
                homepage = null,
                parent = null,
                favourites = studio.favourites,
                animationStudio = studio.isAnimationStudio,
                sourceUrl = studio.siteUrl ?: sourceUrl(kind, id),
            )
        }
    }

    /** A TMDB company's movies or shows, or a network's shows ([network]), newest first. */
    suspend fun tmdbWorks(
        id: Long,
        type: MediaType,
        network: Boolean,
        page: Int,
        includeAdult: Boolean,
        sort: WorksSort = WorksSort.Newest,
    ): WorksPage<MediaItem> {
        val result = tmdb.discover(
            mediaType = if (type == MediaType.Movie) "movie" else "tv",
            page = page,
            sortBy = tmdbSort(type, sort),
            minVotes = MIN_VOTES.takeIf { sort == WorksSort.TopRated },
            includeAdult = includeAdult,
            withCompanies = id.toString().takeUnless { network },
            withNetworks = id.toString().takeIf { network },
        )
        return WorksPage(
            result.results.mapNotNull { it.toMediaItem(fallbackType = type) },
            result.page < result.totalPages,
        )
    }

    /** An AniList studio's anime ([sort], newest first by default), without cancelled ones. */
    suspend fun studioWorks(
        id: Long,
        page: Int,
        includeAdult: Boolean,
        sort: WorksSort = WorksSort.Newest,
    ): WorksPage<AnimeItem> {
        val media = studioPage(id, page, aniListSort(sort)).media
        return WorksPage(
            media.nodes.filter { (includeAdult || !it.isAdult) && it.status != "CANCELLED" }.map { it.toAnimeItem() },
            media.pageInfo.hasNextPage,
        )
    }

    private suspend fun studioPage(id: Long, page: Int, sort: String = "START_DATE_DESC"): AniStudioPage {
        val vars = buildJsonObject {
            put("id", id)
            put("page", page)
            putJsonArray("sort") { add(sort) }
        }
        val response = aniList.studio(GraphQlRequest(AniListQueries.STUDIO, vars))
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
        return response.data?.studio ?: throw IOException("No studio")
    }
}

/** TMDB's discover order for [sort]. Top rated also needs a few votes, so one 10/10 vote doesn't lead. */
internal fun tmdbSort(type: MediaType, sort: WorksSort): String {
    val date = if (type == MediaType.Movie) "primary_release_date" else "first_air_date"
    return when (sort) {
        WorksSort.Newest -> "$date.desc"
        WorksSort.Oldest -> "$date.asc"
        WorksSort.Popular -> "popularity.desc"
        WorksSort.TopRated -> "vote_average.desc"
        WorksSort.Title -> if (type == MediaType.Movie) "title.asc" else "name.asc"
    }
}

internal fun aniListSort(sort: WorksSort): String = when (sort) {
    WorksSort.Newest -> "START_DATE_DESC"
    WorksSort.Oldest -> "START_DATE"
    WorksSort.Popular -> "POPULARITY_DESC"
    WorksSort.TopRated -> "SCORE_DESC"
    WorksSort.Title -> "TITLE_ROMAJI"
}

/** The orders a studio or company page offers. */
val CompanySorts = listOf(WorksSort.Newest, WorksSort.Oldest, WorksSort.Popular, WorksSort.TopRated)

private const val MIN_VOTES = 20

/** Where a company's details live, to read or correct them. */
fun sourceUrl(kind: CompanyKind, id: Long): String = when (kind) {
    CompanyKind.TmdbCompany -> "https://www.themoviedb.org/company/$id"
    CompanyKind.TmdbNetwork -> "https://www.themoviedb.org/network/$id"
    CompanyKind.AniListStudio -> "https://anilist.co/studio/$id"
}

private fun TmdbCompanyDetails.toProfile(kind: CompanyKind, sourceUrl: String) = CompanyProfile(
    name = name,
    logoUrl = TmdbApi.logo(logoPath),
    description = description?.trim()?.takeIf { it.isNotEmpty() },
    headquarters = headquarters?.trim()?.takeIf { it.isNotEmpty() },
    country = originCountry?.takeIf { it.isNotBlank() },
    homepage = homepage?.trim()?.takeIf { it.startsWith("http") },
    parent = parentCompany?.let { Company(it.id, it.name, kind, TmdbApi.logo(it.logoPath, size = "w185")) },
    favourites = null,
    animationStudio = false,
    sourceUrl = sourceUrl,
)

/**
 * Pages through [fetch] (1, 2, 3…), dropping repeats so lazy grids never see a duplicate key.
 *
 * With [matches] (a search), the server can't filter, so each load reads up to [SCAN_PAGES] pages
 * and keeps the matches, stopping once it has a screenful, and the search stops after
 * [MAX_SCAN_PAGE] pages, to stay well inside TMDB's and AniList's rate limits.
 */
class WorksPagingSource<T : Any>(
    private val key: (T) -> Any,
    private val matches: ((T) -> Boolean)? = null,
    private val fetch: suspend (page: Int) -> WorksPage<T>,
) : PagingSource<Int, T>() {
    private val seen = mutableSetOf<Any>()

    override fun getRefreshKey(state: PagingState<Int, T>): Int? = null

    @Suppress("TooGenericExceptionCaught")
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
        val first = params.key ?: 1
        return try {
            val found = mutableListOf<T>()
            var page = first
            var more: Boolean
            do {
                val result = fetch(page)
                val fresh = synchronized(seen) { result.items.filter { seen.add(key(it)) } }
                found += matches?.let { fresh.filter(it) } ?: fresh
                more = result.hasMore && result.items.isNotEmpty() && (matches == null || page < MAX_SCAN_PAGE)
                page++
                val readAhead = matches != null && found.size < WANTED && page - first < SCAN_PAGES
            } while (more && readAhead)
            LoadResult.Page(data = found, prevKey = null, nextKey = if (more) page else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }
}

private const val SCAN_PAGES = 5
private const val WANTED = 12
private const val MAX_SCAN_PAGE = 40
