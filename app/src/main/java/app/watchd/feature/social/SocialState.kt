package app.watchd.feature.social

import app.watchd.core.data.progress.PosterResolver
import app.watchd.core.data.social.Activity
import app.watchd.core.data.social.SocialRepository
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A page-by-page AniList activity feed. */
data class Feed(
    val items: List<Activity> = emptyList(),
    val page: Int = 0,
    val hasMore: Boolean = true,
    val loading: Boolean = false,
    val failed: Boolean = false,
) {
    /** True before the first page arrives. */
    val initial: Boolean get() = page == 0 && items.isEmpty() && !failed
}

/** Loads [Feed] pages and keeps likes in step. */
internal class FeedPager(
    private val scope: CoroutineScope,
    private val social: SocialRepository,
    private val load: suspend (page: Int) -> Pair<List<Activity>, Boolean>,
) {
    private val _feed = MutableStateFlow(Feed())
    val feed: StateFlow<Feed> = _feed.asStateFlow()

    fun loadMore() {
        val current = _feed.value
        if (current.loading || !current.hasMore) return
        _feed.update { it.copy(loading = true, failed = false) }
        scope.launch {
            try {
                val (items, more) = load(current.page + 1)
                _feed.update { feed ->
                    val known = feed.items.map { it.id }.toSet()
                    feed.copy(
                        items = feed.items + items.filter { it.id !in known }.distinctBy { it.id },
                        page = current.page + 1,
                        hasMore = more,
                        loading = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                _feed.update { it.copy(loading = false, failed = true) }
            }
        }
    }

    fun refresh() {
        _feed.value = Feed()
        loadMore()
    }

    /** Likes or unlikes at once, then settles on what AniList says. */
    fun toggleLike(id: Long) {
        val before = _feed.value.items.firstOrNull { it.id == id } ?: return
        setLike(id, before.likes + if (before.liked) -1 else 1, !before.liked)
        scope.launch {
            runCatching { social.toggleLike(id, reply = false) }
                .onSuccess { (count, liked) -> setLike(id, count, liked) }
                .onFailure { setLike(id, before.likes, before.liked) }
        }
    }

    fun setLike(id: Long, count: Int, liked: Boolean) = _feed.update { feed ->
        feed.copy(items = feed.items.map { if (it.id == id) it.copy(likes = count, liked = liked) else it })
    }
}

/** TMDB posters for Trakt titles, which come without images. Each title is asked for once. */
internal class MediaPosters(private val scope: CoroutineScope, private val posters: PosterResolver) {
    private val _resolved = MutableStateFlow<Map<String, String>>(emptyMap())
    val resolved: StateFlow<Map<String, String>> = _resolved.asStateFlow()
    private val requested = mutableSetOf<String>()

    fun load(items: List<MediaItem>) {
        val missing = items.filter { it.posterUrl == null && requested.add(it.key) }
        if (missing.isEmpty()) return
        scope.launch {
            for (item in missing) {
                val path = when (item.type) {
                    MediaType.Tv -> posters.showPoster(item.tmdbId)
                    MediaType.Movie -> posters.moviePoster(item.tmdbId)
                }
                TmdbApi.poster(path)?.let { url -> _resolved.update { it + (item.key to url) } }
            }
        }
    }
}

private val MediaItem.key get() = "$type:$tmdbId"

internal fun List<MediaItem>.withPosters(images: Map<String, String>): List<MediaItem> =
    map { item -> images[item.key]?.let { item.copy(posterUrl = it) } ?: item }

internal fun MediaItem.withPoster(images: Map<String, String>): MediaItem =
    images[key]?.let { copy(posterUrl = it) } ?: this
