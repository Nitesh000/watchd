package app.watchd.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols
import kotlin.math.absoluteValue

/**
 * The filter sheet. Every section wraps its chips onto new lines, so every option and every
 * selection is visible at once (no sideways scrolling).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSheet(
    title: String,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    resultsLabel: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(start = ScreenGutter, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(shapes = ButtonDefaults.shapes(), onClick = onReset) {
                    Text(stringResource(R.string.filter_reset))
                }
            }
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenGutter),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Box(Modifier.height(4.dp))
                content()
                Box(Modifier.height(8.dp))
            }
            Button(
                shapes = ButtonDefaults.shapes(),
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = ScreenGutter, vertical = 12.dp)
                    .height(52.dp),
            ) { Text(resultsLabel) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterSection(title: String, modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

/** A chip that shows a check when it's on. */
@Composable
fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (selected) {
            {
                Icon(
                    Symbols.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
        modifier = modifier,
    )
}

enum class TriState { Off, Included, Excluded }

/**
 * A chip that cycles off, included (check) and excluded (crossed out, in the error colours).
 */
@Composable
fun TriStateChip(
    label: String,
    state: TriState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
) {
    val excluded = state == TriState.Excluded
    val stateText = when (state) {
        TriState.Off -> stringResource(R.string.filter_state_off)
        TriState.Included -> stringResource(R.string.filter_state_included)
        TriState.Excluded -> stringResource(R.string.filter_state_excluded)
    }
    FilterChip(
        selected = state != TriState.Off,
        onClick = onClick,
        label = {
            Text(label, textDecoration = if (excluded) TextDecoration.LineThrough else null)
        },
        leadingIcon = if (state != TriState.Off) {
            {
                Icon(
                    if (excluded) Symbols.Close else Symbols.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            icon
        },
        colors = if (excluded) {
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        } else {
            FilterChipDefaults.filterChipColors()
        },
        modifier = modifier.semantics { stateDescription = stateText },
    )
}

/** One applied filter, removable with its close icon. */
data class ActiveFilter(val label: String, val onRemove: () -> Unit)

/**
 * The applied filters above the results, wrapped onto lines. Tapping the sort opens the sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveFilters(
    sortLabel: String,
    filters: List<ActiveFilter>,
    onOpenSheet: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilterChip(
            selected = true,
            onClick = onOpenSheet,
            label = { Text(sortLabel) },
        )
        filters.forEach { filter ->
            InputChip(
                selected = false,
                onClick = filter.onRemove,
                label = { Text(filter.label) },
                trailingIcon = {
                    Icon(
                        Symbols.Close,
                        contentDescription = stringResource(R.string.filter_remove, filter.label),
                        modifier = Modifier.size(InputChipDefaults.IconSize),
                    )
                },
            )
        }
        if (filters.size > 1) {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = onClearAll) {
                Text(stringResource(R.string.filter_clear))
            }
        }
    }
}

/** Gradient pairs for genre tiles and tags; picked by name so a genre keeps its colours. */
private val TilePalette = listOf(
    Color(0xFFFF6A3D) to Color(0xFFB5179E),
    Color(0xFF7B5CFF) to Color(0xFF2EC5FF),
    Color(0xFF00B894) to Color(0xFF0984E3),
    Color(0xFFFFB020) to Color(0xFFFF4D6D),
    Color(0xFFE84393) to Color(0xFF6C5CE7),
    Color(0xFF00CEC9) to Color(0xFF6C5CE7),
    Color(0xFFFF7675) to Color(0xFFFDCB6E),
    Color(0xFF55EFC4) to Color(0xFF0FB9B1),
)

fun tileColors(name: String): Pair<Color, Color> = TilePalette[name.hashCode().absoluteValue % TilePalette.size]

/** Colourful genre tiles, wrapped onto lines. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenreTiles(genres: List<Pair<String, () -> Unit>>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier.fillMaxWidth().padding(horizontal = ScreenGutter),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = 2,
    ) {
        genres.forEach { (name, onClick) ->
            val (start, end) = tileColors(name)
            Surface(
                onClick = onClick,
                shape = MaterialTheme.shapes.large,
                color = Color.Transparent,
                modifier = Modifier.weight(1f).height(64.dp),
            ) {
                Box(
                    Modifier.background(Brush.linearGradient(listOf(start, end))).padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }
    }
}
