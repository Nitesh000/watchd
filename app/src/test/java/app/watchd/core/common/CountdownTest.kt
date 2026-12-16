package app.watchd.core.common

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import org.junit.Test

class CountdownTest {
    private val now = Instant.parse("2026-12-16T12:00:00Z")
    private fun after(d: Duration) = Countdown.between(now, now.plus(d))

    @Test fun `within a minute reads as now`() {
        assertThat(after(Duration.ofSeconds(30))).isEqualTo(Countdown.Now)
        assertThat(after(Duration.ofMinutes(-10))).isEqualTo(Countdown.Now)
    }

    @Test fun `long past reads as aired`() {
        assertThat(after(Duration.ofHours(-2))).isEqualTo(Countdown.Aired)
    }

    @Test fun `minutes hours days and weeks`() {
        assertThat(after(Duration.ofMinutes(45))).isEqualTo(Countdown.Minutes(45))
        assertThat(after(Duration.ofMinutes(3 * 60 + 59))).isEqualTo(Countdown.Hours(3))
        assertThat(after(Duration.ofHours(49))).isEqualTo(Countdown.Days(2))
        assertThat(after(Duration.ofDays(13))).isEqualTo(Countdown.Days(13))
        assertThat(after(Duration.ofDays(21))).isEqualTo(Countdown.Weeks(3))
    }
}
