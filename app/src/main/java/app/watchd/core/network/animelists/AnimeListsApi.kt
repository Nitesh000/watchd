package app.watchd.core.network.animelists

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Streaming

/**
 * Fribb's community anime-lists (github.com/Fribb/anime-lists): cross-site ids for ~40k anime,
 * including TMDB ids with the matching season and episode offset. Downloaded at runtime, never
 * bundled, and credited in the app.
 */
interface AnimeListsApi {
    @Streaming
    @GET("Fribb/anime-lists/master/anime-list-full.json")
    suspend fun fullList(): ResponseBody

    companion object {
        const val BASE_URL = "https://raw.githubusercontent.com/"
    }
}

@Serializable
data class FribbEntry(
    @SerialName("anilist_id") val anilistId: Long? = null,
    @SerialName("mal_id") val malId: Long? = null,
    /** `{"tv": 123}` or `{"movie": [456]}`; the movie value is sometimes a list. */
    @SerialName("themoviedb_id") val tmdb: JsonElement? = null,
    val season: Map<String, Int>? = null,
    @SerialName("episode_offset") val episodeOffset: Map<String, Int>? = null,
)
