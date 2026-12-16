package app.watchd.core.common

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

class AnimeSeasonTest {
    @Test fun `december belongs to next year's winter`() {
        assertThat(AnimeSeason.of(LocalDate.of(2026, 12, 16))).isEqualTo(AnimeSeason(Season.WINTER, 2027))
    }

    @Test fun `months map to seasons`() {
        assertThat(AnimeSeason.of(LocalDate.of(2027, 1, 5)).season).isEqualTo(Season.WINTER)
        assertThat(AnimeSeason.of(LocalDate.of(2027, 4, 5)).season).isEqualTo(Season.SPRING)
        assertThat(AnimeSeason.of(LocalDate.of(2027, 7, 5)).season).isEqualTo(Season.SUMMER)
        assertThat(AnimeSeason.of(LocalDate.of(2027, 10, 5)).season).isEqualTo(Season.FALL)
    }

    @Test fun `next and previous wrap the year`() {
        assertThat(AnimeSeason(Season.FALL, 2026).next()).isEqualTo(AnimeSeason(Season.WINTER, 2027))
        assertThat(AnimeSeason(Season.WINTER, 2027).previous()).isEqualTo(AnimeSeason(Season.FALL, 2026))
    }
}
