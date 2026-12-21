package app.watchd.core.backup

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.watchd.core.data.settings.BackupFrequency
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.di.ApplicationScope
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Keeps the periodic [BackupWorker] in step with the backup frequency and folder. */
@Singleton
class BackupScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    @ApplicationScope private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch {
            settings.settings
                .map { it.backupFrequency.takeIf { _ -> it.backupFolder != null } ?: BackupFrequency.Off }
                .distinctUntilChanged()
                .collect(::schedule)
        }
    }

    fun backupNow() {
        val request = OneTimeWorkRequestBuilder<BackupWorker>().setConstraints(constraints()).build()
        WorkManager.getInstance(context).enqueueUniqueWork(ONE_OFF, ExistingWorkPolicy.REPLACE, request)
    }

    private fun schedule(frequency: BackupFrequency) {
        val work = WorkManager.getInstance(context)
        if (frequency == BackupFrequency.Off) {
            work.cancelUniqueWork(PERIODIC)
            return
        }
        val request = PeriodicWorkRequestBuilder<BackupWorker>(Duration.ofHours(frequency.hours))
            .setConstraints(constraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, Duration.ofMinutes(BACKOFF_MINUTES))
            .build()
        work.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    // The Trakt part needs the network; battery-not-low keeps it out of the way.
    private fun constraints() = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(true)
        .build()

    private companion object {
        const val PERIODIC = "watchd-backup"
        const val ONE_OFF = "watchd-backup-now"
        const val BACKOFF_MINUTES = 30L
    }
}
