package app.watchd.core.designsystem.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols

/**
 * A detail page's section title. With [onSeeAll], a small tonal arrow at the end opens the whole
 * list on its own page; it squishes when pressed, like every Expressive button.
 */
@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier, onSeeAll: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (onSeeAll != null) SeeAllButton(text, onSeeAll)
    }
}

/** The arrow next to a section title: a 32 dp tonal circle, quiet until you look for it. */
@Composable
fun SeeAllButton(section: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalIconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = modifier.size(SEE_ALL_SIZE),
    ) {
        Icon(
            Symbols.ArrowForward,
            contentDescription = stringResource(R.string.section_see_all, section),
            modifier = Modifier.size(18.dp),
        )
    }
}

private val SEE_ALL_SIZE = 32.dp
