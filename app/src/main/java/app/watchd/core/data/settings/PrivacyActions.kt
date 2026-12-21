package app.watchd.core.data.settings

import android.content.Context
import app.watchd.core.database.WatchdDatabase
import app.watchd.core.sync.SyncScheduler
import coil3.SingletonImageLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The privacy screen's one-tap actions. */
@Singleton
class PrivacyActions @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val recent: RecentSearchesStore,
    private val database: WatchdDatabase,
    private val sync: SyncScheduler,
) {
    /** Turning history off also forgets what's saved. */
    suspend fun setSaveSearchHistory(enabled: Boolean) {
        settings.setSaveSearchHistory(enabled)
        if (!enabled) recent.clear()
    }

    suspend fun clearSearchHistory() = recent.clear()

    suspend fun setSecureScreen(enabled: Boolean) = settings.setSecureScreen(enabled)

    /**
     * Deletes the cached posters and the local copy of your Trakt data, then fetches it again.
     * Nothing on Trakt or AniList changes, and you stay signed in.
     */
    suspend fun clearCache() {
        withContext(Dispatchers.IO) {
            database.clearAllTables()
            val images = SingletonImageLoader.get(context)
            images.memoryCache?.clear()
            images.diskCache?.clear()
        }
        sync.syncNow()
    }
}
