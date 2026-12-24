package app.watchd.core.data

import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.data.stats.WatchStats
import app.watchd.core.data.stats.activityDay
import app.watchd.core.data.stats.mergeActivityDays
import app.watchd.core.database.HistoryEntity
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Test

class WatchStatsTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private var nextId = 1L

    private fun play(
        date: String,
        type: String = TYPE_EPISODE,
        show: Long = 1,
        title: String = "Show $show",
        runtime: Int = 30,
        genres: String = "",
    ) = HistoryEntity(
        id = nextId++,
        watchedAt = LocalDate.parse(date).atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC).toEpochMilli(),
        type = type,
        traktId = show,
        tmdbId = show * 10,
        imdbId = null,
        title = title,
        year = 2020,
        season = if (type == TYPE_EPISODE) 1 else null,
        episode = if (type == TYPE_EPISODE) 1 else null,
        runtimeMinutes = runtime,
        genres = genres,
    )

    @Test fun `current streak counts back from today or yesterday`() {
        val days = setOf("2026-12-14", "2026-12-15", "2026-12-16").map(LocalDate::parse).toSet()
        assertThat(WatchStats.currentStreak(days, LocalDate.parse("2026-12-16"))).isEqualTo(3)
        assertThat(WatchStats.currentStreak(days, LocalDate.parse("2026-12-17"))).isEqualTo(3)
        assertThat(WatchStats.currentStreak(days, LocalDate.parse("2026-12-18"))).isEqualTo(0)
    }

    @Test fun `longest streak finds the longest run`() {
        val days = setOf(
            "2026-01-01",
            "2026-01-02",
            "2026-01-05",
            "2026-01-06",
            "2026-01-07",
        ).map(LocalDate::parse).toSet()
        assertThat(WatchStats.longestStreak(days)).isEqualTo(3)
        assertThat(WatchStats.longestStreak(emptySet())).isEqualTo(0)
    }

    @Test fun `monthly fills empty months with zero`() {
        val history =
            listOf(play("2026-10-03", runtime = 60), play("2026-12-01", runtime = 45), play("2026-12-02", runtime = 15))
        val months = WatchStats.monthly(history, YearMonth.of(2026, 12), zone, months = 3)
        assertThat(
            months.map {
                it.month
            },
        ).containsExactly(YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12)).inOrder()
        assertThat(months.map { it.minutes }).containsExactly(60L, 0L, 60L).inOrder()
    }

    @Test fun `yearly spans every year between first and last`() {
        val years = WatchStats.yearly(listOf(play("2023-05-01"), play("2025-05-01", runtime = 90)), zone)
        assertThat(years.map { it.year }).containsExactly(2023, 2024, 2025).inOrder()
        assertThat(years.map { it.minutes }).containsExactly(30L, 0L, 90L).inOrder()
    }

    @Test fun `summary counts this month and finished titles`() {
        val history = listOf(
            play("2026-12-10", show = 1),
            play("2026-12-11", show = 1),
            play("2026-12-12", show = 2),
            play("2026-12-13", type = TYPE_MOVIE, show = 9, runtime = 120),
            play("2026-11-01", show = 3),
        )
        val summary = WatchStats.summary(history, LocalDate.parse("2026-12-13"), zone)
        assertThat(summary.movies).isEqualTo(1)
        assertThat(summary.episodes).isEqualTo(4)
        assertThat(summary.thisMonthMinutes).isEqualTo(210)
        assertThat(summary.finishedThisMonth).isEqualTo(3)
        assertThat(summary.currentStreakDays).isEqualTo(4)
        assertThat(summary.years).containsExactly(2026)
    }

    @Test fun `year in review ranks shows and genres`() {
        val history = listOf(
            play("2025-03-01", show = 1, title = "Alpha", genres = "drama,comedy"),
            play("2025-03-02", show = 1, title = "Alpha", genres = "drama,comedy"),
            play("2025-07-01", show = 2, title = "Beta", genres = "drama", runtime = 200),
            play("2025-01-05", type = TYPE_MOVIE, show = 5, title = "Movie", genres = "action"),
            play("2024-12-31", show = 3, title = "Old"),
        )
        val review = WatchStats.yearInReview(history, 2025, zone)
        assertThat(review.movies).isEqualTo(1)
        assertThat(review.episodes).isEqualTo(3)
        assertThat(review.shows).isEqualTo(2)
        assertThat(review.topShows.map { it.title }).containsExactly("Alpha", "Beta").inOrder()
        assertThat(review.topGenres.first()).isEqualTo("drama" to 3)
        assertThat(review.busiestMonth?.month).isEqualTo(YearMonth.of(2025, 7))
        assertThat(review.longestStreakDays).isEqualTo(2)
        assertThat(review.firstWatch?.title).isEqualTo("Movie")
    }

    @Test
    fun `AniList days keep the streak going`() {
        val days = setOf(LocalDate.parse("2026-12-14"), LocalDate.parse("2026-12-16"))
        val withAniList = days + LocalDate.parse("2026-12-15")
        assertThat(WatchStats.currentStreak(days, LocalDate.parse("2026-12-16"))).isEqualTo(1)
        assertThat(WatchStats.currentStreak(withAniList, LocalDate.parse("2026-12-16"))).isEqualTo(3)
    }

    @Test
    fun `AniList day stamps read as the right date in any zone`() {
        // Midnight on 15 Dec in UTC+1 (23:00 UTC the day before), UTC and UTC-8.
        assertThat(activityDay(1_797_289_200)).isEqualTo(LocalDate.parse("2026-12-15"))
        assertThat(activityDay(1_797_292_800)).isEqualTo(LocalDate.parse("2026-12-15"))
        assertThat(activityDay(1_797_321_600)).isEqualTo(LocalDate.parse("2026-12-15"))
    }

    @Test
    fun `AniList days count towards the longest streak`() {
        val zone = ZoneId.of("UTC")
        val history = listOf(play("2025-03-01"), play("2025-03-04"))
        val aniList = setOf(LocalDate.parse("2025-03-02"), LocalDate.parse("2025-03-03"), LocalDate.parse("2024-03-05"))
        val review = WatchStats.yearInReview(history, 2025, zone, otherDays = aniList)
        assertThat(review.longestStreakDays).isEqualTo(4)
    }

    @Test
    fun `AniList days older than its window are kept, newer ones follow AniList`() {
        val d = { day: String -> LocalDate.parse(day) }
        val stored = setOf(d("2025-01-10"), d("2025-07-02"), d("2025-12-24"))
        val fetched = setOf(d("2025-07-03"))
        val merged = mergeActivityDays(stored, fetched, windowStart = d("2025-06-25"), today = d("2025-12-24"))
        // Jan 10 is before the window: kept. Jul 2 was deleted on AniList: dropped. Today stays.
        assertThat(merged).containsExactly(d("2025-01-10"), d("2025-07-03"), d("2025-12-24"))
    }
}
