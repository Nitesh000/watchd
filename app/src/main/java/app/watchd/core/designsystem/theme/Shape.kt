package app.watchd.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Softer corners than the Material defaults, so nothing in the app reads as a sharp box: menus,
 * tooltips, text fields and thumbnails (extra small and small) get 8–12 dp instead of 4–8 dp, in step with
 * the Expressive cards and sheets around them.
 */
val WatchdShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
