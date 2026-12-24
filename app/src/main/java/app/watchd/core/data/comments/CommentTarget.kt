package app.watchd.core.data.comments

/** Something Trakt comments hang off. All ids are Trakt ids. */
sealed interface CommentTarget {
    data class Movie(val traktId: Long) : CommentTarget
    data class Show(val traktId: Long) : CommentTarget
    data class Episode(val showTraktId: Long, val season: Int, val number: Int) : CommentTarget
}

data class Comment(
    val id: Long,
    val parentId: Long?,
    val createdAt: String,
    val text: String,
    val spoiler: Boolean,
    val review: Boolean,
    val likes: Int,
    val replies: Int,
    val username: String,
    val displayName: String?,
    val avatarUrl: String?,
    val userRating: Int?,
    /** The commenter's Trakt profile slug, to open their profile. */
    val userSlug: String? = null,
) {
    /** Trakt also supports inline [spoiler]...[/spoiler] tags. */
    val hasInlineSpoiler: Boolean get() = SPOILER_TAG.containsMatchIn(text)
    val needsBlur: Boolean get() = spoiler || hasInlineSpoiler

    private companion object {
        val SPOILER_TAG = Regex("\\[spoiler]", RegexOption.IGNORE_CASE)
    }
}

/** Trakt rejects comments shorter than five words. */
const val MIN_COMMENT_WORDS = 5

fun wordCount(text: String): Int = text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
