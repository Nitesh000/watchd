package app.watchd.core.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.watchd.core.data.animemap.AnimeMappingRepository
import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.progress.ProgressRepository
import app.watchd.core.data.settings.SettingsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first

/** The periodic fetch: Trakt progress, calendar, watchlist and history, plus the anime mapping. */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val auth: TraktAuthStore,
    private val settings: SettingsRepository,
    private val progress: ProgressRepository,
    private val history: HistoryRepository,
    private val mappings: AnimeMappingRepository,
    private val hooks: Set<@JvmSuppressWildcards SyncHook>,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        if (auth.session.value != null) {
            progress.refresh(settings.settings.first().showSpecials)
            history.sync()
        }
        mappings.ensureFresh()
        hooks.forEach { it.afterSync() }
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        // WorkManager only needs to know whether to retry; the next run will surface the same error again.
        if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
    }
}

/** Work that runs after each successful fetch, such as scheduling exact air-time alerts. */
fun interface SyncHook {
    suspend fun afterSync()
}
