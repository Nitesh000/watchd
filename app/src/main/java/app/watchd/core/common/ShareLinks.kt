package app.watchd.core.common

import android.net.Uri
import app.watchd.core.model.MediaType

/**
 * Links that open a title in Watchd: `https://watchd.thecodingant.in/open/?tv=1399&t=Title`.
 * Android opens them in the app when it's installed (verified App Link); otherwise the website's
 * /open page offers the download. `watchd://open/?tv=1399` is the same link for unverified builds.
 */
object ShareLinks {
    private const val HOST = "watchd.thecodingant.in"
    private const val PATH = "/open/"
    private const val MOVIE = "movie"
    private const val TV = "tv"
    private const val ANIME = "anime"
    private const val TITLE = "t"

    fun title(type: MediaType, tmdbId: Long, title: String): String =
        build(if (type == MediaType.Movie) MOVIE else TV, tmdbId, title)

    fun anime(aniListId: Long, title: String): String = build(ANIME, aniListId, title)

    private fun build(kind: String, id: Long, title: String): String = Uri.Builder()
        .scheme("https").authority(HOST).path(PATH)
        .appendQueryParameter(kind, id.toString())
        .appendQueryParameter(TITLE, title)
        .build().toString()

    sealed interface Target {
        val title: String

        data class Title(val type: MediaType, val tmdbId: Long, override val title: String) : Target
        data class Anime(val aniListId: Long, override val title: String) : Target
    }

    /** Reads a shared link, from the website or the `watchd://open` scheme. */
    fun parse(uri: Uri): Target? {
        val web = uri.scheme == "https" && uri.host == HOST && uri.path.orEmpty().startsWith("/open")
        val app = uri.host == "open" && uri.scheme != "https"
        if (!web && !app) return null
        val title = uri.getQueryParameter(TITLE).orEmpty()
        fun id(key: String) = uri.getQueryParameter(key)?.toLongOrNull()?.takeIf { it > 0 }
        return id(MOVIE)?.let { Target.Title(MediaType.Movie, it, title) }
            ?: id(TV)?.let { Target.Title(MediaType.Tv, it, title) }
            ?: id(ANIME)?.let { Target.Anime(it, title) }
    }
}
