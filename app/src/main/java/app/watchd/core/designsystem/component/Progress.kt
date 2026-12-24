package app.watchd.core.designsystem.component

import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The progress line style, picked in Settings > Appearance. All four are Material 3 Expressive. */
enum class ProgressStyle { Wavy, ThickWavy, Flat, ThickFlat }

private val ThinStroke = 4.dp
private val ThickStroke = 8.dp

/** Wave height for the thick wavy style, scaled with its stroke so it stays a clear squiggle. */
private const val THICK_WAVELENGTH_FACTOR = 1.5f

/**
 * A progress line in the user's chosen [ProgressStyle], in the theme's colours unless told
 * otherwise. [progress] null means indeterminate. Use this for every progress line in the app.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WatchdProgress(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    style: ProgressStyle = LocalDisplayPrefs.current.progressStyle,
) {
    val thick = style == ProgressStyle.ThickWavy || style == ProgressStyle.ThickFlat
    val width: Dp = if (thick) ThickStroke else ThinStroke
    when (style) {
        ProgressStyle.Wavy, ProgressStyle.ThickWavy -> {
            val stroke = Stroke(width = with(LocalDensity.current) { width.toPx() }, cap = StrokeCap.Round)
            val wavelength = if (thick) {
                WavyProgressIndicatorDefaults.LinearDeterminateWavelength * THICK_WAVELENGTH_FACTOR
            } else {
                WavyProgressIndicatorDefaults.LinearDeterminateWavelength
            }
            if (progress != null) {
                LinearWavyProgressIndicator(
                    progress = progress,
                    modifier = modifier.height(width * 3),
                    color = color,
                    trackColor = trackColor,
                    stroke = stroke,
                    trackStroke = stroke,
                    wavelength = wavelength,
                )
            } else {
                LinearWavyProgressIndicator(
                    modifier = modifier.height(width * 3),
                    color = color,
                    trackColor = trackColor,
                    stroke = stroke,
                    trackStroke = stroke,
                )
            }
        }
        ProgressStyle.Flat, ProgressStyle.ThickFlat -> if (progress != null) {
            LinearProgressIndicator(
                progress = progress,
                modifier = modifier.height(width),
                color = color,
                trackColor = trackColor,
                strokeCap = StrokeCap.Round,
                gapSize = ProgressIndicatorDefaults.LinearIndicatorTrackGapSize,
            )
        } else {
            LinearProgressIndicator(
                modifier = modifier.height(width),
                color = color,
                trackColor = trackColor,
                strokeCap = StrokeCap.Round,
                gapSize = ProgressIndicatorDefaults.LinearIndicatorTrackGapSize,
            )
        }
    }
}
