package app.watchd.core.network.trakt

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Trakt API v2. Headers and bearer token are added by [TraktHeadersInterceptor]. */
interface TraktApi {
    // --- OAuth ---
    @POST("oauth/token")
    suspend fun exchangeCode(@Body body: TraktTokenRequest): TraktToken

    @POST("oauth/revoke")
    suspend fun revoke(@Body body: TraktRevokeRequest)

    @GET("users/settings")
    suspend fun userSettings(): TraktUserSettings

    // --- Continue watching ---
    @GET("sync/watched/shows")
    suspend fun watchedShows(@Query("extended") extended: String = "noseasons"): List<TraktWatchedShow>

    @GET("shows/{id}/progress/watched")
    suspend fun showProgress(
        @Path("id") traktId: Long,
        @Query("hidden") hidden: Boolean = false,
        @Query("specials") specials: Boolean = false,
        @Query("count_specials") countSpecials: Boolean = false,
    ): TraktShowProgress

    @GET("calendars/my/shows/{start}/{days}")
    suspend fun myShowsCalendar(
        @Path("start") startDate: String,
        @Path("days") days: Int,
    ): List<TraktCalendarEntry>

    @GET("sync/watchlist/{type}/{sort}")
    suspend fun watchlist(
        @Path("type") type: String = "movies,shows",
        @Path("sort") sort: String = "added",
    ): List<TraktListItem>

    // --- Mark watched ---
    @POST("sync/history")
    suspend fun addToHistory(@Body body: TraktSyncItems): TraktSyncResponse

    @POST("sync/history/remove")
    suspend fun removeFromHistory(@Body body: TraktSyncItems): TraktSyncResponse

    @POST("sync/watchlist")
    suspend fun addToWatchlist(@Body body: TraktSyncItems): TraktSyncResponse

    @POST("sync/watchlist/remove")
    suspend fun removeFromWatchlist(@Body body: TraktSyncItems): TraktSyncResponse

    /** Looks up Trakt ids from a TMDB id. [type] is "movie" or "show". */
    @GET("search/tmdb/{id}")
    suspend fun lookupTmdb(@Path("id") tmdbId: Long, @Query("type") type: String): List<TraktSearchResult>

    // --- Ratings, comments, stats ---
    @GET("{type}/{id}/ratings")
    suspend fun ratings(@Path("type") type: String, @Path("id") id: String): TraktRatings

    @GET("shows/{id}/seasons/{season}/episodes/{episode}/ratings")
    suspend fun episodeRatings(
        @Path("id") id: String,
        @Path("season") season: Int,
        @Path("episode") episode: Int,
    ): TraktRatings

    @GET("{type}/{id}/comments/{sort}")
    suspend fun comments(
        @Path("type") type: String,
        @Path("id") id: String,
        @Path("sort") sort: String = "likes",
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
    ): List<TraktComment>

    @GET("shows/{id}/seasons/{season}/episodes/{episode}/comments/{sort}")
    suspend fun episodeComments(
        @Path("id") id: String,
        @Path("season") season: Int,
        @Path("episode") episode: Int,
        @Path("sort") sort: String = "likes",
        @Query("page") page: Int = 1,
    ): List<TraktComment>

    @GET("comments/{id}/replies")
    suspend fun replies(@Path("id") commentId: Long, @Query("page") page: Int = 1): List<TraktComment>

    @POST("comments")
    suspend fun postComment(@Body body: TraktPostComment): TraktComment

    @POST("comments/{id}/replies")
    suspend fun reply(@Path("id") commentId: Long, @Body body: TraktReply): TraktComment

    @POST("comments/{id}/like")
    suspend fun like(@Path("id") commentId: Long)

    @retrofit2.http.DELETE("comments/{id}/like")
    suspend fun unlike(@Path("id") commentId: Long)

    /** Watch history for one item; an empty list means it hasn't been watched. */
    @GET("sync/history/{type}/{id}")
    suspend fun history(
        @Path("type") type: String,
        @Path("id") traktId: Long,
        @Query("limit") limit: Int = 1,
    ): List<TraktHistoryItem>

    @GET("shows/{id}/seasons/{season}/episodes/{episode}")
    suspend fun episode(
        @Path("id") showId: Long,
        @Path("season") season: Int,
        @Path("episode") episode: Int,
    ): TraktEpisode

    @GET("users/me/stats")
    suspend fun myStats(): TraktStats

    companion object {
        const val BASE_URL = "https://api.trakt.tv/"
        const val AUTHORIZE_URL = "https://trakt.tv/oauth/authorize"
        const val API_VERSION = "2"
    }
}
