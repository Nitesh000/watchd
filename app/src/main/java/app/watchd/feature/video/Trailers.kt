package app.watchd.feature.video

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.Video
import coil3.compose.AsyncImage

private val VIDEO_WIDTH = 240.dp
private const val VIDEO_ASPECT = 16f / 9f

/**
 * A row of trailer cards. Tapping one plays it in the app; [onOpenUrl] opens it in YouTube when
 * asked to or when the video can't be embedded.
 */
@Composable
fun TrailerRow(videos: List<Video>, onOpenUrl: (String) -> Unit, modifier: Modifier = Modifier) {
    var playingKey by rememberSaveable { mutableStateOf<String?>(null) }
    videos.firstOrNull { it.youtubeKey == playingKey }?.let { video ->
        TrailerPlayerDialog(
            video = video,
            onDismiss = { playingKey = null },
            onOpenInYouTube = {
                playingKey = null
                onOpenUrl(video.url)
            },
        )
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        items(videos, key = { it.youtubeKey }) { video ->
            Column(Modifier.width(VIDEO_WIDTH)) {
                Surface(onClick = { playingKey = video.youtubeKey }, shape = MaterialTheme.shapes.large) {
                    Box(contentAlignment = Alignment.Center) {
                        AsyncImage(
                            model = video.thumbnailUrl,
                            contentDescription = video.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(VIDEO_ASPECT),
                        )
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                            Icon(Symbols.PlayArrowFilled, contentDescription = null, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
                // Two lines always: every trailer card is the same height, so the content
                // below doesn't jump while you swipe.
                Text(
                    text = video.name,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}
