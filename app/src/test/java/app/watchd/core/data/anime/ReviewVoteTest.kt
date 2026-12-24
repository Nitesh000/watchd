package app.watchd.core.data.anime

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ReviewVoteTest {
    @Test
    fun votesRoundTrip() {
        listOf(1, -1, 0).forEach { assertThat(reviewVote(reviewVoteName(it))).isEqualTo(it) }
        assertThat(reviewVote(null)).isEqualTo(0)
    }
}
