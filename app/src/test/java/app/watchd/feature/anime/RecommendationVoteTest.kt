package app.watchd.feature.anime

import app.watchd.core.data.anime.ratingName
import app.watchd.core.data.anime.voteOf
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RecommendationVoteTest {
    @Test fun `tapping a vote sets it and tapping it again clears it`() {
        assertThat(nextVote(mine = 0, up = true)).isEqualTo(1)
        assertThat(nextVote(mine = 1, up = true)).isEqualTo(0)
        assertThat(nextVote(mine = 1, up = false)).isEqualTo(-1)
        assertThat(nextVote(mine = -1, up = false)).isEqualTo(0)
    }

    @Test fun `votes map to AniList's ratings and back`() {
        listOf(1, 0, -1).forEach { assertThat(voteOf(ratingName(it))).isEqualTo(it) }
        assertThat(voteOf(null)).isEqualTo(0)
    }
}
