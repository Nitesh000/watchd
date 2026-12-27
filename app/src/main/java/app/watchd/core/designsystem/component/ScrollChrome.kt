package app.watchd.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomAppBarDefaults
import androidx.compose.material3.BottomAppBarScrollBehavior
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/*
 * One scroll behaviour for the app's chrome, so every screen moves the same way:
 *
 * - Headers (a top bar with its search field and filters) follow Material 3's enter-always
 *   behaviour: they slide away as you scroll down through content and come back on the first
 *   scroll up, snapping fully open or closed when you let go. Use [rememberHeaderScrollBehavior]
 *   with [CollapsingHeader] (BrowseTopBar already does).
 * - The floating navigation pill follows Material 3's exit-always behaviour: it slides off the
 *   bottom as you scroll down and returns when you scroll up or reach the end of the list. Use
 *   [rememberNavScrollBehavior] with [Modifier.hideOnScroll].
 */

/** The shared header behaviour: attach `Modifier.nestedScroll(behavior.nestedScrollConnection)` to the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberHeaderScrollBehavior(): TopAppBarScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

/**
 * A header that collapses with [behavior]: it takes its full height when shown and none when
 * hidden, so the Scaffold's content padding follows it and nothing is covered. The status bar
 * area ([windowInsets]) stays, so content never scrolls under the clock. The backdrop turns from
 * clear to the screen colour once content scrolls under it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollapsingHeader(
    behavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    windowInsets: WindowInsets = TopAppBarDefaults.windowInsets,
    /** False inside a [PinnedHeader], which draws its own surface. */
    scrim: Boolean = true,
    content: @Composable () -> Unit,
) {
    val state = behavior.state
    val scrim = if (scrim) MaterialTheme.colorScheme.background.copy(alpha = HEADER_SCRIM_ALPHA) else Color.Transparent
    Layout(
        content = {
            Box(
                Modifier.onSizeChanged { size ->
                    val limit = -size.height.toFloat()
                    if (state.heightOffsetLimit != limit) state.heightOffsetLimit = limit
                },
            ) { content() }
        },
        modifier = modifier
            .drawBehind { if (state.contentOffset < 0f || state.heightOffset < 0f) drawRect(scrim) }
            .windowInsetsPadding(windowInsets)
            .clipToBounds(),
    ) { measurables, constraints ->
        val placeable = measurables.first().measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val height = (placeable.height + state.heightOffset).roundToInt().coerceIn(0, placeable.height)
        layout(placeable.width, height) { placeable.place(0, height - placeable.height) }
    }
}

/**
 * A collapsing title over something that stays put, such as a day strip. At rest it is clear; once
 * the list scrolls under it, a tonal surface with rounded bottom corners and a soft shadow springs
 * in, so the list never shows through what stays on screen. Pass `scrim = false` to the title.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinnedHeader(
    behavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = behavior.state
    val covered by remember(state) { derivedStateOf { state.contentOffset < 0f || state.heightOffset < 0f } }
    val motion = MaterialTheme.motionScheme
    val color by animateColorAsState(
        if (covered) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent,
        motion.defaultEffectsSpec(),
        label = "pinnedColor",
    )
    // The spatial spring overshoots on its way back to 0, and a negative corner or shadow crashes
    // drawing ("Corner size in Px can't be negative"), so both are clamped at 0.
    val corner by animateDpAsState(if (covered) 28.dp else 0.dp, motion.defaultSpatialSpec(), label = "pinnedCorner")
    val shadow by animateDpAsState(if (covered) 6.dp else 0.dp, motion.defaultEffectsSpec(), label = "pinnedShadow")
    val safeCorner = corner.coerceAtLeast(0.dp)
    Surface(
        color = color,
        shape = RoundedCornerShape(bottomStart = safeCorner, bottomEnd = safeCorner),
        shadowElevation = shadow.coerceAtLeast(0.dp),
        modifier = modifier,
    ) {
        Column(Modifier.padding(bottom = 4.dp), content = content)
    }
}

/** The shared bottom-bar behaviour; [Modifier.hideOnScroll] applies it to the floating nav. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberNavScrollBehavior(): NavScrollBehavior {
    val behavior = BottomAppBarDefaults.exitAlwaysScrollBehavior()
    val scope = rememberCoroutineScope()
    return remember(behavior, scope) { NavScrollBehavior(behavior, scope) }
}

/**
 * Exit-always for the floating nav, which also comes back at the end of a list. Coming back is
 * always animated on a spring, never a jump.
 */
@OptIn(ExperimentalMaterial3Api::class)
class NavScrollBehavior internal constructor(
    private val behavior: BottomAppBarScrollBehavior,
    private val scope: CoroutineScope,
) {
    private var reveal: Job? = null

    /** At the end of a list: further pulls down must not hide the bar again. */
    private var pinnedAtEnd = false

    /** Put this on a parent of the scrolling content: it sees every list's scrolling. */
    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (pinnedAtEnd && available.y < 0f) return Offset.Zero
            if (available.y != 0f) reveal?.cancel()
            return behavior.nestedScrollConnection.onPreScroll(available, source)
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            val result = behavior.nestedScrollConnection.onPostScroll(consumed, available, source)
            if (consumed.y != 0f) pinnedAtEnd = false
            // Scrolled to the end and still pulling: there's nothing left to uncover, so show it.
            if (available.y < 0f && consumed.y == 0f && !pinnedAtEnd) {
                pinnedAtEnd = true
                show()
            }
            return result
        }

        override suspend fun onPreFling(available: Velocity): Velocity =
            behavior.nestedScrollConnection.onPreFling(available)

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
            behavior.nestedScrollConnection.onPostFling(consumed, available)
    }

    /** How far the bar has moved down, in pixels (0 when fully shown). */
    internal val translation: Float get() = -behavior.state.heightOffset

    internal fun setTravel(px: Float) {
        if (behavior.state.heightOffsetLimit != -px) behavior.state.heightOffsetLimit = -px
    }

    /** Slides the bar back in, for example at the end of a list or when the tab changes. */
    fun show() {
        val state = behavior.state
        if (state.heightOffset == 0f || reveal?.isActive == true) return
        reveal = scope.launch {
            animate(
                initialValue = state.heightOffset,
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { value, _ -> state.heightOffset = value }
        }
    }
}

/** Slides this bar off the bottom of the screen as [behavior] says. */
fun Modifier.hideOnScroll(behavior: NavScrollBehavior): Modifier = this
    .onSizeChanged { size -> behavior.setTravel(size.height.toFloat()) }
    .graphicsLayer { translationY = behavior.translation }

private const val HEADER_SCRIM_ALPHA = 0.94f
