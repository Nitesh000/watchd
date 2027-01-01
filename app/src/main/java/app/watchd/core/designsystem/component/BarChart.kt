package app.watchd.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val MAX_BAR_WIDTH = 40.dp
private const val MIN_VISIBLE_FRACTION = 0.015f
private const val IDLE_ALPHA = 0.55f

/**
 * A single-series bar chart. One hue throughout. Bars are anchored to the baseline with rounded data ends.
 * Tapping a bar shows its full label in the header, so only one direct label is on screen at a time. The
 * semantics description lists every value, standing in for a table view.
 */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    /** Full text for each bar, such as "Mar 2026 · 12 h". Shown for the selected bar and read by screen readers. */
    valueLabels: List<String>,
    modifier: Modifier = Modifier,
    height: Dp = 140.dp,
    initialSelection: Int = values.lastIndex,
) {
    var selected by rememberSaveable(values.size) { mutableIntStateOf(initialSelection) }
    val max = values.maxOrNull()?.takeIf { it > 0f } ?: 1f
    val description = valueLabels.joinToString()
    Column(modifier.semantics { contentDescription = description }) {
        if (selected in values.indices) {
            Text(
                text = valueLabels.getOrElse(selected) { "" },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        Row(
            Modifier.fillMaxWidth().height(height),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            values.forEachIndexed { index, value ->
                val fraction by animateFloatAsState((value / max).coerceAtLeast(MIN_VISIBLE_FRACTION), label = "bar")
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, indication = null) { selected = index },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    // A few bars (like a 1–5 score scale) stay bars rather than blocks.
                    Box(
                        Modifier
                            .widthIn(max = MAX_BAR_WIDTH)
                            .fillMaxWidth()
                            .fillMaxHeight(fraction)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(
                                MaterialTheme.colorScheme.primary.copy(
                                    alpha = if (index ==
                                        selected
                                    ) {
                                        1f
                                    } else {
                                        IDLE_ALPHA
                                    },
                                ),
                            ),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.forEachIndexed { index, label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (index == selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}
