package app.watchd.core.data

import app.watchd.core.data.comments.Comment
import app.watchd.core.data.comments.wordCount
import app.watchd.core.data.episodes.toWatched
import app.watchd.core.network.trakt.TraktEpisodeProgress
import app.watchd.core.network.trakt.TraktSeasonProgress
import app.watchd.core.network.trakt.TraktShowProgress
import app.watchd.feature.comments.CommentsUiState
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CommentsTest {
    private fun comment(id: Long, text: String = "Great show, loved every minute", spoiler: Boolean = false) = Comment(
        id = id, parentId = null, createdAt = "2026-01-01T00:00:00Z", text = text, spoiler = spoiler, review = false,
        likes = 0, replies = 0, username = "u$id", displayName = null, avatarUrl = null, userRating = null,
    )

    @Test fun `inline spoiler tags count as spoilers`() {
        assertThat(comment(1, "The ending [spoiler]he dies[/spoiler] wow").needsBlur).isTrue()
        assertThat(comment(2, spoiler = true).needsBlur).isTrue()
        assertThat(comment(3).needsBlur).isFalse()
    }

    @Test fun `unwatched blurs everything, watched blurs only spoilers, revealed shows`() {
        val plain = comment(1)
        val spoiler = comment(2, spoiler = true)

        val unwatched = CommentsUiState(watched = false)
        assertThat(unwatched.isHidden(plain)).isTrue()
        assertThat(unwatched.isHidden(spoiler)).isTrue()

        val watched = CommentsUiState(watched = true)
        assertThat(watched.isHidden(plain)).isFalse()
        assertThat(watched.isHidden(spoiler)).isTrue()

        assertThat(watched.copy(revealed = setOf(2)).isHidden(spoiler)).isFalse()
    }

    @Test fun `word count ignores extra whitespace`() {
        assertThat(wordCount("  one   two\nthree  ")).isEqualTo(3)
        assertThat(wordCount("")).isEqualTo(0)
    }

    @Test fun `show progress maps to watched episode keys`() {
        val progress = TraktShowProgress(
            seasons = listOf(
                TraktSeasonProgress(
                    1,
                    episodes = listOf(TraktEpisodeProgress(1, true), TraktEpisodeProgress(2, false)),
                ),
                TraktSeasonProgress(2, episodes = listOf(TraktEpisodeProgress(1, true))),
            ),
        )
        val watched = progress.toWatched()
        assertThat((1 to 1) in watched).isTrue()
        assertThat((1 to 2) in watched).isFalse()
        assertThat((2 to 1) in watched).isTrue()
    }
}
