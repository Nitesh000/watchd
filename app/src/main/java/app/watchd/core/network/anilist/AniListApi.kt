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
