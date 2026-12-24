package app.watchd.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.database.LibraryEntity
import coil3.compose.AsyncImage

/** Titles from your own library that match, straight from the on-device index: one compact row. */
@Composable
internal fun LibraryMatches(
    matches: List<LibraryEntity>,
    onOpen: (LibraryEntity) -> Unit,
    modifier: Modifier = Modifier,
    edgePadding: Dp = 16.dp,
) {
    if (matches.isEmpty()) return
    Column(modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.search_in_library),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = edgePadding + 4.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = edgePadding),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(matches, key = { it.key }) { match -> LibraryMatch(match, onOpen) }
        }
    }
}

@Composable
private fun LibraryMatch(match: LibraryEntity, onOpen: (LibraryEntity) -> Unit) {
    Surface(
        onClick = { onOpen(match) },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            Modifier.width(MATCH_WIDTH).padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = match.posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 36.dp, height = 54.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    match.title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    // Two lines always, so the row keeps one height while you swipe.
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

private val MATCH_WIDTH = 196.dp

private fun kindLabel(kind: String): Int = when (kind) {
    "movie" -> R.string.search_kind_movie
    "tv" -> R.string.search_kind_show
    "manga" -> R.string.tab_manga
    else -> R.string.tab_anime
}
