package app.watchd.feature.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.watchd.R
import app.watchd.core.data.anime.LibraryItem
import app.watchd.core.data.social.ActivityMedia
import app.watchd.core.data.social.AniListGroup
import app.watchd.core.data.social.SocialSource
import app.watchd.core.data.social.SocialUser
import app.watchd.core.data.social.UserList
import app.watchd.core.designsystem.component.BrowseTopBar
import app.watchd.core.designsystem.component.ErrorState
import app.watchd.core.designsystem.component.MessageState
import app.watchd.core.designsystem.component.PillToggle
import app.watchd.core.designsystem.component.PosterCard
import app.watchd.core.designsystem.component.PosterSkeleton
import app.watchd.core.designsystem.component.PullToReload
import app.watchd.core.designsystem.component.ScreenGutter
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.rememberHeaderScrollBehavior
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.model.MediaItem
import app.watchd.feature.quick.LocalQuickActions
import app.watchd.feature.quick.QuickTarget
import app.watchd.feature.quick.quickTarget
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.distinctUntilChanged

private const val LOAD_AHEAD = 3
private val RailPoster = 112.dp

/** Where a profile's links go. */
data class UserNav(
    val onBack: () -> Unit,
    val onOpenUser: (SocialUser) -> Unit,
    val onOpenPeople: (SocialUser, followers: Boolean) -> Unit,
    val onOpenTitle: (MediaItem) -> Unit,
    val onOpenLibraryItem: (LibraryItem) -> Unit,
    val onOpenList: (owner: SocialUser, list: UserList, mine: Boolean) -> Unit,
    val onOpenActivity: (Long) -> Unit,
    val onOpenMedia: (ActivityMedia) -> Unit,
)

/** Someone's Trakt or AniList profile: who they are, what they watch, their lists and posts. */
@Composable
fun UserScreen(nav: UserNav, modifier: Modifier = Modifier, viewModel: UserViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feed by viewModel.feed.collectAsStateWithLifecycle()
    val scrollBehavior = rememberHeaderScrollBehavior()
    val listState = rememberLazyListState()
    val onFeed = viewModel.user.source == SocialSource.AniList && state.tab == UserTab.Activity
    LaunchedEffect(listState, onFeed) {
        if (!onFeed) return@LaunchedEffect
        snapshotFlow {
            listState.layoutInfo.let {
                (it.visibleItemsInfo.lastOrNull()?.index ?: 0) >=
                    it.totalItemsCount - LOAD_AHEAD
            }
        }
            .distinctUntilChanged()
            .collect { if (it && state.profile != null) viewModel.loadMore() }
    }
    var creating by rememberSaveable { mutableStateOf(false) }
    if (creating) {
        NewListDialog(onDismiss = { creating = false }, onCreate = { name, private ->
            viewModel.createList(name, private)
            creating = false
        })
    }
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = { BrowseTopBar(state.profile?.user?.name ?: viewModel.user.name, nav.onBack, scrollBehavior) },
    ) { padding ->
        PullToReload(
            onRefresh = viewModel::load,
            dataKey = state,
            modifier = Modifier.fillMaxSize(),
            indicatorPadding = PaddingValues(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = ScreenGutter,
                    end = ScreenGutter,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 32.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                val profile = state.profile
                when {
                    state.failed -> item(key = "failed") {
                        val error = state.error
                        if (error !=
                            null
                        ) {
                            ErrorState(error, onRetry = viewModel::load)
                        } else {
                            ErrorState(message = null, onRetry = viewModel::load)
                        }
                    }
                    profile == null -> item(key = "loading") {
                        SkeletonBox(Modifier.fillMaxWidth().height(260.dp), shape = MaterialTheme.shapes.extraLarge)
                    }
                    else -> {
                        item(key = "header") {
                            UserHeader(
                                profile = profile,
                                canFollow = viewModel.canFollow,
                                followBusy = state.followBusy,
                                onToggleFollow = viewModel::toggleFollow,
                                onOpenPeople = { nav.onOpenPeople(profile.user, it) },
                            )
                        }
                        when (profile.user.source) {
                            SocialSource.AniList -> aniListSections(state, feed, viewModel, nav)
                            SocialSource.Trakt -> traktSections(state, profile.user, profile.isMe, nav, onNewList = {
                                creating =
                                    true
                            })
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.aniListSections(state: UserUiState, feed: Feed, viewModel: UserViewModel, nav: UserNav) {
    item(key = "tabs") {
        PillToggle(
            options = listOf(
                stringResource(R.string.social_tab_activity),
                stringResource(R.string.social_tab_anime),
                stringResource(R.string.social_tab_manga),
            ),
            selectedIndex = state.tab.ordinal,
            onSelect = { viewModel.selectTab(UserTab.entries[it]) },
            fill = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    when (state.tab) {
        UserTab.Activity -> activityItems(
            feed = feed,
            onOpenUser = nav.onOpenUser,
            onOpenActivity = nav.onOpenActivity,
            onOpenMedia = nav.onOpenMedia,
            onLike = { if (viewModel.canLike) viewModel.toggleLike(it) },
            onRetry = viewModel::retryFeed,
        )
        UserTab.Anime -> groupRails("anime", state.anime, nav.onOpenLibraryItem)
        UserTab.Manga -> groupRails("manga", state.manga, nav.onOpenLibraryItem)
    }
}

private fun LazyListScope.groupRails(key: String, groups: List<AniListGroup>?, onOpen: (LibraryItem) -> Unit) {
    when {
        groups == null -> item(key = "$key-loading") { SkeletonRail() }
        groups.isEmpty() -> item(key = "$key-empty") {
            MessageState(
                title = stringResource(R.string.social_lists_empty),
                body = stringResource(R.string.social_lists_empty_body),
                icon = TagSymbols.MenuBook,
            )
        }
        else -> items(groups, key = { "$key:${it.custom}:${it.name}" }) { group ->
            Rail(
                title = group.name,
                count = group.items.size,
                badge = if (group.custom) stringResource(R.string.social_custom_list) else null,
            ) {
                items(group.items, key = { it.entryId }) { item ->
                    PosterCard(
                        title = item.title,
                        posterUrl = item.coverUrl,
                        onClick = { onOpen(item) },
                        onLongClick = LocalQuickActions.current.let { quick ->
                            { quick(QuickTarget.Anime(item.mediaId, item.title, item.coverUrl)) }
                        },
                        subtitle =
                        item.total?.let { "${item.progress}/$it" } ?: item.progress.takeIf { it > 0 }?.toString(),
                        modifier = Modifier.width(RailPoster),
                    )
                }
            }
        }
    }
}

@Suppress("LongParameterList")
private fun LazyListScope.traktSections(
    state: UserUiState,
    owner: SocialUser,
    isMe: Boolean,
    nav: UserNav,
    onNewList: () -> Unit,
) {
    if (state.hidden) {
        item(key = "hidden") {
            MessageState(
                title = stringResource(R.string.social_private_title),
                body = stringResource(R.string.social_private_body),
                icon = Symbols.Lock,
            )
        }
        return
    }
    state.watching?.let { now -> item(key = "watching") { WatchingCard(now.item, now.episodeLabel, nav.onOpenTitle) } }
    mediaRail("history", R.string.social_recently_watched, state.history, nav.onOpenTitle)
    mediaRail("watchlist", R.string.social_watchlist, state.watchlist, nav.onOpenTitle)
    item(key = "lists-header") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.social_lists),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            if (isMe) {
                FilledTonalButton(onClick = onNewList, shapes = ButtonDefaults.shapes()) {
                    Icon(
                        TagSymbols.PlaylistAdd,
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.social_new_list))
                }
            }
        }
    }
    val lists = state.lists
    when {
        lists == null -> item(key = "lists-loading") { SkeletonBox(Modifier.fillMaxWidth().height(64.dp)) }
        lists.isEmpty() -> item(key = "lists-empty") {
            Text(
                stringResource(R.string.social_no_lists),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        else -> items(lists, key = { "list:${it.id}" }) { list -> ListRow(list) { nav.onOpenList(owner, list, isMe) } }
    }
}

private fun LazyListScope.mediaRail(key: String, title: Int, items: List<MediaItem>?, onOpen: (MediaItem) -> Unit) {
    when {
        items == null -> item(key = "$key-loading") { SkeletonRail() }
        items.isEmpty() -> Unit
        else -> item(key = key) {
            Rail(stringResource(title), items.size) {
                items(items, key = { "${it.type}:${it.tmdbId}" }) { item ->
                    PosterCard(
                        title = item.title,
                        posterUrl = item.posterUrl,
                        onClick = { onOpen(item) },
                        onLongClick = LocalQuickActions.current.let { quick -> { quick(item.quickTarget()) } },
                        subtitle = item.year,
                        modifier = Modifier.width(RailPoster),
                    )
                }
            }
        }
    }
}

@Composable
private fun Rail(
    title: String,
    count: Int,
    modifier: Modifier = Modifier,
    badge: String? = null,
    content: LazyListScope.() -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "  " + listOfNotNull(count.toString(), badge).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun SkeletonRail(modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) { PosterSkeleton(Modifier.width(RailPoster)) }
    }
}

@Composable
private fun WatchingCard(item: MediaItem, episode: String?, onOpen: (MediaItem) -> Unit) {
    Surface(
        onClick = { onOpen(item) },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(width = 56.dp, height = 84.dp).clip(MaterialTheme.shapes.medium),
            )
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text(
                    stringResource(R.string.social_watching_now),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                episode?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Icon(
                Symbols.PlayCircleFilled,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun ListRow(list: UserList, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        ListItem(
            headlineContent = { Text(list.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingContent = {
                Text(
                    listOfNotNull(
                        pluralStringResource(R.plurals.social_list_items, list.itemCount, list.itemCount),
                        stringResource(R.string.social_private).takeIf { list.privacy == "private" },
                        list.description?.takeIf { it.isNotBlank() },
                    ).joinToString(" · "),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingContent = { Icon(TagSymbols.PlaylistAdd, contentDescription = null) },
            trailingContent = { Icon(Symbols.KeyboardArrowRight, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@Composable
private fun NewListDialog(onDismiss: () -> Unit, onCreate: (String, Boolean) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var private by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.social_new_list)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.social_list_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.social_list_private), modifier = Modifier.weight(1f))
                    Switch(checked = private, onCheckedChange = { private = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onCreate(name, private)
            }, enabled = name.isNotBlank(), shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.social_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
