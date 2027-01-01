package app.watchd.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.watchd.core.designsystem.component.currentLocale
import java.text.NumberFormat

private const val LABEL_ALPHA = 0.8f

/** One figure in a [StatGrid]: what it counts and the formatted value. */
internal data class Stat(val label: String, val value: String)

/**
 * The headline of a stats section: one big number on a tonal card, with an optional line under it.
 * The value shrinks to fit rather than being cut off.
 */
@Composable
internal fun StatHero(label: String, value: String, modifier: Modifier = Modifier, caption: String? = null) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clearAndSetSemantics { contentDescription = listOfNotNull(label, value, caption).joinToString() },
    ) {
        Column(
            Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onPrimaryContainer.copy(alpha = LABEL_ALPHA),
            )
            val style = MaterialTheme.typography.displayMedium
            Text(
                value,
                style = style,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = style.fontSize),
            )
            caption?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onPrimaryContainer.copy(alpha = LABEL_ALPHA),
                )
            }
        }
    }
}

/**
 * Figures two to a row, so even five-digit counts have room. An odd last figure takes the whole
 * row. Values shrink to fit instead of ending in "…".
 */
@Composable
internal fun StatGrid(stats: List<Stat>, modifier: Modifier = Modifier, inset: Dp = 16.dp) {
    Column(
        modifier.padding(horizontal = inset, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        stats.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { StatCell(it, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun StatCell(stat: Stat, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.clearAndSetSemantics { contentDescription = "${stat.label}: ${stat.value}" },
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val style = MaterialTheme.typography.headlineSmall
            Text(
                stat.value,
                style = style,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize),
            )
            Text(
                stat.label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
    }
}

/** A heading that groups the charts under it, such as "What you like". */
@Composable
internal fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Spacer(Modifier.padding(top = 16.dp))
        Text(
            text,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { heading() },
        )
    }
}

/** 9612 as "9,612", in the reader's locale. */
@Composable
internal fun grouped(n: Number): String = NumberFormat.getIntegerInstance(currentLocale()).format(n)

/** 154.24 as "154.2", in the reader's locale. */
@Composable
internal fun oneDecimal(n: Double): String = NumberFormat.getNumberInstance(currentLocale()).apply {
    minimumFractionDigits = 1
    maximumFractionDigits = 1
}.format(n)
