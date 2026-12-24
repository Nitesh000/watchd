package app.watchd.core.designsystem.component

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/**
 * One place to watch. [logoUrl] is a full-colour logo (TMDB); [glyphUrl] is a white glyph drawn on
 * [glyphColor] (AniList's site icons). Either way it renders as the same chip.
 */
data class WatchSource(
    val key: String,
    val name: String,
    val url: String,
    val logoUrl: String? = null,
    val glyphUrl: String? = null,
    val glyphColor: Color? = null,
)

/** A labelled row of [WatchSourceChip]s, the same on movie, show and anime pages. */
@Composable
fun WatchSourceRow(
    sources: List<WatchSource>,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        label?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(sources, key = { it.key }) { source -> WatchSourceChip(source, onClick = { onOpenUrl(source.url) }) }
        }
    }
}

/** A tonal pill: the service's logo in a rounded tile, then its name. */
@Composable
fun WatchSourceChip(source: WatchSource, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(start = 6.dp, end = 18.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val tile = Modifier.size(36.dp).clip(CircleShape)
            when {
                source.logoUrl != null -> AsyncImage(
                    model = source.logoUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = tile,
                )
                else -> Surface(
                    color = source.glyphColor ?: MaterialTheme.colorScheme.secondaryContainer,
                    shape = CircleShape,
                    modifier = tile,
                ) {
                    val ink = if (source.glyphColor !=
                        null
                    ) {
                        Color.White
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    if (source.glyphUrl != null) {
                        AsyncImage(
                            model = source.glyphUrl,
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(ink),
                            modifier = Modifier.padding(8.dp),
                        )
                    } else {
                        // No logo at all: the service's initial.
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                source.name.take(1).uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ink,
                            )
                        }
                    }
                }
            }
            Text(
                source.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Where a TMDB provider's logo should take you. TMDB (via JustWatch) gives no per-service links,
 * only its own page, so this opens the service's search for the title, which its app handles when
 * installed. Services without a known search page get a web search for the title on that service.
 */
fun providerSearchUrl(provider: String, title: String): String {
    val q = Uri.encode(title)
    val name = provider.lowercase()
    return when {
        "netflix" in name -> "https://www.netflix.com/search?q=$q"
        "prime video" in name || "amazon" in name -> "https://www.primevideo.com/search?phrase=$q"
        "disney" in name -> "https://www.disneyplus.com/search?q=$q"
        "apple tv" in name -> "https://tv.apple.com/search?term=$q"
        "google play" in name -> "https://play.google.com/store/search?q=$q&c=movies"
        "youtube" in name -> "https://www.youtube.com/results?search_query=$q"
        "crunchyroll" in name -> "https://www.crunchyroll.com/search?q=$q"
        else -> "https://www.google.com/search?q=" + Uri.encode("$title $provider")
    }
}
