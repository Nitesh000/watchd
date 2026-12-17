package app.watchd.navigation

import kotlinx.serialization.Serializable

@Serializable data object ContinueRoute

@Serializable data object MoviesTvRoute

@Serializable data object AnimeRoute

@Serializable data object ProfileRoute

@Serializable data object SettingsRoute

@Serializable data object SearchRoute

/**
 * A movie or show page. [posterUrl] and [title] are passed along so the page can draw the hero
 * immediately (and run the shared-element transition) before details load.
 */
@Serializable
data class TitleRoute(
    val type: String,
    val tmdbId: Long,
    val title: String = "",
    val posterUrl: String? = null,
)

@Serializable
data class SeasonRoute(val showTmdbId: Long, val season: Int, val showTitle: String = "")

@Serializable
data class EpisodeRoute(val showTmdbId: Long, val season: Int, val episode: Int, val showTitle: String = "")

@Serializable
data class AnimeDetailRoute(val aniListId: Long, val title: String = "", val coverUrl: String? = null)

@Serializable
data object StatsRoute

/** [source] is "tmdb" (with [type] Movie or Tv) or "anilist". */
@Serializable
data class ShareRoute(val source: String, val id: Long, val type: String? = null)

/** Anime browse with filters. Starts from [shelf] (an AnimeShelf name) or [genre]; [search] focuses the field. */
@Serializable
data class AnimeBrowseRoute(val shelf: String? = null, val genre: String? = null, val search: Boolean = false)

@Serializable
data object AnimeScheduleRoute

/** A ready-made Movies & TV list (a MediaShelf name) for [type] ("Movie" or "Tv"). */
@Serializable
data class MediaShelfRoute(val type: String, val shelf: String)

/** Movies & TV browse with filters, optionally starting from one genre. */
@Serializable
data class MediaBrowseRoute(val type: String, val genreId: Int? = null, val genreName: String? = null)

@Serializable
data object AboutRoute

/** A cast member (TMDB) or a voice actor or staff member (AniList). [source] is a PersonSource name. */
@Serializable
data class PersonRoute(val source: String, val id: Long, val name: String = "", val imageUrl: String? = null)

/** The signed-in user's AniList lists. [type] is a LibraryType name. */
@Serializable
data class AniListLibraryRoute(val type: String = "Anime")
