package app.watchd.core.designsystem.component

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.watchd.R

/** The detail pages' action buttons: one height everywhere. */
val DetailActionHeight = 48.dp

/**
 * Moves the content up by [by] and gives that space back, unlike `offset`, which only moves the
 * drawing and leaves an empty gap below (the poster over the banner left 72 dp of nothing).
 */
fun Modifier.pullUp(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = by.roundToPx()
    layout(placeable.width, (placeable.height - shift).coerceAtLeast(0)) { placeable.place(0, -shift) }
}

/**
 * Text clamped to [collapsedLines] with "Show more" under it when there's more, and "Show less"
 * once open. Tapping the text or the label toggles it.
 */
@Composable
fun ExpandableText(
    text: String,
    modifier: Modifier = Modifier,
    collapsedLines: Int = 4,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var overflows by rememberSaveable(text) { mutableStateOf(false) }
    val canToggle = overflows || expanded
    Column(modifier.animateContentSize().clickable(enabled = canToggle) { expanded = !expanded }) {
        Text(
            text,
            style = style,
            maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
        )
        if (canToggle) {
            Text(
                stringResource(if (expanded) R.string.text_show_less else R.string.text_show_more),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/**
 * The detail pages' actions as one connected Expressive button group: equal widths, rounded on
 * the outside, tight between, morphing as they're pressed. [items] draw themselves with the
 * shapes and modifier for their place in the row.
 */
@Composable
fun DetailActionGroup(
    items: List<@Composable (shapes: ToggleButtonShapes, modifier: Modifier) -> Unit>,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        val last = items.lastIndex
        items.forEachIndexed { index, item ->
            val shapes = when {
                last == 0 -> singleActionShapes()
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == last -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            item(shapes, Modifier.weight(1f).heightIn(min = DetailActionHeight))
        }
    }
}

/** An on/off action in a [DetailActionGroup]: filled with the accent colour while on. */
@Composable
fun DetailToggle(
    label: String,
    icon: ImageVector,
    checked: Boolean,
    onClick: () -> Unit,
    shapes: ToggleButtonShapes,
    modifier: Modifier = Modifier,
    checkedIcon: ImageVector = icon,
    enabled: Boolean = true,
) {
    ToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        enabled = enabled,
        shapes = shapes,
        colors = ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ),
        modifier = modifier,
    ) { ActionContent(label, if (checked) checkedIcon else icon) }
}

/** A plain action in a [DetailActionGroup], the same size and shape as the toggles. */
@Composable
fun DetailButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    shapes: ToggleButtonShapes,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shapes = shapes.asButtonShapes(),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = ButtonDefaults.ContentPadding,
        modifier = modifier,
    ) { ActionContent(label, icon) }
}

/** A lone action: fully round, squarer when pressed or on. */
@Composable
fun singleActionShapes(): ToggleButtonShapes = ToggleButtonShapes(
    shape = CircleShape,
    pressedShape = MaterialTheme.shapes.medium,
    checkedShape = MaterialTheme.shapes.large,
)

fun ToggleButtonShapes.asButtonShapes(): ButtonShapes = ButtonShapes(shape = shape, pressedShape = pressedShape)

@Composable
private fun RowScope.ActionContent(label: String, icon: ImageVector) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
    ActionLabel(label)
}

/**
 * A button label that always fits on one line: at large font scales or in a narrow half-row it
 * steps down in size rather than being cut off.
 */
@Composable
fun ActionLabel(label: String, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.labelLarge
    Text(
        label,
        style = style,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(
            minFontSize = MIN_LABEL_SIZE,
            maxFontSize = style.fontSize,
            stepSize = 0.5.sp,
        ),
        modifier = modifier,
    )
}

private val MIN_LABEL_SIZE = 11.sp
