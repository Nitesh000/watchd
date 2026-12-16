package app.watchd.core.sync

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncModule {
    /** Starts empty; alerts add their hook here. */
    @Multibinds
    abstract fun syncHooks(): Set<SyncHook>
}
