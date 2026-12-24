package app.watchd.core.data.anime

import app.watchd.core.network.anilist.AniFuzzyDate
import app.watchd.core.network.anilist.AniMediaDto
import org.junit.Assert.assertEquals
import org.junit.Test

class TagMergeTest {
    private fun media(id: Long, popularity: Int? = null, year: Int? = null, month: Int? = null) =
        AniMediaDto(id = id, popularity = popularity, startDate = year?.let { AniFuzzyDate(it, month, 1) })

    @Test
    fun popularityMergesHighestFirstWithNewerIdOnTies() {
        val list = listOf(media(1, 10), media(2, 50), media(3, 50), media(4, null))
        assertEquals(listOf(3L, 2L, 1L, 4L), list.sortedWith(mergeOrder(AnimeSort.Popularity)).map { it.id })
    }

    @Test
    fun oldestPutsUndatedLast() {
        val list =
            listOf(media(1, year = 2020, month = 5), media(2), media(3, year = 2020, month = 1), media(4, year = 1999))
        assertEquals(listOf(4L, 3L, 1L, 2L), list.sortedWith(mergeOrder(AnimeSort.Oldest)).map { it.id })
    }

    @Test
    fun newestPutsLatestFirst() {
        val list = listOf(media(1, year = 2020), media(2, year = 2024, month = 3), media(3, year = 2024, month = 10))
        assertEquals(listOf(3L, 2L, 1L), list.sortedWith(mergeOrder(AnimeSort.Newest)).map { it.id })
    }
}
