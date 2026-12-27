package app.watchd.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.watchd.core.designsystem.icon.NavGlyph
import app.watchd.core.designsystem.theme.LocalMotionLevel
import app.watchd.core.designsystem.theme.MotionLevel

/** Height of the floating navigation pill. */
val FloatingNavHeight = 64.dp
private val FloatingNavMargin = 12.dp
private const val SELECTED_SCALE = 1.08f
private const val TOP_BAR_SCRIM_ALPHA = 0.94f

/**
 * How much the top-level screens must pad their scrolling content at the bottom so the last
 * item clears the floating pill. Zero on screens without the pill.
 */
val LocalFloatingNavInset = staticCompositionLocalOf { 0.dp }

/** The inset the floating pill and its margins take above the system navigation bar. */
val FloatingNavReservedSpace: Dp = FloatingNavHeight + FloatingNavMargin * 2

/** Scaffold insets for a top-level screen: the system bars plus the floating pill. */
@Composable
fun topLevelWindowInsets(): WindowInsets =
    ScaffoldDefaults.contentWindowInsets.add(WindowInsets(bottom = LocalFloatingNavInset.current))

/**
 * Top-level screens draw on a transparent Scaffold over the app's ember glow; their app bars
 * stay clear until content scrolls under them.
 */
@Composable
fun transparentTopBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Transparent,
    scrolledContainerColor = MaterialTheme.colorScheme.background.copy(alpha = TOP_BAR_SCRIM_ALPHA),
)

/** Two soft radial glows (ember at the top right, plum at the top left) behind the main tabs. */
@Composable
fun Modifier.emberGlow(): Modifier {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    return drawBehind {
        val radius = size.maxDimension * 0.75f
        drawRect(
            Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.20f), Color.Transparent),
                center = Offset(size.width * 0.9f, 0f),
                radius = radius,
            ),
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(0f, size.height * 0.08f),
                radius = radius * 0.7f,
            ),
        )
    }
}

@Immutable
/** [glyph], when set, animates the selected icon's own parts as its tab is picked. */
data class FloatingNavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val glyph: NavGlyph? = null,
)

/**
 * A floating pill navigation bar. It sits over the content instead of taking layout space, so
 * screens never resize when it hides on full-screen pages.
 */
@Composable
fun FloatingNavBar(
    items: List<FloatingNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = 12.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = FloatingNavMargin)
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .height(FloatingNavHeight),
    ) {
        Row(
            Modifier.fillMaxHeight().padding(6.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items.forEachIndexed { index, item ->
                NavPill(item, selected = index == selectedIndex) {
                    if (index != selectedIndex) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(index)
                }
            }
        }
    }
}

/**
 * One tab of the floating nav, Material 3 Expressive style: the selected tab grows into a filled
 * pill with its label, on a bouncy spatial spring, and every tab squishes a little when pressed.
 */
@Composable
private fun RowScope.NavPill(item: FloatingNavItem, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val bouncy = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
    val weight by animateFloatAsState(if (selected) SELECTED_WEIGHT else 1f, bouncy, label = "navWeight")
    val squish by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, bouncy, label = "navSquish")
    val container by animateColorAsState(
        if (selected) colors.primaryContainer else Color.Transparent,
        label = "navContainer",
    )
    val tint by animateColorAsState(
        if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        label = "navTint",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .weight(weight)
            .fillMaxHeight()
            .graphicsLayer {
                scaleX = squish
                scaleY = squish
            }
            .clip(CircleShape)
            .drawBehind { drawRect(container) }
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interaction,
                indication = ripple(),
            ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TabIcon(item, selected, tint)
            AnimatedVisibility(
                visible = selected,
                enter = expandHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                exit = shrinkHorizontally(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(),
            ) {
                Text(
                    item.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = tint,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics { },
                )
            }
        }
    }
}

/**
 * Outline when not selected. Selected, the filled icon, which animates itself when you've just
 * picked the tab (not when the bar first appears, and not with motion off).
 */
@Composable
private fun TabIcon(item: FloatingNavItem, selected: Boolean, tint: Color) {
    val glyph = item.glyph
    val moves = LocalMotionLevel.current != MotionLevel.Off
    // Selected when the bar appeared: shown at rest. Once it's been unselected, picking it animates.
    val wasUnselected = remember { BooleanArray(1) { !selected } }
    if (!selected) wasUnselected[0] = true
    if (selected && glyph != null) {
        NavGlyphIcon(glyph, tint, item.label, animate = moves && wasUnselected[0])
    } else {
        Icon(
            imageVector = if (selected) item.selectedIcon else item.icon,
            contentDescription = item.label,
            tint = tint,
            modifier = Modifier.size(24.dp),
        )
    }
}

private const val SELECTED_WEIGHT = 1.9f
private const val PRESSED_SCALE = 0.92f
