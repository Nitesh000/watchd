package app.watchd.feature.watchlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.watchlist.WatchlistEntry
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.ShelfHeader
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.feature.quick.LocalQuickActions

private const val RAIL_LIMIT = 20

/**
 * The Profile tab's watchlist: everything planned across Trakt and AniList, newest first. When
 * empty it says how to add titles, so the row is always there to find.
 */
fun LazyListScope.watchlistRail(
    entries: List<WatchlistEntry>,
    posterWidth: Dp,
    onOpen: (WatchlistEntry) -> Unit,
    onSeeAll: () -> Unit,
) {
    item(key = "watchlist") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ShelfHeader(
                title = stringResource(R.string.watchlist_title),
                subtitle = pluralStringResource(R.plurals.profile_row_count, entries.size, entries.size),
                onSeeAll = onSeeAll,
            )
            if (entries.isEmpty()) {
                EmptyHint(onSeeAll)
            } else {
                val quick = LocalQuickActions.current
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(entries.take(RAIL_LIMIT), key = { it.key }) { entry ->
                        PosterCard(
                            title = entry.title,
                            posterUrl = entry.posterUrl,
                            onClick = { onOpen(entry) },
                            onLongClick = { quick(entry.quickTarget()) },
                            subtitle = listOfNotNull(stringResource(entry.kind.label), entry.year).joinToString(" · "),
                            modifier = Modifier.width(posterWidth),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHint(onOpen: () -> Unit) {
    Surface(
        onClick = onOpen,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenGutter),
    ) {
        Row(
            Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
                Icon(
                    Symbols.BookmarkAdd,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp).size(24.dp),
                )
            }
            Text(
                stringResource(R.string.watchlist_profile_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
