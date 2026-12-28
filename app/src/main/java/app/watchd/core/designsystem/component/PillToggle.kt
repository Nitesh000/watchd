package app.watchd.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonGroupScope
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.watchd.core.designsystem.theme.LocalMotionLevel
import app.watchd.core.designsystem.theme.pressExpansion

private val SEGMENT_WIDTH = 72.dp
private val TOGGLE_HEIGHT = 36.dp
private val SEGMENT_PADDING = 16.dp
private val COMPACT_WIDTH = 52.dp

/** The click for the segment being composed, so [Segment] needn't take it from each caller. */
private val LocalSegmentSelect = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * A Material 3 Expressive connected button group: one option per button, the selected one filled.
 * Buttons squish when pressed and the selected one morphs into a full pill, all on the theme's
 * expressive springs. With [fill] the buttons share the row's width equally.
 *
 * With [icons], the selected option shows its icon and label and the others just their icon. How
 * wide the selected one opens follows [DisplayPrefs.toggleWidth]: the longest label's width
 * (Steady, the row never shifts) or its own (Fit).
 */
@Composable
fun PillToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    segmentWidth: Dp = SEGMENT_WIDTH,
    fill: Boolean = false,
    icons: List<ImageVector>? = null,
) {
    if (icons == null || fill) {
        SegmentGroup(options, selectedIndex, onSelect, modifier) { index, interaction ->
            val width = if (fill) Modifier.weight(1f) else Modifier.widthIn(min = segmentWidth)
            Segment(index, options, selectedIndex, interaction, width.animateWidth(interaction)) {
                val icon = icons?.getOrNull(index)
                if (icon != null) SegmentIcon(icon)
                SegmentLabel(
                    options[index],
                    if (icon != null) Modifier.padding(start = ToggleButtonDefaults.IconSpacing) else Modifier,
                )
            }
        }
        return
    }
    // The selected option spells itself out, the rest stay icons. The selected width fits the
    // longest label, so the row's total width never changes: one spring moves the widths.
    // On a narrow phone, or with big counts or large text, the selected button takes only the room
    // the icons leave, and its label shrinks to fit. Nothing goes into an overflow menu.
    // Steady (the default): every option opens to the longest label's width, so the row never
    // shifts. Fit: each opens only as wide as its own label.
    val widths = labelWidths(options)
    val longest = widths.maxOrNull() ?: 0.dp
    val steady = LocalDisplayPrefs.current.toggleWidth == ToggleWidth.Steady
    val chrome = SEGMENT_PADDING * 2 + ToggleButtonDefaults.IconSize + ToggleButtonDefaults.IconSpacing
    BoxWithConstraints(modifier) {
        val others = (COMPACT_WIDTH + ButtonGroupDefaults.ConnectedSpaceBetween) * (options.size - 1)
        val room = if (constraints.hasBoundedWidth) maxWidth - others else chrome + longest
        val expanded = options.indices.map { i ->
            (chrome + if (steady) longest else widths[i]).coerceAtMost(room).coerceAtLeast(COMPACT_WIDTH)
        }
        CollapsingGroup(
            options,
            icons,
            selectedIndex,
            onSelect,
            expanded,
            expanded.map {
                (it - chrome).coerceAtLeast(0.dp)
            },
        )
    }
}

/** Icons only, except the selected option. One width spring per button. */
@Composable
private fun CollapsingGroup(
    options: List<String>,
    icons: List<ImageVector>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    expanded: List<Dp>,
    labelWidths: List<Dp>,
    modifier: Modifier = Modifier,
) {
    SegmentGroup(options, selectedIndex, onSelect, modifier) { index, interaction ->
        val selected = index == selectedIndex
        val width by animateDpAsState(
            if (selected) expanded[index] else COMPACT_WIDTH,
            MaterialTheme.motionScheme.defaultSpatialSpec(),
            label = "segment",
        )
        Segment(index, options, selectedIndex, interaction, Modifier.width(width), padding = PaddingValues(0.dp)) {
            Box(Modifier.fillMaxWidth().clipToBounds(), contentAlignment = Alignment.Center) {
                Row(Modifier.wrapContentWidth(unbounded = true), verticalAlignment = Alignment.CenterVertically) {
                    SegmentIcon(icons[index], if (selected) null else options[index])
                    AnimatedVisibility(
                        visible = selected,
                        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                        // Gone at once, so the shrinking button's icon stays centred.
                        exit = ExitTransition.None,
                    ) {
                        SegmentLabel(
                            options[index],
                            Modifier.padding(
                                start = ToggleButtonDefaults.IconSpacing,
                            ).widthIn(max = labelWidths[index]),
                        )
                    }
                }
            }
        }
    }
}

/** The ButtonGroup, with an overflow menu for options that don't fit rather than cutting them off. */
@Composable
private fun SegmentGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    button: @Composable ButtonGroupScope.(index: Int, interaction: MutableInteractionSource) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    ButtonGroup(
        overflowIndicator = { menu -> ButtonGroupDefaults.OverflowIndicator(menu) },
        expandedRatio = LocalMotionLevel.current.pressExpansion,
        modifier = modifier.selectableGroup().noMinWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, label ->
            val select = {
                if (index != selectedIndex) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(index)
                }
            }
            customItem(
                buttonGroupContent = {
                    val interaction = remember { MutableInteractionSource() }
                    CompositionLocalProvider(LocalSegmentSelect provides select) { button(index, interaction) }
                },
                menuContent = { menu ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            select()
                            menu.dismiss()
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun Segment(
    index: Int,
    options: List<String>,
    selectedIndex: Int,
    interaction: MutableInteractionSource,
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(horizontal = SEGMENT_PADDING),
    content: @Composable RowScope.() -> Unit,
) {
    val select = LocalSegmentSelect.current
    ToggleButton(
        checked = index == selectedIndex,
        onCheckedChange = { select() },
        shapes = connectedShapes(index, options.lastIndex),
        colors = ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        contentPadding = padding,
        interactionSource = interaction,
        modifier = modifier.heightIn(min = TOGGLE_HEIGHT).semantics { role = Role.Tab },
        content = content,
    )
}

/** How wide each label sets, so the group can pick widths before anything is laid out. */
@Composable
private fun labelWidths(options: List<String>): List<Dp> {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    val density = LocalDensity.current
    return remember(options, style, density) {
        options.map { label ->
            with(density) { measurer.measure(label, style, maxLines = 1, softWrap = false).size.width.toDp() }
        }
    }
}

@Composable
private fun SegmentIcon(icon: ImageVector, contentDescription: String? = null) {
    Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(ToggleButtonDefaults.IconSize))
}

@Composable
private fun SegmentLabel(label: String, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.labelLarge
    Text(
        label,
        style = style,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(
            minFontSize = MIN_LABEL_SIZE,
            maxFontSize = style.fontSize,
            stepSize = 0.5.sp,
        ),
        modifier = modifier,
    )
}

private val MIN_LABEL_SIZE = 10.sp

@Composable
private fun connectedShapes(index: Int, last: Int): ToggleButtonShapes = when (index) {
    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
    last -> ButtonGroupDefaults.connectedTrailingButtonShapes()
    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
}

/**
 * ButtonGroup keeps the incoming min width when it measures its overflow menu, so a group given an
 * exact width (a full-span grid item, fillMaxWidth) crashed once its buttons didn't fit. It gets
 * min 0 here and is placed at the start of the space it was given; the max, which its weights
 * fill, is unchanged.
 */
private fun Modifier.noMinWidth() = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0))
    val width = placeable.width.coerceIn(constraints.minWidth, constraints.maxWidth)
    layout(width, placeable.height) { placeable.place(0, 0) }
}
