package app.watchd.core.common

import java.time.Duration
import java.time.Instant

/**
 * A coarse, human countdown ("in 3 h", "in 2 days"). Deliberately coarse: widgets refresh at most
 * every ~30 minutes, so minute-level precision would be wrong most of the time.
 */
sealed interface Countdown {
    data object Now : Countdown
    data class Minutes(val value: Int) : Countdown
    data class Hours(val value: Int) : Countdown
    data class Days(val value: Int) : Countdown
    data class Weeks(val value: Int) : Countdown
    data object Aired : Countdown

    companion object {
        private const val NOW_WINDOW_SECONDS = 60L
        private const val SECONDS_PER_MINUTE = 60L
        private const val MINUTES_PER_HOUR = 60L
        private const val HOURS_PER_DAY = 24L
        private const val DAYS_PER_WEEK = 7L
        private const val AIRED_GRACE_MINUTES = 30L

        fun between(now: Instant, target: Instant): Countdown {
            val seconds = Duration.between(now, target).seconds
            val minutes = seconds / SECONDS_PER_MINUTE
            val hours = minutes / MINUTES_PER_HOUR
            val days = hours / HOURS_PER_DAY
            return when {
                seconds < -AIRED_GRACE_MINUTES * SECONDS_PER_MINUTE -> Aired
                seconds < NOW_WINDOW_SECONDS -> Now
                minutes < MINUTES_PER_HOUR -> Minutes(minutes.toInt())
                hours < HOURS_PER_DAY -> Hours(hours.toInt())
                days < DAYS_PER_WEEK * 2 -> Days(days.toInt())
                else -> Weeks((days / DAYS_PER_WEEK).toInt())
            }
        }
    }
}
