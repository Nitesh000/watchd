package app.watchd.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.watchd.R
import app.watchd.core.data.anime.AnimeCrossSync
import app.watchd.core.data.progress.WatchlistBackfill
import app.watchd.core.designsystem.component.LatestSnackbar
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.icon.Symbols
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class SyncTool { CrossSync, WatchlistBackfill }

sealed interface SyncToolResult {
    data class Synced(val toTrakt: Int, val toAniList: Int) : SyncToolResult
    data class Added(val count: Int) : SyncToolResult
    data class Failed(val message: String?) : SyncToolResult
}

/** One-tap fixes in Settings › Sync: AniList ⇄ Trakt anime progress, and watched titles onto the watchlist. */
@HiltViewModel
class SyncToolsViewModel @Inject constructor(
    private val crossSync: AnimeCrossSync,
    private val backfill: WatchlistBackfill,
) : ViewModel() {
    private val _running = MutableStateFlow<SyncTool?>(null)
    val running: StateFlow<SyncTool?> = _running.asStateFlow()
    private val _results = Channel<SyncToolResult>(Channel.BUFFERED)
    val results: Flow<SyncToolResult> = _results.receiveAsFlow()

    fun syncAniListAndTrakt() = run(SyncTool.CrossSync) {
        val result = crossSync.run()
        SyncToolResult.Synced(result.toTrakt, result.toAniList)
    }

    fun addWatchedToWatchlist() = run(SyncTool.WatchlistBackfill) { SyncToolResult.Added(backfill.addWatched()) }

    private fun run(tool: SyncTool, block: suspend () -> SyncToolResult) {
        if (_running.value != null) return
        _running.value = tool
        viewModelScope.launch {
            val result = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                SyncToolResult.Failed(e.message)
            }
            _running.value = null
            _results.send(result)
        }
    }
}

/** Shows each tool's outcome in the page's snackbar. */
@Composable
internal fun SyncToolResults(viewModel: SyncToolsViewModel, snackbar: LatestSnackbar) {
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.results.collect { result ->
            when (result) {
                is SyncToolResult.Synced -> if (result.toTrakt == 0 && result.toAniList == 0) {
                    snackbar.show(resources.getString(R.string.cross_sync_nothing), SnackbarTone.Info)
                } else {
                    val trakt = resources.getQuantityString(R.plurals.cross_sync_trakt, result.toTrakt, result.toTrakt)
                    val ani = resources.getQuantityString(
                        R.plurals.cross_sync_anilist,
                        result.toAniList,
                        result.toAniList,
                    )
                    snackbar.show(resources.getString(R.string.cross_sync_done, trakt, ani), SnackbarTone.Success)
                }
                is SyncToolResult.Added -> if (result.count == 0) {
                    snackbar.show(resources.getString(R.string.backfill_nothing), SnackbarTone.Info)
                } else {
                    snackbar.show(
                        resources.getQuantityString(R.plurals.backfill_done, result.count, result.count),
                        SnackbarTone.Success,
                    )
                }
                is SyncToolResult.Failed -> snackbar.show(
                    resources.getString(R.string.sync_tool_failed, result.message.orEmpty()),
                    SnackbarTone.Error,
                )
            }
        }
    }
}

/** The tool rows: AniList ⇄ Trakt needs both accounts (and anime on); the watchlist one needs Trakt. */
internal fun LazyListScope.syncToolItems(viewModel: SyncToolsViewModel, trakt: Boolean, aniList: Boolean) {
    if (!trakt) return
    section(R.string.settings_sync_tools)
    if (aniList) {
        item(key = "cross-sync") {
            val running by viewModel.running.collectAsStateWithLifecycle()
            ToolRow(
                title = R.string.settings_cross_sync,
                summary = R.string.settings_cross_sync_summary,
                icon = Symbols.Sync,
                action = if (running ==
                    SyncTool.CrossSync
                ) {
                    R.string.settings_syncing
                } else {
                    R.string.settings_sync_action
                },
                enabled = running == null,
                onClick = viewModel::syncAniListAndTrakt,
            )
        }
    }
    item(key = "watchlist-backfill") {
        val running by viewModel.running.collectAsStateWithLifecycle()
        ToolRow(
            title = R.string.settings_backfill_watchlist,
            summary = R.string.settings_backfill_watchlist_summary,
            icon = Symbols.BookmarkAdd,
            action = if (running ==
                SyncTool.WatchlistBackfill
            ) {
                R.string.settings_adding
            } else {
                R.string.settings_add_action
            },
            enabled = running == null,
            onClick = viewModel::addWatchedToWatchlist,
        )
    }
}

@Composable
private fun ToolRow(
    @StringRes title: Int,
    @StringRes summary: Int,
    icon: ImageVector,
    @StringRes action: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        supportingContent = { Text(stringResource(summary)) },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = {
            FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onClick, enabled = enabled) {
                Text(stringResource(action))
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
