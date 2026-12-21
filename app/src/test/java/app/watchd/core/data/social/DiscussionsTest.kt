package app.watchd.core.data.social

import app.watchd.core.network.anilist.AniThreadComment
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiscussionsTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun repliesFollowTheirCommentAndKeepTheRoot() {
        val tree = json.parseToJsonElement(
            """
            [
              {"id": 2, "comment": "reply", "childComments": [{"id": 3, "comment": "deeper"}]},
              {"id": 4, "comment": "second reply"}
            ]
            """.trimIndent(),
        )
        val comments = listOf(
            AniThreadComment(id = 1, comment = "top", childComments = tree),
            AniThreadComment(id = 5, comment = "another"),
        )
        val flat = flattenComments(comments, json)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), flat.map { it.id })
        assertEquals(listOf(0, 1, 1, 1, 0), flat.map { it.depth })
        assertEquals(listOf(1L, 1L, 1L, 1L, 5L), flat.map { it.rootId })
    }

    @Test
    fun spoilersAreHiddenUntilRevealed() {
        val (hidden, full) = withoutSpoilers("Great ending. ~!She was the villain!~ Loved it.")
        assertEquals("Great ending. $SPOILER_MARK Loved it.", hidden)
        assertEquals("Great ending. She was the villain Loved it.", full)
        assertNull(withoutSpoilers("No spoilers here").second)
    }

    @Test
    fun childCommentsAsAnObjectStillDecode() {
        val tree = json.parseToJsonElement("""{"a": {"id": 9, "comment": "x"}, "b": {"bad": true}}""")
        val flat = flattenComments(listOf(AniThreadComment(id = 8, childComments = tree)), json)
        assertEquals(listOf(8L, 9L), flat.map { it.id })
    }
}
