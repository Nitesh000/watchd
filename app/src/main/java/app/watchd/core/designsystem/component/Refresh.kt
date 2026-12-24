package app.watchd.core.designsystem.component

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Pull to refresh with Material 3 Expressive's morphing loading indicator. [indicatorPadding] moves
 * the indicator below a top bar or status bar drawn over the content.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WatchdPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    indicatorPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = state,
        modifier = modifier,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter).padding(indicatorPadding),
            )
        },
        content = content,
    )
}

/**
 * Pull to reload for screens whose view model has no "refreshing" flag: the indicator shows from
 * the pull until [dataKey] changes (new data arrived), or for [MAX_PULL_MS] at most.
 */
@Composable
fun PullToReload(
    onRefresh: () -> Unit,
    dataKey: Any?,
    modifier: Modifier = Modifier,
    indicatorPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    var pulling by remember { mutableStateOf(false) }
    var keyAtPull by remember { mutableStateOf<Any?>(null) }
    LaunchedEffect(dataKey) { if (pulling && dataKey !== keyAtPull) pulling = false }
    LaunchedEffect(pulling) {
        if (pulling) {
            delay(MAX_PULL_MS)
            pulling = false
        }
    }
    WatchdPullToRefresh(
        isRefreshing = pulling,
        onRefresh = {
            keyAtPull = dataKey
            pulling = true
            onRefresh()
        },
        modifier = modifier,
        indicatorPadding = indicatorPadding,
        content = content,
    )
}

private const val MAX_PULL_MS = 4_000L
