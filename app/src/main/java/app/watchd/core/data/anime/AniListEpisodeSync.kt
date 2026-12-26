package app.watchd.core.data.anime

import app.watchd.core.data.watchlist.WatchlistRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/**
 * Where an anime's AniList episodes sit on the TMDB/Trakt show it maps to: AniList episode n is
 * episode n + [offset] of [season].
 */
data class AniListLink(val aniListId: Long, val season: Int, val offset: Int) {
    /** The season/episode keys that AniList [progress] covers. */
    fun watchedKeys(progress: Int): Set<Pair<Int, Int>> = (1..progress).map { season to it + offset }.toSet()

    /**
     * AniList progress after marking [keys] watched (or not), or null when it doesn't change.
     * AniList only stores a count, so ticking episode 5 means 1 to 5, and unticking 2 leaves 1.
     */
    fun progressAfter(entry: ListEntry, keys: Collection<Pair<Int, Int>>, watched: Boolean): Int? {
        val numbers = keys.filter { it.first == season }
            .map { it.second - offset }
            .filter { it >= 1 && (entry.total == null || it <= entry.total) }
        if (numbers.isEmpty()) return null
        val next = if (watched) maxOf(entry.progress, numbers.max()) else minOf(entry.progress, numbers.min() - 1)
        return next.takeIf { it != entry.progress }
    }
}

/**
 * Keeps an anime's AniList progress in step with the Trakt season and episode pages opened from it,
 * so episodes you've tracked on AniList show as watched there, and ticking one there updates AniList.
 */
@Singleton
class AniListEpisodeSync @Inject constructor(
    private val library: AniListLibrary,
    private val planned: WatchlistRepository,
) {
    /** Your AniList entry, or null when signed out of AniList (or anime is turned off). */
    suspend fun entry(link: AniListLink): ListEntry? {
        if (!library.signedIn) return null
        return runCatching { library.entry(link.aniListId) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
    }

    /** Saves the progress [keys] imply, and returns the saved entry; null when nothing changed. */
    suspend fun mark(
        entry: ListEntry,
        link: AniListLink,
        keys: Collection<Pair<Int, Int>>,
        watched: Boolean,
        title: String,
    ): ListEntry? {
        val progress = link.progressAfter(entry, keys, watched) ?: return null
        val saved = library.save(entry, statusFor(entry, progress), progress, entry.score)
        if (saved.status != entry.status) planned.applyAniListStatus(saved, title, null)
        return saved
    }
}

/** Finishing completes the title; watching something planned, finished or unlisted makes it current. */
internal fun statusFor(entry: ListEntry, progress: Int): ListStatus = when {
    entry.total != null && progress >= entry.total -> ListStatus.Completed
    entry.status == null || entry.status == ListStatus.Planning || entry.status == ListStatus.Completed ->
        ListStatus.Current
    else -> entry.status
}
