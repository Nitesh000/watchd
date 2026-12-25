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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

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
    ): WorksPage<MediaItem> {
        val result = tmdb.discover(
            mediaType = if (type == MediaType.Movie) "movie" else "tv",
            page = page,
            sortBy = if (type == MediaType.Movie) "primary_release_date.desc" else "first_air_date.desc",
            includeAdult = includeAdult,
            withCompanies = id.toString().takeUnless { network },
            withNetworks = id.toString().takeIf { network },
        )
        return WorksPage(
            result.results.mapNotNull { it.toMediaItem(fallbackType = type) },
            result.page < result.totalPages,
        )
    }

    /** An AniList studio's anime, newest first, without cancelled ones. */
    suspend fun studioWorks(id: Long, page: Int, includeAdult: Boolean): WorksPage<AnimeItem> {
        val media = studioPage(id, page).media
        return WorksPage(
            media.nodes.filter { (includeAdult || !it.isAdult) && it.status != "CANCELLED" }.map { it.toAnimeItem() },
            media.pageInfo.hasNextPage,
        )
    }

    private suspend fun studioPage(id: Long, page: Int): AniStudioPage {
        val vars = buildJsonObject {
            put("id", id)
            put("page", page)
        }
        val response = aniList.studio(GraphQlRequest(AniListQueries.STUDIO, vars))
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
        return response.data?.studio ?: throw IOException("No studio")
    }
}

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
