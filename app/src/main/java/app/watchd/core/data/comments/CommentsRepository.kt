package app.watchd.core.data.comments

import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktComment
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktIdsWrapper
import app.watchd.core.network.trakt.TraktPostComment
import app.watchd.core.network.trakt.TraktReply
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CommentsRepository @Inject constructor(private val trakt: TraktApi) {

    suspend fun comments(target: CommentTarget, page: Int): List<Comment> = when (target) {
        is CommentTarget.Movie -> trakt.comments("movies", target.traktId.toString(), page = page)
        is CommentTarget.Show -> trakt.comments("shows", target.traktId.toString(), page = page)
        is CommentTarget.Episode -> trakt.episodeComments(
            target.showTraktId.toString(),
            target.season,
            target.number,
            page = page,
        )
    }.map { it.toComment() }

    suspend fun replies(commentId: Long): List<Comment> = trakt.replies(commentId).map { it.toComment() }

    suspend fun like(commentId: Long) = trakt.like(commentId)

    suspend fun unlike(commentId: Long) = trakt.unlike(commentId)

    suspend fun post(target: CommentTarget, text: String, spoiler: Boolean): Comment {
        val body = when (target) {
            is CommentTarget.Movie -> TraktPostComment(
                text,
                spoiler,
                movie = TraktIdsWrapper(TraktIds(trakt = target.traktId)),
            )
            is CommentTarget.Show -> TraktPostComment(
                text,
                spoiler,
                show = TraktIdsWrapper(TraktIds(trakt = target.traktId)),
            )
            is CommentTarget.Episode -> {
                val episode = trakt.episode(target.showTraktId, target.season, target.number)
                TraktPostComment(text, spoiler, episode = TraktIdsWrapper(TraktIds(trakt = episode.ids.trakt)))
            }
        }
        return trakt.postComment(body).toComment()
    }

    suspend fun reply(commentId: Long, text: String, spoiler: Boolean): Comment =
        trakt.reply(commentId, TraktReply(text, spoiler)).toComment()

    /** Trakt has no report API; reports go through the comment's page on trakt.tv. */
    fun reportUrl(commentId: Long): String = "https://trakt.tv/comments/$commentId"
}

internal fun TraktComment.toComment() = Comment(
    id = id,
    parentId = parentId?.takeIf { it > 0 },
    createdAt = createdAt,
    text = comment,
    spoiler = spoiler,
    review = review,
    likes = likes,
    replies = replies,
    username = user.username,
    displayName = user.name,
    avatarUrl = user.images?.avatar?.full,
    userRating = userRating,
    userSlug = user.ids?.slug,
)
