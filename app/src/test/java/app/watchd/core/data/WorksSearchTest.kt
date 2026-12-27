package app.watchd.core.data

import androidx.paging.PagingSource
import app.watchd.core.data.credits.WorksPage
import app.watchd.core.data.credits.WorksPagingSource
import app.watchd.core.data.credits.aniListSort
import app.watchd.core.data.credits.tmdbSort
import app.watchd.core.data.person.CreditTarget
import app.watchd.core.data.person.PersonCredit
import app.watchd.core.data.person.arranged
import app.watchd.core.model.MediaType
import app.watchd.core.model.WorksSort
import app.watchd.core.model.titleMatches
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WorksSearchTest {
    private fun credit(title: String, released: String?, score: String? = null) = PersonCredit(
        key = title,
        title = title,
        posterUrl = null,
        role = null,
        year = null,
        score = score,
        target = CreditTarget.Anime(1),
        released = released,
    )

    private val credits = listOf(
        credit("Black Clover Season 2", "2026", "88%"),
        credit("Fuuto PI", "2024-08-05", "75%"),
        credit("Pokémon Horizons", "2023-04-14"),
        credit("Announced", null, "60%"),
    )

    @Test fun `search ignores case, accents and word order`() {
        assertThat(titleMatches("Pokémon Horizons", "horizons POKEMON")).isTrue()
        assertThat(titleMatches("Fuuto PI", "clover")).isFalse()
        assertThat(titleMatches("Anything", "  ")).isTrue()
    }

    @Test fun `filmography sorts and searches`() {
        assertThat(credits.arranged("", WorksSort.Newest).map { it.title })
            .containsExactly("Announced", "Black Clover Season 2", "Fuuto PI", "Pokémon Horizons").inOrder()
        assertThat(credits.arranged("", WorksSort.Oldest).map { it.title })
            .containsExactly("Pokémon Horizons", "Fuuto PI", "Black Clover Season 2", "Announced").inOrder()
        assertThat(credits.arranged("", WorksSort.TopRated).map { it.title })
            .containsExactly("Black Clover Season 2", "Fuuto PI", "Announced", "Pokémon Horizons").inOrder()
        assertThat(credits.arranged("", WorksSort.Title).first().title).isEqualTo("Announced")
        assertThat(
            credits.arranged("clover", WorksSort.Newest).map {
                it.title
            },
        ).containsExactly("Black Clover Season 2")
    }

    @Test fun `server orders`() {
        assertThat(tmdbSort(MediaType.Movie, WorksSort.Oldest)).isEqualTo("primary_release_date.asc")
        assertThat(tmdbSort(MediaType.Tv, WorksSort.Newest)).isEqualTo("first_air_date.desc")
        assertThat(aniListSort(WorksSort.Popular)).isEqualTo("POPULARITY_DESC")
    }

    @Test fun `a search reads ahead a few pages and keeps only matches`() = runTest {
        val fetched = mutableListOf<Int>()
        val source = WorksPagingSource<String>({ it }, { "match" in it }) { page ->
            fetched += page
            WorksPage(List(20) { i -> if (page == 4 && i == 0) "match $page" else "title $page-$i" }, hasMore = true)
        }
        val result = source.load(PagingSource.LoadParams.Refresh(null, 20, false)) as PagingSource.LoadResult.Page
        assertThat(result.data).containsExactly("match 4")
        // Five pages a load, then it hands back what it found and carries on from page 6.
        assertThat(fetched).containsExactly(1, 2, 3, 4, 5).inOrder()
        assertThat(result.nextKey).isEqualTo(6)
    }

    @Test fun `without a search it is one page a load`() = runTest {
        val source = WorksPagingSource<String>({ it }) { page -> WorksPage(listOf("t$page"), hasMore = page < 2) }
        val first = source.load(PagingSource.LoadParams.Refresh(null, 20, false)) as PagingSource.LoadResult.Page
        assertThat(first.data).containsExactly("t1")
        assertThat(first.nextKey).isEqualTo(2)
    }
}
