package app.watchd.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.stats.StatsSummary
import app.watchd.core.data.stats.WatchStats
import app.watchd.core.data.stats.YearInReview
import app.watchd.core.network.trakt.TraktStats
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StatsUiState(
    val signedIn: Boolean = false,
    val syncing: Boolean = false,
    val error: String? = null,
    val summary: StatsSummary? = null,
    val traktTotals: TraktStats? = null,
    val selectedYear: Int? = null,
    val review: YearInReview? = null,
    val hasHistory: Boolean = false,
)

private data class Transient(
    val syncing: Boolean = false,
    val error: String? = null,
    val totals: TraktStats? = null,
    val year: Int? = null,
)

private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val history: HistoryRepository,
    private val auth: TraktAuthStore,
    private val clock: Clock,
) : ViewModel() {
    private val transient = MutableStateFlow(Transient())

    val state: StateFlow<StatsUiState> = combine(history.history, auth.session, transient) { plays, session, t ->
        val zone = ZoneId.systemDefault()
        val summary = WatchStats.summary(plays, LocalDate.now(clock.withZone(zone)), zone)
        val year = t.year ?: summary.years.firstOrNull()
        StatsUiState(
            signedIn = session != null,
            syncing = t.syncing,
            error = t.error,
            summary = summary,
            traktTotals = t.totals,
            selectedYear = year,
            review = year?.let { WatchStats.yearInReview(plays, it, zone) },
            hasHistory = plays.isNotEmpty(),
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            StatsUiState(
                signedIn =
                auth.session.value != null,
            ),
        )

    init {
        refresh(full = false)
    }

    fun refresh(full: Boolean = true) {
        if (auth.session.value == null) return
        transient.update { it.copy(syncing = true, error = null) }
        viewModelScope.launch {
            try {
                history.sync(full)
                val totals = runCatching { history.traktTotals() }.getOrNull()
                transient.update { it.copy(syncing = false, totals = totals ?: it.totals) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                transient.update { it.copy(syncing = false, error = e.message) }
            }
        }
    }

    fun selectYear(year: Int) = transient.update { it.copy(year = year) }
}
