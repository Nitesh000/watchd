package app.watchd.core.network.anilist

import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.POST

/** AniList's single GraphQL endpoint. Public queries need no key. */
interface AniListApi {
    @POST(".")
    suspend fun threads(@Body body: GraphQlRequest): GraphQlResponse<ThreadPageData>

    @POST(".")
    suspend fun thread(@Body body: GraphQlRequest): GraphQlResponse<ThreadData>

    @POST(".")
    suspend fun threadComments(@Body body: GraphQlRequest): GraphQlResponse<CommentPageData>

    @POST(".")
    suspend fun viewerStats(@Body body: GraphQlRequest): GraphQlResponse<StatsViewerData>

    @POST(".")
    suspend fun tags(@Body body: GraphQlRequest): GraphQlResponse<TagCollectionData>

    @POST(".")
    suspend fun seasonal(@Body body: GraphQlRequest): GraphQlResponse<PageData<AniMediaDto>>

    @POST(".")
    suspend fun media(@Body body: GraphQlRequest): GraphQlResponse<MediaData>

    @POST(".")
    suspend fun mediaDetail(@Body body: GraphQlRequest): GraphQlResponse<MediaDetailData>

    @POST(".")
    suspend fun airing(@Body body: GraphQlRequest): GraphQlResponse<AiringPageData>

    @POST(".")
    suspend fun viewer(@Body body: GraphQlRequest): GraphQlResponse<ViewerData>

    @POST(".")
    suspend fun listEntry(@Body body: GraphQlRequest): GraphQlResponse<ListEntryData>

    @POST(".")
    suspend fun saveListEntry(@Body body: GraphQlRequest): GraphQlResponse<SaveListEntryData>

    /** Several aliased mutations in one request; the answer is keyed by alias. */
    @POST(".")
    suspend fun batch(@Body body: GraphQlRequest): GraphQlResponse<JsonObject>

    @POST(".")
    suspend fun deleteListEntry(@Body body: GraphQlRequest): GraphQlResponse<DeleteListEntryData>

    @POST(".")
    suspend fun listCollection(@Body body: GraphQlRequest): GraphQlResponse<ListCollectionData>

    @POST(".")
    suspend fun staff(@Body body: GraphQlRequest): GraphQlResponse<StaffData>

    @POST(".")
    suspend fun trends(@Body body: GraphQlRequest): GraphQlResponse<TrendPageData>

    @POST(".")
    suspend fun recommendations(@Body body: GraphQlRequest): GraphQlResponse<RecommendationPageData>

    @POST(".")
    suspend fun activities(@Body body: GraphQlRequest): GraphQlResponse<ActivityPageData>

    @POST(".")
    suspend fun activity(@Body body: GraphQlRequest): GraphQlResponse<ActivityData>

    @POST(".")
    suspend fun replies(@Body body: GraphQlRequest): GraphQlResponse<ReplyPageData>

    @POST(".")
    suspend fun users(@Body body: GraphQlRequest): GraphQlResponse<UserPageData>

    @POST(".")
    suspend fun user(@Body body: GraphQlRequest): GraphQlResponse<UserData>

    /** Posts, replies, likes and follows: all answer with the saved object's id. */
    @POST(".")
    suspend fun save(@Body body: GraphQlRequest): GraphQlResponse<SavedIdData>

    @POST(".")
    suspend fun studio(@Body body: GraphQlRequest): GraphQlResponse<StudioData>

    @POST(".")
    suspend fun review(@Body body: GraphQlRequest): GraphQlResponse<ReviewData>

    @POST(".")
    suspend fun rateRecommendation(@Body body: GraphQlRequest): GraphQlResponse<SavedRecommendationData>

    companion object {
        const val BASE_URL = "https://graphql.anilist.co/"
    }
}

@kotlinx.serialization.Serializable
data class GraphQlRequest(val query: String, val variables: JsonObject = JsonObject(emptyMap()))
