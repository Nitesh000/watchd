package app.watchd.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols

private const val METER_ALPHA = 0.32f
private const val PERCENT = 100f

/** A themed icon for a genre name (TMDB and AniList, English). Unknown genres get a tag icon, so every pill has one. */
fun genreIcon(name: String): ImageVector = GENRE_ICONS[name.lowercase()]?.invoke() ?: TagSymbols.Sell

private val GENRE_ICONS: Map<String, () -> ImageVector> = mapOf(
    "action" to { TagSymbols.Bolt },
    "adventure" to { TagSymbols.Explore },
    "action & adventure" to { TagSymbols.Explore },
    "animation" to { TagSymbols.Animation },
    "comedy" to { TagSymbols.SentimentVerySatisfied },
    "crime" to { TagSymbols.LocalPolice },
    "documentary" to { TagSymbols.Videocam },
    "drama" to { TagSymbols.TheaterComedy },
    "family" to { TagSymbols.FamilyRestroom },
    "fantasy" to { TagSymbols.AutoFixHigh },
    "history" to { TagSymbols.HistoryEdu },
    "horror" to { TagSymbols.Skull },
    "music" to { TagSymbols.MusicNote },
    "mystery" to { TagSymbols.Mystery },
    "romance" to { TagSymbols.Favorite },
    "science fiction" to { TagSymbols.RocketLaunch },
    "sci-fi" to { TagSymbols.RocketLaunch },
    "sci-fi & fantasy" to { TagSymbols.RocketLaunch },
    "thriller" to { TagSymbols.CrisisAlert },
    "war" to { TagSymbols.Swords },
    "war & politics" to { TagSymbols.Swords },
    "western" to { TagSymbols.Landscape },
    "kids" to { TagSymbols.Toys },
    "reality" to { TagSymbols.LiveTv },
    "soap" to { TagSymbols.BubbleChart },
    "talk" to { Symbols.Mic },
    "news" to { TagSymbols.Newspaper },
    "tv movie" to { Symbols.Movie },
    "sports" to { TagSymbols.SportsSoccer },
    "slice of life" to { TagSymbols.LocalCafe },
    "supernatural" to { Symbols.AutoAwesome },
    "mecha" to { TagSymbols.SmartToy },
    "psychological" to { TagSymbols.Psychology },
    "mahou shoujo" to { TagSymbols.MagicButton },
    "ecchi" to { TagSymbols.LocalFireDepartment },
)

/**
 * A themed icon for an AniList tag: a few well-known names first, then the tag's category
 * (most specific first), then a plain tag icon.
 */
fun tagIcon(name: String, category: String?): ImageVector {
    TAG_NAME_ICONS[name.lowercase()]?.let { return it() }
    val cat = category.orEmpty()
    return TAG_CATEGORY_ICONS.firstOrNull { (prefix, _) -> cat.startsWith(prefix, ignoreCase = true) }?.second?.invoke()
        ?: genreIcon(name)
}

private val TAG_NAME_ICONS: Map<String, () -> ImageVector> = mapOf(
    "isekai" to { TagSymbols.DoorOpen },
    "school" to { TagSymbols.School },
    "school club" to { TagSymbols.School },
    "magic" to { TagSymbols.AutoFixHigh },
    "time skip" to { TagSymbols.Schedule },
    "time manipulation" to { TagSymbols.Schedule },
    "time travel" to { TagSymbols.Schedule },
    "space" to { TagSymbols.RocketLaunch },
    "video games" to { TagSymbols.SportsEsports },
    "detective" to { TagSymbols.Mystery },
    "found family" to { TagSymbols.FamilyRestroom },
)

/** Longest prefixes first, so "Theme-Sci-Fi-Mecha" wins over "Theme-Sci-Fi". */
private val TAG_CATEGORY_ICONS: List<Pair<String, () -> ImageVector>> = listOf(
    "Theme-Sci-Fi-Mecha" to { TagSymbols.SmartToy },
    "Theme-Arts-Music" to { TagSymbols.MusicNote },
    "Theme-Game-Card" to { TagSymbols.PlayingCards },
    "Theme-Game-Sport" to { TagSymbols.SportsSoccer },
    "Theme-Other-Organisations" to { TagSymbols.CorporateFare },
    "Theme-Other-Vehicle" to { TagSymbols.DirectionsCar },
    "Theme-Action" to { TagSymbols.Bolt },
    "Theme-Arts" to { Symbols.Palette },
    "Theme-Comedy" to { TagSymbols.SentimentVerySatisfied },
    "Theme-Drama" to { TagSymbols.TheaterComedy },
    "Theme-Fantasy" to { TagSymbols.AutoFixHigh },
    "Theme-Game" to { TagSymbols.SportsEsports },
    "Theme-Romance" to { TagSymbols.Favorite },
    "Theme-Sci-Fi" to { TagSymbols.RocketLaunch },
    "Theme-Slice of Life" to { TagSymbols.LocalCafe },
    "Theme-Other" to { TagSymbols.Category },
    "Cast-Main Cast" to { TagSymbols.Groups },
    "Cast-Traits" to { TagSymbols.Face },
    "Demographic" to { TagSymbols.Diversity3 },
    "Setting-Scene" to { TagSymbols.LocationOn },
    "Setting-Time" to { TagSymbols.Schedule },
    "Setting-Universe" to { TagSymbols.Public },
    "Setting" to { TagSymbols.Landscape },
    "Technical" to { TagSymbols.SettingsSuggest },
    "Sexual Content" to { TagSymbols.LocalFireDepartment },
)

/** A bright gradient genre pill with a themed icon. [onClick] makes it open that genre. */
@Composable
fun GenrePill(name: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val (start, end) = tileColors(name)
    val content: @Composable () -> Unit = {
        Row(
            Modifier
                .background(Brush.horizontalGradient(listOf(start, end)))
                .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(genreIcon(name), contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
    // Not Surface(onClick), which pads the pill to a 48dp touch target.
    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        modifier = modifier.clip(CircleShape).clickable(enabled = onClick != null, onClick = onClick ?: {}),
    ) { content() }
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
 * most relevant tags read at a glance. Each tag gets a themed icon; spoiler tags get a red
 * outline and an eye-off icon instead.
 */
@Composable
fun TagMeter(
    name: String,
    rank: Int,
    spoiler: Boolean,
    modifier: Modifier = Modifier,
    category: String? = null,
    /** Tapping the tag: titles with it. */
    onClick: (() -> Unit)? = null,
) {
    val (start, end) = tileColors(name)
    val border = if (spoiler) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
    // Not Surface(onClick): that pads the tag to a 48dp touch target and doubles its height.
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, border.copy(alpha = 0.7f)),
        modifier = modifier
            .height(IntrinsicSize.Min)
            .clip(CircleShape)
            .clickable(enabled = onClick != null, onClick = onClick ?: {}),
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
                Icon(
                    if (spoiler) Symbols.VisibilityOff else tagIcon(name, category),
                    contentDescription = null,
                    tint = if (spoiler) MaterialTheme.colorScheme.error else start,
                    modifier = Modifier.size(16.dp),
                )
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
