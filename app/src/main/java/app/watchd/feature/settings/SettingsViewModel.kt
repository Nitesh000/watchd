package app.watchd.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.alerts.AlertScheduler
import app.watchd.core.data.auth.TraktAuthRepository
import app.watchd.core.data.auth.TraktSession
import app.watchd.core.data.settings.FetchInterval
import app.watchd.core.data.settings.PrivacyActions
import app.watchd.core.data.settings.ProfileIdentity
import app.watchd.core.data.settings.SettingsRepository
import app.watchd.core.data.settings.ThemeMode
import app.watchd.core.data.settings.UserSettings
import app.watchd.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val auth: TraktAuthRepository,
    private val alerts: AlertScheduler,
    private val privacy: PrivacyActions,
    private val widgets: WidgetUpdater,
) : ViewModel() {
    /** Runs one of the privacy screen's actions. */
    fun privacy(action: suspend PrivacyActions.() -> Unit) = launch { privacy.action() }

    fun canScheduleExactAlerts(): Boolean = alerts.canScheduleExact()
    fun rescheduleAlerts() = launch { alerts.reschedule() }

    val session: StateFlow<TraktSession?> = auth.session
    val traktConfigured: Boolean get() = auth.isConfigured

    fun authorizeUrl(): Uri = auth.authorizeUrl()
    fun signOut() = launch { auth.signOut() }

    val settings: StateFlow<UserSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UserSettings())

    /** For settings with no dedicated setter here. */
    fun update(change: suspend SettingsRepository.() -> Unit) = launch { repository.change() }

    /** A widget theme change, redrawn on the home screen straight away. */
    fun updateWidgets(change: suspend SettingsRepository.() -> Unit) = launch {
        repository.change()
        widgets.updateAll()
    }

    fun setThemeMode(mode: ThemeMode) = launch { repository.setThemeMode(mode) }
    fun setAmoled(enabled: Boolean) = launch { repository.setAmoledBlack(enabled) }
    fun setDynamicColor(enabled: Boolean) = launch { repository.setDynamicColor(enabled) }
    fun setFetchInterval(interval: FetchInterval) = launch { repository.setFetchInterval(interval) }
    fun setWifiOnly(enabled: Boolean) = launch { repository.setWifiOnly(enabled) }
    fun setAlerts(enabled: Boolean) = launch {
        repository.setNewEpisodeAlerts(enabled)
        alerts.reschedule()
    }
    fun setHideAdult(enabled: Boolean) = launch { repository.setHideAdult(enabled) }
    fun setSpoilerSafe(enabled: Boolean) = launch { repository.setSpoilerSafe(enabled) }
    fun setShowSpecials(enabled: Boolean) = launch { repository.setShowSpecials(enabled) }
    fun setWatchedToWatchlist(enabled: Boolean) = launch { repository.setWatchedToWatchlist(enabled) }
    fun setShowTimeLeft(enabled: Boolean) = launch { repository.setShowTimeLeft(enabled) }
    fun setCrashReports(enabled: Boolean) = launch { repository.setCrashReportsOptIn(enabled) }
    fun setProfileIdentity(identity: ProfileIdentity) = launch { repository.setProfileIdentity(identity) }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
