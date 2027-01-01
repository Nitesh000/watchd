package app.watchd.core.backup

import app.watchd.core.data.settings.BackupRetention
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupRetentionTest {
    private val zone = ZoneOffset.UTC
    private val now = LocalDateTime.of(2026, 12, 31, 12, 0).toInstant(zone)

    /** One backup a day for the last 120 days, newest first. */
    private val daily = (0L until 120).map { daysAgo ->
        "watchd-backup-" + AutoBackup.STAMP.format(LocalDateTime.of(2026, 12, 31, 9, 0).minusDays(daysAgo)) + ".json"
    }

    private fun kept(retention: BackupRetention, names: List<String> = daily) =
        names - expiredBackups(names, retention, now, zone).toSet()

    @Test fun lastFiveKeepsTheNewestFive() = assertEquals(daily.take(5), kept(BackupRetention.LastFive))

    @Test fun weekKeepsSevenDays() = assertEquals(daily.take(7), kept(BackupRetention.Week))

    @Test fun monthKeepsThirtyDays() = assertEquals(daily.take(30), kept(BackupRetention.Month))

    @Test fun threeMonthsKeepsNinetyDays() = assertEquals(daily.take(90), kept(BackupRetention.ThreeMonths))

    @Test fun foreverDeletesNothing() = assertEquals(daily, kept(BackupRetention.Forever))

    @Test fun theNewestIsKeptEvenWhenEveryBackupIsOld() {
        val stale = daily.drop(100)
        assertEquals(listOf(stale.first()), kept(BackupRetention.Week, stale))
    }

    @Test fun otherFilesAndPartialWritesAreNeverDeleted() {
        val others = listOf(
            "notes.txt",
            "watchd-export.zip",
            "watchd-backup-2020-01-01-0900.json.part",
            "watchd-backup-not-a-date.json",
        )
        val expired = expiredBackups(daily + others, BackupRetention.Week, now, zone)
        assertEquals(emptyList<String>(), expired.filter { it in others })
        assertEquals(daily.drop(7).reversed(), expired)
    }
}
