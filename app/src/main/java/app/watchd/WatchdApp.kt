package app.watchd

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.watchd.core.backup.BackupScheduler
import app.watchd.core.crash.CrashLog
import app.watchd.core.sync.SyncScheduler
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import javax.inject.Provider
import okhttp3.OkHttpClient

private const val MEMORY_CACHE_PERCENT = 0.25
private const val DISK_CACHE_BYTES = 250L * 1024 * 1024

@HiltAndroidApp
class WatchdApp :
    Application(),
    SingletonImageLoader.Factory,
    Configuration.Provider {

    @Inject lateinit var okHttp: Provider<OkHttpClient>

    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var syncScheduler: SyncScheduler

    @Inject lateinit var backupScheduler: BackupScheduler

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        syncScheduler.start()
        backupScheduler.start()
        // The watch streak is gone; drop the AniList activity days it cached.
        filesDir.resolve("datastore/activity_days.preferences_pb").delete()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { okHttp.get() })) }
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, MEMORY_CACHE_PERCENT).build() }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("images"))
                .maxSizeBytes(DISK_CACHE_BYTES)
                .build()
        }
        .crossfade(true)
        .build()
}
