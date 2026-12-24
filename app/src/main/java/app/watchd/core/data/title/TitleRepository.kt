package app.watchd.core.data.title

import app.watchd.core.data.media.toMediaItem
import app.watchd.core.model.Company
import app.watchd.core.model.CompanyKind
import app.watchd.core.model.MediaType
import app.watchd.core.model.Person
import app.watchd.core.model.Provider
import app.watchd.core.model.RatingDistribution
import app.watchd.core.model.SeasonSummary
import app.watchd.core.model.TitleDetails
import app.watchd.core.model.Video
import app.watchd.core.model.WatchProviders
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.core.network.tmdb.TmdbCountryProviders
import app.watchd.core.network.tmdb.TmdbDetailsDto
import app.watchd.core.network.tmdb.TmdbProvider
import app.watchd.core.network.trakt.TraktApi
import app.watchd.core.network.trakt.TraktIds
import app.watchd.core.network.trakt.TraktSyncItems
import app.watchd.core.network.trakt.TraktSyncMovie
import app.watchd.core.network.trakt.TraktSyncShow
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.JsonPrimitive

@Singleton
class TitleRepository @Inject constructor(
    private val tmdb: TmdbApi,
    private val trakt: TraktApi,
) {
    private val traktIds = ConcurrentHashMap<String, Long>()

    /** [fresh] skips the HTTP cache, for a pull to refresh. */
    suspend fun details(
        type: MediaType,
        tmdbId: Long,
        country: String = Locale.getDefault().country,
        fresh: Boolean = false,
    ): TitleDetails {
        val cache = if (fresh) NO_CACHE else null
        val dto = when (type) {
            MediaType.Movie -> tmdb.movie(tmdbId, cacheControl = cache)
            MediaType.Tv -> tmdb.tv(tmdbId, cacheControl = cache)
        }
        return dto.toDetails(type, country)
    }

    /** Trakt rating distribution, or null when Trakt isn't configured or the title isn't on Trakt. */
    suspend fun ratings(type: MediaType, tmdbId: Long): RatingDistribution? {
        val traktId = traktId(type, tmdbId) ?: return null
        val ratings = trakt.ratings(type.traktPath, traktId.toString())
        return RatingDistribution(
            average = ratings.rating,
            votes = ratings.votes,
            counts = (1..MAX_RATING).map { ratings.distribution[it.toString()] ?: 0 },
        )
    }

    suspend fun traktId(type: MediaType, tmdbId: Long): Long? {
        val key = "${type.name}-$tmdbId"
        traktIds[key]?.let { return it }
        val result = trakt.lookupTmdb(tmdbId, type.traktType).firstOrNull() ?: return null
        val id = (result.movie?.ids ?: result.show?.ids)?.trakt ?: return null
        traktIds[key] = id
        return id
    }

    /**
     * Whether the signed-in user has watched this (a show counts once every aired episode is
     * watched) and, for a show they've started, the next episode to watch.
     */
    suspend fun watchState(type: MediaType, tmdbId: Long): WatchState {
        val id = traktId(type, tmdbId) ?: return WatchState(watched = false)
        return when (type) {
            MediaType.Movie -> WatchState(watched = trakt.history("movies", id).isNotEmpty())
            MediaType.Tv -> trakt.showProgress(id).let { progress ->
                WatchState(
                    watched = progress.aired > 0 && progress.completed >= progress.aired,
                    next = progress.nextEpisode
                        ?.takeIf { progress.completed > 0 }
                        ?.let { NextEpisode(it.season, it.number, it.title) },
                )
            }
        }
    }

    suspend fun addToWatchlist(type: MediaType, tmdbId: Long) {
        trakt.addToWatchlist(syncItems(type, tmdbId))
    }

    suspend fun removeFromWatchlist(type: MediaType, tmdbId: Long) {
        trakt.removeFromWatchlist(syncItems(type, tmdbId))
    }

    /** Marks a movie watched now. (Shows are marked per episode.) */
    suspend fun markMovieWatched(tmdbId: Long) {
        trakt.addToHistory(TraktSyncItems(movies = listOf(TraktSyncMovie(TraktIds(tmdb = tmdbId)))))
    }

    /** Adds every aired episode of the show to Trakt history; Trakt fills in the episodes. */
    suspend fun markShowWatched(tmdbId: Long) {
        trakt.addToHistory(TraktSyncItems(shows = listOf(TraktSyncShow(TraktIds(tmdb = tmdbId)))))
    }

    private fun syncItems(type: MediaType, tmdbId: Long) = when (type) {
        MediaType.Movie -> TraktSyncItems(movies = listOf(TraktSyncMovie(TraktIds(tmdb = tmdbId))))
        MediaType.Tv -> TraktSyncItems(shows = listOf(TraktSyncShow(TraktIds(tmdb = tmdbId))))
    }

    private companion object {
        const val MAX_RATING = 10
    }
}

data class NextEpisode(val season: Int, val number: Int, val title: String?)

data class WatchState(val watched: Boolean, val next: NextEpisode? = null)

val MediaType.traktType: String get() = if (this == MediaType.Movie) "movie" else "show"
val MediaType.traktPath: String get() = if (this == MediaType.Movie) "movies" else "shows"

private const val MAX_CAST = 20
private const val YEAR_LENGTH = 4
private const val MAX_SIMILAR = 20
private val KEY_CREW_JOBS = listOf("Director", "Creator", "Screenplay", "Writer", "Novel", "Original Music Composer")

/**
 * The people behind a title: creators (TV), directors, writers and the composer, in that order,
 * each person once with all their jobs ("Director, Writer").
 */
internal fun TmdbDetailsDto.keyCrew(): List<Person> {
    val creators = createdBy.map { Triple(it.id, it.name, it.profilePath) to "Creator" }
    val crew = credits?.crew.orEmpty().filter { it.job in KEY_CREW_JOBS }
        .sortedBy { KEY_CREW_JOBS.indexOf(it.job) }
        .map { Triple(it.id, it.name, it.profilePath) to it.job.orEmpty() }
    return (creators + crew).groupBy { it.first.first }.values.map { jobs ->
        val (id, name, photo) = jobs.first().first
        Person(id, name, jobs.map { it.second }.distinct().joinToString(", "), TmdbApi.poster(photo, size = "w185"))
    }.take(MAX_CREW)
}

private const val MAX_CREW = 12

internal fun TmdbDetailsDto.toDetails(type: MediaType, country: String): TitleDetails = TitleDetails(
    tmdbId = id,
    type = type,
    title = displayTitle,
    tagline = tagline?.takeIf { it.isNotBlank() },
    overview = overview?.takeIf { it.isNotBlank() },
    posterUrl = TmdbApi.poster(posterPath, size = "w500"),
    backdropUrl = TmdbApi.backdrop(backdropPath),
    backdropOriginalUrl = TmdbApi.original(backdropPath),
    posterOriginalUrl = TmdbApi.original(posterPath),
    year = (releaseDate ?: firstAirDate)?.take(YEAR_LENGTH)?.takeIf { it.length == YEAR_LENGTH },
    runtimeMinutes = runtime ?: episodeRunTime.firstOrNull(),
    rating = voteAverage?.takeIf { (voteCount ?: 0) > 0 },
    voteCount = voteCount,
    status = status,
    genres = genres.map { it.name },
    genreIds = genres.map { it.id },
    keywords = keywords?.all.orEmpty().map { it.name },
    seasons = seasons.map {
        SeasonSummary(
            it.seasonNumber,
            it.name ?: "Season ${it.seasonNumber}",
            it.episodeCount,
            TmdbApi.poster(it.posterPath),
            it.airDate,
        )
    },
    cast = credits?.cast.orEmpty().take(MAX_CAST).map {
        Person(it.id, it.name, it.character, TmdbApi.poster(it.profilePath, size = "w185"))
    },
    crew = keyCrew(),
    videos = videos?.results.orEmpty()
        .filter { it.site == "YouTube" && it.type in setOf("Trailer", "Teaser") }
        .sortedWith(
            compareByDescending<app.watchd.core.network.tmdb.TmdbVideo> {
                it.type == "Trailer"
            }.thenByDescending { it.official },
        )
        .map { Video(it.name, it.key, it.type) },
    providers = watchProviders?.results?.let { results ->
        (results[country] ?: results["US"])?.toProviders(if (results.containsKey(country)) country else "US")
    },
    similar = (recommendations?.results.orEmpty().ifEmpty { similar?.results.orEmpty() })
        .take(MAX_SIMILAR)
        .mapNotNull { it.toMediaItem(fallbackType = type) },
    collectionName = collection?.name,
    imdbId = (externalIds?.get("imdb_id") as? JsonPrimitive)?.content?.takeIf { it.startsWith("tt") },
    companies = productionCompanies.map {
        Company(it.id, it.name, CompanyKind.TmdbCompany, TmdbApi.logo(it.logoPath, size = "w185"))
    } + networks.map { Company(it.id, it.name, CompanyKind.TmdbNetwork, TmdbApi.logo(it.logoPath, size = "w185")) },
)

private fun TmdbCountryProviders.toProviders(country: String) = WatchProviders(
    country = country,
    link = link,
    stream = flatrate.map { it.toProvider() },
    rent = rent.map { it.toProvider() },
    buy = buy.map { it.toProvider() },
    free = (free + ads).distinctBy { it.id }.map { it.toProvider() },
)

private fun TmdbProvider.toProvider() = Provider(id, name, TmdbApi.poster(logoPath, size = "w92"))

/** Cache-Control for a request that must reach the server. */
internal const val NO_CACHE = "no-cache"
