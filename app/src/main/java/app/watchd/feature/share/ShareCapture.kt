package app.watchd.feature.share

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** Output sizes. Templates are designed on a 360 dp wide canvas and rendered at 3x for 1080 px images. */
enum class ShareFormat(val widthPx: Int, val heightPx: Int) {
    Story(1080, 1920),
    Square(1080, 1080),
}

private const val DESIGN_WIDTH_DP = 360f

/**
 * Lays [content] out at the full output size with a density where 360 dp spans the image, records it
 * into [layer] for capture, and shows it scaled down to fit the available space.
 */
@Composable
fun CapturableCard(
    format: ShareFormat,
    layer: GraphicsLayer,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val outer = LocalDensity.current
        val scale = minOf(
            constraints.maxWidth / format.widthPx.toFloat(),
            constraints.maxHeight / format.heightPx.toFloat(),
        )
        Box(
            Modifier.size(
                with(outer) {
                    (format.widthPx * scale).toDp()
                },
                with(outer) { (format.heightPx * scale).toDp() },
            )
                // Rounded on screen only: the saved image is captured from the inner layer.
                .clip(MaterialTheme.shapes.extraLarge),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .requiredSize(with(outer) { format.widthPx.toDp() }, with(outer) { format.heightPx.toDp() })
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
            ) {
                CompositionLocalProvider(
                    LocalDensity provides Density(format.widthPx / DESIGN_WIDTH_DP, fontScale = 1f),
                ) {
                    Box(
                        Modifier.fillMaxSize().drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        },
                    ) { content() }
                }
            }
        }
    }
}
