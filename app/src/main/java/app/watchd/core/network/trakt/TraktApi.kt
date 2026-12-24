package app.watchd.core.network.trakt

import kotlinx.serialization.json.JsonElement
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Trakt API v2. Headers and bearer token are added by [TraktHeadersInterceptor]. */
@Suppress("TooManyFunctions")
interface TraktApi {
    // --- OAuth (always on auth.trakt.tv, never the API host) ---
    @POST("$AUTH_URL/oauth/token")
    suspend fun exchangeCode(@Body body: TraktTokenRequest): TraktToken

    @POST("$AUTH_URL/oauth/revoke")
    suspend fun revoke(@Body body: TraktRevokeRequest)

    @GET("users/settings")
    suspend fun userSettings(): TraktUserSettings

    // --- Continue watching ---
    @GET("sync/watched/shows")
    suspend fun watchedShows(@Query("extended") extended: String = "full,noseasons"): List<TraktWatchedShow>

    /** Shows hidden from Up next ("progress"), on Trakt and every app that uses it. */
    @GET("users/hidden/progress_watched")
    suspend fun hiddenProgress(
        @Query("type") type: String = "show",
        @Query("limit") limit: Int = 1000,
    ): List<TraktHiddenItem>

    @POST("users/hidden/progress_watched")
    suspend fun hideProgress(@Body body: TraktSyncItems)

    @POST("users/hidden/progress_watched/remove")
    suspend fun unhideProgress(@Body body: TraktSyncItems)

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

    @POST("sync/favorites")
    suspend fun addToFavorites(@Body body: TraktSyncItems): TraktSyncResponse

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

    // --- History, ratings, export ---
    /** Full watch history, newest first. The page count comes back in the X-Pagination-Page-Count header. */
    @GET("sync/history")
    suspend fun historyPage(
        @Query("start_at") startAt: String?,
        @Query("page") page: Int,
        @Query("limit") limit: Int = HISTORY_PAGE_SIZE,
        @Query("extended") extended: String = "full",
    ): Response<List<TraktHistoryEntry>>

    /** [type] is "movies", "shows", "seasons" or "episodes". */
    @GET("sync/ratings/{type}")
    suspend fun myRatings(@Path("type") type: String): List<TraktRatingItem>

    @POST("sync/ratings")
    suspend fun addRatings(@Body body: TraktRatingsBody): TraktSyncResponse

    @POST("sync/ratings/remove")
    suspend fun removeRatings(@Body body: TraktRatingsBody): TraktSyncResponse

    @GET("search/{type}")
    suspend fun search(
        @Path("type") type: String,
        @Query("query") query: String,
        @Query("years") year: Int? = null,
        @Query("limit") limit: Int = 1,
    ): List<TraktSearchResult>

    /** Any sync endpoint as raw JSON, for the Trakt export. [path] is relative to sync/, such as "watched/shows". */
    @GET("sync/{path}")
    suspend fun rawSync(@Path("path", encoded = true) path: String): JsonElement

    // --- People and lists ---
    /** [id] is a username slug or "me". Private profiles answer 401 unless you follow them. */
    @GET("users/{id}")
    suspend fun user(@Path("id") id: String, @Query("extended") extended: String = "full"): TraktProfile

    @GET("users/{id}/stats")
    suspend fun userStats(@Path("id") id: String): TraktStats

    /** What a user has watched; with "full" each title carries its runtime. */
    @GET("users/{id}/watched/movies")
    suspend fun userWatchedMovies(
        @Path("id") id: String,
        @Query("extended") extended: String = "full",
    ): List<TraktWatchedMovie>

    @GET("users/{id}/watched/shows")
    suspend fun userWatchedShows(
        @Path("id") id: String,
        @Query("extended") extended: String = "full,noseasons",
    ): List<TraktWatchedShow>

    @GET("users/{id}/followers")
    suspend fun followers(@Path("id") id: String, @Query("extended") extended: String = "full"): List<TraktFollow>

    @GET("users/{id}/following")
    suspend fun following(@Path("id") id: String, @Query("extended") extended: String = "full"): List<TraktFollow>

    @POST("users/{id}/follow")
    suspend fun follow(@Path("id") id: String): TraktFollowResult

    @DELETE("users/{id}/follow")
    suspend fun unfollow(@Path("id") id: String): Response<Unit>

    @GET("users/{id}/watching")
    suspend fun watching(@Path("id") id: String): Response<TraktWatching>

    @GET("users/{id}/history")
    suspend fun userHistory(
        @Path("id") id: String,
        @Query("limit") limit: Int = 30,
        @Query("extended") extended: String = "full",
    ): List<TraktHistoryEntry>

    @GET("users/{id}/watchlist/{type}/{sort}")
    suspend fun userWatchlist(
        @Path("id") id: String,
        @Path("type") type: String = "movies,shows",
        @Path("sort") sort: String = "added",
    ): List<TraktListItem>

    @GET("users/{id}/lists")
    suspend fun lists(@Path("id") id: String): List<TraktCustomList>

    @GET("users/{id}/lists/{list}/items/{type}")
    suspend fun listItems(
        @Path("id") id: String,
        @Path("list") list: Long,
        @Path("type") type: String = "movie,show",
    ): List<TraktListItem>

    @POST("users/me/lists")
    suspend fun createList(@Body body: TraktNewList): TraktCustomList

    @DELETE("users/me/lists/{list}")
    suspend fun deleteList(@Path("list") list: Long): Response<Unit>

    @POST("users/me/lists/{list}/items")
    suspend fun addToList(@Path("list") list: Long, @Body body: TraktSyncItems): TraktSyncResponse

    @POST("users/me/lists/{list}/items/remove")
    suspend fun removeFromList(@Path("list") list: Long, @Body body: TraktSyncItems): TraktSyncResponse

    companion object {
        const val BASE_URL = "https://api.trakt.tv/"
        const val AUTH_URL = "https://auth.trakt.tv"
        const val AUTHORIZE_URL = "$AUTH_URL/oauth/authorize"
        const val API_VERSION = "2"
        const val HISTORY_PAGE_SIZE = 250
    }
}
