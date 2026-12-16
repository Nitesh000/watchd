package app.watchd.core.common

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Formats UTC instants in the phone's own time zone and locale. */
object LocalTime {
    fun parse(iso: String?): Instant? = iso?.let { runCatching { Instant.parse(it) }.getOrNull() }

    fun dayAndTime(
        instant: Instant,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        val local = instant.atZone(zone)
        val day = DateTimeFormatter.ofPattern("EEE d MMM", locale).format(local)
        val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(local)
        return "$day, $time"
    }
}

/** "S02E05", the compact episode label used throughout the app. */
fun episodeCode(season: Int, number: Int): String = "S%02dE%02d".format(Locale.ROOT, season, number)
