package app.watchd.core.alerts

import app.watchd.core.sync.SyncHook
import app.watchd.widget.WidgetUpdater
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
abstract class AlertsModule {
    @Binds
    @IntoSet
    abstract fun alertHook(scheduler: AlertScheduler): SyncHook

    @Binds
    @IntoSet
    abstract fun widgetHook(updater: WidgetUpdater): SyncHook
}
