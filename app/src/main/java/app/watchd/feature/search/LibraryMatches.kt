package app.watchd.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.database.LibraryEntity
import coil3.compose.AsyncImage

/** Titles from your own library that match, straight from the on-device index. */
@Composable
internal fun LibraryMatches(
    matches: List<LibraryEntity>,
    onOpen: (LibraryEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (matches.isEmpty()) return
    Column(modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.search_in_library),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(matches, key = { it.key }) { match ->
                Surface(onClick = {
                    onOpen(match)
                }, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(Modifier.width(84.dp).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            AsyncImage(
                                model = match.posterUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(
                                    width = 72.dp,
                                    height = 108.dp,
                                ).clip(MaterialTheme.shapes.small),
                            )
                        }
                        Text(
                            match.title,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 2,
                            minLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            stringResource(kindLabel(match.kind)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun kindLabel(kind: String): Int = when (kind) {
    "movie" -> R.string.search_kind_movie
    "tv" -> R.string.search_kind_show
    "manga" -> R.string.tab_manga
    else -> R.string.tab_anime
}
