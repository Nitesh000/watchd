package app.watchd.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.anime.LibraryType
import app.watchd.core.data.anime.ListStatus
import app.watchd.core.designsystem.component.ChoiceChip
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.GlassIconButton
import app.watchd.core.designsystem.component.LocalFloatingNavInset
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.POSTER_ASPECT_RATIO
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.RatingPill
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.SnackbarTone
import app.watchd.core.designsystem.component.WatchdProgress
import app.watchd.core.designsystem.component.WatchdSnackbarHost
import app.watchd.core.designsystem.component.animeCoverKey
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.component.rememberLatestSnackbar
import app.watchd.core.designsystem.component.sharedPoster
import app.watchd.core.designsystem.component.show
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.designsystem.icon.WatchdSymbols
import coil3.compose.AsyncImage

@Composable
fun LibraryScreen(
    onBack: () -> Unit,
    onOpen: (LibraryItem) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberLatestSnackbar()
    LaunchedEffect(state.error, state.all.isEmpty()) {
        val error = state.error
        if (error != null && state.all.isNotEmpty()) snackbar.show(error, SnackbarTone.Error)
    }
    LibraryContent(
        state = state,
        actions = LibraryActions(
            onBack = onBack,
            onOpen = onOpen,
            onType = viewModel::setType,
            onStatus = viewModel::setStatus,
            onIncrement = viewModel::increment,
            onRetry = viewModel::load,
        ),
        snackbar = snackbar.state,
        modifier = modifier,
    )
}

internal class LibraryActions(
    val onBack: () -> Unit,
    val onOpen: (LibraryItem) -> Unit,
    val onType: (LibraryType) -> Unit,
    val onStatus: (ListStatus) -> Unit,
    val onIncrement: (LibraryItem) -> Unit,
    val onRetry: () -> Unit,
)

/** The lists page without its view model, for previews and screenshots. */
@Composable
internal fun LibraryContent(
    state: LibraryUiState,
    actions: LibraryActions,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { WatchdSnackbarHost(snackbar) },
    ) { padding ->
        PullToReload(
            onRefresh = actions.onRetry,
            dataKey = state,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding() + LocalFloatingNavInset.current + 24.dp,
                ),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "header") { LibraryHeader(state, actions) }
                when {
                    state.loading && state.all.isEmpty() -> items(SKELETON_ROWS) { LibraryRowSkeleton() }
                    state.error != null && state.all.isEmpty() -> item(key = "error") {
                        ErrorState(state.error, actions.onRetry, Modifier.padding(top = 48.dp))
                    }
                    state.all.isEmpty() -> item(key = "empty") {
                        MessageState(
                            title = stringResource(R.string.library_empty_title),
                            body = stringResource(R.string.library_empty_body),
                            icon = Symbols.Inventory2,
                            modifier = Modifier.padding(top = 32.dp),
                        )
                    }
                    else -> items(state.visible, key = { it.entryId }) { item ->
                        LibraryRow(
                            item = item,
                            saving = item.entryId in state.saving,
                            onOpen = { actions.onOpen(item) },
                            onIncrement = { actions.onIncrement(item) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryHeader(state: LibraryUiState, actions: LibraryActions) {
    val locale = currentLocale()
    Column(Modifier.statusBarsPadding().padding(top = 8.dp, bottom = 8.dp)) {
        GlassIconButton(
            Symbols.ArrowBack,
            stringResource(R.string.action_back),
            actions.onBack,
            Modifier.padding(start = 12.dp),
        )
        Text(
            stringResource(R.string.anilist_account).uppercase(locale),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = ScreenGutter, top = 12.dp),
        )
        Text(
            stringResource(R.string.library_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(horizontal = ScreenGutter),
        )
        PillToggle(
            options = listOf(stringResource(R.string.library_anime), stringResource(R.string.library_manga)),
            selectedIndex = state.type.ordinal,
            onSelect = { actions.onType(LibraryType.entries[it]) },
            icons = listOf(WatchdSymbols.Tomoe, TagSymbols.MenuBook),
            modifier = Modifier.padding(horizontal = ScreenGutter).padding(top = 12.dp),
        )
        // Every status on wrapping lines, so the one you're on is always in view.
        val counts = state.counts
        FlowRow(
            Modifier.padding(horizontal = ScreenGutter).padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ListStatus.entries.filter { (counts[it] ?: 0) > 0 || it == state.status }.forEach { status ->
                ChoiceChip(
                    label = "${status.label(state.type)} ${counts[status] ?: 0}",
                    selected = status == state.status,
                    onClick = { actions.onStatus(status) },
                )
            }
        }
    }
}

@Composable
internal fun ListStatus.label(type: LibraryType): String = stringResource(
    when (this) {
        ListStatus.Current -> if (type == LibraryType.Manga) R.string.list_reading else R.string.list_watching
        ListStatus.Repeating -> if (type == LibraryType.Manga) R.string.list_rereading else R.string.list_rewatching
        ListStatus.Planning -> R.string.list_planning
        ListStatus.Completed -> R.string.list_completed
        ListStatus.Paused -> R.string.list_paused
        ListStatus.Dropped -> R.string.list_dropped
    },
)

@Composable
private fun LibraryRow(
    item: LibraryItem,
    saving: Boolean,
    onOpen: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shared = sharedPoster(animeCoverKey(item.mediaId), "library")
    Surface(
        onClick = { shared.click(onOpen) },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = ROW_ALPHA),
        modifier = modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 5.dp),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.width(COVER_WIDTH).aspectRatio(POSTER_ASPECT_RATIO),
            ) {
                AsyncImage(
                    item.coverUrl,
                    item.title,
                    contentScale = ContentScale.Crop,
                    modifier = shared.modifier.fillMaxSize(),
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    progressLabel(item),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                item.total?.takeIf { it > 0 }?.let { total ->
                    WatchdProgress(
                        Modifier.fillMaxWidth().padding(top = 2.dp),
                        progress = { (item.progress.toFloat() / total).coerceIn(0f, 1f) },
                    )
                }
                if (item.score > 0) RatingPill(stringResource(R.string.library_score, item.score))
            }
            if (item.status == ListStatus.Current || item.status == ListStatus.Repeating) {
                FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onIncrement, enabled = !saving) {
                    Text(stringResource(R.string.library_plus_one), fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun progressLabel(item: LibraryItem): String {
    val unit = if (item.type ==
        LibraryType.Manga
    ) {
        R.string.library_progress_chapters
    } else {
        R.string.library_progress_episodes
    }
    val total = item.total?.toString() ?: "?"
    return stringResource(unit, item.progress, total)
}

@Composable
private fun LibraryRowSkeleton() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ScreenGutter, vertical = 5.dp).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBox(Modifier.width(COVER_WIDTH).aspectRatio(POSTER_ASPECT_RATIO), MaterialTheme.shapes.large)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SkeletonBox(Modifier.fillMaxWidth().height(18.dp))
            SkeletonBox(Modifier.width(96.dp).height(14.dp))
        }
        Box(Modifier.width(56.dp))
    }
}

private const val SKELETON_ROWS = 6
private const val ROW_ALPHA = 0.7f
private val COVER_WIDTH = 64.dp
