package app.watchd.core.data.social

import app.watchd.core.data.auth.AniListAuthStore
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.AniThread
import app.watchd.core.network.anilist.AniThreadComment
import app.watchd.core.network.anilist.AniUser
import app.watchd.core.network.anilist.GraphQlRequest
import app.watchd.core.network.anilist.GraphQlResponse
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class ForumThread(
    val id: Long,
    val title: String,
    /** The opening post with spoilers removed; [bodySpoiler] is the full text when it held any. */
    val body: String?,
    val bodySpoiler: String? = null,
    val user: SocialUser?,
    val replies: Int,
    val views: Int,
    val likes: Int,
    val liked: Boolean,
    val pinned: Boolean,
    val locked: Boolean,
    val createdAt: Instant,
    val activeAt: Instant,
)

/**
 * A comment. [text] has spoilers removed; [spoilerText] is the full text when it held any.
 * [depth] is 0 for top-level comments and 1 for replies (deeper replies are shown at 1).
 */
data class ForumComment(
    val id: Long,
    val user: SocialUser?,
    val text: String,
    val spoilerText: String?,
    val likes: Int,
    val liked: Boolean,
    val createdAt: Instant,
    val depth: Int,
    /** The top-level comment this belongs to, for replying in the same place. */
    val rootId: Long,
)

/** AniList forum threads and comments for a title: read, reply and like. */
@Singleton
class Discussions @Inject constructor(
    private val api: AniListApi,
    private val auth: AniListAuthStore,
    private val json: Json,
) {
    val canPost: Boolean get() = auth.currentToken() != null

    suspend fun threads(mediaId: Long, page: Int): Pair<List<ForumThread>, Boolean> {
        val vars = buildJsonObject {
            put("mediaId", mediaId)
            put("page", page)
        }
        val result =
            api.threads(GraphQlRequest(AniListQueries.THREADS, vars)).orThrow().page
                ?: return emptyList<ForumThread>() to false
        return result.threads.mapNotNull { it?.toThread() } to result.pageInfo.hasNextPage
    }

    suspend fun thread(id: Long): ForumThread? =
        api.thread(
            GraphQlRequest(
                AniListQueries.THREAD,
                buildJsonObject {
                    put("id", id)
                },
            ),
        ).orThrow().thread?.toThread()

    /** One page of comments, each followed by its replies. */
    suspend fun comments(threadId: Long, page: Int): Pair<List<ForumComment>, Boolean> {
        val vars = buildJsonObject {
            put("id", threadId)
            put("page", page)
        }
        val result = api.threadComments(GraphQlRequest(AniListQueries.THREAD_COMMENTS, vars)).orThrow().page
            ?: return emptyList<ForumComment>() to false
        val flat = flattenComments(result.threadComments.filterNotNull(), json)
        return flat to result.pageInfo.hasNextPage
    }

    /** Starts a thread about [mediaId] in [categories]; returns the new thread's id. */
    suspend fun startThread(mediaId: Long, title: String, body: String, categories: List<Int>): Long {
        val vars = buildJsonObject {
            put("title", title)
            put("body", body)
            put("categories", JsonArray(categories.map { JsonPrimitive(it) }))
            put("media", JsonArray(listOf(JsonPrimitive(mediaId))))
        }
        return api.save(GraphQlRequest(AniListQueries.NEW_THREAD, vars)).orThrow().saved?.id
            ?: throw IOException("No thread")
    }

    suspend fun post(threadId: Long, text: String, parentId: Long? = null) {
        val vars = buildJsonObject {
            put("threadId", threadId)
            parentId?.let { put("parentId", it) }
            put("text", text)
        }
        api.save(GraphQlRequest(AniListQueries.POST_THREAD_COMMENT, vars)).orThrow()
    }

    /** Likes or unlikes a thread or a comment; returns the new count and state. */
    suspend fun toggleLike(id: Long, comment: Boolean): Pair<Int, Boolean> {
        val vars = buildJsonObject {
            put("id", id)
            put("type", if (comment) "THREAD_COMMENT" else "THREAD")
        }
        val saved = api.save(GraphQlRequest(AniListQueries.TOGGLE_LIKE, vars)).orThrow().saved
        return (saved?.likeCount ?: 0) to (saved?.isLiked ?: false)
    }

    private fun AniThread.toThread(): ForumThread {
        val (hidden, full) = withoutSpoilers(body.orEmpty())
        return toThread(hidden.takeIf { it.isNotBlank() }, full)
    }

    private fun AniThread.toThread(body: String?, bodySpoiler: String?) = ForumThread(
        id = id,
        title = title.orEmpty(),
        body = body,
        bodySpoiler = bodySpoiler,
        user = user?.toSocialUser(),
        replies = replyCount,
        views = viewCount,
        likes = likeCount,
        liked = isLiked,
        pinned = isSticky,
        locked = isLocked,
        createdAt = Instant.ofEpochSecond(createdAt),
        activeAt = Instant.ofEpochSecond(repliedAt ?: createdAt),
    )

    private fun <T> GraphQlResponse<T>.orThrow(): T {
        errors.firstOrNull()?.let { throw IOException(it.message) }
        return data ?: throw IOException("Empty response")
    }
}

/** Stands in for a hidden spoiler in [ForumComment.text]. */
internal const val SPOILER_MARK = "\u2588\u2588\u2588"
private val SPOILER = Regex("""~!(.*?)!~""", RegexOption.DOT_MATCHES_ALL)

/** Each comment followed by its replies, depth-first, in the order AniList sent them. */
internal fun flattenComments(comments: List<AniThreadComment>, json: Json): List<ForumComment> =
    comments.flatMap { flatten(it, json, depth = 0, rootId = it.id) }

private fun flatten(comment: AniThreadComment, json: Json, depth: Int, rootId: Long): List<ForumComment> {
    val (hidden, full) = withoutSpoilers(comment.comment.orEmpty())
    val self = ForumComment(
        id = comment.id,
        user = comment.user?.toSocialUser(),
        text = hidden,
        spoilerText = full,
        likes = comment.likeCount,
        liked = comment.isLiked,
        createdAt = Instant.ofEpochSecond(comment.createdAt),
        depth = depth.coerceAtMost(1),
        rootId = rootId,
    )
    return listOf(self) + children(comment.childComments, json).flatMap { flatten(it, json, depth + 1, rootId) }
}

/** The text with spoilers blanked, and the full text when it differs. */
internal fun withoutSpoilers(raw: String): Pair<String, String?> {
    val hidden = plainText(raw.replace(SPOILER, SPOILER_MARK))
    val full = plainText(raw)
    return hidden to full.takeIf { it != hidden }
}

private fun children(element: JsonElement?, json: Json): List<AniThreadComment> {
    val items = when (element) {
        is JsonArray -> element
        is JsonObject -> element.values
        else -> return emptyList()
    }
    return items.mapNotNull {
        runCatching { json.decodeFromJsonElement(AniThreadComment.serializer(), it) }.getOrNull()
    }
}

private fun AniUser.toSocialUser() = SocialUser(
    SocialSource.AniList,
    id.toString(),
    name,
    avatar?.large ?: avatar?.medium,
)
