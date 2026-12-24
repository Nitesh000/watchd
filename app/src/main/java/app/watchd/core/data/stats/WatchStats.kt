package app.watchd.core.data.stats

import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.database.HistoryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class MonthMinutes(val month: YearMonth, val minutes: Long)

data class YearMinutes(val year: Int, val minutes: Long)

data class TitleCount(val title: String, val tmdbId: Long?, val count: Int, val minutes: Long)

data class YearInReview(
    val year: Int,
    val minutes: Long,
    val movies: Int,
    val episodes: Int,
    val shows: Int,
    val busiestMonth: MonthMinutes?,
    val longestStreakDays: Int,
    val topShows: List<TitleCount>,
    val topGenres: List<Pair<String, Int>>,
    val firstWatch: HistoryEntity?,
)

data class StatsSummary(
    val totalMinutes: Long,
    val movies: Int,
    val episodes: Int,
    val thisMonthMinutes: Long,
    val finishedThisMonth: Int,
    val currentStreakDays: Int,
    val monthly: List<MonthMinutes>,
    val yearly: List<YearMinutes>,
    val years: List<Int>,
)

/** Pure calculations over cached history. Days and months are in the user's zone. */
object WatchStats {
    private const val TOP_COUNT = 5

    /** [otherDays] are days with activity outside Trakt (AniList), counted towards the streak. */
    fun summary(
        history: List<HistoryEntity>,
        today: LocalDate,
        zone: ZoneId,
        months: Int = 12,
        otherDays: Set<LocalDate> = emptySet(),
    ): StatsSummary {
        val thisMonth = YearMonth.from(today)
        val inThisMonth = history.filter { YearMonth.from(it.date(zone)) == thisMonth }
        return StatsSummary(
            totalMinutes = history.sumOf { it.runtimeMinutes.toLong() },
            movies = history.count { it.type == TYPE_MOVIE },
            episodes = history.count { it.type == TYPE_EPISODE },
            thisMonthMinutes = inThisMonth.sumOf { it.runtimeMinutes.toLong() },
            finishedThisMonth = inThisMonth.count { it.type == TYPE_MOVIE } +
                inThisMonth.filter { it.type == TYPE_EPISODE }.distinctBy { it.traktId }.size,
            currentStreakDays = currentStreak(history.map { it.date(zone) }.toSet() + otherDays, today),
            monthly = monthly(history, thisMonth, zone, months),
            yearly = yearly(history, zone),
            years = history.map { it.date(zone).year }.distinct().sortedDescending(),
        )
    }

    fun monthly(history: List<HistoryEntity>, end: YearMonth, zone: ZoneId, months: Int): List<MonthMinutes> {
        val byMonth = history.groupBy { YearMonth.from(it.date(zone)) }
        return (months - 1 downTo 0).map { back ->
            val month = end.minusMonths(back.toLong())
            MonthMinutes(month, byMonth[month].orEmpty().sumOf { it.runtimeMinutes.toLong() })
        }
    }

    fun yearly(history: List<HistoryEntity>, zone: ZoneId): List<YearMinutes> {
        if (history.isEmpty()) return emptyList()
        val byYear = history.groupBy { it.date(zone).year }
        val first = byYear.keys.min()
        val last = byYear.keys.max()
        return (first..last).map { year ->
            YearMinutes(year, byYear[year].orEmpty().sumOf { it.runtimeMinutes.toLong() })
        }
    }

    /** Consecutive days with at least one play, ending today, or yesterday if nothing is watched yet today. */
    fun currentStreak(days: Set<LocalDate>, today: LocalDate): Int {
        var day = if (today in days) today else today.minusDays(1)
        var streak = 0
        while (day in days) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    fun longestStreak(days: Set<LocalDate>): Int {
        var best = 0
        days.forEach { day ->
            if (day.minusDays(1) !in days) {
                var length = 1
                while (day.plusDays(length.toLong()) in days) length++
                best = maxOf(best, length)
            }
        }
        return best
    }

    /** [otherDays] are AniList activity days: they count towards the longest streak, like in [summary]. */
    fun yearInReview(
        history: List<HistoryEntity>,
        year: Int,
        zone: ZoneId,
        otherDays: Set<LocalDate> = emptySet(),
    ): YearInReview {
        val plays = history.filter { it.date(zone).year == year }
        val episodes = plays.filter { it.type == TYPE_EPISODE }
        val busiest = plays.groupBy { YearMonth.from(it.date(zone)) }
            .map { (month, items) -> MonthMinutes(month, items.sumOf { it.runtimeMinutes.toLong() }) }
            .maxByOrNull { it.minutes }
        return YearInReview(
            year = year,
            minutes = plays.sumOf { it.runtimeMinutes.toLong() },
            movies = plays.count { it.type == TYPE_MOVIE },
            episodes = episodes.size,
            shows = episodes.distinctBy { it.traktId }.size,
            busiestMonth = busiest,
            longestStreakDays = longestStreak(
                plays.map {
                    it.date(zone)
                }.toSet() + otherDays.filter { it.year == year },
            ),
            topShows = episodes.groupBy { it.traktId }.values
                .map { items ->
                    TitleCount(
                        items.first().title,
                        items.first().tmdbId,
                        items.size,
                        items.sumOf {
                            it.runtimeMinutes.toLong()
                        },
                    )
                }
                .sortedWith(compareByDescending<TitleCount> { it.count }.thenBy { it.title })
                .take(TOP_COUNT),
            topGenres = plays.flatMap { play -> play.genres.split(',').filter { it.isNotBlank() } }
                .groupingBy { it }.eachCount()
                .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .take(TOP_COUNT)
                .map { it.key to it.value },
            firstWatch = plays.minByOrNull { it.watchedAt },
        )
    }

    private fun HistoryEntity.date(zone: ZoneId): LocalDate = Instant.ofEpochMilli(watchedAt).atZone(zone).toLocalDate()
}
