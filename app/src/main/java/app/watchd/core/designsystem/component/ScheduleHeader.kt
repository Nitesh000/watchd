package app.watchd.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.watchd.R
import java.time.LocalDate
import java.time.format.TextStyle
import kotlinx.coroutines.launch

/**
 * The schedule header: title and day strip collapse together when you scroll down and come back
 * when you scroll up. Pair it with [SelectedDayDock], which holds the chosen day meanwhile.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("LongParameterList")
fun ScheduleTopBar(
    title: String,
    onBack: () -> Unit,
    behavior: TopAppBarScrollBehavior,
    days: List<LocalDate>,
    selected: LocalDate,
    counts: Map<LocalDate, Int>,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    PinnedHeader(behavior, modifier) {
        BrowseTopBar(title, onBack, behavior, scrim = false, below = { DayStrip(days, selected, counts, onSelect) })
    }
}

/**
 * The selected day, docked in the top corner while the day strip is tucked away. It springs in as
 * the strip leaves and out as it returns; tapping it brings the strip back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectedDayDock(
    behavior: TopAppBarScrollBehavior,
    day: LocalDate,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val state = behavior.state
    val docked by remember(state) { derivedStateOf { state.collapsedFraction > DOCK_AT } }
    val scope = rememberCoroutineScope()
    val locale = currentLocale()
    val label = stringResource(R.string.schedule_show_days)
    AnimatedVisibility(
        visible = docked,
        modifier = modifier,
        enter = scaleIn(
            spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
            initialScale = 0.3f,
            transformOrigin = TransformOrigin(1f, 0f),
        ) + fadeIn(spring(stiffness = Spring.StiffnessMedium)) +
            slideInVertically(spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow)) { -it },
        exit = scaleOut(
            spring(stiffness = Spring.StiffnessMediumLow),
            targetScale = 0.3f,
            transformOrigin = TransformOrigin(1f, 0f),
        ) + fadeOut(spring(stiffness = Spring.StiffnessMedium)),
    ) {
        Surface(
            onClick = {
                scope.launch {
                    animate(
                        state.heightOffset,
                        0f,
                        animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow),
                    ) { value, _ -> state.heightOffset = value }
                }
            },
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = 6.dp,
            modifier = Modifier.semantics { contentDescription = label },
        ) {
            Row(
                Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        day.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = BADGE_ALPHA)) {
                    Text(
                        count.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

private const val DOCK_AT = 0.6f
private const val BADGE_ALPHA = 0.2f
