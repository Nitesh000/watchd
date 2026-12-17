package app.watchd.feature.profile

import app.watchd.core.data.progress.PosterResolver
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.core.network.tmdb.TmdbApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Posters looked up from TMDB for history rows, which don't carry images. Each title is asked for once. */
internal class PosterCache(private val scope: CoroutineScope, private val posters: PosterResolver) {
    private val _resolved = MutableStateFlow<Map<String, String>>(emptyMap())
    val resolved: StateFlow<Map<String, String>> = _resolved.asStateFlow()
    private val requested = mutableSetOf<String>()

    fun load(titles: List<ProfileTitle>) {
        val missing = titles.filter { it.item.posterUrl == null && requested.add(posterKey(it.item)) }
        if (missing.isEmpty()) return
        scope.launch {
            for (title in missing) {
                val path = when (title.item.type) {
                    MediaType.Tv -> posters.showPoster(title.item.tmdbId)
                    MediaType.Movie -> posters.moviePoster(title.item.tmdbId)
                }
                TmdbApi.poster(path)?.let { url -> _resolved.update { it + (posterKey(title.item) to url) } }
            }
        }
    }
}

internal fun posterKey(item: MediaItem) = "${item.type}:${item.tmdbId}"

internal fun ProfileTitle.withPoster(images: Map<String, String>): ProfileTitle =
    images[posterKey(item)]?.let { copy(item = item.copy(posterUrl = it)) } ?: this
