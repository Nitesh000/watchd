package app.watchd.core.network.wikipedia

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path

/**
 * Wikipedia's page summaries, used for a company's description when TMDB has none. Text is
 * CC BY-SA and credited where it's shown. Wikimedia asks clients to identify themselves.
 */
interface WikipediaApi {
    @GET("page/summary/{title}")
    suspend fun summary(
        @Path("title") title: String,
        @Header("User-Agent") userAgent: String = USER_AGENT,
    ): WikiSummary

    companion object {
        const val BASE_URL = "https://en.wikipedia.org/api/rest_v1/"
        const val USER_AGENT = "Watchd/1 (Android app; https://github.com/Nitesh000/watchd)"
    }
}

@Serializable
data class WikiSummary(
    /** "standard" for an article; "disambiguation" for a list of meanings. */
    val type: String = "",
    val title: String = "",
    val description: String? = null,
    val extract: String? = null,
    @SerialName("content_urls") val contentUrls: WikiUrls? = null,
)

@Serializable
data class WikiUrls(val mobile: WikiPage? = null, val desktop: WikiPage? = null)

@Serializable
data class WikiPage(val page: String? = null)
