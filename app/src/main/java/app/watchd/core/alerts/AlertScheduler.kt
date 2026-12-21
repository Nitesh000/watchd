package app.watchd.core.alerts

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.getSystemService
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.watchd.core.data.anime.AniListLibrary
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.database.AnimeMappingDao
import app.watchd.core.database.ProgressDao
import app.watchd.core.sync.SyncHook
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * Turns the cached Trakt calendar into one alarm per airing, so alerts land at air time even when
 * the fetch interval is weekly. Runs after every sync and after a reboot.
 */
@Singleton
class AlertScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: ProgressDao,
    private val settings: SettingsRepository,
    private val prefs: DataStore<Preferences>,
    private val clock: Clock,
    private val library: AniListLibrary,
    private val anime: AnimeRepository,
    private val mappings: AnimeMappingDao,
) : SyncHook {
    private val alarms: AlarmManager? get() = context.getSystemService()

    override suspend fun afterSync() = reschedule()

    /** True when alarms can fire to the minute. Otherwise alerts fall back to a short window. */
    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms?.canScheduleExactAlarms() == true

    suspend fun reschedule() {
        val manager = alarms ?: return
        val previous = prefs.data.first()[SCHEDULED].orEmpty().mapNotNull { it.toIntOrNull() }.toSet()
        val alerts = if (settings.settings.first().newEpisodeAlerts) {
            val now = clock.instant()
            val upcoming = dao.upcomingOnce(now.toString())
            (alertsFor(upcoming, now, HORIZON) + animeAlerts(upcoming.mapNotNull { it.showTmdbId }.toSet(), now))
                .sortedBy { it.at }
        } else {
            emptyList()
        }
        (previous - alerts.map { it.requestCode }.toSet()).forEach { manager.cancel(pendingIntent(it, null)) }
        alerts.forEach { alert ->
            val pending = pendingIntent(alert.requestCode, alert)
            val at = alert.at.toEpochMilli()
            if (canScheduleExact()) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                manager.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW.toMillis(), pending)
            }
        }
        prefs.edit { it[SCHEDULED] = alerts.map { a -> a.requestCode.toString() }.toSet() }
    }

    /**
     * Airings of the anime on the user's AniList watching and planning lists. AniList publishes exact
     * air times, so one request per sync is enough: the alarms fire on time without polling. Shows
     * Trakt's calendar already covers are skipped so nothing alerts twice.
     */
    private suspend fun animeAlerts(traktShows: Set<Long>, now: java.time.Instant): List<EpisodeAlert> {
        if (!library.signedIn) return emptyList()
        return runCatching {
            val ids = library.collection(LibraryType.Anime, includeAdult = true)
                .filter { it.status in ALERT_STATUSES && it.nextAiringAt != null }
                .map { it.mediaId }
            if (ids.isEmpty()) return emptyList()
            val onTrakt = mappings.allByTmdbTv(traktShows.toList())
                .map { it.anilistId }
                .toSet()
            animeAlertsFor(anime.airingFor(ids, now, now.plus(HORIZON)), onTrakt, now, HORIZON)
        }.getOrDefault(emptyList())
    }

    private fun pendingIntent(requestCode: Int, alert: EpisodeAlert?): PendingIntent {
        val intent = Intent(context, AlertReceiver::class.java).setAction(AlertReceiver.ACTION_AIRED)
        alert?.let { AlertReceiver.putAlert(intent, it) }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        val SCHEDULED = stringSetPreferencesKey("scheduled_alerts")
        val HORIZON: Duration = Duration.ofDays(14)
        val WINDOW: Duration = Duration.ofMinutes(10)
        val ALERT_STATUSES = setOf(ListStatus.Current, ListStatus.Repeating, ListStatus.Planning)
    }
}
