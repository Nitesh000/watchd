package app.watchd.core.data.share

import android.content.Context
import android.graphics.Bitmap
import app.watchd.core.common.ShareLinks
import app.watchd.core.data.anime.AnimeRepository
import app.watchd.core.data.history.TYPE_EPISODE
import app.watchd.core.data.history.TYPE_MOVIE
import app.watchd.core.data.title.TitleRepository
import app.watchd.core.database.HistoryDao
import app.watchd.core.model.MediaType
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

enum class ShareKind { Movie, Show, Anime }

/** Everything a share template can draw. Images are preloaded so the capture never shows a placeholder. */
data class ShareCardData(
    val kind: ShareKind,
    val title: String,
    val year: String?,
    val genres: List<String>,
    /** Community score out of 10 (TMDB or AniList). */
    val communityScore: Double?,
    val runtimeMinutes: Int?,
    /** Plays of this title in the user's history: 1 for a movie, episode count for a show. */
    val plays: Int,
    /** Total minutes spent on this title according to history. */
    val minutesWatched: Long,
    val tagline: String?,
    val studioOrDirector: String?,
    val accent: Int?,
    val poster: Bitmap?,
    val backdrop: Bitmap?,
    val date: LocalDate,
    /** Opens this title in Watchd, or offers the download (see [ShareLinks]). */
    val link: String,
)

@Singleton
class ShareRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val titles: TitleRepository,
    private val anime: AnimeRepository,
    private val history: HistoryDao,
    private val clock: Clock,
) {
    suspend fun forTitle(type: MediaType, tmdbId: Long): ShareCardData {
        val details = titles.details(type, tmdbId)
        val historyType = if (type == MediaType.Movie) TYPE_MOVIE else TYPE_EPISODE
        val plays = history.byType(historyType).filter { it.tmdbId == tmdbId }
        return ShareCardData(
            kind = if (type == MediaType.Movie) ShareKind.Movie else ShareKind.Show,
            title = details.title,
            year = details.year,
            genres = details.genres.take(MAX_GENRES),
            communityScore = details.rating,
            runtimeMinutes = details.runtimeMinutes,
            plays = plays.size.coerceAtLeast(if (type == MediaType.Movie) 1 else 0),
            minutesWatched = plays.sumOf { it.runtimeMinutes.toLong() },
            tagline = details.tagline,
            studioOrDirector = details.crew.firstOrNull { it.role == "Director" || it.role == "Creator" }?.name,
            accent = null,
            poster = bitmap(details.posterUrl, POSTER_W, POSTER_H),
            backdrop = bitmap(details.backdropUrl, BACKDROP_W, BACKDROP_H),
            date = LocalDate.now(clock.withZone(ZoneId.systemDefault())),
            link = ShareLinks.title(type, tmdbId, details.title),
        )
    }

    suspend fun forAnime(aniListId: Long): ShareCardData {
        val details = anime.details(aniListId)
        return ShareCardData(
            kind = ShareKind.Anime,
            title = details.title,
            year = details.seasonYear?.toString(),
            genres = details.genres.take(MAX_GENRES),
            communityScore = details.score?.let { it / SCORE_SCALE },
            runtimeMinutes = details.durationMinutes,
            plays = details.episodes ?: 0,
            minutesWatched = (details.episodes ?: 0).toLong() * (details.durationMinutes ?: 0),
            tagline = details.romaji,
            studioOrDirector = details.studio,
            accent = details.coverColor?.let { runCatching { android.graphics.Color.parseColor(it) }.getOrNull() },
            poster = bitmap(details.coverUrl, POSTER_W, POSTER_H),
            backdrop = bitmap(details.bannerUrl ?: details.coverUrl, BACKDROP_W, BACKDROP_H),
            date = LocalDate.now(clock.withZone(ZoneId.systemDefault())),
            link = ShareLinks.anime(aniListId, details.title),
        )
    }

    private suspend fun bitmap(url: String?, w: Int, h: Int): Bitmap? {
        if (url == null) return null
        val request = ImageRequest.Builder(context).data(url).size(w, h).allowHardware(false).build()
        return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
    }

    private companion object {
        const val MAX_GENRES = 3
        const val SCORE_SCALE = 10.0
        const val POSTER_W = 500
        const val POSTER_H = 750
        const val BACKDROP_W = 1280
        const val BACKDROP_H = 720
    }
}
