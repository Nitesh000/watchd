package app.watchd.core.network.tmdb

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class TmdbPage<T>(
    val page: Int = 1,
    val results: List<T> = emptyList(),
    @SerialName("total_pages") val totalPages: Int = 1,
    @SerialName("total_results") val totalResults: Int = 0,
)

@Serializable
data class TmdbMediaDto(
    val id: Long,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("genre_ids") val genreIds: List<Int> = emptyList(),
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("origin_country") val originCountry: List<String> = emptyList(),
    val adult: Boolean = false,
) {
    val displayTitle: String get() = title ?: name.orEmpty()
    val year: String? get() = (releaseDate ?: firstAirDate)?.take(4)?.takeIf { it.length == 4 }
}

@Serializable
data class TmdbGenres(val genres: List<TmdbGenre> = emptyList())

@Serializable
data class TmdbGenre(val id: Int, val name: String)

@Serializable
data class TmdbDetailsDto(
    val id: Long,
    val title: String? = null,
    val name: String? = null,
    val tagline: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    val runtime: Int? = null,
    @SerialName("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerialName("number_of_episodes") val numberOfEpisodes: Int? = null,
    val status: String? = null,
    val genres: List<TmdbGenre> = emptyList(),
    val seasons: List<TmdbSeasonSummary> = emptyList(),
    @SerialName("belongs_to_collection") val collection: TmdbCollectionRef? = null,
    @SerialName("external_ids") val externalIds: JsonObject? = null,
    val videos: TmdbVideos? = null,
    val credits: TmdbCredits? = null,
    @SerialName("watch/providers") val watchProviders: TmdbWatchProviders? = null,
    val similar: TmdbPage<TmdbMediaDto>? = null,
    val recommendations: TmdbPage<TmdbMediaDto>? = null,
    val keywords: TmdbKeywords? = null,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("production_companies") val productionCompanies: List<TmdbCompany> = emptyList(),
    val networks: List<TmdbCompany> = emptyList(),
    @SerialName("created_by") val createdBy: List<TmdbCreator> = emptyList(),
) {
    val displayTitle: String get() = title ?: name.orEmpty()
}

@Serializable
data class TmdbSeasonSummary(
    val id: Long,
    @SerialName("season_number") val seasonNumber: Int,
    val name: String? = null,
    @SerialName("episode_count") val episodeCount: Int = 0,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("air_date") val airDate: String? = null,
)

@Serializable
data class TmdbCollectionRef(val id: Long, val name: String, @SerialName("poster_path") val posterPath: String? = null)

/** Movies return `keywords`, TV returns `results`. */
@Serializable
data class TmdbKeywords(val keywords: List<TmdbGenre> = emptyList(), val results: List<TmdbGenre> = emptyList()) {
    val all: List<TmdbGenre> get() = keywords + results
}

@Serializable
data class TmdbVideos(val results: List<TmdbVideo> = emptyList())

@Serializable
data class TmdbVideo(
    val key: String,
    val site: String,
    val type: String,
    val name: String = "",
    val official: Boolean = false,
) {
    val youtubeUrl: String? get() = if (site == "YouTube") "https://www.youtube.com/watch?v=$key" else null
}

@Serializable
data class TmdbCredits(val cast: List<TmdbCast> = emptyList(), val crew: List<TmdbCrew> = emptyList())

@Serializable
data class TmdbCast(
    val id: Long,
    val name: String,
    val character: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
)

@Serializable
data class TmdbCrew(
    val id: Long,
    val name: String,
    val job: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
)

/** A production company or TV network. */
@Serializable
data class TmdbCompany(val id: Long, val name: String, @SerialName("logo_path") val logoPath: String? = null)

/** A company's or network's own page. Networks have no description or parent. */
@Serializable
data class TmdbCompanyDetails(
    val id: Long,
    val name: String,
    val description: String? = null,
    val headquarters: String? = null,
    val homepage: String? = null,
    @SerialName("logo_path") val logoPath: String? = null,
    @SerialName("origin_country") val originCountry: String? = null,
    @SerialName("parent_company") val parentCompany: TmdbCompany? = null,
)

@Serializable
data class TmdbCompanySearch(val results: List<TmdbCompany> = emptyList())

@Serializable
data class TmdbCreator(val id: Long, val name: String, @SerialName("profile_path") val profilePath: String? = null)

/** Provider data is sourced from JustWatch; the UI must credit JustWatch wherever it is shown. */
@Serializable
data class TmdbWatchProviders(val results: Map<String, TmdbCountryProviders> = emptyMap())

@Serializable
data class TmdbCountryProviders(
    val link: String? = null,
    val flatrate: List<TmdbProvider> = emptyList(),
    val rent: List<TmdbProvider> = emptyList(),
    val buy: List<TmdbProvider> = emptyList(),
    val free: List<TmdbProvider> = emptyList(),
    val ads: List<TmdbProvider> = emptyList(),
)

@Serializable
data class TmdbProvider(
    @SerialName("provider_id") val id: Int,
    @SerialName("provider_name") val name: String,
    @SerialName("logo_path") val logoPath: String? = null,
    @SerialName("display_priority") val priority: Int = Int.MAX_VALUE,
)

@Serializable
data class TmdbProviderList(val results: List<TmdbProvider> = emptyList())

@Serializable
data class TmdbKeyword(val id: Int, val name: String)

@Serializable
data class TmdbSeasonDto(
    val id: Long,
    @SerialName("season_number") val seasonNumber: Int,
    val name: String? = null,
    val overview: String? = null,
    val episodes: List<TmdbEpisodeDto> = emptyList(),
)

@Serializable
data class TmdbEpisodeDto(
    val id: Long,
    @SerialName("episode_number") val episodeNumber: Int,
    @SerialName("season_number") val seasonNumber: Int,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("still_path") val stillPath: String? = null,
    @SerialName("air_date") val airDate: String? = null,
    val runtime: Int? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
)

@Serializable
data class TmdbPersonDto(
    val id: Long,
    val name: String,
    val biography: String? = null,
    val birthday: String? = null,
    val deathday: String? = null,
    @SerialName("place_of_birth") val placeOfBirth: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    @SerialName("known_for_department") val knownForDepartment: String? = null,
    @SerialName("combined_credits") val combinedCredits: TmdbCombinedCredits? = null,
)

@Serializable
data class TmdbCombinedCredits(
    val cast: List<TmdbPersonCredit> = emptyList(),
    val crew: List<TmdbPersonCredit> = emptyList(),
)

/** One credit of a person: a movie or a show, as cast (with [character]) or crew (with [job]). */
@Serializable
data class TmdbPersonCredit(
    val id: Long,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    val character: String? = null,
    val job: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0,
    val popularity: Double = 0.0,
    @SerialName("episode_count") val episodeCount: Int? = null,
)
