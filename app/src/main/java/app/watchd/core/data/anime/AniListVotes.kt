package app.watchd.core.data.anime

import app.watchd.core.data.auth.AniListAuthStore
import app.watchd.core.model.RecommendationVote
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.GraphQlRequest
import app.watchd.core.network.anilist.GraphQlResponse
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Hearts for AniList characters and staff, and up or down votes on recommendations. */
@Singleton
class AniListVotes @Inject constructor(
    private val api: AniListApi,
    private val auth: AniListAuthStore,
) {
    val canVote: Boolean get() = auth.currentToken() != null

    /** Hearts or un-hearts a character. AniList toggles, so the caller tracks the new state. */
    suspend fun toggleCharacter(id: Long) = toggle("character", id)

    /** Hearts or un-hearts a voice actor or other staff member. */
    suspend fun toggleStaff(id: Long) = toggle("staff", id)

    private suspend fun toggle(kind: String, id: Long) {
        api.save(GraphQlRequest(AniListQueries.TOGGLE_FAVOURITE, buildJsonObject { put(kind, id) })).orThrow()
    }

    /**
     * Sets your vote on the recommendation of [recommendedId] on [mediaId]'s page: 1 up, -1 down,
     * 0 none. Returns AniList's new total and your vote.
     */
    suspend fun rate(mediaId: Long, recommendedId: Long, vote: Int): RecommendationVote {
        val vars = buildJsonObject {
            put("media", mediaId)
            put("rec", recommendedId)
            put("rating", ratingName(vote))
        }
        val saved = api.rateRecommendation(GraphQlRequest(AniListQueries.RATE_RECOMMENDATION, vars)).orThrow().saved
            ?: throw IOException("No recommendation")
        return RecommendationVote(saved.rating, voteOf(saved.userRating))
    }

    private fun <T> GraphQlResponse<T>.orThrow(): T {
        errors.firstOrNull()?.let { throw IOException(it.message) }
        return data ?: throw IOException("AniList returned no data")
    }
}

internal fun ratingName(vote: Int) = when {
    vote > 0 -> "RATE_UP"
    vote < 0 -> "RATE_DOWN"
    else -> "NO_RATING"
}

internal fun voteOf(rating: String?) = when (rating) {
    "RATE_UP" -> 1
    "RATE_DOWN" -> -1
    else -> 0
}
