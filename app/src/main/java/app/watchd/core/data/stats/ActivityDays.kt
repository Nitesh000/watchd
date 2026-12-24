package app.watchd.core.data.stats

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import app.watchd.core.data.auth.AniListAuthStore
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.GraphQlRequest
import app.watchd.core.sync.SyncHook
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Days with AniList activity (episodes watched, chapters read, list changes), so the watch streak
 * counts anime and manga days as well as Trakt plays. AniList keeps a per-day activity history for
 * the signed-in user; it's fetched after each sync and cached here, and a save made in the app marks
 * today straight away.
 */
@Singleton
class ActivityDays @Inject constructor(
    @ApplicationContext context: Context,
    private val api: AniListApi,
    private val auth: AniListAuthStore,
    private val clock: Clock,
) : SyncHook {
    private val store: DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("activity_days") }

    val aniList: Flow<Set<LocalDate>> = store.data.map { prefs ->
        prefs[DAYS].orEmpty().mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
    }

    override suspend fun afterSync() {
        runCatching { refresh() }
    }

    /** Replaces the cached days with AniList's history. Signed out, the cache is cleared. */
    suspend fun refresh() {
        if (auth.currentToken() == null) {
            store.edit { it.remove(DAYS) }
            return
        }
        val history = api.viewerActivity(GraphQlRequest(AniListQueries.VIEWER_ACTIVITY))
            .data?.viewer?.stats?.activityHistory.orEmpty()
        val days = history.filter { it.amount > 0 }.map { activityDay(it.date) }
        // Keep today if it was marked locally: AniList's history can lag a little behind a save.
        val today = LocalDate.now(clock).toString()
        store.edit { prefs ->
            val keepToday = today in prefs[DAYS].orEmpty()
            prefs[DAYS] = days.map { it.toString() }.toSet() + if (keepToday) setOf(today) else emptySet()
        }
    }

    /** Called after a progress or status save on AniList. */
    suspend fun markToday() {
        val today = LocalDate.now(clock).toString()
        store.edit { prefs -> prefs[DAYS] = prefs[DAYS].orEmpty() + today }
    }

    private companion object {
        val DAYS = stringSetPreferencesKey("anilist_days")
    }
}

private const val HALF_DAY_SECONDS = 12 * 60 * 60L

/**
 * AniList stamps each day with the start of that day in the user's AniList time zone. Half a day
 * later is still the same calendar day in UTC for any zone within ±12 hours, so it reads right
 * whatever zone the phone is in.
 */
internal fun activityDay(epochSeconds: Long): LocalDate =
    Instant.ofEpochSecond(epochSeconds + HALF_DAY_SECONDS).atZone(ZoneOffset.UTC).toLocalDate()
