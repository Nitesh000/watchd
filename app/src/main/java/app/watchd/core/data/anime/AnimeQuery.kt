package app.watchd.core.data.anime

import app.watchd.core.common.AnimeSeason
import app.watchd.core.common.Season

/** AniList `MediaSort` values offered in the browse filters. */
enum class AnimeSort(val aniList: String) {
    Trending("TRENDING_DESC"),
    Popularity("POPULARITY_DESC"),
    Score("SCORE_DESC"),
    Favourites("FAVOURITES_DESC"),
    Newest("START_DATE_DESC"),
    Title("TITLE_ROMAJI"),
}

enum class AnimeFormat(val aniList: String) {
    Tv("TV"),
    TvShort("TV_SHORT"),
    Movie("MOVIE"),
    Ova("OVA"),
    Ona("ONA"),
    Special("SPECIAL"),
    Music("MUSIC"),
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

/** Every filter the anime browse screen offers. Unset fields are left out of the request. */
data class AnimeQuery(
    val search: String = "",
    val sort: AnimeSort = AnimeSort.Popularity,
    val formats: Set<AnimeFormat> = emptySet(),
    val status: AnimeStatus? = null,
    val season: Season? = null,
    val year: Int? = null,
    val genres: Set<String> = emptySet(),
    val minScore: Int? = null,
    val country: AnimeCountry? = null,
    val includeAdult: Boolean = false,
) {
    /** How many filters are set, for the badge on the filter button. Sort and search don't count. */
    val activeCount: Int get() = listOf(
        formats.isNotEmpty(),
        status != null,
        season != null,
        year != null,
        minScore != null,
        country != null,
    ).count { it } + genres.size

    fun cleared(): AnimeQuery = AnimeQuery(search = search, sort = sort, includeAdult = includeAdult)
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
