package app.watchd.core.common

import java.time.LocalDate
import java.time.Month

/** AniList's season model. December belongs to the *next* year's Winter season. */
enum class Season { WINTER, SPRING, SUMMER, FALL }

data class AnimeSeason(val season: Season, val year: Int) {
    fun next(): AnimeSeason = when (season) {
        Season.WINTER -> AnimeSeason(Season.SPRING, year)
        Season.SPRING -> AnimeSeason(Season.SUMMER, year)
        Season.SUMMER -> AnimeSeason(Season.FALL, year)
        Season.FALL -> AnimeSeason(Season.WINTER, year + 1)
    }

    fun previous(): AnimeSeason = when (season) {
        Season.WINTER -> AnimeSeason(Season.FALL, year - 1)
        Season.SPRING -> AnimeSeason(Season.WINTER, year)
        Season.SUMMER -> AnimeSeason(Season.SPRING, year)
        Season.FALL -> AnimeSeason(Season.SUMMER, year)
    }

    companion object {
        fun of(date: LocalDate): AnimeSeason = when (date.month) {
            Month.DECEMBER -> AnimeSeason(Season.WINTER, date.year + 1)
            Month.JANUARY, Month.FEBRUARY -> AnimeSeason(Season.WINTER, date.year)
            Month.MARCH, Month.APRIL, Month.MAY -> AnimeSeason(Season.SPRING, date.year)
            Month.JUNE, Month.JULY, Month.AUGUST -> AnimeSeason(Season.SUMMER, date.year)
            else -> AnimeSeason(Season.FALL, date.year)
        }
    }
}
