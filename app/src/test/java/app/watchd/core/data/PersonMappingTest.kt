package app.watchd.core.data

import app.watchd.core.data.person.CreditGroup
import app.watchd.core.data.person.CreditTarget
import app.watchd.core.data.person.NewestFirst
import app.watchd.core.data.person.PersonCredit
import app.watchd.core.data.person.stripAniMarkdown
import app.watchd.core.data.person.toDetails
import app.watchd.core.model.MediaType
import app.watchd.core.network.anilist.GraphQlResponse
import app.watchd.core.network.anilist.StaffData
import app.watchd.core.network.tmdb.TmdbPersonDto
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.serialization.json.Json
import org.junit.Test

class PersonMappingTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Test fun `anilist staff maps voice roles, known for and staff work`() {
        val text = javaClass.getResource("/screenshots/staff.json")!!.readText()
        val staff = json.decodeFromString<GraphQlResponse<StaffData>>(text).data!!.staff!!
        val details = staff.toDetails(includeAdult = false)

        assertThat(details.name).isEqualTo("Kana Hanazawa")
        assertThat(details.nativeName).isEqualTo("花澤香菜")
        assertThat(details.occupation).isNotEmpty()
        val voice = details.credits.getValue(CreditGroup.VoiceRoles)
        assertThat(voice).isNotEmpty()
        assertThat(voice.all { it.target is CreditTarget.Anime }).isTrue()
        assertThat(voice.map { it.key }).containsNoDuplicates()
        assertThat(voice.first().characterImageUrl).isNotNull()
        // Known for: main roles only, one per anime.
        val known = details.credits[CreditGroup.KnownFor].orEmpty()
        assertThat(known.all { it.isMain }).isTrue()
        assertThat(known.map { it.target }).containsNoDuplicates()
        assertThat(details.bio.orEmpty()).doesNotContain("~!")
    }

    @Test fun `anilist voice roles and staff work are newest first, known for stays popular`() {
        val text = javaClass.getResource("/screenshots/staff.json")!!.readText()
        val details = json.decodeFromString<GraphQlResponse<StaffData>>(text).data!!.staff!!
            .toDetails(includeAdult = false)

        for (group in listOf(CreditGroup.VoiceRoles, CreditGroup.StaffWork)) {
            val dates = details.credits[group].orEmpty().map { it.released ?: "9999" }
            assertThat(dates).isInOrder(Comparator.reverseOrder<String>())
        }
        assertThat(details.credits[CreditGroup.KnownFor].orEmpty()).isNotEmpty()
    }

    @Test fun `credits sort newest first with undated announcements on top`() {
        fun credit(key: String, released: String?) =
            PersonCredit(key, key, null, null, null, null, CreditTarget.Anime(1), released = released)
        val sorted = listOf(
            credit("old", "2001-04-01"),
            credit("year only", "2024"),
            credit("announced", null),
            credit("autumn", "2024-10-05"),
            credit("month", "2024-10"),
        ).sortedWith(NewestFirst).map { it.key }

        assertThat(sorted).containsExactly("announced", "autumn", "month", "year only", "old").inOrder()
    }

    @Test fun `tmdb person splits movies, tv and crew and leaves self credits out of known for`() {
        val text = """
            {"id": 1, "name": "Ada", "biography": " Actor. ", "birthday": "1980-05-02",
             "place_of_birth": "Lisbon", "known_for_department": "Acting",
             "combined_credits": {
               "cast": [
                 {"id": 10, "media_type": "movie", "title": "Big", "character": "Lead", "release_date": "2020-01-01",
                  "vote_average": 7.5, "vote_count": 900, "popularity": 10},
                 {"id": 11, "media_type": "movie", "title": "Old", "character": "Kid", "release_date": "1995-01-01",
                  "vote_average": 6.0, "vote_count": 50, "popularity": 1},
                 {"id": 20, "media_type": "tv", "name": "Talk Show", "character": "Self", "first_air_date": "2010-01-01",
                  "vote_average": 5.0, "vote_count": 5000, "popularity": 50},
                 {"id": 21, "media_type": "tv", "name": "Drama", "character": "Doctor", "first_air_date": "2018-01-01",
                  "vote_average": 8.1, "vote_count": 300, "popularity": 5}
               ],
               "crew": [
                 {"id": 10, "media_type": "movie", "title": "Big", "job": "Producer", "release_date": "2020-01-01"},
                 {"id": 10, "media_type": "movie", "title": "Big", "job": "Writer", "release_date": "2020-01-01"}
               ]
             }}
        """.trimIndent()
        val details = json.decodeFromString<TmdbPersonDto>(text).toDetails(today = LocalDate.of(2026, 12, 17))

        assertThat(details.age).isEqualTo(46)
        assertThat(details.bio).isEqualTo("Actor.")
        assertThat(
            details.credits.getValue(CreditGroup.Movies).map {
                it.title
            },
        ).containsExactly("Big", "Old").inOrder()
        assertThat(
            details.credits.getValue(CreditGroup.Tv).map {
                it.title
            },
        ).containsExactly("Drama", "Talk Show").inOrder()
        assertThat(details.credits.getValue(CreditGroup.KnownFor).map { it.title }).doesNotContain("Talk Show")
        val crew = details.credits.getValue(CreditGroup.Crew).single()
        assertThat(crew.role).isEqualTo("Producer, Writer")
        assertThat(crew.target).isEqualTo(CreditTarget.Title(10, MediaType.Movie))
        assertThat(details.creditCount).isEqualTo(5)
    }

    @Test fun `anilist markdown is stripped`() {
        assertThat(stripAniMarkdown("__Height:__ 156 cm [site](https://x.y) ~!secret!~ end"))
            .isEqualTo("Height: 156 cm site  end")
        assertThat(stripAniMarkdown("[Profile](a) | [Website](b)\n\nShe sings.")).isEqualTo("She sings.")
    }
}
