package app.watchd.core.network.tmdb

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

/** TMDB v3, authenticated with a v4 read-access token (see [TmdbAuthInterceptor]). */
interface TmdbApi {
    @GET("trending/{mediaType}/{window}")
    suspend fun trending(
        @Path("mediaType") mediaType: String = "all",
        @Path("window") window: String = "week",
        @Query("page") page: Int = 1,
        @Query("language") language: String? = null,
    ): TmdbPage<TmdbMediaDto>

    @GET("search/multi")
    suspend fun searchMulti(
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false,
    ): TmdbPage<TmdbMediaDto>

    /** Title search within one type; the discover filters don't apply here, so the app filters the page itself. */
    @GET("search/{mediaType}")
    suspend fun search(
        @Path("mediaType") mediaType: String,
        @Query("query") query: String,
        @Query("page") page: Int = 1,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("primary_release_year") movieYear: Int? = null,
        @Query("first_air_date_year") tvYear: Int? = null,
    ): TmdbPage<TmdbMediaDto>

    @GET("discover/{mediaType}")
    suspend fun discover(
        @Path("mediaType") mediaType: String,
        @Query("page") page: Int = 1,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("with_genres") withGenres: String? = null,
        @Query("without_genres") withoutGenres: String? = null,
        @Query("with_original_language") language: String? = null,
        @Query("with_origin_country") country: String? = null,
        @Query("vote_count.gte") minVotes: Int? = null,
        @Query("primary_release_year") movieYear: Int? = null,
        @Query("first_air_date_year") tvYear: Int? = null,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("vote_average.gte") minRating: Double? = null,
        @Query("with_keywords") withKeywords: String? = null,
        @Query("without_keywords") withoutKeywords: String? = null,
        @Query("with_runtime.gte") runtimeMin: Int? = null,
        @Query("with_runtime.lte") runtimeMax: Int? = null,
        @Query("primary_release_date.gte") movieFrom: String? = null,
        @Query("primary_release_date.lte") movieTo: String? = null,
        @Query("first_air_date.gte") tvFrom: String? = null,
        @Query("first_air_date.lte") tvTo: String? = null,
        @Query("watch_region") watchRegion: String? = null,
        @Query("with_watch_providers") withProviders: String? = null,
        @Query("without_watch_providers") withoutProviders: String? = null,
        @Query("with_watch_monetization_types") monetization: String? = null,
        @Query("with_status") tvStatus: String? = null,
        @Query("with_type") tvType: String? = null,
        @Query("with_companies") withCompanies: String? = null,
        @Query("with_networks") withNetworks: String? = null,
    ): TmdbPage<TmdbMediaDto>

    @GET("search/keyword")
    suspend fun searchKeywords(@Query("query") query: String, @Query("page") page: Int = 1): TmdbPage<TmdbKeyword>

    /** Every streaming service TMDB (JustWatch) knows in a region, with its display priority. */
    @GET("watch/providers/{mediaType}")
    suspend fun providers(
        @Path("mediaType") mediaType: String,
        @Query("watch_region") region: String,
    ): TmdbProviderList

    /** TMDB's curated lists: popular, top_rated, now_playing, upcoming (movie); airing_today, on_the_air (tv). */
    @GET("{mediaType}/{list}")
    suspend fun list(
        @Path("mediaType") mediaType: String,
        @Path("list") list: String,
        @Query("page") page: Int = 1,
        @Query("region") region: String? = null,
    ): TmdbPage<TmdbMediaDto>

    @GET("{mediaType}/{id}/recommendations")
    suspend fun recommendations(
        @Path("mediaType") mediaType: String,
        @Path("id") id: Long,
        @Query("page") page: Int = 1,
    ): TmdbPage<TmdbMediaDto>

    @GET("genre/{mediaType}/list")
    suspend fun genres(@Path("mediaType") mediaType: String): TmdbGenres

    @GET("movie/{id}")
    suspend fun movie(
        @Path("id") id: Long,
        @Query("append_to_response") append: String = DETAIL_APPENDS,
        /** "no-cache" on a pull to refresh; null uses the HTTP cache. */
        @Header("Cache-Control") cacheControl: String? = null,
    ): TmdbDetailsDto

    @GET("tv/{id}")
    suspend fun tv(
        @Path("id") id: Long,
        @Query("append_to_response") append: String = DETAIL_APPENDS,
        @Header("Cache-Control") cacheControl: String? = null,
    ): TmdbDetailsDto

    @GET("person/{id}")
    suspend fun person(
        @Path("id") id: Long,
        @Query("append_to_response") append: String = "combined_credits",
    ): TmdbPersonDto

    @GET("company/{id}")
    suspend fun company(@Path("id") id: Long): TmdbCompanyDetails

    @GET("network/{id}")
    suspend fun network(@Path("id") id: Long): TmdbCompanyDetails

    @GET("search/company")
    suspend fun searchCompany(@Query("query") query: String): TmdbCompanySearch

    @GET("tv/{id}/season/{season}")
    suspend fun season(
        @Path("id") id: Long,
        @Path("season") season: Int,
        @Header("Cache-Control") cacheControl: String? = null,
    ): TmdbSeasonDto

    companion object {
        const val BASE_URL = "https://api.themoviedb.org/3/"
        const val IMAGE_BASE = "https://image.tmdb.org/t/p/"
        const val DETAIL_APPENDS = "videos,credits,watch/providers,keywords,similar,recommendations,external_ids"

        fun poster(path: String?, size: String = "w342"): String? = path?.let { "$IMAGE_BASE$size$it" }
        fun backdrop(path: String?, size: String = "w1280"): String? = path?.let { "$IMAGE_BASE$size$it" }
        fun logo(path: String?, size: String = "w300"): String? = path?.let { "$IMAGE_BASE$size$it" }
        fun original(path: String?): String? = path?.let { "${IMAGE_BASE}original$it" }
    }
}
