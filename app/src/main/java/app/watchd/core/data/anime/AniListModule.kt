package app.watchd.core.data.anime

import app.watchd.core.data.library.LibraryIndexer
import app.watchd.core.data.stats.ActivityDays
import app.watchd.core.sync.SyncHook
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
abstract class AniListModule {
    /** Pushes anime progress from Trakt to AniList after each sync. */
    @Binds
    @IntoSet
    abstract fun aniListProgressHook(library: AniListLibrary): SyncHook

    /** Refreshes the AniList activity days the watch streak counts. */
    @Binds
    @IntoSet
    abstract fun activityDaysHook(days: ActivityDays): SyncHook

    /** Rebuilds the local library search index after each sync. */
    @Binds
    @IntoSet
    abstract fun libraryIndexHook(indexer: LibraryIndexer): SyncHook
}
