package app.watchd.core.designsystem.component

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

/** Where a poster's title goes. */
enum class PosterTitle { Below, Overlay, Hidden }

/** How the browse and list screens lay out titles. */
enum class CatalogLayout { Grid, List }

/** The display settings every catalog screen reads (Settings → Display). */
@Immutable
data class DisplayPrefs(
    /** Grid columns on a phone; 0 picks a count from the screen width. */
    val gridColumns: Int = 0,
    val posterTitle: PosterTitle = PosterTitle.Below,
    val layout: CatalogLayout = CatalogLayout.Grid,
    val showRatings: Boolean = true,
    val progressStyle: ProgressStyle = ProgressStyle.Wavy,
    /** Anime and manga are on; off, every anime and manga entry point is hidden. */
    val anime: Boolean = true,
    /** Title pages show who made it: key crew, studios, companies and networks. */
    val credits: Boolean = true,
    val toggleWidth: ToggleWidth = ToggleWidth.Steady,
)

/**
 * How wide the selected option of an icon toggle is. Steady: as wide as the longest option, so the
 * row never shifts. Fit: only as wide as its own label, so the row grows and shrinks as you switch.
 */
enum class ToggleWidth { Steady, Fit }

val LocalDisplayPrefs = staticCompositionLocalOf { DisplayPrefs() }

private val AdaptivePosterWidth = 112.dp

/** Grid cells for poster grids, following [DisplayPrefs.gridColumns] and [DisplayPrefs.layout]. */
@Composable
fun catalogCells(): GridCells {
    val prefs = LocalDisplayPrefs.current
    return when {
        prefs.layout == CatalogLayout.List -> GridCells.Fixed(1)
        prefs.gridColumns > 0 -> GridCells.Fixed(prefs.gridColumns)
        else -> GridCells.Adaptive(AdaptivePosterWidth)
    }
}
