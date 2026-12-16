package app.watchd.core.common

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Test

class LocalTimeTest {
    @Test fun `UTC air time is shown in the phone's zone`() {
        val airs = Instant.parse("2026-12-18T02:00:00Z")
        val text = LocalTime.dayAndTime(airs, ZoneId.of("Asia/Kolkata"), Locale.UK)
        assertThat(text).isEqualTo("Fri 18 Dec, 07:30")
    }

    @Test fun `bad timestamps parse to null`() {
        assertThat(LocalTime.parse("nope")).isNull()
        assertThat(LocalTime.parse(null)).isNull()
    }

    @Test fun `episode codes are zero padded`() {
        assertThat(episodeCode(2, 5)).isEqualTo("S02E05")
        assertThat(episodeCode(12, 105)).isEqualTo("S12E105")
    }
}
