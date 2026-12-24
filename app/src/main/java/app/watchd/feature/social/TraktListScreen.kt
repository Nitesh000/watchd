package app.watchd.feature.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import app.watchd.R
import app.watchd.core.data.progress.PosterResolver
import app.watchd.core.data.social.SocialRepository
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.CatalogItem
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PosterSkeleton
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.catalogCells
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.model.MediaItem
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.quickTarget
import app.watchd.navigation.TraktListRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val SKELETONS = 12
private const val STOP_TIMEOUT_MS = 5_000L

@HiltViewModel
class TraktListViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val social: SocialRepository,
    posters: PosterResolver,
) : ViewModel() {
    val route = savedStateHandle.toRoute<TraktListRoute>()
    private val posterCache = MediaPosters(viewModelScope, posters)
    private val _items = MutableStateFlow<Result<List<MediaItem>>?>(null)
    val items: StateFlow<Result<List<MediaItem>>?> = combine(_items, posterCache.resolved) { result, images ->
        result?.map { it.withPosters(images) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted

    init {
        load()
    }

    fun load() {
        _items.value = null
        viewModelScope.launch {
            val result = runCatching { social.listItems(route.user, route.listId) }
            _items.value = result
            result.getOrNull()?.let(posterCache::load)
        }
    }

    fun delete() {
        viewModelScope.launch { if (runCatching { social.deleteList(route.listId) }.isSuccess) _deleted.value = true }
    }
}

/** The titles on one Trakt list; yours can be deleted. */
@Composable
fun TraktListScreen(
    onBack: () -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TraktListViewModel = hiltViewModel(),
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    val back by rememberUpdatedState(onBack)
    LaunchedEffect(deleted) { if (deleted) back() }
    var confirming by rememberSaveable { mutableStateOf(false) }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.social_delete_list_title)) },
            text = { Text(stringResource(R.string.social_delete_list_body, viewModel.route.name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    viewModel.delete()
                }, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.social_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
    val scrollBehavior = rememberHeaderScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            BrowseTopBar(viewModel.route.name, onBack, scrollBehavior) {
                if (viewModel.route.mine) {
                    IconButton(onClick = { confirming = true }, shapes = IconButtonDefaults.shapes()) {
                        Icon(TagSymbols.Delete, contentDescription = stringResource(R.string.social_delete_list_title))
                    }
                }
            }
        },
    ) { padding ->
        PullToReload(
            onRefresh = viewModel::load,
            dataKey = items,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyVerticalGrid(
                columns = catalogCells(),
                contentPadding = PaddingValues(
                    start = ScreenGutter - 4.dp,
                    end = ScreenGutter - 4.dp,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                val result = items
                val list = result?.getOrNull()
                when {
                    result == null -> items(SKELETONS) { PosterSkeleton() }
                    list == null -> item(span = { GridItemSpan(maxLineSpan) }) { ErrorState(null, viewModel::load) }
                    list.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                        MessageState(
                            title = stringResource(R.string.social_list_empty),
                            body = stringResource(R.string.social_list_empty_body),
                            icon = TagSymbols.PlaylistAdd,
                        )
                    }
                    else -> items(list, key = { "${it.type}:${it.tmdbId}" }) { item ->
                        CatalogItem(
                            title = item.title,
                            posterUrl = item.posterUrl,
                            onClick = { onOpenTitle(item) },
                            subtitle = item.year,
                            onLongClick = LocalQuickActions.current.let { quick -> { quick(item.quickTarget()) } },
                        )
                    }
                }
            }
        }
    }
}
