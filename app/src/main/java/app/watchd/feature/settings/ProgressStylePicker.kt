package app.watchd.feature.settings

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.component.ProgressStyle
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.WatchdProgress

private const val PREVIEW_PROGRESS = 0.62f

/** Every progress line style as a live preview in the theme's colours; tap one to use it. */
@Composable
internal fun ProgressStylePicker(
    selected: ProgressStyle,
    onSelect: (ProgressStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ProgressStyle.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { style ->
                    StyleTile(style, style == selected, { onSelect(style) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun StyleTile(style: ProgressStyle, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected) colors.primaryContainer else colors.surfaceContainer,
        label = "progressTile",
    )
    Surface(
        onClick = onClick,
        selected = selected,
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        border = if (selected) BorderStroke(2.dp, colors.primary) else BorderStroke(0.dp, Color.Transparent),
        modifier = modifier,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // The same preview height for every style, so the tiles line up.
            Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.CenterStart) {
                WatchdProgress(Modifier.fillMaxWidth(), progress = { PREVIEW_PROGRESS }, style = style)
            }
            Text(
                stringResource(style.label()),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) colors.onPrimaryContainer else colors.onSurface,
            )
        }
    }
}

@StringRes
private fun ProgressStyle.label(): Int = when (this) {
    ProgressStyle.Wavy -> R.string.progress_wavy
    ProgressStyle.ThickWavy -> R.string.progress_thick_wavy
    ProgressStyle.Flat -> R.string.progress_flat
    ProgressStyle.ThickFlat -> R.string.progress_thick_flat
}
