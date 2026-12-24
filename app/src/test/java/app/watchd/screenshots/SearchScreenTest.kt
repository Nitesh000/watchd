package app.watchd.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import app.watchd.core.database.LibraryEntity
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.MediaItem
import app.watchd.core.model.MediaType
import app.watchd.feature.search.SearchFilters
import app.watchd.feature.search.SearchResults
import app.watchd.feature.search.SearchSuccess
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The search results, laid out like the user's "wed" search: one short library row above the
 * results; type and sort sit behind the filter button in the search field.
 * Run with: ./gradlew recordRoborazziDebug -Pscreenshots
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(
    sdk = [36],
    qualifiers = "w411dp-h914dp-xxhdpi",
    application = android.app.Application::class,
)
class SearchScreenTest {
    @get:Rule val compose = createComposeRule()

    private val titles = listOf(
        "WED" to MediaType.Movie,
        "Jab We Wed" to MediaType.Tv,
        "Wed Wabbit" to MediaType.Movie,
        "Wednesday Morning 3 am" to MediaType.Movie,
        "I Me Wed" to MediaType.Movie,
        "Wed or Wait" to MediaType.Movie,
        "Early to Wed" to MediaType.Movie,
        "Wedding Season" to MediaType.Movie,
        "Wedding Crashers" to MediaType.Movie,
    )

    private val results = SearchResults.Success(
        query = "wed",
        items = titles.mapIndexed { i, (title, type) ->
            MediaItem(
                tmdbId = i.toLong(),
                type = type,
                title = title,
                // One result without artwork, as AniList and TMDB sometimes return.
                posterUrl = if (i == 3) null else "https://image.tmdb.org/t/p/w342/search-$i.jpg",
                backdropUrl = null,
                year = (2000 + i).toString(),
                rating = 6.0 + i % 4,
            )
        },
    )

    private val library = listOf(
        match("tv-1", "tv", "Wednesday", "https://image.tmdb.org/t/p/w342/wednesday.jpg"),
        match("anime-2", "anime", "Tales of Wedding Rings", "https://s4.anilist.co/x.jpg"),
    )

    @Test
    fun searchResults() {
        compose.setContent {
            AppFrame {
                Column {
                    OutlinedTextField(
                        value = "wed",
                        onValueChange = {},
                        singleLine = true,
                        leadingIcon = { Icon(Symbols.ArrowBack, contentDescription = null) },
                        trailingIcon = {
                            Row(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                                Icon(Symbols.Close, contentDescription = null)
                                Icon(Symbols.Tune, contentDescription = null)
                            }
                        },
                        placeholder = { Text("") },
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    )
                    SearchSuccess(
                        results = results,
                        filters = SearchFilters(),
                        showManga = true,
                        library = library,
                        onOpenMatch = {},
                        onOpenTitle = {},
                        onOpenAnime = { _, _, _ -> },
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/search_results.png")
    }
}

private fun match(key: String, kind: String, title: String, poster: String) =
    LibraryEntity(key, kind, title, 2024, poster, key.hashCode().toLong(), "history", 0, 0)
