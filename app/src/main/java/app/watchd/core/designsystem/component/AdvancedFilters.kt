package app.watchd.core.designsystem.component

import android.icu.text.CompactDecimalFormat
import android.icu.util.ULocale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.designsystem.icon.Symbols
import kotlin.math.roundToInt

/**
 * The "Advanced" part of a filter sheet: a tonal header that unfolds the extra sections. It
 * starts open when any of its filters are set, so nothing applied is ever hidden.
 */
@Composable
fun AdvancedFilters(
    count: Int,
    summary: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(count > 0) }
    val turn by animateFloatAsState(
        if (open) HALF_TURN else 0f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "advancedChevron",
    )
    val colors = MaterialTheme.colorScheme
    val stateText = stringResource(if (open) R.string.filter_advanced_open else R.string.filter_advanced_closed)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Surface(
            onClick = { open = !open },
            color = if (open) colors.secondaryContainer else colors.surfaceContainerHigh,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth().semantics {
                role = Role.Button
                stateDescription = stateText
            },
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(color = colors.primary, contentColor = colors.onPrimary, shape = MaterialTheme.shapes.large) {
                    Icon(Symbols.Tune, contentDescription = null, modifier = Modifier.padding(8.dp).size(20.dp))
                }
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            stringResource(R.string.filter_advanced),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (count > 0) Badge { Text(count.toString()) }
                    }
                    Text(summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Icon(Symbols.ExpandMore, contentDescription = null, modifier = Modifier.rotate(turn))
            }
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) { content() }
        }
    }
}

/**
 * A two-thumb slider for a range such as runtime or episodes. A thumb resting on its end means
 * that end is open ("any"); the title row says what's chosen.
 */
@Composable
@Suppress("LongParameterList")
fun RangeFilter(
    title: String,
    min: Int?,
    max: Int?,
    bounds: IntRange,
    step: Int,
    label: @Composable (min: Int?, max: Int?) -> String,
    onChange: (min: Int?, max: Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val start = bounds.first.toFloat()
    val end = bounds.last.toFloat()
    // The thumbs move freely while dragging; the filter applies when the finger lifts.
    var dragging by remember(min, max) {
        mutableStateOf((min ?: bounds.first).toFloat()..(max ?: bounds.last).toFloat())
    }
    fun ends(range: ClosedFloatingPointRange<Float>): Pair<Int?, Int?> {
        val low = range.start.roundToInt().takeIf { it > bounds.first }
        val high = range.endInclusive.roundToInt().takeIf { it < bounds.last }
        return low?.let { snap(it, bounds.first, step) } to high?.let { snap(it, bounds.first, step) }
    }
    val (shownMin, shownMax) = ends(dragging)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (shownMin == null &&
                    shownMax == null
                ) {
                    stringResource(R.string.filter_any)
                } else {
                    label(shownMin, shownMax)
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (shownMin == null && shownMax == null) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }
        RangeSlider(
            value = dragging,
            onValueChange = { dragging = it },
            valueRange = start..end,
            // Tick marks only when there are few; long ranges slide smoothly and snap to [step].
            steps = ((bounds.last - bounds.first) / step - 1).takeIf { it in 0..MAX_TICKS } ?: 0,
            onValueChangeFinished = {
                val (low, high) = ends(dragging)
                onChange(low, high)
            },
        )
    }
}

/**
 * Many tri-state options (AniList's 400 tags, say): a search box, optional group chips, and the
 * matching chips. Chosen options always show first. Tap once to include, again to exclude.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
@Suppress("LongParameterList", "LongMethod")
fun TriStatePicker(
    title: String,
    options: List<String>,
    stateOf: (String) -> TriState,
    onToggle: (String) -> Unit,
    searchHint: String,
    modifier: Modifier = Modifier,
    groups: Map<String, List<String>> = emptyMap(),
    shown: Int = DEFAULT_SHOWN,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val chosen = options.filter { stateOf(it) != TriState.Off }
    val pool = when {
        search.isNotBlank() -> options.filter { it.contains(search.trim(), ignoreCase = true) }
        group != null -> groups[group].orEmpty()
        else -> options
    }.filter { stateOf(it) == TriState.Off }
    val visible = if (showAll || search.isNotBlank() || group != null) pool else pool.take(shown)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold,
        )
        WatchdSearchField(query = search, onQueryChange = { search = it }, placeholder = searchHint)
        if (groups.isNotEmpty() && search.isBlank()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChoiceChip(stringResource(R.string.filter_all_groups), group == null, { group = null })
                groups.keys.forEach { name ->
                    ChoiceChip(name, group == name, { group = if (group == name) null else name })
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            chosen.forEach { TriStateChip(it, stateOf(it), { onToggle(it) }) }
            visible.forEach { TriStateChip(it, TriState.Off, { onToggle(it) }) }
        }
        if (pool.size > visible.size) {
            TextButton(shapes = ButtonDefaults.shapes(), onClick = { showAll = true }) {
                Text(stringResource(R.string.filter_show_all, pool.size))
            }
        } else if (pool.isEmpty() && search.isNotBlank()) {
            Text(
                stringResource(R.string.filter_no_match, search.trim()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Whether results need every chosen tag (all) or at least one (any), with a line saying which.
 * Shown once two or more are included.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchToggle(any: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(stringResource(R.string.filter_match_all), !any, { onChange(false) })
            ChoiceChip(stringResource(R.string.filter_match_any), any, { onChange(true) })
        }
        Text(
            stringResource(if (any) R.string.filter_match_any_summary else R.string.filter_match_all_summary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A switch with a title and a line of explanation, sized for a filter sheet. */
@Composable
fun SwitchLine(
    title: String,
    summary: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun countRange(min: Int?, max: Int?): String = when {
    min != null && max != null -> stringResource(R.string.range_between, min, max)
    min != null -> stringResource(R.string.range_at_least, min)
    else -> stringResource(R.string.range_at_most, max ?: 0)
}

@Composable
fun minutesRange(min: Int?, max: Int?): String = when {
    min != null && max != null -> stringResource(R.string.range_minutes_between, min, max)
    min != null -> stringResource(R.string.range_minutes_at_least, min)
    else -> stringResource(R.string.range_minutes_at_most, max ?: 0)
}

@Composable
fun yearsRange(from: Int?, to: Int?): String = when {
    from != null && to != null -> stringResource(R.string.range_years_between, from, to)
    from != null -> stringResource(R.string.range_years_from, from)
    else -> stringResource(R.string.range_years_until, to ?: 0)
}

/** 1K, 50K, 1M in the user's locale. */
@Composable
fun compactCount(value: Int): String {
    val format =
        remember { CompactDecimalFormat.getInstance(ULocale.getDefault(), CompactDecimalFormat.CompactStyle.SHORT) }
    return format.format(value.toLong())
}

private fun snap(value: Int, origin: Int, step: Int): Int = origin + ((value - origin + step / 2) / step) * step

private const val HALF_TURN = 180f
private const val MAX_TICKS = 12
private const val DEFAULT_SHOWN = 24
