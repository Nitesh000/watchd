package app.watchd.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.auth.AniListAuthStore
import app.watchd.core.data.auth.TraktAuthStore
import app.watchd.core.data.history.HistoryRepository
import app.watchd.core.data.ratings.RatingsRepository
import app.watchd.core.data.stats.ActivityDays
import app.watchd.core.data.stats.StatsSummary
import app.watchd.core.data.stats.WatchStats
import app.watchd.core.data.stats.YearInReview
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.AniStatsRoot
import app.watchd.core.network.anilist.GraphQlRequest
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
    /** AniList's own statistics; null when signed out of AniList or still loading. */
    val aniList: AniStatsRoot? = null,
    /** Your Trakt ratings by score (index 0 is 1); null when there are none. */
    val ratings: List<Int>? = null,
)

private data class Transient(
    val syncing: Boolean = false,
    val error: String? = null,
    val totals: TraktStats? = null,
    val year: Int? = null,
    val aniList: AniStatsRoot? = null,
    val ratings: List<Int>? = null,
)

private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val history: HistoryRepository,
    private val auth: TraktAuthStore,
    private val clock: Clock,
    private val aniListApi: AniListApi,
    private val aniListAuth: AniListAuthStore,
    private val ratings: RatingsRepository,
    activityDays: ActivityDays,
) : ViewModel() {
    val aniListSignedIn: Boolean get() = aniListAuth.currentToken() != null

    private val transient = MutableStateFlow(Transient())

    val state: StateFlow<StatsUiState> = combine(
        history.history,
        auth.session,
        transient,
        activityDays.aniList,
    ) { plays, session, t, aniListDays ->
        val zone = ZoneId.systemDefault()
        val summary = WatchStats.summary(plays, LocalDate.now(clock.withZone(zone)), zone, otherDays = aniListDays)
        val year = t.year ?: summary.years.firstOrNull()
        StatsUiState(
            signedIn = session != null,
            syncing = t.syncing,
            error = t.error,
            summary = summary,
            traktTotals = t.totals,
            selectedYear = year,
            review = year?.let { WatchStats.yearInReview(plays, it, zone, otherDays = aniListDays) },
            hasHistory = plays.isNotEmpty(),
            aniList = t.aniList,
            ratings = t.ratings,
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
        loadServerStats()
    }

    private fun loadServerStats() {
        if (aniListSignedIn) {
            viewModelScope.launch {
                val stats = runCatching {
                    aniListApi.viewerStats(GraphQlRequest(AniListQueries.VIEWER_STATS)).data?.viewer?.statistics
                }
                    .getOrNull()
                transient.update { it.copy(aniList = stats) }
            }
        }
        if (auth.session.value != null) {
            viewModelScope.launch {
                val counts = runCatching {
                    ratings.distribution().toList()
                }.getOrNull()?.takeIf { it.any { n -> n > 0 } }
                transient.update { it.copy(ratings = counts) }
            }
        }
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
