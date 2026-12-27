package app.watchd.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.watchd.core.data.anime.AniListLibrary
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.database.AnimeMappingDao
import app.watchd.core.database.ProgressDao
import app.watchd.core.database.UpcomingEntity
import app.watchd.core.model.AiringEntry
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.core.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One airing: a show episode from Trakt or an anime episode from AniList. */
data class Airing(
    val key: String,
    val title: String,
    val posterUrl: String?,
    val season: Int?,
    val episode: Int,
    val episodeTitle: String?,
    val airsAt: Instant,
    /** TMDB show id for Trakt shows. */
    val showTmdbId: Long?,
    /** AniList id for anime. */
    val aniListId: Long?,
)

data class CalendarDay(val date: LocalDate, val airings: List<Airing>)

private const val STOP_TIMEOUT_MS = 5_000L
private val HORIZON: Duration = Duration.ofDays(14)
private val GRACE: Duration = Duration.ofHours(12)
private val CALENDAR_STATUSES = setOf(ListStatus.Current, ListStatus.Repeating, ListStatus.Planning)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    progressDao: ProgressDao,
    private val sync: SyncScheduler,
    private val library: AniListLibrary,
    private val anime: AnimeRepository,
    private val mappings: AnimeMappingDao,
    private val clock: Clock,
) : ViewModel() {
    private val now: Instant = clock.instant()
    private val animeAirings = MutableStateFlow<List<Airing>?>(if (library.signedIn) null else emptyList())

    /** Null until both sources have answered. */
    val days: StateFlow<List<CalendarDay>?> = combine(
        progressDao.upcoming(now.minus(GRACE).toString()),
        animeAirings,
    ) { shows, animeList ->
        if (animeList == null) return@combine null
        val traktTmdb = shows.mapNotNull { it.showTmdbId }.toSet()
        val onTrakt = if (traktTmdb.isEmpty()) {
            emptySet()
        } else {
            mappings.allByTmdbTv(traktTmdb.toList()).map {
                it.anilistId
            }.toSet()
        }
        val zone = ZoneId.systemDefault()
        (shows.map { it.toAiring() } + animeList.filter { it.aniListId !in onTrakt })
            // The list keys on each airing: a repeat would crash it.
            .distinctBy { it.key }
            .sortedBy { it.airsAt }
            .groupBy { it.airsAt.atZone(zone).toLocalDate() }
            .map { (date, airings) -> CalendarDay(date, airings) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    init {
        loadAnime()
    }

    /** Pull to refresh: sync Trakt shows and load anime airings again. */
    fun refresh() {
        sync.syncNow()
        loadAnime()
    }

    private fun loadAnime() {
        if (library.signedIn) {
            viewModelScope.launch {
                val list = runCatching {
                    val ids = library.collection(LibraryType.Anime, includeAdult = true)
                        .filter { it.status in CALENDAR_STATUSES && it.nextAiringAt != null }
                        .map { it.mediaId }
                    if (ids.isEmpty()) {
                        emptyList()
                    } else {
                        anime.airingFor(ids, now.minus(GRACE), now.plus(HORIZON)).map {
                            it.toAiring()
                        }
                    }
                }.getOrDefault(emptyList())
                animeAirings.value = list
            }
        }
    }
}

private fun UpcomingEntity.toAiring() = Airing(
    key = "trakt:$episodeTraktId",
    title = showTitle,
    posterUrl = TmdbApi.poster(posterPath),
    season = season,
    episode = number,
    episodeTitle = episodeTitle,
    airsAt = runCatching { Instant.parse(firstAired) }.getOrDefault(Instant.EPOCH),
    showTmdbId = showTmdbId,
    aniListId = null,
)

private fun AiringEntry.toAiring() = Airing(
    key = "anilist:$scheduleId",
    title = anime.title,
    posterUrl = anime.coverUrl,
    season = null,
    episode = episode,
    episodeTitle = null,
    airsAt = airingAt,
    showTmdbId = null,
    aniListId = anime.id,
)
