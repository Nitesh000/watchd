package app.watchd.core.network.anilist

import kotlinx.serialization.json.JsonObject
import retrofit2.http.Body
import retrofit2.http.POST

/** AniList's single GraphQL endpoint. Public queries need no key. */
interface AniListApi {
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

    companion object {
        const val BASE_URL = "https://graphql.anilist.co/"
    }
}

@kotlinx.serialization.Serializable
data class GraphQlRequest(val query: String, val variables: JsonObject = JsonObject(emptyMap()))
