package app.watchd.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val METER_ALPHA = 0.32f
private const val PERCENT = 100f

/** An emoji for well-known genre names (TMDB and AniList, English), or null. */
fun genreEmoji(name: String): String? = GENRE_EMOJI[name.lowercase()]

private val GENRE_EMOJI = mapOf(
    "action" to "💥", "adventure" to "🧭", "action & adventure" to "💥", "animation" to "🎨",
    "comedy" to "😂", "crime" to "🕵️", "documentary" to "🎥", "drama" to "🎭", "family" to "🏡",
    "fantasy" to "🧙", "history" to "📜", "horror" to "👻", "music" to "🎵", "mystery" to "🔍",
    "romance" to "💘", "science fiction" to "🚀", "sci-fi" to "🚀", "sci-fi & fantasy" to "🚀",
    "thriller" to "🔪", "war" to "⚔️", "war & politics" to "⚔️", "western" to "🤠", "kids" to "🧸",
    "reality" to "📺", "soap" to "🫧", "talk" to "🎙️", "news" to "📰", "tv movie" to "📼",
    "sports" to "⚽", "slice of life" to "☕", "supernatural" to "✨", "mecha" to "🤖",
    "psychological" to "🧠", "mahou shoujo" to "🪄", "ecchi" to "🌶️",
)

/** A bright gradient genre pill with an emoji. [onClick] makes it open that genre. */
@Composable
fun GenrePill(name: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val (start, end) = tileColors(name)
    val content: @Composable () -> Unit = {
        Row(
            Modifier
                .background(Brush.horizontalGradient(listOf(start, end)))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            genreEmoji(name)?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
            Text(name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, shape = CircleShape, color = Color.Transparent, modifier = modifier) { content() }
    } else {
        Surface(shape = CircleShape, color = Color.Transparent, modifier = modifier) { content() }
    }
}

/** Genre pills, wrapped onto lines. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenrePills(genres: List<String>, modifier: Modifier = Modifier, onClick: ((String) -> Unit)? = null) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        genres.forEach { genre -> GenrePill(genre, onClick = onClick?.let { { it(genre) } }) }
    }
}

/**
 * A tag as a little meter: the pill fills up to [rank] percent in the tag's colours, so the
 * most relevant tags read at a glance. Spoiler tags get a red outline and an eye-off icon.
 */
@Composable
fun TagMeter(name: String, rank: Int, spoiler: Boolean, modifier: Modifier = Modifier) {
    val (start, end) = tileColors(name)
    val border = if (spoiler) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, border.copy(alpha = 0.7f)),
        modifier = modifier.height(IntrinsicSize.Min),
    ) {
        Box(Modifier.width(IntrinsicSize.Max)) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(rank.coerceIn(0, 100) / PERCENT)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(start.copy(alpha = METER_ALPHA), end.copy(alpha = METER_ALPHA)),
                        ),
                    ),
            )
            Row(
                Modifier.padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (spoiler) {
                    Icon(
                        Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Surface(shape = CircleShape, color = start.copy(alpha = 0.9f), contentColor = Color.White) {
                    Text(
                        "$rank%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}
