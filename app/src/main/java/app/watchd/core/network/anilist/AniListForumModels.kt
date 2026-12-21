package app.watchd.core.network.anilist

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class ThreadPageData(val page: ThreadPage? = null)

@Serializable
data class ThreadPage(val pageInfo: AniPageInfo = AniPageInfo(), val threads: List<AniThread?> = emptyList())

@Serializable
data class ThreadData(val thread: AniThread? = null)

/** A forum thread. [body] is AniList Markdown. */
@Serializable
data class AniThread(
    val id: Long,
    val title: String? = null,
    val body: String? = null,
    val user: AniUser? = null,
    val replyCount: Int = 0,
    val viewCount: Int = 0,
    val likeCount: Int = 0,
    val isLiked: Boolean = false,
    val isSticky: Boolean = false,
    val isLocked: Boolean = false,
    val createdAt: Long = 0,
    val repliedAt: Long? = null,
)

@Serializable
data class CommentPageData(val page: CommentPage? = null)

@Serializable
data class CommentPage(
    val pageInfo: AniPageInfo = AniPageInfo(),
    val threadComments: List<AniThreadComment?> = emptyList(),
)

/** A comment; [childComments] is AniList's JSON tree of replies in the same shape. */
@Serializable
data class AniThreadComment(
    val id: Long,
    val comment: String? = null,
    val user: AniUser? = null,
    val likeCount: Int = 0,
    val isLiked: Boolean = false,
    val createdAt: Long = 0,
    val childComments: JsonElement? = null,
)
