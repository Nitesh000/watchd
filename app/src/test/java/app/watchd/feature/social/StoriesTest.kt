package app.watchd.feature.social

import app.watchd.core.data.social.Activity
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import org.junit.Test

class StoriesTest {
    private fun activity(id: Long, user: String, minute: Long) = Activity(
        id = id,
        user = SocialUser(SocialSource.AniList, user, user, null),
        text = "post $id",
        media = null,
        status = null,
        progress = null,
        createdAt = Instant.ofEpochSecond(minute * 60),
        likes = 0,
        replies = 0,
        liked = false,
    )

    @Test fun `stories group by person, oldest slide first, unseen people first`() {
        val activities = listOf(
            activity(5, "b", minute = 50),
            activity(4, "a", minute = 40),
            activity(3, "b", minute = 30),
            activity(1, "a", minute = 10),
        )
        val groups = groupStories(activities, seen = setOf(5, 3))
        // b posted last but you've seen all of b's, so a comes first.
        assertThat(groups.map { it.user.id }).containsExactly("a", "b").inOrder()
        assertThat(groups[0].slides.map { it.id }).containsExactly(1L, 4L).inOrder()
        assertThat(groups[1].unseen(setOf(5, 3))).isFalse()
    }

    @Test fun `a story starts at the first slide not seen yet`() {
        val user = activity(1, "a", 1).user
        val group = StoryGroup(user, listOf(activity(1, "a", 1), activity(2, "a", 2)))
        assertThat(group.startIndex(setOf(1))).isEqualTo(1)
        assertThat(group.startIndex(setOf(1, 2))).isEqualTo(0)
        assertThat(group.startIndex(emptySet())).isEqualTo(0)
    }
}
