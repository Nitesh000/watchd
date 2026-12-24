package app.watchd.feature.movies

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.paging.compose.collectAsLazyPagingItems
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.model.MediaItem
import app.watchd.feature.credits.Refreshable

/** "See all" for one of the Movies & TV shelves. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaShelfScreen(
    onBack: () -> Unit,
    onOpenTitle: (MediaItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MediaShelfViewModel = hiltViewModel(),
) {
    val results = viewModel.results.collectAsLazyPagingItems()
    val scrollBehavior = rememberHeaderScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { BrowseTopBar(stringResource(viewModel.shelf.title(viewModel.type)), onBack, scrollBehavior) },
    ) { padding ->
        Refreshable(results) {
            MediaGrid(results, padding, onOpenTitle)
        }
    }
}
