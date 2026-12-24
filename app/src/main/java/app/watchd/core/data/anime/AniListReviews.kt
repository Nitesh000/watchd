package app.watchd.core.data.anime

import app.watchd.core.data.auth.AniListAuthStore
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.data.social.withoutSpoilers
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.AniReview
import app.watchd.core.network.anilist.GraphQlRequest
import app.watchd.core.network.anilist.GraphQlResponse
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A review in full. [body] has spoilers blanked; [bodySpoiler] is the full text when it differs. */
data class ReviewDetail(
    val id: Long,
    val mediaId: Long?,
    val mediaTitle: String?,
    val manga: Boolean,
    val summary: String,
    val body: String,
    val bodySpoiler: String?,
    val score: Int?,
    val upVotes: Int,
    val downVotes: Int,
    /** Your vote: 1 helpful, -1 not, 0 none. */
    val mine: Int,
    val author: SocialUser?,
    val createdAt: Instant?,
    val siteUrl: String?,
)

/** AniList's limits for a review, which it checks when one is saved. */
object ReviewRules {
    const val SUMMARY_MIN = 20
    const val SUMMARY_MAX = 120
    const val BODY_MIN = 2_600
    const val SCORE_MAX = 100
}

/** AniList reviews: read one, vote on it, write your own. */
@Singleton
class AniListReviews @Inject constructor(
    private val api: AniListApi,
    private val auth: AniListAuthStore,
) {
    val signedIn: Boolean get() = auth.currentToken() != null

    suspend fun review(id: Long): ReviewDetail =
        api.review(GraphQlRequest(AniListQueries.REVIEW, buildJsonObject { put("id", id) })).orThrow().review
            ?.toDetail() ?: throw IOException("Review $id not found")

    /** Votes a review helpful (1), not helpful (-1) or takes the vote back (0); returns the new counts. */
    suspend fun rate(review: ReviewDetail, vote: Int): ReviewDetail {
        val vars = buildJsonObject {
            put("id", review.id)
            put("rating", reviewVoteName(vote))
        }
        val saved = api.review(GraphQlRequest(AniListQueries.RATE_REVIEW, vars)).orThrow().review
            ?: throw IOException("No review")
        return review.copy(
            upVotes = saved.rating,
            downVotes = (saved.ratingAmount - saved.rating).coerceAtLeast(0),
            mine = reviewVote(saved.userRating),
        )
    }

    /** Posts a review of [mediaId] with a [score] out of 100; returns its id. */
    suspend fun write(mediaId: Long, summary: String, body: String, score: Int): Long {
        val vars = buildJsonObject {
            put("media", mediaId)
            put("summary", summary)
            put("body", body)
            put("score", score.coerceIn(0, ReviewRules.SCORE_MAX))
        }
        return api.save(GraphQlRequest(AniListQueries.SAVE_REVIEW, vars)).orThrow().saved?.id
            ?.takeIf { it > 0 } ?: throw IOException("No review")
    }

    private fun <T> GraphQlResponse<T>.orThrow(): T {
        errors.firstOrNull()?.let { throw IOException(it.message) }
        return data ?: throw IOException("AniList returned no data")
    }
}

private fun AniReview.toDetail(): ReviewDetail {
    val (hidden, full) = withoutSpoilers(body.orEmpty())
    return ReviewDetail(
        id = id,
        mediaId = media?.id,
        mediaTitle = media?.title?.display,
        manga = media?.type == "MANGA",
        summary = summary.orEmpty(),
        body = hidden,
        bodySpoiler = full,
        score = score,
        upVotes = rating,
        downVotes = (ratingAmount - rating).coerceAtLeast(0),
        mine = reviewVote(userRating),
        author = user?.let {
            SocialUser(
                SocialSource.AniList,
                it.id.toString(),
                it.name,
                it.avatar?.large ?: it.avatar?.medium,
            )
        },
        createdAt = createdAt.takeIf { it > 0 }?.let(Instant::ofEpochSecond),
        siteUrl = siteUrl,
    )
}

internal fun reviewVote(rating: String?) = when (rating) {
    "UP_VOTE" -> 1
    "DOWN_VOTE" -> -1
    else -> 0
}

internal fun reviewVoteName(vote: Int) = when {
    vote > 0 -> "UP_VOTE"
    vote < 0 -> "DOWN_VOTE"
    else -> "NO_VOTE"
}
