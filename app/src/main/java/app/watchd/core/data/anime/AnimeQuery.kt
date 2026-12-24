package app.watchd.core.data.anime

import app.watchd.core.common.AnimeSeason
import app.watchd.core.common.Season

/** AniList `MediaSort` values offered in the browse filters. [anime]/[manga] say where each applies. */
enum class AnimeSort(val aniList: String, val anime: Boolean = true, val manga: Boolean = true) {
    Trending("TRENDING_DESC"),
    Popularity("POPULARITY_DESC"),
    Score("SCORE_DESC"),
    Favourites("FAVOURITES_DESC"),
    Newest("START_DATE_DESC"),
    Oldest("START_DATE"),
    Title("TITLE_ROMAJI"),
    MostEpisodes("EPISODES_DESC", manga = false),
    MostChapters("CHAPTERS_DESC", anime = false),
    Longest("DURATION_DESC", manga = false),
    RecentlyUpdated("UPDATED_AT_DESC"),
    RecentlyAdded("ID_DESC"),
    ;

    companion object {
        fun forMedium(manga: Boolean): List<AnimeSort> = entries.filter { if (manga) it.manga else it.anime }
    }
}

/** AniList `MediaSource`: what the anime or manga was adapted from. */
enum class AnimeSource(val aniList: String) {
    Original("ORIGINAL"),
    Manga("MANGA"),
    LightNovel("LIGHT_NOVEL"),
    WebNovel("WEB_NOVEL"),
    Novel("NOVEL"),
    VisualNovel("VISUAL_NOVEL"),
    VideoGame("VIDEO_GAME"),
    Anime("ANIME"),
    Comic("COMIC"),
    Doujinshi("DOUJINSHI"),
    LiveAction("LIVE_ACTION"),
    PictureBook("PICTURE_BOOK"),
    MultimediaProject("MULTIMEDIA_PROJECT"),
    Other("OTHER"),
}

/** An AniList tag, from `MediaTagCollection`. [group] is a short heading such as Setting or Romance. */
data class FilterTag(val name: String, val group: String, val adult: Boolean)

enum class AnimeFormat(val aniList: String, val manga: Boolean = false) {
    Tv("TV"),
    TvShort("TV_SHORT"),
    Movie("MOVIE"),
    Ova("OVA"),
    Ona("ONA"),
    Special("SPECIAL"),
    Music("MUSIC"),
    Manga("MANGA", manga = true),
    Novel("NOVEL", manga = true),
    OneShot("ONE_SHOT", manga = true),
    ;

    companion object {
        fun forMedium(manga: Boolean): List<AnimeFormat> = entries.filter { it.manga == manga }
    }
}

enum class AnimeStatus(val aniList: String) {
    Airing("RELEASING"),
    Finished("FINISHED"),
    Upcoming("NOT_YET_RELEASED"),
    Hiatus("HIATUS"),
    Cancelled("CANCELLED"),
}

/** Country of origin: Japan for anime, China for donghua, Korea for aeni. */
enum class AnimeCountry(val code: String) {
    Japan("JP"),
    China("CN"),
    Korea("KR"),
    Taiwan("TW"),
}

/** Every filter the anime (or manga) browse screen offers. Unset fields are left out of the request. */
data class AnimeQuery(
    val search: String = "",
    /** Browse manga (and light novels) instead of anime. */
    val manga: Boolean = false,
    val sort: AnimeSort = AnimeSort.Popularity,
    val formats: Set<AnimeFormat> = emptySet(),
    val status: AnimeStatus? = null,
    val season: Season? = null,
    val year: Int? = null,
    val genres: Set<String> = emptySet(),
    /** Genres to leave out (tap a genre twice). */
    val excludedGenres: Set<String> = emptySet(),
    val minScore: Int? = null,
    val country: AnimeCountry? = null,
    val includeAdult: Boolean = false,
    // Advanced filters.
    val tags: Set<String> = emptySet(),
    val excludedTags: Set<String> = emptySet(),
    /** Titles with any of the included tags, not all of them. AniList only matches all, so the app merges. */
    val anyTag: Boolean = false,
    /** Only titles where the tags are central (AniList tag rank 60% or more). */
    val strongTags: Boolean = false,
    val sources: Set<AnimeSource> = emptySet(),
    /** Episodes for anime, chapters for manga. Either end can be open. */
    val lengthMin: Int? = null,
    val lengthMax: Int? = null,
    /** Episode length in minutes (anime only). */
    val durationMin: Int? = null,
    val durationMax: Int? = null,
    /** A release window, used instead of a single [year]. */
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    /** At least this many AniList users have it on a list. */
    val minPopularity: Int? = null,
    /** Leave out what's already on your AniList lists (signed in only). */
    val hideOnList: Boolean = false,
) {
    /** How many advanced filters are set, for the Advanced section's badge. */
    val advancedCount: Int get() = tags.size + excludedTags.size + sources.size + listOf(
        strongTags,
        lengthMin != null || lengthMax != null,
        durationMin != null || durationMax != null,
        yearFrom != null || yearTo != null,
        minPopularity != null,
        hideOnList,
    ).count { it }

    /** How many filters are set, for the badge on the filter button. Sort and search don't count. */
    val activeCount: Int get() = listOf(
        formats.isNotEmpty(),
        status != null,
        season != null,
        year != null,
        minScore != null,
        country != null,
    ).count { it } + genres.size + excludedGenres.size + advancedCount

    fun cleared(): AnimeQuery = AnimeQuery(search = search, manga = manga, sort = sort, includeAdult = includeAdult)
}

/** The ready-made lists on the Anime tab. Each opens the browse screen with these filters set. */
enum class AnimeShelf {
    TrendingNow,
    ThisSeason,
    NextSeason,
    Upcoming,
    AllTimePopular,
    TopRated,
    TopMovies,
    ;

    fun query(current: AnimeSeason): AnimeQuery = when (this) {
        TrendingNow -> AnimeQuery(sort = AnimeSort.Trending)
        ThisSeason -> AnimeQuery(season = current.season, year = current.year)
        NextSeason -> current.next().let { AnimeQuery(season = it.season, year = it.year) }
        Upcoming -> AnimeQuery(status = AnimeStatus.Upcoming)
        AllTimePopular -> AnimeQuery(sort = AnimeSort.Popularity)
        TopRated -> AnimeQuery(sort = AnimeSort.Score)
        TopMovies -> AnimeQuery(sort = AnimeSort.Score, formats = setOf(AnimeFormat.Movie))
    }
}

/** The ready-made lists on the Manga side of the Anime tab. */
enum class MangaShelf {
    Trending,
    Publishing,
    AllTimePopular,
    TopRated,
    Manhwa,
    LightNovels,
    ;

    fun query(): AnimeQuery = when (this) {
        Trending -> AnimeQuery(manga = true, sort = AnimeSort.Trending)
        Publishing -> AnimeQuery(manga = true, status = AnimeStatus.Airing, sort = AnimeSort.Popularity)
        AllTimePopular -> AnimeQuery(manga = true, sort = AnimeSort.Popularity)
        TopRated -> AnimeQuery(manga = true, sort = AnimeSort.Score)
        Manhwa -> AnimeQuery(manga = true, country = AnimeCountry.Korea, sort = AnimeSort.Popularity)
        LightNovels -> AnimeQuery(manga = true, formats = setOf(AnimeFormat.Novel), sort = AnimeSort.Popularity)
    }
}

/** Windows for the "Top" rail, ranked from AniList's daily trend points. */
enum class TrendWindow(val days: Long, val pages: Int) {
    Today(days = 1, pages = 1),
    Week(days = 7, pages = 3),
    Month(days = 30, pages = 5),
}

/** AniList's genre list (`GenreCollection`); it changes about once a decade, so it's kept here. */
val ANIME_GENRES = listOf(
    "Action", "Adventure", "Comedy", "Drama", "Ecchi", "Fantasy", "Horror", "Mahou Shoujo", "Mecha", "Music",
    "Mystery", "Psychological", "Romance", "Sci-Fi", "Slice of Life", "Sports", "Supernatural", "Thriller",
)
