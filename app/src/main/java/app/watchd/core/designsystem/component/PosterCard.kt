package app.watchd.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols
import coil3.compose.AsyncImage

const val POSTER_ASPECT_RATIO = 2f / 3f
private const val SCRIM_ALPHA = 0.85f

/**
 * A poster with its title. Where the title goes follows [DisplayPrefs.posterTitle]. [imageModifier]
 * is applied to the image so callers can attach shared-element modifiers for the poster-to-title
 * page transition. [rating] is a short label ("8.4", "84%") shown when ratings are on.
 */
@Composable
fun PosterCard(
    title: String,
    posterUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    subtitle: String? = null,
    rating: String? = null,
    badge: (@Composable () -> Unit)? = null,
    fallbackBrush: Brush? = null,
    /** Long press: quick actions without opening the page. */
    onLongClick: (() -> Unit)? = null,
) {
    val prefs = LocalDisplayPrefs.current
    Column(modifier) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(POSTER_ASPECT_RATIO)
                .clip(MaterialTheme.shapes.large)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = onLongClick?.let { stringResource(R.string.quick_hint) },
                ),
        ) {
            Box {
                PosterImage(
                    title,
                    posterUrl,
                    imageModifier.fillMaxSize().clip(MaterialTheme.shapes.large),
                    fallbackBrush,
                )
                if (prefs.posterTitle == PosterTitle.Overlay) OverlayTitle(title, subtitle)
                // Rating and badge stack in the top corner, so neither covers the other on
                // narrow rail cards.
                val showRating = prefs.showRatings && rating != null
                if (showRating || badge != null) {
                    Column(
                        Modifier.align(Alignment.TopStart).padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (showRating) RatingPill(rating.orEmpty())
                        badge?.invoke()
                    }
                }
            }
        }
        if (prefs.posterTitle == PosterTitle.Below) {
            // One title line and one subtitle line, always: every card in a row or grid has the
            // same height, so long titles never push the content below them.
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
}

/**
 * A title as a list row: a small poster, the title on up to two lines, then [subtitle] and
 * [detail]. Used by grids when Settings → Display → Layout is List.
 */
@Composable
fun CatalogRow(
    title: String,
    posterUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    subtitle: String? = null,
    detail: String? = null,
    rating: String? = null,
    badge: (@Composable () -> Unit)? = null,
    fallbackBrush: Brush? = null,
    onLongClick: (() -> Unit)? = null,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f),
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClick?.let { stringResource(R.string.quick_hint) },
            ),
    ) {
        Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.width(72.dp).aspectRatio(POSTER_ASPECT_RATIO),
            ) {
                PosterImage(
                    title,
                    posterUrl,
                    imageModifier.fillMaxSize().clip(MaterialTheme.shapes.medium),
                    fallbackBrush,
                )
            }
            Column(
                Modifier.weight(1f).padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                subtitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                detail?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (LocalDisplayPrefs.current.showRatings && rating != null) RatingPill(rating)
                    badge?.invoke()
                }
            }
        }
    }
}

/** Grid or list item, following [DisplayPrefs.layout]. */
@Composable
fun CatalogItem(
    title: String,
    posterUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    imageModifier: Modifier = Modifier,
    subtitle: String? = null,
    detail: String? = null,
    rating: String? = null,
    badge: (@Composable () -> Unit)? = null,
    fallbackBrush: Brush? = null,
    onLongClick: (() -> Unit)? = null,
) {
    if (LocalDisplayPrefs.current.layout == CatalogLayout.List) {
        CatalogRow(
            title, posterUrl, onClick, modifier, imageModifier, subtitle, detail, rating, badge, fallbackBrush,
            onLongClick,
        )
    } else {
        PosterCard(
            title, posterUrl, onClick, modifier, imageModifier, subtitle, rating, badge, fallbackBrush, onLongClick,
        )
    }
}

@Composable
private fun PosterImage(
    title: String,
    posterUrl: String?,
    modifier: Modifier = Modifier,
    fallbackBrush: Brush? = null,
) {
    if (posterUrl == null && fallbackBrush != null) {
        Box(modifier.background(fallbackBrush))
    } else if (posterUrl != null) {
        AsyncImage(
            model = posterUrl,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        // No artwork: a gradient in the theme's colours. The card already shows the title.
        val colors = MaterialTheme.colorScheme
        Box(
            modifier.background(
                Brush.linearGradient(listOf(colors.primaryContainer, colors.tertiaryContainer)),
            ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Symbols.Movie,
                contentDescription = title,
                tint = colors.onPrimaryContainer.copy(alpha = NO_ART_ICON_ALPHA),
                modifier = Modifier.size(36.dp),
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.OverlayTitle(title: String, subtitle: String?) {
    Column(
        Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = SCRIM_ALPHA))))
            .padding(start = 10.dp, end = 10.dp, top = 28.dp, bottom = 10.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrEmpty()) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A small star-and-score pill. */
@Composable
fun RatingPill(rating: String, modifier: Modifier = Modifier) {
    Surface(
        color = Color.Black.copy(alpha = 0.62f),
        contentColor = Color.White,
        shape = MaterialTheme.shapes.small,
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                Symbols.StarFilled,
                contentDescription = null,
                tint = Color(0xFFFFC24B),
                modifier = Modifier.size(12.dp),
            )
            Text(rating, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun PosterSkeleton(modifier: Modifier = Modifier) {
    val prefs = LocalDisplayPrefs.current
    if (prefs.layout == CatalogLayout.List) {
        SkeletonBox(modifier.fillMaxWidth().height(124.dp), MaterialTheme.shapes.large)
        return
    }
    Column(modifier) {
        SkeletonBox(Modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT_RATIO), MaterialTheme.shapes.large)
        if (prefs.posterTitle == PosterTitle.Below) {
            SkeletonBox(Modifier.padding(top = 10.dp).fillMaxWidth(0.8f).height(14.dp), MaterialTheme.shapes.small)
            SkeletonBox(Modifier.padding(top = 6.dp).fillMaxWidth(0.5f).height(12.dp), MaterialTheme.shapes.small)
        }
    }
}

/** Poster-only skeleton for horizontal rails, which always show posters. */
@Composable
fun RailPosterSkeleton(modifier: Modifier = Modifier) {
    Column(modifier) {
        SkeletonBox(Modifier.fillMaxWidth().aspectRatio(POSTER_ASPECT_RATIO), MaterialTheme.shapes.large)
        if (LocalDisplayPrefs.current.posterTitle == PosterTitle.Below) {
            SkeletonBox(Modifier.padding(top = 10.dp).fillMaxWidth(0.8f).height(14.dp), MaterialTheme.shapes.small)
            SkeletonBox(Modifier.padding(top = 6.dp).fillMaxWidth(0.5f).height(12.dp), MaterialTheme.shapes.small)
        }
    }
}

private const val NO_ART_ICON_ALPHA = 0.5f
