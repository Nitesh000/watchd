package app.watchd.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.carousel.HorizontalCenteredHeroCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols
import coil3.compose.AsyncImage

/** Horizontal padding every discover screen uses for its content. */
val ScreenGutter = 20.dp
private val RailItemWidth = 128.dp
private val RankGutter = 36.dp
private val HeroHeight = 236.dp
private const val HERO_TEXT_FADE_START = 0.6f
private const val HERO_SCRIM_ALPHA = 0.88f
private const val GLASS_ALPHA = 0.72f

/**
 * The header on each main tab: a small coloured line, a big title and round glass buttons. It
 * scrolls with the content instead of being a fixed app bar.
 */
@Composable
fun EditorialHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = ScreenGutter, end = ScreenGutter - 4.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                eyebrow.uppercase(currentLocale()),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                title,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            actions()
        }
    }
}

/** A round, slightly see-through button for headers. [badge] shows a count when above zero. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int = 0,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = GLASS_ALPHA),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            BadgedBox(badge = { if (badge > 0) Badge { Text(badge.toString()) } }) {
                Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** A shelf title with an optional "See all" and an optional control on the right. */
@Composable
fun ShelfHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(start = ScreenGutter, end = ScreenGutter - 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke()
        if (onSeeAll != null) {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onSeeAll) {
                Text(stringResource(R.string.see_all))
                Icon(
                    Symbols.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.padding(start = 4.dp).size(16.dp),
                )
            }
        }
    }
}

/**
 * A shelf: header plus a horizontal rail. Shows skeletons while [loading] and hides itself when
 * loading finished with nothing to show.
 */
fun <T> LazyListScope.shelf(
    key: String,
    title: @Composable () -> String,
    items: List<T>,
    loading: Boolean,
    itemKey: (T) -> Any,
    subtitle: (@Composable () -> String?)? = null,
    onSeeAll: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    itemWidth: androidx.compose.ui.unit.Dp = RailItemWidth,
    itemContent: @Composable (index: Int, item: T, modifier: Modifier) -> Unit,
) {
    if (!loading && items.isEmpty()) return
    item(key = "$key-header", contentType = "shelf-header") {
        ShelfHeader(
            title = title(),
            subtitle = subtitle?.invoke(),
            onSeeAll = onSeeAll,
            trailing = trailing,
            modifier = Modifier.padding(top = 20.dp, bottom = 6.dp),
        )
    }
    item(key = "$key-rail", contentType = "shelf-rail") {
        LazyRow(
            contentPadding = PaddingValues(horizontal = ScreenGutter),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (loading && items.isEmpty()) {
                items(RAIL_SKELETONS) { RailPosterSkeleton(Modifier.width(itemWidth)) }
            } else {
                items(items.size, key = { itemKey(items[it]) }) { index ->
                    itemContent(index, items[index], Modifier.width(itemWidth))
                }
            }
        }
    }
}

private const val RAIL_SKELETONS = 5

/**
 * A poster with a big outlined rank number tucked behind its left edge, for Top 10 rails.
 */
@Composable
fun RankedItem(rank: Int, modifier: Modifier = Modifier, content: @Composable (Modifier) -> Unit) {
    val outline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    Box(modifier.width(RailItemWidth + RankGutter)) {
        // The number sits on the poster's bottom edge, behind it, so it never runs into the
        // title and subtitle under the poster.
        Box(Modifier.width(RailItemWidth).height(RailItemWidth / POSTER_ASPECT_RATIO)) {
            Text(
                text = rank.toString(),
                style = TextStyle(
                    fontSize = 96.sp,
                    lineHeight = 96.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-6).sp,
                    drawStyle = Stroke(width = 5f),
                    color = outline,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Bottom, LineHeightStyle.Trim.Both),
                ),
                modifier = Modifier.align(Alignment.BottomStart).offset(x = (-4).dp, y = 16.dp),
                maxLines = 1,
            )
        }
        Box(Modifier.align(Alignment.TopEnd).width(RailItemWidth)) { content(Modifier) }
    }
}

@Immutable
data class HeroItem(
    val key: Any,
    val title: String,
    val imageUrl: String?,
    val caption: String?,
    val rating: String?,
    val onClick: () -> Unit,
    /** [headerKey] of the page it opens, so the banner grows into that page's header. */
    val sharedKey: String? = null,
)

/** The big swipeable banner at the top of the discover tabs (Material 3 hero carousel). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeroCarousel(items: List<HeroItem>, loading: Boolean, modifier: Modifier = Modifier) {
    if (loading && items.isEmpty()) {
        SkeletonBox(
            modifier.padding(horizontal = ScreenGutter).fillMaxWidth().height(HeroHeight),
            MaterialTheme.shapes.extraLarge,
        )
        return
    }
    if (items.isEmpty()) return
    val state = rememberCarouselState { items.size }
    HorizontalCenteredHeroCarousel(
        state = state,
        itemSpacing = 10.dp,
        contentPadding = PaddingValues(horizontal = ScreenGutter - 4.dp),
        modifier = modifier.fillMaxWidth().height(HeroHeight),
    ) { index ->
        val item = items[index]
        val drawInfo = carouselItemDrawInfo
        val shared = item.sharedKey?.let { sharedPoster(it, origin = "hero", bounds = true) }
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxSize()
                .maskClip(MaterialTheme.shapes.extraLarge)
                .then(shared?.modifier ?: Modifier)
                // Opens on the first tap even while the carousel is still easing into place.
                .tapThroughScroll(remember { MutableInteractionSource() }) {
                    shared?.click?.invoke(item.onClick) ?: item.onClick()
                },
        ) {
            Box {
                AsyncImage(
                    model = item.imageUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        // Items are laid out full size and masked: keep the text at the visible
                        // left edge and fade it out as the item shrinks to a sliver.
                        .graphicsLayer {
                            translationX = drawInfo.maskRect.left
                            val range = (drawInfo.maxSize - drawInfo.minSize).coerceAtLeast(1f)
                            val open = (drawInfo.size - drawInfo.minSize) / range
                            alpha = ((open - HERO_TEXT_FADE_START) / (1f - HERO_TEXT_FADE_START)).coerceIn(0f, 1f)
                        }
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = HERO_SCRIM_ALPHA)),
                            ),
                        )
                        .padding(start = 18.dp, end = 18.dp, top = 48.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape) {
                            Text(
                                "#${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                        item.rating?.let { RatingPill(it) }
                    }
                    Text(
                        item.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    item.caption?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
