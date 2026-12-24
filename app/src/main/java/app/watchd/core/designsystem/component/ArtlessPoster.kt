package app.watchd.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import kotlin.math.abs

/**
 * Stand-in artwork for a title with no poster: a tonal gradient picked from the theme by the title
 * (so the same title always gets the same colour, and a grid of them isn't one flat block), a large
 * Expressive shape and the title's initial set big, like a typeset poster. The card still shows the
 * full title, so this stays decorative.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ArtlessPoster(title: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val seed = remember(title) { abs(title.hashCode()) }
    val (container, content) = when (seed % TONES) {
        0 -> colors.primaryContainer to colors.onPrimaryContainer
        1 -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
    val shape = SHAPES[seed % SHAPES.size].toShape()
    val initial = remember(title) { title.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?" }
    BoxWithConstraints(
        modifier
            .background(
                Brush.linearGradient(listOf(container, lerp(container, colors.surfaceContainerLowest, DEEPEN))),
            )
            .semantics { contentDescription = title },
    ) {
        val side = min(maxWidth, maxHeight)
        // A big soft shape bleeding off the top corner.
        Box(
            Modifier
                .size(side * SHAPE_SCALE)
                .align(Alignment.TopEnd)
                .offset(x = side * SHAPE_SCALE / 3, y = -side * SHAPE_SCALE / 4)
                .rotate((seed % FULL_TURN).toFloat())
                .clip(shape)
                .background(content.copy(alpha = SHAPE_ALPHA)),
        )
        Text(
            initial,
            color = content.copy(alpha = INITIAL_ALPHA),
            fontWeight = FontWeight.Black,
            fontSize = (side.value * INITIAL_SCALE).sp,
            lineHeight = (side.value * INITIAL_SCALE).sp,
            textAlign = TextAlign.Start,
            maxLines = 1,
            modifier = Modifier
                .align(if (maxHeight > maxWidth) Alignment.CenterStart else Alignment.Center)
                .fillMaxWidth()
                .padding(start = side * INSET, end = side * INSET, bottom = maxHeight * LIFT),
        )
        // A thin line under the initial, like a poster's rule.
        if (maxHeight > maxWidth) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = side * INSET, top = side * RULE_TOP)
                    .size(width = side * RULE_WIDTH, height = 3.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .background(content.copy(alpha = RULE_ALPHA)),
            )
        }
    }
}

private const val TONES = 3
private const val DEEPEN = 0.45f
private const val FULL_TURN = 360
private const val SHAPE_SCALE = 1.1f
private const val SHAPE_ALPHA = 0.12f
private const val INITIAL_SCALE = 0.62f
private const val INITIAL_ALPHA = 0.55f
private const val INSET = 0.14f
private const val LIFT = 0.18f
private const val RULE_TOP = 0.32f
private const val RULE_WIDTH = 0.28f
private const val RULE_ALPHA = 0.4f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val SHAPES = listOf(
    MaterialShapes.Cookie9Sided,
    MaterialShapes.Sunny,
    MaterialShapes.Clover4Leaf,
    MaterialShapes.Flower,
    MaterialShapes.SoftBurst,
    MaterialShapes.Pill,
)
