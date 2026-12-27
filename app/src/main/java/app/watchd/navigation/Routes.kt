package app.watchd.navigation

import app.watchd.core.data.anime.AniListLink
import kotlinx.serialization.Serializable

/** The tab shell: the four tabs and the floating nav, pushed pages slide over it as one page. */
@Serializable data object MainRoute

@Serializable data object ContinueRoute

@Serializable data object MoviesTvRoute

@Serializable data object AnimeRoute

@Serializable data object ProfileRoute

@Serializable data object SettingsRoute

/** One page of Settings; [category] is a [app.watchd.feature.settings.SettingsCategory] name. */
@Serializable data class SettingsCategoryRoute(val category: String)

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
    /** Shown in the header until details load, so a banner can grow straight into it. */
    val backdropUrl: String? = null,
)

@Serializable
data class SeasonRoute(
    val showTmdbId: Long,
    val season: Int,
    val showTitle: String = "",
    /** Opened from an anime: its AniList id, and AniList episode n is episode n + [episodeOffset] here. */
    val aniListId: Long? = null,
    val episodeOffset: Int = 0,
) {
    val aniListLink: AniListLink? get() = aniListId?.let { AniListLink(it, season, episodeOffset) }

    /** An episode of this season, keeping the AniList link (it only applies within this season). */
    fun episode(season: Int, episode: Int) = EpisodeRoute(
        showTmdbId,
        season,
        episode,
        showTitle,
        aniListId.takeIf { season == this.season },
        episodeOffset,
    )
}

@Serializable
data class EpisodeRoute(
    val showTmdbId: Long,
    val season: Int,
    val episode: Int,
    val showTitle: String = "",
    val aniListId: Long? = null,
    val episodeOffset: Int = 0,
) {
    val aniListLink: AniListLink? get() = aniListId?.let { AniListLink(it, season, episodeOffset) }

    /** The next episode, keeping the AniList link while it stays in the same season. */
    fun next(season: Int, episode: Int) = copy(
        season = season,
        episode = episode,
        aniListId = aniListId.takeIf { season == this.season },
    )
}

@Serializable
data class AnimeDetailRoute(val aniListId: Long, val title: String = "", val coverUrl: String? = null)

@Serializable
data object StatsRoute

/** [source] is "tmdb" (with [type] Movie or Tv) or "anilist". */
@Serializable
data class ShareRoute(val source: String, val id: Long, val type: String? = null)

/** Anime browse with filters. Starts from [shelf] (an AnimeShelf name) or [genre]; [search] focuses the field. */
@Serializable
data class AnimeBrowseRoute(
    val shelf: String? = null,
    val genre: String? = null,
    val search: Boolean = false,
    /** Browse manga instead; [shelf] is then a MangaShelf name. */
    val manga: Boolean = false,
    /** A search to start with, from the search screen's "More filters". */
    val query: String? = null,
    /** An AniList tag to start with, from a tag on a title's page. */
    val tag: String? = null,
)

@Serializable
data object AnimeScheduleRoute

/** A ready-made Movies & TV list (a MediaShelf name) for [type] ("Movie" or "Tv"). */
@Serializable
data class MediaShelfRoute(val type: String, val shelf: String)

/** Movies & TV browse with filters, optionally starting from one genre. */
@Serializable
data class MediaBrowseRoute(
    val type: String,
    val genreId: Int? = null,
    val genreName: String? = null,
    /** A search to start with, from the search screen's "More filters". */
    val query: String? = null,
)

@Serializable
data object AboutRoute

/** A cast member (TMDB) or a voice actor or staff member (AniList). [source] is a PersonSource name. */
@Serializable
data class PersonRoute(val source: String, val id: Long, val name: String = "", val imageUrl: String? = null)

/** The signed-in user's AniList lists. [type] is a LibraryType name. */
@Serializable
data class AniListLibraryRoute(val type: String = "Anime")

/** Everything in one Profile row. [list] is a ProfileList name. */
@Serializable
data class ProfileListRoute(val list: String)

/** Your watchlist across Trakt and AniList. */
@Serializable
data object WatchlistRoute

/** Find people, the AniList feed and your Trakt circle. */
@Serializable
data object CommunityRoute

/** Someone's profile. [source] is a SocialSource name; [id] is a Trakt slug or an AniList user id. */
@Serializable
data class UserRoute(val source: String, val id: String, val name: String = "", val avatarUrl: String? = null)

/** Who someone follows, or who follows them. */
@Serializable
data class PeopleRoute(val source: String, val id: String, val name: String = "", val followers: Boolean = false)

/** One Trakt list. [user] is the owner's slug; [mine] lets you delete it. */
@Serializable
data class TraktListRoute(val user: String, val listId: Long, val name: String = "", val mine: Boolean = false)

/** An AniList status or list update with its replies. */
@Serializable
data class ActivityRoute(val id: Long)

/** Every play on Trakt, newest first. */
@Serializable
data object HistoryRoute

/** Upcoming episodes of your shows (Trakt) and anime (AniList). */
@Serializable
data object CalendarRoute

/** AniList forum threads about one anime or manga. */
@Serializable
data class DiscussionsRoute(val mediaId: Long, val title: String = "", val manga: Boolean = false)

/** Everything a company, network or studio made. [kind] is a CompanyKind name. */
@Serializable
data class CompanyRoute(val kind: String, val id: Long, val name: String = "")

/** One AniList review in full. */
@Serializable
data class ReviewRoute(val id: Long)

/** Write an AniList review of [mediaId]. */
@Serializable
data class WriteReviewRoute(val mediaId: Long, val title: String = "")

/** One AniList forum thread with its comments. */
@Serializable
data class ThreadRoute(val id: Long, val title: String = "")

/**
 * One row of a detail page in full, as a list: [source] is a [app.watchd.core.model.MediaType]
 * name for a TMDB title or [SECTION_ANILIST] for an anime or manga; [section] a
 * [app.watchd.feature.section.DetailSection] name; [title] the title it belongs to.
 */
@Serializable data class SectionRoute(val source: String, val id: Long, val section: String, val title: String)

const val SECTION_ANILIST = "AniList"
