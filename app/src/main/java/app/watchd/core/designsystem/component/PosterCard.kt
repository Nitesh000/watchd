package app.watchd.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

const val POSTER_ASPECT_RATIO = 2f / 3f

/**
 * A poster with its title underneath. [imageModifier] is applied to the image so callers can attach
 * shared-element modifiers for the poster-to-title-page transition.
 */
@Composable
fun PosterCard(
    title: String,
    posterUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    subtitle: String? = null,
    badge: (@Composable () -> Unit)? = null,
) {
    Column(modifier) {
        Surface(
            onClick = onClick,
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT_RATIO),
        ) {
            Box {
                if (posterUrl != null) {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = imageModifier.fillMaxSize().clip(MaterialTheme.shapes.large),
                    )
                } else {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.align(Alignment.Center).padding(12.dp),
                    )
                }
                if (badge != null) {
                    Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) { badge() }
                }
            }
        }
        // One title line and one subtitle line, always: every card in a row or grid has the same
        // height, so long titles never push the content below them.
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            minLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
        )
        Text(
            text = subtitle.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            minLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
fun PosterSkeleton(modifier: Modifier = Modifier) {
    Column(modifier) {
        SkeletonBox(Modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT_RATIO), MaterialTheme.shapes.large)
        SkeletonBox(Modifier.padding(top = 10.dp).fillMaxWidth(0.8f).height(14.dp), MaterialTheme.shapes.small)
        SkeletonBox(Modifier.padding(top = 6.dp).fillMaxWidth(0.5f).height(12.dp), MaterialTheme.shapes.small)
    }
}
