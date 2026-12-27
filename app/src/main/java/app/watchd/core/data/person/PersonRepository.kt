package app.watchd.core.data.person

import app.watchd.core.data.anime.cleanDescription
import app.watchd.core.model.MediaType
import app.watchd.core.model.WorksSort
import app.watchd.core.model.searchKey
import app.watchd.core.model.titleMatches
import app.watchd.core.network.anilist.AniFuzzyDate
import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.AniListQueries
import app.watchd.core.network.anilist.AniMediaDto
import app.watchd.core.network.anilist.AniStaffCharacterEdge
import app.watchd.core.network.anilist.AniStaffDto
import app.watchd.core.network.anilist.GraphQlRequest
import app.watchd.core.network.tmdb.TmdbApi
import app.watchd.core.network.tmdb.TmdbPersonCredit
import app.watchd.core.network.tmdb.TmdbPersonDto
import java.io.IOException
import java.time.LocalDate
import java.time.Period
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class PersonSource { Tmdb, AniList }

/** Where tapping a credit goes. */
sealed interface CreditTarget {
    data class Title(val tmdbId: Long, val type: MediaType) : CreditTarget
    data class Anime(val aniListId: Long) : CreditTarget
}

/**
 * One title in a filmography. [role] is the character or job; for voice roles [characterImageUrl]
 * is the character's face, shown on the poster.
 */
data class PersonCredit(
    val key: String,
    val title: String,
    val posterUrl: String?,
    val role: String?,
    val year: Int?,
    val score: String?,
    val target: CreditTarget,
    val characterImageUrl: String? = null,
    val isMain: Boolean = false,
    /** Release date as far as it's known ("2027", "2027-10", "2027-10-04"), for sorting newest first. */
    val released: String? = null,
)

/**
 * Newest first. Announced titles without a date yet count as newest; a date known only to the year
 * sorts below dated ones of that year.
 */
internal val NewestFirst: Comparator<PersonCredit> = compareByDescending { it.released ?: UNDATED }

private const val UNDATED = "9999"

enum class CreditGroup { KnownFor, VoiceRoles, Movies, Tv, Crew, StaffWork }

data class PersonDetails(
    val name: String,
    val nativeName: String?,
    val imageUrl: String?,
    val occupation: String?,
    val bio: String?,
    val born: LocalDate?,
    val bornYear: Int?,
    val died: LocalDate?,
    val age: Int?,
    val from: String?,
    val activeSince: Int?,
    val favourites: Int?,
    val credits: Map<CreditGroup, List<PersonCredit>>,
    /** AniList staff only: whether you've hearted them. Null for TMDB people. */
    val favourite: Boolean? = null,
) {
    val creditCount: Int get() = credits.filterKeys { it != CreditGroup.KnownFor }.values.sumOf { it.size }
}

/** Cast and crew pages from TMDB, voice actor and staff pages from AniList. */
@Singleton
class PersonRepository @Inject constructor(
    private val tmdb: TmdbApi,
    private val aniList: AniListApi,
) {
    suspend fun person(source: PersonSource, id: Long, includeAdult: Boolean, today: LocalDate): PersonDetails =
        when (source) {
            PersonSource.Tmdb -> tmdb.person(id).toDetails(today)
            PersonSource.AniList -> {
                val response = aniList.staff(GraphQlRequest(AniListQueries.STAFF, buildJsonObject { put("id", id) }))
                response.errors.firstOrNull()?.let { throw IOException(it.message) }
                val staff = response.data?.staff ?: throw IOException("Staff $id not found")
                staff.toDetails(includeAdult)
            }
        }
}

private const val KNOWN_FOR = 12
private const val YEAR_LENGTH = 4

internal fun TmdbPersonDto.toDetails(today: LocalDate): PersonDetails {
    val born = birthday?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val died = deathday?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val cast = combinedCredits?.cast.orEmpty().filter { it.mediaType == "movie" || it.mediaType == "tv" }
    val crew = combinedCredits?.crew.orEmpty().filter { it.mediaType == "movie" || it.mediaType == "tv" }
    // Talk shows and award nights rack up hundreds of "Self" credits; keep them out of Known for.
    val knownFor = cast.filterNot { it.character.orEmpty().contains("Self", ignoreCase = true) }
        .distinctBy { it.mediaType to it.id }
        .sortedByDescending { it.voteCount * (1 + it.popularity / 100) }
        .take(KNOWN_FOR)
    return PersonDetails(
        name = name,
        nativeName = null,
        imageUrl = TmdbApi.poster(profilePath, size = "h632"),
        occupation = knownForDepartment,
        bio = biography?.trim()?.takeIf { it.isNotEmpty() },
        born = born,
        bornYear = born?.year,
        died = died,
        age = born?.let { Period.between(it, died ?: today).years },
        from = placeOfBirth,
        activeSince = null,
        favourites = null,
        credits = buildMap {
            put(CreditGroup.KnownFor, knownFor.map { it.toCredit(it.character) })
            put(
                CreditGroup.Movies,
                cast.filter { it.mediaType == "movie" }.distinctBy { it.id }
                    .map { it.toCredit(it.character) }.sortedWith(NewestFirst),
            )
            put(
                CreditGroup.Tv,
                cast.filter { it.mediaType == "tv" }.distinctBy { it.id }
                    .map { it.toCredit(it.character) }.sortedWith(NewestFirst),
            )
            put(
                CreditGroup.Crew,
                crew.groupBy { it.mediaType to it.id }.values.map { jobs ->
                    jobs.first().toCredit(jobs.mapNotNull { it.job }.distinct().joinToString(", "))
                }.sortedWith(NewestFirst),
            )
        }.filterValues { it.isNotEmpty() },
    )
}

private fun TmdbPersonCredit.date(): String? = (releaseDate ?: firstAirDate)?.takeIf { it.length >= YEAR_LENGTH }

private fun TmdbPersonCredit.toCredit(role: String?): PersonCredit {
    val type = if (mediaType == "tv") MediaType.Tv else MediaType.Movie
    return PersonCredit(
        key = "$mediaType-$id",
        title = title ?: name.orEmpty(),
        posterUrl = TmdbApi.poster(posterPath),
        role = role?.takeIf { it.isNotBlank() },
        year = date()?.take(YEAR_LENGTH)?.toIntOrNull(),
        score = voteAverage.takeIf { voteCount > 0 && it > 0 }?.let { "%.1f".format(java.util.Locale.ROOT, it) },
        target = CreditTarget.Title(id, type),
        released = date(),
    )
}

internal fun AniStaffDto.toDetails(includeAdult: Boolean): PersonDetails {
    fun AniMediaDto.allowed() = (includeAdult || !isAdult) && status != "CANCELLED"
    fun List<AniStaffCharacterEdge>.roles() = filter { it.node.allowed() && it.node.type != "MANGA" }.flatMap { edge ->
        edge.characters.filterNotNull().ifEmpty { listOf(null) }.map { character ->
            edge.node.toCredit(
                key = "voice-${edge.node.id}-${character?.id}",
                role = character?.name?.userPreferred,
                characterImageUrl = character?.image?.large,
                isMain = edge.characterRole == "MAIN",
            )
        }
    }.distinctBy { it.key }
    val voiceRoles = characterMedia?.edges.orEmpty().roles().sortedWith(NewestFirst)
    // Known for comes from their most popular roles; older responses only have the newest.
    val knownFor = (known?.edges?.roles() ?: voiceRoles).filter { it.isMain }.distinctBy { it.target }.take(KNOWN_FOR)
    val staffWork = staffMedia?.edges.orEmpty().filter { it.node.allowed() }
        .groupBy { it.node.id }.values.map { edges ->
            edges.first().node.toCredit(
                key = "staff-${edges.first().node.id}",
                role = edges.mapNotNull { it.staffRole }.distinct().joinToString(", "),
            )
        }.sortedWith(NewestFirst)
    return PersonDetails(
        name = name.userPreferred ?: name.full.orEmpty(),
        nativeName = name.native?.takeIf { it != name.userPreferred },
        imageUrl = image?.large,
        occupation = primaryOccupations.joinToString(", ").ifEmpty { null },
        bio = cleanDescription(description)?.let(::stripAniMarkdown),
        born = dateOfBirth?.toLocalDate(),
        bornYear = dateOfBirth?.year,
        died = dateOfDeath?.toLocalDate(),
        age = age,
        from = homeTown,
        activeSince = yearsActive.firstOrNull(),
        favourites = favourites,
        favourite = isFavourite,
        credits = buildMap {
            put(CreditGroup.KnownFor, knownFor)
            put(CreditGroup.VoiceRoles, voiceRoles)
            put(CreditGroup.StaffWork, staffWork)
        }.filterValues { it.isNotEmpty() },
    )
}

private fun AniMediaDto.toCredit(
    key: String,
    role: String?,
    characterImageUrl: String? = null,
    isMain: Boolean = false,
) = PersonCredit(
    key = key,
    title = title.display,
    posterUrl = coverImage?.extraLarge ?: coverImage?.large,
    role = role?.takeIf { it.isNotBlank() },
    year = seasonYear ?: startDate?.year,
    score = averageScore?.let { "$it%" },
    target = CreditTarget.Anime(id),
    characterImageUrl = characterImageUrl,
    isMain = isMain,
    released = startDate?.sortKey() ?: seasonYear?.toString(),
)

/** "2027", "2027-10" or "2027-10-04": sorts as text in date order. */
private fun AniFuzzyDate.sortKey(): String? {
    val y = year ?: return null
    return buildString {
        append(y)
        month?.let { append("-%02d".format(java.util.Locale.ROOT, it)) }
        if (month != null) day?.let { append("-%02d".format(java.util.Locale.ROOT, it)) }
    }
}

private fun AniFuzzyDate.toLocalDate(): LocalDate? {
    val y = year ?: return null
    val m = month ?: return null
    val d = day ?: return null
    return runCatching { LocalDate.of(y, m, d) }.getOrNull()
}

private val SPOILER = Regex("~!(.*?)!~", RegexOption.DOT_MATCHES_ALL)
private val LINK = Regex("""\[([^\]]+)]\([^)]*\)""")
private val EMPHASIS = Regex("""(__|\*\*)(.+?)\1""")

private val LINK_ROW_LEFTOVER = Regex("""[\s|,/·•-]*""")

/**
 * AniList staff bios use markdown: links, bold and `~! spoilers !~`. Keep the words, drop the marks,
 * and drop rows that are only links ("Website | Twitter | Instagram").
 */
internal fun stripAniMarkdown(text: String): String = text
    .replace(SPOILER, "")
    .lines()
    .filterNot { line -> LINK.containsMatchIn(line) && LINK.replace(line, "").matches(LINK_ROW_LEFTOVER) }
    .joinToString("\n")
    .replace(LINK, "$1")
    .replace(EMPHASIS, "$2")
    .trim()

/** The orders a filmography offers; it has no popularity of its own to sort by. */
val PersonSorts = listOf(WorksSort.Newest, WorksSort.Oldest, WorksSort.TopRated, WorksSort.Title)

/**
 * [this] credits matching [query], in [sort] order. Undated and unrated credits go last, except
 * announced ones when newest.
 */
fun List<PersonCredit>.arranged(query: String, sort: WorksSort): List<PersonCredit> {
    val matching = if (query.isBlank()) this else filter { titleMatches(it.title, query) }
    return when (sort) {
        WorksSort.Newest, WorksSort.Popular -> matching.sortedWith(NewestFirst)
        WorksSort.Oldest -> matching.sortedWith(compareBy(nullsLast()) { it.released })
        WorksSort.TopRated -> matching.sortedWith(compareByDescending(nullsFirst()) { it.scoreValue })
        WorksSort.Title -> matching.sortedBy { it.title.searchKey() }
    }
}

/** "7.5" (TMDB, out of 10) or "85%" (AniList), as a number out of 100. */
internal val PersonCredit.scoreValue: Double?
    get() = score?.let { s ->
        if (s.endsWith("%")) s.dropLast(1).toDoubleOrNull() else s.toDoubleOrNull()?.times(TEN)
    }

private const val TEN = 10
